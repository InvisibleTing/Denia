package io.github.invisibleting.denia

import android.os.Bundle
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.text.font.FontWeight
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Secciones de la barra inferior. */
enum class Seccion(val titulo: String, val icono: ImageVector) {
    Fotos("Fotos", Icons.Filled.PhotoLibrary),
    Albumes("Álbumes", Icons.Filled.Collections),
    Archivos("Archivos", Icons.Filled.FolderOpen),
    Limpieza("Limpieza", Icons.Filled.CleaningServices),
    Ajustes("Ajustes", Icons.Filled.Settings),
}

/** Pantallas que se abren encima de las secciones. */
sealed interface Capa {
    data class VerAlbum(val album: Album) : Capa
    data class Ver(val lista: List<Medio>, val inicio: Int) : Capa
    data object Papelera : Capa
    data class Editor(val archivo: java.io.File) : Capa
    data object Apps : Capa
    data object Analizador : Capa
}

class MainActivity : ComponentActivity() {
    private var acceso by mutableStateOf(Acceso.Ninguno)
    private var externa by mutableStateOf<Medio?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        enableEdgeToEdge()
        acceso = Permisos.acceso(this)
        externa = imagenExterna(intent)
        val conEntrada = savedInstanceState == null && externa == null && EntradaSegura.permitir()
        setContent {
            var paleta by remember { mutableStateOf(Prefs.paleta) }
            var modo by remember { mutableIntStateOf(Prefs.modo) }
            var entrada by rememberSaveable { mutableStateOf(conEntrada) }
            TemaApp(paleta, modo) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize()) {
                        val ext = externa
                        when {
                            ext != null -> androidx.compose.runtime.key(ext.uri) { Visor(listOf(ext), 0) { externa = null; if (acceso == Acceso.Ninguno) finish() } }
                            acceso == Acceso.Ninguno -> PantallaPermiso { acceso = it }
                            else -> Principal(acceso, paleta, { paleta = it; Prefs.paleta = it }, modo, { modo = it; Prefs.modo = it })
                        }
                        if (entrada) Entrada(
                            fondo = androidx.compose.ui.graphics.Color((PALETAS.firstOrNull { it.id == paleta } ?: PALETAS.first()).bgD),  // la entrada siempre va en oscuro
                            acento = MaterialTheme.colorScheme.tertiary,
                            imagen = FondoDenia.enMemoria(LocalContext.current, LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE),
                            primario = androidx.compose.ui.graphics.Color((PALETAS.firstOrNull { it.id == paleta } ?: PALETAS.first()).dp),
                            nombre = getString(R.string.app_name).uppercase(),
                        ) { entrada = false }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        imagenExterna(intent)?.let { externa = it }
    }

    override fun onResume() {
        super.onResume()
        // Por si el permiso se dio (o quitó) desde los ajustes de Android.
        acceso = Permisos.acceso(this)
    }

    /** Imagen abierta desde otra app («Abrir con Denia»). */
    private fun imagenExterna(i: Intent?): Medio? {
        if (i?.action != Intent.ACTION_VIEW) return null
        val uri = i.data ?: return null
        val nombre = try {
            contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) to c.getLong(1) else null
            }
        } catch (_: Exception) { null }
        return Medio(id = -1, uri = uri, nombre = nombre?.first ?: uri.lastPathSegment ?: "Imagen", carpeta = "", carpetaId = -1,
            rutaRelativa = "", rutaCompleta = "", esVideo = false, mime = i.type ?: contentResolver.getType(uri) ?: "image/*",
            tamano = nombre?.second ?: 0, fecha = 0, modificado = 0, ancho = 0, alto = 0, duracion = 0, favorito = false)
    }
}

