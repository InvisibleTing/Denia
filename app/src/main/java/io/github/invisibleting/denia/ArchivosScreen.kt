package io.github.invisibleting.denia

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Date

/** Una pestaña del explorador: el inicio (ruta y categoría nulas), una carpeta o una categoría. */
class Pestana(ruta: File? = null) {
    var ruta by mutableStateOf(ruta)
    var categoria by mutableStateOf<Categoria?>(null)
    var busqueda by mutableStateOf<String?>(null)
    val titulo: String get() = busqueda?.let { "«$it»" } ?: categoria?.titulo
        ?: ruta?.let { r -> if (r.path == android.os.Environment.getExternalStorageDirectory().path) "Memoria interna" else r.name.ifBlank { "/" } }
        ?: "Inicio"
    fun irA(f: File?) { ruta = f; categoria = null; busqueda = null }
}

/** Estado del explorador: vive fuera de la pantalla para no perder las pestañas al cambiar de sección. */
object Explorador {
    val pestanas = mutableStateListOf(Pestana())
    var activa by mutableIntStateOf(0)
    val actual: Pestana get() = pestanas[activa.coerceIn(0, pestanas.lastIndex)]
    fun nueva(ruta: File? = null) { pestanas += Pestana(ruta); activa = pestanas.lastIndex }
    fun cerrar(i: Int) {
        if (pestanas.size == 1) { pestanas[0].irA(null); return }
        pestanas.removeAt(i)
        activa = activa.coerceAtMost(pestanas.lastIndex)
    }
}

@Composable
fun PantallaArchivos(
    abrirVisor: (List<Medio>, Int) -> Unit,
    abrirEditor: (File) -> Unit,
    abrirApps: () -> Unit,
    abrirAnalizador: () -> Unit,
) {
    val ctx = LocalContext.current
    var acceso by remember { mutableStateOf(Archivos.accesoTotal(ctx)) }
    // Al volver de los ajustes de Android, revisar si ya se dio el permiso.
    @Suppress("DEPRECATION") val ciclo = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(ciclo) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) acceso = Archivos.accesoTotal(ctx) }
        ciclo.lifecycle.addObserver(obs)
        onDispose { ciclo.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(Unit) { Archivos.cargarFavoritos() }
    val p = Explorador.actual

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            FilaPestanas()
            if (!acceso) TarjetaAcceso { Archivos.pedirAccesoTotal(ctx) }
            if (p.ruta == null && p.categoria == null) InicioArchivos(p, abrirApps, abrirAnalizador)
            else ListaArchivos(p, abrirVisor, abrirEditor)
        }
        TarjetaProgreso(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 84.dp))
    }
}

@Composable
private fun FilaPestanas() {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Explorador.pestanas.forEachIndexed { i, t ->
            val sel = i == Explorador.activa
            Row(Modifier.clip(RoundedCornerShape(50))
                .background(if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.3f) else LocalVidrio.current.relleno)
                .clickable { Explorador.activa = i }.padding(start = 12.dp, end = if (Explorador.pestanas.size > 1) 6.dp else 12.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(if (t.ruta == null && t.categoria == null) Icons.Filled.Home else Icons.Filled.Folder, null, Modifier.size(16.dp),
                    tint = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                Text(t.titulo, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.padding(start = 6.dp).widthIn(max = 120.dp))
                if (Explorador.pestanas.size > 1) Icon(Icons.Filled.Close, "Cerrar pestaña",
                    Modifier.padding(start = 4.dp).size(20.dp).clip(CircleShape).clickable { Explorador.cerrar(i) }.padding(3.dp))
            }
        }
        BotonVidrio(Icons.Filled.Add, "Nueva pestaña", tam = 36.dp) { Explorador.nueva() }
    }
}

@Composable
private fun TarjetaAcceso(alPedir: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.padding(16.dp)) {
            Text("Falta el acceso a todos los archivos", fontWeight = FontWeight.SemiBold)
            Text("Para ver y ordenar todas tus carpetas, activa «Permitir acceso para administrar todos los archivos» para Denia.",
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 6.dp))
            FilledTonalButton(onClick = alPedir) { Text("Dar acceso") }
        }
    }
}

