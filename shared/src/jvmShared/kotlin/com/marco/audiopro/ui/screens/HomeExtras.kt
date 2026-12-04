package com.marco.audiopro.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import coil3.compose.LocalPlatformContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.marco.audiopro.core.LocalApp
import com.marco.audiopro.data.info.LfStats
import com.marco.audiopro.data.subsonic.Album
import com.marco.audiopro.ui.LastFmRoute
import com.marco.audiopro.ui.PlayerRoute
import com.marco.audiopro.ui.components.CoverArt
import com.marco.audiopro.ui.components.Load
import com.marco.audiopro.ui.components.animationFrames
import com.marco.audiopro.ui.components.bouncyClick
import com.marco.audiopro.ui.components.coverColors
import com.marco.audiopro.ui.components.glass
import com.marco.audiopro.ui.components.rememberAnimating
import com.marco.audiopro.ui.components.wheelScrollsSideways
import com.marco.audiopro.ui.components.rememberLoad
import com.marco.audiopro.ui.openAlbum
import com.marco.audiopro.ui.theme.Display
import com.marco.audiopro.ui.theme.Hifi
import com.marco.audiopro.ui.theme.Mono
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale

/**
 * Entrada en cascada: la pieza sube y aparece un poco después de la anterior ([order]), como
 * cuando se abre el Inicio de los reproductores "expresivos".
 */
fun Modifier.enter(order: Int): Modifier = composed {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, tween(520, delayMillis = order * 70, easing = FastOutSlowInEasing)) }
    graphicsLayer {
        alpha = p.value
        translationY = (1f - p.value) * 28.dp.toPx()
    }
}

/**
 * "Ahora suena" del Inicio: tarjeta con el color de la portada y un tocadiscos cuyo vinilo gira
 * mientras suena (el brazo baja al darle play). Sin nada sonando muestra [fallback] (lo último
 * que pusiste) y su botón lo reproduce.
 */
