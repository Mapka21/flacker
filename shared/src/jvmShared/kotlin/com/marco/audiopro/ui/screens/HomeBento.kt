package com.marco.audiopro.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil3.compose.LocalPlatformContext
import com.marco.audiopro.core.LocalApp
import com.marco.audiopro.data.ListenStats
import com.marco.audiopro.data.ListenSummary
import com.marco.audiopro.data.subsonic.Album
import com.marco.audiopro.ui.LikedRoute
import com.marco.audiopro.ui.components.CoverArt
import com.marco.audiopro.ui.components.LikedCover
import com.marco.audiopro.ui.components.bouncyClick
import com.marco.audiopro.ui.components.coverColors
import com.marco.audiopro.ui.components.rememberCountUp
import com.marco.audiopro.ui.components.rememberGrow
import com.marco.audiopro.ui.openPlaylist
import com.marco.audiopro.ui.theme.Display
import com.marco.audiopro.ui.theme.Hifi
import com.marco.audiopro.ui.theme.Mono
import kotlinx.coroutines.launch

/** Colores propios de cada tarjeta del mosaico (como los de Sosu: cada una con su tono). */
private val MonthColor = Color(0xFF3A2A73)
private val StreakColor = Color(0xFF7A3E10)
private val MixesColor = Color(0xFF184A4A)
private val ListsColor = Color(0xFF4A1F3D)

/**
 * El Inicio como mosaico: tarjetas de distintos tamaños que encajan. Ancho: "Sonando ahora" grande
 * con tus números a un lado, y abajo sin escuchar, mixes y playlists. Angosto: se apilan.
 */
@Composable
fun HomeBento(
    nav: NavController, width: Dp, unheard: List<Album>, fallback: Album?, onPlayAlbum: (String) -> Unit,
) {
    val c = LocalApp.current
    val data = c.listenStats?.data?.collectAsState()?.value
    val sum = remember(data) { data?.let { ListenStats.summarize(it) } }
    val gap = 16.dp
    val pad = Modifier.padding(horizontal = 16.dp)
    if (width > 980.dp) {
        Column(pad, verticalArrangement = Arrangement.spacedBy(gap)) {
            Row(Modifier.height(250.dp), horizontalArrangement = Arrangement.spacedBy(gap)) {
                NowPlayingHero(nav, true, fallback, { fallback?.let { onPlayAlbum(it.id) } }, Modifier.weight(2f).enter(0))
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                    MonthTile(sum, Modifier.weight(1f).fillMaxWidth().enter(1)) { nav.navigate(com.marco.audiopro.ui.RecapRoute) }
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        StreakTile(sum, Modifier.weight(1f).fillMaxHeight().enter(2)) { nav.navigate(com.marco.audiopro.ui.RecapRoute) }
                        TopArtistTile(sum, Modifier.weight(1f).fillMaxHeight().enter(3)) { nav.navigate(com.marco.audiopro.ui.RecapRoute) }
                    }
                }
            }
            Row(Modifier.height(380.dp), horizontalArrangement = Arrangement.spacedBy(gap)) {
                BentoTile(Modifier.weight(1.3f).fillMaxHeight().enter(4)) {
                    UnheardPanel(unheard, columns = 3, nav, onPlay = { onPlayAlbum(it.id) }, modifier = Modifier.fillMaxSize())
                }
                MixesTile(nav, Modifier.weight(1f).fillMaxHeight().enter(5))
                PlaylistsTile(nav, Modifier.weight(1f).fillMaxHeight().enter(6))
            }
        }
    } else {
        Column(pad, verticalArrangement = Arrangement.spacedBy(gap)) {
            NowPlayingHero(nav, width > 600.dp, fallback, { fallback?.let { onPlayAlbum(it.id) } }, Modifier.fillMaxWidth().enter(0))
            Row(Modifier.height(150.dp), horizontalArrangement = Arrangement.spacedBy(gap)) {
                MonthTile(sum, Modifier.weight(1.4f).fillMaxHeight().enter(1)) { nav.navigate(com.marco.audiopro.ui.RecapRoute) }
                StreakTile(sum, Modifier.weight(1f).fillMaxHeight().enter(2)) { nav.navigate(com.marco.audiopro.ui.RecapRoute) }
            }
            Row(Modifier.height(170.dp), horizontalArrangement = Arrangement.spacedBy(gap)) {
                TopArtistTile(sum, Modifier.weight(1f).fillMaxHeight().enter(3)) { nav.navigate(com.marco.audiopro.ui.RecapRoute) }
                PlaylistsTile(nav, Modifier.weight(1f).fillMaxHeight().enter(4), compact = true)
            }
            if (unheard.isNotEmpty()) BentoTile(Modifier.fillMaxWidth().height(380.dp).enter(5)) {
                UnheardPanel(unheard, columns = 3, nav, onPlay = { onPlayAlbum(it.id) }, modifier = Modifier.fillMaxSize())
            }
            MixesTile(nav, Modifier.fillMaxWidth().height(210.dp).enter(6))
        }
    }
}

