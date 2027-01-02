package io.github.invisibleting.denia

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height

import androidx.compose.foundation.border
import androidx.compose.ui.draw.blur
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Forward10

import androidx.compose.ui.geometry.isSpecified

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.exifinterface.media.ExifInterface
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.print.PrintHelper
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Visor a pantalla completa: deslizar entre fotos, pellizcar o doble toque para acercar, deslizar hacia abajo para cerrar.
 * Los videos se reproducen aquí mismo; el botón de pantalla completa abre el reproductor con pistas y subtítulos.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Visor(lista: List<Medio>, inicio: Int, alCerrar: () -> Unit) {
    val ctx = LocalContext.current
    val activity = ctx as? Activity
    val scope = rememberCoroutineScope()
    val acciones = rememberAcciones()
    val vivos by Galeria.medios.collectAsState()
    val items = remember { mutableStateListOf(*lista.toTypedArray()) }
    val pager = rememberPagerState(initialPage = inicio.coerceIn(0, (lista.size - 1).coerceAtLeast(0))) { items.size }
    var ui by remember { mutableStateOf(true) }
    var acercado by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var dialogo by remember { mutableStateOf("") }
    var presentacion by remember { mutableStateOf(false) }
    var giro by remember { mutableIntStateOf(0) }            // cambia al rotar: fuerza recargar la imagen
    val bajar = remember { Animatable(0f) }                   // deslizar hacia abajo para cerrar

    BackHandler { if (presentacion) presentacion = false else alCerrar() }
    LaunchedEffect(items.size) { if (items.isEmpty()) alCerrar() }

    // Pantalla completa de verdad cuando se esconden los controles; brillo al máximo si se pidió.
    DisposableEffect(ui, presentacion) {
        val w = activity?.window
        if (w != null) {
            val c = WindowCompat.getInsetsController(w, w.decorView)
            c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (ui && !presentacion) c.show(WindowInsetsCompat.Type.systemBars()) else c.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { }
    }
    DisposableEffect(Unit) {
        val w = activity?.window
        val antes = w?.attributes?.screenBrightness
        if (w != null && Prefs.brilloMaximo) { val lp = w.attributes; lp.screenBrightness = 1f; w.attributes = lp }
        w?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            if (w != null) {
                WindowCompat.getInsetsController(w, w.decorView).show(WindowInsetsCompat.Type.systemBars())
                val lp = w.attributes; lp.screenBrightness = antes ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE; w.attributes = lp
                w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    // Un solo reproductor para los videos del visor.
    val player = remember { Reproductor.crear(ctx) }
    DisposableEffect(Unit) { onDispose { player.release() } }
    if (items.isEmpty()) return
    val porId = remember(vivos) { vivos.associateBy { it.id } }
    val actual = items.getOrNull(pager.currentPage)?.let { porId[it.id] ?: it } ?: return
    val externo = actual.id < 0
    val fotos = remember(items.size) { items.filter { !it.esVideo } }

    LaunchedEffect(pager.currentPage, items.size) {
        val m = items.getOrNull(pager.currentPage)
        if (m != null && m.esVideo) {
            player.setMediaItem(MediaItem.fromUri(m.uri))
            player.repeatMode = if (Prefs.videoBucle) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            player.prepare()
            player.playWhenReady = Prefs.videoAuto && !presentacion
        } else { player.stop(); player.clearMediaItems() }
    }
    // Presentación: pasa sola a la siguiente foto.
    LaunchedEffect(presentacion) {
        if (!presentacion) return@LaunchedEffect
        ui = false
        while (presentacion) {
            delay(Prefs.segundosPresentacion * 1000L)
            var sig = pager.currentPage + 1
            while (sig < items.size && items[sig].esVideo) sig++
            if (sig >= items.size) sig = items.indexOfFirst { !it.esVideo }.coerceAtLeast(0)
            pager.animateScrollToPage(sig)
        }
    }

    val avance = 1f - (abs(bajar.value) / 900f).coerceIn(0f, 0.8f)
    // Al abrir, la foto crece desde la miniatura que se tocó.
    val entrada = remember { Animatable(0f) }
    val origen = remember { Interfaz.origen }
    LaunchedEffect(Unit) { Interfaz.origen = androidx.compose.ui.geometry.Offset.Unspecified; entrada.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.86f, stiffness = 340f)) }
    Box(Modifier.fillMaxSize()
        .graphicsLayer {
            val e = entrada.value
            alpha = (e * 1.6f).coerceIn(0f, 1f)
            val k = 0.25f + 0.75f * e
            scaleX = k; scaleY = k
            transformOrigin = if (origen.isSpecified && size.width > 0f)
                androidx.compose.ui.graphics.TransformOrigin((origen.x / size.width).coerceIn(0f, 1f), (origen.y / size.height).coerceIn(0f, 1f))
            else androidx.compose.ui.graphics.TransformOrigin.Center
        }
        .background(Color.Black.copy(alpha = avance)).pointerInput(Unit) {}) {
        // Ambiente: la misma foto, desenfocada y oscurecida, llena los bordes en vez del negro.
        androidx.compose.animation.Crossfade(actual.id, animationSpec = androidx.compose.animation.core.tween(450), label = "ambiente") { id ->
            val m = items.firstOrNull { it.id == id } ?: actual
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = avance }) {
                AsyncImage(Miniatura(m, 96), null, Modifier.fillMaxSize().graphicsLayer { scaleX = 1.3f; scaleY = 1.3f }.blur(48.dp),
                    contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Black.copy(alpha = 0.4f), Color.Black.copy(alpha = 0.65f)))))
            }
        }
        HorizontalPager(state = pager, userScrollEnabled = !acercado && !presentacion, beyondViewportPageCount = 1,
            key = { items[it].id }, modifier = Modifier.fillMaxSize()
                .graphicsLayer { translationY = bajar.value; val e = 1f - (abs(bajar.value) / 3000f).coerceIn(0f, 0.2f); scaleX = e; scaleY = e }
                .pointerInput(acercado, actual.esVideo) {
                    if (acercado || actual.esVideo || !Prefs.deslizarCerrar) return@pointerInput
                    detectVerticalDragGestures(
                        onDragEnd = { scope.launch { if (abs(bajar.value) > 260f) alCerrar() else bajar.animateTo(0f) } },
                        onDragCancel = { scope.launch { bajar.animateTo(0f) } },
                    ) { c, d -> c.consume(); scope.launch { bajar.snapTo(bajar.value + d) } }
                }) { p ->
            val m = items[p]
            val vivo = porId[m.id] ?: m
            // Profundidad al pasar: la que se va se queda atrás, se encoge y se apaga; la nueva entra encima.
            Box(Modifier.fillMaxSize().graphicsLayer {
                val off = (pager.currentPage - p) + pager.currentPageOffsetFraction
                if (off > 0f && off < 1f) {
                    translationX = size.width * off
                    val e = 1f - 0.18f * off
                    scaleX = e; scaleY = e
                    alpha = 1f - off * 0.85f
                }
            }) {
            if (m.esVideo) VideoEnVisor(vivo, player, esActual = p == pager.currentPage, ui = ui, abajo = if (items.size > 1 && !externo) 150.dp else 86.dp, alTocar = { ui = !ui }, alPantallaCompleta = {
                player.pause()
                Reproductor.cola = items.filter { it.esVideo }
                ctx.startActivity(Intent(ctx, ReproductorActivity::class.java).setData(m.uri)
                    .putExtra(ReproductorActivity.DESDE_GALERIA, true).putExtra(ReproductorActivity.POSICION, player.currentPosition)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            })
            else ImagenAcercable(vivo, giro, esActual = p == pager.currentPage, alTocar = { if (presentacion) presentacion = false else ui = !ui }, alAcercar = { acercado = it })
            }
        }

        // Barra superior: la fecha grande y el nombre pequeño, en una pastilla de cristal
        AnimatedVisibility(ui && !presentacion && bajar.value == 0f, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                BotonVidrioOscuro(Icons.AutoMirrored.Rounded.ArrowBack, "Volver") { alCerrar() }
                Column(Modifier.weight(1f).padding(horizontal = 8.dp).clip(RoundedCornerShape(22.dp)).background(Color(0x8C120E22))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp)).padding(horizontal = 14.dp, vertical = 6.dp)) {
                    if (!externo && actual.fecha > 0) {
                        Text(fechaTitulo(actual.fecha), color = Color.White, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                        Text(horaDe(actual.fecha) + " · " + actual.nombre, color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.labelSmall,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else Text(actual.nombre, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (items.size > 1) Text("${pager.currentPage + 1}/${items.size}", color = Color.White, fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(end = 8.dp).clip(RoundedCornerShape(50)).background(Color(0x8C120E22))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 6.dp))
                BotonVidrioOscuro(Icons.Rounded.MoreVert, "Más") { menu = true }
            }
        }

        // Abajo: tira de miniaturas y la pastilla de acciones
        AnimatedVisibility(ui && !presentacion && bajar.value == 0f, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
            Column(Modifier.navigationBarsPadding().padding(bottom = 10.dp)) {
                if (items.size > 1 && !externo) TiraMiniaturas(items, pager.currentPage) { scope.launch { pager.animateScrollToPage(it) } }
                Row(Modifier.padding(horizontal = 16.dp).padding(top = 8.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(30.dp)).background(Color(0x99120E22)).border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(30.dp))
                    .padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    if (!externo) AccionBarra(if (actual.favorito) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Favorito",
                        if (actual.favorito) Color(0xFFFF7AA8) else Color.White) { acciones.favorito(listOf(actual), !actual.favorito) }
                    AccionBarra(Icons.Rounded.Edit, "Editar", Color.White) { editar(ctx, actual) }
                    AccionBarra(Icons.Rounded.Share, "Compartir", Color.White) { acciones.compartir(listOf(actual)) }
                    AccionBarra(Icons.Rounded.Info, "Detalles", Color.White) { info = true }
                    if (!externo) AccionBarra(Icons.Rounded.Delete, "Eliminar", Color.White) {
                        if (Prefs.confirmarEliminar) dialogo = "eliminar"
                        else acciones.eliminar(listOf(actual)) { ok -> if (ok) items.removeAll { it.id == actual.id } }
                    }
                }
            }
        }
        if (presentacion) Text("Toca para salir de la presentación", color = Color.White.copy(alpha = 0.5f), style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp))
    }

    if (info) ModalBottomSheet(onDismissRequest = { info = false }) { Detalles(actual, externo) }

    if (menu) {
        val ops = buildList {
            if (!externo) {
                add(Opcion("Organizar", "Renombrar", Icons.Rounded.DriveFileRenameOutline, 0xFF9B6BE8) { dialogo = "renombrar" })
                add(Opcion("Organizar", "Copiar a…", Icons.Rounded.ContentCopy, 0xFF6C9BF0) { dialogo = "copiar" })
                add(Opcion("Organizar", "Mover a…", Icons.AutoMirrored.Rounded.DriveFileMove, 0xFF4FC3C7) { dialogo = "mover" })
                add(Opcion("Organizar", "Ocultar", Icons.Rounded.VisibilityOff, 0xFF8E8AA8) { dialogo = "ocultar" })
                add(Opcion("Organizar", "Atajo", Icons.Rounded.AddToHomeScreen, 0xFF5FCB7D) { scope.launch { crearAtajo(ctx, actual) } })
            }
            if (!actual.esVideo && !externo) add(Opcion("Editar", "Girar", Icons.Rounded.RotateRight, 0xFFE86FB5) { scope.launch { if (girarFoto(ctx, actual)) giro++ } })
            if (!actual.esVideo) add(Opcion("Editar", "Tamaño", Icons.Rounded.AspectRatio, 0xFFF0A24B) { dialogo = "redimensionar" })
            if (fotos.size > 1) add(Opcion("Editar", "Presentación", Icons.Rounded.Slideshow, 0xFFB57BEA) { presentacion = true })
            if (!actual.esVideo) add(Opcion("Compartir y más", "Usar como", Icons.Rounded.Wallpaper, 0xFFF4A9D6) { acciones.usarComo(actual) })
            add(Opcion("Compartir y más", "Abrir con", Icons.AutoMirrored.Rounded.OpenInNew, 0xFF6C9BF0) { acciones.abrirCon(actual) })
            if (!actual.esVideo) {
                add(Opcion("Compartir y más", "Imprimir", Icons.Rounded.Print, 0xFF8E8AA8) { imprimir(ctx, actual) })
                add(Opcion("Compartir y más", "Mapa", Icons.Rounded.Map, 0xFF5FCB7D) { scope.launch { mostrarEnMapa(ctx, actual) } })
            }
        }
        PanelOpciones(ops, borrar = if (externo) null else ({
            acciones.borrarParaSiempre(listOf(actual)) { ok -> if (ok) items.removeAll { it.id == actual.id } }
        }), alCerrar = { menu = false })
    }

    when (dialogo) {
        "eliminar" -> AlertDialog(onDismissRequest = { dialogo = "" }, title = { Text("¿Eliminar «${actual.nombre}»?") },
            text = { Text(if (Prefs.usarPapelera && Build.VERSION.SDK_INT >= 30) "Irá a la papelera: puedes recuperarlo durante 30 días." else "Se borrará para siempre.") },
            confirmButton = { TextButton(onClick = { dialogo = ""; acciones.eliminar(listOf(actual)) { ok -> if (ok) items.removeAll { it.id == actual.id } } }) { Text("Eliminar") } },
            dismissButton = { TextButton(onClick = { dialogo = "" }) { Text("Cancelar") } })
        "renombrar" -> {
            var t by remember { mutableStateOf(actual.nombre) }
            AlertDialog(onDismissRequest = { dialogo = "" }, title = { Text("Renombrar") },
                text = { OutlinedTextField(t, { t = it }, singleLine = true) },
                confirmButton = { TextButton(onClick = { dialogo = ""; renombrar(ctx, actual, t) }) { Text("Listo") } },
                dismissButton = { TextButton(onClick = { dialogo = "" }) { Text("Cancelar") } })
        }
        "copiar", "mover" -> DialogoDestino(if (dialogo == "mover") "Mover a…" else "Copiar a…", alCancelar = { dialogo = "" }) { carpeta ->
            val mover = dialogo == "mover"
            dialogo = ""
            copiarMedios(ctx, listOf(actual), carpeta, mover) { if (mover) items.removeAll { it.id == actual.id } }
        }
        "ocultar" -> AlertDialog(onDismissRequest = { dialogo = "" }, title = { Text("¿Ocultar este archivo?") },
            text = { Text("Se le agrega un punto al nombre («.${actual.nombre}»): deja de verse en todas las galerías, pero sigue en su carpeta. Se ve desde Archivos con «Ver archivos ocultos».") },
            confirmButton = { TextButton(onClick = { dialogo = ""; if (renombrar(ctx, actual, "." + actual.nombre)) items.removeAll { it.id == actual.id } }) { Text("Ocultar") } },
            dismissButton = { TextButton(onClick = { dialogo = "" }) { Text("Cancelar") } })
        "redimensionar" -> DialogoRedimensionar(actual) { dialogo = "" }
    }
}

