package io.github.invisibleting.denia

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs

/** Cola de videos que manda la galería (para «anterior» y «siguiente»). */
object Reproductor {
    var cola: List<Medio> = emptyList()

    /** Reproductor con FFmpeg para el audio que el teléfono no trae (lo usan el visor y la pantalla completa). */
    fun crear(ctx: android.content.Context): ExoPlayer {
        val renderers = DefaultRenderersFactory(ctx)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setEnableDecoderFallback(true)
        val extractores = DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)
        return ExoPlayer.Builder(ctx, renderers)
            .setMediaSourceFactory(DefaultMediaSourceFactory(ctx, extractores))
            .setSeekBackIncrementMs(10_000).setSeekForwardIncrementMs(10_000)
            .build().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
                setHandleAudioBecomingNoisy(true)
                trackSelectionParameters = trackSelectionParameters.buildUpon().setPreferredAudioLanguage("es").setPreferredTextLanguage("es").build()
            }
    }

    /** ¿Está el decodificador FFmpeg dentro del APK? (audio AC3, DTS, TrueHD…) */
    fun ffmpegDisponible(): Boolean = try {
        val c = Class.forName("androidx.media3.decoder.ffmpeg.FfmpegLibrary")
        c.getMethod("isAvailable").invoke(null) as Boolean
    } catch (_: Throwable) { false }
}

@OptIn(UnstableApi::class)
class ReproductorActivity : ComponentActivity() {
    companion object { const val DESDE_GALERIA = "desde_galeria"; const val POSICION = "posicion" }

    private var player: ExoPlayer? = null
    private var carga by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        Prefs.init(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_USER
        pantallaCompleta()
        val p = crearReproductor()
        player = p
        cargar(intent, p)
        setContent {
            TemaApp(Prefs.paleta, 2) {
                val pl = player
                if (pl != null) PantallaReproductor(pl, carga, alSalir = { finish() }, alGirar = ::girar)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        player?.let { guardarPosicion(it); cargar(intent, it) }
    }

    private fun crearReproductor(): ExoPlayer {
        // ON: el teléfono decodifica lo que sabe; lo que no (AC3, DTS, TrueHD…), lo hace FFmpeg.
        val renderers = DefaultRenderersFactory(this)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setEnableDecoderFallback(true)
        val extractores = DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)
        return ExoPlayer.Builder(this, renderers)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this, extractores))
            .setSeekBackIncrementMs(10_000).setSeekForwardIncrementMs(10_000)
            .build().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
                setHandleAudioBecomingNoisy(true)
                trackSelectionParameters = trackSelectionParameters.buildUpon()
                    .setPreferredAudioLanguage("es").setPreferredTextLanguage("es").build()
                addListener(object : Player.Listener {
                    override fun onVideoSizeChanged(v: VideoSize) { orientarSegun(v) }
                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) { autoOrientado = false; restaurarPosicion(this@apply) }
                })
            }
    }

    private fun cargar(i: Intent, p: ExoPlayer) {
        val uri = i.data ?: run { finish(); return }
        val cola = if (i.getBooleanExtra(DESDE_GALERIA, false)) Reproductor.cola.filter { it.esVideo } else emptyList()
        val inicio = cola.indexOfFirst { it.uri == uri }
        val items = if (inicio >= 0) cola.map { elemento(it.uri, it.nombre, it.mime) } else listOf(elemento(uri, nombreDe(uri), i.type))
        autoOrientado = false
        val desde = i.getLongExtra(POSICION, -1L).takeIf { it >= 0 } ?: posicionGuardada(uri)
        p.setMediaItems(items, inicio.coerceAtLeast(0), desde)
        p.prepare()
        p.playWhenReady = true
        carga++
    }

    private fun elemento(uri: Uri, nombre: String, mime: String?): MediaItem {
        val b = MediaItem.Builder().setUri(uri).setMediaId(uri.toString())
            .setMediaMetadata(MediaMetadata.Builder().setTitle(nombre).build())
        // Pista de tipo para archivos cuyo nombre no lo dice (el contenido se revisa igual).
        when {
            nombre.endsWith(".mkv", true) || mime == "video/x-matroska" -> b.setMimeType(MimeTypes.VIDEO_MATROSKA)
            nombre.endsWith(".avi", true) || mime == "video/x-msvideo" || mime == "video/avi" -> b.setMimeType(MimeTypes.VIDEO_AVI)
        }
        return b.build()
    }

    private fun nombreDe(uri: Uri): String = try {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: uri.lastPathSegment ?: "Video"
    } catch (_: Exception) { uri.lastPathSegment ?: "Video" }

    // ── Recordar dónde se quedó cada video ──
    private fun clave(uri: String) = uri.hashCode().toUInt().toString(16)
    private fun posicionGuardada(uri: Uri): Long = if (Prefs.recordarPosicion) Prefs.posicion(clave(uri.toString())) else 0L
    private fun restaurarPosicion(p: ExoPlayer) {
        val id = p.currentMediaItem?.mediaId ?: return
        val pos = if (Prefs.recordarPosicion) Prefs.posicion(clave(id)) else 0L
        if (pos > 0 && abs(p.currentPosition - pos) > 2000) p.seekTo(pos)
    }
    private fun guardarPosicion(p: ExoPlayer) {
        if (!Prefs.recordarPosicion) return
        val id = p.currentMediaItem?.mediaId ?: return
        val pos = p.currentPosition; val dur = p.duration
        // Al empezar o casi al final, la próxima vez empieza desde el principio.
        val v = if (pos < 5_000 || (dur > 0 && pos > dur - 8_000)) 0L else pos
        Prefs.guardarPosicion(clave(id), v)
    }

    // ── Orientación ──
    private var autoOrientado = false
    // Nunca fuerza horizontal: sigue al teléfono (y a su bloqueo de rotación). El botón «Girar» lo fija y lo suelta.
    private fun orientarSegun(@Suppress("UNUSED_PARAMETER") v: VideoSize) { }
    private fun girar() {
        val horizontal = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        requestedOrientation = when {
            requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_USER -> ActivityInfo.SCREEN_ORIENTATION_USER
            horizontal -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

    private fun pantallaCompleta() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) pantallaCompleta()
    }

    override fun onStop() {
        super.onStop()
        player?.let { guardarPosicion(it); it.pause() }
    }

    override fun onDestroy() {
        player?.let { guardarPosicion(it); it.release() }
        player = null
        super.onDestroy()
    }
}

