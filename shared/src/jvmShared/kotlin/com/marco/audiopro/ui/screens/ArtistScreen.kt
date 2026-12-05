package com.marco.audiopro.ui.screens

import com.marco.audiopro.ui.components.ArtistImage
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as rowItems
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import com.marco.audiopro.core.LocalApp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.marco.audiopro.ui.components.Load
import com.marco.audiopro.data.CustomCovers
import com.marco.audiopro.ui.components.AlbumCard
import com.marco.audiopro.ui.components.CoverEditButton
import com.marco.audiopro.ui.components.ScreenBackButton
import com.marco.audiopro.ui.components.CoverArt
import com.marco.audiopro.ui.components.LoadBox
import com.marco.audiopro.ui.components.PlayActions
import com.marco.audiopro.ui.components.SectionHeader
import com.marco.audiopro.ui.components.rememberLoad
import com.marco.audiopro.ui.openAlbum
import com.marco.audiopro.ui.openArtist
import com.marco.audiopro.ui.theme.Display
import com.marco.audiopro.ui.theme.Hifi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Composable
fun ArtistScreen(id: String, nav: NavController) {
    val c = LocalApp.current
    val scope = rememberCoroutineScope()
    val loader = rememberLoad(id) { c.api.artist(id) }
    LoadBox(loader, Modifier.statusBarsPadding()) { artist ->
        val prefs by c.settings.prefs.collectAsState()
        val metadata = rememberLoad(id to prefs.metadataLastFmKey) { c.albumInfo.artistInfo(artist) }
        val info = (metadata.state.value as? Load.Ok)?.value
        val uri = LocalUriHandler.current
        val albums = remember(artist) { artist.album.sortedByDescending { it.year ?: 0 } }
        var bioOpen by remember { mutableStateOf(false) }
        fun playAll(shuffle: Boolean) = scope.launch {
            val songs = coroutineScope { albums.map { async { c.api.album(it.id).song } }.awaitAll().flatten() }
            c.player.play(songs, shuffle = shuffle)
        }

        LazyVerticalGrid(GridCells.Adaptive(150.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                // En la PC, cabecera ancha tipo cartel (Apple Music en Mac); en el celular, casi cuadrada.
                Box(Modifier.fillMaxWidth().aspectRatio(if (c.isDesktop) 2.1f else 1.25f)) {
                    ArtistImage(artist.id, artist.name, artist.coverArt, Modifier.fillMaxSize(), size = 1200, serverUrl = artist.artistImageUrl)
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(0.35f to Color.Transparent, 1f to if (c.isDesktop) Color.Black.copy(alpha = 0.72f) else Hifi.Bg),
                        ),
                    )
                    ScreenBackButton(nav, Modifier.statusBarsPadding())
                    CoverEditButton(CustomCovers.artist(artist.id), Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(14.dp))
                    Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
                        val big = if (c.isDesktop) 58.sp else 34.sp
                        Text(artist.name, style = Display.copy(fontSize = big, lineHeight = big * 1.05f, letterSpacing = big * -0.025f, color = Color.White))
                        Text(if (albums.size == 1) "1 álbum" else "${albums.size} álbumes", color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                PlayActions(
                    onPlay = { playAll(false) }, onShuffle = { playAll(true) },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) { PopularSongs(artist.name, nav) }
            val bio = info?.biography
            if (bio != null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).animateContentSize()) {
                        Text(
                            bio, fontSize = 14.sp, lineHeight = 21.sp, color = Hifi.Text.copy(alpha = 0.85f),
                            maxLines = if (bioOpen) Int.MAX_VALUE else 4, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { bioOpen = !bioOpen },
                        )
                        info.url?.let { url ->
                            Text(info.source.label, color = Hifi.OnArt, fontSize = 12.sp,
                                modifier = Modifier.clickable { uri.openUri(url) }.padding(vertical = 4.dp))
                        }
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { SectionHeader("Discografía") }
            items(albums, key = { it.id }) { a -> AlbumCard(a, { nav.openAlbum(a.id) }, Modifier.padding(horizontal = 4.dp), nav = nav) }
            val similar = info?.similar.orEmpty()
            if (similar.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        SectionHeader("Artistas relacionados en tu biblioteca")
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            rowItems(similar, key = { it.id }) { s ->
                                Column(Modifier.width(96.dp).clickable { nav.openArtist(s.id) }, horizontalAlignment = Alignment.CenterHorizontally) {
                                    ArtistImage(s.id, s.name, s.coverArt, Modifier.size(88.dp), size = 200, corner = 44.dp)
                                    Spacer(Modifier.height(6.dp))
                                    Text(s.name, fontSize = 12.sp, maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** "Populares" del artista (Last.fm vía Navidrome), como en Spotify. */
@Composable
private fun PopularSongs(artist: String, nav: NavController) {
    val c = LocalApp.current
    val loader = rememberLoad(artist) { c.api.topSongs(artist, 10) }
    val songs = (loader.state.value as? com.marco.audiopro.ui.components.Load.Ok)?.value.orEmpty()
    val playback by c.player.state.collectAsState()
    var expanded by remember(artist) { mutableStateOf(false) }
    if (songs.isEmpty()) return
    Column {
        SectionHeader("Populares")
        val shown = if (expanded) songs else songs.take(5)
        shown.forEachIndexed { i, s ->
            com.marco.audiopro.ui.components.TrackRow(
                s, (i + 1).toString(), playback.current?.id == s.id, { c.player.play(songs, i) },
                showCover = true, showArtist = false, showFormat = true, onGoToAlbum = { s.albumId?.let(nav::openAlbum) },
            )
        }
        if (songs.size > 5) {
            Text(
                if (expanded) "Ver menos" else "Ver más", color = Hifi.OnArt, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 20.dp, top = 4.dp, bottom = 8.dp).clickable { expanded = !expanded },
            )
        }
    }
}
