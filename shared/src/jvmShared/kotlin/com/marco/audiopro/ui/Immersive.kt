package com.marco.audiopro.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.BiasAlignment
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.marco.audiopro.core.LocalApp
import com.marco.audiopro.data.subsonic.Song
import com.marco.audiopro.platform.ImmersiveSystem
import com.marco.audiopro.ui.components.AmbientBackground
import com.marco.audiopro.ui.components.CoverArt
import com.marco.audiopro.ui.components.PlayPauseIcon
import com.marco.audiopro.ui.components.bouncyClick
import com.marco.audiopro.ui.theme.Display
import com.marco.audiopro.ui.theme.Fonts
import com.marco.audiopro.ui.viz.LiveAudio
import com.marco.audiopro.ui.viz.VisualPreset
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Modo inmersivo (pantalla completa): lo prende cualquier pantalla; la ventana / el celular reaccionan. */
object Immersive {
    var on by mutableStateOf(false)
    /** Alterna entre solo visual y la portada en grande. */
    var mode by mutableStateOf(ImmersiveMode.VISUAL)
    /** Fondo fijo elegido (null = se van mezclando solos). */
    var pinned by mutableStateOf<VisualPreset?>(null)
    fun cycleMode() { mode = ImmersiveMode.entries[(mode.ordinal + 1) % ImmersiveMode.entries.size] }
    /** Pedir un cambio de efecto ya (A en el control). */
    var swapNow by mutableStateOf(false)
    /** Aviso corto arriba ("Velocidad ×2"). */
    var toast by mutableStateOf<String?>(null)
}

enum class ImmersiveMode(val label: String) { VISUAL("Solo visual"), PORTADA("Portada") }

/** Fondos completos (abajo): los de shader y los que llenan la pantalla. */
private val BasePool = listOf(
    VisualPreset.N360, VisualPreset.N360, VisualPreset.N360,
    VisualPreset.CALEIDO, VisualPreset.PLASMA, VisualPreset.TUNEL, VisualPreset.FRACTAL, VisualPreset.ESTALLIDO,
    VisualPreset.NEXO, VisualPreset.NEON, VisualPreset.XBOX, VisualPreset.SYNTH, VisualPreset.ASCII, VisualPreset.HIPER,
).filter { it in VisualPreset.available }.distinct().let { l -> l + List(2) { VisualPreset.N360 } }

/** Figuras que se suman encima con luz (null = el fondo solo, para que respire). */
private val TopPool: List<VisualPreset?> = listOf(
    VisualPreset.PULSO, VisualPreset.HALO, VisualPreset.OLAS, VisualPreset.HIPER, VisualPreset.NEON, VisualPreset.NEXO, null,
)

/** Cambios de efecto: atravesar, salir disparado hacia la cámara o disolverse lento. */
private fun swapSpec(n: Int): ContentTransform = when (n % 3) {
    0 -> (fadeIn(tween(1100)) + scaleIn(tween(1400), initialScale = 1.4f)) togetherWith (fadeOut(tween(1100)) + scaleOut(tween(1400), targetScale = 0.7f))
    1 -> (fadeIn(tween(250)) + scaleIn(tween(700), initialScale = 0.6f)) togetherWith (fadeOut(tween(650)) + scaleOut(tween(650), targetScale = 2.2f))
    else -> fadeIn(tween(2200)) togetherWith fadeOut(tween(2200))
}

/**
 * Pantalla completa como el visualizador del Xbox 360: un fondo completo (muchos calculados en la
 * tarjeta de video) y figuras encima mezcladas con luz. Cada tanto o en un golpe fuerte,
 * un efecto se cambia por otro con un destello.
 */