private enum class Arrastre { Nada, Brillo, Volumen, Buscar }

@OptIn(UnstableApi::class)
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
private fun PantallaReproductor(p: ExoPlayer, carga: Int, alSalir: () -> Unit, alGirar: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val activity = ctx as ComponentActivity
    val audio = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    var controles by remember { mutableStateOf(true) }
    var bloqueado by remember { mutableStateOf(false) }
    var reproduciendo by remember { mutableStateOf(p.isPlaying) }
    var posicion by remember { mutableLongStateOf(0L) }
    var duracion by remember { mutableLongStateOf(0L) }
    var titulo by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var pistas by remember { mutableStateOf<Int?>(null) }   // C.TRACK_TYPE_AUDIO o C.TRACK_TYPE_TEXT
    var velocidad by remember { mutableStateOf(false) }
    var ajuste by remember { mutableIntStateOf(0) }
    var aviso by remember { mutableStateOf<String?>(null) }
    var buscando by remember { mutableStateOf<Long?>(null) }
    var toques by remember { mutableIntStateOf(0) }
    var hayAnterior by remember { mutableStateOf(false) }
    var haySiguiente by remember { mutableStateOf(false) }

    DisposableEffect(p) {
        val l = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { reproduciendo = isPlaying }
            override fun onEvents(player: Player, events: Player.Events) {
                titulo = player.mediaMetadata.title?.toString() ?: ""
                duracion = player.duration.coerceAtLeast(0)
                hayAnterior = player.hasPreviousMediaItem(); haySiguiente = player.hasNextMediaItem()
            }
            override fun onPlayerError(e: PlaybackException) { error = explicarError(e) }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) { error = null }
        }
        p.addListener(l)
        onDispose { p.removeListener(l) }
    }
    LaunchedEffect(carga) { error = null }
    LaunchedEffect(Unit) { while (true) { posicion = p.currentPosition; delay(250) } }
    // Los controles se esconden solos a los 3,5 s si el video está sonando.
    LaunchedEffect(controles, reproduciendo, toques) { if (controles && reproduciendo) { delay(3500); controles = false } }
    LaunchedEffect(aviso) { if (aviso != null) { delay(900); aviso = null } }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(factory = { c ->
            PlayerView(c).apply {
                useController = false
                setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                setKeepContentOnPlayerReset(true)
                player = p
            }
        }, update = { v ->
            v.resizeMode = when (ajuste) {
                1 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                2 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
            }
        }, modifier = Modifier.fillMaxSize())

        // Capa de gestos: toque = controles; doble toque a los lados = ±10 s; deslizar = brillo / volumen / adelantar.
        var modo by remember { mutableStateOf(Arrastre.Nada) }
        var acumulado by remember { mutableFloatStateOf(0f) }
        var inicioArrastre by remember { mutableLongStateOf(0L) }
        Box(Modifier.fillMaxSize()
            .pointerInput(bloqueado) {
                detectTapGestures(
                    onTap = { controles = !controles; toques++ },
                    onDoubleTap = { o ->
                        if (bloqueado) return@detectTapGestures
                        when {
                            o.x < size.width * 0.35f -> { p.seekBack(); aviso = "« 10 s" }
                            o.x > size.width * 0.65f -> { p.seekForward(); aviso = "10 s »" }
                            else -> if (p.isPlaying) p.pause() else p.play()
                        }
                    })
            }
            .pointerInput(bloqueado) {
                if (bloqueado) return@pointerInput
                detectDragGestures(
                    onDragStart = { modo = Arrastre.Nada; acumulado = 0f; inicioArrastre = p.currentPosition },
                    onDragEnd = {
                        buscando?.let { p.seekTo(it) }
                        buscando = null; modo = Arrastre.Nada
                    },
                    onDragCancel = { buscando = null; modo = Arrastre.Nada },
                ) { change, d ->
                    if (modo == Arrastre.Nada) {
                        modo = when {
                            abs(d.x) > abs(d.y) -> Arrastre.Buscar
                            change.position.x < size.width / 2 -> Arrastre.Brillo
                            else -> Arrastre.Volumen
                        }
                    }
                    when (modo) {
                        Arrastre.Buscar -> {
                            acumulado += d.x
                            val dur = p.duration.coerceAtLeast(1)
                            // Ancho completo de la pantalla = 90 s
                            val nuevo = (inicioArrastre + (acumulado / size.width * 90_000).toLong()).coerceIn(0, dur)
                            buscando = nuevo
                            aviso = "${duracionLegible(nuevo)} / ${duracionLegible(dur)}"
                        }
                        Arrastre.Brillo -> {
                            val w = activity.window
                            val lp = w.attributes
                            val actual = if (lp.screenBrightness < 0) 0.5f else lp.screenBrightness
                            lp.screenBrightness = (actual - d.y / size.height).coerceIn(0.01f, 1f)
                            w.attributes = lp
                            aviso = "☀ ${(lp.screenBrightness * 100).toInt()} %"
                        }
                        Arrastre.Volumen -> {
                            acumulado -= d.y
                            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                            val paso = size.height / (max * 1.5f)
                            if (abs(acumulado) >= paso) {
                                val cambio = (acumulado / paso).toInt()
                                acumulado -= cambio * paso
                                val v = (audio.getStreamVolume(AudioManager.STREAM_MUSIC) + cambio).coerceIn(0, max)
                                audio.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0)
                            }
                            aviso = "🔊 ${audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max} %"
                        }
                        Arrastre.Nada -> {}
                    }
                    change.consume()
                }
            })

        aviso?.let {
            Text(it, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center).clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 20.dp, vertical = 10.dp))
        }

        error?.let { e ->
            Column(Modifier.align(Alignment.Center).padding(32.dp).clip(RoundedCornerShape(20.dp))
                .background(Color.Black.copy(alpha = 0.75f)).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No se pudo reproducir", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(e, color = Color.White.copy(alpha = 0.85f), modifier = Modifier.padding(top = 6.dp))
                TextButton(onClick = { error = null; p.prepare(); p.play() }) { Text("Reintentar") }
            }
        }

        // Bloqueo: solo queda el candado
        if (bloqueado) {
            AnimatedVisibility(controles, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.CenterStart).safeDrawingPadding()) {
                IconButton(onClick = { bloqueado = false; toques++ }, modifier = Modifier.padding(16.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f))) {
                    Icon(Icons.Rounded.Lock, "Desbloquear", tint = Color.White)
                }
            }
            return@Box
        }

        AnimatedVisibility(controles, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                // Arriba
                Row(Modifier.fillMaxWidth().align(Alignment.TopCenter)
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)))
                    .safeDrawingPadding().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = alSalir) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Salir", tint = Color.White) }
                    Text(titulo, Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BotonR(Icons.Rounded.Audiotrack, "Audio") { pistas = C.TRACK_TYPE_AUDIO }
                    BotonR(Icons.Rounded.Subtitles, "Subtítulos") { pistas = C.TRACK_TYPE_TEXT }
                    BotonR(Icons.Rounded.Speed, "Velocidad") { velocidad = true }
                    BotonR(Icons.Rounded.AspectRatio, "Ajuste") {
                        ajuste = (ajuste + 1) % 3; toques++
                        aviso = listOf("Ajustar", "Llenar", "Estirar")[ajuste]
                    }
                }
                // Centro
                Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (hayAnterior) BotonR(Icons.Rounded.SkipPrevious, "Anterior", 40) { p.seekToPreviousMediaItem() }
                    BotonR(Icons.Rounded.Replay10, "Atrás 10 s", 40) { p.seekBack(); toques++ }
                    Box(Modifier.size(76.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.92f))
                        .clickable { if (p.isPlaying) p.pause() else { if (p.playbackState == Player.STATE_ENDED) p.seekTo(0); p.play() }; toques++ },
                        contentAlignment = Alignment.Center) {
                        Icon(if (reproduciendo) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Reproducir o pausar",
                            tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(44.dp))
                    }
                    BotonR(Icons.Rounded.Forward10, "Adelante 10 s", 40) { p.seekForward(); toques++ }
                    if (haySiguiente) BotonR(Icons.Rounded.SkipNext, "Siguiente", 40) { p.seekToNextMediaItem() }
                }
                // Abajo
                Column(Modifier.fillMaxWidth().align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
                    .safeDrawingPadding().padding(horizontal = 16.dp, vertical = 6.dp)) {
                    var arrastrando by remember { mutableStateOf<Float?>(null) }
                    val total = duracion.coerceAtLeast(1)
                    val mostrado = arrastrando?.let { (it * total).toLong() } ?: posicion
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(duracionLegible(mostrado), color = Color.White, style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = arrastrando ?: (posicion.toFloat() / total).coerceIn(0f, 1f),
                            onValueChange = { arrastrando = it; toques++ },
                            onValueChangeFinished = { arrastrando?.let { p.seekTo((it * total).toLong()) }; arrastrando = null },
                            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                            colors = SliderDefaults.colors(inactiveTrackColor = Color.White.copy(alpha = 0.3f)),
                        )
                        Text(duracionLegible(duracion), color = Color.White, style = MaterialTheme.typography.labelMedium)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BotonR(Icons.Rounded.LockOpen, "Bloquear") { bloqueado = true; toques++ }
                        BotonR(Icons.Rounded.ScreenRotation, "Girar") { alGirar(); toques++ }
                        Spacer(Modifier.weight(1f))
                        Icon(Icons.Rounded.Brightness6, null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(16.dp))
                        Text(" izquierda · ", color = Color.White.copy(alpha = 0.5f), style = MaterialTheme.typography.labelSmall)
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(16.dp))
                        Text(" derecha", color = Color.White.copy(alpha = 0.5f), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }

    pistas?.let { tipo -> DialogoPistas(p, tipo) { pistas = null } }
    if (velocidad) DialogoVelocidad(p) { velocidad = false }
}

