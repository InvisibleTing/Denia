package io.github.invisibleting.denia

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Visor a pantalla completa: deslizar entre fotos, pellizcar o doble toque para acercar.
 * Los videos muestran su portada y se abren en el reproductor.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Visor(lista: List<Medio>, inicio: Int, alCerrar: () -> Unit) {
    val ctx = LocalContext.current
    val acciones = rememberAcciones()
    val vivos by Galeria.medios.collectAsState()
    val items = remember { mutableStateListOf(*lista.toTypedArray()) }
    val pager = rememberPagerState(initialPage = inicio.coerceIn(0, (lista.size - 1).coerceAtLeast(0))) { items.size }
    var ui by remember { mutableStateOf(true) }
    var acercado by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    BackHandler { alCerrar() }
    LaunchedEffect(items.size) { if (items.isEmpty()) alCerrar() }
    if (items.isEmpty()) return

    // Los favoritos cambian fuera del visor: se lee el estado actual de Android.
    val porId = remember(vivos) { vivos.associateBy { it.id } }
    val actual = items.getOrNull(pager.currentPage)?.let { porId[it.id] ?: it } ?: return
    val externo = actual.id < 0

    Box(Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) {}) {
        HorizontalPager(state = pager, userScrollEnabled = !acercado, beyondViewportPageCount = 1,
            key = { items[it].id }, modifier = Modifier.fillMaxSize()) { p ->
            val m = items[p]
            if (m.esVideo) PortadaVideo(m, { ui = !ui }) { acciones.reproducir(m, items) }
            else ImagenAcercable(m, esActual = p == pager.currentPage, alTocar = { ui = !ui }, alAcercar = { acercado = it })
        }

        AnimatedVisibility(ui, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
            Row(Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent)))
                .statusBarsPadding().padding(4.dp, 4.dp, 4.dp, 18.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = alCerrar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = Color.White) }
                Column(Modifier.weight(1f)) {
                    Text(actual.nombre, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (!externo) Text(fechaLarga(actual.fecha), color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelMedium)
                }
                if (items.size > 1) Text("${pager.currentPage + 1}/${items.size}", color = Color.White.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(end = 4.dp))
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Más", tint = Color.White) }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem(text = { Text("Abrir con…") }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, null) },
                            onClick = { menu = false; acciones.abrirCon(actual) })
                        if (!actual.esVideo) DropdownMenuItem(text = { Text("Usar como fondo o contacto") }, leadingIcon = { Icon(Icons.Filled.Wallpaper, null) },
                            onClick = { menu = false; acciones.usarComo(actual) })
                        if (!externo) DropdownMenuItem(text = { Text("Borrar para siempre") }, leadingIcon = { Icon(Icons.Filled.Delete, null) },
                            onClick = { menu = false; acciones.borrarParaSiempre(listOf(actual)) { ok -> if (ok) items.removeAll { it.id == actual.id } } })
                    }
                }
            }
        }

        AnimatedVisibility(ui, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
            Row(Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))))
                .navigationBarsPadding().padding(top = 24.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly) {
                BotonVisor(Icons.Filled.Share, "Compartir") { acciones.compartir(listOf(actual)) }
                if (!externo) BotonVisor(if (actual.favorito) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Favorito") {
                    acciones.favorito(listOf(actual), !actual.favorito)
                }
                BotonVisor(Icons.Filled.Info, "Detalles") { info = true }
                if (!externo) BotonVisor(Icons.Filled.Delete, "Eliminar") {
                    acciones.eliminar(listOf(actual)) { ok -> if (ok) items.removeAll { it.id == actual.id } }
                }
            }
        }
    }

    if (info) ModalBottomSheet(onDismissRequest = { info = false }) {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 32.dp)) {
            Text("Detalles", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Dato("Nombre", actual.nombre)
            if (!externo) Dato("Fecha", fechaLarga(actual.fecha))
            if (actual.tamano > 0) Dato("Tamaño", tamanoLegible(actual.tamano))
            if (actual.ancho > 0) Dato("Resolución", "${actual.ancho} × ${actual.alto}  (${"%.1f".format(actual.ancho * actual.alto / 1_000_000f)} MP)")
            if (actual.esVideo && actual.duracion > 0) Dato("Duración", duracionLegible(actual.duracion))
            Dato("Tipo", actual.mime)
            Dato("Ubicación", actual.rutaCompleta.ifBlank { actual.rutaRelativa.ifBlank { actual.uri.toString() } })
        }
    }
}

