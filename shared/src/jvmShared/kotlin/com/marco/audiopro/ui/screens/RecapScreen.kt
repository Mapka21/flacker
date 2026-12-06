package com.marco.audiopro.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.marco.audiopro.core.LocalApp
import com.marco.audiopro.data.ListenData
import com.marco.audiopro.data.ListenStats
import com.marco.audiopro.data.Recap
import com.marco.audiopro.data.RecapPeriod
import com.marco.audiopro.ui.components.ArrowRow
import com.marco.audiopro.ui.components.CoverArt
import com.marco.audiopro.ui.components.GlassChip
import com.marco.audiopro.ui.components.RecapShareDialog
import com.marco.audiopro.ui.components.bouncyClick
import com.marco.audiopro.ui.components.ScreenBackButton
import com.marco.audiopro.ui.components.appear
import com.marco.audiopro.ui.components.rememberCountUp
import com.marco.audiopro.ui.theme.Display
import com.marco.audiopro.ui.theme.Hifi
import com.marco.audiopro.ui.theme.Mono

private fun hours(secs: Long): String { val m = secs / 60; return if (m >= 60) "${m / 60} h ${m % 60} min" else "$m min" }

/**
 * "Tu resumen", tipo Wrapped pero de la semana o del mes (tú eliges): horas, canciones y días,
 * tu artista número uno, el collage de tus 9 discos más escuchados (como el de Last.fm) y tus tops.
 * Todo sale del registro de escuchas de Flacker.
 */
@Composable
fun RecapScreen(nav: NavController) {
    val c = LocalApp.current
    val data = c.listenStats?.data?.collectAsState()?.value ?: ListenData()
    var period by rememberSaveable { mutableStateOf(RecapPeriod.WEEK) }
    val recap = remember(data, period) { ListenStats.recap(data, period) }
    var sharing by remember { mutableStateOf(false) }
    if (sharing) RecapShareDialog(recap) { sharing = false }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > 760.dp
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF5B2A86).copy(alpha = 0.65f), Color.Transparent)))) {
                    Column(Modifier.statusBarsPadding().padding(bottom = 10.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            ScreenBackButton(nav)
                            Spacer(Modifier.weight(1f))
                            if (recap.plays > 0) Row(
                                Modifier.padding(end = 20.dp).clip(RoundedCornerShape(50)).background(Color.White)
                                    .bouncyClick { sharing = true }.padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Default.IosShare, null, tint = Color.Black, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Compartir", color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Column(Modifier.padding(horizontal = 24.dp)) {
                            Text("TU RESUMEN", style = Mono.copy(color = Color.White.copy(alpha = 0.7f), letterSpacing = 1.4.sp))
                            Text(recap.title, style = Display.copy(fontSize = if (wide) 44.sp else 30.sp, color = Color.White, letterSpacing = (-0.8).sp))
                        }
                        Spacer(Modifier.height(12.dp))
                        ArrowRow(contentPadding = PaddingValues(horizontal = 20.dp), spacing = 8.dp, arrowsOffset = 0.dp) {
                            items(RecapPeriod.entries.size) { i ->
                                val p = RecapPeriod.entries[i]
                                GlassChip(p.label, p == period) { period = p }
                            }
                        }
                    }
                }
            }
            item {
                AnimatedContent(recap, transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(140)) }, label = "recap") { r ->
                    if (r.plays == 0) {
                        Text(
                            "Todavía no hay escuchas en este periodo. Pon música y aquí se va armando tu resumen.",
                            color = Hifi.TextDim, fontSize = 15.sp, modifier = Modifier.padding(24.dp),
                        )
                    } else RecapBody(r, wide)
                }
            }
        }
    }
}

