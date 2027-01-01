package io.github.invisibleting.denia

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.graphics.Matrix
import android.view.TextureView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/** Qué flota sobre el fondo. */
enum class Particulas { Burbujas, Chispas, Plumas }

/**
 * Un punto del dibujo que brilla y late (el emblema, la esfera, el orbe del halo…).
 * [v] es su lugar en la imagen vertical (fracciones 0..1); [h] en la horizontal, si el fondo la tiene.
 */
class Brillo(val v: Offset, val h: Offset?, val radio: Float, val centro: Color, val borde: Color, val ritmo: Float, val fase: Float, val estrella: Boolean = false)

/** Un fondo de la app. [foco] es la altura (0 arriba, 1 abajo) que se mantiene a la vista al recortar: la cara. */
class Fondo(val id: String, val nombre: String, val res: Int, val foco: Float, val particulas: Particulas,
            val brillos: List<Brillo>, val tieneHorizontal: Boolean = false, val video: Int = 0)

/** Fondos de Remi (dibujos y animación Live2D del amigo del usuario). */
val NOCHE = Fondo("noche", "Noche", R.drawable.fondo_noche, 0.27f, Particulas.Plumas, listOf(
    Brillo(Offset(0.13f, 0.39f), null, 0.09f, Color(0xFFFFFFFF), Color(0xFFB38CFF), 1.2f, 0f, estrella = true),
    Brillo(Offset(0.42f, 0.41f), null, 0.035f, Color(0xFFE9DDFF), Color(0xFF8E6CFF), 1.8f, 1.5f),
))
val ANGEL = Fondo("angel", "Ángel", R.drawable.fondo_angel, 0.28f, Particulas.Plumas, emptyList(), video = R.raw.fondo_angel)
val CIELO = Fondo("cielo", "Cielo", R.drawable.fondo_cielo, 0.17f, Particulas.Plumas, listOf(
    Brillo(Offset(0.75f, 0.05f), null, 0.12f, Color(0xFFFFFFFF), Color(0xFF9FD8FF), 0.9f, 0f, estrella = true),
))
val FONDOS = listOf(NOCHE, ANGEL, CIELO)

/** Fondo elegido por el usuario desde su galería (se guarda en la app, nunca sale del teléfono). */
private val PROPIO = Fondo("propio", "Mi fondo", 0, 0.3f, Particulas.Chispas, emptyList())

object FondoDenia {
    /** Cambia cada vez que se elige otro fondo (o se reemplaza «Mi fondo»), para que la pantalla se redibuje. */
    var version by mutableIntStateOf(0)
        private set
    var elegido by mutableStateOf(FONDOS.first())
        private set
    /** Automático: «Noche» en modo oscuro y «Ángel» en modo claro. */
    var automatico by mutableStateOf(true)
        private set
    /** Lo pone el tema: si la app está en modo oscuro. */
    var oscuroActual by mutableStateOf(true)
    /** El fondo que se ve ahora. */
    val efectivo: Fondo get() = if (automatico) (if (oscuroActual) NOCHE else ANGEL) else elegido
    private var imagen by mutableStateOf<Pair<String, ImageBitmap>?>(null)
    /** Si la imagen no se pudo cargar (poca memoria o archivo dañado), se usa un degradado. */
    @Volatile var fallo = false
        private set

    fun iniciar(ctx: Context) {
        val id = Prefs.fondo
        automatico = id == "auto" || FONDOS.none { it.id == id } && id != PROPIO.id
        elegido = if (id == PROPIO.id && archivoPropio(ctx).exists()) PROPIO else FONDOS.firstOrNull { it.id == id } ?: FONDOS.first()
    }

    fun archivoPropio(ctx: Context) = File(ctx.filesDir, "fondo_propio.jpg")
    fun hayPropio(ctx: Context) = archivoPropio(ctx).exists()
    val propio: Fondo get() = PROPIO

    fun elegirAutomatico() {
        automatico = true; Prefs.fondo = "auto"
        borroso = null; imagen = null; fallo = false; version++
    }

