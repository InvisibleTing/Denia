package io.github.invisibleting.denia

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class Filtro(val titulo: String) { Todo("Todo"), Fotos("Fotos"), Videos("Videos"), Favoritos("Favoritos") }

fun List<Medio>.filtrar(f: Filtro) = when (f) {
    Filtro.Todo -> this
    Filtro.Fotos -> filter { !it.esVideo }
    Filtro.Videos -> filter { it.esVideo }
    Filtro.Favoritos -> filter { it.favorito }
}

/** Estado de la interfaz compartido: la barra inferior se esconde mientras hay una selección. */
object Interfaz {
    var seleccionando by mutableStateOf(false)
}

/** Línea de tiempo con todas las fotos y videos, agrupados por día. */
@Composable
fun PantallaFotos(abrirVisor: (List<Medio>, Int) -> Unit) {
    val todos by Galeria.medios.collectAsState()
    val cargando by Galeria.cargando.collectAsState()
    var filtro by rememberSaveable { mutableStateOf(Filtro.Todo) }
    var columnas by remember { mutableIntStateOf(Prefs.columnas) }
    val lista = remember(todos, filtro) { todos.filtrar(filtro) }
    val cambiarColumnas = { columnas = if (columnas >= 6) 2 else columnas + 1; Prefs.columnas = columnas }
    ZonaSeleccionable(
        lista = lista,
        columnas = columnas,
        titulo = "Fotos",
        subtitulo = if (todos.isEmpty()) null else "${todos.count { !it.esVideo }} fotos · ${todos.count { it.esVideo }} videos",
        alVolver = null,
        extra = { BotonVidrio(Icons.Filled.GridView, "Cambiar tamaño") { cambiarColumnas() } },
        filtros = {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FichaVidrio("Todo", filtro == Filtro.Todo, Icons.Filled.PhotoLibrary) { filtro = Filtro.Todo }
                FichaVidrio("Fotos", filtro == Filtro.Fotos) { filtro = Filtro.Fotos }
                FichaVidrio("Videos", filtro == Filtro.Videos, Icons.Filled.PlayCircle) { filtro = Filtro.Videos }
                FichaVidrio("Favoritos", filtro == Filtro.Favoritos, Icons.Filled.Favorite) { filtro = Filtro.Favoritos }
            }
        },
        vacio = {
            if (cargando) CircularProgressIndicator()
            else Text(if (filtro == Filtro.Todo) "No hay fotos ni videos todavía" else "Nada en «${filtro.titulo}»",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        abrirVisor = abrirVisor,
        portada = if (!Prefs.portada) null else ({
            PortadaFotos(todos.count { !it.esVideo }, todos.count { it.esVideo }) { cambiarColumnas() }
        }),
    )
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
    Box(Modifier.fillMaxWidth().height(340.dp).padding(bottom = 4.dp)) {
        FondoVivo(Modifier.fillMaxSize().clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp)))
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp)).background(Brush.verticalGradient(
            0f to Color.Black.copy(alpha = 0.35f), 0.3f to Color.Transparent, 0.6f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.6f))))
        BotonVidrio(Icons.Filled.GridView, "Cambiar tamaño", Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(10.dp), color = Color.White) { alCambiarColumnas() }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 22.dp, bottom = 24.dp)) {
            Text(saludo(), color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelLarge.copy(shadow = sombra))
            Text(androidx.compose.ui.res.stringResource(R.string.app_name), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 44.sp, style = MaterialTheme.typography.displaySmall.copy(shadow = sombra))
            if (fotos + videos > 0) Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pastilla("$fotos fotos"); Pastilla("$videos videos")
            }
        }
    }
}

@Composable
private fun Pastilla(t: String) {
    Text(t, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.18f)).padding(horizontal = 10.dp, vertical = 4.dp))
}

