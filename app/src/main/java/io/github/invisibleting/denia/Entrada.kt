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
import androidx.compose.ui.graphics.drawscope.withTransform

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

private const val TOTAL = 5.0f

/** Plumas que salen volando cuando el capullo se abre: [ángulo, fuerza, tamaño, giro]. Siempre las mismas. */
private val ESTALLIDO = Random(7).let { r -> List(22) { floatArrayOf(r.nextFloat() * 360f, 0.5f + r.nextFloat() * 0.7f, 0.6f + r.nextFloat() * 0.7f, r.nextFloat() * 360f) } }

/** Hombros de cada ala dentro de las capas (imágenes de 1000 × 1521 px). */
private val HOMBRO_IZQ = Offset(276f, 566f)
private val HOMBRO_DER = Offset(676f, 511f)
private const val CAPA_W = 1000f
private const val CAPA_H = 1521f

/** Sale un poco de más y regresa, para que las alas «se asienten» al abrirse. */
private fun rebote(x: Float): Float { val c1 = 1.5f; val c3 = c1 + 1f; return 1f + c3 * (x - 1f).pow(3) + c1 * (x - 1f).pow(2) }

/**
 * Entrada de Remi (toque para saltar), hecha con el dibujo del amigo del usuario separado en capas:
 * 1) sus alas reales, plegadas por delante, forman un capullo con luz que late por dentro
 * → 2) las alas giran hacia atrás y se abren con un destello y plumas sueltas
 * → 3) Remi aparece detrás, las alas quedan justo como en el dibujo → 4) el nombre → fundido a la galería.
 */