    fun elegir(f: Fondo) {
        automatico = false
        elegido = f
        borroso = null
        Prefs.fondo = f.id
        imagen = null          // libera la anterior
        fallo = false
        version++
    }

    private fun clave(ctx: Context, h: Boolean) = efectivo.let { f -> "${f.id}:${if (h && f.tieneHorizontal) "h" else "v"}:$version" }

    fun enMemoria(ctx: Context, horizontal: Boolean): ImageBitmap? = imagen?.takeIf { it.first == clave(ctx, horizontal) }?.second

    /** Carga la imagen del fondo elegido para la orientación actual. Se llama fuera del hilo principal. */
    @Synchronized
    fun cargar(ctx: Context): ImageBitmap? {
        val h = ctx.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val k = clave(ctx, h)
        imagen?.takeIf { it.first == k }?.let { return it.second }
        if (fallo) return null
        return try {
            val f = efectivo
            val bmp = if (f.id == PROPIO.id) BitmapFactory.decodeFile(archivoPropio(ctx).path)
                      else BitmapFactory.decodeResource(ctx.resources, f.res)
            val img = bmp?.asImageBitmap()
            img?.prepareToDraw()
            if (img != null) imagen = k to img else fallo = true
            img
        } catch (_: OutOfMemoryError) { fallo = true; null }
        catch (_: Exception) { fallo = true; null }
    }

    private var borroso by mutableStateOf<Pair<String, ImageBitmap>?>(null)
    fun borrosoEnMemoria(ctx: Context, horizontal: Boolean): ImageBitmap? = borroso?.takeIf { it.first == clave(ctx, horizontal) }?.second

    /** Versión desenfocada y pequeña del fondo, para detrás de toda la app (cristal). */
    @Synchronized
    fun cargarBorroso(ctx: Context): ImageBitmap? {
        val h = ctx.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val k = clave(ctx, h)
        borroso?.takeIf { it.first == k }?.let { return it.second }
        val img = cargar(ctx) ?: return null
        return try {
            val src = img.asAndroidBitmap()
            val w = 90
            val alto = (src.height.toLong() * w / src.width).toInt().coerceAtLeast(1)
            val peq = Bitmap.createScaledBitmap(src, w, alto, true).copy(Bitmap.Config.ARGB_8888, true)
            desenfocar(peq, 4); desenfocar(peq, 4); desenfocar(peq, 3)
            val r = peq.asImageBitmap()
            borroso = k to r
            r
        } catch (_: Throwable) { null }
    }

    /** Desenfoque de caja (horizontal y vertical) sobre un bitmap pequeño. */
    private fun desenfocar(b: Bitmap, radio: Int) {
        val w = b.width; val h = b.height
        val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        fun pasada(src: IntArray, dst: IntArray, largo: Int, lineas: Int, paso: Int, salto: Int) {
            for (l in 0 until lineas) {
                var r = 0; var g = 0; var bl = 0; val base = l * salto
                for (i in -radio..radio) { val c = src[base + i.coerceIn(0, largo - 1) * paso]; r += c shr 16 and 255; g += c shr 8 and 255; bl += c and 255 }
                val n = radio * 2 + 1
                for (i in 0 until largo) {
                    dst[base + i * paso] = (0xFF shl 24) or ((r / n) shl 16) or ((g / n) shl 8) or (bl / n)
                    val sale = src[base + (i - radio).coerceIn(0, largo - 1) * paso]
                    val entra = src[base + (i + radio + 1).coerceIn(0, largo - 1) * paso]
                    r += (entra shr 16 and 255) - (sale shr 16 and 255)
                    g += (entra shr 8 and 255) - (sale shr 8 and 255)
                    bl += (entra and 255) - (sale and 255)
                }
            }
        }
        pasada(px, tmp, w, h, 1, w)      // filas
        pasada(tmp, px, h, w, w, 1)      // columnas
        b.setPixels(px, 0, w, 0, 0, w, h)
    }

