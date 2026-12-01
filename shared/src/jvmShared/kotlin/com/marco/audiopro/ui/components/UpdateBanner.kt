package com.marco.audiopro.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.marco.audiopro.core.LocalApp
import com.marco.audiopro.core.UpdateState
import com.marco.audiopro.ui.theme.Hifi

/**
 * "Ya salió Flacker 3.4 · Actualizar": baja desde arriba cuando hay versión nueva. Al tocar se
 * descarga con su barra de avance y se instala sola (en la PC se cierra y se vuelve a abrir).
 */
@Composable
fun UpdateBanner(modifier: Modifier = Modifier) {
    val updates = LocalApp.current.updates ?: return
    val state by updates.state.collectAsState()
    // Lo último que se mostró, para que no se vacíe mientras se va.
    val shown = remember { arrayOfNulls<UpdateState>(1) }
    if (state != UpdateState.Idle) shown[0] = state
    val s = shown[0]
    AnimatedVisibility(
        state != UpdateState.Idle, modifier,
        enter = fadeIn(tween(300)) + slideInVertically(tween(420)) { -it },
        exit = fadeOut(tween(200)) + slideOutVertically(tween(260)) { -it },
    ) {
        if (s == null) return@AnimatedVisibility
        val release = when (s) {
            is UpdateState.Available -> s.release
            is UpdateState.Downloading -> s.release
            is UpdateState.Installing -> s.release
            is UpdateState.Failed -> s.release
            UpdateState.Idle -> return@AnimatedVisibility
        }
        Column(
            Modifier.widthIn(max = 460.dp).shadow(18.dp, RoundedCornerShape(22.dp))
                .glass(RoundedCornerShape(22.dp), Hifi.PanelHi.copy(alpha = 0.96f)).padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(Hifi.Accent.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.SystemUpdate, null, tint = Hifi.Accent, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Ya salió Flacker ${release.version}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Hifi.Text)
                    Text(
                        when (s) {
                            is UpdateState.Downloading -> "Descargando… ${(s.progress * 100).toInt()} %"
                            is UpdateState.Installing -> if (LocalApp.current.isDesktop) "Instalando: Flacker se cierra y se vuelve a abrir" else "Confirma en el instalador de Android"
                            is UpdateState.Failed -> s.message
                            else -> release.title.substringAfter("—", release.title).trim()
                        },
                        fontSize = 12.sp, color = if (s is UpdateState.Failed) Hifi.LedRed else Hifi.TextDim, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(10.dp))
                when (s) {
                    is UpdateState.Available, is UpdateState.Failed -> {
                        Text(
                            if (s is UpdateState.Failed) "Reintentar" else "Actualizar", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(Hifi.Accent).bouncyClick { updates.install() }.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                        Box(Modifier.padding(start = 4.dp).size(30.dp).clip(CircleShape).bouncyClick { updates.dismiss() }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Close, "Ahora no", tint = Hifi.TextDim, modifier = Modifier.size(16.dp))
                        }
                    }
                    else -> {}
                }
            }
            if (s is UpdateState.Downloading || s is UpdateState.Installing) {
                val p by animateFloatAsState(if (s is UpdateState.Downloading) s.progress else 1f, tween(250), label = "updateProgress")
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f))) {
                    Box(Modifier.fillMaxWidth(p.coerceAtLeast(0.02f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(Hifi.Accent))
                }
            }
        }
    }
}