@Composable
fun Entrada(fondo: Color, acento: Color, primario: Color, nombre: String, imagen: ImageBitmap? = null, alTerminar: () -> Unit) {
    val t = remember { Animatable(0f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val medidor = rememberTextMeasurer()
    val cuerpo = ImageBitmap.imageResource(R.drawable.remi_cuerpo)
    val alaIzq = ImageBitmap.imageResource(R.drawable.remi_ala_izq)
    val alaDer = ImageBitmap.imageResource(R.drawable.remi_ala_der)
    LaunchedEffect(Unit) {
        EntradaSegura.empieza()
        t.animateTo(TOTAL, tween((TOTAL * 1000).toInt(), easing = LinearEasing))
        EntradaSegura.termina(); alTerminar()
    }
    Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - seg(t.value, 4.4f, TOTAL) }.pointerInput(Unit) {
        detectTapGestures { scope.launch { t.stop(); EntradaSegura.termina(); alTerminar() } }
    }) {
        val s = t.value
        drawRect(fondo)
        // Dónde va el dibujo completo
        val esc = minOf(size.height * 0.8f / CAPA_H, size.width * 1.02f / CAPA_W)
        val ox = (size.width - CAPA_W * esc) / 2
        val oy = size.height * 0.47f - CAPA_H * esc / 2
        val c = Offset(size.width / 2, oy + 760f * esc)
        val dst = IntSize((CAPA_W * esc).toInt(), (CAPA_H * esc).toInt())
        val origen = IntOffset(ox.toInt(), oy.toInt())

        val llega = easeOut(seg(s, 0f, 0.9f))
        val ab = seg(s, 2.0f, 3.15f)
        val abre = if (ab > 0f) rebote(ab) else 0f
        val verCuerpo = easeOut(seg(s, 2.25f, 3.05f))
        val latido = if (s < 2.05f) (0.5f + 0.5f * sin(s * 6.5f)).pow(3) else 0f
        val flash = seg(s, 2.0f, 2.25f) * (1f - seg(s, 2.25f, 3.0f))

        // Cielo que respira
        drawCircle(Brush.radialGradient(listOf(primario.copy(alpha = 0.28f + 0.1f * latido), Color.Transparent), c, size.maxDimension * 0.65f),
            radius = size.maxDimension, center = c)

        // Luz dentro del capullo
        val luz = (0.45f + 0.55f * latido) * llega * (1f - abre.coerceIn(0f, 1f))
        if (luz > 0f) drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.6f * luz), acento.copy(alpha = 0.35f * luz), Color.Transparent), c, 190f * esc * 2.2f),
            radius = 190f * esc * 2.2f, center = c)

        // Remi aparece detrás de las alas
        if (verCuerpo > 0f) {
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.35f * verCuerpo * (1f - seg(s, 3.2f, 4.2f))), Color.Transparent), c, CAPA_H * esc * 0.45f),
                radius = CAPA_H * esc * 0.45f, center = c)
            val k = lerp(0.88f, 1f, verCuerpo)
            withTransform({ scale(k, k, c); translate(0f, (1f - verCuerpo) * 40f * esc) }) {
                drawImage(cuerpo, dstOffset = origen, dstSize = dst, alpha = verCuerpo, filterQuality = FilterQuality.High)
            }
        }

        // Las alas: plegadas por delante (volteadas y juntas) → giran hasta su lugar en el dibujo
        if (llega > 0f) {
            val grupo = lerp(1.22f, 1f, abre.coerceIn(0f, 1f)) * lerp(0.85f, 1f, llega)
            val vaiven = sin(s * 1.6f) * 3f * (1f - abre.coerceIn(0f, 1f))
            val sx = lerp(-0.95f, 1f, abre)
            val sy = lerp(1.02f, 1f, abre)
            withTransform({ rotate(vaiven, c); scale(grupo, grupo, c) }) {
                for ((img, hombro, lado) in listOf(Triple(alaDer, HOMBRO_DER, 1), Triple(alaIzq, HOMBRO_IZQ, -1))) {
                    val p = Offset(ox + hombro.x * esc, oy + hombro.y * esc)
                    val corre = lerp(-lado * 70f, 0f, abre) * esc
                    val baja = lerp(60f, 0f, abre) * esc
                    withTransform({ translate(corre, baja); rotate(lerp(lado * 8f, 0f, abre), p); scale(sx, sy, p) }) {
                        drawImage(img, dstOffset = origen, dstSize = dst, alpha = llega, filterQuality = FilterQuality.High)
                    }
                }
            }
        }

        // ✦ que giran alrededor del capullo antes de abrirse
        val orbita = llega * (1f - seg(s, 1.8f, 2.2f))
        if (orbita > 0f) for (i in 0 until 5) {
            val a = s * 1.3f + i * 1.2566f
            val p = Offset(c.x + cos(a) * 260f * esc, c.y + sin(a) * 110f * esc)
            destello(p, (6f + 4f * sin(s * 3f + i)) * density, listOf(Color.White, acento), orbita * (0.35f + 0.65f * sin(a).coerceAtLeast(0f)))
        }

        // Destello al abrirse
        if (flash > 0f) drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.85f * flash), acento.copy(alpha = 0.35f * flash), Color.Transparent),
            c, 300f * esc * (0.5f + 2.5f * seg(s, 2.0f, 3.0f))), radius = size.maxDimension, center = c)

        // Plumas sueltas que salen y caen
        val u = seg(s, 2.05f, 4.4f)
        if (u > 0f && u < 1f) ESTALLIDO.forEach { e ->
            val ang = Math.toRadians(e[0].toDouble())
            val d = 700f * esc * e[1] * easeOut(u)
            val p = Offset(c.x + cos(ang).toFloat() * d, c.y + sin(ang).toFloat() * d * 0.8f + u * u * 500f * esc)
            val a = (1f - u) * seg(u, 0f, 0.05f)
            rotate(e[3] + u * 260f * (if (e[1] > 0.8f) 1 else -1), p) { plumaSuelta(p, 15f * density * e[2], a, acento) }
        }

        // El nombre
        val n = easeOut(seg(s, 3.2f, 3.9f))
        if (n > 0f) {
            val txt = medidor.measure(nombre.uppercase(), TextStyle(color = Color.White.copy(alpha = n), fontSize = 38.sp, fontWeight = FontWeight.Black, fontFamily = NUNITO,
                letterSpacing = lerp(22f, 10f, n).sp, shadow = androidx.compose.ui.graphics.Shadow(primario.copy(alpha = 0.9f * n), Offset.Zero, 24f)))
            drawText(txt, topLeft = Offset(c.x - txt.size.width / 2, size.height * 0.9f - txt.size.height + (1f - n) * 24f))
        }
    }
}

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