    /** Copia la imagen que eligió el usuario (reducida a un tamaño razonable) y la pone de fondo. */
    suspend fun guardarPropio(ctx: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val opc = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opc) }
            var muestra = 1
            while (max(opc.outWidth, opc.outHeight) / muestra > 2600) muestra *= 2
            val bmp = ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = muestra })
            } ?: return@withContext false
            val tmp = File(ctx.filesDir, "fondo_propio.tmp")
            tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            bmp.recycle()
            tmp.renameTo(archivoPropio(ctx))
            withContext(Dispatchers.Main) { elegir(PROPIO) }
            true
        } catch (_: Throwable) { false }
    }
}

// Partículas: siempre en las mismas posiciones. Van más a los lados para no tapar la cara.
private fun ladoAleatorio(r: Random, centro: Float = 0.2f) =
    if (r.nextFloat() < centro) r.nextFloat() else if (r.nextBoolean()) r.nextFloat() * 0.3f else 0.7f + r.nextFloat() * 0.3f

/** [x, y, fase, velocidad, tamaño] */
private val ESTRELLAS = Random(11).let { r -> List(42) { floatArrayOf(ladoAleatorio(r, 0f), r.nextFloat() * 0.75f, r.nextFloat(), 0.8f + r.nextFloat() * 2.2f, 0.6f + r.nextFloat() * 1.8f) } }
/** [x, radio, velocidad, fase] */
private val BURBUJAS = Random(23).let { r -> List(13) { floatArrayOf(ladoAleatorio(r), 6f + r.nextFloat() * 22f, 0.025f + r.nextFloat() * 0.045f, r.nextFloat()) } }
/** [x, tamaño, velocidad, fase, color, giro] */
private val CHISPAS = Random(37).let { r -> List(22) { floatArrayOf(ladoAleatorio(r, 0.35f), 3f + r.nextFloat() * 7f, 0.02f + r.nextFloat() * 0.05f, r.nextFloat(), r.nextInt(3).toFloat(), r.nextFloat() * 360f) } }
private val COLORES_CHISPA = listOf(Color(0xFFB38CFF), Color(0xFF7FE3FF), Color(0xFFFF9FE0))

/**
 * Fondo vivo: la imagen elegida con partículas (burbujas o chispas de luz), estrellas que titilan, puntos que laten,
 * una respiración lenta y un leve paralaje al inclinar el teléfono. Con [animado] = false queda quieto.
 * [foco] = null usa la altura de la cara propia de cada fondo.
 */