@Composable
fun ImmersiveScreen(onExit: () -> Unit) {
    val c = LocalApp.current
    val st by c.player.state.collectAsState()
    val song = st.current
    ImmersiveSystem(true, onExit)

    // El modo y el fondo fijo se recuerdan entre sesiones.
    LaunchedEffect(Unit) {
        c.settings.getString("immersive_mode")?.let { m ->
            Immersive.mode = ImmersiveMode.entries.firstOrNull { it.name == m } ?: ImmersiveMode.VISUAL
        }
        c.settings.getString("immersive_fx")?.let { p -> Immersive.pinned = VisualPreset.available.firstOrNull { it.name == p } }
    }
    LaunchedEffect(Immersive.mode, Immersive.pinned) {
        c.settings.putString("immersive_mode", Immersive.mode.name)
        c.settings.putString("immersive_fx", Immersive.pinned?.name ?: "")
    }
    // Arranca con los del Xbox 360 (la mezcla completa ya trae sus propias escenas).
    var base by remember { mutableStateOf(VisualPreset.N360) }
    LaunchedEffect(Immersive.pinned) { Immersive.pinned?.let { base = it } }
    var top by remember { mutableStateOf<VisualPreset?>(null) }
    var swaps by remember { mutableIntStateOf(0) }
    val flash = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        var since = 0L
        var every = 12_000L
        var changeTop = false
        while (true) {
            delay(100); since += 100
            val strongBeat = LiveAudio.features.beat > 0.9f && since > 6_000
            val swapNow = Immersive.swapNow
            if (since > every || strongBeat || (swapNow && since > 1_500)) {
                swaps++
                if (changeTop || Immersive.pinned != null) {
                    // Los del 360 ya son una escena completa: encima no va nada.
                    top = if (base == VisualPreset.N360) null else TopPool.filter { it != top && it != base }.random()
                } else {
                    base = BasePool.filter { it != base && it != top }.random()
                    if (base == VisualPreset.N360) top = null
                    if (base == VisualPreset.ASCII && top == VisualPreset.ASCII) top = null
                }
                changeTop = !changeTop
                launch { flash.snapTo(if (swapNow || strongBeat) 0.55f else 0.25f); flash.animateTo(0f, tween(700)) }
                Immersive.swapNow = false
                since = 0
                every = if (base == VisualPreset.N360) Random.nextLong(40_000, 70_000) else Random.nextLong(9_000, 16_000)
            }
        }
    }

    var controls by remember { mutableStateOf(true) }
    var lastMove by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lastMove) { delay(3000); controls = false }

    // Reloj y golpe por frame: se leen sólo al dibujar (nada se vuelve a componer por esto).
    val beat = remember { mutableFloatStateOf(0f) }
    val bass = remember { mutableFloatStateOf(0f) }
    val clock = remember { mutableFloatStateOf(0f) }
    val animating = com.marco.audiopro.ui.components.rememberAnimating()
    LaunchedEffect(Unit) {
        val t0 = System.nanoTime()
        var last = 0L
        com.marco.audiopro.ui.components.animationFrames(animating, lively = { true }) {
            beat.floatValue = LiveAudio.features.beat; bass.floatValue = LiveAudio.features.bass; clock.floatValue = (it - t0) / 1e9f
            if (last != 0L) com.marco.audiopro.ui.viz.VizControl.step(((it - last) / 1e9f).coerceAtMost(0.1f))
            last = it
        }
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent()
                        if (e.type == PointerEventType.Move || e.type == PointerEventType.Press) { controls = true; lastMove = System.currentTimeMillis() }
                        if (e.type == PointerEventType.Scroll) {
                            val vc = com.marco.audiopro.ui.viz.VizControl
                            vc.zoom = (vc.zoom - (e.changes.firstOrNull()?.scrollDelta?.y ?: 0f) * 0.06f).coerceIn(-0.4f, 0.8f)
                        }
                    }
                }
            }
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { onExit() }) },
    ) {
        // "Cámara": respira con el bajo, brinca en cada golpe y tiembla tantito cuando pega fuerte.
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val b = beat.floatValue; val lo = bass.floatValue; val t = clock.floatValue
                val vc = com.marco.audiopro.ui.viz.VizControl
                val z = (1.03f + 0.07f * lo + 0.10f * b) * (1f + 0.5f * vc.zoom)
                scaleX = z; scaleY = z
                rotationZ = vc.angle + sin(t * 0.35f) * 1.2f + (if (b > 0.4f) sin(t * 40f) * 1.1f * b else 0f)
                translationX = if (b > 0.4f) sin(t * 63f) * 9f * b * density else 0f
                translationY = if (b > 0.4f) sin(t * 71f + 1f) * 7f * b * density else 0f
            },
        ) {
            val n = swaps
            AnimatedContent(base, transitionSpec = { swapSpec(n) }, label = "base") { p -> AmbientBackground(song?.coverArt, preset = p) }
            // Encima, mezclado con luz: lo negro no tapa, lo brillante se suma.
            Box(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen; blendMode = BlendMode.Screen; alpha = if (base.gpu) 0.75f else 0.9f }) {
                AnimatedContent(top, transitionSpec = { swapSpec(n + 1) }, label = "top") { p ->
                    if (p != null) AmbientBackground(song?.coverArt, preset = p, figuresOnly = true) else Box(Modifier.fillMaxSize())
                }
            }
        }
        // Destello en los golpes y en cada cambio de efecto, y un resplandor al centro que late con el bajo.
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = (beat.floatValue * 0.10f + flash.value).coerceIn(0f, 1f) }.background(Color.White))
        Box(
            Modifier.fillMaxSize().graphicsLayer { alpha = (0.10f * bass.floatValue + 0.22f * beat.floatValue).coerceIn(0f, 1f); scaleX = 0.8f + 0.5f * bass.floatValue; scaleY = scaleX }
                .background(Brush.radialGradient(listOf(Color.White, Color.Transparent))),
        )
        // Viñeta para dar contraste a la portada y a los controles.
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)))))

        if (song != null) AnimatedContent(Immersive.mode, transitionSpec = { fadeIn(tween(500)) togetherWith fadeOut(tween(300)) }, label = "mode") { m ->
            when (m) {
                ImmersiveMode.PORTADA -> CoverStage(song, st.durationMs, beat, bass, clock)
                ImmersiveMode.VISUAL -> NowPlayingToast(song)
            }
        }

        val toast = Immersive.toast
        LaunchedEffect(toast) { if (toast != null) { delay(1400); Immersive.toast = null } }
        AnimatedVisibility(toast != null, Modifier.align(Alignment.TopCenter).padding(top = 28.dp), enter = fadeIn(), exit = fadeOut()) {
            Text(
                toast ?: "", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 18.dp, vertical = 9.dp),
            )
        }
        AnimatedVisibility(controls && com.marco.audiopro.ui.viz.VizControl.pad, Modifier.align(Alignment.BottomEnd), enter = fadeIn(), exit = fadeOut()) {
            Text(
                "CONTROL  ·  cruceta: escenas del 360  ·  stick izq: girar y acercar  ·  stick der: mover y doblar el túnel  ·  gatillos: velocidad  ·  X: forma  ·  A: otro efecto  ·  Y: modo  ·  B: salir",
                fontSize = 11.sp, color = Color.White.copy(alpha = 0.75f),
                modifier = Modifier.padding(24.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.5f)).padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        AnimatedVisibility(controls, Modifier.align(Alignment.BottomStart), enter = fadeIn(), exit = fadeOut()) {
            if (song != null) ImmersiveBar(song, st.isPlaying)
        }
        AnimatedVisibility(controls, Modifier.align(Alignment.TopEnd), enter = fadeIn(), exit = fadeOut()) {
            Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                ImmersiveMode.entries.forEach { m ->
                    val sel = Immersive.mode == m
                    Text(
                        m.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (sel) Color.Black else Color.White,
                        modifier = Modifier.padding(end = 6.dp).clip(RoundedCornerShape(50)).background(if (sel) Color.White else Color.Black.copy(alpha = 0.45f))
                            .bouncyClick { Immersive.mode = m }.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
                FxPicker(base)
                Spacer(Modifier.width(6.dp))
                Box(Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))) { com.marco.audiopro.ui.components.DevicesButton(tint = Color.White) }
                Spacer(Modifier.width(12.dp))
                Text(if (c.isDesktop) "L cambia el modo · Esc sale" else "Doble toque para salir", fontSize = 12.sp, color = Color.White.copy(alpha = 0.6f))
                Spacer(Modifier.width(12.dp))
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)).bouncyClick(onClick = onExit),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Default.Close, "Salir", tint = Color.White) }
            }
        }
    }
}

