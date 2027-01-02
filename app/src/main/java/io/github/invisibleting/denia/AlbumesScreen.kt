package io.github.invisibleting.denia

import androidx.compose.ui.unit.sp

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import java.io.File

private val ORDENES = listOf("Más recientes", "Nombre", "Cantidad", "Tamaño")

/** Álbumes especiales (no son carpetas). */
const val ALBUM_FAVORITOS = -10L
const val ALBUM_VIDEOS = -11L

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PantallaAlbumes(abrirVisor: (List<Medio>, Int) -> Unit, abrirAlbum: (Album) -> Unit) {
    val ctx = LocalContext.current
    val todos by Galeria.medios.collectAsState()
    var orden by remember { mutableIntStateOf(Prefs.ordenAlbumes) }
    var menuOrden by remember { mutableStateOf(false) }
    var recarga by remember { mutableIntStateOf(0) }
    val albumes = remember(todos, orden, recarga) { Galeria.albumes(todos, orden) }
    var menuDe by remember { mutableStateOf<Album?>(null) }
    var pinPara by remember { mutableStateOf<Album?>(null) }
    val bloqueadas = remember(recarga) { Prefs.bloqueadas }
    val ancladas = remember(recarga) { Prefs.ancladas }

    fun abrir(a: Album) {
        if (a.id.toString() in bloqueadas && a.id !in Seguridad.carpetasAbiertas) pinPara = a else abrirAlbum(a)
    }
    val favoritos = remember(todos) { todos.filter { it.favorito } }
    val videos = remember(todos) { todos.filter { it.esVideo } }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(158.dp),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 120.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            EncabezadoVidrio("Álbumes", "${albumes.size} carpetas · ${todos.size} archivos", Modifier.padding(start = 0.dp)) {
                Box {
                    BotonVidrio(Icons.AutoMirrored.Rounded.Sort, "Ordenar") { menuOrden = true }
                    MenuVidrio(menuOrden, { menuOrden = false }) {
                        ORDENES.forEachIndexed { i, n ->
                            DropdownMenuItem(text = { Text(n) }, onClick = { orden = i; Prefs.ordenAlbumes = i; menuOrden = false },
                                trailingIcon = { if (i == orden) Icon(Icons.Rounded.Check, null) })
                        }
                    }
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // Favoritos solo aparece cuando hay alguno
                if (favoritos.isNotEmpty()) AccesoEspecial("Favoritos", favoritos.size, Icons.Rounded.Favorite, Color(0xFFFF7AA8), Modifier.weight(1f)) {
                    abrirAlbum(Album(ALBUM_FAVORITOS, "Favoritos", "", favoritos.first(), favoritos.size, 0, favoritos.sumOf { it.tamano }))
                }
                AccesoEspecial("Videos", videos.size, Icons.Rounded.PlayCircle, Color(0xFF8FA8FF), Modifier.weight(1f)) {
                    if (videos.isNotEmpty()) abrirAlbum(Album(ALBUM_VIDEOS, "Videos", "", videos.first(), videos.size, videos.size, videos.sumOf { it.tamano }))
                }
            }
        }
        items(albumes, key = { it.id }) { a ->
            TarjetaAlbum(a, anclada = a.id.toString() in ancladas, bloqueada = a.id.toString() in bloqueadas && a.id !in Seguridad.carpetasAbiertas,
                alTocar = { abrir(a) }, alMantener = { menuDe = a })
        }
    }

    menuDe?.let { a -> MenuAlbum(a, a.id.toString() in ancladas, a.id.toString() in bloqueadas, { menuDe = null }) { recarga++ } }
    pinPara?.let { a ->
        DialogoPin("Carpeta bloqueada", alCancelar = { pinPara = null }) {
            pinPara = null; Seguridad.carpetasAbiertas += a.id; abrirAlbum(a)
        }
    }
}

