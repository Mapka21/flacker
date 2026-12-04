package com.marco.audiopro.ui.screens

import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.GraphicEq
import kotlinx.coroutines.sync.withLock
import androidx.compose.ui.draw.blur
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
import androidx.compose.ui.zIndex
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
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
    LaunchedEffect(Unit) { p.animateTo(1f, tween(320, delayMillis = order * 40, easing = FastOutSlowInEasing)) }
    graphicsLayer {
        alpha = p.value
        translationY = (1f - p.value) * 16.dp.toPx()
    }
}

/**
 * Estadísticas de Last.fm guardadas 10 min: el panel de "Sonando ahora" y la tarjeta de
 * estadísticas las piden a la vez y leerlas cuesta hasta 20 páginas de scrobbles.
 */
internal object LfStatsCache {
    private var at = 0L
    private var keyOf: String? = null
    private var value: LfStats? = null
    private val lock = kotlinx.coroutines.sync.Mutex()
    suspend fun get(c: com.marco.audiopro.core.AppGraph, user: String, key: String): LfStats = lock.withLock {
        val k = "$user|$key"
        value?.takeIf { keyOf == k && System.currentTimeMillis() - at < 10 * 60_000 }
            ?: c.lastFm.stats(key, user).also { value = it; keyOf = k; at = System.currentTimeMillis() }
    }
}

/**
 * "Sonando ahora" del Inicio: la portada como funda de disco sobre su propio color difuminado; el
 * vinilo sale de la funda y gira mientras suena (se mete al pausar). Al lado: título grande, barra
 * de avance en vivo, ⏮ ⏯ ⏭, el formato y tus números de Last.fm (scrobbles de hoy y racha).
 * Sin nada sonando muestra [fallback] (lo último que pusiste) y su botón lo reproduce.
 */
