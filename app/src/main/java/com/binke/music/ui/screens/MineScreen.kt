package com.binke.music.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.binke.music.R
import com.binke.music.data.model.Playlist
import com.binke.music.data.model.Song
import com.binke.music.ui.components.CompactDialog
import com.binke.music.ui.util.BASE_HEIGHT_DP
import com.binke.music.ui.util.BASE_WIDTH_DP
import com.binke.music.ui.util.sdp
import com.binke.music.ui.util.xdp
import com.binke.music.ui.util.ydp
import kotlinx.coroutines.delay

@Composable
fun MineScreen(
    favorites: List<Song>,
    history: List<Song>,
    customPlaylists: List<Playlist>,
    onPlayFavorites: () -> Unit,
    onPlayHistory: () -> Unit,
    onPlayCustomPlaylist: (Playlist) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onRenamePlaylist: (String, String) -> Unit,
    downloadCount: Int = 0,
    activeDownloadCount: Int = 0,
    onOpenDownloads: () -> Unit = {}
) {
    val cfg = LocalConfiguration.current
    val sx = cfg.screenWidthDp / BASE_WIDTH_DP
    val sy = cfg.screenHeightDp / BASE_HEIGHT_DP
    val su = (sx + sy) / 2f
    val isPortrait = cfg.screenHeightDp > cfg.screenWidthDp
    val columns = if (isPortrait) 3 else 4

    var showCreateDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var deleteMode by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Playlist?>(null) }
    var renameText by remember { mutableStateOf("") }

    val tiles = buildList {
        add(Playlist("favorites", "我的收藏", "", favorites.size))
        add(Playlist("history", "历史播放", "", history.size))
        addAll(customPlaylists)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .padding(24.sdp(su))
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            horizontalArrangement = Arrangement.spacedBy(18.xdp(sx)),
            verticalArrangement = Arrangement.spacedBy(18.ydp(sy)),
            modifier = Modifier.fillMaxSize()
        ) {
            // 轮播图（竖屏最顶部，占满整行）
            if (isPortrait) {
                item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    BannerCarousel(sx = sx, sy = sy, su = su)
                }
            }

            // 我的下载入口（占满整行）
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                DownloadsEntryTile(
                    downloadCount = downloadCount,
                    activeDownloadCount = activeDownloadCount,
                    onClick = onOpenDownloads,
                    sx = sx, sy = sy, su = su
                )
            }

            items(tiles) { playlist ->
                PlaylistTile(
                    playlist = playlist,
                    isSystem = playlist.id == "favorites" || playlist.id == "history",
                    deleteMode = deleteMode,
                    onClick = {
                        when (playlist.id) {
                            "favorites" -> onPlayFavorites()
                            "history" -> onPlayHistory()
                            else -> onPlayCustomPlaylist(playlist)
                        }
                    },
                    onLongPress = {
                        if (playlist.id != "favorites" && playlist.id != "history") {
                            deleteMode = true
                        }
                    },
                    onDelete = { onDeletePlaylist(playlist.id) },
                    onRename = {
                        if (playlist.id != "favorites" && playlist.id != "history") {
                            renameTarget = playlist
                            renameText = playlist.name
                        }
                    },
                    sy = sy,
                    su = su
                )
            }
            item {
                AddPlaylistTile(onClick = { showCreateDialog = true }, sy = sy, su = su)
            }
        }

        if (showCreateDialog) {
            CompactDialog(
                title = "新建歌单",
                onDismissRequest = {
                    showCreateDialog = false
                    newPlaylistName = ""
                },
                sx = sx,
                sy = sy,
                su = su,
                confirmText = "创建",
                onConfirm = {
                    if (newPlaylistName.isNotBlank()) {
                        onCreatePlaylist(newPlaylistName)
                        newPlaylistName = ""
                        showCreateDialog = false
                    }
                },
                onDismissClick = {
                    showCreateDialog = false
                    newPlaylistName = ""
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.ydp(sy))) {
                    OutlinedTextField(
                        value = newPlaylistName,
                        onValueChange = { newPlaylistName = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = (28 * su).sp,
                            lineHeight = (34 * su).sp,
                            color = Color.White
                        ),
                        placeholder = {
                            Text(
                                "歌单名称",
                                fontSize = (28 * su).sp,
                                color = Color(0xFF8E8E93)
                            )
                        },
                        shape = RoundedCornerShape(18.sdp(su)),
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            disabledTextColor = Color.White,
                            focusedBorderColor = Color(0xFF8B7DFF),
                            unfocusedBorderColor = Color(0xFF5A5A60),
                            focusedContainerColor = Color(0xFF2C2C2E),
                            unfocusedContainerColor = Color(0xFF2C2C2E),
                            disabledContainerColor = Color(0xFF2C2C2E),
                            cursorColor = Color.White,
                            focusedPlaceholderColor = Color(0xFF8E8E93),
                            unfocusedPlaceholderColor = Color(0xFF8E8E93)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (renameTarget != null) {
            CompactDialog(
                title = "重命名歌单",
                onDismissRequest = { renameTarget = null },
                sx = sx,
                sy = sy,
                su = su,
                confirmText = "保存",
                onConfirm = {
                    val target = renameTarget
                    if (target != null && renameText.isNotBlank()) {
                        onRenamePlaylist(target.id, renameText)
                    }
                    renameTarget = null
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.ydp(sy))) {
                    OutlinedTextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = (28 * su).sp,
                            lineHeight = (34 * su).sp,
                            color = Color.White
                        ),
                        placeholder = {
                            Text(
                                "歌单名称",
                                fontSize = (28 * su).sp,
                                color = Color(0xFF8E8E93)
                            )
                        },
                        shape = RoundedCornerShape(18.sdp(su)),
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            disabledTextColor = Color.White,
                            focusedBorderColor = Color(0xFF8B7DFF),
                            unfocusedBorderColor = Color(0xFF5A5A60),
                            focusedContainerColor = Color(0xFF2C2C2E),
                            unfocusedContainerColor = Color(0xFF2C2C2E),
                            disabledContainerColor = Color(0xFF2C2C2E),
                            cursorColor = Color.White,
                            focusedPlaceholderColor = Color(0xFF8E8E93),
                            unfocusedPlaceholderColor = Color(0xFF8E8E93)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlaylistTile(
    playlist: Playlist,
    isSystem: Boolean,
    deleteMode: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onDelete: () -> Unit,
    onRename: () -> Unit,
    sy: Float,
    su: Float
) {
    Box {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(18.sdp(su)))
                .background(Color(0xFF1B1B1F))
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongPress,
                    onDoubleClick = {
                        if (!isSystem) onRename()
                    }
                )
                .padding(16.sdp(su))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (playlist.id) {
                        "favorites" -> Icons.Filled.Favorite
                        "history" -> Icons.Filled.History
                        else -> Icons.Filled.MusicNote
                    },
                    contentDescription = null,
                    tint = Color(0xFF7B6DFF),
                    modifier = Modifier.size(144.sdp(su))
                )
            }
            Spacer(modifier = Modifier.height(24.ydp(sy)))
            Text(
                text = playlist.name,
                color = Color.White,
                fontSize = (36 * su).sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(8.ydp(sy)))
            Text(
                text = "${playlist.total}首",
                color = Color(0xFF8E8E93),
                fontSize = (26 * su).sp
            )
        }

        if (deleteMode && !isSystem) {
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.sdp(su))
                    .size(60.sdp(su))
                    .clip(CircleShape)
                    .background(Color.Red)
            ) {
                Icon(Icons.Filled.Close, contentDescription = "删除", tint = Color.White, modifier = Modifier.size(36.sdp(su)))
            }
        }
    }
}

