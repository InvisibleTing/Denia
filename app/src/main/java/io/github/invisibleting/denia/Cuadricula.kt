package io.github.invisibleting.denia

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal val ES = Locale("es")

/** «Hoy», «Ayer», «lunes 28 de diciembre», «3 de marzo de 2024». */
fun tituloDia(ms: Long): String {
    val hoy = Calendar.getInstance()
    val d = Calendar.getInstance().apply { timeInMillis = ms }
    fun mismoDia(a: Calendar, b: Calendar) = a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    if (mismoDia(hoy, d)) return "Hoy"
    val ayer = (hoy.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
    if (mismoDia(ayer, d)) return "Ayer"
    val fmt = if (hoy.get(Calendar.YEAR) == d.get(Calendar.YEAR)) "EEEE d 'de' MMMM" else "d 'de' MMMM 'de' yyyy"
    return SimpleDateFormat(fmt, ES).format(d.time).replaceFirstChar { it.uppercase() }
}

private fun claveDia(ms: Long): Int {
    val c = Calendar.getInstance().apply { timeInMillis = ms }
    return c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR)
}

private sealed interface Fila {
    data class Titulo(val texto: String, val ids: List<Long>) : Fila
    data class Celda(val medio: Medio, val indice: Int) : Fila
}

/**
 * Cuadrícula de fotos y videos. Con [agrupar] pone un título por día (tocarlo selecciona todo ese día).
 * Toque: abre (o marca, si hay selección). Mantener: empieza a seleccionar.
 */
@Composable
fun CuadriculaMedios(
    medios: List<Medio>,
    columnas: Int,
    seleccion: Set<Long>,
    alTocar: (Int) -> Unit,
    alMantener: (Int) -> Unit,
    alSeleccionarGrupo: (List<Long>) -> Unit,
    modifier: Modifier = Modifier,
    agrupar: Boolean = true,
    estado: LazyGridState = rememberLazyGridState(),
    relleno: PaddingValues = PaddingValues(bottom = 96.dp),
    encabezado: (@Composable () -> Unit)? = null,
) {
    val filas = remember(medios, agrupar) {
        val out = ArrayList<Fila>(medios.size + 64)
        if (!agrupar) medios.forEachIndexed { i, m -> out += Fila.Celda(m, i) }
        else {
            var i = 0
            while (i < medios.size) {
                val k = claveDia(medios[i].fecha)
                var j = i
                while (j < medios.size && claveDia(medios[j].fecha) == k) j++
                out += Fila.Titulo(tituloDia(medios[i].fecha), medios.subList(i, j).map { it.id })
                for (x in i until j) out += Fila.Celda(medios[x], x)
                i = j
            }
        }
        out
    }
    val scope = rememberCoroutineScope()
    val desfase = if (encabezado != null) 1 else 0
    Box(modifier.fillMaxSize()) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columnas),
        state = estado,
        modifier = Modifier.fillMaxSize(),
        contentPadding = relleno,
    ) {
        if (encabezado != null) item(key = "encabezado", span = { GridItemSpan(maxLineSpan) }, contentType = -1) { encabezado() }
        items(filas.size, key = { i ->
            when (val f = filas[i]) { is Fila.Titulo -> "t$i"; is Fila.Celda -> f.medio.id }
        }, span = { i -> if (filas[i] is Fila.Titulo) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
            contentType = { i -> if (filas[i] is Fila.Titulo) 0 else 1 }) { i ->
            when (val f = filas[i]) {
                is Fila.Titulo -> TituloGrupo(f.texto, f.ids.size, f.ids.isNotEmpty() && seleccion.isNotEmpty() && seleccion.containsAll(f.ids), seleccion.isNotEmpty()) { alSeleccionarGrupo(f.ids) }
                is Fila.Celda -> CeldaMedio(f.medio, f.medio.id in seleccion, seleccion.isNotEmpty(), { alTocar(f.indice) }, { alMantener(f.indice) },
                    Modifier.animateItem(fadeInSpec = tween(260), placementSpec = spring(stiffness = 500f), fadeOutSpec = tween(160)))
            }
        }
    }
    // Barra para saltar por meses: aparece al desplazarse, con la fecha al arrastrar.
    if (agrupar && medios.size > 150) BarraMeses(estado, filas.size + desfase, Modifier.align(Alignment.CenterEnd).padding(top = relleno.calculateTopPadding() + 80.dp, bottom = 130.dp)) { idx ->
        val k = (idx - desfase).coerceIn(0, filas.lastIndex)
        var x = k
        while (x < filas.size && filas[x] !is Fila.Celda) x++
        val m = (filas.getOrNull(x) as? Fila.Celda)?.medio ?: (filas.getOrNull(k) as? Fila.Celda)?.medio
        if (m == null || m.fecha <= 0) "" else SimpleDateFormat("MMMM yyyy", ES).format(java.util.Date(m.fecha)).replaceFirstChar { it.uppercase() }
    }
    }
}

