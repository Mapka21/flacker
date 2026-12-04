package com.marco.audiopro.ui.screens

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed as rowItemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.marco.audiopro.core.LocalApp
import com.marco.audiopro.data.info.LfFriend
import com.marco.audiopro.ui.FriendRoute
import com.marco.audiopro.ui.LastFmRoute
import com.marco.audiopro.ui.components.ArrowRow
import com.marco.audiopro.ui.components.Load
import com.marco.audiopro.ui.components.SectionHeader
import com.marco.audiopro.ui.components.appear
import com.marco.audiopro.ui.components.bouncyClick
import com.marco.audiopro.ui.components.glass
import com.marco.audiopro.ui.components.rememberLoad
import com.marco.audiopro.ui.components.rememberLoopPhase
import com.marco.audiopro.ui.theme.Display
import com.marco.audiopro.ui.theme.Hifi
import com.marco.audiopro.ui.theme.Mono

/** Verde de "escuchando ahorita" (en vivo). */
private val LiveGreen = Color(0xFF3DDC84)

/** "hace 5 min", "hace 2 h", "hace 3 d". */
internal fun agoShort(epochS: Long?): String {
    if (epochS == null) return "ahorita"
    val m = (System.currentTimeMillis() / 1000 - epochS) / 60
    return when {
        m < 1 -> "hace un momento"
        m < 60 -> "hace $m min"
        m < 60 * 24 -> "hace ${m / 60} h"
        else -> "hace ${m / 60 / 24} d"
    }
}

/**
 * Amigos: tus amigos de Last.fm (tu perfil va ligado a Last.fm) con lo que están escuchando
 * ahorita o lo último que oyeron. Tocar uno abre su perfil completo. Sin Last.fm, te pide ligarlo.
 */
@Composable
fun FriendsScreen(nav: NavController) {
    val c = LocalApp.current
    val prefs by c.settings.prefs.collectAsState()
    if (prefs.lastFmUser.isBlank() || prefs.lastFmKey.isBlank()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Group, null, tint = Hifi.TextDim, modifier = Modifier.size(56.dp))
            Spacer(Modifier.height(14.dp))
            Text("Tus amigos viven en Last.fm", style = Display.copy(fontSize = 24.sp))
            Text("Liga tu cuenta de Last.fm para ver qué están escuchando tus amigos y sus perfiles.", color = Hifi.TextDim, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(18.dp))
            Text(
                "Ligar Last.fm", color = Color.Black, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Hifi.Accent).bouncyClick { nav.navigate(LastFmRoute) }.padding(horizontal = 22.dp, vertical = 12.dp),
            )
        }
        return
    }
    val load = rememberLoad("friends" to prefs.lastFmUser) { c.lastFm.friends(prefs.lastFmKey, prefs.lastFmUser) }
    LazyVerticalGrid(
        GridCells.Adaptive(if (c.isDesktop) 300.dp else 260.dp), Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 30.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.statusBarsPadding().padding(top = 18.dp, bottom = 6.dp)) {
                Text("Amigos", style = Display.copy(fontSize = 34.sp))
                Text("Lo que están escuchando tus amigos de Last.fm, en vivo.", fontSize = 13.sp, color = Hifi.TextDim)
            }
        }
        when (val s = load.state.value) {
            is Load.Ok -> {
                if (s.value.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                    Text("Todavía no tienes amigos en Last.fm. Agrégalos en last.fm y aquí aparecen.", color = Hifi.TextDim, modifier = Modifier.padding(top = 20.dp))
                }
                itemsIndexed(s.value, key = { _, f -> f.user.name }) { i, f -> FriendCard(f, i) { nav.navigate(FriendRoute(f.user.name)) } }
            }
            is Load.Err -> item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Text("No se pudieron leer tus amigos: ${s.message}", color = Hifi.LedRed, modifier = Modifier.padding(top = 20.dp))
                    TextButton(onClick = { load.retry() }) { Text("Reintentar", color = Hifi.Accent) }
                }
            }
            else -> item(span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Hifi.Accent, strokeWidth = 2.dp) }
            }
        }
    }
}

@Composable
private fun Avatar(url: String?, size: androidx.compose.ui.unit.Dp, live: Boolean) {
    Box {
        Box(Modifier.size(size).clip(CircleShape).background(Hifi.PanelHi), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Person, null, tint = Hifi.TextFaint, modifier = Modifier.size(size * 0.5f))
            if (url != null) NetImage(url, Modifier.fillMaxSize(), corner = size)
        }
        if (live) {
            val p by rememberLoopPhase(1600)
            val pulse = 0.5f + 0.5f * (1f - kotlin.math.abs(2f * p - 1f))
            Box(
                Modifier.align(Alignment.BottomEnd).size(size * 0.28f).clip(CircleShape).background(Hifi.Panel).padding(2.dp)
                    .clip(CircleShape).background(LiveGreen.copy(alpha = 0.55f + 0.45f * pulse)),
            )
        }
    }
}

