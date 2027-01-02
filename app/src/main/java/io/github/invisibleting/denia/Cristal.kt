package io.github.invisibleting.denia

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/** Panel de cristal: relleno translúcido, borde con brillo arriba a la izquierda. */
@Composable
fun Modifier.vidrio(forma: Shape = RoundedCornerShape(24.dp), fuerte: Boolean = false): Modifier {
    val v = LocalVidrio.current
    return this.clip(forma).background(if (fuerte) v.rellenoFuerte else v.relleno).border(1.dp, v.borde, forma)
}

/**
 * Toque con «hundimiento»: el elemento se encoge un poco mientras se presiona y rebota al soltar.
 * Va al principio de la cadena de modificadores (antes del recorte y el fondo).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.tocable(alMantener: (() -> Unit)? = null, alTocar: () -> Unit): Modifier {
    val fuente = remember { MutableInteractionSource() }
    val apretado by fuente.collectIsPressedAsState()
    val esc by animateFloatAsState(if (apretado) 0.93f else 1f, spring(dampingRatio = 0.45f, stiffness = 700f), label = "tocar")
    return this.graphicsLayer { scaleX = esc; scaleY = esc }
        .combinedClickable(interactionSource = fuente, indication = null, onLongClick = alMantener, onClick = alTocar)
}

/** Forma de destello de cuatro puntas (✦), el sello de Remi. */
object FormaDestello : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = Outline.Generic(caminoDestello(Offset(size.width / 2, size.height / 2), size.minDimension / 2))
}

fun caminoDestello(c: Offset, r: Float, cintura: Float = 0.18f): Path = Path().apply {
    val k = r * cintura
    moveTo(c.x, c.y - r)
    quadraticBezierTo(c.x + k, c.y - k, c.x + r, c.y)
    quadraticBezierTo(c.x + k, c.y + k, c.x, c.y + r)
    quadraticBezierTo(c.x - k, c.y + k, c.x - r, c.y)
    quadraticBezierTo(c.x - k, c.y - k, c.x, c.y - r)
    close()
}

/** Dibuja un ✦ con degradado y un halo suave. */
fun DrawScope.destello(c: Offset, r: Float, colores: List<Color>, alfa: Float = 1f, halo: Boolean = true) {
    if (halo) drawCircle(Brush.radialGradient(listOf(colores.first().copy(alpha = 0.35f * alfa), Color.Transparent), c, r * 1.6f), r * 1.6f, c)
    drawPath(caminoDestello(c, r), Brush.linearGradient(colores.map { it.copy(alpha = it.alpha * alfa) }, Offset(c.x - r, c.y - r), Offset(c.x + r, c.y + r)))
}

/** ✦ pequeño que late (y gira despacio si [gira]). */
@Composable
fun Destello(modifier: Modifier = Modifier, tam: Dp = 14.dp, gira: Boolean = false, colores: List<Color>? = null) {
    val p = MaterialTheme.colorScheme.primary; val a = MaterialTheme.colorScheme.tertiary
    val cs = colores ?: listOf(p, a)
    val inf = rememberInfiniteTransition(label = "destello")
    val pulso by inf.animateFloat(0.82f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "pulso")
    val giro by inf.animateFloat(0f, if (gira) 360f else 0f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "giro")
    Canvas(modifier.size(tam)) {
        rotate(giro) { destello(center, size.minDimension / 2 * pulso, cs) }
    }
}

/** Título de grupo con su ✦ delante. */
@Composable
fun TituloEstrella(texto: String, modifier: Modifier = Modifier, detalle: String? = null) {
    Row(modifier.padding(start = 6.dp, top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Destello(tam = 13.dp)
        Text(texto, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 7.dp))
        if (detalle != null) Text(" · $detalle", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Degradado de la marca (rosa → violeta) para textos y botones. */
@Composable
fun degradadoMarca(): Brush = Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary))

/** Carga: un ✦ que gira y late, en lugar del círculo de siempre. */
@Composable
fun CargaEstrella(modifier: Modifier = Modifier, tam: Dp = 44.dp) {
    val p = MaterialTheme.colorScheme.primary; val a = MaterialTheme.colorScheme.tertiary
    val inf = rememberInfiniteTransition(label = "carga")
    val giro by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "giro")
    val pulso by inf.animateFloat(0.7f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "pulso")
    Canvas(modifier.size(tam)) {
        val r = size.minDimension / 2
        rotate(giro) { destello(center, r * pulso, listOf(p, a)) }
        for (k in 0 until 3) {
            val ang = Math.toRadians((giro * 1.6 + k * 120).toDouble())
            val o = Offset(center.x + (r * 0.95f * kotlin.math.cos(ang)).toFloat(), center.y + (r * 0.95f * kotlin.math.sin(ang)).toFloat())
            destello(o, r * 0.16f, listOf(a, p), 0.9f, halo = false)
        }
    }
}