@Composable
fun FondoVivo(modifier: Modifier = Modifier, foco: Float? = null, animado: Boolean = Prefs.fondoAnimado, intensidad: Float = 1f) {
    val ctx = LocalContext.current
    val horizontal = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val fondo = FondoDenia.efectivo
    val version = FondoDenia.version
    val img = FondoDenia.enMemoria(ctx, horizontal)
    val conVideo = animado && fondo.video != 0
    LaunchedEffect(horizontal, version, FondoDenia.efectivo.id) { if (img == null) withContext(Dispatchers.IO) { FondoDenia.cargar(ctx) } }
    var t by remember { mutableFloatStateOf(0f) }
    if (animado) LaunchedEffect(Unit) {
        val inicio = withFrameNanos { it }
        while (true) withFrameNanos { t = (it - inicio) / 1_000_000_000f }
    }
    val inclinacion = if (animado) rememberInclinacion() else null
    val usarH = horizontal && fondo.tieneHorizontal
    val alto = foco ?: fondo.foco

    Box(modifier.clipToBounds()) {
    if (conVideo) VideoFondo(fondo.video, alto, Modifier.fillMaxSize())
    Canvas(Modifier.fillMaxSize()) {
        val dp = density
        val inc = inclinacion?.value ?: Offset.Zero
        val calido = fondo.id != NOCHE.id
        if (conVideo) {
            // El Live2D ya se mueve: encima luz que pasa, plumas en tres profundidades y destellos.
            rayos(t, dp, intensidad * 0.7f, calido)
            PLUMAS_LEJOS.forEach { pluma(it, t, dp, intensidad * 0.45f, inc * (6 * dp)) }
            estrellas(t, dp, intensidad * 0.5f)
            PLUMAS.forEach { pluma(it, t, dp, intensidad * 0.75f, inc * (14 * dp)) }
            destellos(t, dp, intensidad)
            PLUMAS_CERCA.forEach { pluma(it, t, dp, intensidad * 0.6f, inc * (30 * dp), cerca = true) }
            return@Canvas
        }
        if (img == null) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF3B2A6E), Color(0xFF14142A))))
            return@Canvas
        }
        // «Recortar para llenar», con margen para respirar y moverse sin ver los bordes.
        val zoom = 1.07f + if (animado) 0.025f * sin(t * 0.33f) else 0f
        val s = max(size.width / img.width, size.height / img.height) * zoom
        val dw = img.width * s
        val dh = img.height * s
        val ox = ((size.width - dw) / 2 + inc.x * 16 * dp).coerceIn(size.width - dw, 0f)
        val oy = (size.height / 2 - alto * dh + inc.y * 16 * dp).coerceIn(size.height - dh, 0f)
        drawImage(img, dstOffset = IntOffset(ox.toInt(), oy.toInt()), dstSize = IntSize(dw.toInt() + 1, dh.toInt() + 1),
            filterQuality = FilterQuality.Medium)
        if (!animado) return@Canvas

        rayos(t, dp, intensidad, calido)
        bokeh(t, dp, intensidad, inc * (10 * dp), calido)
        estrellas(t, dp, intensidad)
        fondo.brillos.forEach { b ->
            val f = if (usarH) b.h ?: b.v else b.v
            brillo(b, Offset(ox + f.x * dw, oy + f.y * dh), dw, t, dp, intensidad)
        }
        when (fondo.particulas) {
            Particulas.Burbujas -> BURBUJAS.forEach { burbuja(it, t, dp, intensidad) }
            Particulas.Chispas -> CHISPAS.forEach { chispa(it, t, dp, intensidad) }
            Particulas.Plumas -> {
                PLUMAS_LEJOS.forEach { pluma(it, t, dp, intensidad * 0.5f, inc * (6 * dp)) }
                PLUMAS.forEach { pluma(it, t, dp, intensidad, inc * (14 * dp)) }
                CHISPAS.take(12).forEach { chispa(it, t, dp, intensidad * 0.7f) }
            }
        }
        destellos(t, dp, intensidad)
        if (fondo.particulas == Particulas.Plumas) PLUMAS_CERCA.forEach { pluma(it, t, dp, intensidad * 0.7f, inc * (30 * dp), cerca = true) }
    }
    }
}

/** Rayos de luz que entran en diagonal desde arriba y se mecen despacio. */
private fun DrawScope.rayos(t: Float, dp: Float, intensidad: Float, calido: Boolean) {
    val origen = Offset(size.width * 0.15f, -size.height * 0.08f)
    val largo = size.height * 1.5f
    val color = if (calido) Color(0xFFFFF4E0) else Color(0xFFD9C8FF)
    RAYOS.forEach { r ->
        val ang = r[0] + sin(t * 0.13f + r[2] * 6f) * 3.5f
        val luz = (0.55f + 0.45f * sin(t * r[3] + r[2] * 10f)).coerceIn(0f, 1f)
        val a = 0.16f * luz * intensidad
        if (a < 0.005f) return@forEach
        val ancho = r[1] * size.width
        rotate(ang, origen) {
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, color.copy(alpha = a), Color.Transparent), origen.x - ancho / 2, origen.x + ancho / 2),
                topLeft = Offset(origen.x - ancho / 2, origen.y), size = Size(ancho, largo))
        }
    }
}