@Composable
private fun RecapBody(r: Recap, wide: Boolean) {
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
        Spacer(Modifier.height(4.dp))
        // Los tres números grandes.
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BigNumber("Escuchaste", hours(rememberCountUp(r.secs, 1200)), Color(0xFF3A2A73), Modifier.weight(1f))
            BigNumber("Canciones", "${rememberCountUp(r.plays.toLong(), 1000)}", Color(0xFF184A4A), Modifier.weight(1f))
            BigNumber("Días con música", "${r.activeDays}", Color(0xFF7A3E10), Modifier.weight(1f))
        }
        // Tu artista número uno.
        r.topArtists.firstOrNull()?.let { (name, secs) ->
            Row(
                Modifier.appear(1).fillMaxWidth().clip(RoundedCornerShape(26.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF8A2D6B), Color(0xFF2A1238)))).padding(22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverArt(r.artistCovers[name], Modifier.size(if (wide) 120.dp else 86.dp).shadow(20.dp, CircleShape), size = 400, corner = 200.dp)
                Spacer(Modifier.width(20.dp))
                Column {
                    Text("TU ARTISTA #1", style = Mono.copy(color = Color.White.copy(alpha = 0.75f), letterSpacing = 1.2.sp))
                    Text(name, style = Display.copy(fontSize = if (wide) 40.sp else 28.sp, color = Color.White), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(hours(secs) + " con su música", fontSize = 14.sp, color = Color.White.copy(alpha = 0.8f))
                }
            }
        }
        // Collage 3×3 de tus discos, como el de Last.fm.
        if (r.topAlbums.isNotEmpty()) {
            Column {
                Text("Tu collage", style = Display.copy(fontSize = 22.sp))
                Text("Tus discos más escuchados", fontSize = 12.sp, color = Hifi.TextDim)
                Spacer(Modifier.height(12.dp))
                Column(Modifier.fillMaxWidth(if (wide) 0.6f else 1f).shadow(20.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp))) {
                    (0 until 3).forEach { row ->
                        Row {
                            (0 until 3).forEach { col ->
                                val i = row * 3 + col
                                val a = r.topAlbums.getOrNull(i)
                                Box(Modifier.weight(1f).aspectRatio(1f).appear(i).background(Color.White.copy(alpha = 0.04f))) {
                                    if (a != null) {
                                        CoverArt(a.first.cover, Modifier.fillMaxSize(), size = 300, corner = 0.dp)
                                        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f)))).padding(8.dp)) {
                                            Column {
                                                Text("${i + 1}. ${a.first.title}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(a.first.artist ?: "", fontSize = 10.sp, color = Color.White.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        // Tops: canciones y artistas.
        val songs = @Composable { m: Modifier ->
            Column(m) {
                Text("Tus canciones", style = Display.copy(fontSize = 22.sp))
                Spacer(Modifier.height(8.dp))
                r.topSongs.forEachIndexed { i, (s, plays) ->
                    Row(Modifier.appear(i).fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", style = Mono.copy(color = Hifi.TextFaint), modifier = Modifier.width(26.dp))
                        CoverArt(s.cover, Modifier.size(44.dp), size = 120, corner = 8.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(s.artist ?: "", fontSize = 12.sp, color = Hifi.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(if (plays == 1) "1 vez" else "$plays veces", style = Mono.copy(color = Hifi.TextDim, fontSize = 10.sp))
                    }
                }
            }
        }
        val artists = @Composable { m: Modifier ->
            Column(m) {
                Text("Tus artistas", style = Display.copy(fontSize = 22.sp))
                Spacer(Modifier.height(8.dp))
                r.topArtists.forEachIndexed { i, (name, secs) ->
                    Row(Modifier.appear(i).fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", style = Mono.copy(color = Hifi.TextFaint), modifier = Modifier.width(26.dp))
                        CoverArt(r.artistCovers[name], Modifier.size(44.dp), size = 120, corner = 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(hours(secs), style = Mono.copy(color = Hifi.TextDim, fontSize = 10.sp))
                    }
                }
            }
        }
        if (wide) Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) { songs(Modifier.weight(1f)); artists(Modifier.weight(1f)) }
        else { songs(Modifier.fillMaxWidth()); artists(Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun BigNumber(label: String, value: String, color: Color, modifier: Modifier) {
    Column(
        modifier.appear(0).clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(color, Color.Black.copy(alpha = 0.4f).compositeOverSafe(color)))).padding(18.dp),
    ) {
        Text(label.uppercase(), style = Mono.copy(color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp, letterSpacing = 1.sp))
        Spacer(Modifier.height(6.dp))
        Text(value, style = Display.copy(fontSize = 26.sp, color = Color.White), maxLines = 1)
    }
}

private fun Color.compositeOverSafe(base: Color): Color = androidx.compose.ui.graphics.lerp(base, Color.Black, alpha)
