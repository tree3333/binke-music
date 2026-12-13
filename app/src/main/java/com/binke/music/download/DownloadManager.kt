package com.binke.music.download

import android.content.Context
import android.net.Uri
import android.util.Log
import com.binke.music.data.api.KuwoApiService
import com.binke.music.data.model.LrcLine
import com.binke.music.data.model.Song
import com.binke.music.player.SongCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** 下载状态 */
enum class DownloadState { QUEUED, DOWNLOADING, DONE, FAILED }

/**
 * 一条下载记录。
 * DONE 表示音频已落盘；hasLyrics / hasCover 表示附带资源是否也下到了本地。
 */
data class DownloadEntry(
    val song: Song,
    val state: DownloadState,
    val progress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val hasLyrics: Boolean = false,
    val hasCover: Boolean = false,
    val error: String? = null,
    val finishedAt: Long = 0L
)

/**
 * 离线下载管理器。
 *
 * 落盘结构（app 私有外部目录，不需要任何存储权限）：
 *   <files>/downloads/<rid>.mp3   音频
 *   <files>/downloads/<rid>.lrc   歌词（[mm:ss.xx]文本）
 *   <files>/downloads/<rid>.jpg   封面
 *   <files>/downloads/<rid>.json  歌曲元数据（用于重启后恢复列表）
 *
 * 音频先写 .part 再 rename，元数据最后写：只有音频 + 元数据同时存在才算"已下载"，
 * 中途被杀不会留下半成品记录。
 *
 * 并发上限 3，超出的任务排队（QUEUED）。
 */