@Composable
fun NowPlayingHero(nav: NavController, wide: Boolean, fallback: Album?, onPlayFallback: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalApp.current
    val st by c.player.state.collectAsState()
    val song = st.current?.takeIf { !it.isRadio && !it.isPreview }
    if (song == null && fallback == null) return
    val cover = song?.coverArt ?: fallback?.coverArt
    val playing = song != null && st.isPlaying
    val ctx = LocalPlatformContext.current
    var accent by remember { mutableStateOf<Color?>(null) }
    LaunchedEffect(cover) { coverColors(ctx, c.api, cover)?.let { accent = it.accent } }
    val tint by animateColorAsState(accent?.let { lerp(it, Color.Black, 0.5f) } ?: Hifi.PanelHi, tween(700), label = "heroTint")
    // Avance de la canción (en la PC sólo con la ventana a la vista).
    val visible = com.marco.audiopro.ui.components.DesktopWindow.visible
    val pos by androidx.compose.runtime.produceState(0L, song?.id, playing, visible) {
        while (true) {
            value = c.player.positionMs()
            if (!playing || (c.isDesktop && visible != true)) break
            kotlinx.coroutines.delay(500)
        }
    }
    val dur = st.durationMs.takeIf { it > 0 } ?: ((song?.duration ?: 0) * 1000L)
    // Tus números de hoy (si tienes Last.fm).
    val prefs by c.settings.prefs.collectAsState()
    val stats = if (prefs.lastFmUser.isNotBlank() && prefs.lastFmKey.isNotBlank()) {
        (rememberLoad("heroStats" to prefs.lastFmUser) { LfStatsCache.get(c, prefs.lastFmUser, prefs.lastFmKey) }.state.value as? Load.Ok<LfStats>)?.value
    } else null

    val shape = RoundedCornerShape(28.dp)
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier.height(if (wide) 250.dp else 210.dp).shadow(24.dp, shape).clip(shape).background(tint)
            .bouncyClick { if (song != null) nav.navigate(PlayerRoute) else fallback?.let { nav.openAlbum(it.id) } },
    ) {
        // Angosto: la funda más chica y el disco asoma menos, para que el título quepa.
        val narrow = maxWidth < 620.dp
        // Fondo: la portada enorme y difuminada, más oscura hacia la derecha para que se lea.
        CoverArt(
            cover, Modifier.fillMaxSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f; alpha = 0.6f }
                .then(if (com.marco.audiopro.platform.supportsBlur) Modifier.blur(70.dp) else Modifier),
            size = 300, corner = 0.dp,
        )
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.10f), 1f to Color.Black.copy(alpha = 0.55f))))
        Row(Modifier.fillMaxSize().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            SleeveVinyl(cover, playing, Modifier.fillMaxHeight(if (narrow) 0.8f else 1f).aspectRatio(if (narrow) 1.15f else 1.42f))
            Spacer(Modifier.width(if (wide) 22.dp else 14.dp))
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                Column {
                    val kicker = when {
                        song == null -> "LO ÚLTIMO QUE PUSISTE"
                        playing -> "SONANDO AHORA"
                        else -> "EN PAUSA"
                    }
                    Text(kicker, style = Mono.copy(color = Color.White.copy(alpha = 0.72f), fontSize = 10.sp, letterSpacing = 1.2.sp))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        song?.title ?: fallback?.name ?: "", style = Display.copy(fontSize = if (wide) 30.sp else 22.sp, lineHeight = if (wide) 32.sp else 24.sp, letterSpacing = (-0.6).sp, color = Color.White),
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    Text(song?.artist ?: fallback?.artist ?: "", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color.White.copy(alpha = 0.82f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column {
                    if (song != null && dur > 0) {
                        val f by animateFloatAsState((pos.toFloat() / dur).coerceIn(0f, 1f), tween(500, easing = androidx.compose.animation.core.LinearEasing), label = "heroPos")
                        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.22f))) {
                            Box(Modifier.fillMaxWidth(f.coerceAtLeast(0.005f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(Color.White))
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                            Text(formatMs(pos), style = Mono.copy(color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp), modifier = Modifier.weight(1f))
                            Text("-" + formatMs((dur - pos).coerceAtLeast(0)), style = Mono.copy(color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp))
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (song != null) HeroIcon(Icons.Default.SkipPrevious, "Anterior") { c.player.previous() }
                        Box(
                            Modifier.padding(horizontal = 6.dp).size(50.dp).shadow(12.dp, CircleShape).clip(CircleShape).background(Color.White)
                                .bouncyClick { if (song != null) c.player.toggle() else onPlayFallback() },
                            contentAlignment = Alignment.Center,
                        ) { Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (playing) "Pausa" else "Reproducir", tint = Color.Black, modifier = Modifier.size(28.dp)) }
                        if (song != null) HeroIcon(Icons.Default.SkipNext, "Siguiente") { c.player.next() }
                        Spacer(Modifier.weight(1f))
                        // Chips: formato y tus números de Last.fm.
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (song != null && wide) HeroChip(song.formatLabel)
                            stats?.let { s ->
                                val r = streak(s.daily)
                                if (r > 0) HeroChip("$r días", Icons.Default.LocalFireDepartment)
                                HeroChip("Hoy ${s.daily.last()}", Icons.Default.GraphicEq)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    Box(Modifier.size(38.dp).clip(CircleShape).bouncyClick(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun HeroChip(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector? = null) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.32f)).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(13.dp)); Spacer(Modifier.width(4.dp)) }
        Text(text, style = Mono.copy(color = Color.White, fontSize = 10.sp), maxLines = 1, softWrap = false)
    }
}

private fun formatMs(ms: Long): String { val s = ms / 1000; return "%d:%02d".format(s / 60, s % 60) }

/**
 * La portada como funda y el vinilo detrás: al sonar el disco sale hacia la derecha y gira con su
 * etiqueta (la portada); al pausar se mete otra vez en la funda.
 */
@Composable
private fun SleeveVinyl(cover: String?, playing: Boolean, modifier: Modifier) {
    val angle = remember { mutableFloatStateOf(0f) }
    val animating = rememberAnimating()
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        var last = 0L
        animationFrames(animating) { t ->
            if (last != 0L) angle.floatValue = (angle.floatValue + ((t - last) / 1_000_000_000f).coerceAtMost(0.05f) * 90f) % 360f
            last = t
        }
    }
    val out by animateFloatAsState(if (playing) 1f else 0.12f, spring(dampingRatio = 0.72f, stiffness = 120f), label = "vinylOut")
    androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
        val side = maxHeight
        Box(
            Modifier.size(side).padding(side * 0.04f)
                .graphicsLayer { translationX = out * side.toPx() * 0.4f; rotationZ = angle.floatValue }
                .shadow(14.dp, CircleShape).clip(CircleShape),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2
                drawCircle(Brush.radialGradient(listOf(Color(0xFF242428), Color(0xFF060607)), center, r), r)
                var g = r * 0.42f
                while (g < r * 0.96f) { drawCircle(Color.White.copy(alpha = 0.05f), g, style = Stroke(1f)); g += r * 0.04f }
            }
            CoverArt(cover, Modifier.align(Alignment.Center).fillMaxSize(0.36f).clip(CircleShape), size = 200, corner = 200.dp)
            Box(Modifier.align(Alignment.Center).size(6.dp).clip(CircleShape).background(Color(0xFF0B0B0B)))
        }
        CoverArt(cover, Modifier.size(side).shadow(22.dp, RoundedCornerShape(8.dp)), size = 500, corner = 8.dp)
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
 * Carrusel tipo Cover Flow: el disco del centro de frente y grande; los demás se encogen, se
 * enciman hacia el centro y giran en 3D. Cada muesca de la rueda pasa uno (en la orilla la rueda
 * vuelve a bajar la página), con el dedo se acomoda solo, en la PC avanza solo cada 4 s mientras no
 * lo tocas, y abajo unos puntos dicen dónde vas. Clic en uno de lado lo trae al centro; en el del
 * centro abre el disco.
 */
@Composable
private fun UnheardCarousel(albums: List<Album>, @Suppress("UNUSED_PARAMETER") columns: Int, nav: NavController) {
    val state = androidx.compose.foundation.lazy.rememberLazyListState()
    val scope = rememberCoroutineScope()
    val desktop = LocalApp.current.isDesktop
    var hovered by remember { mutableStateOf(false) }
    // El disco más cerca del centro.
    val center by remember {
        androidx.compose.runtime.derivedStateOf {
            val info = state.layoutInfo
            val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2f
            info.visibleItemsInfo.minByOrNull { kotlin.math.abs(it.offset + it.size / 2f - mid) }?.index ?: 0
        }
    }
    var target by remember { mutableStateOf(0) }
    fun go(i: Int) {
        target = i.coerceIn(0, albums.lastIndex)
        scope.launch { state.animateScrollToItem(target) }
    }
    // Avanza solo (sólo con la ventana a la vista en la PC; en el celular se desliza con el dedo).
    LaunchedEffect(hovered, albums.size) {
        if (!desktop || hovered || albums.size < 2) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(4000)
            if (com.marco.audiopro.ui.components.DesktopWindow.visible == true) go(if (center >= albums.lastIndex) 0 else center + 1)
        }
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    Column(Modifier.fillMaxWidth()) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
            val item = minOf(maxWidth * 0.46f, 190.dp)
            val side = ((maxWidth - item) / 2).coerceAtLeast(0.dp)
            val slot = with(density) { (item + 8.dp).toPx() }
            androidx.compose.foundation.lazy.LazyRow(
                state = state,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = side),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                flingBehavior = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(state),
                modifier = Modifier.fillMaxWidth()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                when (e.type) {
                                    androidx.compose.ui.input.pointer.PointerEventType.Enter -> hovered = true
                                    androidx.compose.ui.input.pointer.PointerEventType.Exit -> hovered = false
                                    androidx.compose.ui.input.pointer.PointerEventType.Scroll -> {
                                        val ch = e.changes.firstOrNull() ?: continue
                                        val d = ch.scrollDelta.let { if (kotlin.math.abs(it.x) > kotlin.math.abs(it.y)) it.x else it.y }
                                        val from = if (state.isScrollInProgress) target else center
                                        if (d > 0 && from < albums.lastIndex) { ch.consume(); go(from + 1) }
                                        else if (d < 0 && from > 0) { ch.consume(); go(from - 1) }
                                    }
                                }
                            }
                        }
                    },
            ) {
                items(albums.size, key = { albums[it].id }) { i ->
                    val a = albums[i]
                    // Dónde está respecto al centro, en discos (negativo = a la izquierda).
                    val d by remember {
                        androidx.compose.runtime.derivedStateOf {
                            val info = state.layoutInfo
                            val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                            val v = info.visibleItemsInfo.firstOrNull { x -> x.index == i } ?: return@derivedStateOf 3f
                            (v.offset + v.size / 2f - mid) / slot
                        }
                    }
                    Column(
                        Modifier.width(item)
                            .zIndex(-kotlin.math.abs(d))
                            .graphicsLayer {
                                val ad = kotlin.math.abs(d).coerceAtMost(2.5f)
                                val s = 1f - 0.17f * ad.coerceAtMost(1.4f)
                                scaleX = s; scaleY = s
                                rotationY = (-d).coerceIn(-1f, 1f) * 52f
                                translationX = -kotlin.math.sign(d) * ad * slot * 0.36f
                                cameraDistance = 14f * density.density
                                alpha = 1f - 0.28f * (ad / 2.5f)
                            }
                            .bouncyClick { if (i == center) nav.openAlbum(a.id) else go(i) },
                    ) {
                        CoverArt(a.coverArt, Modifier.fillMaxWidth().aspectRatio(1f).shadow(18.dp, RoundedCornerShape(12.dp)), size = 400, corner = 12.dp)
                        Spacer(Modifier.height(8.dp))
                        // El nombre sólo del de en medio.
                        Column(Modifier.graphicsLayer { alpha = (1f - kotlin.math.abs(d) * 1.6f).coerceIn(0f, 1f) }) {
                            Text(a.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(a.artist ?: "", fontSize = 11.sp, color = Hifi.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        // Puntos: el actual se alarga.
        if (albums.size > 1) Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center) {
            albums.indices.forEach { i ->
                val w by animateFloatAsState(if (i == center) 18f else 6f, spring(dampingRatio = 0.7f, stiffness = 800f), label = "dot")
                Box(
                    Modifier.padding(horizontal = 2.5.dp).width(w.dp).height(6.dp).clip(CircleShape)
                        .background(if (i == center) Hifi.Text else Hifi.TextFaint.copy(alpha = 0.5f)),
                )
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
    val load = rememberLoad(prefs.lastFmUser to prefs.lastFmKey) { LfStatsCache.get(c, prefs.lastFmUser, prefs.lastFmKey) }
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