/** Círculos de luz desenfocados que suben muy despacio (profundidad). */
private fun DrawScope.bokeh(t: Float, dp: Float, intensidad: Float, desplazar: Offset, calido: Boolean) {
    BOKEH.forEach { b ->
        val ciclo = (t * b[2] + b[3]) % 1f
        val r = b[1] * dp
        val y = size.height * (1.1f - 1.2f * ciclo) + desplazar.y
        val x = b[0] * size.width + sin(t * 0.2f + b[3] * 7f) * 30f * dp + desplazar.x
        val a = (minOf(ciclo / 0.2f, (1f - ciclo) / 0.3f, 1f)).coerceIn(0f, 1f) * 0.22f * intensidad
        if (a <= 0.005f) return@forEach
        val col = if (b[4] > 0.5f) (if (calido) Color(0xFFFFE3F3) else Color(0xFFE2D3FF)) else Color(0xFFFFFFFF)
        drawCircle(Brush.radialGradient(0f to col.copy(alpha = a), 0.7f to col.copy(alpha = a * 0.6f), 1f to Color.Transparent, center = Offset(x, y), radius = r),
            radius = r, center = Offset(x, y))
    }
}

/** ✦ que aparecen, brillan y se apagan en distintos lugares. */
private fun DrawScope.destellos(t: Float, dp: Float, intensidad: Float) {
    DESTELLOS.forEach { d ->
        val ciclo = (t * d[3] + d[2]) % 1f
        val vida = if (ciclo < 0.35f) sin(ciclo / 0.35f * Math.PI.toFloat()) else 0f
        if (vida <= 0.01f) return@forEach
        val c = Offset(d[0] * size.width, d[1] * size.height)
        val r = d[4] * dp * (0.6f + 0.4f * vida)
        rotate(ciclo * 120f, c) {
            destello(c, r, listOf(Color.White, Color(0xFFFFD2F0), Color(0xFFD7C4FF)), vida * intensidad)
        }
    }
}

/** Video en bucle, sin sonido, recortado para llenar y con la cara a la vista. Se pausa cuando la app no se ve. */
@Composable
private fun VideoFondo(res: Int, foco: Float, modifier: Modifier) {
    val ctx = LocalContext.current
    val player = remember(res) {
        ExoPlayer.Builder(ctx).build().apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ONE
            setMediaItem(MediaItem.fromUri(Uri.parse("android.resource://${ctx.packageName}/$res")))
            prepare()
            playWhenReady = true
        }
    }
    @Suppress("DEPRECATION") val ciclo = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(player, ciclo) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) { Lifecycle.Event.ON_PAUSE -> player.pause(); Lifecycle.Event.ON_RESUME -> player.play(); else -> {} }
        }
        ciclo.lifecycle.addObserver(obs)
        onDispose { ciclo.lifecycle.removeObserver(obs); player.release() }
    }
    AndroidView(factory = { c ->
        TextureView(c).also { tv ->
            fun ajustar() {
                val vw = player.videoSize.width.toFloat().takeIf { it > 0 } ?: 720f
                val vh = player.videoSize.height.toFloat().takeIf { it > 0 } ?: 1280f
                val w = tv.width.toFloat(); val h = tv.height.toFloat()
                if (w <= 0f || h <= 0f) return
                val e = max(w / vw, h / vh) * 1.04f
                val alto = vh * e
                val m = Matrix()
                m.setScale(vw * e / w, alto / h, w / 2, h / 2)
                val arribaCentrado = (h - alto) / 2
                val arriba = (h / 2 - foco * alto).coerceIn(h - alto, 0f)
                m.postTranslate(0f, arriba - arribaCentrado)
                tv.setTransform(m)
            }
            tv.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> ajustar() }
            player.addListener(object : Player.Listener { override fun onVideoSizeChanged(videoSize: VideoSize) { ajustar() } })
            player.setVideoTextureView(tv)
        }
    }, modifier = modifier)
}