/** Portada, canción y controles abajo a la izquierda. */
@Composable
private fun ImmersiveBar(song: Song, playing: Boolean) {
    val player = LocalApp.current.player
    Row(
        Modifier.padding(24.dp).clip(RoundedCornerShape(20.dp)).background(Color.Black.copy(alpha = 0.45f)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(song.coverArt, Modifier.size(56.dp).shadow(10.dp, RoundedCornerShape(10.dp)), size = 200, corner = 10.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.widthIn(max = 280.dp)) {
            Text(song.title, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White)
            Text(song.artist ?: "", fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White.copy(alpha = 0.7f))
        }
        Spacer(Modifier.width(16.dp))
        Icon(Icons.Default.SkipPrevious, "Anterior", tint = Color.White, modifier = Modifier.size(32.dp).bouncyClick { player.previous() })
        Spacer(Modifier.width(8.dp))
        Box(Modifier.size(48.dp).clip(CircleShape).background(Color.White).bouncyClick { player.toggle() }, contentAlignment = Alignment.Center) {
            PlayPauseIcon(playing, Color.Black, 28.dp)
        }
        Spacer(Modifier.width(8.dp))
        Icon(Icons.Default.SkipNext, "Siguiente", tint = Color.White, modifier = Modifier.size(32.dp).bouncyClick { player.next() })
    }
}

/**
 * Posición de la canción para cada frame. El reproductor la reporta a brincos (por bloques de
 * audio), así que aquí se avanza con el reloj de la pantalla y se corrige poquito a poco hacia la
 * real; si brinca mucho (adelantar, otra canción) se iguala de golpe.
 */
@Composable
private fun rememberSmoothPosition(): State<Long> {
    val player = LocalApp.current.player
    val pos = remember { mutableLongStateOf(player.positionMs()) }
    val animating = com.marco.audiopro.ui.components.rememberAnimating()
    LaunchedEffect(player) {
        var est = player.positionMs().toDouble()
        var last = 0L
        com.marco.audiopro.ui.components.animationFrames(animating, lively = { true }) { t ->
            val dt = if (last == 0L) 0.0 else (t - last) / 1e6
            last = t
            val raw = player.positionMs()
            if (player.state.value.isPlaying) {
                est += dt
                val err = raw - est
                if (abs(err) > 350) est = raw.toDouble() else est += err * 0.06
            } else est = raw.toDouble()
            pos.longValue = est.toLong()
        }
    }
    return pos
}

private val Glow = Shadow(Color.White.copy(alpha = 0.55f), Offset.Zero, 28f)

/** Modo "Portada": la portada en grande flotando y latiendo con el bajo, con la canción y su avance. */
@Composable
private fun CoverStage(song: Song, durationMs: Long, beat: State<Float>, bass: State<Float>, clock: State<Float>) {
    val pos = rememberSmoothPosition()
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth * 0.5f, maxHeight * 0.52f)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CoverArt(
                song.coverArt,
                Modifier.size(side).graphicsLayer {
                    val sc = 1f + 0.035f * bass.value + 0.05f * beat.value
                    scaleX = sc; scaleY = sc
                    rotationZ = sin(clock.value * 0.5f) * 1.6f
                    translationY = sin(clock.value * 0.8f) * 8f * density
                    shadowElevation = 40f * density; shape = RoundedCornerShape(18.dp); clip = true
                },
                size = 1000, corner = 18.dp,
            )
            Spacer(Modifier.size(28.dp))
            Text(song.title, style = Display.copy(fontSize = 40.sp, color = Color.White, shadow = Glow), textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.size(6.dp))
            Text(
                listOfNotNull(song.artist, song.album).joinToString("  ·  ").uppercase(), fontSize = 15.sp, letterSpacing = 4.sp,
                color = Color.White.copy(alpha = 0.75f), textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.size(22.dp))
            Box(
                Modifier.width(side).padding(horizontal = 4.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.18f))
                    .drawWithContent {
                        val f = if (durationMs > 0) (pos.value.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
                        drawRect(Color.White, size = Size(size.width * f, size.height))
                    }.size(width = side, height = 4.dp),
            )
        }
    }
}

