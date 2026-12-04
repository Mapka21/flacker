package com.marco.audiopro.ui.screens

import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import com.marco.audiopro.ui.theme.Mono
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.marco.audiopro.core.LocalApp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.marco.audiopro.data.CustomCovers
import com.marco.audiopro.ui.components.CoverEditButton
import com.marco.audiopro.ui.components.DownloadButton
import com.marco.audiopro.ui.components.LikedCover
import com.marco.audiopro.ui.components.ScreenBackButton
import com.marco.audiopro.ui.components.ErrorBox
import com.marco.audiopro.ui.components.PlayActions
import com.marco.audiopro.ui.components.TrackRow
import com.marco.audiopro.ui.components.formatDuration
import com.marco.audiopro.ui.openAlbum
import com.marco.audiopro.ui.theme.Display
import com.marco.audiopro.ui.components.songsLabel
import com.marco.audiopro.ui.theme.Hifi

@Composable
fun LikedScreen(nav: NavController) {
    val c = LocalApp.current
    val songs by c.likes.songs.collectAsState()
    val playback by c.player.state.collectAsState()
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableStateOf(0) }
    LaunchedEffect(attempt) { runCatching { c.likes.refresh() }.onFailure { error = it.message } }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Box {
                // Fondo: la portada de "Me gusta" enorme y difuminada, desvaneciéndose hacia abajo.
                Box(
                    Modifier.matchParentSize().clipToBounds()
                        .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(Brush.verticalGradient(0f to Color.Black, 0.55f to Color.Black.copy(alpha = 0.6f), 1f to Color.Transparent), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
                        },
                ) {
                    Box(Modifier.fillMaxSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f; alpha = 0.7f }.then(if (com.marco.audiopro.platform.supportsBlur) Modifier.blur(90.dp) else Modifier)) {
                        LikedCover(Modifier.fillMaxSize(), corner = 0.dp)
                    }
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))
                }
                Column(Modifier.statusBarsPadding()) {
                    ScreenBackButton(nav)
                    Row(Modifier.padding(start = 28.dp, end = 28.dp, top = 12.dp), verticalAlignment = Alignment.Bottom) {
                        Box(Modifier.shadow(32.dp, RoundedCornerShape(16.dp))) {
                            LikedCover(Modifier.size(if (c.isDesktop) 220.dp else 140.dp), corner = 16.dp)
                            CoverEditButton(CustomCovers.LIKED, Modifier.align(Alignment.BottomEnd).padding(8.dp))
                        }
                        Spacer(Modifier.width(if (c.isDesktop) 28.dp else 16.dp))
                        Column {
                            Text("PLAYLIST", style = Mono.copy(color = Color.White.copy(alpha = 0.7f), letterSpacing = 1.2.sp))
                            Text("Me gusta", style = Display.copy(fontSize = if (c.isDesktop) 52.sp else 34.sp, letterSpacing = (-1).sp, color = Color.White))
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "${songsLabel(songs.size)} · ${formatDuration(songs.sumOf { it.duration ?: 0 })}",
                                fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    PlayActions(
                        onPlay = { c.player.play(songs) }, onShuffle = { c.player.play(songs, shuffle = true) },
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 18.dp),
                    ) { DownloadButton(songs) }
                }
            }
        }
        if (songs.isEmpty() && error != null) {
            item { Box(Modifier.height(300.dp)) { ErrorBox(error!!, { error = null; attempt++ }) } }
        } else if (songs.isEmpty() && c.likes.loaded) {
            item {
                Text(
                    "Todavía no tienes canciones con me gusta. Toca el ♥ en el reproductor o en el menú de cualquier canción.",
                    color = Hifi.TextDim, fontSize = 14.sp, modifier = Modifier.padding(24.dp),
                )
            }
        }
        itemsIndexed(songs, key = { _, s -> s.id }) { i, s ->
            TrackRow(
                s, null, playback.current?.id == s.id, { c.player.play(songs, i) },
                showCover = true, showFormat = true, onGoToAlbum = { s.albumId?.let(nav::openAlbum) },
            )
        }
    }
}