@Composable
private fun AccesoEspecial(nombre: String, n: Int, icono: ImageVector, color: Color, modifier: Modifier, alTocar: () -> Unit) {
    Row(modifier.tocable(alTocar = alTocar).vidrio(RoundedCornerShape(24.dp))
        .background(Brush.linearGradient(listOf(color.copy(alpha = 0.2f), Color.Transparent))).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(color, color.copy(red = color.red * 0.75f)))),
            contentAlignment = Alignment.Center) {
            Icon(icono, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.padding(start = 12.dp)) {
            Text(nombre, fontWeight = FontWeight.SemiBold)
            Text("$n", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TarjetaAlbum(a: Album, anclada: Boolean, bloqueada: Boolean, alTocar: () -> Unit, alMantener: () -> Unit) {
    val forma = RoundedCornerShape(30.dp)
    Box(Modifier.fillMaxWidth().aspectRatio(0.8f).tocable(alMantener = alMantener, alTocar = alTocar).vidrio(forma)) {
        AsyncImage(Miniatura(a.portada, 512), a.nombre,
            Modifier.fillMaxSize().then(if (bloqueada) Modifier.blur(24.dp) else Modifier), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.78f))))
        if (bloqueada) Icon(Icons.Rounded.Lock, null, tint = Color.White, modifier = Modifier.align(Alignment.Center).size(36.dp))
        if (anclada) Icon(Icons.Rounded.PushPin, null, tint = Color.White,
            modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).size(28.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.35f)).padding(5.dp))
        Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
            Text(a.nombre, color = Color.White, fontWeight = FontWeight.Black, fontSize = 19.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleLarge.copy(
                    shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.6f), androidx.compose.ui.geometry.Offset(0f, 2f), 8f)))
            Text(buildString {
                append("${a.cantidad}")
                if (a.videos > 0) append(" · ▶ ${a.videos}")
                append(" · ${tamanoLegible(a.tamano)}")
            }, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1,
                modifier = Modifier.padding(top = 5.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.22f))
                    .padding(horizontal = 10.dp, vertical = 3.dp))
        }
    }
}

