package com.binke.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.binke.music.download.DownloadEntry
import com.binke.music.download.DownloadState
import com.binke.music.ui.util.sdp

/**
 * 下载按钮（搜索列表 / 播放列表每一行的时长旁边共用）。
 *
 * 三态：
 * - 未下载：下载箭头
 * - 下载中/排队：环形进度，点击取消
 * - 已下载：对勾
 *
 * sizeDp 为基准尺寸，实际尺寸 = sizeDp * su。
 */
@Composable
fun DownloadButton(
    entry: DownloadEntry?,
    su: Float,
    sizeDp: Float = 48f,
    tint: Color = Color(0xFF8E8E93),
    onDownload: () -> Unit,
    onCancel: () -> Unit
) {
    val state = entry?.state
    val boxSize = sizeDp.sdp(su)
    val iconSize = (sizeDp * 0.62f).sdp(su)

    when (state) {
        DownloadState.DOWNLOADING, DownloadState.QUEUED -> {
            Box(
                modifier = Modifier
                    .size(boxSize)
                    .clip(CircleShape)
                    .clickable(onClick = onCancel),
                contentAlignment = Alignment.Center
            ) {
                if (state == DownloadState.DOWNLOADING) {
                    CircularProgressIndicator(
                        progress = entry.progress,
                        color = Color(0xFF7B6DFF),
                        trackColor = Color(0xFF3A3A40),
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(boxSize)
                    )
                } else {
                    CircularProgressIndicator(
                        color = Color(0xFF7B6DFF),
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(boxSize)
                    )
                }
                Icon(
                    imageVector = Icons.Filled.Download,
                    contentDescription = "取消下载",
                    tint = Color(0xFF7B6DFF),
                    modifier = Modifier.size(iconSize)
                )
            }
        }

        DownloadState.DONE -> {
            Box(
                modifier = Modifier.size(boxSize),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "已下载",
                    tint = Color(0xFF4CD964),
                    modifier = Modifier.size(iconSize)
                )
            }
        }

        else -> {
            Box(
                modifier = Modifier
                    .size(boxSize)
                    .clip(CircleShape)
                    .clickable(onClick = onDownload),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Download,
                    contentDescription = "下载",
                    tint = tint,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}