/** Video dentro del visor: se reproduce en la página actual, con controles de cristal y gestos de brillo/volumen. */
@Composable
private fun VideoEnVisor(m: Medio, player: ExoPlayer, esActual: Boolean, ui: Boolean, abajo: androidx.compose.ui.unit.Dp, alTocar: () -> Unit, alPantallaCompleta: () -> Unit) {
    val ctx = LocalContext.current
    val activity = ctx as? Activity
    var reproduciendo by remember { mutableStateOf(false) }
    var pos by remember { mutableLongStateOf(0L) }
    var dur by remember { mutableLongStateOf(0L) }
    var arrastre by remember { mutableStateOf<Float?>(null) }
    var aviso by remember { mutableStateOf<String?>(null) }
    val audio = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    if (esActual) {
        DisposableEffect(player) {
            val l = object : Player.Listener { override fun onIsPlayingChanged(isPlaying: Boolean) { reproduciendo = isPlaying } }
            player.addListener(l); reproduciendo = player.isPlaying
            onDispose { player.removeListener(l) }
        }
        LaunchedEffect(Unit) { while (true) { pos = player.currentPosition; dur = player.duration.coerceAtLeast(0); delay(300) } }
    }
    LaunchedEffect(aviso) { if (aviso != null) { delay(700); aviso = null } }
    var acumulado by remember { mutableFloatStateOf(0f) }

    Box(Modifier.fillMaxSize()
        .pointerInput(Unit) { detectTapGestures(onTap = { alTocar() }, onDoubleTap = { o ->
            if (!esActual) return@detectTapGestures
            when {
                o.x < size.width * 0.35f -> { player.seekBack(); aviso = "« 10 s" }
                o.x > size.width * 0.65f -> { player.seekForward(); aviso = "10 s »" }
                else -> if (player.isPlaying) player.pause() else player.play()
            }
        }) }
        .pointerInput(esActual) {
            if (!esActual || !Prefs.gestosVideo) return@pointerInput
            var izquierda = false
            detectVerticalDragGestures(onDragStart = { o -> izquierda = o.x < size.width / 2; acumulado = 0f }) { c, d ->
                c.consume()
                if (izquierda) {
                    val w = activity?.window ?: return@detectVerticalDragGestures
                    val lp = w.attributes
                    val a = if (lp.screenBrightness < 0) 0.5f else lp.screenBrightness
                    lp.screenBrightness = (a - d / size.height).coerceIn(0.02f, 1f); w.attributes = lp
                    aviso = "☀ ${(lp.screenBrightness * 100).toInt()} %"
                } else {
                    acumulado -= d
                    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                    val paso = size.height / (max * 1.5f)
                    if (abs(acumulado) >= paso) {
                        val n = (acumulado / paso).toInt(); acumulado -= n * paso
                        audio.setStreamVolume(AudioManager.STREAM_MUSIC, (audio.getStreamVolume(AudioManager.STREAM_MUSIC) + n).coerceIn(0, max), 0)
                    }
                    aviso = "🔊 ${audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max} %"
                }
            }
        }, contentAlignment = Alignment.Center) {
        if (esActual) AndroidView(factory = { c ->
            PlayerView(c).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                this.player = player
            }
        }, update = { it.player = player }, modifier = Modifier.fillMaxSize())
        else AsyncImage(Miniatura(m, 1024), m.nombre, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)

        if (!reproduciendo || !esActual) Box(Modifier.size(78.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.9f))
            .clickable { if (esActual) { if (player.playbackState == Player.STATE_ENDED) player.seekTo(0); player.play() } }, contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.PlayArrow, "Reproducir", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(46.dp))
        }
        aviso?.let {
            Text(it, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.align(Alignment.Center).clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.5f)).padding(horizontal = 18.dp, vertical = 8.dp))
        }
        // Controles: encima de la barra inferior del visor
        AnimatedVisibility(ui && esActual, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
            Column(Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = abajo).fillMaxWidth()
                .clip(RoundedCornerShape(26.dp)).background(Color(0x99120E22)).border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(26.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp)) {
                Slider(value = arrastre ?: if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f,
                    onValueChange = { arrastre = it }, onValueChangeFinished = { arrastre?.let { player.seekTo((it * dur).toLong()) }; arrastre = null },
                    modifier = Modifier.fillMaxWidth().height(30.dp),
                    colors = SliderDefaults.colors(inactiveTrackColor = Color.White.copy(alpha = 0.3f)))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(duracionLegible(arrastre?.let { (it * dur).toLong() } ?: pos) + " / " + duracionLegible(dur), color = Color.White,
                        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 4.dp))
                    Box(Modifier.weight(1f))
                    IconButton(onClick = { player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0)) }) { Icon(Icons.Rounded.Replay10, "Atrás 10 segundos", tint = Color.White, modifier = Modifier.size(28.dp)) }
                    Box(Modifier.size(50.dp).tocable { if (player.isPlaying) player.pause() else player.play() }.clip(CircleShape).background(degradadoMarca()),
                        contentAlignment = Alignment.Center) {
                        Icon(if (reproduciendo) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Reproducir o pausar", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    IconButton(onClick = { player.seekTo((player.currentPosition + 10_000).coerceAtMost(dur.coerceAtLeast(0))) }) { Icon(Icons.Rounded.Forward10, "Adelante 10 segundos", tint = Color.White, modifier = Modifier.size(28.dp)) }
                    Box(Modifier.weight(1f))
                    IconButton(onClick = alPantallaCompleta) { Icon(Icons.Rounded.Fullscreen, "Pantalla completa", tint = Color.White) }
                }
            }
        }
    }
}

