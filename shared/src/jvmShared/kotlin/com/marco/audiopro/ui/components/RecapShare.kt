package com.marco.audiopro.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.LocalPlatformContext
import com.marco.audiopro.core.LocalApp
import com.marco.audiopro.data.Recap
import com.marco.audiopro.platform.encodePng
import com.marco.audiopro.platform.rememberStoryShare
import com.marco.audiopro.platform.sharesToInstagram
import com.marco.audiopro.ui.theme.Display
import com.marco.audiopro.ui.theme.Hifi
import com.marco.audiopro.ui.viz.DuskPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Formatos de la imagen del resumen: historia vertical (1080×1920) o collage cuadrado (1080×1080). */
enum class RecapCardStyle(val label: String) { HISTORIA("Historia"), COLLAGE("Collage") }

/** Portadas ya bajadas para dibujar el resumen. */
private class RecapArt(val albums: List<ImageBitmap?>, val artist: ImageBitmap?, val swatches: List<Color>)

private fun hoursLabel(secs: Long): String { val m = secs / 60; return if (m >= 60) "${m / 60} h ${m % 60} min" else "$m min" }

/**
 * "Compartir tu resumen": la imagen con tu collage de discos (como el de Last.fm), tus horas y tu
 * artista #1. En el celular va a Instagram u otras apps; en la PC se copia y se guarda en Imágenes.
 */
@Composable
fun RecapShareDialog(recap: Recap, onDismiss: () -> Unit) {
    val c = LocalApp.current
    val ctx = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val share = rememberStoryShare()
    var style by remember { mutableStateOf(RecapCardStyle.HISTORIA) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val art by produceState<RecapArt?>(null, recap) {
        value = coroutineScope {
            val albums = recap.topAlbums.take(9).map { (a, _) -> async { runCatching { loadStoryArt(ctx, c.api, a.cover) }.getOrNull() } }
            val artist = async { recap.topArtists.firstOrNull()?.let { (n, _) -> runCatching { loadStoryArt(ctx, c.api, recap.artistCovers[n]) }.getOrNull() } }
            val sw = coverColors(ctx, c.api, recap.topAlbums.firstOrNull()?.first?.cover)?.swatches
            RecapArt(albums.awaitAll(), artist.await(), List(4) { i -> sw?.getOrNull(i) ?: DuskPalette[i] })
        }
    }
    val image by produceState<ImageBitmap?>(null, art, style) {
        val a = art ?: return@produceState
        value = withContext(Dispatchers.Default) { renderRecap(measurer, recap, a, style) }
    }
    val fileName = "Flacker - Tu resumen - ${recap.title}"

    fun go(block: suspend (ImageBitmap) -> Unit) {
        val img = image ?: return
        if (busy) return
        busy = true
        scope.launch { runCatching { block(img) }.onFailure { status = "No se pudo: ${it.message}" }; busy = false }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(16.dp).widthIn(max = 460.dp).fillMaxWidth()
                .shadow(30.dp, RoundedCornerShape(28.dp))
                .glass(RoundedCornerShape(28.dp), Color(0xFF111114).copy(alpha = 0.98f))
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Compartir tu resumen", style = Display.copy(fontSize = 22.sp))
            Text(recap.title, fontSize = 13.sp, color = Hifi.TextDim)
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier.heightIn(max = 470.dp).aspectRatio(if (style == RecapCardStyle.HISTORIA) 9f / 16f else 1f)
                    .shadow(24.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)).background(Color(0xFF0B0C10)),
                contentAlignment = Alignment.Center,
            ) {
                Crossfade(image, animationSpec = tween(220), label = "recapImg") { img ->
                    if (img != null) Image(img, "Vista previa del resumen", Modifier.fillMaxSize())
                    else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Hifi.Accent, strokeWidth = 2.dp) }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RecapCardStyle.entries.forEach { s -> GlassChip(s.label, style == s) { style = s } }
            }
            Spacer(Modifier.height(16.dp))
            Column(Modifier.widthIn(max = 420.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (sharesToInstagram) {
                    StoryAction("Compartir en Instagram", Icons.Default.IosShare, primary = true, busy = busy) {
                        go { img -> status = share(withContext(Dispatchers.Default) { encodePng(img) }, fileName, true) }
                    }
                    Spacer(Modifier.height(8.dp))
                    StoryAction("Otras apps", Icons.Default.IosShare, busy = busy) {
                        go { img -> status = share(withContext(Dispatchers.Default) { encodePng(img) }, fileName, false) }
                    }
                } else {
                    StoryAction("Copiar y guardar imagen", Icons.Default.ContentCopy, primary = true, busy = busy) {
                        go { img -> status = withContext(Dispatchers.IO) { share(encodePng(img), fileName, true) } }
                    }
                }
                status?.let { Text(it, fontSize = 13.sp, color = Hifi.Text, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp)) }
            }
        }
    }
}

private fun canvas(w: Int, h: Int, block: DrawScope.() -> Unit): ImageBitmap {
    val img = ImageBitmap(w, h)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(img), Size(w.toFloat(), h.toFloat()), block)
    return img
}