@Composable
private fun Principal(acceso: Acceso, paleta: String, alPaleta: (String) -> Unit, modo: Int, alModo: (Int) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var seccion by rememberSaveable { mutableStateOf(Seccion.Fotos) }
    val capas = remember { mutableStateListOf<Capa>() }
    LaunchedEffect(acceso) {
        Galeria.cargar(ctx)
        Galeria.vigilar(ctx) { scope.launch { Galeria.cargar(ctx) } }
    }
    val abrirVisor: (List<Medio>, Int) -> Unit = { l, i -> capas += Capa.Ver(l, i) }

    Scaffold(contentWindowInsets = WindowInsets(0, 0, 0, 0), bottomBar = {
        NavigationBar {
            Seccion.entries.forEach { s ->
                NavigationBarItem(selected = s == seccion, onClick = { seccion = s },
                    icon = { Icon(s.icono, null) }, label = { Text(s.titulo) })
            }
        }
    }) { pad ->
        // Fotos con portada dibuja detrás de la barra de estado; las demás secciones empiezan debajo.
        val bajoLaBarra = seccion == Seccion.Fotos && Prefs.portada
        Box(Modifier.padding(pad).fillMaxSize().then(if (bajoLaBarra) Modifier else Modifier.statusBarsPadding())) {
            when (seccion) {
                Seccion.Fotos -> PantallaFotos(abrirVisor)
                Seccion.Albumes -> PantallaAlbumes { capas += Capa.VerAlbum(it) }
                Seccion.Archivos -> PantallaArchivos(abrirVisor, { capas += Capa.Editor(it) }, { capas += Capa.Apps }, { capas += Capa.Analizador })
                Seccion.Limpieza -> PantallaLimpieza(abrirVisor, { capas += Capa.Papelera }) { capas += Capa.Analizador }
                Seccion.Ajustes -> PantallaAjustes(acceso, paleta, alPaleta, modo, alModo)
            }
        }
    }
    // Capas encima (álbum, papelera, visor). «Atrás» cierra la de arriba.
    capas.forEachIndexed { i, c ->
        val cerrar: () -> Unit = { if (capas.size > i) capas.removeAt(capas.lastIndex) }
        when (c) {
            is Capa.Ver -> Visor(c.lista, c.inicio, cerrar)
            is Capa.VerAlbum -> Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(Modifier.statusBarsPadding()) {
                    BackHandler(enabled = i == capas.lastIndex) { cerrar() }
                    PantallaAlbum(c.album, cerrar, abrirVisor)
                }
            }
            is Capa.Papelera -> Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(Modifier.statusBarsPadding()) { PantallaPapelera(cerrar) }
            }
            is Capa.Editor -> Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(Modifier.statusBarsPadding()) { EditorTexto(c.archivo, cerrar) }
            }
            is Capa.Apps -> Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(Modifier.statusBarsPadding().navigationBarsPadding()) { PantallaApps(cerrar) }
            }
            is Capa.Analizador -> Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(Modifier.statusBarsPadding().navigationBarsPadding()) {
                    PantallaAnalizador(cerrar) { dir ->
                        capas.clear(); seccion = Seccion.Archivos
                        Explorador.nueva(dir)
                    }
                }
            }
        }
    }
    AvisoActualizacion()
    NovedadesDeEstaVersion()
}