/** Menú al mantener un álbum: anclar, renombrar, portada, ocultar, excluir, bloquear, copiar, mover y eliminar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MenuAlbum(a: Album, anclada: Boolean, bloqueada: Boolean, alCerrar: () -> Unit, alCambiar: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val acciones = rememberAcciones()
    val todos by Galeria.medios.collectAsState()
    val medios = remember(todos, a.id) { todos.filter { it.carpetaId == a.id } }
    val dir = remember(a) { Galeria.carpetaDe(a) }
    var dialogo by remember { mutableStateOf("") }
    val sinAcceso = { Toast.makeText(ctx, "Da a Remi el acceso a todos los archivos para esto", Toast.LENGTH_LONG).show(); Archivos.pedirAccesoTotal(ctx) }
    val colores = ListItemDefaults.colors(containerColor = Color.Transparent)
    @Composable fun Item(t: String, icono: ImageVector, detalle: String? = null, alTocar: () -> Unit) =
        ListItem(headlineContent = { Text(t) }, supportingContent = detalle?.let { { Text(it) } }, leadingContent = { Icon(icono, null) },
            colors = colores, modifier = Modifier.clickable(onClick = alTocar))

    if (dialogo.isEmpty()) ModalBottomSheet(onDismissRequest = alCerrar) {
        Column(Modifier.padding(bottom = 24.dp)) {
            Row(Modifier.padding(horizontal = 24.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(Miniatura(a.portada), null, Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)), contentScale = ContentScale.Crop)
                Column(Modifier.padding(start = 14.dp)) {
                    Text(a.nombre, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("${a.cantidad} elementos · ${tamanoLegible(a.tamano)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Item(if (anclada) "Desanclar" else "Anclar arriba", if (anclada) Icons.Outlined.PushPin else Icons.Rounded.PushPin) {
                val k = a.id.toString(); Prefs.ancladas = if (anclada) Prefs.ancladas - k else Prefs.ancladas + k; alCambiar(); alCerrar()
            }
            Item("Cambiar portada", Icons.Rounded.Image) { dialogo = "portada" }
            Item("Renombrar carpeta", Icons.Rounded.DriveFileRenameOutline) { if (Archivos.accesoTotal(ctx) && dir != null) dialogo = "renombrar" else sinAcceso() }
            Item("Copiar a…", Icons.Rounded.ContentCopy) { if (dir != null) dialogo = "copiar" }
            Item("Mover a…", Icons.AutoMirrored.Rounded.DriveFileMove) { if (dir != null) dialogo = "mover" }
            Item(if (bloqueada) "Quitar bloqueo" else "Bloquear con PIN", if (bloqueada) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                if (bloqueada) null else "Pide el PIN para abrirla") { dialogo = "pin" }
            Item("Ocultar carpeta", Icons.Rounded.VisibilityOff, "La esconde de todas las galerías (.nomedia)") {
                if (!Archivos.accesoTotal(ctx) || dir == null) sinAcceso()
                else if (Galeria.ocultarCarpeta(ctx, dir)) { Toast.makeText(ctx, "Carpeta oculta. Se puede mostrar desde Ajustes.", Toast.LENGTH_SHORT).show(); alCerrar() }
            }
            Item("Excluir de Remi", Icons.Rounded.Block, "Solo deja de verse aquí") {
                Prefs.excluidas = Prefs.excluidas + "${a.id}\t${a.nombre}"
                scope.launch { Galeria.cargar(ctx) }; alCerrar()
            }
            Item("Eliminar carpeta", Icons.Rounded.Delete, "${medios.size} fotos y videos") { dialogo = "eliminar" }
        }
    }

    when (dialogo) {
        "portada" -> AlertDialog(onDismissRequest = alCerrar, title = { Text("Elige la portada") },
            text = {
                LazyVerticalGrid(GridCells.Fixed(3), Modifier.heightIn(max = 420.dp), horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(medios.take(300), key = { it.id }) { m ->
                        AsyncImage(Miniatura(m), null, Modifier.aspectRatio(1f).clip(RoundedCornerShape(10.dp)).clickable {
                            Prefs.guardarPortada(a.id, m.id); alCambiar(); alCerrar()
                        }, contentScale = ContentScale.Crop)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { Prefs.guardarPortada(a.id, -1); alCambiar(); alCerrar() }) { Text("La más reciente") } },
            dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar") } })
        "renombrar" -> {
            var t by remember { mutableStateOf(dir?.name ?: a.nombre) }
            AlertDialog(onDismissRequest = alCerrar, title = { Text("Renombrar carpeta") },
                text = { OutlinedTextField(t, { t = it }, singleLine = true) },
                confirmButton = { TextButton(onClick = {
                    val d = dir ?: return@TextButton
                    val nuevo = File(d.parentFile, t.trim())
                    if (t.isBlank() || nuevo.exists() || !d.renameTo(nuevo)) Toast.makeText(ctx, "No se pudo renombrar", Toast.LENGTH_SHORT).show()
                    else {
                        val rutas = medios.map { it.rutaCompleta } + (nuevo.listFiles()?.map { it.path } ?: emptyList())
                        Archivos.avisarCambios(ctx, rutas)
                    }
                    alCerrar()
                }) { Text("Listo") } },
                dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar") } })
        }
        "copiar", "mover" -> DialogoDestino(if (dialogo == "mover") "Mover «${a.nombre}» a…" else "Copiar «${a.nombre}» a…", alCancelar = alCerrar) { destino ->
            if (!Archivos.accesoTotal(ctx)) sinAcceso() else dir?.let { Operaciones.copiarA(ctx, listOf(it), destino, dialogo == "mover") }
            alCerrar()
        }
        "pin" -> DialogoPin(if (bloqueada) "PIN para desbloquear" else "PIN para bloquear", alCancelar = alCerrar) {
            val k = a.id.toString()
            Prefs.bloqueadas = if (bloqueada) Prefs.bloqueadas - k else Prefs.bloqueadas + k
            if (!bloqueada) Seguridad.carpetasAbiertas -= a.id
            alCambiar(); alCerrar()
        }
        "eliminar" -> AlertDialog(onDismissRequest = alCerrar, title = { Text("¿Eliminar «${a.nombre}»?") },
            text = { Text("${medios.size} fotos y videos" + if (Prefs.usarPapelera && android.os.Build.VERSION.SDK_INT >= 30) " irán a la papelera." else " se borrarán para siempre.") },
            confirmButton = { TextButton(onClick = { acciones.eliminar(medios); alCerrar() }) { Text("Eliminar") } },
            dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar") } })
    }
}

/** Contenido de un álbum (o de Favoritos / Videos): la misma cuadrícula con selección de la línea de tiempo. */
@Composable
fun PantallaAlbum(album: Album, alVolver: () -> Unit, abrirVisor: (List<Medio>, Int) -> Unit) {
    val todos by Galeria.medios.collectAsState()
    val lista = remember(todos, album.id) {
        when (album.id) {
            ALBUM_FAVORITOS -> todos.filter { it.favorito }
            ALBUM_VIDEOS -> todos.filter { it.esVideo }
            else -> todos.filter { it.carpetaId == album.id }
        }
    }
    var columnas by remember { mutableIntStateOf(Prefs.columnas) }
    ZonaSeleccionable(
        lista = lista,
        columnas = columnas,
        titulo = album.nombre,
        subtitulo = "${lista.size} elementos · ${tamanoLegible(lista.sumOf { it.tamano })}",
        alVolver = alVolver,
        extra = {
            BotonVidrio(Icons.Rounded.GridView, "Cambiar tamaño") { columnas = if (columnas >= 6) 2 else columnas + 1; Prefs.columnas = columnas }
        },
        filtros = {},
        vacio = { Text("Este álbum quedó vacío", color = MaterialTheme.colorScheme.onSurfaceVariant) },
        abrirVisor = abrirVisor,
    )
}
