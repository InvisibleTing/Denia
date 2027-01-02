package io.github.invisibleting.denia

import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color

import android.os.Bundle
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.FolderOpen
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
import androidx.compose.material.icons.rounded.Settings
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
    Fotos("Fotos", Icons.Rounded.PhotoLibrary),
    Albumes("Álbumes", Icons.Rounded.Collections),
    Archivos("Archivos", Icons.Rounded.FolderOpen),
    Limpieza("Limpieza", Icons.Rounded.CleaningServices),
    Ajustes("Ajustes", Icons.Rounded.Settings),
}

/** Pantallas que se abren encima de las secciones. */
sealed interface Capa {
    data class VerAlbum(val album: Album) : Capa
    data class Ver(val lista: List<Medio>, val inicio: Int) : Capa
    data object Papelera : Capa
    data class Editor(val archivo: java.io.File) : Capa
    data object Apps : Capa
    data object Analizador : Capa
    data object Buscar : Capa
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
        if (savedInstanceState == null) Interfaz.limpio = Prefs.portada && externa == null
        val conEntrada = savedInstanceState == null && externa == null && EntradaSegura.permitir()
        setContent {
            var paleta by remember { mutableStateOf(Prefs.paleta) }
            var modo by remember { mutableIntStateOf(Prefs.modo) }
            var entrada by rememberSaveable { mutableStateOf(conEntrada) }
            var bloqueada by remember { mutableStateOf(Prefs.pinApp && Seguridad.hayPin() && !Seguridad.desbloqueadaSesion) }
            TemaApp(paleta, modo) {
                Box(Modifier.fillMaxSize()) {
                    val ext = externa
                    when {
                        ext != null -> androidx.compose.runtime.key(ext.uri) { Visor(listOf(ext), 0) { externa = null; if (acceso == Acceso.Ninguno) finish() } }
                        bloqueada -> PantallaBloqueo { bloqueada = false }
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

    var panelRemi by remember { mutableStateOf(false) }
    var dialogoFondo by remember { mutableStateOf(false) }
    // «Atrás» en otra sección vuelve a Fotos antes de salir.
    BackHandler(enabled = seccion != Seccion.Fotos && capas.isEmpty() && !panelRemi) { seccion = Seccion.Fotos }
    // En Fotos, «atrás» primero guarda todo y deja solo el fondo.
    BackHandler(enabled = seccion == Seccion.Fotos && !Interfaz.limpio && capas.isEmpty() && !panelRemi && !Interfaz.seleccionando) { Interfaz.limpio = true }
    val oscuroAhora = LocalVidrio.current.oscuro
    val diaNoche = { alModo(if (oscuroAhora) 1 else 2) }
    // Destello suave al cambiar entre día y noche
    val velo = remember { androidx.compose.animation.core.Animatable(0f) }
    var primera by remember { mutableStateOf(true) }
    LaunchedEffect(oscuroAhora) { if (primera) primera = false else { velo.snapTo(0.7f); velo.animateTo(0f, androidx.compose.animation.core.tween(650)) } }

    Box(Modifier.fillMaxSize()) {
        // Fotos trae su propio fondo a pantalla completa; las demás secciones van sobre el fondo desenfocado.
        if (seccion != Seccion.Fotos) FondoApp(Modifier.fillMaxSize())
        val bajoLaBarra = seccion == Seccion.Fotos
        Box(Modifier.fillMaxSize().then(if (bajoLaBarra) Modifier else Modifier.statusBarsPadding())) {
            androidx.compose.animation.Crossfade(seccion, label = "seccion") { s ->
                Box(Modifier.fillMaxSize()) {
                    when (s) {
                        Seccion.Fotos -> PantallaFotos(abrirVisor, { dialogoFondo = true }, diaNoche)
                        Seccion.Albumes -> PantallaAlbumes(abrirVisor) { capas += Capa.VerAlbum(it) }
                        Seccion.Archivos -> PantallaArchivos(abrirVisor, { capas += Capa.Editor(it) }, { capas += Capa.Apps }, { capas += Capa.Analizador })
                        Seccion.Limpieza -> PantallaLimpieza(abrirVisor, { capas += Capa.Papelera }) { capas += Capa.Analizador }
                        Seccion.Ajustes -> PantallaAjustes(acceso, paleta, alPaleta, modo, alModo)
                    }
                }
            }
        }
        val soloFondo = Interfaz.limpio && seccion == Seccion.Fotos
        androidx.compose.animation.AnimatedVisibility(soloFondo && !Interfaz.seleccionando, modifier = Modifier.align(Alignment.BottomCenter),
            enter = androidx.compose.animation.scaleIn(initialScale = 0.4f) + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.scaleOut(targetScale = 0.6f) + androidx.compose.animation.fadeOut()) {
            RemiSolo(alMantener = { panelRemi = true }) { Interfaz.limpio = false }
        }
        androidx.compose.animation.AnimatedVisibility(!Interfaz.seleccionando && !soloFondo, modifier = Modifier.align(Alignment.BottomCenter),
            enter = androidx.compose.animation.slideInVertically { it } + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.slideOutVertically { it } + androidx.compose.animation.fadeOut()) {
            BarraFlotante(Seccion.entries.filter { it != Seccion.Ajustes }, seccion, alRemi = { panelRemi = true }) { seccion = it }
        }
        PanelRemi(panelRemi, alCerrar = { panelRemi = false }) { atajo ->
            panelRemi = false
            when (atajo) {
                Atajo.Buscar -> capas += Capa.Buscar
                Atajo.Camara -> abrirCamara(ctx)
                Atajo.Limpiar -> seccion = Seccion.Limpieza
                Atajo.Papelera -> capas += Capa.Papelera
                Atajo.Fondo -> dialogoFondo = true
                Atajo.VerFondo -> { seccion = Seccion.Fotos; Interfaz.limpio = true }
                Atajo.DiaNoche -> diaNoche()
                Atajo.Espacio -> capas += Capa.Analizador
                Atajo.Apps -> capas += Capa.Apps
                Atajo.Ajustes -> seccion = Seccion.Ajustes
            }
        }
    }
    if (velo.value > 0.01f) Box(Modifier.fillMaxSize().background((if (oscuroAhora) Color.Black else Color.White).copy(alpha = velo.value)))
    if (dialogoFondo) DialogoFondo { dialogoFondo = false }
    // Capas encima (álbum, papelera, visor). «Atrás» cierra la de arriba.
    capas.forEachIndexed { i, c ->
        val cerrar: () -> Unit = { if (capas.size > i) capas.removeAt(capas.lastIndex) }
        when (c) {
            is Capa.Ver -> Visor(c.lista, c.inicio, cerrar)
            is Capa.VerAlbum -> CapaVidrio {
                BackHandler(enabled = i == capas.lastIndex) { cerrar() }
                PantallaAlbum(c.album, cerrar, abrirVisor)
            }
            is Capa.Papelera -> CapaVidrio { PantallaPapelera(cerrar) }
            is Capa.Buscar -> CapaVidrio {
                BackHandler(enabled = i == capas.lastIndex) { cerrar() }
                PantallaBuscar(cerrar, abrirVisor)
            }
            is Capa.Editor -> CapaVidrio { EditorTexto(c.archivo, cerrar) }
            is Capa.Apps -> CapaVidrio { Box(Modifier.navigationBarsPadding()) { PantallaApps(cerrar) } }
            is Capa.Analizador -> CapaVidrio {
                Box(Modifier.navigationBarsPadding()) {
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
private fun GrupoAjustes(titulo: String, contenido: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    TituloEstrella(titulo, Modifier.padding(top = 4.dp))
    TarjetaVidrio(Modifier.fillMaxWidth(), contenido = contenido)
}

@Composable
private fun Interruptor(titulo: String, detalle: String? = null, valor: Boolean, alCambiar: (Boolean) -> Unit) {
    ListItem(headlineContent = { Text(titulo) }, supportingContent = detalle?.let { { Text(it) } },
        trailingContent = { Switch(valor, alCambiar) }, modifier = Modifier.clickable { alCambiar(!valor) },
        colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent))
}

@Composable
private fun Opcion(titulo: String, detalle: String? = null, alTocar: (() -> Unit)? = null) {
    ListItem(headlineContent = { Text(titulo) }, supportingContent = detalle?.let { { Text(it) } },
        modifier = if (alTocar != null) Modifier.clickable(onClick = alTocar) else Modifier,
        colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent))
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun PantallaAjustes(acceso: Acceso, paleta: String, alPaleta: (String) -> Unit, modo: Int, alModo: (Int) -> Unit) {
    val ctx = LocalContext.current
    var entrada by remember { mutableStateOf(Prefs.entrada) }
    var portada by remember { mutableStateOf(Prefs.portada) }
    var fondoAnimado by remember { mutableStateOf(Prefs.fondoAnimado) }
    var papelera by remember { mutableStateOf(Prefs.usarPapelera) }
    var confirmar by remember { mutableStateOf(Prefs.confirmarEliminar) }
    var recordar by remember { mutableStateOf(Prefs.recordarPosicion) }
    var auto by remember { mutableStateOf(Prefs.videoAuto) }
    var bucle by remember { mutableStateOf(Prefs.videoBucle) }
    var gestos by remember { mutableStateOf(Prefs.gestosVideo) }
    var zoom by remember { mutableStateOf(Prefs.zoomProfundo) }
    var deslizar by remember { mutableStateOf(Prefs.deslizarCerrar) }
    var brillo by remember { mutableStateOf(Prefs.brilloMaximo) }
    var pinApp by remember { mutableStateOf(Prefs.pinApp) }
    var pedirPin by remember { mutableStateOf<(() -> Unit)?>(null) }
    var verExcluidas by remember { mutableStateOf(false) }
    var verOcultas by remember { mutableStateOf(false) }
    var excluidas by remember { mutableStateOf(Prefs.excluidas) }
    var ocultas by remember { mutableStateOf(Prefs.ocultas) }
    val scope = rememberCoroutineScope()
    val ffmpeg = remember { Reproductor.ffmpegDisponible() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        EncabezadoVidrio("Ajustes", "Remi ${Updater.currentName(ctx)}", Modifier.padding(start = 0.dp))

        GrupoAjustes("Apariencia") {
            Text("Paleta", Modifier.padding(start = 16.dp, top = 14.dp, bottom = 8.dp), style = MaterialTheme.typography.labelLarge)
            androidx.compose.foundation.layout.FlowRow(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (PALETAS.map { it.id to it.nombre } + (DINAMICO to "Dinámico")).forEach { (id, n) -> FichaVidrio(n, id == paleta) { alPaleta(id) } }
            }
            Text("Modo", Modifier.padding(start = 16.dp, top = 14.dp, bottom = 8.dp), style = MaterialTheme.typography.labelLarge)
            androidx.compose.foundation.layout.FlowRow(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Sistema", "Día", "Noche", "Según la hora").forEachIndexed { i, n -> FichaVidrio(n, i == modo) { alModo(i) } }
            }
            Text("Fondo", Modifier.padding(start = 16.dp, top = 14.dp), style = MaterialTheme.typography.labelLarge)
            Text("«Según la hora»: día de 6:00 a 17:59 y noche el resto. «Automático» usa Ángel (animado) de día y Noche de noche", Modifier.padding(start = 16.dp, end = 16.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Box(Modifier.padding(horizontal = 12.dp)) { SelectorFondo() }
            Interruptor("Fondo animado", if (FondoDenia.fallo) "No se pudo cargar el fondo en este teléfono" else "Chispas, estrellas, brillos y movimiento al inclinar", fondoAnimado) { fondoAnimado = it; Prefs.fondoAnimado = it }
            Interruptor("Empezar solo con el fondo", "Al abrir se ve el fondo y el botón de Remi; tócalo para ver todo", portada) { portada = it; Prefs.portada = it }
            Interruptor("Animación de entrada", null, entrada) { entrada = it; Prefs.entrada = it }
        }

        GrupoAjustes("Galería") {
            if (android.os.Build.VERSION.SDK_INT >= 30) Interruptor("Enviar a la papelera al eliminar",
                if (papelera) "Se puede recuperar durante 30 días" else "Se borra para siempre", papelera) { papelera = it; Prefs.usarPapelera = it }
            Interruptor("Preguntar antes de eliminar", null, confirmar) { confirmar = it; Prefs.confirmarEliminar = it }
            Opcion("Carpetas excluidas", if (excluidas.isEmpty()) "Ninguna" else "${excluidas.size} no se muestran en Remi") { verExcluidas = true }
            Opcion("Carpetas ocultas", if (ocultas.isEmpty()) "Ninguna" else "${ocultas.size} escondidas para todas las galerías") { verOcultas = true }
            if (acceso == Acceso.Parcial) Opcion("Acceso limitado a tus fotos", "Remi solo ve las fotos que elegiste. Toca para darle acceso a todas.") { Permisos.abrirAjustesDeLaApp(ctx) }
        }

        GrupoAjustes("Visor") {
            Interruptor("Reproducir videos automáticamente", null, auto) { auto = it; Prefs.videoAuto = it }
            Interruptor("Repetir videos en bucle", null, bucle) { bucle = it; Prefs.videoBucle = it }
            Interruptor("Brillo y volumen con gestos", "Desliza arriba o abajo en los lados del video", gestos) { gestos = it; Prefs.gestosVideo = it }
            Interruptor("Zoom profundo", "Acercar hasta 10 veces", zoom) { zoom = it; Prefs.zoomProfundo = it }
            Interruptor("Deslizar hacia abajo para cerrar", null, deslizar) { deslizar = it; Prefs.deslizarCerrar = it }
            Interruptor("Brillo al máximo en el visor", null, brillo) { brillo = it; Prefs.brilloMaximo = it }
            Interruptor("Seguir donde me quedé", "Cada video retoma desde donde lo dejaste", recordar) { recordar = it; Prefs.recordarPosicion = it }
            Opcion("Formatos de video", "MP4, MKV, AVI, WebM, MOV, 3GP, TS y FLV · audio AC3/DTS/TrueHD " + if (ffmpeg) "activo" else "no disponible")
        }

        GrupoAjustes("Seguridad") {
            Interruptor("Proteger Remi con PIN", if (Seguridad.hayPin()) "Se pide al abrir la app" else "Crea un PIN de 4 a 8 números", pinApp) { nuevo ->
                if (nuevo) pedirPin = { pinApp = true; Prefs.pinApp = true; Seguridad.desbloqueadaSesion = true }
                else pedirPin = { pinApp = false; Prefs.pinApp = false }
            }
            if (Seguridad.hayPin()) {
                Opcion("Cambiar PIN") { pedirPin = { Prefs.pinHash = ""; pedirPin = { } } }
                Opcion("Quitar PIN", "También desbloquea las carpetas bloqueadas") { pedirPin = { Seguridad.quitar(); pinApp = false } }
            }
        }

        GrupoAjustes("Acerca de") {
            Opcion("Versión", Updater.currentName(ctx))
            Opcion("Código abierto", "github.com/${Updater.REPO} · GPL-3.0")
        }
        Spacer(Modifier.height(120.dp))
    }

    pedirPin?.let { accion ->
        DialogoPin("Escribe tu PIN", alCancelar = { pedirPin = null }) {
            pedirPin = null
            accion()
        }
    }
    if (verExcluidas) AlertDialog(onDismissRequest = { verExcluidas = false }, title = { Text("Carpetas excluidas") },
        text = {
            Column {
                if (excluidas.isEmpty()) Text("No hay carpetas excluidas. Mantén presionado un álbum para excluirlo.")
                excluidas.forEach { e ->
                    androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(e.substringAfter('\t'), Modifier.weight(1f))
                        TextButton(onClick = { excluidas = excluidas - e; Prefs.excluidas = excluidas; scope.launch { Galeria.cargar(ctx) } }) { Text("Mostrar") }
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { verExcluidas = false }) { Text("Listo") } })
    if (verOcultas) AlertDialog(onDismissRequest = { verOcultas = false }, title = { Text("Carpetas ocultas") },
        text = {
            Column {
                if (ocultas.isEmpty()) Text("No hay carpetas ocultas. Mantén presionado un álbum para ocultarlo.")
                ocultas.forEach { r ->
                    androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(java.io.File(r).name, Modifier.weight(1f))
                        TextButton(onClick = { Galeria.mostrarCarpeta(ctx, r); ocultas = Prefs.ocultas }) { Text("Mostrar") }
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { verOcultas = false }) { Text("Listo") } })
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