@Composable
private fun Detalles(m: Medio, externo: Boolean) {
    val ctx = LocalContext.current
    val exif by produceState<Map<String, String>>(emptyMap(), m.uri) { value = withContext(Dispatchers.IO) { leerExif(ctx, m) } }
    Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 32.dp).verticalScroll(rememberScrollState())) {
        Text("Detalles", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Dato("Nombre", m.nombre)
        if (!externo) Dato("Fecha", fechaLarga(m.fecha))
        if (m.tamano > 0) Dato("Tamaño", tamanoLegible(m.tamano))
        if (m.ancho > 0) Dato("Resolución", "${m.ancho} × ${m.alto}  (${"%.1f".format(m.ancho * m.alto / 1_000_000f)} MP)")
        if (m.esVideo && m.duracion > 0) Dato("Duración", duracionLegible(m.duracion))
        Dato("Tipo", m.mime)
        Dato("Ubicación", m.rutaCompleta.ifBlank { m.rutaRelativa.ifBlank { m.uri.toString() } })
        exif.forEach { (k, v) -> Dato(k, v) }
    }
}

@Composable
private fun Dato(t: String, v: String) {
    Column(Modifier.padding(top = 14.dp)) {
        Text(t, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(v, style = MaterialTheme.typography.bodyLarge)
    }
}

fun fechaTitulo(ms: Long): String =
    SimpleDateFormat("EEEE d 'de' MMMM", Locale("es")).format(Date(ms)).replaceFirstChar { it.uppercase() }.let {
        val anio = SimpleDateFormat("yyyy", Locale("es")).format(Date(ms))
        if (anio == SimpleDateFormat("yyyy", Locale("es")).format(Date())) it else "$it de $anio"
    }

fun horaDe(ms: Long): String = SimpleDateFormat("HH:mm", Locale("es")).format(Date(ms))

/** Botón redondo oscuro para el visor (siempre sobre foto). */
@Composable
private fun BotonVidrioOscuro(icono: ImageVector, desc: String, alTocar: () -> Unit) {
    Box(Modifier.size(44.dp).tocable(alTocar = alTocar).clip(CircleShape).background(Color(0x8C120E22))
        .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape), contentAlignment = Alignment.Center) {
        Icon(icono, desc, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

/** Tira de miniaturas: la actual más grande con borde de la marca; toca para saltar. */
@Composable
private fun TiraMiniaturas(items: List<Medio>, actual: Int, alElegir: (Int) -> Unit) {
    val estado = androidx.compose.foundation.lazy.rememberLazyListState(initialFirstVisibleItemIndex = (actual - 3).coerceAtLeast(0))
    LaunchedEffect(actual) { estado.animateScrollToItem((actual - 3).coerceAtLeast(0)) }
    val marca = degradadoMarca()
    androidx.compose.foundation.lazy.LazyRow(state = estado, contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(60.dp)) {
        items(items.size, key = { items[it].id }) { i ->
            val sel = i == actual
            val t by animateDpAsState(if (sel) 56.dp else 42.dp, label = "tam")
            Box(Modifier.size(t).tocable { alElegir(i) }.clip(RoundedCornerShape(12.dp))
                .then(if (sel) Modifier.border(2.dp, marca, RoundedCornerShape(12.dp)) else Modifier)) {
                AsyncImage(Miniatura(items[i], 128), null, Modifier.fillMaxSize().graphicsLayer { alpha = if (sel) 1f else 0.7f }, contentScale = ContentScale.Crop)
            }
        }
    }
}

class Opcion(val grupo: String, val titulo: String, val icono: ImageVector, val color: Long, val accion: () -> Unit)

/** El menú ⋮ como panel de cristal con íconos de colores agrupados. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PanelOpciones(ops: List<Opcion>, borrar: (() -> Unit)?, alCerrar: () -> Unit) {
    ModalBottomSheet(onDismissRequest = alCerrar, containerColor = Color(0xF2161229), contentColor = Color.White,
        dragHandle = { Box(Modifier.padding(top = 10.dp, bottom = 4.dp).size(44.dp, 5.dp).clip(RoundedCornerShape(50)).background(degradadoMarca())) }) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp).navigationBarsPadding()) {
            ops.groupBy { it.grupo }.forEach { (grupo, lista) ->
                TituloEstrella(grupo)
                lista.chunked(4).forEach { fila ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        fila.forEach { o ->
                            val c = Color(o.color)
                            Column(Modifier.weight(1f).tocable { alCerrar(); o.accion() }.clip(RoundedCornerShape(20.dp))
                                .background(Color.White.copy(alpha = 0.06f)).padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(42.dp).clip(RoundedCornerShape(15.dp)).background(Brush.linearGradient(listOf(c, c.copy(red = c.red * 0.72f)))),
                                    contentAlignment = Alignment.Center) { Icon(o.icono, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
                                Text(o.titulo, color = Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                        repeat(4 - fila.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }
            if (borrar != null) Row(Modifier.padding(top = 16.dp).fillMaxWidth().tocable { alCerrar(); borrar() }.clip(RoundedCornerShape(20.dp))
                .background(Color(0x33FF5C7A)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.DeleteForever, null, tint = Color(0xFFFF8FA3))
                Text("Borrar para siempre", color = Color(0xFFFF8FA3), fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 10.dp))
            }
        }
    }
}

fun fechaLarga(ms: Long): String =
    SimpleDateFormat("EEEE d 'de' MMMM 'de' yyyy, HH:mm", Locale("es")).format(Date(ms)).replaceFirstChar { it.uppercase() }

/** Imagen con pellizco y doble toque. Mientras está acercada, el deslizamiento mueve la foto en vez de pasar a la siguiente. */
@Composable
private fun ImagenAcercable(m: Medio, giro: Int, esActual: Boolean, alTocar: () -> Unit, alAcercar: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    var escala by remember { mutableFloatStateOf(1f) }
    var desp by remember { mutableStateOf(Offset.Zero) }
    val maximo = if (Prefs.zoomProfundo) 10f else 5f
    LaunchedEffect(esActual) { if (!esActual) { escala = 1f; desp = Offset.Zero } }
    LaunchedEffect(escala > 1.01f, esActual) { if (esActual) alAcercar(escala > 1.01f) }
    val modelo = remember(m.uri, m.modificado, giro) {
        ImageRequest.Builder(ctx).data(m.uri).size(if (Prefs.zoomProfundo) 4096 else 2560)
            .memoryCacheKey("${m.uri}:${m.modificado}:$giro").diskCacheKey("${m.uri}:${m.modificado}:$giro").build()
    }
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
        .pointerInput(maximo) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                do {
                    val ev = awaitPointerEvent()
                    val dedos = ev.changes.count { it.pressed }
                    if (dedos >= 2 || escala > 1.01f) {
                        escala = (escala * ev.calculateZoom()).coerceIn(1f, maximo)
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

// ───────────────────────── Acciones del visor ─────────────────────────

private fun aviso(ctx: Context, t: String) = Toast.makeText(ctx, t, Toast.LENGTH_SHORT).show()

private fun necesitaAcceso(ctx: Context): Boolean {
    if (Archivos.accesoTotal(ctx)) return false
    aviso(ctx, "Da a Remi el acceso a todos los archivos para esto"); Archivos.pedirAccesoTotal(ctx)
    return true
}

private fun renombrar(ctx: Context, m: Medio, nuevo: String): Boolean {
    if (necesitaAcceso(ctx)) return false
    val f = File(m.rutaCompleta)
    val dest = File(f.parentFile, nuevo.trim())
    if (nuevo.isBlank() || nuevo.contains('/') || dest.exists() || !f.renameTo(dest)) { aviso(ctx, "No se pudo cambiar el nombre"); return false }
    Archivos.avisarCambios(ctx, listOf(f.path, dest.path))
    return true
}

private suspend fun girarFoto(ctx: Context, m: Medio): Boolean = withContext(Dispatchers.IO) {
    val ok = try {
        val tipo = m.mime.lowercase()
        if (!(tipo.contains("jpeg") || tipo.contains("jpg") || tipo.contains("webp") || tipo.contains("png"))) false
        else if (!Archivos.accesoTotal(ctx)) false
        else {
            val e = ExifInterface(m.rutaCompleta)
            e.rotate(90); e.saveAttributes()
            File(m.rutaCompleta).setLastModified(System.currentTimeMillis())
            Archivos.avisarCambios(ctx, listOf(m.rutaCompleta))
            true
        }
    } catch (_: Exception) { false }
    withContext(Dispatchers.Main) {
        if (!ok) { if (!Archivos.accesoTotal(ctx)) necesitaAcceso(ctx) else aviso(ctx, "Solo se pueden girar fotos JPG, PNG o WebP") }
    }
    ok
}

private fun leerExif(ctx: Context, m: Medio): Map<String, String> {
    if (m.esVideo) return emptyMap()
    return try {
        ctx.contentResolver.openInputStream(m.uri)?.use { s ->
            val e = ExifInterface(s)
            buildMap {
                val camara = listOfNotNull(e.getAttribute(ExifInterface.TAG_MAKE), e.getAttribute(ExifInterface.TAG_MODEL)).joinToString(" ").trim()
                if (camara.isNotBlank()) put("Cámara", camara)
                val partes = listOfNotNull(
                    e.getAttribute(ExifInterface.TAG_F_NUMBER)?.let { "f/$it" },
                    e.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.toDoubleOrNull()?.let { if (it < 1) "1/${(1 / it).toInt()} s" else "$it s" },
                    e.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)?.let { "ISO $it" },
                    e.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, 0.0).takeIf { it > 0 }?.let { "${"%.1f".format(it)} mm" },
                )
                if (partes.isNotEmpty()) put("Toma", partes.joinToString(" · "))
                e.latLong?.let { put("GPS", "%.5f, %.5f".format(it[0], it[1])) }
            }
        } ?: emptyMap()
    } catch (_: Exception) { emptyMap() }
}

private suspend fun mostrarEnMapa(ctx: Context, m: Medio) {
    val ll = withContext(Dispatchers.IO) {
        try { ctx.contentResolver.openInputStream(m.uri)?.use { ExifInterface(it).latLong } } catch (_: Exception) { null }
    }
    if (ll == null) { aviso(ctx, "Esta foto no tiene ubicación guardada"); return }
    val geo = Uri.parse("geo:${ll[0]},${ll[1]}?q=${ll[0]},${ll[1]}(${Uri.encode(m.nombre)})")
    try { ctx.startActivity(Intent(Intent.ACTION_VIEW, geo)) } catch (_: Exception) { aviso(ctx, "No hay app de mapas") }
}

private fun imprimir(ctx: Context, m: Medio) {
    try { PrintHelper(ctx).apply { scaleMode = PrintHelper.SCALE_MODE_FIT }.printBitmap(m.nombre, m.uri) }
    catch (_: Exception) { aviso(ctx, "No se pudo imprimir") }
}

private fun editar(ctx: Context, m: Medio) {
    val i = Intent(Intent.ACTION_EDIT).setDataAndType(m.uri, m.mime)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
    try { ctx.startActivity(Intent.createChooser(i, "Editar con")) } catch (_: Exception) { aviso(ctx, "No hay editor instalado") }
}

private suspend fun crearAtajo(ctx: Context, m: Medio) {
    if (!ShortcutManagerCompat.isRequestPinShortcutSupported(ctx)) { aviso(ctx, "Tu pantalla de inicio no admite atajos"); return }
    val icono = withContext(Dispatchers.IO) {
        try { ctx.contentResolver.loadThumbnail(m.uri, android.util.Size(192, 192), null) } catch (_: Exception) { null }
    }
    val destino = if (m.esVideo) ReproductorActivity::class.java else MainActivity::class.java
    val intent = Intent(Intent.ACTION_VIEW).setClass(ctx, destino).setDataAndType(m.uri, m.mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    val info = ShortcutInfoCompat.Builder(ctx, "medio_${m.id}")
        .setShortLabel(m.nombre.substringBeforeLast('.').take(20))
        .setIcon(if (icono != null) IconCompat.createWithBitmap(icono) else IconCompat.createWithResource(ctx, R.mipmap.ic_launcher))
        .setIntent(intent).build()
    ShortcutManagerCompat.requestPinShortcut(ctx, info, null)
}

/** Guarda una copia más pequeña de la foto en la misma carpeta (o en Pictures/Denia). */
@Composable
private fun DialogoRedimensionar(m: Medio, alCerrar: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val opciones = listOf(75, 50, 25)
    AlertDialog(onDismissRequest = alCerrar, title = { Text("Redimensionar") },
        text = {
            Column {
                Text("Se guarda una copia; la original no cambia.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp))
                opciones.forEach { pct ->
                    val w = m.ancho * pct / 100; val h = m.alto * pct / 100
                    Text("$pct %" + if (m.ancho > 0) "  ·  $w × $h" else "", Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                        alCerrar()
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { guardarRedimensionada(ctx, m, pct) }
                            aviso(ctx, if (ok) "Copia guardada" else "No se pudo redimensionar")
                        }
                    }.padding(12.dp), style = MaterialTheme.typography.bodyLarge)
                }
            }
        },
        confirmButton = { TextButton(onClick = alCerrar) { Text("Cancelar") } })
}

private fun guardarRedimensionada(ctx: Context, m: Medio, pct: Int): Boolean = try {
    val cr = ctx.contentResolver
    val opc = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    cr.openInputStream(m.uri)?.use { BitmapFactory.decodeStream(it, null, opc) }
    val objetivoW = (opc.outWidth * pct / 100).coerceAtLeast(1)
    var muestra = 1
    while (opc.outWidth / (muestra * 2) >= objetivoW) muestra *= 2
    val src = cr.openInputStream(m.uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = muestra }) } ?: error("sin imagen")
    val h = (src.height.toLong() * objetivoW / src.width).toInt().coerceAtLeast(1)
    val res = Bitmap.createScaledBitmap(src, objetivoW, h, true)
    val base = m.nombre.substringBeforeLast('.')
    val carpeta = m.rutaRelativa.takeIf { it.startsWith("DCIM/") || it.startsWith("Pictures/") } ?: "Pictures/Remi/"
    val valores = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, "${base}_${objetivoW}x$h.jpg")
        put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
        put(MediaStore.MediaColumns.RELATIVE_PATH, carpeta)
    }
    val uri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, valores) ?: error("no se creó")
    cr.openOutputStream(uri)?.use { res.compress(Bitmap.CompressFormat.JPEG, 92, it) }
    src.recycle(); res.recycle()
    true
} catch (_: Exception) { false }
