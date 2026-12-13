package com.binke.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.binke.music.data.model.Song
import com.binke.music.download.DownloadEntry
import com.binke.music.download.DownloadManager
import com.binke.music.download.DownloadState
import com.binke.music.ui.util.BASE_HEIGHT_DP
import com.binke.music.ui.util.BASE_WIDTH_DP
import com.binke.music.ui.util.sdp
import com.binke.music.ui.util.xdp
import com.binke.music.ui.util.ydp

/**
 * 我的下载：正在下载 + 已下载。
 * 正在下载的条目可以取消，已下载的条目可以播放 / 删除。
 */
@Composable
fun DownloadsScreen(
    downloads: List<DownloadEntry>,
    onBack: () -> Unit,
    onPlaySong: (Song) -> Unit,
    onCancel: (String) -> Unit,
    onDelete: (String) -> Unit,
    onRetry: (Song) -> Unit
) {
    val cfg = LocalConfiguration.current
    val sx = cfg.screenWidthDp / BASE_WIDTH_DP
    val sy = cfg.screenHeightDp / BASE_HEIGHT_DP
    val su = (sx + sy) / 2f

    val active = downloads.filter {
        it.state == DownloadState.DOWNLOADING || it.state == DownloadState.QUEUED
    }
    val failed = downloads.filter { it.state == DownloadState.FAILED }
    val done = downloads.filter { it.state == DownloadState.DONE }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.xdp(sx), vertical = 10.ydp(sy)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.sdp(su))) {
                Icon(Icons.Filled.ArrowBack, "返回", modifier = Modifier.size(22.sdp(su)), tint = Color.White)
            }
            Spacer(modifier = Modifier.width(8.xdp(sx)))
            Text(
                text = "我的下载",
                color = Color.White,
                fontSize = (36 * su).sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (downloads.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("还没有下载的歌曲", color = Color.Gray, fontSize = (32 * su).sp)
            }
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = 16.xdp(sx),
                vertical = 12.ydp(sy)
            ),
            verticalArrangement = Arrangement.spacedBy(12.ydp(sy))
        ) {
            if (active.isNotEmpty()) {
                item { SectionHeader("正在下载 (${active.size})", su) }
                items(active, key = { "a_${it.song.id}" }) { entry ->
                    DownloadingRow(
                        entry = entry,
                        onCancel = { onCancel(entry.song.id) },
                        sx = sx, sy = sy, su = su
                    )
                }
            }

            if (failed.isNotEmpty()) {
                item { SectionHeader("下载失败 (${failed.size})", su) }
                items(failed, key = { "f_${it.song.id}" }) { entry ->
                    FailedRow(
                        entry = entry,
                        onRetry = { onRetry(entry.song) },
                        onDelete = { onDelete(entry.song.id) },
                        sx = sx, sy = sy, su = su
                    )
                }
            }

            if (done.isNotEmpty()) {
                item { SectionHeader("已下载 (${done.size})", su) }
                items(done, key = { "d_${it.song.id}" }) { entry ->
                    DownloadedRow(
                        entry = entry,
                        onPlay = { onPlaySong(entry.song) },
                        onDelete = { onDelete(entry.song.id) },
                        sx = sx, sy = sy, su = su
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, su: Float) {
    Text(
        text = title,
        color = Color(0xFF8E8E93),
        fontSize = (26 * su).sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 4.ydp(su), bottom = 2.ydp(su))
    )
}

@Composable
private fun DownloadingRow(
    entry: DownloadEntry,
    onCancel: () -> Unit,
    sx: Float, sy: Float, su: Float
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.sdp(su)))
            .background(Color(0xFF1D1D21))
            .padding(14.sdp(su)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverThumb(entry = entry, su = su)
        Spacer(modifier = Modifier.width(16.xdp(sx)))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.song.name,
                color = Color.White,
                fontSize = (30 * su).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.ydp(sy)))
            LinearProgressIndicator(
                progress = entry.progress,
                color = Color(0xFF7B6DFF),
                trackColor = Color(0xFF3A3A40),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.ydp(sy)))
            Text(
                text = if (entry.state == DownloadState.QUEUED) {
                    "排队中"
                } else {
                    val pct = (entry.progress * 100).toInt()
                    if (entry.totalBytes > 0L) {
                        "音频 $pct% · ${formatBytes(entry.downloadedBytes)} / ${formatBytes(entry.totalBytes)}"
                    } else {
                        "音频 $pct% · ${formatBytes(entry.downloadedBytes)}"
                    }
                },
                color = Color(0xFF8E8E93),
                fontSize = (22 * su).sp
            )
        }
        IconButton(onClick = onCancel, modifier = Modifier.size(52.sdp(su))) {
            Icon(
                Icons.Filled.Close,
                contentDescription = "取消下载",
                tint = Color(0xFF8E8E93),
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun FailedRow(
    entry: DownloadEntry,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
    sx: Float, sy: Float, su: Float
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.sdp(su)))
            .background(Color(0xFF1D1D21))
            .clickable(onClick = onRetry)
            .padding(14.sdp(su)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverThumb(entry = entry, su = su)
        Spacer(modifier = Modifier.width(16.xdp(sx)))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.song.name,
                color = Color.White,
                fontSize = (30 * su).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.ydp(sy)))
            Text(
                text = "下载失败，点击重试 · ${entry.error.orEmpty()}",
                color = Color(0xFFFF6B6B),
                fontSize = (22 * su).sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(52.sdp(su))) {
            Icon(
                Icons.Filled.Delete,
                contentDescription = "删除",
                tint = Color(0xFF8E8E93),
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun DownloadedRow(
    entry: DownloadEntry,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
    sx: Float, sy: Float, su: Float
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.sdp(su)))
            .background(Color(0xFF1D1D21))
            .clickable(onClick = onPlay)
            .padding(14.sdp(su)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverThumb(entry = entry, su = su)
        Spacer(modifier = Modifier.width(16.xdp(sx)))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.song.name,
                color = Color.White,
                fontSize = (30 * su).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.ydp(sy)))
            Text(
                text = buildString {
                    append(entry.song.artist)
                    append(" · ")
                    append(entry.song.durationText)
                    append(" · ")
                    append(formatBytes(entry.downloadedBytes))
                    if (entry.hasLyrics) append(" · 歌词")
                    if (entry.hasCover) append(" · 封面")
                },
                color = Color(0xFF8E8E93),
                fontSize = (22 * su).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onPlay, modifier = Modifier.size(52.sdp(su))) {
            Icon(
                Icons.Filled.PlayArrow,
                contentDescription = "播放",
                tint = Color(0xFF8B7DFF),
                modifier = Modifier.fillMaxSize()
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(52.sdp(su))) {
            Icon(
                Icons.Filled.Delete,
                contentDescription = "删除",
                tint = Color(0xFF8E8E93),
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun CoverThumb(entry: DownloadEntry, su: Float) {
    val localCover = DownloadManager.getInstance()?.localCoverUri(entry.song.id)
    AsyncImage(
        model = localCover ?: entry.song.pic.ifEmpty { "https://via.placeholder.com/100/171717/F1F1F1?text=BinKe" },
        contentDescription = null,
        modifier = Modifier
            .size(110.sdp(su))
            .clip(RoundedCornerShape(10.sdp(su))),
        contentScale = ContentScale.Crop
    )
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0B"
    val kb = 1024.0
    return when {
        bytes < kb -> "${bytes}B"
        bytes < kb * kb -> String.format(java.util.Locale.US, "%.1fKB", bytes / kb)
        else -> String.format(java.util.Locale.US, "%.1fMB", bytes / (kb * kb))
    }
}