/** [x, tamaño, velocidad, fase, giro] — tres profundidades: lejos (pequeñas, lentas), medio y cerca (grandes, rápidas). */
private val PLUMAS = Random(51).let { r -> List(8) { floatArrayOf(ladoAleatorio(r, 0.3f), 9f + r.nextFloat() * 10f, 0.016f + r.nextFloat() * 0.02f, r.nextFloat(), r.nextFloat() * 360f) } }
private val PLUMAS_LEJOS = Random(61).let { r -> List(12) { floatArrayOf(r.nextFloat(), 4f + r.nextFloat() * 4f, 0.008f + r.nextFloat() * 0.01f, r.nextFloat(), r.nextFloat() * 360f) } }
private val PLUMAS_CERCA = Random(71).let { r -> List(3) { floatArrayOf(ladoAleatorio(r, 0f), 24f + r.nextFloat() * 12f, 0.03f + r.nextFloat() * 0.02f, r.nextFloat(), r.nextFloat() * 360f) } }
/** [ángulo, ancho, fase, ritmo] */
private val RAYOS = Random(81).let { r -> List(5) { floatArrayOf(-38f + it * 9f + r.nextFloat() * 4f, 0.06f + r.nextFloat() * 0.12f, r.nextFloat(), 0.15f + r.nextFloat() * 0.25f) } }
/** [x, radio, velocidad, fase, color] */
private val BOKEH = Random(91).let { r -> List(7) { floatArrayOf(ladoAleatorio(r, 0.2f), 18f + r.nextFloat() * 34f, 0.006f + r.nextFloat() * 0.008f, r.nextFloat(), r.nextFloat()) } }
/** [x, y, fase, ritmo, tamaño] */
private val DESTELLOS = Random(101).let { r -> List(9) { floatArrayOf(ladoAleatorio(r, 0.3f), 0.08f + r.nextFloat() * 0.6f, r.nextFloat(), 0.12f + r.nextFloat() * 0.18f, 7f + r.nextFloat() * 8f) } }

/** Pluma blanca que cae despacio meciéndose, como las de los dibujos. */
private fun DrawScope.pluma(p: FloatArray, t: Float, dp: Float, intensidad: Float, desplazar: Offset = Offset.Zero, cerca: Boolean = false) {
    val ciclo = (t * p[2] + p[3]) % 1f
    val largo = p[1] * dp * 1.6f
    val y = -largo + (size.height + largo * 2) * ciclo + desplazar.y
    val x = p[0] * size.width + sin(t * 0.55f + p[3] * 8f) * 28f * dp + desplazar.x
    val a = (minOf(ciclo / 0.1f, (1f - ciclo) / 0.15f, 1f)).coerceIn(0f, 1f) * 0.85f * intensidad
    if (a <= 0.01f) return
    val c = Offset(x, y)
    val angulo = p[4] + sin(t * 0.8f + p[3] * 5f) * 35f
    // Las de cerca se ven «fuera de foco»: más halo y menos detalle.
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = (if (cerca) 0.4f else 0.25f) * a), Color.Transparent), c, largo * (if (cerca) 1.8f else 1.3f)),
        radius = largo * (if (cerca) 1.8f else 1.3f), center = c)
    rotate(angulo, c) {
        val ancho = largo * 0.32f
        val hoja = Path().apply {
            moveTo(c.x, c.y - largo)
            cubicTo(c.x + ancho * 1.3f, c.y - largo * 0.5f, c.x + ancho, c.y + largo * 0.4f, c.x, c.y + largo * 0.75f)
            cubicTo(c.x - ancho * 0.9f, c.y + largo * 0.3f, c.x - ancho * 1.2f, c.y - largo * 0.55f, c.x, c.y - largo)
            close()
        }
        drawPath(hoja, Color.White.copy(alpha = 0.78f * a))
        drawPath(hoja, Color(0xFFE6DAFF).copy(alpha = 0.6f * a), style = Stroke(width = dp * 0.6f))
        drawLine(Color(0xFFD9CCF5).copy(alpha = 0.9f * a), Offset(c.x, c.y - largo * 0.9f), Offset(c.x, c.y + largo), strokeWidth = dp * 0.9f)
    }
}

private fun DrawScope.estrellas(t: Float, dp: Float, intensidad: Float) {
    ESTRELLAS.forEach { e ->
        val luz = 0.5f + 0.5f * sin(t * e[3] + e[2] * 6.283f)
        val a = luz * luz * 0.85f * intensidad
        val c = Offset(e[0] * size.width, e[1] * size.height)
        drawCircle(Color.White.copy(alpha = a), radius = e[4] * dp * 0.9f, center = c)
        if (e[4] > 1.9f && luz > 0.75f) {   // las grandes lanzan un destello en cruz
            val l = e[4] * dp * 4f * luz
            drawLine(Color.White.copy(alpha = a * 0.7f), Offset(c.x - l, c.y), Offset(c.x + l, c.y), strokeWidth = dp * 0.8f)
            drawLine(Color.White.copy(alpha = a * 0.7f), Offset(c.x, c.y - l), Offset(c.x, c.y + l), strokeWidth = dp * 0.8f)
        }
    }
}

