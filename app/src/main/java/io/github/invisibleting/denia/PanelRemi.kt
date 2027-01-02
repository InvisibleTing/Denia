package io.github.invisibleting.denia

import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.Normalizer

/** Atajos del botón de Remi. */
enum class Atajo(val titulo: String, val icono: ImageVector, val color: Long) {
    Buscar("Buscar", Icons.Rounded.Search, 0xFFE86FB5),
    Camara("Cámara", Icons.Rounded.PhotoCamera, 0xFF9B6BE8),
    Limpiar("Limpiar", Icons.Rounded.CleaningServices, 0xFF4FC3C7),
    Papelera("Papelera", Icons.Rounded.Delete, 0xFFF08A6C),
    Fondo("Fondo", Icons.Rounded.Wallpaper, 0xFFB57BEA),
    VerFondo("Solo fondo", Icons.Rounded.Landscape, 0xFFF4A9D6),
    DiaNoche("Día / Noche", Icons.Rounded.Brightness4, 0xFFF0B84B),
    Espacio("Espacio", Icons.Rounded.PieChart, 0xFF6C9BF0),
    Apps("Apps", Icons.Rounded.Apps, 0xFF6FCF97),
    Ajustes("Ajustes", Icons.Rounded.Settings, 0xFF8E8AA8),
}

/** Panel que sale del botón de Remi: saludo y atajos que entran escalonados. */
@Composable
fun PanelRemi(visible: Boolean, alCerrar: () -> Unit, alElegir: (Atajo) -> Unit) {
    BackHandler(enabled = visible) { alCerrar() }
    AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f))
            .clickable(remember { MutableInteractionSource() }, null) { alCerrar() })
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(visible, enter = slideInVertically(spring(dampingRatio = 0.78f, stiffness = 380f)) { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut()) {
            val p = MaterialTheme.colorScheme.primary; val a = MaterialTheme.colorScheme.tertiary
            Column(Modifier.navigationBarsPadding().padding(12.dp).fillMaxWidth()
                .vidrio(RoundedCornerShape(34.dp), fuerte = true)
                .background(if (LocalVidrio.current.oscuro) Color(0xE6151129) else Color(0xEBFFFFFF))
                .clickable(remember { MutableInteractionSource() }, null) { }
                .padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(64.dp).clip(CircleShape).background(Brush.sweepGradient(listOf(p, a, Color.White, p))).padding(3.dp)) {
                        Image(painterResource(R.drawable.remi_boton), null, Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                    }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("¡Hola!", style = MaterialTheme.typography.headlineSmall.copy(brush = degradadoMarca(), fontWeight = FontWeight.Black))
                            Destello(Modifier.padding(start = 6.dp), tam = 16.dp, gira = true)
                        }
                        Text("¿Qué hacemos hoy?", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    BotonVidrio(Icons.Rounded.Close, "Cerrar") { alCerrar() }
                }
                Spacer(Modifier.height(16.dp))
                Atajo.entries.chunked(3).forEachIndexed { fila, grupo ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        grupo.forEachIndexed { col, at -> BotonAtajo(at, fila * 3 + col, Modifier.weight(1f)) { alElegir(at) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun BotonAtajo(at: Atajo, orden: Int, modifier: Modifier, alTocar: () -> Unit) {
    val entrada = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(40L * orden); entrada.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 420f)) }
    val c = Color(at.color)
    Column(modifier.graphicsLayer { val e = entrada.value; alpha = e.coerceIn(0f, 1f); scaleX = 0.6f + 0.4f * e; scaleY = 0.6f + 0.4f * e }
        .tocable(alTocar = alTocar).vidrio(RoundedCornerShape(24.dp)).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(c, c.copy(red = (c.red * 0.75f), blue = (c.blue * 0.9f + 0.1f))))),
            contentAlignment = Alignment.Center) {
            Icon(at.icono, null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Text(at.titulo, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp), maxLines = 1)
    }
}

fun abrirCamara(ctx: Context) {
    try { ctx.startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    catch (_: Exception) { Toast.makeText(ctx, "No hay app de cámara", Toast.LENGTH_SHORT).show() }
}

/** Cambiar el fondo sin ir a Ajustes. */
@Composable
fun DialogoFondo(alCerrar: () -> Unit) {
    AlertDialog(onDismissRequest = alCerrar,
        title = { Row(verticalAlignment = Alignment.CenterVertically) { Text("Fondo"); Destello(Modifier.padding(start = 6.dp), tam = 14.dp) } },
        text = { SelectorFondo() },
        confirmButton = { TextButton(onClick = alCerrar) { Text("Listo") } },
        containerColor = if (LocalVidrio.current.oscuro) Color(0xFF1C1733) else Color(0xFFFFFBFE))
}

private fun sinAcentos(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()

/** Búsqueda en toda la galería por nombre de archivo o carpeta. */
@Composable
fun PantallaBuscar(alVolver: () -> Unit, abrirVisor: (List<Medio>, Int) -> Unit) {
    val todos by Galeria.medios.collectAsState()
    var texto by rememberSaveable { mutableStateOf("") }
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { try { foco.requestFocus() } catch (_: Exception) {} }
    val carpetas = remember(todos) { todos.groupingBy { it.carpeta }.eachCount().entries.sortedByDescending { it.value }.take(10).map { it.key } }
    val q = sinAcentos(texto.trim())
    val resultado = remember(todos, q) {
        if (q.isEmpty()) emptyList()
        else {
            val partes = q.split(' ').filter { it.isNotBlank() }
            todos.filter { m -> val h = sinAcentos(m.nombre + " " + m.carpeta); partes.all { it in h } }
        }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            BotonVidrio(Icons.AutoMirrored.Rounded.ArrowBack, "Volver") { alVolver() }
            Row(Modifier.weight(1f).padding(start = 10.dp).vidrio(RoundedCornerShape(50), fuerte = true).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Box(Modifier.weight(1f).padding(start = 10.dp)) {
                    if (texto.isEmpty()) Text("Busca por nombre o carpeta", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    BasicTextField(texto, { texto = it }, Modifier.fillMaxWidth().focusRequester(foco), singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary))
                }
                if (texto.isNotEmpty()) Icon(Icons.Rounded.Close, "Borrar", Modifier.size(20.dp).clip(CircleShape).clickable { texto = "" })
            }
        }
        if (q.isEmpty()) {
            TituloEstrella("Carpetas", Modifier.padding(start = 12.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                carpetas.forEach { c -> FichaVidrio(c, false) { texto = c } }
            }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Destello(tam = 40.dp, gira = true)
                    Text("Escribe para buscar entre ${todos.size} fotos y videos", color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp, modifier = Modifier.padding(top = 12.dp))
                }
            }
        } else if (resultado.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Nada con «$texto»", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            TituloEstrella("Resultados", Modifier.padding(start = 12.dp), "${resultado.size}")
            CuadriculaMedios(resultado, 4, emptySet(), alTocar = { abrirVisor(resultado, it) }, alMantener = { abrirVisor(resultado, it) },
                alSeleccionarGrupo = {}, agrupar = false, relleno = PaddingValues(start = 4.dp, end = 4.dp, bottom = 40.dp))
        }
    }
}
