package com.marco.audiopro.desktop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Density
import com.marco.audiopro.ui.components.drawFlackerMark
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Exporta el ícono (el vinilo con la calavera, el mismo dibujo de la app) a los PNG de la ventana,
 * el de los recursos y el frente del ícono adaptativo de Android. Luego
 * `python tools/brand/make_ico.py` arma desktop/icon.ico. Correr con MARCO_EXPORT_ICONS=1.
 */
@OptIn(ExperimentalComposeUiApi::class)
class IconExportTest {
    private fun render(px: Int, fraction: Float = 1f): ByteArray {
        val scene = ImageComposeScene(px, px, Density(1f)) {
            Canvas(Modifier.fillMaxSize()) {
                val s = size.minDimension * fraction
                drawFlackerMark(Offset((size.width - s) / 2, (size.height - s) / 2), s)
            }
        }
        return scene.render().encodeToData(EncodedImageFormat.PNG)!!.bytes.also { scene.close() }
    }

    @Test fun export() {
        assumeTrue("Sin MARCO_EXPORT_ICONS", System.getenv("MARCO_EXPORT_ICONS") == "1")
        val root = File(System.getProperty("user.dir")).parentFile
        val icons = File(root, "desktop/src/main/resources/icons")
        for (s in listOf(16, 20, 24, 32, 40, 48, 64, 128, 256)) File(icons, "flacker-$s.png").writeBytes(render(s))
        File(root, "shared/src/commonMain/composeResources/drawable/app_icon.png").writeBytes(render(256))
        // Android adaptativo: 108 dp con zona segura de 66 dp → el disco ocupa ~62 % del lienzo.
        File(root, "app/src/main/res/drawable-nodpi/ic_launcher_fg_ascii.png").writeBytes(render(432, 0.62f))
    }
}