/** Contenedor de una tarjeta: esquinas grandes, su color en degradado (o vidrio) y relleno. */
@Composable
private fun BentoTile(modifier: Modifier, color: Color? = null, onClick: (() -> Unit)? = null, content: @Composable BoxScope.() -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier.clip(shape)
            .background(
                if (color != null) Brush.linearGradient(listOf(lerp(color, Color.White, 0.08f), lerp(color, Color.Black, 0.35f)))
                else Brush.linearGradient(listOf(Color.White.copy(alpha = 0.07f), Color.White.copy(alpha = 0.03f))),
            )
            .then(if (onClick != null) Modifier.bouncyClick(onClick = onClick) else Modifier)
            .padding(18.dp),
        content = content,
    )
}

@Composable
private fun Kicker(text: String) = Text(text, style = Mono.copy(color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp, letterSpacing = 1.2.sp))

/** "Este mes": horas que cuentan hacia arriba, canciones y barras de los últimos 14 días. */
@Composable
private fun MonthTile(s: ListenSummary?, modifier: Modifier, onClick: () -> Unit) {
    BentoTile(modifier, MonthColor, onClick) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                Kicker("ESTE MES")
                if (s == null || s.monthPlays == 0) {
                    Text("Pon algo y aquí verás tus horas", fontSize = 14.sp, color = Color.White.copy(alpha = 0.8f))
                } else {
                    Column {
                        val mins = rememberCountUp(s.monthSecs / 60, 1100)
                        Text(if (mins >= 60) "${mins / 60} h ${mins % 60} min" else "$mins min", style = Display.copy(fontSize = 28.sp, color = Color.White, letterSpacing = (-0.6).sp), maxLines = 1)
                        Text("${s.monthPlays} canciones", fontSize = 12.sp, color = Color.White.copy(alpha = 0.75f))
                    }
                }
            }
            if (s != null && s.monthPlays > 0) {
                val grow by rememberGrow(900)
                val max = (s.last14.maxOrNull() ?: 0L).coerceAtLeast(1L)
                Row(Modifier.width(110.dp).fillMaxHeight(0.7f), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
                    s.last14.forEachIndexed { i, v ->
                        val t = ((grow * 18f - i) / 4f).coerceIn(0f, 1f)
                        Box(
                            Modifier.weight(1f).fillMaxHeight(((v.toFloat() / max).coerceAtLeast(0.05f) * t).coerceAtLeast(0.01f))
                                .clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = if (i == s.last14.lastIndex) 0.95f else 0.45f)),
                        )
                    }
                }
            }
        }
    }
}

/** Racha: días seguidos escuchando, con tu récord. */
@Composable
private fun StreakTile(s: ListenSummary?, modifier: Modifier, onClick: () -> Unit) {
    BentoTile(modifier, StreakColor, onClick) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocalFireDepartment, null, tint = Color(0xFFFFB347), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp)); Kicker("RACHA")
            }
            val days = s?.streak ?: 0
            Column {
                Text(if (days == 1) "1 día" else "$days días", style = Display.copy(fontSize = 26.sp, color = Color.White), maxLines = 1)
                if ((s?.bestStreak ?: 0) > days) Text("Récord: ${s!!.bestStreak}", fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
            }
        }
    }
}