@Composable
private fun PantallaAjustes(acceso: Acceso, paleta: String, alPaleta: (String) -> Unit, modo: Int, alModo: (Int) -> Unit) {
    val ctx = LocalContext.current
    var entrada by remember { mutableStateOf(Prefs.entrada) }
    var portada by remember { mutableStateOf(Prefs.portada) }
    var fondoAnimado by remember { mutableStateOf(Prefs.fondoAnimado) }
    var papelera by remember { mutableStateOf(Prefs.usarPapelera) }
    var recordar by remember { mutableStateOf(Prefs.recordarPosicion) }
    val ffmpeg = remember { Reproductor.ffmpegDisponible() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Ajustes", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
        Text("Apariencia", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Text("Paleta", Modifier.padding(top = 12.dp))
        Column { (PALETAS.map { it.id to it.nombre } + (DINAMICO to "Dinámico")).chunked(3).forEach { fila ->
            androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                fila.forEach { (id, n) -> FilterChip(selected = id == paleta, onClick = { alPaleta(id) }, label = { Text(n) }) }
            }
        } }
        Text("Modo", Modifier.padding(top = 12.dp))
        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Sistema", "Claro", "Oscuro").forEachIndexed { i, n -> FilterChip(selected = i == modo, onClick = { alModo(i) }, label = { Text(n) }) }
        }
        ListItem(headlineContent = { Text("Animación de entrada") },
            trailingContent = { Switch(entrada, { entrada = it; Prefs.entrada = it }) })
        ListItem(headlineContent = { Text("Portada en Fotos") },
            supportingContent = { Text("El fondo arriba de la línea de tiempo") },
            trailingContent = { Switch(portada, { portada = it; Prefs.portada = it }) })
        Text("Fondo", Modifier.padding(top = 12.dp))
        SelectorFondo()
        ListItem(headlineContent = { Text("Fondo animado") },
            supportingContent = { Text(if (FondoDenia.fallo) "No se pudo cargar el fondo en este teléfono; se usa un degradado"
                else "Partículas de luz, estrellas, brillos y movimiento al inclinar el teléfono") },
            trailingContent = { Switch(fondoAnimado, { fondoAnimado = it; Prefs.fondoAnimado = it }) })

        Text("Galería", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        if (android.os.Build.VERSION.SDK_INT >= 30) ListItem(
            headlineContent = { Text("Enviar a la papelera al eliminar") },
            supportingContent = { Text(if (papelera) "Se puede recuperar durante 30 días" else "Se borra para siempre") },
            trailingContent = { Switch(papelera, { papelera = it; Prefs.usarPapelera = it }) })
        if (acceso == Acceso.Parcial) ListItem(
            headlineContent = { Text("Acceso limitado a tus fotos") },
            supportingContent = { Text("Denia solo ve las fotos que elegiste. Toca para darle acceso a todas.") },
            modifier = Modifier.clickable { Permisos.abrirAjustesDeLaApp(ctx) })

        Text("Reproductor", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        ListItem(headlineContent = { Text("Seguir donde me quedé") },
            supportingContent = { Text("Cada video retoma desde el punto en que lo dejaste") },
            trailingContent = { Switch(recordar, { recordar = it; Prefs.recordarPosicion = it }) })
        ListItem(headlineContent = { Text("Formatos") },
            supportingContent = { Text("MP4, MKV, AVI, WebM, MOV, 3GP, TS y FLV. Audio extra (AC3, E-AC3, DTS, TrueHD): " +
                if (ffmpeg) "activo" else "no disponible en este teléfono") })

        Text("Acerca de", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        ListItem(headlineContent = { Text("Versión") }, supportingContent = { Text(Updater.currentName(ctx)) })
        ListItem(headlineContent = { Text("Código abierto") }, supportingContent = { Text("github.com/${Updater.REPO} · GPL-3.0") })
        Spacer(Modifier.height(96.dp))
    }
}

/** Al abrir: si hay una versión nueva en GitHub, la ofrece con sus novedades y la descarga aunque salgas de la app. */
@Composable
private fun AvisoActualizacion() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf<UpdateInfo?>(null) }
    var avance by remember { mutableFloatStateOf(-1f) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { info = withContext(Dispatchers.IO) { try { Updater.check(ctx) } catch (_: Exception) { null } } }
    val i = info ?: return
    AlertDialog(onDismissRequest = { if (avance < 0) info = null },
        title = { Text("Versión ${i.version} disponible") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(i.notes.ifBlank { "Sin notas." })
                if (avance >= 0) LinearProgressIndicator(progress = { avance }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(enabled = avance < 0, onClick = {
                error = null; avance = 0f
                scope.launch {
                    try {
                        val f = Updater.download(ctx, i) { avance = it }
                        Updater.install(ctx, f)
                    } catch (e: Exception) { error = e.message }
                    avance = -1f
                }
            }) { Text("Actualizar") }
        },
        dismissButton = { TextButton(onClick = { info = null }) { Text("Después") } })
}

/** La primera vez que se abre una versión nueva muestra novedades/vX.Y.Z.md (viaja dentro de la app). */
@Composable
private fun NovedadesDeEstaVersion() {
    val ctx = LocalContext.current
    val actual = remember { Updater.currentName(ctx) }
    var notas by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        if (Prefs.vistas.isEmpty()) { Prefs.vistas = actual; return@LaunchedEffect }   // instalación nueva: no hace falta
        if (Prefs.vistas != actual) notas = withContext(Dispatchers.IO) { Updater.notesFor(ctx, actual) }.ifBlank { null }
        Prefs.vistas = actual
    }
    val n = notas ?: return
    AlertDialog(onDismissRequest = { notas = null }, title = { Text("Novedades de $actual") },
        text = { Text(n, Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = { notas = null }) { Text("Entendido") } })
}
