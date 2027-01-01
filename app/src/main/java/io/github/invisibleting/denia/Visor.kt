package io.github.invisibleting.denia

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
            if (m.esVideo) VideoEnVisor(vivo, player, esActual = p == pager.currentPage, ui = ui, alTocar = { ui = !ui }, alPantallaCompleta = {
                player.pause()
                Reproductor.cola = items.filter { it.esVideo }
                ctx.startActivity(Intent(ctx, ReproductorActivity::class.java).setData(m.uri)
                    .putExtra(ReproductorActivity.DESDE_GALERIA, true).putExtra(ReproductorActivity.POSICION, player.currentPosition)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            })
            else ImagenAcercable(vivo, giro, esActual = p == pager.currentPage, alTocar = { if (presentacion) presentacion = false else ui = !ui }, alAcercar = { acercado = it })
        }

        // Barra superior
        AnimatedVisibility(ui && !presentacion && bajar.value == 0f, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
            Row(Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)))
                .statusBarsPadding().padding(6.dp, 6.dp, 6.dp, 22.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = alCerrar) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver", tint = Color.White) }
                Column(Modifier.weight(1f)) {
                    Text(actual.nombre, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (!externo) Text(fechaLarga(actual.fecha), color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                if (items.size > 1) Text("${pager.currentPage + 1}/${items.size}", color = Color.White,
                    style = MaterialTheme.typography.labelMedium, modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 4.dp))
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Más", tint = Color.White) }
                    DropdownMenu(menu, { menu = false }) {
                        @Composable fun Item(t: String, i: ImageVector, accion: () -> Unit) =
                            DropdownMenuItem(text = { Text(t) }, leadingIcon = { Icon(i, null) }, onClick = { menu = false; accion() })
                        if (fotos.size > 1) Item("Presentación", Icons.Rounded.Slideshow) { presentacion = true }
                        if (!actual.esVideo && !externo) Item("Girar", Icons.Rounded.RotateRight) {
                            scope.launch { if (girarFoto(ctx, actual)) giro++ }
                        }
                        if (!externo) {
                            Item("Renombrar", Icons.Rounded.DriveFileRenameOutline) { dialogo = "renombrar" }
                            Item("Copiar a…", Icons.Rounded.ContentCopy) { dialogo = "copiar" }
                            Item("Mover a…", Icons.AutoMirrored.Rounded.DriveFileMove) { dialogo = "mover" }
                            Item("Ocultar", Icons.Rounded.VisibilityOff) { dialogo = "ocultar" }
                            Item("Crear atajo", Icons.Rounded.AddToHomeScreen) { scope.launch { crearAtajo(ctx, actual) } }
                        }
                        if (!actual.esVideo) Item("Usar como fondo o contacto", Icons.Rounded.Wallpaper) { acciones.usarComo(actual) }
                        Item("Abrir con…", Icons.AutoMirrored.Rounded.OpenInNew) { acciones.abrirCon(actual) }
                        if (!actual.esVideo) {
                            Item("Imprimir", Icons.Rounded.Print) { imprimir(ctx, actual) }
                            Item("Redimensionar", Icons.Rounded.AspectRatio) { dialogo = "redimensionar" }
                            Item("Mostrar en el mapa", Icons.Rounded.Map) { scope.launch { mostrarEnMapa(ctx, actual) } }
                        }
                        if (!externo) Item("Borrar para siempre", Icons.Rounded.DeleteForever) {
                            acciones.borrarParaSiempre(listOf(actual)) { ok -> if (ok) items.removeAll { it.id == actual.id } }
                        }
                    }
                }
            }
        }

        // Barra inferior
        AnimatedVisibility(ui && !presentacion && bajar.value == 0f, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
            Row(Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth()
                .clip(RoundedCornerShape(28.dp)).background(Color.Black.copy(alpha = 0.45f))
                .padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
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
        if (presentacion) Text("Toca para salir de la presentación", color = Color.White.copy(alpha = 0.5f), style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp))
    }

    if (info) ModalBottomSheet(onDismissRequest = { info = false }) { Detalles(actual, externo) }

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
private fun VideoEnVisor(m: Medio, player: ExoPlayer, esActual: Boolean, ui: Boolean, alTocar: () -> Unit, alPantallaCompleta: () -> Unit) {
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
            Row(Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 86.dp).fillMaxWidth()
                .clip(RoundedCornerShape(24.dp)).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (player.isPlaying) player.pause() else player.play() }) {
                    Icon(if (reproduciendo) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Reproducir o pausar", tint = Color.White)
                }
                Text(duracionLegible(arrastre?.let { (it * dur).toLong() } ?: pos), color = Color.White, style = MaterialTheme.typography.labelSmall)
                Slider(value = arrastre ?: if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f,
                    onValueChange = { arrastre = it }, onValueChangeFinished = { arrastre?.let { player.seekTo((it * dur).toLong()) }; arrastre = null },
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    colors = SliderDefaults.colors(inactiveTrackColor = Color.White.copy(alpha = 0.3f)))
                Text(duracionLegible(dur), color = Color.White, style = MaterialTheme.typography.labelSmall)
                IconButton(onClick = alPantallaCompleta) { Icon(Icons.Rounded.Fullscreen, "Pantalla completa", tint = Color.White) }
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