@Composable
private fun BotonR(icono: ImageVector, desc: String, tam: Int = 24, alTocar: () -> Unit) {
    IconButton(onClick = alTocar, modifier = Modifier.size((tam + 24).dp)) {
        Icon(icono, desc, tint = Color.White, modifier = Modifier.size(tam.dp))
    }
}

private fun explicarError(e: PlaybackException): String = when (e.errorCode) {
    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED, PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED, PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ->
        "El teléfono no puede decodificar la imagen de este video (códec no compatible o resolución demasiado alta)."
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED, PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ->
        "El archivo está dañado o usa un formato de contenedor no reconocido."
    PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND, PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
        "No se encontró el archivo o no hay permiso para leerlo."
    else -> "${e.errorCodeName}: ${e.message ?: ""}"
}

/** Elegir pista de audio o de subtítulos (MKV suele traer varias). */
@OptIn(UnstableApi::class)
@Composable
private fun DialogoPistas(p: ExoPlayer, tipo: Int, alCerrar: () -> Unit) {
    val grupos = p.currentTracks.groups.filter { it.type == tipo }
    val textos = tipo == C.TRACK_TYPE_TEXT
    val desactivado = p.trackSelectionParameters.disabledTrackTypes.contains(tipo)
    AlertDialog(onDismissRequest = alCerrar,
        title = { Text(if (textos) "Subtítulos" else "Pista de audio") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (grupos.isEmpty()) Text(if (textos) "Este video no trae subtítulos." else "Este video no trae pistas de audio.")
                if (textos && grupos.isNotEmpty()) FilaOpcion("Sin subtítulos", desactivado || grupos.none { it.isSelected }) {
                    p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
                    alCerrar()
                }
                grupos.forEachIndexed { gi, g ->
                    for (i in 0 until g.length) {
                        if (!g.isTrackSupported(i, true)) continue
                        FilaOpcion(describirPista(g, i, gi), !desactivado && g.isTrackSelected(i)) {
                            p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
                                .setTrackTypeDisabled(tipo, false)
                                .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, i))
                                .build()
                            alCerrar()
                        }
                    }
                }
                if (!textos) {
                    Spacer(Modifier.height(10.dp))
                    Text(if (Reproductor.ffmpegDisponible()) "Decodificador FFmpeg activo: AC3, E-AC3, DTS y TrueHD incluidos."
                        else "Decodificador FFmpeg no disponible en este procesador.",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = { TextButton(onClick = alCerrar) { Text("Cerrar") } })
}

@OptIn(UnstableApi::class)
private fun describirPista(g: Tracks.Group, i: Int, gi: Int): String {
    val f = g.getTrackFormat(i)
    val idioma = f.language?.takeIf { it.isNotBlank() && it != "und" }?.let { Locale(it).getDisplayLanguage(Locale("es")).replaceFirstChar { c -> c.uppercase() } }
    val nombre = f.label ?: idioma ?: "Pista ${gi + 1}"
    val codec = when (f.sampleMimeType) {
        MimeTypes.AUDIO_AC3 -> "AC3"; MimeTypes.AUDIO_E_AC3, MimeTypes.AUDIO_E_AC3_JOC -> "E-AC3"
        MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_DTS_HD -> "DTS"; MimeTypes.AUDIO_TRUEHD -> "TrueHD"
        MimeTypes.AUDIO_AAC -> "AAC"; MimeTypes.AUDIO_MPEG -> "MP3"; MimeTypes.AUDIO_OPUS -> "Opus"
        MimeTypes.AUDIO_VORBIS -> "Vorbis"; MimeTypes.AUDIO_FLAC -> "FLAC"
        MimeTypes.TEXT_SSA -> "SSA"; MimeTypes.APPLICATION_SUBRIP -> "SRT"; MimeTypes.TEXT_VTT -> "VTT"
        MimeTypes.APPLICATION_PGS -> "PGS"
        else -> f.sampleMimeType?.substringAfter('/')?.uppercase()
    }
    val canales = if (f.channelCount > 0) when (f.channelCount) { 1 -> "mono"; 2 -> "estéreo"; 6 -> "5.1"; 8 -> "7.1"; else -> "${f.channelCount} canales" } else null
    return listOfNotNull(nombre, if (idioma != null && f.label != null) idioma else null, codec, canales).joinToString(" · ")
}

@Composable
private fun FilaOpcion(texto: String, marcada: Boolean, alTocar: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = alTocar).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = marcada, onClick = alTocar)
        Text(texto, Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun DialogoVelocidad(p: ExoPlayer, alCerrar: () -> Unit) {
    val opciones = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)
    AlertDialog(onDismissRequest = alCerrar, title = { Text("Velocidad") },
        text = {
            Column {
                opciones.forEach { v ->
                    FilaOpcion(if (v == 1f) "Normal" else "${v}×", p.playbackParameters.speed == v) { p.setPlaybackSpeed(v); alCerrar() }
                }
            }
        },
        confirmButton = { TextButton(onClick = alCerrar) { Text("Cerrar") } })
}