@Composable
private fun FriendCard(f: LfFriend, order: Int, onClick: () -> Unit) {
    val s = f.last
    Row(
        Modifier.appear(order).fillMaxWidth().glass(RoundedCornerShape(20.dp), Color.White.copy(alpha = 0.05f)).bouncyClick(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(f.user.image, 58.dp, f.nowPlaying)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(f.user.realName ?: f.user.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (s != null) {
                Text(
                    if (f.nowPlaying) "ESCUCHANDO AHORITA" else agoShort(s.time).uppercase(),
                    style = Mono.copy(color = if (f.nowPlaying) LiveGreen else Hifi.TextFaint, fontSize = 9.sp, letterSpacing = 1.sp),
                    modifier = Modifier.padding(top = 2.dp),
                )
                Text("${s.title} · ${s.artist}", fontSize = 13.sp, color = Hifi.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else Text("Sin scrobbles todavía", fontSize = 13.sp, color = Hifi.TextFaint)
        }
        if (s?.image != null) {
            Spacer(Modifier.width(10.dp))
            NetImage(s.image, Modifier.size(52.dp).shadow(10.dp, RoundedCornerShape(8.dp)), corner = 8.dp)
        }
    }
}

/**
 * Inicio: tus amigos con lo que traen sonando, en una fila de avatares (los que escuchan ahorita,
 * primero y con su punto verde). No aparece sin Last.fm o sin amigos.
 */
@Composable
fun FriendsNowRow(nav: NavController) {
    val c = LocalApp.current
    val prefs by c.settings.prefs.collectAsState()
    if (prefs.lastFmUser.isBlank() || prefs.lastFmKey.isBlank()) return
    val load = rememberLoad("friends" to prefs.lastFmUser) { c.lastFm.friends(prefs.lastFmKey, prefs.lastFmUser) }
    val friends = (load.state.value as? Load.Ok<List<LfFriend>>)?.value.orEmpty()
    if (friends.isEmpty()) return
    SectionHeader("Tus amigos ahora") {
        TextButton(onClick = { nav.navigate(com.marco.audiopro.ui.FriendsRoute) }) { Text("Ver todos", color = Hifi.TextDim, fontSize = 13.sp) }
    }
    ArrowRow(contentPadding = PaddingValues(horizontal = 16.dp), spacing = 18.dp) {
        rowItemsIndexed(friends.take(16), key = { _, f -> f.user.name }) { i, f ->
            Column(
                Modifier.width(96.dp).appear(i).bouncyClick { nav.navigate(FriendRoute(f.user.name)) }.graphicsLayer { alpha = if (f.last == null) 0.6f else 1f },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Avatar(f.user.image, 84.dp, f.nowPlaying)
                Spacer(Modifier.height(8.dp))
                Text(f.user.realName ?: f.user.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(f.last?.let { if (f.nowPlaying) it.artist else agoShort(it.time) } ?: "", fontSize = 11.sp, color = if (f.nowPlaying) LiveGreen else Hifi.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Inicio: lo último que scrobbleaste (Last.fm), con cuándo. Tocar uno lo busca en tu biblioteca. */
@Composable
fun RecentScrobblesRow(nav: NavController) {
    val c = LocalApp.current
    val prefs by c.settings.prefs.collectAsState()
    if (prefs.lastFmUser.isBlank() || prefs.lastFmKey.isBlank()) return
    val load = rememberLoad("recentScrobbles" to prefs.lastFmUser) { c.lastFm.recent(prefs.lastFmKey, prefs.lastFmUser, 20) }
    val list = (load.state.value as? Load.Ok<List<com.marco.audiopro.data.info.LfScrobble>>)?.value.orEmpty().filter { it.time != null }
    if (list.isEmpty()) return
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    SectionHeader("Lo último que scrobbleaste") {
        TextButton(onClick = { nav.navigate(LastFmRoute) }) { Text("Mi Last.fm", color = Hifi.TextDim, fontSize = 13.sp) }
    }
    ArrowRow(contentPadding = PaddingValues(horizontal = 16.dp), spacing = 14.dp) {
        rowItemsIndexed(list, key = { i, s -> "$i${s.title}${s.time}" }) { i, s ->
            Column(Modifier.width(150.dp).appear(i).bouncyClick { scope.openTrack(c, nav, s.title, s.artist) }) {
                NetImage(s.image, Modifier.size(150.dp).shadow(12.dp, RoundedCornerShape(10.dp)), corner = 10.dp)
                Spacer(Modifier.height(8.dp))
                Text(s.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${s.artist} · ${agoShort(s.time)}", fontSize = 11.sp, color = Hifi.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