@Composable
fun TarjetaProgreso(modifier: Modifier = Modifier) {
    val op = Operaciones.actual ?: return
    Surface(modifier.fillMaxWidth().padding(12.dp), shape = RoundedCornerShape(20.dp), tonalElevation = 6.dp, shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(op.titulo + "…", fontWeight = FontWeight.SemiBold)
                    Text(op.detalle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TextButton(onClick = { Operaciones.cancelar() }) { Text("Cancelar") }
            }
            if (op.total > 0) {
                LinearProgressIndicator(progress = { (op.hecho.toFloat() / op.total).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                Text(if (op.total > 10_000) "${tamanoLegible(op.hecho)} de ${tamanoLegible(op.total)}" else "${op.hecho} de ${op.total}",
                    style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
            } else LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
        }
    }
}

// ───────────────────────── Inicio ─────────────────────────

private data class AccesoRapido(val nombre: String, val icono: ImageVector, val ruta: File)

@Composable
private fun InicioArchivos(p: Pestana, abrirApps: () -> Unit, abrirAnalizador: () -> Unit) {
    val ctx = LocalContext.current
    val almacenes by produceState(emptyList<Almacen>(), Operaciones.cambios) { value = withContext(Dispatchers.IO) { Archivos.almacenes(ctx) } }
    val raiz = Environment.getExternalStorageDirectory()
    val accesos = remember {
        listOf(
            AccesoRapido("Descargas", Icons.Filled.Download, File(raiz, Environment.DIRECTORY_DOWNLOADS)),
            AccesoRapido("Cámara", Icons.Filled.PhotoCamera, File(raiz, "DCIM")),
            AccesoRapido("Imágenes", Icons.Filled.Image, File(raiz, Environment.DIRECTORY_PICTURES)),
            AccesoRapido("Documentos", Icons.Filled.Description, File(raiz, Environment.DIRECTORY_DOCUMENTS)),
            AccesoRapido("Música", Icons.Filled.MusicNote, File(raiz, Environment.DIRECTORY_MUSIC)),
            AccesoRapido("Películas", Icons.Filled.Movie, File(raiz, Environment.DIRECTORY_MOVIES)),
            AccesoRapido("WhatsApp", Icons.Filled.Folder, File(raiz, "Android/media/com.whatsapp/WhatsApp/Media")),
            AccesoRapido("Respaldos", Icons.Filled.Folder, File(raiz, "Denia/Respaldos")),
        ).filter { it.ruta.exists() }
    }
    LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { EncabezadoVidrio("Archivos", "Tus carpetas, comprimidos y apps", Modifier.padding(start = 0.dp)) }
        items(almacenes, key = { it.raiz.path }) { a ->
            val primario = MaterialTheme.colorScheme.primary
            val acento = MaterialTheme.colorScheme.tertiary
            val pista = MaterialTheme.colorScheme.outlineVariant
            Row(Modifier.fillMaxWidth().vidrio(RoundedCornerShape(28.dp)).clickable { p.irA(a.raiz) }.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                val f = if (a.total > 0) a.usado.toFloat() / a.total else 0f
                Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        val grosor = 9.dp.toPx()
                        drawArc(pista, -90f, 360f, false, style = androidx.compose.ui.graphics.drawscope.Stroke(grosor, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                        drawArc(androidx.compose.ui.graphics.Brush.sweepGradient(listOf(primario, acento, primario)), -90f, 360f * f, false,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(grosor, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                    }
                    Text("${(f * 100).toInt()}%", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                }
                Column(Modifier.weight(1f).padding(start = 18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (a.extraible) Icons.Filled.SdStorage else Icons.Filled.Smartphone, null, tint = primario, modifier = Modifier.size(18.dp))
                        Text(a.nombre, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 6.dp))
                    }
                    Text("${tamanoLegible(a.usado)} de ${tamanoLegible(a.total)}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
                    Text("${tamanoLegible(a.libre)} libres", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
            }
        }
        item {
            Titulo("Accesos rápidos")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                accesos.chunked(4).forEach { fila ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        fila.forEach { a -> BotonCuadro(a.nombre, a.icono, Modifier.weight(1f)) { p.irA(a.ruta) } }
                        repeat(4 - fila.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        item {
            Titulo("Categorías")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Categoria.Musica, Categoria.Documentos, Categoria.Apks, Categoria.Comprimidos).forEach { c ->
                    BotonCuadro(c.titulo, c.tipo.icono, Modifier.weight(1f), c.tipo.color) { p.categoria = c; p.ruta = null; p.busqueda = null }
                }
            }
        }
        item {
            Titulo("Herramientas")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotonCuadro("Apps", Icons.Filled.Apps, Modifier.weight(1f)) { abrirApps() }
                BotonCuadro("Espacio y basura", Icons.Filled.PieChart, Modifier.weight(1f)) { abrirAnalizador() }
            }
        }
        if (Archivos.favoritos.isNotEmpty()) {
            item { Titulo("Favoritos") }
            items(Archivos.favoritos, key = { "fav:$it" }) { ruta ->
                val f = File(ruta)
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { if (f.isDirectory) p.irA(f) else p.irA(f.parentFile) }
                    .padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Star, null, tint = MaterialTheme.colorScheme.tertiary)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(f.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(ruta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                }
            }
        }
    }
}

@Composable
private fun Titulo(t: String) {
    Text(t, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 8.dp))
}

@Composable
private fun BotonCuadro(texto: String, icono: ImageVector, modifier: Modifier, color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary, alTocar: () -> Unit) {
    Column(modifier.vidrio(RoundedCornerShape(22.dp)).clickable(onClick = alTocar)
        .padding(vertical = 14.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(icono, null, tint = color)
        }
        Text(texto, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
    }
}

// ───────────────────────── Carpeta / categoría / búsqueda ─────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListaArchivos(p: Pestana, abrirVisor: (List<Medio>, Int) -> Unit, abrirEditor: (File) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var ocultos by remember { mutableStateOf(Prefs.verOcultos) }
    var orden by remember { mutableStateOf(Orden.entries[Prefs.ordenArchivos.coerceIn(0, Orden.entries.lastIndex)]) }
    var desc by remember { mutableStateOf(Prefs.ordenDescendente) }
    var cuadricula by remember { mutableStateOf(Prefs.vistaCuadricula) }
    var seleccion by remember(p.ruta, p.categoria, p.busqueda) { mutableStateOf(setOf<String>()) }
    var buscando by remember { mutableStateOf(false) }
    var textoBusqueda by remember { mutableStateOf("") }
    var menuOrden by remember { mutableStateOf(false) }
    var menuMas by remember { mutableStateOf(false) }
    var menuSel by remember { mutableStateOf(false) }
    var dialogo by remember { mutableStateOf<Dialogo?>(null) }

    val archivos by produceState<List<File>?>(null, p.ruta, p.categoria, p.busqueda, ocultos, orden, desc, Operaciones.cambios) {
        value = null
        val r = p.ruta
        value = when {
            p.busqueda != null && r != null -> Archivos.buscar(r, p.busqueda!!, ocultos)
            p.categoria != null -> Archivos.categoria(ctx, p.categoria!!)
            r != null -> withContext(Dispatchers.IO) { Archivos.listar(r, ocultos, orden, desc) }
            else -> emptyList()
        }
    }
    val lista = archivos.orEmpty()
    val elegidos = { lista.filter { it.path in seleccion } }

    // «Atrás»: primero suelta la selección, luego sale de la búsqueda, luego sube de carpeta.
    BackHandler {
        when {
            seleccion.isNotEmpty() -> seleccion = emptySet()
            buscando -> { buscando = false }
            p.busqueda != null -> p.busqueda = null
            p.categoria != null -> p.irA(null)
            else -> {
                val r = p.ruta
                val raiz = r?.let { Archivos.raizDe(ctx, it) }
                if (r == null || raiz == null || r.path == raiz.raiz.path) p.irA(null) else p.irA(r.parentFile)
            }
        }
    }

    fun abrir(f: File, i: Int) {
        if (f.isDirectory) { p.irA(f); return }
        when (Archivos.tipo(f)) {
            TipoArchivo.Imagen -> {
                val fotos = lista.filter { Archivos.tipo(it) == TipoArchivo.Imagen }
                abrirVisor(fotos.mapIndexed { k, x -> medioDeArchivo(ctx, x, -(k + 1L), false) }, fotos.indexOf(f).coerceAtLeast(0))
            }
            TipoArchivo.Video -> {
                val videos = lista.filter { Archivos.tipo(it) == TipoArchivo.Video }
                Reproductor.cola = videos.mapIndexed { k, x -> medioDeArchivo(ctx, x, -(k + 1L), true) }
                ctx.startActivity(Intent(ctx, ReproductorActivity::class.java).setData(Archivos.uri(ctx, f))
                    .putExtra(ReproductorActivity.DESDE_GALERIA, true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            }
            TipoArchivo.Texto -> abrirEditor(f)
            TipoArchivo.Comprimido -> dialogo = Dialogo.Extraer(f)
            TipoArchivo.Apk -> instalarApk(ctx, f)
            else -> abrirConOtraApp(ctx, f)
        }
    }

    Column(Modifier.fillMaxSize()) {
        // Barra superior
        if (seleccion.isNotEmpty()) TopAppBar(
            windowInsets = WindowInsets(0, 0, 0, 0),
            navigationIcon = { IconButton(onClick = { seleccion = emptySet() }) { Icon(Icons.Filled.Close, "Cancelar") } },
            title = { Text("${seleccion.size}", fontWeight = FontWeight.SemiBold) },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
            actions = {
                IconButton(onClick = { Portapapeles.archivos = elegidos(); Portapapeles.cortar = false; seleccion = emptySet(); aviso(ctx, "Copiado: elige la carpeta y pega") }) { Icon(Icons.Filled.ContentCopy, "Copiar") }
                IconButton(onClick = { Portapapeles.archivos = elegidos(); Portapapeles.cortar = true; seleccion = emptySet(); aviso(ctx, "Cortado: elige la carpeta y pega") }) { Icon(Icons.Filled.ContentCut, "Cortar") }
                IconButton(onClick = { compartirArchivos(ctx, elegidos()) }) { Icon(Icons.Filled.Share, "Compartir") }
                IconButton(onClick = { dialogo = Dialogo.Borrar(elegidos()) }) { Icon(Icons.Filled.Delete, "Eliminar") }
                Box {
                    IconButton(onClick = { menuSel = true }) { Icon(Icons.Filled.MoreVert, "Más") }
                    DropdownMenu(menuSel, { menuSel = false }) {
                        val e = elegidos()
                        DropdownMenuItem(text = { Text("Elegir todo") }, onClick = { menuSel = false; seleccion = lista.map { it.path }.toSet() })
                        DropdownMenuItem(text = { Text(if (e.size == 1) "Renombrar" else "Renombrar en lote") }, onClick = {
                            menuSel = false; dialogo = if (e.size == 1) Dialogo.Renombrar(e[0]) else Dialogo.RenombrarLote(e) })
                        DropdownMenuItem(text = { Text("Comprimir en ZIP") }, onClick = { menuSel = false; dialogo = Dialogo.Comprimir(e) })
                        if (e.size == 1 && Archivos.tipo(e[0]) == TipoArchivo.Comprimido)
                            DropdownMenuItem(text = { Text("Extraer") }, onClick = { menuSel = false; dialogo = Dialogo.Extraer(e[0]) })
                        if (e.size == 1) DropdownMenuItem(text = { Text(if (e[0].path in Archivos.favoritos) "Quitar de favoritos" else "Agregar a favoritos") },
                            onClick = { menuSel = false; Archivos.alternarFavorito(e[0]); seleccion = emptySet() })
                        if (e.size == 1 && !e[0].isDirectory) DropdownMenuItem(text = { Text("Abrir con…") }, onClick = { menuSel = false; abrirConOtraApp(ctx, e[0]) })
                        DropdownMenuItem(text = { Text("Propiedades") }, onClick = { menuSel = false; dialogo = Dialogo.Propiedades(e) })
                    }
                }
            },
        ) else if (buscando) Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { buscando = false }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Cerrar búsqueda") }
            OutlinedTextField(textoBusqueda, { textoBusqueda = it }, Modifier.weight(1f), singleLine = true,
                placeholder = { Text("Buscar en ${p.ruta?.name ?: "esta carpeta"}") },
                keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { p.busqueda = textoBusqueda; buscando = false }))
        } else Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                when {
                    p.busqueda != null -> p.busqueda = null
                    p.categoria != null -> p.irA(null)
                    else -> { val r = p.ruta; val raiz = r?.let { Archivos.raizDe(ctx, it) }; if (r == null || raiz == null || r.path == raiz.raiz.path) p.irA(null) else p.irA(r.parentFile) }
                }
            }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Subir") }
            Box(Modifier.weight(1f)) { Migas(p) }
            if (p.ruta != null && p.categoria == null) IconButton(onClick = { textoBusqueda = ""; buscando = true }) { Icon(Icons.Filled.Search, "Buscar") }
            Box {
                IconButton(onClick = { menuOrden = true }) { Icon(Icons.AutoMirrored.Filled.Sort, "Ordenar") }
                DropdownMenu(menuOrden, { menuOrden = false }) {
                    Orden.entries.forEach { o ->
                        DropdownMenuItem(text = { Text(o.titulo + if (o == orden) (if (desc) "  ↓" else "  ↑") else "") }, onClick = {
                            if (o == orden) desc = !desc else { orden = o; desc = o != Orden.Nombre }
                            Prefs.ordenArchivos = orden.ordinal; Prefs.ordenDescendente = desc; menuOrden = false
                        })
                    }
                }
            }
            IconButton(onClick = { cuadricula = !cuadricula; Prefs.vistaCuadricula = cuadricula }) {
                Icon(if (cuadricula) Icons.AutoMirrored.Filled.List else Icons.Filled.GridView, "Cambiar vista")
            }
            Box {
                IconButton(onClick = { menuMas = true }) { Icon(Icons.Filled.MoreVert, "Más") }
                DropdownMenu(menuMas, { menuMas = false }) {
                    DropdownMenuItem(text = { Text(if (ocultos) "Esconder archivos ocultos" else "Ver archivos ocultos") },
                        onClick = { ocultos = !ocultos; Prefs.verOcultos = ocultos; menuMas = false })
                    p.ruta?.let { r ->
                        if (p.categoria == null && p.busqueda == null) {
                            DropdownMenuItem(text = { Text("Nueva carpeta") }, leadingIcon = { Icon(Icons.Filled.CreateNewFolder, null) },
                                onClick = { menuMas = false; dialogo = Dialogo.NuevaCarpeta(r) })
                            DropdownMenuItem(text = { Text(if (r.path in Archivos.favoritos) "Quitar de favoritos" else "Agregar a favoritos") },
                                leadingIcon = { Icon(if (r.path in Archivos.favoritos) Icons.Filled.Star else Icons.Filled.StarBorder, null) },
                                onClick = { menuMas = false; Archivos.alternarFavorito(r) })
                            DropdownMenuItem(text = { Text("Abrir en pestaña nueva") }, onClick = { menuMas = false; Explorador.nueva(r) })
                        }
                    }
                }
            }
        }

        Box(Modifier.weight(1f)) {
            val a = archivos
            when {
                a == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                a.isEmpty() -> Text(if (p.busqueda != null) "Sin resultados" else "Carpeta vacía", Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                cuadricula -> LazyVerticalGrid(GridCells.Adaptive(104.dp), contentPadding = PaddingValues(8.dp, 8.dp, 8.dp, 140.dp)) {
                    items(a, key = { it.path }) { f ->
                        CeldaArchivo(f, f.path in seleccion, seleccion.isNotEmpty(),
                            { if (seleccion.isNotEmpty()) seleccion = alternar(seleccion, f.path) else abrir(f, 0) },
                            { seleccion = alternar(seleccion, f.path) })
                    }
                }
                else -> LazyColumn(contentPadding = PaddingValues(bottom = 140.dp)) {
                    items(a, key = { it.path }) { f ->
                        FilaArchivo(f, f.path in seleccion, seleccion.isNotEmpty(), p.busqueda != null || p.categoria != null,
                            { if (seleccion.isNotEmpty()) seleccion = alternar(seleccion, f.path) else abrir(f, 0) },
                            { seleccion = alternar(seleccion, f.path) })
                    }
                }
            }
            // Pegar aquí
            val r = p.ruta
            if (Portapapeles.archivos.isNotEmpty() && r != null && p.categoria == null && p.busqueda == null && seleccion.isEmpty() && Operaciones.actual == null) {
                Row(Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 16.dp, bottom = 96.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { Portapapeles.vaciar() }) { Text("Cancelar") }
                    FloatingActionButton(onClick = { Operaciones.pegar(ctx, r) }) {
                        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.ContentPaste, null); Spacer(Modifier.width(8.dp))
                            Text("Pegar ${Portapapeles.archivos.size}")
                        }
                    }
                }
            }
        }
    }

    dialogo?.let { d -> DialogoArchivos(d, { dialogo = null }) { seleccion = emptySet() } }
}

