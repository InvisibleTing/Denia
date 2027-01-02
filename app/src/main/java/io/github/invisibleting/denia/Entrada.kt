package io.github.invisibleting.denia

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.pow
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.max
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate

/**
 * Seguro de la entrada (como en Rover): si la app se cierra sola dos veces seguidas a mitad de la animación,
 * la entrada se apaga para que la app siempre abra. Se vuelve a encender en Ajustes → Apariencia.
 */
object EntradaSegura {
    private const val SIN_TERMINAR = "entrada_sin_terminar"
    fun permitir(): Boolean {
        if (Prefs.int(SIN_TERMINAR) >= 2) { Prefs.putInt(SIN_TERMINAR, 0); Prefs.entrada = false }
        return Prefs.entrada
    }
    fun empieza() { Prefs.putInt(SIN_TERMINAR, Prefs.int(SIN_TERMINAR) + 1) }
    fun termina() { Prefs.putInt(SIN_TERMINAR, 0) }
}

private fun clamp01(x: Float) = x.coerceIn(0f, 1f)
private fun seg(t: Float, a: Float, b: Float) = clamp01((t - a) / (b - a))
private fun easeOut(x: Float) = 1f - (1f - x).pow(3)
private fun easeInOut(x: Float) = if (x < 0.5f) 4 * x * x * x else 1 - (-2 * x + 2).pow(3) / 2
private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

private const val TOTAL = 4.6f

/** Plumas que salen volando cuando el capullo se abre: [ángulo, fuerza, tamaño, giro]. Siempre las mismas. */
private val ESTALLIDO = Random(7).let { r -> List(28) { floatArrayOf(r.nextFloat() * 360f, 0.5f + r.nextFloat() * 0.7f, 0.6f + r.nextFloat() * 0.7f, r.nextFloat() * 360f) } }

/**
 * Entrada de Remi (toque para saltar):
 * 1) en la noche aparece un capullo hecho con sus alas envueltas, con luz que late por dentro
 * → 2) las alas se abren con un destello y sueltan plumas → 3) Remi sale del capullo
 * → 4) las alas dibujadas se funden con las suyas, aparece el nombre → fundido a la galería.
 */