private fun DrawScope.brillo(b: Brillo, c: Offset, anchoImagen: Float, t: Float, dp: Float, intensidad: Float) {
    val pulso = 0.5f + 0.5f * sin(t * b.ritmo + b.fase)
    val r = anchoImagen * b.radio
    drawCircle(Brush.radialGradient(listOf(b.centro.copy(alpha = 0.55f * pulso * intensidad), b.borde.copy(alpha = 0.22f * pulso * intensidad), Color.Transparent),
        c, r * (1.5f + 0.5f * pulso)), radius = r * 2.2f, center = c)
    if (b.estrella) {
        // Destello de cuatro puntas que gira muy despacio
        val l = r * (0.9f + 0.7f * pulso)
        rotate(t * 8f, c) {
            for (k in 0 until 2) {
                val ang = k * 90f
                rotate(ang, c) {
                    drawLine(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.85f * pulso * intensidad), Color.Transparent), c.x - l, c.x + l),
                        Offset(c.x - l, c.y), Offset(c.x + l, c.y), strokeWidth = dp * 1.6f)
                }
            }
        }
        drawCircle(Color.White.copy(alpha = 0.9f * pulso * intensidad), radius = dp * 2.2f, center = c)
    }
}

private fun DrawScope.burbuja(b: FloatArray, t: Float, dp: Float, intensidad: Float) {
    val ciclo = (t * b[2] + b[3]) % 1f
    val r = b[1] * dp
    val y = size.height + r - (size.height + r * 2) * ciclo
    val x = b[0] * size.width + sin(t * 0.7f + b[3] * 12f) * 10f * dp
    val a = (minOf(ciclo / 0.12f, (1f - ciclo) / 0.2f, 1f)).coerceIn(0f, 1f) * 0.9f * intensidad
    if (a <= 0.01f) return
    val c = Offset(x, y)
    drawCircle(Brush.radialGradient(0.55f to Color.Transparent, 0.92f to Color(0xFFE9D8FF).copy(alpha = 0.28f * a),
        1f to Color.White.copy(alpha = 0.5f * a), center = c, radius = r), radius = r, center = c)
    drawCircle(Color.White.copy(alpha = 0.35f * a), radius = r, center = c, style = Stroke(width = dp * 0.8f))
    // Reflejo tornasol (rosa y celeste) y el punto de luz
    val caja = Size(r * 1.6f, r * 1.6f)
    val esquina = Offset(c.x - r * 0.8f, c.y - r * 0.8f)
    drawArc(Color(0xFFFF9FD8).copy(alpha = 0.45f * a), 200f, 70f, false, esquina, caja, style = Stroke(width = dp * 1.2f))
    drawArc(Color(0xFF8FE3FF).copy(alpha = 0.4f * a), 20f, 60f, false, esquina, caja, style = Stroke(width = dp * 1.2f))
    drawCircle(Color.White.copy(alpha = 0.8f * a), radius = r * 0.16f, center = Offset(c.x - r * 0.38f, c.y - r * 0.4f))
}