@Composable
fun NowPlayingHero(nav: NavController, wide: Boolean, fallback: Album?, onPlayFallback: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalApp.current
    val st by c.player.state.collectAsState()
    val song = st.current?.takeIf { !it.isRadio && !it.isPreview }
    if (song == null && fallback == null) return
    val cover = song?.coverArt ?: fallback?.coverArt
    val playing = song != null && st.isPlaying
    // El color vivo de la portada arriba y su fondo oscuro abajo, como las tarjetas de Material 3 Expressive.
    val ctx = LocalPlatformContext.current
    var colors by remember { mutableStateOf<Pair<Color, Color>?>(null) }
    LaunchedEffect(cover) { coverColors(ctx, c.api, cover)?.let { colors = it.accent to it.background } }
    val top by animateColorAsState(colors?.first?.let { lerp(it, Color.Black, 0.35f) } ?: Hifi.PanelHi, tween(700), label = "heroTop")
    val bottom by animateColorAsState(colors?.second?.let { lerp(it, Color.Black, 0.35f) } ?: Hifi.Panel, tween(700), label = "heroBottom")
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier.height(if (wide) 230.dp else 196.dp).shadow(22.dp, shape).clip(shape)
            .background(Brush.linearGradient(listOf(top, bottom)))
            .bouncyClick { if (song != null) nav.navigate(PlayerRoute) else fallback?.let { nav.openAlbum(it.id) } },
    ) {
        Row(Modifier.fillMaxSize().padding(start = 22.dp, top = 20.dp, bottom = 20.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                Column {
                    val kicker = when {
                        song == null -> "LO ÚLTIMO QUE PUSISTE"
                        playing -> "SONANDO AHORA"
                        else -> "EN PAUSA"
                    }
                    Text(kicker, style = Mono.copy(color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        song?.title ?: fallback?.name ?: "", style = Display.copy(fontSize = if (wide) 26.sp else 21.sp, color = Color.White),
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        song?.artist ?: fallback?.artist ?: "", fontSize = 14.sp, color = Color.White.copy(alpha = 0.8f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(46.dp).shadow(10.dp, CircleShape).clip(CircleShape).background(Color.White)
                            .bouncyClick { if (song != null) c.player.toggle() else onPlayFallback() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (playing) "Pausa" else "Reproducir", tint = Color.Black, modifier = Modifier.size(26.dp))
                    }
                    if (song != null) {
                        Spacer(Modifier.width(10.dp))
                        Text(
                            song.formatLabel, style = Mono.copy(color = Color.White, fontSize = 10.sp), maxLines = 1, softWrap = false,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.28f)).padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }
            Turntable(cover, playing, Modifier.fillMaxHeight(if (wide) 0.9f else 1f).aspectRatio(1.15f))
        }
    }
}

/** Tocadiscos: vinilo con surcos y la portada de etiqueta, que gira a su ritmo; el brazo baja al sonar. */
@Composable
private fun Turntable(cover: String?, playing: Boolean, modifier: Modifier) {
    val angle = remember { mutableFloatStateOf(0f) }
    val animating = rememberAnimating()
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        var last = 0L
        animationFrames(animating) { t ->
            if (last != 0L) {
                val dt = ((t - last) / 1_000_000_000f).coerceAtMost(0.05f)
                angle.floatValue = (angle.floatValue + dt * 100f) % 360f
            }
            last = t
        }
    }
    val arm by animateFloatAsState(if (playing) 25f else 0f, spring(dampingRatio = 0.6f, stiffness = 120f), label = "arm")
    Box(modifier) {
        // El disco ocupa la altura, pegado a la izquierda; el brazo vive a la derecha.
        Box(Modifier.fillMaxHeight().aspectRatio(1f).padding(4.dp)) {
            Box(
                Modifier.fillMaxSize().shadow(18.dp, CircleShape).clip(CircleShape)
                    .graphicsLayer { rotationZ = angle.floatValue },
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2
                    drawCircle(Brush.radialGradient(listOf(Color(0xFF1E1E1E), Color(0xFF070707)), center, r), r)
                    var g = r * 0.42f
                    while (g < r * 0.97f) {
                        drawCircle(Color.White.copy(alpha = 0.045f), g, style = Stroke(1f))
                        g += r * 0.035f
                    }
                }
                CoverArt(cover, Modifier.align(Alignment.Center).fillMaxSize(0.38f).clip(CircleShape), size = 200, corner = 200.dp)
                Box(Modifier.align(Alignment.Center).size(7.dp).clip(CircleShape).background(Color(0xFF0B0B0B)))
            }
            // Reflejo fijo encima del disco: así se nota que gira.
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(
                    Brush.sweepGradient(
                        0f to Color.Transparent, 0.12f to Color.White.copy(alpha = 0.10f), 0.22f to Color.Transparent,
                        0.62f to Color.Transparent, 0.72f to Color.White.copy(alpha = 0.07f), 0.82f to Color.Transparent,
                    ),
                    size.minDimension / 2,
                )
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            val h = size.height
            val pivot = Offset(size.width - h * 0.08f, h * 0.08f)
            val len = h * 0.66f
            rotate(arm, pivot) {
                val armColor = Color(0xFFD8D8D8)
                drawLine(armColor, pivot, Offset(pivot.x, pivot.y + len * 0.82f), strokeWidth = h * 0.028f, cap = StrokeCap.Round)
                drawLine(armColor, Offset(pivot.x, pivot.y + len * 0.82f), Offset(pivot.x - h * 0.05f, pivot.y + len), strokeWidth = h * 0.028f, cap = StrokeCap.Round)
                drawLine(Color(0xFF9A9A9A), Offset(pivot.x - h * 0.035f, pivot.y + len * 0.94f), Offset(pivot.x - h * 0.075f, pivot.y + len * 1.04f), strokeWidth = h * 0.05f, cap = StrokeCap.Round)
            }
            drawCircle(Color(0xFF2A2A2A), h * 0.075f, pivot)
            drawCircle(Color(0xFFBDBDBD), h * 0.04f, pivot)
        }
    }
}

/** Álbumes de tu biblioteca que nunca has puesto, con un botón para poner uno al azar. */
@Composable
fun UnheardPanel(albums: List<Album>, columns: Int, nav: NavController, onPlay: (Album) -> Unit, modifier: Modifier = Modifier) {
    if (albums.isEmpty()) return
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Aún sin escuchar", style = Display.copy(fontSize = 20.sp, color = Hifi.Text, letterSpacing = (-0.5).sp))
                Text("Discos de tu biblioteca que nunca has puesto", fontSize = 12.sp, color = Hifi.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(Hifi.Accent).bouncyClick { onPlay(albums.random()) },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.Shuffle, "Poner uno al azar", tint = Color.Black, modifier = Modifier.size(18.dp)) }
        }
        Spacer(Modifier.height(12.dp))
        UnheardCarousel(albums, columns, nav)
    }
}

/**
 * Carrusel: se mueve con la rueda del mouse (o el dedo) y se acomoda solo en un disco; el que
 * queda al centro se ve más grande y nítido, los de las orillas más chicos y tenues.
 */