@Composable
fun Entrada(fondo: Color, acento: Color, primario: Color, nombre: String, imagen: ImageBitmap? = null, alTerminar: () -> Unit) {
    val t = remember { Animatable(0f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val medidor = rememberTextMeasurer()
    val remi = ImageBitmap.imageResource(R.drawable.remi_capullo)
    LaunchedEffect(Unit) {
        EntradaSegura.empieza()
        t.animateTo(TOTAL, tween((TOTAL * 1000).toInt(), easing = LinearEasing))
        EntradaSegura.termina(); alTerminar()
    }
    Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - seg(t.value, 4.05f, TOTAL) }.pointerInput(Unit) {
        detectTapGestures { scope.launch { t.stop(); EntradaSegura.termina(); alTerminar() } }
    }) {
        val s = t.value
        drawRect(fondo)
        val c = Offset(size.width / 2, size.height * 0.46f)
        // Tamaño de Remi en pantalla y del capullo
        val altoRemi = minOf(size.height * 0.8f, size.width * 1.05f * remi.height / remi.width)
        val anchoRemi = altoRemi * remi.width / remi.height
        val ry = altoRemi * 0.30f
        val rx = ry * 0.62f

        val llega = easeOut(seg(s, 0f, 0.7f))
        val abre = easeInOut(seg(s, 1.75f, 2.75f))
        val sale = easeOut(seg(s, 2.1f, 3.1f))
        val funde = seg(s, 2.3f, 2.95f)
        val latido = if (s < 1.9f) (0.5f + 0.5f * sin(s * 7.5f)).pow(3) else 0f
        val flash = seg(s, 1.8f, 2.05f) * (1f - seg(s, 2.05f, 2.9f))

        // Cielo: halo que respira
        drawCircle(Brush.radialGradient(listOf(primario.copy(alpha = 0.25f + 0.1f * latido), Color.Transparent), c, size.maxDimension * 0.65f),
            radius = size.maxDimension, center = c)

        // Al final, el fondo de la app aparece detrás para que el paso sea suave
        val verFondo = easeOut(seg(s, 3.2f, 4.1f))
        if (imagen != null && verFondo > 0f) {
            val esc = max(size.width / imagen.width, size.height / imagen.height) * lerp(1.15f, 1.07f, verFondo)
            val dw = imagen.width * esc; val dh = imagen.height * esc
            drawImage(imagen, dstOffset = IntOffset(((size.width - dw) / 2).toInt(), ((size.height - dh) / 2).toInt()),
                dstSize = IntSize(dw.toInt(), dh.toInt()), alpha = verFondo, filterQuality = FilterQuality.Medium)
        }

        // Luz dentro del capullo (late y se escapa por la unión de las alas)
        val luz = (0.35f + 0.65f * latido) * llega * (1f - abre * 0.6f)
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.55f * luz), acento.copy(alpha = 0.3f * luz), Color.Transparent), c, rx * 2.2f),
            radius = rx * 2.2f, center = c)

        // Remi sale: crece desde el centro del capullo y sube un poco, con un halo blanco detrás
        if (sale > 0f) {
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.5f * sale * (1f - verFondo * 0.7f)), Color.Transparent), c, altoRemi * 0.5f),
                radius = altoRemi * 0.5f, center = c)
            val k = lerp(0.5f, 1f, sale)
            val w = anchoRemi * k; val h = altoRemi * k
            val y = c.y - h / 2 + (1f - sale) * ry * 0.5f
            drawImage(remi, dstOffset = IntOffset((c.x - w / 2).toInt(), y.toInt()), dstSize = IntSize(w.toInt(), h.toInt()),
                alpha = sale.coerceIn(0f, 1f), filterQuality = FilterQuality.High)
        }

        // El capullo: dos alas de plumas envueltas que se abren hacia los lados
        val alfaAlas = llega * (1f - funde)
        if (alfaAlas > 0f) {
            val esc = lerp(0.7f, 1f, llega) * (1f + 0.025f * latido)
            for (lado in intArrayOf(-1, 1)) ala(lado, c, rx * esc, ry * esc, abre, alfaAlas, acento, primario)
            // Costura de luz en el frente, mientras está cerrado
            val costura = (0.4f + 0.6f * latido) * llega * (1f - abre)
            if (costura > 0f) drawLine(Brush.verticalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.9f * costura), Color.Transparent), c.y - ry * 0.75f, c.y + ry * 0.85f),
                Offset(c.x, c.y - ry * 0.75f), Offset(c.x, c.y + ry * 0.85f), strokeWidth = 3f + 5f * latido)
        }

        // ✦ que giran alrededor del capullo antes de abrirse
        val orbita = llega * (1f - seg(s, 1.7f, 2.2f))
        if (orbita > 0f) for (i in 0 until 5) {
            val a = s * 1.3f + i * 1.2566f
            val p = Offset(c.x + cos(a) * rx * 1.55f, c.y + sin(a) * ry * 1.15f * 0.55f)
            destello(p, (6f + 4f * sin(s * 3f + i)) * density, listOf(Color.White, acento), orbita * (0.5f + 0.5f * sin(a).coerceAtLeast(0f)))
        }

        // Destello al abrirse
        if (flash > 0f) drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.9f * flash), acento.copy(alpha = 0.4f * flash), Color.Transparent),
            c, ry * (0.5f + 2.5f * seg(s, 1.8f, 2.9f))), radius = size.maxDimension, center = c)

        // Plumas que salen volando y caen
        val u = seg(s, 1.85f, 4.2f)
        if (u > 0f && u < 1f) ESTALLIDO.forEach { e ->
            val ang = Math.toRadians(e[0].toDouble())
            val d = ry * 1.9f * e[1] * easeOut(u)
            val p = Offset(c.x + cos(ang).toFloat() * d, c.y + sin(ang).toFloat() * d * 0.8f + u * u * ry * 1.2f)
            val a = (1f - u) * seg(u, 0f, 0.05f)
            rotate(e[3] + u * 260f * (if (e[1] > 0.8f) 1 else -1), p) { plumaSuelta(p, 18f * density * e[2], a, acento) }
        }

        // El nombre
        val n = easeOut(seg(s, 2.9f, 3.6f))
        if (n > 0f) {
            val txt = medidor.measure(nombre.uppercase(), TextStyle(color = Color.White.copy(alpha = n), fontSize = 38.sp, fontWeight = FontWeight.Black, fontFamily = NUNITO,
                letterSpacing = lerp(22f, 10f, n).sp, shadow = androidx.compose.ui.graphics.Shadow(primario.copy(alpha = 0.9f * n), Offset.Zero, 24f)))
            drawText(txt, topLeft = Offset(c.x - txt.size.width / 2, size.height * 0.86f - txt.size.height + (1f - n) * 24f))
        }
    }
}

/**
 * Un ala hecha de plumas. Cerrada, sus puntas dibujan media elipse (medio capullo);
 * al abrirse giran hacia afuera desde el hombro, se abren en abanico y se alargan.
 */
