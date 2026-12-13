package com.binke.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.binke.music.data.model.Song
import com.binke.music.download.DownloadEntry
import com.binke.music.ui.components.DownloadButton
import com.binke.music.ui.util.BASE_HEIGHT_DP
import com.binke.music.ui.util.BASE_WIDTH_DP
import com.binke.music.ui.util.sdp
import com.binke.music.ui.util.xdp
import com.binke.music.ui.util.ydp

@Composable
fun SearchScreen(
    query: String,
    searchResults: List<Song>,
    suggestions: List<String>,
    searchHistory: List<String>,
    isSearching: Boolean,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onSongClick: (Song) -> Unit,
    onBack: () -> Unit,
    showSearchBar: Boolean = true,
    downloadMap: Map<String, DownloadEntry> = emptyMap(),
    onDownload: (Song) -> Unit = {},
    onCancelDownload: (String) -> Unit = {}
) {
    val cfg = LocalConfiguration.current
    val sx = cfg.screenWidthDp / BASE_WIDTH_DP
    val sy = cfg.screenHeightDp / BASE_HEIGHT_DP
    val su = (sx + sy) / 2f

    var inputText by remember { mutableStateOf(query) }

    LaunchedEffect(query) {
        inputText = query
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (showSearchBar) {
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

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.sdp(su))
                        .background(Color(0xFF2A2A2A), RoundedCornerShape(16.sdp(su)))
                        .padding(horizontal = 14.xdp(sx)),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Search, "搜索", modifier = Modifier.size(20.sdp(su)), tint = Color.Gray)
                        Spacer(modifier = Modifier.width(10.xdp(sx)))
                        BasicTextField(
                            value = inputText,
                            onValueChange = {
                                inputText = it
                                onQueryChange(it)
                            },
                            textStyle = TextStyle(color = Color.White, fontSize = (16 * su).sp),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            decorationBox = { innerTextField ->
                                if (inputText.isEmpty()) {
                                    Text("搜索歌手、歌曲、专辑", color = Color(0xFF77777C), fontSize = (16 * su).sp)
                                }
                                innerTextField()
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.xdp(sx)))

                Box(
                    modifier = Modifier
                        .height(48.sdp(su))
                        .clip(RoundedCornerShape(16.sdp(su)))
                        .background(Color(0xFF6B5BFF))
                        .clickable { onSearch(inputText) }
                        .padding(horizontal = 20.xdp(sx)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "搜索",
                        color = Color.White,
                        fontSize = (16 * su).sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
            }

            when {
                isSearching -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color.White)
                    }
                }

                searchResults.isNotEmpty() -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.xdp(sx), 16.ydp(sy)),
                        verticalArrangement = Arrangement.spacedBy(12.ydp(sy))
                    ) {
                        items(searchResults) { song ->
                            SearchResultItem(
                                song = song,
                                onClick = { onSongClick(song) },
                                sx = sx, sy = sy, su = su,
                                downloadEntry = downloadMap[song.id],
                                onDownload = { onDownload(song) },
                                onCancelDownload = { onCancelDownload(song.id) }
                            )
                        }
                        item {
                            Text(
                                text = "共 ${searchResults.size} 条结果",
                                color = Color(0xFF8E8E93),
                                fontSize = (28 * su).sp,
                                modifier = Modifier.padding(vertical = 8.ydp(sy))
                            )
                        }
                    }
                }

                suggestions.isNotEmpty() && inputText.isNotEmpty() -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.xdp(sx), 16.ydp(sy))
                    ) {
                        items(suggestions) { suggestion ->
                            ListItem(
                                headlineContent = { Text(suggestion, color = Color.White, fontSize = (32 * su).sp) },
                                leadingContent = {
                                    Icon(Icons.Filled.Search, null, tint = Color.Gray, modifier = Modifier.size(48.sdp(su)))
                                },
                                modifier = Modifier.clickable { onSearch(suggestion) }
                            )
                        }
                    }
                }

                searchHistory.isNotEmpty() -> {
                    Column(modifier = Modifier.padding(16.sdp(su))) {
                        Text("搜索历史", color = Color.White, fontSize = (36 * su).sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(16.ydp(sy)))
                        searchHistory.filter { it.isNotBlank() }.forEach { history ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.sdp(su)))
                                    .background(Color(0xFF1D1D21))
                                    .clickable { onSearch(history) }
                                    .padding(horizontal = 14.xdp(sx), vertical = 12.ydp(sy))
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.History, null, tint = Color.Gray, modifier = Modifier.size(40.sdp(su)))
                                    Spacer(modifier = Modifier.width(12.xdp(sx)))
                                    Text(history, color = Color.White, fontSize = (30 * su).sp)
                                }
                            }
                            Spacer(modifier = Modifier.height(8.ydp(sy)))
                        }
                    }
                }

                else -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("输入关键词搜索歌曲", color = Color.Gray, fontSize = (36 * su).sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultItem(
    song: Song,
    onClick: () -> Unit,
    sx: Float,
    sy: Float,
    su: Float,
    downloadEntry: DownloadEntry? = null,
    onDownload: () -> Unit = {},
    onCancelDownload: () -> Unit = {}
) {
    val coverSize = 120.sdp(su)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.sdp(su)))
            .background(Color(0xFF1D1D21))
            .clickable(onClick = onClick)
            .padding(14.sdp(su)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = song.pic.ifEmpty { "https://via.placeholder.com/100/171717/F1F1F1?text=BinKe" },
            contentDescription = null,
            modifier = Modifier
                .size(coverSize)
                .clip(RoundedCornerShape(10.sdp(su))),
            contentScale = ContentScale.Crop
        )

        Spacer(modifier = Modifier.width(16.xdp(sx)))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.name,
                color = Color.White,
                fontSize = (36 * su).sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.ydp(sy)))
            Text(
                text = song.artist,
                color = Color(0xFFBDBDBD),
                fontSize = (28 * su).sp,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.ydp(sy)))
            Text(
                text = "${song.quality} · ${song.album.ifBlank { "未知专辑" }}",
                color = Color(0xFF8E8E93),
                fontSize = (26 * su).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = song.durationText,
                color = Color(0xFFBDBDBD),
                fontSize = (28 * su).sp
            )
            Spacer(modifier = Modifier.height(6.ydp(sy)))
            DownloadButton(
                entry = downloadEntry,
                su = su,
                sizeDp = 56f,
                tint = Color(0xFFBDBDBD),
                onDownload = onDownload,
                onCancel = onCancelDownload
            )
        }
    }
}
