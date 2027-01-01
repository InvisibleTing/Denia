package io.github.invisibleting.denia

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

enum class Filtro(val titulo: String) { Todo("Todo"), Fotos("Fotos"), Videos("Videos"), Favoritos("Favoritos") }

fun List<Medio>.filtrar(f: Filtro) = when (f) {
    Filtro.Todo -> this
    Filtro.Fotos -> filter { !it.esVideo }
    Filtro.Videos -> filter { it.esVideo }
    Filtro.Favoritos -> filter { it.favorito }
}

/** Línea de tiempo con todas las fotos y videos, agrupados por día. */
@Composable
fun PantallaFotos(abrirVisor: (List<Medio>, Int) -> Unit) {
    val todos by Galeria.medios.collectAsState()
    val cargando by Galeria.cargando.collectAsState()
    var filtro by rememberSaveable { mutableStateOf(Filtro.Todo) }
    var columnas by remember { mutableIntStateOf(Prefs.columnas) }
    val lista = remember(todos, filtro) { todos.filtrar(filtro) }
    Column(Modifier.fillMaxSize()) {
        ZonaSeleccionable(
            lista = lista,
            columnas = columnas,
            titulo = "Denia",
            subtitulo = if (todos.isEmpty()) null else "${todos.count { !it.esVideo }} fotos · ${todos.count { it.esVideo }} videos",
            alVolver = null,
            extra = {
                IconButton(onClick = { columnas = if (columnas >= 6) 3 else columnas + 1; Prefs.columnas = columnas }) {
                    Icon(Icons.Filled.GridView, "Cambiar tamaño")
                }
            },
            filtros = {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Filtro.entries.forEach { f -> FilterChip(selected = f == filtro, onClick = { filtro = f }, label = { Text(f.titulo) }) }
                }
            },
            vacio = {
                if (cargando) CircularProgressIndicator()
                else Text(if (filtro == Filtro.Todo) "No hay fotos ni videos todavía" else "Nada en «${filtro.titulo}»",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            },
            abrirVisor = abrirVisor,
            portada = if (!Prefs.portada) null else ({
                PortadaFotos(todos.count { !it.esVideo }, todos.count { it.esVideo }) {
                    columnas = if (columnas >= 6) 3 else columnas + 1; Prefs.columnas = columnas
                }
            }),
        )
    }
}

private fun saludo(): String = when (java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Buenos días"
    in 12..18 -> "Buenas tardes"
    else -> "Buenas noches"
}

/** Portada de la línea de tiempo: el fondo vivo con el nombre y el resumen encima. Se va al bajar. */
@Composable
private fun PortadaFotos(fotos: Int, videos: Int, alCambiarColumnas: () -> Unit) {
    val sombra = Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 2f), 14f)
    Box(Modifier.fillMaxWidth().height(320.dp)) {
        FondoVivo(Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            0f to Color.Black.copy(alpha = 0.35f), 0.3f to Color.Transparent, 0.62f to Color.Transparent,
            0.9f to Color.Black.copy(alpha = 0.45f), 1f to MaterialTheme.colorScheme.background)))
        IconButton(onClick = alCambiarColumnas, modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(4.dp)) {
            Icon(Icons.Filled.GridView, "Cambiar tamaño", tint = Color.White)
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 26.dp)) {
            Text(saludo(), color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelLarge.copy(shadow = sombra))
            Text("Denia", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.displaySmall.copy(shadow = sombra))
            if (fotos + videos > 0) Text("$fotos fotos · $videos videos", color = Color.White.copy(alpha = 0.9f),
                style = MaterialTheme.typography.bodyMedium.copy(shadow = sombra))
        }
    }
}

/**
 * Cabecera + cuadrícula con selección múltiple (compartir, favoritos, eliminar).
 * La usan la línea de tiempo y cada álbum.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZonaSeleccionable(
    lista: List<Medio>,
    columnas: Int,
    titulo: String,
    subtitulo: String?,
    alVolver: (() -> Unit)?,
    extra: @Composable () -> Unit,
    filtros: @Composable () -> Unit,
    vacio: @Composable () -> Unit,
    abrirVisor: (List<Medio>, Int) -> Unit,
    agrupar: Boolean = true,
    portada: (@Composable () -> Unit)? = null,
) {
    val acciones = rememberAcciones()
    val estado = rememberLazyGridState()
    var seleccion by remember { mutableStateOf(setOf<Long>()) }
    // Si algo desaparece (borrado), se quita también de la selección.
    val ids = remember(lista) { lista.mapTo(HashSet()) { it.id } }
    LaunchedEffect(ids) { if (seleccion.any { it !in ids }) seleccion = seleccion.filter { it in ids }.toSet() }
    BackHandler(enabled = seleccion.isNotEmpty()) { seleccion = emptySet() }
    val elegidos = { lista.filter { it.id in seleccion } }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
        AnimatedContent(seleccion.isNotEmpty(), label = "barra") { enSel ->
            if (enSel) TopAppBar(
                navigationIcon = { IconButton(onClick = { seleccion = emptySet() }) { Icon(Icons.Filled.Close, "Cancelar") } },
                title = { Text("${seleccion.size} elegidos", fontWeight = FontWeight.SemiBold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                actions = {
                    IconButton(onClick = { seleccion = if (seleccion.size == lista.size) emptySet() else ids }) { Icon(Icons.Filled.SelectAll, "Elegir todo") }
                    IconButton(onClick = { acciones.compartir(elegidos()) }) { Icon(Icons.Filled.Share, "Compartir") }
                    IconButton(onClick = { val e = elegidos(); acciones.favorito(e, !e.all { it.favorito }) { seleccion = emptySet() } }) {
                        Icon(Icons.Filled.FavoriteBorder, "Favorito")
                    }
                    IconButton(onClick = { acciones.eliminar(elegidos()) { if (it) seleccion = emptySet() } }) { Icon(Icons.Filled.Delete, "Eliminar") }
                },
            ) else if (portada == null) TopAppBar(
                navigationIcon = { if (alVolver != null) IconButton(onClick = alVolver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
                title = {
                    Column {
                        Text(titulo, fontWeight = FontWeight.Bold)
                        if (subtitulo != null) Text(subtitulo, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = { extra() },
            )
        }
        if (portada == null) filtros()
        if (lista.isEmpty()) Column(Modifier.fillMaxSize()) {
            if (portada != null) { portada(); filtros() }
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { vacio() }
        }
        else CuadriculaMedios(
            estado = estado,
            encabezado = if (portada == null) null else ({ Column { portada(); filtros() } }),
            medios = lista,
            columnas = columnas,
            seleccion = seleccion,
            agrupar = agrupar,
            alTocar = { i ->
                val m = lista[i]
                if (seleccion.isNotEmpty()) seleccion = if (m.id in seleccion) seleccion - m.id else seleccion + m.id
                else abrirVisor(lista, i)
            },
            alMantener = { i -> seleccion = seleccion + lista[i].id },
            alSeleccionarGrupo = { g -> seleccion = if (seleccion.containsAll(g)) seleccion - g.toSet() else seleccion + g },
        )
    }
    // Con portada, la barra de estado se cubre al bajar para que las fotos no queden debajo de la hora.
    if (portada != null && seleccion.isEmpty()) {
        val cubrir by remember { derivedStateOf { estado.firstVisibleItemIndex > 0 } }
        Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
            .background(MaterialTheme.colorScheme.background.copy(alpha = if (cubrir) 0.94f else 0f)))
    }
    }
}