/** Riel a la derecha de la cuadrícula para saltar rápido; muestra el mes mientras se arrastra. */
@Composable
private fun BarraMeses(estado: LazyGridState, total: Int, modifier: Modifier, etiqueta: (Int) -> String) {
    val scope = rememberCoroutineScope()
    var arrastrando by remember { mutableStateOf(false) }
    var fraccion by remember { mutableFloatStateOf(0f) }
    var visible by remember { mutableStateOf(false) }
    val desplazando = estado.isScrollInProgress
    LaunchedEffect(desplazando, arrastrando) {
        if (desplazando || arrastrando) visible = true else { delay(1400); visible = false }
    }
    val alfa by animateFloatAsState(if (visible) 1f else 0f, tween(250), label = "riel")
    val actual by remember(total) { derivedStateOf { if (total <= 1) 0f else estado.firstVisibleItemIndex.toFloat() / (total - 1) } }
    val f = if (arrastrando) fraccion else actual
    val p = MaterialTheme.colorScheme.primary; val a = MaterialTheme.colorScheme.tertiary
    BoxWithConstraints(modifier.fillMaxHeight().width(160.dp).graphicsLayer { alpha = alfa }) {
        val altoRiel = constraints.maxHeight.toFloat()
        val altoPomo = with(LocalDensity.current) { 46.dp.toPx() }
        val y = (f * (altoRiel - altoPomo)).coerceAtLeast(0f)
        if (arrastrando) {
            val texto = etiqueta((fraccion * (total - 1)).toInt())
            if (texto.isNotEmpty()) Text(texto, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.align(Alignment.TopEnd).offset { IntOffset(-34.dp.roundToPx(), y.toInt() + 6.dp.roundToPx()) }
                    .clip(RoundedCornerShape(50)).background(Brush.linearGradient(listOf(p, a))).padding(horizontal = 14.dp, vertical = 7.dp))
        }
        Box(Modifier.align(Alignment.TopEnd).fillMaxHeight().width(30.dp)
            .pointerInput(total, altoRiel, visible) {
                if (!visible) return@pointerInput      // escondido no estorba los toques
                detectVerticalDragGestures(
                    onDragStart = { o -> arrastrando = true; fraccion = ((o.y - altoPomo / 2) / (altoRiel - altoPomo)).coerceIn(0f, 1f) },
                    onDragEnd = { arrastrando = false }, onDragCancel = { arrastrando = false },
                ) { c, d ->
                    c.consume()
                    fraccion = (fraccion + d / (altoRiel - altoPomo)).coerceIn(0f, 1f)
                    scope.launch { estado.scrollToItem((fraccion * (total - 1)).toInt()) }
                }
            }) {
            Box(Modifier.align(Alignment.TopCenter).offset { IntOffset(0, y.toInt()) }.size(8.dp, 46.dp).clip(RoundedCornerShape(50))
                .background(Brush.verticalGradient(listOf(p, a))))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TituloGrupo(texto: String, cantidad: Int, todo: Boolean, enSeleccion: Boolean, alTocar: () -> Unit) {
    Row(Modifier.fillMaxWidth().combinedClickable(onClick = alTocar).padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.vidrio(RoundedCornerShape(50)).padding(start = 10.dp, end = 12.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Destello(tam = 11.dp)
            Text(texto, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 6.dp))
            Text(" · $cantidad", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(Modifier.weight(1f))
        if (enSeleccion) MarcaEstrella(todo)
    }
}

/** Marca de selección de Remi: un ✦ en lugar de la palomita. */
@Composable
fun MarcaEstrella(marcado: Boolean, modifier: Modifier = Modifier) {
    val p = MaterialTheme.colorScheme.primary; val a = MaterialTheme.colorScheme.tertiary
    val k by animateFloatAsState(if (marcado) 1f else 0f, spring(dampingRatio = 0.45f, stiffness = 600f), label = "marca")
    Box(modifier.size(24.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.22f * (1 - k)))
        .background(Brush.linearGradient(listOf(p.copy(alpha = k), a.copy(alpha = k))))
        .border(2.dp, Color.White, CircleShape), contentAlignment = Alignment.Center) {
        if (k > 0.01f) androidx.compose.foundation.Canvas(Modifier.size(14.dp).graphicsLayer { scaleX = k; scaleY = k; rotationZ = (1 - k) * 90f }) {
            drawPath(caminoDestello(center, size.minDimension / 2, 0.22f), Color.White)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CeldaMedio(m: Medio, marcado: Boolean, enSeleccion: Boolean, alTocar: () -> Unit, alMantener: () -> Unit, modifier: Modifier = Modifier) {
    val escala by animateFloatAsState(if (marcado) 0.86f else 1f, spring(dampingRatio = 0.55f, stiffness = 500f), label = "escala")
    val esquinas by animateFloatAsState(if (marcado) 24f else 14f, label = "esquinas")
    var centro by remember { mutableStateOf(Offset.Zero) }
    Box(modifier.aspectRatio(1f).padding(2.dp)
        .onGloballyPositioned { val b = it.boundsInWindow(); centro = b.center }
        .combinedClickable(onClick = { Interfaz.origen = centro; alTocar() }, onLongClick = alMantener)) {
        AsyncImage(
            model = Miniatura(m),
            contentDescription = m.nombre,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
                .graphicsLayer { scaleX = escala; scaleY = escala }
                .clip(RoundedCornerShape(esquinas.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        if (marcado) Box(Modifier.fillMaxSize().graphicsLayer { scaleX = escala; scaleY = escala }.clip(RoundedCornerShape(esquinas.dp))
            .border(2.5.dp, degradadoMarca(), RoundedCornerShape(esquinas.dp)))
        if (m.esVideo) EtiquetaVideo(m, Modifier.align(Alignment.BottomEnd).padding(6.dp))
        if (m.favorito) Icon(Icons.Rounded.Favorite, null, tint = Color.White,
            modifier = Modifier.align(Alignment.BottomStart).padding(7.dp).size(15.dp))
        if (enSeleccion) MarcaEstrella(marcado, Modifier.align(Alignment.TopStart).padding(7.dp))
    }
}

/** Pastilla con la duración y, si no es MP4, el formato (MKV, AVI…). */
@Composable
fun EtiquetaVideo(m: Medio, modifier: Modifier = Modifier) {
    val ext = m.nombre.substringAfterLast('.', "").uppercase()
    Row(modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(12.dp))
        val txt = buildString {
            if (m.duracion > 0) append(duracionLegible(m.duracion))
            if (ext.isNotEmpty() && ext != "MP4") { if (isNotEmpty()) append(" · "); append(ext) }
        }
        if (txt.isNotEmpty()) Text(txt, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }
}
