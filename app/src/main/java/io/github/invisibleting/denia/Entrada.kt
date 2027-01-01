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

private const val TOTAL = 3.6f

/** Fotos sueltas que flotan al principio (posición inicial, tamaño, giro). Siempre las mismas. */
private val RECUERDOS = Random(7).let { r -> List(18) { floatArrayOf(r.nextFloat(), r.nextFloat(), 0.5f + r.nextFloat() * 0.8f, r.nextFloat() * 90f - 45f) } }

/**
 * Entrada de Denia (toque para saltar), al estilo de Rover:
 * 1) noche con fotos sueltas que flotan → 2) se juntan en un anillo → 3) se forma el diafragma de una cámara
 * → 4) el diafragma se abre con un destello → 5) aparece el nombre → fundido a la galería.
 */
@Composable
fun Entrada(fondo: Color, acento: Color, primario: Color, nombre: String, imagen: ImageBitmap? = null, alTerminar: () -> Unit) {
    val t = remember { Animatable(0f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val medidor = rememberTextMeasurer()
    LaunchedEffect(Unit) {
        EntradaSegura.empieza()
        t.animateTo(TOTAL, tween((TOTAL * 1000).toInt(), easing = LinearEasing))
        EntradaSegura.termina(); alTerminar()
    }
    Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - seg(t.value, 3.15f, TOTAL) }.pointerInput(Unit) {
        detectTapGestures { scope.launch { t.stop(); EntradaSegura.termina(); alTerminar() } }
    }) {
        val s = t.value
        val c = Offset(size.width / 2, size.height * 0.44f)
        val R = size.minDimension * 0.17f
        drawRect(fondo)
        // Cielo: un halo tenue del color principal que respira
        drawCircle(Brush.radialGradient(listOf(primario.copy(alpha = 0.22f), Color.Transparent), c, size.maxDimension * 0.7f), radius = size.maxDimension)

        // 1-2) Las fotos sueltas viajan hasta el anillo y se achican
        val junta = easeInOut(seg(s, 0.15f, 1.45f))
        val desvanecer = 1f - seg(s, 1.3f, 1.7f)
        if (desvanecer > 0f) RECUERDOS.forEachIndexed { i, r ->
            val ang = Math.toRadians((i * 20.0) - 90.0)
            val destino = Offset(c.x + R * cos(ang).toFloat(), c.y + R * sin(ang).toFloat())
            val origen = Offset(r[0] * size.width, r[1] * size.height)
            val flota = sin((s * 1.6f + i).toDouble()).toFloat() * 10f * (1f - junta)
            val p = Offset(lerp(origen.x, destino.x, junta), lerp(origen.y, destino.y, junta) + flota)
            val lado = lerp(size.minDimension * 0.07f * r[2], R * 0.16f, junta)
            val a = seg(s, 0f, 0.5f) * desvanecer
            rotate(lerp(r[3], i * 20f, junta) + s * 40f * (1f - junta), p) {
                if (i % 3 == 0) {
                    // ✦ que se junta con las plumas
                    destello(p, lado * 0.55f, listOf(Color.White, acento, primario), a)
                } else {
                    // Pluma: cañón y dos barbas curvas
                    val l = lado * 1.1f
                    val pluma = Path().apply {
                        moveTo(p.x, p.y - l / 2)
                        quadraticBezierTo(p.x + l * 0.32f, p.y - l * 0.1f, p.x + l * 0.05f, p.y + l / 2)
                        lineTo(p.x - l * 0.02f, p.y + l / 2)
                        quadraticBezierTo(p.x - l * 0.3f, p.y - l * 0.05f, p.x, p.y - l / 2)
                        close()
                    }
                    drawPath(pluma, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.95f * a), (if (i % 2 == 0) primario else acento).copy(alpha = 0.6f * a)),
                        p.y - l / 2, p.y + l / 2))
                    drawLine(Color.White.copy(alpha = 0.7f * a), Offset(p.x, p.y - l * 0.45f), Offset(p.x + l * 0.02f, p.y + l * 0.62f), strokeWidth = 1.6f)
                }
            }
        }

        // 3) El diafragma: seis hojas que cierran el anillo y luego se abren
        val forma = easeOut(seg(s, 1.2f, 1.8f))
        val abre = easeInOut(seg(s, 1.9f, 2.6f))
        if (forma > 0f) {
            val giro = lerp(-60f, 0f, forma) + 30f * abre
            val hueco = R * 0.62f * abre
            for (i in 0 until 6) {
                val a0 = Math.toRadians((i * 60.0) + giro)
                val a1 = Math.toRadians((i * 60.0) + 60.0 + giro)
                val a2 = Math.toRadians((i * 60.0) + 60.0 + giro + 25.0)
                val a3 = Math.toRadians((i * 60.0) + giro + 25.0)
                val path = Path().apply {
                    moveTo(c.x + R * cos(a0).toFloat(), c.y + R * sin(a0).toFloat())
                    lineTo(c.x + R * cos(a1).toFloat(), c.y + R * sin(a1).toFloat())
                    lineTo(c.x + hueco * cos(a2).toFloat(), c.y + hueco * sin(a2).toFloat())
                    lineTo(c.x + hueco * cos(a3).toFloat(), c.y + hueco * sin(a3).toFloat())
                    close()
                }
                val col = if (i % 2 == 0) primario else lerpColor(primario, acento, 0.45f)
                drawPath(path, col.copy(alpha = forma))
                drawPath(path, Color.White.copy(alpha = 0.12f * forma), style = Stroke(width = 2f))
            }
            drawCircle(acento.copy(alpha = forma), radius = R * (1.06f + 0.04f * abre), center = c, style = Stroke(width = R * 0.07f))
        }

        // 4) El destello al abrirse
        val flash = seg(s, 2.0f, 2.35f) * (1f - seg(s, 2.35f, 3.0f))
        if (flash > 0f) drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.85f * flash), acento.copy(alpha = 0.35f * flash), Color.Transparent),
            c, R * (0.6f + 2.2f * seg(s, 2.0f, 3.0f))), radius = size.maxDimension, center = c)

        // 4b) Tras el destello aparece el fondo de Denia (el mismo de la portada de Fotos)
        val verFondo = easeOut(seg(s, 2.05f, 2.9f))
        if (imagen != null && verFondo > 0f) {
            val esc = max(size.width / imagen.width, size.height / imagen.height) * lerp(1.18f, 1.07f, verFondo)
            val dw = imagen.width * esc; val dh = imagen.height * esc
            drawImage(imagen, dstOffset = IntOffset(((size.width - dw) / 2).toInt(), ((size.height - dh) / 2).toInt()),
                dstSize = IntSize(dw.toInt(), dh.toInt()), alpha = verFondo, filterQuality = FilterQuality.Medium)
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, fondo.copy(alpha = 0.75f * verFondo))))
        }

        // 5) El nombre, con las letras que se acercan
        val n = easeOut(seg(s, 2.3f, 3.0f))
        if (n > 0f) {
            val txt = medidor.measure(nombre, TextStyle(color = Color.White.copy(alpha = n), fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, fontFamily = NUNITO,
                letterSpacing = lerp(18f, 8f, n).sp))
            drawText(txt, topLeft = Offset(c.x - txt.size.width / 2, c.y + R * 1.55f + (1f - n) * 24f))
            val sub = medidor.measure("tus recuerdos, en orden", TextStyle(color = Color.White.copy(alpha = 0.6f * seg(s, 2.6f, 3.1f)), fontSize = 14.sp, fontFamily = NUNITO, letterSpacing = 2.sp))
            drawText(sub, topLeft = Offset(c.x - sub.size.width / 2, c.y + R * 1.55f + txt.size.height + 6f))
        }
    }
}

private fun lerpColor(a: Color, b: Color, t: Float) = Color(lerp(a.red, b.red, t), lerp(a.green, b.green, t), lerp(a.blue, b.blue, t), lerp(a.alpha, b.alpha, t))