/**
 * Cabecera + cuadrícula con selección múltiple (compartir, favoritos, copiar, mover, eliminar).
 * La usan la línea de tiempo y cada álbum.
 */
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
    val ctx = LocalContext.current
    val acciones = rememberAcciones()
    val estado = rememberLazyGridState()
    var seleccion by remember { mutableStateOf(setOf<Long>()) }
    var destino by remember { mutableStateOf<Boolean?>(null) }     // true = mover, false = copiar
    var confirmar by remember { mutableStateOf(false) }
    // Si algo desaparece (borrado), se quita también de la selección.
    val ids = remember(lista) { lista.mapTo(HashSet()) { it.id } }
    LaunchedEffect(ids) { if (seleccion.any { it !in ids }) seleccion = seleccion.filter { it in ids }.toSet() }
    BackHandler(enabled = seleccion.isNotEmpty()) { seleccion = emptySet() }
    LaunchedEffect(seleccion.isNotEmpty()) { Interfaz.seleccionando = seleccion.isNotEmpty() }
    DisposableEffect(Unit) { onDispose { Interfaz.seleccionando = false } }
    val elegidos = { lista.filter { it.id in seleccion } }

    val encabezado: @Composable () -> Unit = {
        Column {
            if (portada != null) portada()
            else EncabezadoVidrio(titulo, subtitulo) {
                if (alVolver != null) BotonVidrio(Icons.AutoMirrored.Filled.ArrowBack, "Volver", Modifier.padding(end = 8.dp)) { alVolver() }
                extra()
            }
            filtros()
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (lista.isEmpty()) Column(Modifier.fillMaxSize()) {
            encabezado()
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { vacio() }
        } else CuadriculaMedios(
            medios = lista,
            columnas = columnas,
            seleccion = seleccion,
            agrupar = agrupar,
            estado = estado,
            encabezado = encabezado,
            relleno = PaddingValues(start = 4.dp, end = 4.dp, bottom = 120.dp),
            alTocar = { i ->
                val m = lista[i]
                if (seleccion.isNotEmpty()) seleccion = if (m.id in seleccion) seleccion - m.id else seleccion + m.id
                else abrirVisor(lista, i)
            },
            alMantener = { i -> seleccion = seleccion + lista[i].id },
            alSeleccionarGrupo = { g -> seleccion = if (seleccion.containsAll(g)) seleccion - g.toSet() else seleccion + g },
        )

        // Con portada, la barra de estado se cubre al bajar para que las fotos no queden debajo de la hora.
        if (portada != null) {
            val cubrir by remember { derivedStateOf { estado.firstVisibleItemIndex > 0 } }
            Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
                .background(if (cubrir) (if (LocalVidrio.current.oscuro) Color(0xE6120F22) else Color(0xE6FFFFFF)) else Color.Transparent))
        }

        // Selección: cabecera arriba y acciones abajo, de cristal.
        AnimatedVisibility(seleccion.isNotEmpty(), enter = fadeIn() + slideInVertically { -it }, exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter)) {
            Row(Modifier.then(if (portada != null) Modifier.statusBarsPadding() else Modifier).padding(12.dp).fillMaxWidth()
                .vidrio(RoundedCornerShape(26.dp), fuerte = true)
                .background(if (LocalVidrio.current.oscuro) Color(0xCC15122A) else Color(0xCCFFFFFF))
                .padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).clickable { seleccion = emptySet() }, contentAlignment = Alignment.Center) { Icon(Icons.Filled.Close, "Cancelar") }
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text("${seleccion.size} elegidos", fontWeight = FontWeight.SemiBold)
                    Text(tamanoLegible(lista.filter { it.id in seleccion }.sumOf { it.tamano }), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box(Modifier.size(44.dp).clip(CircleShape).clickable { seleccion = if (seleccion.size == lista.size) emptySet() else ids }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.SelectAll, "Elegir todo")
                }
            }
        }
        AnimatedVisibility(seleccion.isNotEmpty(), enter = fadeIn() + slideInVertically { it }, exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)) {
            Row(Modifier.navigationBarsPadding().padding(14.dp).fillMaxWidth().vidrio(RoundedCornerShape(30.dp), fuerte = true)
                .background(if (LocalVidrio.current.oscuro) Color(0xCC15122A) else Color(0xCCFFFFFF)).padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly) {
                AccionBarra(Icons.Filled.Share, "Compartir") { acciones.compartir(elegidos()) }
                AccionBarra(Icons.Filled.Favorite, "Favorito") { val e = elegidos(); acciones.favorito(e, !e.all { it.favorito }) { seleccion = emptySet() } }
                AccionBarra(Icons.Filled.ContentCopy, "Copiar") { destino = false }
                AccionBarra(Icons.AutoMirrored.Filled.DriveFileMove, "Mover") { destino = true }
                AccionBarra(Icons.Filled.Delete, "Eliminar") {
                    if (Prefs.confirmarEliminar) confirmar = true else acciones.eliminar(elegidos()) { if (it) seleccion = emptySet() }
                }
            }
        }
    }

    destino?.let { mover ->
        DialogoDestino(if (mover) "Mover ${seleccion.size} a…" else "Copiar ${seleccion.size} a…", alCancelar = { destino = null }) { carpeta ->
            copiarMedios(ctx, elegidos(), carpeta, mover) { seleccion = emptySet() }
            destino = null
        }
    }
    if (confirmar) AlertDialog(onDismissRequest = { confirmar = false },
        title = { Text("¿Eliminar ${seleccion.size}?") },
        text = { Text(if (Prefs.usarPapelera && android.os.Build.VERSION.SDK_INT >= 30) "Irán a la papelera: puedes recuperarlos durante 30 días." else "Se borrarán para siempre.") },
        confirmButton = { TextButton(onClick = { confirmar = false; acciones.eliminar(elegidos()) { if (it) seleccion = emptySet() } }) { Text("Eliminar") } },
        dismissButton = { TextButton(onClick = { confirmar = false }) { Text("Cancelar") } })
}

@Composable
fun AccionBarra(icono: ImageVector, texto: String, color: Color = MaterialTheme.colorScheme.onSurface, alTocar: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(18.dp)).clickable(onClick = alTocar).padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icono, texto, tint = color, modifier = Modifier.size(22.dp))
        Text(texto, fontSize = 11.sp, color = color, modifier = Modifier.padding(top = 2.dp))
    }
}