@Composable
private fun UnheardCarousel(albums: List<Album>, columns: Int, nav: NavController) {
    val state = androidx.compose.foundation.lazy.rememberLazyListState()
    val desktop = LocalApp.current.isDesktop
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 12.dp
        val item = (maxWidth - gap * (columns - 1)) / columns
        androidx.compose.foundation.lazy.LazyRow(
            state = state,
            horizontalArrangement = Arrangement.spacedBy(gap),
            flingBehavior = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(state),
            modifier = if (desktop) Modifier.wheelScrollsSideways(state) else Modifier,
        ) {
            items(albums.size, key = { albums[it].id }) { i ->
                val a = albums[i]
                // Qué tan lejos del centro del carrusel está (0 = al centro, 1 = en la orilla).
                val focus by remember {
                    androidx.compose.runtime.derivedStateOf {
                        val info = state.layoutInfo
                        val v = info.visibleItemsInfo.firstOrNull { x -> x.index == i } ?: return@derivedStateOf 1f
                        val center = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                        (kotlin.math.abs(v.offset + v.size / 2f - center) / ((info.viewportEndOffset - info.viewportStartOffset) / 2f)).coerceIn(0f, 1f)
                    }
                }
                Column(
                    Modifier.width(item).enter(3 + i.coerceAtMost(5))
                        .graphicsLayer {
                            val s = 1f - 0.12f * focus
                            scaleX = s; scaleY = s
                            alpha = 1f - 0.35f * focus
                        }
                        .bouncyClick { nav.openAlbum(a.id) },
                ) {
                    CoverArt(a.coverArt, Modifier.fillMaxWidth().aspectRatio(1f).shadow(12.dp, RoundedCornerShape(12.dp)), size = 300, corner = 12.dp)
                    Spacer(Modifier.height(6.dp))
                    Text(a.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(a.artist ?: "", fontSize = 11.sp, color = Hifi.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Días seguidos escuchando, contando hacia atrás desde hoy (si hoy aún no, desde ayer). */
internal fun streak(daily: IntArray): Int {
    var i = daily.lastIndex
    if (daily[i] == 0) i--
    var n = 0
    while (i >= 0 && daily[i] > 0) { n++; i-- }
    return n
}

/**
 * "Tus estadísticas" del Inicio con tu Last.fm: scrobbles del mes que cuentan hacia arriba, racha,
 * promedio y barras de los últimos días que crecen una tras otra. Sin Last.fm no aparece.
 */
@Composable
fun ListeningStatsCard(nav: NavController, wide: Boolean, modifier: Modifier = Modifier) {
    val c = LocalApp.current
    val prefs by c.settings.prefs.collectAsState()
    if (prefs.lastFmUser.isBlank() || prefs.lastFmKey.isBlank()) return
    val load = rememberLoad(prefs.lastFmUser to prefs.lastFmKey) { c.lastFm.stats(prefs.lastFmKey, prefs.lastFmUser) }
    val stats = (load.state.value as? Load.Ok<LfStats>)?.value
    AnimatedVisibility(stats != null, modifier, enter = fadeIn(tween(400)) + expandVertically(tween(450))) {
        if (stats != null) StatsCardBody(stats, wide) { nav.navigate(LastFmRoute) }
    }
}

@Composable
private fun StatsCardBody(s: LfStats, wide: Boolean, onOpen: () -> Unit) {
    val nf = remember { NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-MX")) }
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
    val days = if (wide) 14 else 10
    val bars = s.daily.takeLast(days)
    val max = (bars.maxOrNull() ?: 0).coerceAtLeast(1)
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().glass(RoundedCornerShape(24.dp), Color.White.copy(alpha = 0.05f))
            .bouncyClick(onClick = onOpen).padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Tus estadísticas", style = Display.copy(fontSize = 20.sp, color = Hifi.Text, letterSpacing = (-0.5).sp))
                Text("Últimos 30 días · Last.fm", fontSize = 12.sp, color = Hifi.TextDim)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, "Ver todo", tint = Hifi.TextDim, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                val shown = (s.total30 * grow.value).toInt()
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(nf.format(shown) + if (s.partial) "+" else "", style = Display.copy(fontSize = if (wide) 40.sp else 32.sp, color = Hifi.Text))
                    Text(" scrobbles", fontSize = 14.sp, color = Hifi.TextDim, modifier = Modifier.padding(bottom = 6.dp))
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    MiniStat("Al día", String.format(Locale.forLanguageTag("es-MX"), "%.1f", s.total30 / 30f))
                    MiniStat("Racha", "${streak(s.daily)} días")
                    MiniStat("Mejor día", nf.format(s.daily.maxOrNull() ?: 0))
                }
            }
            Spacer(Modifier.width(16.dp))
            Row(Modifier.weight(if (wide) 1.1f else 0.9f).height(96.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom) {
                bars.forEachIndexed { i, v ->
                    // Cada barra arranca un poco después de la anterior.
                    val t = ((grow.value * (days + 4) - i) / 4f).coerceIn(0f, 1f)
                    val f = (v / max.toFloat()).coerceAtLeast(0.04f) * FastOutSlowInEasing.transform(t)
                    val today = i == bars.lastIndex
                    Box(
                        Modifier.weight(1f).fillMaxHeight(f.coerceAtLeast(0.001f)).clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                            .background(if (today) Hifi.Accent else Hifi.Accent.copy(alpha = 0.28f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column {
        Text(label.uppercase(), style = Mono.copy(color = Hifi.TextDim, fontSize = 9.sp))
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Hifi.Text)
    }
}
