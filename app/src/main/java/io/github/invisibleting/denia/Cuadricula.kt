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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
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

private val ES = Locale("es")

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
    LazyVerticalGrid(
        columns = GridCells.Fixed(columnas),
        state = estado,
        modifier = modifier.fillMaxSize(),
        contentPadding = relleno,
    ) {
        if (encabezado != null) item(key = "encabezado", span = { GridItemSpan(maxLineSpan) }, contentType = -1) { encabezado() }
        items(filas.size, key = { i ->
            when (val f = filas[i]) { is Fila.Titulo -> "t$i"; is Fila.Celda -> f.medio.id }
        }, span = { i -> if (filas[i] is Fila.Titulo) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
            contentType = { i -> if (filas[i] is Fila.Titulo) 0 else 1 }) { i ->
            when (val f = filas[i]) {
                is Fila.Titulo -> TituloGrupo(f.texto, f.ids.isNotEmpty() && seleccion.isNotEmpty() && seleccion.containsAll(f.ids), seleccion.isNotEmpty()) { alSeleccionarGrupo(f.ids) }
                is Fila.Celda -> CeldaMedio(f.medio, f.medio.id in seleccion, seleccion.isNotEmpty(), { alTocar(f.indice) }, { alMantener(f.indice) })
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TituloGrupo(texto: String, todo: Boolean, enSeleccion: Boolean, alTocar: () -> Unit) {
    Row(Modifier.fillMaxWidth().combinedClickable(onClick = alTocar).padding(start = 16.dp, end = 12.dp, top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(texto, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        if (enSeleccion) Icon(if (todo) Icons.Filled.CheckCircle else Icons.Outlined.Circle, null,
            tint = if (todo) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, modifier = Modifier.size(22.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CeldaMedio(m: Medio, marcado: Boolean, enSeleccion: Boolean, alTocar: () -> Unit, alMantener: () -> Unit) {
    val escala by animateFloatAsState(if (marcado) 0.84f else 1f, label = "escala")
    val esquinas by animateFloatAsState(if (marcado) 18f else 4f, label = "esquinas")
    Box(Modifier.aspectRatio(1f).padding(1.5.dp).combinedClickable(onClick = alTocar, onLongClick = alMantener)) {
        AsyncImage(
            model = Miniatura(m),
            contentDescription = m.nombre,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
                .graphicsLayer { scaleX = escala; scaleY = escala }
                .clip(RoundedCornerShape(esquinas.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        if (m.esVideo) EtiquetaVideo(m, Modifier.align(Alignment.BottomEnd).padding(5.dp))
        if (m.favorito) Icon(Icons.Filled.Favorite, null, tint = Color.White,
            modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).size(15.dp))
        if (enSeleccion) {
            Box(Modifier.align(Alignment.TopStart).padding(7.dp).size(22.dp).clip(CircleShape)
                .background(if (marcado) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.25f))
                .border(2.dp, Color.White, CircleShape), contentAlignment = Alignment.Center) {
                if (marcado) Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** Pastilla con la duración y, si no es MP4, el formato (MKV, AVI…). */
@Composable
fun EtiquetaVideo(m: Medio, modifier: Modifier = Modifier) {
    val ext = m.nombre.substringAfterLast('.', "").uppercase()
    Row(modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(12.dp))
        val txt = buildString {
            if (m.duracion > 0) append(duracionLegible(m.duracion))
            if (ext.isNotEmpty() && ext != "MP4") { if (isNotEmpty()) append(" · "); append(ext) }
        }
        if (txt.isNotEmpty()) Text(txt, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }
}