/** Modo "Solo visual": sólo los efectos; al cambiar de canción aparece su nombre unos segundos. */
@Composable
private fun NowPlayingToast(song: Song) {
    var show by remember(song.id) { mutableStateOf(true) }
    LaunchedEffect(song.id) { delay(5000); show = false }
    Box(Modifier.fillMaxSize().padding(36.dp), contentAlignment = Alignment.BottomEnd) {
        AnimatedVisibility(show, enter = fadeIn(tween(600)), exit = fadeOut(tween(1200))) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CoverArt(song.coverArt, Modifier.size(64.dp), size = 200, corner = 10.dp)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(song.title, style = Display.copy(fontSize = 24.sp, color = Color.White, shadow = Glow))
                    Text((song.artist ?: "").uppercase(), fontSize = 12.sp, letterSpacing = 3.sp, color = Color.White.copy(alpha = 0.7f))
                }
            }
        }
    }
}

/** Elegir el fondo: "Mezcla" (cambian solos) o uno fijo. */
@Composable
private fun FxPicker(current: VisualPreset) {
    var open by remember { mutableStateOf(false) }
    Box {
        Text(
            "Fondo: " + (Immersive.pinned?.label ?: "Mezcla") + " ▾", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.45f)).bouncyClick { open = true }
                .padding(horizontal = 14.dp, vertical = 8.dp),
        )
        androidx.compose.material3.DropdownMenu(open, { open = false }) {
            androidx.compose.material3.DropdownMenuItem(
                text = { Text("Mezcla automática" + if (Immersive.pinned == null) "  ✓" else "") },
                onClick = { Immersive.pinned = null; open = false },
            )
            BasePool.forEach { p ->
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(p.label + if (Immersive.pinned == p) "  ✓" else if (Immersive.pinned == null && current == p) "  (ahora)" else "") },
                    onClick = { Immersive.pinned = p; open = false },
                )
            }
        }
    }
}
