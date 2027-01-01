package io.github.invisibleting.denia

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

/** Panel de cristal: relleno translúcido, borde con brillo arriba a la izquierda. */
@Composable
fun Modifier.vidrio(forma: Shape = RoundedCornerShape(24.dp), fuerte: Boolean = false): Modifier {
    val v = LocalVidrio.current
    return this.clip(forma).background(if (fuerte) v.rellenoFuerte else v.relleno).border(1.dp, v.borde, forma)
}

/** Tarjeta de cristal; con [alTocar] es tocable. */
@Composable
fun TarjetaVidrio(
    modifier: Modifier = Modifier,
    forma: Shape = RoundedCornerShape(24.dp),
    fuerte: Boolean = false,
    alTocar: (() -> Unit)? = null,
    contenido: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.vidrio(forma, fuerte).then(if (alTocar != null) Modifier.clickable(onClick = alTocar) else Modifier), content = contenido)
}

/** Una pantalla encima de las secciones (álbum, papelera, apps…): trae su propio fondo y no deja pasar toques. */
@Composable
fun CapaVidrio(contenido: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().pointerInput(Unit) {}) {
        FondoApp(Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().statusBarsPadding(), content = contenido)
    }
}

/** Título grande de sección, sin barra: al estilo de las apps modernas. */
@Composable
fun EncabezadoVidrio(titulo: String, subtitulo: String? = null, modifier: Modifier = Modifier, acciones: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitulo != null) Text(subtitulo, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(verticalAlignment = Alignment.CenterVertically, content = acciones)
    }
}

/** Botón redondo de cristal con ícono. */
@Composable
fun BotonVidrio(icono: ImageVector, descripcion: String, modifier: Modifier = Modifier, tam: Dp = 44.dp, color: Color = MaterialTheme.colorScheme.onSurface, alTocar: () -> Unit) {
    Box(modifier.size(tam).vidrio(CircleShape).clickable(onClick = alTocar), contentAlignment = Alignment.Center) {
        Icon(icono, descripcion, tint = color, modifier = Modifier.size(tam * 0.5f))
    }
}

/** Ficha pequeña para filtros (Todo, Fotos, Videos…). */
@Composable
fun FichaVidrio(texto: String, elegida: Boolean, icono: ImageVector? = null, alTocar: () -> Unit) {
    val p = MaterialTheme.colorScheme.primary
    val fondo by animateColorAsState(if (elegida) p.copy(alpha = 0.32f) else LocalVidrio.current.relleno, label = "ficha")
    Row(Modifier.clip(RoundedCornerShape(50)).background(fondo)
        .border(1.dp, if (elegida) Brush.linearGradient(listOf(p.copy(alpha = 0.9f), p.copy(alpha = 0.3f))) else LocalVidrio.current.borde, RoundedCornerShape(50))
        .clickable(onClick = alTocar).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icono != null) Icon(icono, null, Modifier.padding(end = 6.dp).size(16.dp), tint = if (elegida) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
        Text(texto, style = MaterialTheme.typography.labelLarge, fontWeight = if (elegida) FontWeight.SemiBold else FontWeight.Medium,
            color = if (elegida) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Barra inferior flotante de cristal. */
@Composable
fun BarraFlotante(secciones: List<Seccion>, actual: Seccion, modifier: Modifier = Modifier, alElegir: (Seccion) -> Unit) {
    val p = MaterialTheme.colorScheme.primary
    Row(modifier.navigationBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp)
        .shadow(18.dp, RoundedCornerShape(30.dp), ambientColor = p.copy(alpha = 0.4f), spotColor = p.copy(alpha = 0.4f))
        .vidrio(RoundedCornerShape(30.dp), fuerte = true)
        .background(if (LocalVidrio.current.oscuro) Color(0xCC15122A) else Color(0xB3FFFFFF))
        .fillMaxWidth().height(66.dp).padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        secciones.forEach { s ->
            val sel = s == actual
            val escala by animateFloatAsState(if (sel) 1f else 0.92f, label = "esc")
            val fondo by animateColorAsState(if (sel) p.copy(alpha = 0.26f) else Color.Transparent, label = "fondo")
            Column(Modifier.weight(1f).clip(RoundedCornerShape(22.dp))
                .clickable(remember { MutableInteractionSource() }, null) { alElegir(s) }
                .padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.graphicsLayer { scaleX = escala; scaleY = escala }.clip(RoundedCornerShape(50)).background(fondo)
                    .padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Icon(s.icono, s.titulo, tint = if (sel) p else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                }
                Text(s.titulo, fontSize = 11.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (sel) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}