private fun renderRecap(m: TextMeasurer, r: Recap, a: RecapArt, style: RecapCardStyle): ImageBitmap = when (style) {
    RecapCardStyle.COLLAGE -> canvas(1080, 1080) {
        drawRect(Color(0xFF0B0C10))
        collage(m, r, a, 0f, 0f, 1080f, corner = 0f, labels = true)
    }
    RecapCardStyle.HISTORIA -> canvas(1080, 1920) {
        val sw = a.swatches
        meltedArt(a.albums.firstOrNull(), sw)
        drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.55f), 0.4f to Color.Black.copy(alpha = 0.35f), 1f to Color.Black.copy(alpha = 0.85f)))
        // Cabecera.
        text(m, "MI RESUMEN EN FLACKER", 90f, 130f, 900f, 30f, FontWeight.Bold, Color.White.copy(alpha = 0.7f), spacing = 4f)
        text(m, r.title, 90f, 180f, 900f, 76f, FontWeight.ExtraBold, lines = 2, spacing = -1.5f)
        // El collage 3×3 con sombra.
        val cy = 400f
        for (i in 14 downTo 1) {
            val g = i * 5f
            drawRoundRect(Color.Black.copy(alpha = 0.035f), Offset(90f - g * 0.6f, cy - g * 0.2f + 26f), Size(900f + g * 1.2f, 900f + g * 1.2f), CornerRadius(36f + g))
        }
        collage(m, r, a, 90f, cy, 900f, corner = 36f, labels = false)
        // Los tres números.
        val sy = 1380f
        listOf(hoursLabel(r.secs) to "ESCUCHADO", "${r.plays}" to "CANCIONES", "${r.activeDays}" to "DÍAS").forEachIndexed { i, (v, l) ->
            val x = 90f + i * 300f
            text(m, v, x, sy, 290f, if (v.length > 7) 46f else 64f, FontWeight.ExtraBold, spacing = -1f)
            text(m, l, x, sy + 86f, 290f, 26f, FontWeight.Bold, Color.White.copy(alpha = 0.6f), spacing = 3f)
        }
        // Tu artista #1.
        r.topArtists.firstOrNull()?.let { (name, secs) ->
            val y = 1560f
            drawRoundRect(lerp(sw[0], Color.Black, 0.45f).copy(alpha = 0.85f), Offset(90f, y), Size(900f, 190f), CornerRadius(40f))
            drawRoundRect(Color.White.copy(alpha = 0.10f), Offset(90f, y), Size(900f, 190f), CornerRadius(40f), style = Stroke(2f))
            cover(a.artist, 125f, y + 30f, 130f, 65f, sw, shadow = false)
            text(m, "TU ARTISTA #1", 290f, y + 34f, 660f, 24f, FontWeight.Bold, Color.White.copy(alpha = 0.65f), spacing = 3f)
            text(m, name, 290f, y + 66f, 660f, 50f, FontWeight.ExtraBold)
            text(m, hoursLabel(secs) + " con su música", 290f, y + 128f, 660f, 26f, FontWeight.Medium, Color.White.copy(alpha = 0.75f))
        }
    }
}

/** Collage 3×3 de tus discos; con `labels` lleva título y artista en cada portada (como Last.fm). */
private fun DrawScope.collage(m: TextMeasurer, r: Recap, a: RecapArt, x: Float, y: Float, s: Float, corner: Float, labels: Boolean) {
    val clip = Path().apply { addRoundRect(RoundRect(x, y, x + s, y + s, CornerRadius(corner))) }
    val cell = s / 3f
    clipPath(clip) {
        drawRect(Color(0xFF16161B), Offset(x, y), Size(s, s))
        for (i in 0 until 9) {
            val cx = x + (i % 3) * cell; val cy = y + (i / 3) * cell
            val img = a.albums.getOrNull(i)
            if (img != null) drawImage(img, IntOffset.Zero, IntSize(img.width, img.height), IntOffset(cx.toInt(), cy.toInt()), IntSize(cell.toInt() + 1, cell.toInt() + 1), filterQuality = FilterQuality.High)
            else drawRect(Brush.linearGradient(listOf(a.swatches[i % 4].copy(alpha = 0.5f), Color(0xFF16161B)), Offset(cx, cy), Offset(cx + cell, cy + cell)), Offset(cx, cy), Size(cell, cell))
            val album = r.topAlbums.getOrNull(i)?.first
            if (labels && album != null) {
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)), cy + cell * 0.55f, cy + cell), Offset(cx, cy + cell * 0.55f), Size(cell, cell * 0.45f))
                text(m, album.title, cx + 18f, cy + cell - 82f, cell - 36f, 26f, FontWeight.Bold)
                text(m, album.artist ?: "", cx + 18f, cy + cell - 46f, cell - 36f, 22f, FontWeight.Medium, Color.White.copy(alpha = 0.75f))
            }
        }
    }
}