/**
 * 「我的下载」入口卡片（占满整行）。
 * 显示已下载数量；有任务在跑时额外显示"正在下载 N 首"。
 */
@Composable
private fun DownloadsEntryTile(
    downloadCount: Int,
    activeDownloadCount: Int,
    onClick: () -> Unit,
    sx: Float,
    sy: Float,
    su: Float
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.sdp(su)))
            .background(Color(0xFF1B1B1F))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.xdp(sx), vertical = 18.ydp(sy)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.Download,
            contentDescription = "我的下载",
            tint = Color(0xFF7B6DFF),
            modifier = Modifier.size(72.sdp(su))
        )
        Spacer(modifier = Modifier.width(16.xdp(sx)))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "我的下载",
                color = Color.White,
                fontSize = (36 * su).sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.ydp(sy)))
            Text(
                text = if (activeDownloadCount > 0) {
                    "正在下载 $activeDownloadCount 首 · 已下载 $downloadCount 首"
                } else {
                    "已下载 $downloadCount 首"
                },
                color = if (activeDownloadCount > 0) Color(0xFF7B6DFF) else Color(0xFF8E8E93),
                fontSize = (26 * su).sp
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AddPlaylistTile(onClick: () -> Unit, sy: Float, su: Float) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(18.sdp(su)))
            .background(Color(0xFF1B1B1F))
            .combinedClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "新建歌单",
                tint = Color(0xFF7B6DFF),
                modifier = Modifier.size(140.sdp(su))
            )
            Spacer(modifier = Modifier.height(16.ydp(sy)))
            Text("新增歌单", color = Color.White, fontSize = (32 * su).sp)
        }
    }
}

@Composable
private fun BannerCarousel(sx: Float, sy: Float, su: Float) {
    val bannerResIds = listOf(R.drawable.banner_1, R.drawable.banner_2)
    var currentIndex by remember { mutableIntStateOf(0) }

    // 3秒自动切换
    LaunchedEffect(currentIndex) {
        delay(3000)
        currentIndex = (currentIndex + 1) % bannerResIds.size
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1080f / 720f)
            .clip(RoundedCornerShape(12.sdp(su))),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = bannerResIds[currentIndex]),
            contentDescription = "轮播图${currentIndex + 1}",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        // 指示器（底部居中）
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.ydp(sy)),
            horizontalArrangement = Arrangement.spacedBy(8.xdp(sx))
        ) {
            bannerResIds.forEachIndexed { index, _ ->
                Box(
                    modifier = Modifier
                        .size(width = if (index == currentIndex) 20.xdp(sx) else 8.xdp(sx), height = 8.ydp(sy))
                        .clip(CircleShape)
                        .background(
                            if (index == currentIndex) Color(0xFF7B6DFF) else Color(0x80FFFFFF)
                        )
                )
            }
        }
    }
}