private fun DrawScope.ala(lado: Int, c: Offset, rx: Float, ry: Float, abre: Float, alfa: Float, acento: Color, primario: Color) {
    // Cerrada cuelga de arriba del capullo; al abrirse el «hombro» baja a la espalda de Remi.
    val hombro0 = Offset(c.x + lado * rx * 0.12f, c.y - ry * 0.82f)
    val hombro = Offset(c.x + lado * lerp(rx * 0.12f, rx * 0.42f, abre), lerp(hombro0.y, c.y - ry * 0.12f, abre))
    val n = 13
    // De abajo hacia arriba, para que las plumas de arriba queden encima
    for (k in n - 1 downTo 0) {
        val f = k / (n - 1f)
        val th = Math.toRadians(lerp(-70f, 92f, f).toDouble())
        val punta0 = Offset(c.x + lado * rx * cos(th).toFloat(), c.y + ry * sin(th).toFloat())
        val dx = punta0.x - hombro0.x; val dy = punta0.y - hombro0.y
        val largo0 = kotlin.math.sqrt(dx * dx + dy * dy)
        val ang0 = Math.toDegrees(kotlin.math.atan2(dy, dx).toDouble()).toFloat()
        // Abierta: en abanico hacia afuera y abajo, como sus alas en el dibujo
        val meta = lerp(200f, 108f, f).let { if (lado < 0) it else 180f - it }
        val ang = ang0 + difAngulo(ang0, meta) * abre
        val largo = lerp(largo0, ry * (0.75f + 0.85f * f) * 1.25f, abre)
        val a = Math.toRadians(ang.toDouble())
        val punta = Offset(hombro.x + cos(a).toFloat() * largo, hombro.y + sin(a).toFloat() * largo)
        plumaLarga(hombro, punta, largo * (0.16f + 0.05f * (1f - f)), lado, alfa, acento, lerp(0.75f, 1f, 1f - f))
    }
    // Cobertoras: plumas cortas y claras cerca del hombro
    for (k in 6 downTo 0) {
        val f = k / 6f
        val ang0 = Math.toDegrees(kotlin.math.atan2(1.0, (lado * (0.2 + f * 0.9)))).toFloat()
        val meta = lerp(205f, 140f, f).let { if (lado < 0) it else 180f - it }
        val a = Math.toRadians((ang0 + difAngulo(ang0, meta) * abre).toDouble())
        val largo = ry * (0.42f + 0.12f * f) * (1f - 0.1f * abre)
        val punta = Offset(hombro.x + cos(a).toFloat() * largo, hombro.y + sin(a).toFloat() * largo)
        plumaLarga(hombro, punta, largo * 0.3f, lado, alfa, primario.copy(alpha = 0.6f), 1f)
    }
}

private fun difAngulo(a: Float, b: Float) = ((b - a + 540f) % 360f) - 180f

/** Pluma con forma de gota alargada, blanca que se tiñe de lila hacia la punta. */
private fun DrawScope.plumaLarga(base: Offset, punta: Offset, ancho: Float, lado: Int, alfa: Float, tinte: Color, luz: Float) {
    val dx = punta.x - base.x; val dy = punta.y - base.y
    val l = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
    val nx = -dy / l; val ny = dx / l
    val m1 = Offset(base.x + dx * 0.55f + nx * ancho, base.y + dy * 0.55f + ny * ancho)
    val m2 = Offset(base.x + dx * 0.5f - nx * ancho * 0.55f, base.y + dy * 0.5f - ny * ancho * 0.55f)
    val p = Path().apply {
        moveTo(base.x, base.y)
        quadraticBezierTo(m1.x, m1.y, punta.x, punta.y)
        quadraticBezierTo(m2.x, m2.y, base.x, base.y)
        close()
    }
    val blanco = Color(0xFFFFFFFF).copy(alpha = alfa)
    val lila = lerpColor(Color(0xFFE6DCF7), tinte, 0.35f).copy(alpha = alfa)
    drawPath(p, Brush.linearGradient(listOf(blanco, lerpColor(lila, Color.White, luz * 0.4f)), base, punta))
    drawPath(p, Color(0xFF7A6AA8).copy(alpha = 0.35f * alfa), style = Stroke(width = 1.4f))
    drawLine(Color(0xFFB9A9DC).copy(alpha = 0.5f * alfa), base, Offset(base.x + dx * 0.9f, base.y + dy * 0.9f), strokeWidth = 1.2f)
}

/** Pluma pequeña suelta (para el estallido). */
private fun DrawScope.plumaSuelta(p: Offset, l: Float, a: Float, tinte: Color) {
    if (a <= 0.01f) return
    plumaLarga(Offset(p.x, p.y - l / 2), Offset(p.x, p.y + l / 2), l * 0.22f, 1, a, tinte, 1f)
}

private fun lerpColor(a: Color, b: Color, t: Float) = Color(lerp(a.red, b.red, t), lerp(a.green, b.green, t), lerp(a.blue, b.blue, t), lerp(a.alpha, b.alpha, t))