/** Fragmento de luz que sube girando y titila, como los de las animaciones del fondo. */
private fun DrawScope.chispa(p: FloatArray, t: Float, dp: Float, intensidad: Float) {
    val ciclo = (t * p[2] + p[3]) % 1f
    val lado = p[1] * dp
    val y = size.height * (1.05f - 1.15f * ciclo)
    val x = p[0] * size.width + sin(t * 0.9f + p[3] * 9f) * 22f * dp
    val titileo = 0.6f + 0.4f * sin(t * 3.1f + p[3] * 20f)
    val a = (minOf(ciclo / 0.1f, (1f - ciclo) / 0.25f, 1f)).coerceIn(0f, 1f) * titileo * intensidad
    if (a <= 0.01f) return
    val c = Offset(x, y)
    val col = COLORES_CHISPA[p[4].toInt()]
    drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.55f * a), Color.Transparent), c, lado * 3.2f), radius = lado * 3.2f, center = c)
    rotate(p[5] + t * 40f * (if (p[4] > 1f) -1 else 1), c) {
        val forma = Path().apply {
            moveTo(c.x, c.y - lado)
            lineTo(c.x + lado * 0.55f, c.y + lado * 0.2f)
            lineTo(c.x - lado * 0.15f, c.y + lado * 0.8f)
            lineTo(c.x - lado * 0.6f, c.y - lado * 0.1f)
            close()
        }
        drawPath(forma, col.copy(alpha = 0.9f * a))
        drawPath(forma, Color.White.copy(alpha = 0.7f * a), style = Stroke(width = dp * 0.6f))
    }
    drawCircle(Color.White.copy(alpha = 0.9f * a), radius = lado * 0.22f, center = c)
}

/**
 * Cuánto se inclina el teléfono respecto a como se sostiene normalmente (-1..1 en cada eje).
 * Vuelve solo al centro si se deja quieto en otra posición.
 */
@Composable
private fun rememberInclinacion(): State<Offset> {
    val ctx = LocalContext.current
    val estado = remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(SensorManager::class.java)
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        var rx = 0f; var ry = 0f; var bx = 0f; var by = 0f; var primero = true
        val oyente = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val gx = e.values[0] / 9.81f
                val gy = e.values[1] / 9.81f
                if (primero) { rx = gx; ry = gy; bx = gx; by = gy; primero = false }
                rx += (gx - rx) * 0.12f; ry += (gy - ry) * 0.12f
                bx += (gx - bx) * 0.008f; by += (gy - by) * 0.008f
                estado.value = Offset(((bx - rx) * 3f).coerceIn(-1f, 1f), ((ry - by) * 3f).coerceIn(-1f, 1f))
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (sensor != null) sm?.registerListener(oyente, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sm?.unregisterListener(oyente) }
    }
    return estado
}


/**
 * Fondo de toda la app: el dibujo elegido, desenfocado y velado, con unas pocas chispas y estrellas lentas.
 * Encima van los paneles de cristal.
 */
@Composable
fun FondoApp(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val horizontal = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val version = FondoDenia.version
    val img = FondoDenia.borrosoEnMemoria(ctx, horizontal)
    LaunchedEffect(horizontal, version, FondoDenia.efectivo.id) { if (img == null) withContext(Dispatchers.IO) { FondoDenia.cargarBorroso(ctx) } }
    val v = LocalVidrio.current
    val animado = Prefs.fondoAnimado
    var t by remember { mutableFloatStateOf(0f) }
    if (animado) LaunchedEffect(Unit) {
        val inicio = withFrameNanos { it }
        while (true) withFrameNanos { t = (it - inicio) / 1_000_000_000f }
    }
    Canvas(modifier.clipToBounds()) {
        if (img != null) {
            val s = max(size.width / img.width, size.height / img.height) * 1.15f
            val dw = img.width * s; val dh = img.height * s
            drawImage(img, dstOffset = IntOffset(((size.width - dw) / 2).toInt(), ((size.height - dh) / 2).toInt()),
                dstSize = IntSize(dw.toInt() + 1, dh.toInt() + 1), filterQuality = FilterQuality.High)
        } else drawRect(Brush.verticalGradient(listOf(Color(0xFF3B2A6E), Color(0xFF14142A))))
        drawRect(v.velo)
        drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.65f to Color.Transparent,
            1f to (if (v.oscuro) Color.Black.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.25f))))
        if (animado) {
            val dp = density
            val k = if (v.oscuro) 0.45f else 0.6f
            estrellas(t * 0.6f, dp, 0.35f * k)
            CHISPAS.take(10).forEach { chispa(it, t * 0.5f, dp, 0.35f * k) }
            PLUMAS.take(4).forEach { pluma(it, t * 0.5f, dp, 0.3f * k) }
        }
    }
}