class DownloadManager private constructor(
    private val context: Context,
    private val apiService: KuwoApiService
) {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val entries = ConcurrentHashMap<String, DownloadEntry>()
    private val jobs = ConcurrentHashMap<String, Job>()
    private val gate = Semaphore(MAX_PARALLEL)

    private val _downloads = MutableStateFlow<List<DownloadEntry>>(emptyList())

    /** 正在下载 + 已下载（正在下载排前面） */
    val downloads: StateFlow<List<DownloadEntry>> = _downloads.asStateFlow()

    private val dir: File by lazy {
        val d = context.getExternalFilesDir("downloads") ?: File(context.filesDir, "downloads")
        if (!d.exists()) d.mkdirs()
        d
    }

    init {
        restoreFromDisk()
    }

    // ---------------------------------------------------------------- 文件路径

    fun audioFile(songId: String): File = File(dir, "$songId.mp3")
    fun lyricsFile(songId: String): File = File(dir, "$songId.lrc")
    fun coverFile(songId: String): File = File(dir, "$songId.jpg")
    private fun metaFile(songId: String): File = File(dir, "$songId.json")
    private fun partFile(songId: String): File = File(dir, "$songId.mp3.part")

    fun isDownloaded(songId: String): Boolean {
        val audio = audioFile(songId)
        return audio.exists() && audio.length() > 0L && metaFile(songId).exists()
    }

    /** 本地音频 URI（file://），未下载返回 null。播放时优先用它。 */
    fun localAudioUri(songId: String): String? {
        if (!isDownloaded(songId)) return null
        val f = audioFile(songId)
        return if (f.exists() && f.length() > 0L) Uri.fromFile(f).toString() else null
    }

    /** 本地封面 URI，未下载返回 null */
    fun localCoverUri(songId: String): String? {
        if (!isDownloaded(songId)) return null
        val f = coverFile(songId)
        return if (f.exists() && f.length() > 0L) Uri.fromFile(f).toString() else null
    }

    /** 读取本地歌词；没有歌词文件返回 null（调用方回退网络） */
    fun readLyrics(songId: String): List<LrcLine>? {
        if (!isDownloaded(songId)) return null
        val f = lyricsFile(songId)
        if (!f.exists()) return null
        return try {
            val lines = f.readLines().mapNotNull { raw ->
                val m = LRC_REGEX.find(raw.trim()) ?: return@mapNotNull null
                val min = m.groupValues[1].toIntOrNull() ?: return@mapNotNull null
                val sec = m.groupValues[2].toIntOrNull() ?: return@mapNotNull null
                val frac = m.groupValues[3]
                val fracSec = when (frac.length) {
                    0 -> 0f
                    1 -> (frac.toFloatOrNull() ?: 0f) / 10f
                    2 -> (frac.toFloatOrNull() ?: 0f) / 100f
                    else -> (frac.take(3).toFloatOrNull() ?: 0f) / 1000f
                }
                val text = m.groupValues[4].trim()
                if (text.isEmpty()) null else LrcLine(min * 60f + sec + fracSec, text)
            }
            if (lines.isEmpty()) null else lines
        } catch (e: Exception) {
            Log.w(TAG, "readLyrics($songId) 失败: ${e.message}")
            null
        }
    }

    // ---------------------------------------------------------------- 查询

    fun entryOf(songId: String): DownloadEntry? = entries[songId]

    fun isBusy(songId: String): Boolean {
        val st = entries[songId]?.state
        return st == DownloadState.QUEUED || st == DownloadState.DOWNLOADING
    }

    // ---------------------------------------------------------------- 操作

    /** 加入下载队列。已下载 / 正在下载时直接忽略。 */
    fun enqueue(song: Song) {
        if (isBusy(song.id)) return
        if (isDownloaded(song.id)) return
        entries[song.id] = DownloadEntry(song = song, state = DownloadState.QUEUED)
        publish()
        startJob(song)
    }

    /** 取消正在下载的任务并清理半成品（.part / 已 rename 的音频 / 歌词 / 封面 / 元数据） */
    fun cancel(songId: String) {
        // 已完成的条目走 delete()，cancel 不误删
        val wasDone = entries[songId]?.state == DownloadState.DONE
        jobs.remove(songId)?.cancel()
        runCatching { partFile(songId).delete() }
        if (!wasDone) {
            listOf(audioFile(songId), lyricsFile(songId), coverFile(songId), metaFile(songId))
                .forEach { runCatching { if (it.exists()) it.delete() } }
        }
        entries.remove(songId)
        publish()
    }

    /** 删除已下载的歌曲（含歌词 / 封面 / 元数据） */
    fun delete(songId: String) {
        cancel(songId)
        listOf(audioFile(songId), lyricsFile(songId), coverFile(songId), metaFile(songId))
            .forEach { runCatching { if (it.exists()) it.delete() } }
        entries.remove(songId)
        publish()
    }

    // ---------------------------------------------------------------- 内部

    private fun startJob(song: Song) {
        // 先以 LAZY 创建并登记，再 start —— 保证 finally 里能拿到自己那个 Job，
        // 且不会因为协程在登记前就跑完而残留永不清理的 Job。
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                gate.withPermit {
                    ensureActive()
                    update(song.id) { it.copy(state = DownloadState.DOWNLOADING, error = null) }

                    // 1) 音频
                    val playUrl = apiService.getPlayUrl(song.musicRid).url
                        ?: throw IllegalStateException("获取播放地址失败")
                    val part = partFile(song.id)
                    downloadTo(playUrl, part) { done, total ->
                        update(song.id) { e ->
                            e.copy(
                                downloadedBytes = done,
                                totalBytes = total,
                                progress = if (total > 0L) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
                            )
                        }
                    }
                    val target = audioFile(song.id)
                    if (target.exists()) target.delete()
                    if (!part.renameTo(target)) throw IllegalStateException("保存音频文件失败")
                    ensureActive()

                    // 2) 歌词（复用 4 源兜底逻辑，失败不影响音频）
                    var hasLyrics = false
                    try {
                        val cache = SongCache.getInstance(apiService)
                        val lines = cache.loadLyrics(song)
                        if (lines.isNotEmpty()) {
                            writeLyrics(song.id, lines)
                            hasLyrics = true
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        Log.w(TAG, "下载歌词失败 ${song.name}: ${e.message}")
                    }
                    ensureActive()

                    // 3) 封面（优先高清源，失败回退列表自带封面）
                    var hasCover = false
                    try {
                        val picUrl = resolveCoverUrl(song)
                        if (picUrl.isNotBlank()) {
                            val bytes = fetchBytes(picUrl)
                            if (bytes != null && bytes.size > MIN_IMAGE_BYTES) {
                                coverFile(song.id).writeBytes(bytes)
                                hasCover = true
                            }
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        Log.w(TAG, "下载封面失败 ${song.name}: ${e.message}")
                    }

                    // 4) 元数据最后写 —— 标记"已下载"
                    ensureActive()
                    writeMeta(song, hasLyrics, hasCover)
                    update(song.id) {
                        it.copy(
                            state = DownloadState.DONE,
                            progress = 1f,
                            hasLyrics = hasLyrics,
                            hasCover = hasCover,
                            error = null,
                            finishedAt = System.currentTimeMillis()
                        )
                    }
                }
            } catch (ce: CancellationException) {
                // 取消 = 清理所有半成品（.part / 已 rename 的音频 / 歌词 / 封面 / 元数据）
                runCatching { partFile(song.id).delete() }
                listOf(audioFile(song.id), lyricsFile(song.id), coverFile(song.id), metaFile(song.id))
                    .forEach { runCatching { if (it.exists()) it.delete() } }
                throw ce
            } catch (e: Exception) {
                Log.e(TAG, "下载失败 ${song.name}", e)
                runCatching { partFile(song.id).delete() }
                update(song.id) {
                    it.copy(state = DownloadState.FAILED, error = e.message ?: "下载失败")
                }
            } finally {
                // 条件删除：只删自己这个 Job，避免误删重新 enqueue 后登记的新 Job
                jobs.remove(song.id, currentCoroutineContext().job)
            }
        }
        jobs[song.id] = job
        job.start()
    }

    /** 封面地址：iTunes 高清 → 网易云 → 列表自带 */
    private fun resolveCoverUrl(song: Song): String {
        if (song.artist.isNotBlank() && song.name.isNotBlank()) {
            val itunes = apiService.getCoverFromItunes(song.artist, song.name)
            if (itunes.isNotBlank()) return itunes
            val netease = apiService.getCoverFromNetEase(song.artist, song.name)
            if (netease.isNotBlank()) return netease
        }
        return song.pic
    }

    private suspend fun downloadTo(url: String, target: File, onProgress: (Long, Long) -> Unit) {
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("音频下载 HTTP ${resp.code}")
            val body = resp.body ?: throw IllegalStateException("音频响应为空")
            val total = body.contentLength()
            body.byteStream().use { input ->
                target.outputStream().use { out ->
                    val buf = ByteArray(16 * 1024)
                    var done = 0L
                    var lastReport = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (done - lastReport >= PROGRESS_STEP || (total > 0L && done >= total)) {
                            lastReport = done
                            onProgress(done, total)
                        }
                    }
                    out.flush()
                }
            }
        }
    }

    private suspend fun fetchBytes(url: String): ByteArray? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) null else resp.body?.bytes()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "fetchBytes 失败: ${e.message}")
            null
        }
    }

    private fun writeLyrics(songId: String, lines: List<LrcLine>) {
        val sb = StringBuilder()
        lines.forEach { line ->
            val t = line.time.coerceAtLeast(0f)
            val min = (t / 60f).toInt()
            val sec = t - min * 60f
            sb.append(String.format(Locale.US, "[%02d:%05.2f]%s\n", min, sec, line.text))
        }
        lyricsFile(songId).writeText(sb.toString())
    }

    private fun writeMeta(song: Song, hasLyrics: Boolean, hasCover: Boolean) {
        val obj = JSONObject().apply {
            put("id", song.id)
            put("name", song.name)
            put("artist", song.artist)
            put("album", song.album)
            put("duration", song.duration)
            put("durationText", song.durationText)
            put("pic", song.pic)
            put("musicRid", song.musicRid)
            put("rid", song.rid)
            put("quality", song.quality)
            put("favoriteCount", song.favoriteCount)
            put("albumId", song.albumId)
            put("hasLyrics", hasLyrics)
            put("hasCover", hasCover)
            put("finishedAt", System.currentTimeMillis())
        }
        metaFile(song.id).writeText(obj.toString())
    }

    /** 重启后从磁盘恢复"已下载"列表 */
    private fun restoreFromDisk() {
        val files = dir.listFiles() ?: return
        files.filter { it.name.endsWith(".json") }.forEach { f ->
            try {
                val obj = JSONObject(f.readText())
                val id = obj.optString("id", "").ifBlank { f.name.removeSuffix(".json") }
                if (id.isBlank() || !isDownloaded(id)) return@forEach
                val song = Song(
                    id = id,
                    name = obj.optString("name", "未知歌曲"),
                    artist = obj.optString("artist", "未知歌手"),
                    album = obj.optString("album", ""),
                    duration = obj.optInt("duration", 0),
                    durationText = obj.optString("durationText", "00:00"),
                    pic = obj.optString("pic", ""),
                    musicRid = obj.optString("musicRid", "MUSIC_$id"),
                    rid = obj.optInt("rid", id.toIntOrNull() ?: 0),
                    quality = obj.optString("quality", "标准"),
                    favoriteCount = obj.optString("favoriteCount", "--"),
                    albumId = obj.optString("albumId", "")
                )
                entries[id] = DownloadEntry(
                    song = song,
                    state = DownloadState.DONE,
                    progress = 1f,
                    downloadedBytes = audioFile(id).length(),
                    totalBytes = audioFile(id).length(),
                    hasLyrics = lyricsFile(id).exists(),
                    hasCover = coverFile(id).exists(),
                    finishedAt = obj.optLong("finishedAt", 0L)
                )
            } catch (e: Exception) {
                Log.w(TAG, "恢复下载记录失败 ${f.name}: ${e.message}")
            }
        }
        publish()
    }

    private fun update(songId: String, transform: (DownloadEntry) -> DownloadEntry) {
        val cur = entries[songId] ?: return
        entries[songId] = transform(cur)
        publish()
    }

    private fun publish() {
        _downloads.value = entries.values.sortedWith(
            compareBy<DownloadEntry> { rank(it.state) }.thenByDescending { it.finishedAt }
        )
    }

    private fun rank(state: DownloadState): Int = when (state) {
        DownloadState.DOWNLOADING -> 0
        DownloadState.QUEUED -> 1
        DownloadState.FAILED -> 2
        DownloadState.DONE -> 3
    }

    companion object {
        private const val TAG = "DownloadManager"
        private const val MAX_PARALLEL = 3
        private const val PROGRESS_STEP = 32 * 1024L
        private const val MIN_IMAGE_BYTES = 512

        private val LRC_REGEX = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?\](.*)""")

        @Volatile
        private var instance: DownloadManager? = null

        fun getInstance(context: Context, apiService: KuwoApiService): DownloadManager {
            return instance ?: synchronized(this) {
                instance ?: DownloadManager(context.applicationContext, apiService).also { instance = it }
            }
        }

        fun getInstance(): DownloadManager? = instance
    }
}