@Composable
private fun Dato(t: String, v: String) {
    Column(Modifier.padding(top = 14.dp)) {
        Text(t, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(v, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun BotonVisor(icono: androidx.compose.ui.graphics.vector.ImageVector, texto: String, alTocar: () -> Unit) {
    Column(Modifier.clip(CircleShape).clickable(onClick = alTocar).padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icono, texto, tint = Color.White)
        Text(texto, color = Color.White, style = MaterialTheme.typography.labelSmall)
    }
}

fun fechaLarga(ms: Long): String =
    SimpleDateFormat("EEEE d 'de' MMMM 'de' yyyy, HH:mm", Locale("es")).format(Date(ms)).replaceFirstChar { it.uppercase() }

@Composable
private fun PortadaVideo(m: Medio, alTocar: () -> Unit, alReproducir: () -> Unit) {
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures(onTap = { alTocar() }) }, contentAlignment = Alignment.Center) {
        AsyncImage(Miniatura(m, 1024), m.nombre, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        Box(Modifier.size(84.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)).clickable(onClick = alReproducir),
            contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.PlayArrow, "Reproducir", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(48.dp))
        }
        EtiquetaVideo(m, Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp))
    }
}

/** Imagen con pellizco y doble toque. Mientras está acercada, el deslizamiento mueve la foto en vez de pasar a la siguiente. */
@Composable
private fun ImagenAcercable(m: Medio, esActual: Boolean, alTocar: () -> Unit, alAcercar: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    var escala by remember { mutableFloatStateOf(1f) }
    var desp by remember { mutableStateOf(Offset.Zero) }
    // Al pasar a otra foto, esta vuelve a su tamaño normal.
    LaunchedEffect(esActual) { if (!esActual) { escala = 1f; desp = Offset.Zero } }
    LaunchedEffect(escala > 1.01f, esActual) { if (esActual) alAcercar(escala > 1.01f) }
    val modelo = remember(m.uri) { ImageRequest.Builder(ctx).data(m.uri).size(2560).build() }
    Box(Modifier.fillMaxSize()
        .pointerInput(Unit) {
            detectTapGestures(onTap = { alTocar() }, onDoubleTap = { p ->
                if (escala > 1.01f) { escala = 1f; desp = Offset.Zero }
                else {
                    escala = 2.5f
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val maxX = size.width * (escala - 1) / 2; val maxY = size.height * (escala - 1) / 2
                    val d = (c - p) * (escala - 1)
                    desp = Offset(d.x.coerceIn(-maxX, maxX), d.y.coerceIn(-maxY, maxY))
                }
            })
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                do {
                    val ev = awaitPointerEvent()
                    val dedos = ev.changes.count { it.pressed }
                    if (dedos >= 2 || escala > 1.01f) {
                        escala = (escala * ev.calculateZoom()).coerceIn(1f, 6f)
                        val pan = ev.calculatePan()
                        val maxX = size.width * (escala - 1) / 2; val maxY = size.height * (escala - 1) / 2
                        desp = if (escala <= 1.01f) Offset.Zero
                        else Offset((desp.x + pan.x).coerceIn(-maxX, maxX), (desp.y + pan.y).coerceIn(-maxY, maxY))
                        ev.changes.forEach { if (it.positionChanged()) it.consume() }
                    }
                } while (ev.changes.any { it.pressed })
            }
        }) {
        AsyncImage(modelo, m.nombre, Modifier.fillMaxSize().graphicsLayer {
            scaleX = escala; scaleY = escala; translationX = desp.x; translationY = desp.y
        }, contentScale = ContentScale.Fit)
    }
}