/** Tu artista del mes, con su portada y su color. */
@Composable
private fun TopArtistTile(s: ListenSummary?, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalApp.current
    val ctx = LocalPlatformContext.current
    var tint by remember(s?.topArtistCover) { mutableStateOf<Color?>(null) }
    LaunchedEffect(s?.topArtistCover) { s?.topArtistCover?.let { coverColors(ctx, c.api, it)?.let { cc -> tint = lerp(cc.accent, Color.Black, 0.35f) } } }
    val color by animateColorAsState(tint ?: Color(0xFF2C2C34), tween(600), label = "artistTile")
    BentoTile(modifier, color, onClick) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Kicker("TU ARTISTA DEL MES")
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (s?.topArtistCover != null) {
                    CoverArt(s.topArtistCover, Modifier.size(38.dp).shadow(8.dp, CircleShape), size = 120, corner = 38.dp)
                    Spacer(Modifier.width(10.dp))
                }
                Text(s?.topArtist ?: "Todavía nadie", style = Display.copy(fontSize = 18.sp, color = Color.White), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Mixes para ti: tus 4 géneros más fuertes; un toque y suena el mix. */
@Composable
private fun MixesTile(nav: NavController, modifier: Modifier) {
    val c = LocalApp.current
    val scope = rememberCoroutineScope()
    val gs = c.genres.state.collectAsState().value.genres.take(4)
    BentoTile(modifier, MixesColor) {
        Column(Modifier.fillMaxSize()) {
            Kicker("MIXES PARA TI")
            Spacer(Modifier.height(12.dp))
            if (gs.isEmpty()) Text("Leyendo tus géneros…", fontSize = 13.sp, color = Color.White.copy(alpha = 0.75f))
            gs.chunked(2).forEach { row ->
                Row(Modifier.weight(1f).padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { g -> MixCard(g, Modifier.weight(1f).fillMaxHeight()) { scope.launch { runCatching { genreMix(c, g) }.onSuccess { if (it.isNotEmpty()) c.player.play(it) } } } }
                    if (row.size < 2) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * Un mix como los "Daily Mix": collage de 4 portadas del género a sangre, oscurecido hacia abajo,
 * con su nombre grande y un botón de play que crece al pasar el mouse.
 */
@Composable
private fun MixCard(g: com.marco.audiopro.data.meta.GenreEntry, modifier: Modifier, onPlay: () -> Unit) {
    val hover = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val lift by androidx.compose.animation.core.animateFloatAsState(if (hovered) 1f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 500f), label = "mix")
    Box(
        modifier.clip(RoundedCornerShape(16.dp)).hoverable(hover).bouncyClick(onClick = onPlay),
    ) {
        // Collage 2×2 (o la que haya).
        val cs = g.covers.take(4)
        Column(Modifier.fillMaxSize().graphicsLayer { val s = 1f + 0.05f * lift; scaleX = s; scaleY = s }) {
            (0 until 2).forEach { r ->
                Row(Modifier.weight(1f)) {
                    (0 until 2).forEach { col ->
                        CoverArt(cs.getOrNull((r * 2 + col) % cs.size.coerceAtLeast(1)), Modifier.weight(1f).fillMaxHeight(), size = 160, corner = 0.dp)
                    }
                }
            }
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.05f), 0.55f to Color.Black.copy(alpha = 0.35f), 1f to Color.Black.copy(alpha = 0.85f))))
        Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
            Text("MIX", style = Mono.copy(color = Color.White.copy(alpha = 0.7f), fontSize = 9.sp, letterSpacing = 1.4.sp))
            Text(g.name, style = Display.copy(fontSize = 17.sp, color = Color.White, lineHeight = 19.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Box(
            Modifier.align(Alignment.BottomEnd).padding(10.dp).size(34.dp).graphicsLayer { val s = 0.9f + 0.2f * lift; scaleX = s; scaleY = s; alpha = 0.75f + 0.25f * lift }
                .shadow(10.dp, CircleShape).clip(CircleShape).background(Color.White),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Default.PlayArrow, "Poner el mix", tint = Color.Black, modifier = Modifier.size(20.dp)) }
    }
}


/** Tus playlists: Me gusta y las primeras, a un toque. */
@Composable
private fun PlaylistsTile(nav: NavController, modifier: Modifier, compact: Boolean = false) {
    val c = LocalApp.current
    val lists by c.playlists.lists.collectAsState()
    val liked by c.likes.songs.collectAsState()
    BentoTile(modifier, ListsColor) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Kicker("TUS PLAYLISTS")
            Spacer(Modifier.height(2.dp))
            @Composable
            fun Line(name: String, sub: String, onClick: () -> Unit, art: @Composable () -> Unit) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).bouncyClick(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(38.dp).clip(RoundedCornerShape(8.dp))) { art() }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(sub, fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f), maxLines = 1)
                    }
                }
            }
            Line("Me gusta", "${liked.size} canciones", { nav.navigate(LikedRoute) }) { LikedCover(Modifier.fillMaxSize(), corner = 8.dp) }
            lists.take(if (compact) 1 else 4).forEach { p ->
                Line(p.name, "${p.songCount ?: 0} canciones", { nav.openPlaylist(p.id) }) {
                    CoverArt(p.coverArt, Modifier.fillMaxSize(), size = 120, corner = 8.dp, customKey = com.marco.audiopro.data.CustomCovers.playlist(p.id))
                }
            }
        }
    }
}