/** Tarjeta de cristal; con [alTocar] es tocable (y se hunde al presionarla). */
@Composable
fun TarjetaVidrio(
    modifier: Modifier = Modifier,
    forma: Shape = RoundedCornerShape(24.dp),
    fuerte: Boolean = false,
    alTocar: (() -> Unit)? = null,
    contenido: @Composable ColumnScope.() -> Unit,
) {
    Column((if (alTocar != null) modifier.tocable(alTocar = alTocar) else modifier).vidrio(forma, fuerte), content = contenido)
}

/** Una pantalla encima de las secciones (álbum, papelera, apps…): trae su propio fondo y no deja pasar toques. */
@Composable
fun CapaVidrio(contenido: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().pointerInput(Unit) {}) {
        FondoApp(Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().statusBarsPadding(), content = contenido)
    }
}

/** Título grande de sección con el degradado de la marca y su ✦. */
@Composable
fun EncabezadoVidrio(titulo: String, subtitulo: String? = null, modifier: Modifier = Modifier, acciones: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(titulo, style = MaterialTheme.typography.headlineMedium.copy(brush = degradadoMarca()), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false))
                Destello(Modifier.padding(start = 6.dp, bottom = 14.dp), tam = 14.dp, gira = true)
            }
            if (subtitulo != null) Text(subtitulo, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(verticalAlignment = Alignment.CenterVertically, content = acciones)
    }
}

/** Botón redondo de cristal con ícono. */
@Composable
fun BotonVidrio(icono: ImageVector, descripcion: String, modifier: Modifier = Modifier, tam: Dp = 44.dp, color: Color = MaterialTheme.colorScheme.onSurface, alTocar: () -> Unit) {
    Box(modifier.size(tam).tocable(alTocar = alTocar).vidrio(CircleShape), contentAlignment = Alignment.Center) {
        Icon(icono, descripcion, tint = color, modifier = Modifier.size(tam * 0.5f))
    }
}

/** Ficha pequeña para filtros (Todo, Fotos, Videos…). La elegida lleva el degradado de la marca. */
@Composable
fun FichaVidrio(texto: String, elegida: Boolean, icono: ImageVector? = null, alTocar: () -> Unit) {
    val p = MaterialTheme.colorScheme.primary; val a = MaterialTheme.colorScheme.tertiary
    val k by animateFloatAsState(if (elegida) 1f else 0f, label = "ficha")
    val v = LocalVidrio.current
    Row(Modifier.tocable(alTocar = alTocar).clip(RoundedCornerShape(50)).background(v.relleno)
        .background(Brush.linearGradient(listOf(p.copy(alpha = 0.55f * k), a.copy(alpha = 0.45f * k))))
        .border(1.dp, if (elegida) Brush.linearGradient(listOf(Color.White.copy(alpha = 0.6f), p.copy(alpha = 0.4f))) else v.borde, RoundedCornerShape(50))
        .padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        val col = if (elegida) (if (v.oscuro) Color.White else Color(0xFF2A1238)) else MaterialTheme.colorScheme.onSurfaceVariant
        if (icono != null) Icon(icono, null, Modifier.padding(end = 6.dp).size(16.dp), tint = col)
        Text(texto, style = MaterialTheme.typography.labelLarge, fontWeight = if (elegida) FontWeight.ExtraBold else FontWeight.SemiBold, color = col)
    }
}

/**
 * Barra inferior flotante de cristal con el botón de Remi en el centro.
 * Las secciones se reparten a los dos lados del botón.
 */
@Composable
fun BarraFlotante(secciones: List<Seccion>, actual: Seccion, modifier: Modifier = Modifier, alRemi: () -> Unit, alElegir: (Seccion) -> Unit) {
    val p = MaterialTheme.colorScheme.primary; val a = MaterialTheme.colorScheme.tertiary
    val mitad = (secciones.size + 1) / 2
    Box(modifier.navigationBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp).fillMaxWidth().height(76.dp)) {
        Row(Modifier.align(Alignment.BottomCenter)
            .shadow(18.dp, RoundedCornerShape(30.dp), ambientColor = p.copy(alpha = 0.45f), spotColor = a.copy(alpha = 0.45f))
            .vidrio(RoundedCornerShape(30.dp), fuerte = true)
            .background(if (LocalVidrio.current.oscuro) Color(0xCC15122A) else Color(0xB3FFFFFF))
            .fillMaxWidth().height(58.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            secciones.take(mitad).forEach { s -> ItemBarra(s, s == actual) { alElegir(s) } }
            Box(Modifier.width(68.dp))
            secciones.drop(mitad).forEach { s -> ItemBarra(s, s == actual) { alElegir(s) } }
        }
        BotonRemi(Modifier.align(Alignment.TopCenter), alTocar = alRemi)
    }
}