private fun alternar(s: Set<String>, x: String) = if (x in s) s - x else s + x
private fun aviso(ctx: Context, t: String) = Toast.makeText(ctx, t, Toast.LENGTH_SHORT).show()

/** Ruta en forma de «migas»: cada parte se toca para ir a ella. */
@Composable
private fun Migas(p: Pestana) {
    val ctx = LocalContext.current
    val r = p.ruta
    if (p.categoria != null || r == null) { Text(p.titulo, fontWeight = FontWeight.SemiBold, maxLines = 1); return }
    val raiz = remember(r) { Archivos.raizDe(ctx, r) }
    val partes = remember(r, raiz) {
        val out = ArrayList<Pair<String, File>>()
        var x: File? = r
        while (x != null && (raiz == null || x.path.length >= raiz.raiz.path.length)) {
            out += (if (raiz != null && x.path == raiz.raiz.path) raiz.nombre else x.name.ifBlank { "/" }) to x
            if (raiz != null && x.path == raiz.raiz.path) break
            x = x.parentFile
        }
        out.reversed()
    }
    val scroll = rememberScrollState()
    LaunchedEffect(partes) { scroll.scrollTo(scroll.maxValue) }
    Row(Modifier.horizontalScroll(scroll), verticalAlignment = Alignment.CenterVertically) {
        partes.forEachIndexed { i, (n, f) ->
            if (i > 0) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(n + if (p.busqueda != null && i == partes.lastIndex) " · «${p.busqueda}»" else "",
                fontWeight = if (i == partes.lastIndex) FontWeight.SemiBold else FontWeight.Normal,
                color = if (i == partes.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { p.irA(f) }.padding(horizontal = 4.dp, vertical = 6.dp))
        }
    }
}

private fun detalle(f: File): String = if (f.isDirectory) "${f.list()?.size ?: 0} elementos · ${fechaCorta(f.lastModified())}"
    else "${tamanoLegible(f.length())} · ${fechaCorta(f.lastModified())}"

private fun fechaCorta(ms: Long) = DateFormat.format("d MMM yyyy, HH:mm", Date(ms)).toString()

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FilaArchivo(f: File, marcado: Boolean, enSeleccion: Boolean, mostrarRuta: Boolean, alTocar: () -> Unit, alMantener: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(if (marcado) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f) else androidx.compose.ui.graphics.Color.Transparent)
        .combinedClickable(onClick = alTocar, onLongClick = alMantener).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        IconoArchivo(f, Modifier.size(44.dp))
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            Text(if (mostrarRuta) (f.parent ?: "") else detalle(f), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (enSeleccion) Icon(if (marcado) Icons.Filled.CheckCircle else Icons.Outlined.Circle, null,
            tint = if (marcado) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CeldaArchivo(f: File, marcado: Boolean, enSeleccion: Boolean, alTocar: () -> Unit, alMantener: () -> Unit) {
    Column(Modifier.padding(4.dp).clip(RoundedCornerShape(16.dp))
        .background(if (marcado) MaterialTheme.colorScheme.primary.copy(alpha = 0.3f) else LocalVidrio.current.relleno)
        .combinedClickable(onClick = alTocar, onLongClick = alMantener).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            IconoArchivo(f, Modifier.fillMaxWidth().aspectRatio(1f))
            if (enSeleccion) Icon(if (marcado) Icons.Filled.CheckCircle else Icons.Outlined.Circle, null,
                tint = if (marcado) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp))
        }
        Text(f.name, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Miniatura para fotos, ícono real para APK y un ícono de color para lo demás. */
@Composable
fun IconoArchivo(f: File, modifier: Modifier) {
    val ctx = LocalContext.current
    val tipo = remember(f.path) { Archivos.tipo(f) }
    when (tipo) {
        TipoArchivo.Imagen -> AsyncImage(ImageRequest.Builder(ctx).data(f).size(256).build(), null,
            modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentScale = ContentScale.Crop)
        TipoArchivo.Apk -> {
            val icono by produceState<ImageBitmap?>(null, f.path) {
                value = withContext(Dispatchers.IO) {
                    try {
                        val pm = ctx.packageManager
                        pm.getPackageArchiveInfo(f.path, 0)?.applicationInfo?.let { ai ->
                            ai.sourceDir = f.path; ai.publicSourceDir = f.path
                            ai.loadIcon(pm).toBitmap(96, 96).asImageBitmap()
                        }
                    } catch (_: Throwable) { null }
                }
            }
            val i = icono
            if (i != null) androidx.compose.foundation.Image(i, null, modifier) else IconoTipo(tipo, modifier)
        }
        else -> IconoTipo(tipo, modifier)
    }
}

@Composable
private fun IconoTipo(t: TipoArchivo, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(12.dp)).background(t.color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
        Icon(t.icono, null, tint = t.color, modifier = Modifier.fillMaxSize(0.55f))
    }
}

/** Un archivo suelto visto como «Medio» para el visor y el reproductor de la galería. */
fun medioDeArchivo(ctx: Context, f: File, id: Long, video: Boolean) = Medio(
    id = id, uri = Archivos.uri(ctx, f), nombre = f.name, carpeta = f.parentFile?.name ?: "", carpetaId = -1,
    rutaRelativa = "", rutaCompleta = f.path, esVideo = video, mime = Archivos.mime(f), tamano = f.length(),
    fecha = f.lastModified(), modificado = f.lastModified() / 1000, ancho = 0, alto = 0, duracion = 0, favorito = false)

fun abrirConOtraApp(ctx: Context, f: File) {
    val i = Intent(Intent.ACTION_VIEW).setDataAndType(Archivos.uri(ctx, f), Archivos.mime(f)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try { ctx.startActivity(Intent.createChooser(i, "Abrir con")) } catch (_: ActivityNotFoundException) { aviso(ctx, "No hay ninguna app para abrir esto") }
}

fun compartirArchivos(ctx: Context, fs: List<File>) {
    val archivos = fs.filter { it.isFile }
    if (archivos.isEmpty()) { aviso(ctx, "Solo se pueden compartir archivos (no carpetas)"); return }
    val uris = ArrayList<Uri>(archivos.map { Archivos.uri(ctx, it) })
    val i = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0]).setType(Archivos.mime(archivos[0]))
    else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris).setType("*/*")
    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    ctx.startActivity(Intent.createChooser(i, "Compartir"))
}

fun instalarApk(ctx: Context, f: File) {
    if (!ctx.packageManager.canRequestPackageInstalls()) {
        aviso(ctx, "Permite a Denia instalar apps y vuelve a tocar el APK")
        ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")))
        return
    }
    ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(Archivos.uri(ctx, f), "application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
}

// ───────────────────────── Diálogos ─────────────────────────

sealed interface Dialogo {
    data class Borrar(val archivos: List<File>) : Dialogo
    data class Renombrar(val archivo: File) : Dialogo
    data class RenombrarLote(val archivos: List<File>) : Dialogo
    data class NuevaCarpeta(val dentro: File) : Dialogo
    data class Comprimir(val archivos: List<File>) : Dialogo
    data class Extraer(val archivo: File) : Dialogo
    data class Propiedades(val archivos: List<File>) : Dialogo
}

@Composable
private fun DialogoArchivos(d: Dialogo, alCerrar: () -> Unit, alTerminar: () -> Unit) {
    val ctx = LocalContext.current
    when (d) {
        is Dialogo.Borrar -> AlertDialog(onDismissRequest = alCerrar,
            title = { Text("¿Eliminar ${if (d.archivos.size == 1) "«${d.archivos[0].name}»" else "${d.archivos.size} elementos"}?") },
            text = { Text("Se borran para siempre, incluido todo lo que haya dentro de las carpetas.") },
            confirmButton = { TextButton(onClick = { Operaciones.borrar(ctx, d.archivos); alTerminar(); alCerrar() }) { Text("Eliminar") } },
            dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar") } })

        is Dialogo.Renombrar -> {
            var t by remember { mutableStateOf(d.archivo.name) }
            AlertDialog(onDismissRequest = alCerrar, title = { Text("Renombrar") },
                text = { OutlinedTextField(t, { t = it }, singleLine = true) },
                confirmButton = { TextButton(onClick = {
                    if (Operaciones.renombrar(ctx, d.archivo, t)) { alTerminar(); alCerrar() } else aviso(ctx, "Ese nombre no se puede usar o ya existe")
                }) { Text("Listo") } },
                dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar") } })
        }

        is Dialogo.RenombrarLote -> {
            var patron by remember { mutableStateOf("Archivo {n}") }
            var desde by remember { mutableStateOf("1") }
            AlertDialog(onDismissRequest = alCerrar, title = { Text("Renombrar ${d.archivos.size}") },
                text = {
                    Column {
                        OutlinedTextField(patron, { patron = it }, label = { Text("Nombre ({n} = número)") }, singleLine = true)
                        OutlinedTextField(desde, { desde = it.filter(Char::isDigit) }, label = { Text("Empezar en") }, singleLine = true,
                            modifier = Modifier.padding(top = 8.dp), keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
                        Text("Ejemplo: ${patron.replace("{n}", desde.ifBlank { "1" })}.jpg · se conserva la extensión",
                            style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 8.dp))
                    }
                },
                confirmButton = { TextButton(onClick = { Operaciones.renombrarLote(ctx, d.archivos, patron, desde.toIntOrNull() ?: 1); alTerminar(); alCerrar() }) { Text("Renombrar") } },
                dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar") } })
        }

        is Dialogo.NuevaCarpeta -> {
            var t by remember { mutableStateOf("") }
            AlertDialog(onDismissRequest = alCerrar, title = { Text("Nueva carpeta") },
                text = { OutlinedTextField(t, { t = it }, singleLine = true, placeholder = { Text("Nombre") }) },
                confirmButton = { TextButton(onClick = {
                    if (Operaciones.nuevaCarpeta(ctx, d.dentro, t)) alCerrar() else aviso(ctx, "No se pudo crear (¿ya existe?)")
                }) { Text("Crear") } },
                dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar") } })
        }

        is Dialogo.Comprimir -> {
            val sugerido = if (d.archivos.size == 1) d.archivos[0].nameWithoutExtension else (d.archivos[0].parentFile?.name ?: "Archivos")
            var t by remember { mutableStateOf(sugerido) }
            AlertDialog(onDismissRequest = alCerrar, title = { Text("Comprimir en ZIP") },
                text = { OutlinedTextField(t, { t = it }, singleLine = true, suffix = { Text(".zip") }) },
                confirmButton = { TextButton(onClick = {
                    val zip = Archivos.libre(File(d.archivos[0].parentFile, t.trim().ifBlank { "Archivos" } + ".zip"))
                    Operaciones.comprimir(ctx, d.archivos, zip); alTerminar(); alCerrar()
                }) { Text("Comprimir") } },
                dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar") } })
        }

        is Dialogo.Extraer -> {
            val f = d.archivo
            val carpeta = File(f.parentFile, f.name.substringBefore('.').ifBlank { f.nameWithoutExtension })
            AlertDialog(onDismissRequest = alCerrar, title = { Text(f.name) },
                text = { Text("${tamanoLegible(f.length())}. ¿Dónde extraigo su contenido?") },
                confirmButton = { TextButton(onClick = { Operaciones.extraer(ctx, f, Archivos.libre(carpeta)); alTerminar(); alCerrar() }) { Text("En carpeta «${carpeta.name}»") } },
                dismissButton = { TextButton(onClick = { Operaciones.extraer(ctx, f, f.parentFile!!); alTerminar(); alCerrar() }) { Text("Aquí") } })
        }

        is Dialogo.Propiedades -> {
            val info by produceState<Pair<Long, Int>?>(null, d) {
                value = withContext(Dispatchers.IO) {
                    var b = 0L; var n = 0
                    d.archivos.forEach { f -> if (f.isDirectory) { val (x, y) = Archivos.tamanoCarpeta(f); b += x; n += y } else { b += f.length(); n++ } }
                    b to n
                }
            }
            val f = d.archivos[0]
            AlertDialog(onDismissRequest = alCerrar, title = { Text(if (d.archivos.size == 1) f.name else "${d.archivos.size} elementos") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DatoP("Tamaño", info?.let { "${tamanoLegible(it.first)} (${"%,d".format(it.first)} bytes)" } ?: "Calculando…")
                        if (d.archivos.any { it.isDirectory }) DatoP("Contiene", info?.let { "${it.second} archivos" } ?: "…")
                        DatoP("Ubicación", f.parent ?: "/")
                        if (d.archivos.size == 1) {
                            DatoP("Modificado", fechaCorta(f.lastModified()))
                            if (f.isFile) DatoP("Tipo", Archivos.mime(f))
                            DatoP("Permisos", (if (f.canRead()) "lectura" else "") + (if (f.canWrite()) " · escritura" else "") + (if (f.isHidden) " · oculto" else ""))
                        }
                    }
                },
                confirmButton = { TextButton(onClick = alCerrar) { Text("Cerrar") } })
        }
    }
}

@Composable
private fun DatoP(t: String, v: String) {
    Column {
        Text(t, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(v, style = MaterialTheme.typography.bodyMedium)
    }
}