@Composable
private fun RowScope.ItemBarra(s: Seccion, sel: Boolean, alTocar: () -> Unit) {
    val p = MaterialTheme.colorScheme.primary; val a = MaterialTheme.colorScheme.tertiary
    val k by animateFloatAsState(if (sel) 1f else 0f, spring(dampingRatio = 0.6f), label = "sel")
    Column(Modifier.weight(1f).tocable(alTocar = alTocar).padding(vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.graphicsLayer { val e = 0.92f + 0.08f * k; scaleX = e; scaleY = e }.clip(RoundedCornerShape(50))
            .background(Brush.linearGradient(listOf(p.copy(alpha = 0.34f * k), a.copy(alpha = 0.28f * k))))
            .padding(horizontal = 14.dp, vertical = 2.dp)) {
            Icon(s.icono, s.titulo, tint = if (sel) p else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(21.dp))
        }
        Text(s.titulo, fontSize = 10.sp, fontWeight = if (sel) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (sel) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, modifier = Modifier.padding(top = 2.dp))
    }
}

/** Botón redondo con la cara de Remi, un aro de degradado que gira y destellos alrededor. */
@Composable
fun BotonRemi(modifier: Modifier = Modifier, alMantener: (() -> Unit)? = null, alTocar: () -> Unit) {
    val p = MaterialTheme.colorScheme.primary; val a = MaterialTheme.colorScheme.tertiary
    val inf = rememberInfiniteTransition(label = "remi")
    val giro by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "giro")
    val pulso by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "pulso")
    Box(modifier.size(64.dp).tocable(alMantener = alMantener, alTocar = alTocar), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2
            drawCircle(Brush.radialGradient(listOf(p.copy(alpha = 0.45f + 0.2f * pulso), Color.Transparent), center, r * 1.05f), r * 1.05f)
            rotate(giro) {
                drawCircle(Brush.sweepGradient(listOf(p, a, Color.White, p)), r * 0.86f)
                destello(Offset(center.x + r * 0.82f, center.y), r * (0.13f + 0.05f * pulso), listOf(Color.White, a), halo = false)
            }
        }
        Image(painterResource(R.drawable.remi_boton), "Remi", Modifier.size(49.dp).clip(CircleShape), contentScale = ContentScale.Crop)
    }
}

/**
 * Modo limpio: solo el botón de Remi flotando sobre el fondo, un poco más grande y con una pista
 * que se desvanece. Tocar abre la galería; mantener abre los atajos.
 */
@Composable
fun RemiSolo(modifier: Modifier = Modifier, alMantener: () -> Unit, alTocar: () -> Unit) {
    var pista by remember { mutableStateOf(true) }
    androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(4500); pista = false }
    val alfaPista by animateFloatAsState(if (pista) 1f else 0f, tween(700), label = "pista")
    val inf = rememberInfiniteTransition(label = "flota")
    val flota by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(2200), RepeatMode.Reverse), label = "y")
    Column(modifier.navigationBarsPadding().padding(bottom = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Toca a Remi ✦", color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.graphicsLayer { alpha = alfaPista }.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.35f))
                .padding(horizontal = 14.dp, vertical = 6.dp))
        BotonRemi(Modifier.padding(top = 8.dp).graphicsLayer { translationY = -8f * flota; scaleX = 1.22f; scaleY = 1.22f }, alMantener = alMantener, alTocar = alTocar)
    }
}

/** Menú desplegable de cristal (en lugar del menú gris de Android). */
@Composable
fun MenuVidrio(abierto: Boolean, alCerrar: () -> Unit, contenido: @Composable ColumnScope.() -> Unit) {
    val v = LocalVidrio.current
    androidx.compose.material3.DropdownMenu(abierto, alCerrar, shape = RoundedCornerShape(22.dp),
        containerColor = if (v.oscuro) Color(0xF21C1733) else Color(0xF7FFF8FC),
        border = androidx.compose.foundation.BorderStroke(1.dp, v.borde), shadowElevation = 12.dp, content = contenido)
}
