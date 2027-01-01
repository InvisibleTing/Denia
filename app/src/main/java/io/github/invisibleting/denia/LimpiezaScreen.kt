package io.github.invisibleting.denia

import android.content.Context
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.rounded.Folder
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Estado de la limpieza: vive fuera de la pantalla para que no se pierda al cambiar de pestaña. */
object Limpieza {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var trabajo: Job? = null
    var criterios by mutableStateOf(setOf(Criterio.Identicos, Criterio.Nombre, Criterio.Parecidas))
    var grupos by mutableStateOf<List<Grupo>?>(null)
    var seleccion by mutableStateOf(setOf<Long>())
    var progreso by mutableStateOf<Progreso?>(null)
    var error by mutableStateOf<String?>(null)
    /** Carpetas (álbumes) donde buscar; vacío = todas. */
    var carpetas by mutableStateOf(setOf<Long>())
    /** 0 = por grupos, 1 = por carpeta. */
    var vista by mutableStateOf(0)
    /** En la vista por grupos: solo los que tienen copias en esta carpeta. */
    var soloCarpeta by mutableStateOf<Long?>(null)

    val buscando get() = progreso != null

    fun buscar(ctx: Context) {
        trabajo?.cancel()
        val app = ctx.applicationContext
        error = null
        progreso = Progreso("Preparando…", 0, 1)
        trabajo = scope.launch {
            try {
                if (Galeria.medios.value.isEmpty()) Galeria.cargar(app)
                val fuente = Galeria.medios.value.let { l -> if (carpetas.isEmpty()) l else l.filter { it.carpetaId in carpetas } }
                val r = Repetidos.buscar(app, fuente, criterios, Prefs.parecido) { p -> progreso = p }
                soloCarpeta = null
                grupos = r
                seleccion = r.flatMap { it.sugeridos }.toSet()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: e.javaClass.simpleName
            } finally {
                progreso = null
            }
        }
    }

    fun cancelar() { trabajo?.cancel(); progreso = null }

    /** Quita de los resultados lo que ya no existe (borrado) y los grupos que quedaron con uno solo. */
    fun depurar(vivos: Set<Long>) {
        val g = grupos ?: return
        val nuevos = g.mapNotNull { gr ->
            val quedan = gr.medios.filter { it.id in vivos }
            if (quedan.size < 2) null
            else gr.copy(medios = quedan, conservar = if (quedan.any { it.id == gr.conservar }) gr.conservar else quedan.first().id)
        }
        if (nuevos != g) grupos = nuevos
        if (seleccion.any { it !in vivos }) seleccion = seleccion.filter { it in vivos }.toSet()
    }
}

private fun Criterio.icono(): ImageVector = when (this) {
    Criterio.Identicos -> Icons.Rounded.ContentCopy
    Criterio.Nombre -> Icons.Rounded.TextFields
    Criterio.Parecidas -> Icons.Rounded.AutoAwesome
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaLimpieza(abrirVisor: (List<Medio>, Int) -> Unit, abrirPapelera: () -> Unit, abrirAnalizador: () -> Unit) {
    val ctx = LocalContext.current
    val acciones = rememberAcciones()
    val todos by Galeria.medios.collectAsState()
    val vivos = remember(todos) { todos.mapTo(HashSet()) { it.id } }
    androidx.compose.runtime.LaunchedEffect(vivos) { Limpieza.depurar(vivos) }
    var ver by remember { mutableStateOf<Criterio?>(null) }
    val grupos = Limpieza.grupos
    val solo = Limpieza.soloCarpeta
    val visibles = remember(grupos, ver, solo) {
        grupos?.filter { (ver == null || it.criterio == ver) && (solo == null || it.medios.any { m -> m.carpetaId == solo && m.id != it.conservar }) }.orEmpty()
    }
    var confirmarTodo by remember { mutableStateOf(false) }
    val sugeridosTodos = remember(grupos) { grupos.orEmpty().flatMap { g -> g.medios.filter { it.id != g.conservar } } }
    val porId = remember(grupos) { grupos.orEmpty().flatMap { it.medios }.associateBy { it.id } }
    val elegidos = Limpieza.seleccion.mapNotNull { porId[it] }
    val total = elegidos.sumOf { it.tamano }

    Column(Modifier.fillMaxSize()) {
        EncabezadoVidrio("Limpieza", "${todos.size} archivos · ${tamanoLegible(todos.sumOf { it.tamano })}") {
            if (grupos != null && !Limpieza.buscando) BotonVidrio(Icons.Rounded.Refresh, "Buscar de nuevo") { Limpieza.buscar(ctx) }
        }
        Box(Modifier.weight(1f)) {
            LazyColumn(contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = if (elegidos.isNotEmpty()) 220.dp else 120.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { TarjetaBusqueda(ctx) }
                item {
                    Card(Modifier.fillMaxWidth().clip(CardDefaults.shape).clickable(onClick = abrirAnalizador)) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.PieChart, null, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                                Text("Espacio y basura", fontWeight = FontWeight.SemiBold)
                                Text("Qué ocupa tu almacenamiento, archivos grandes, APK ya instalados, temporales y carpetas vacías",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
                        }
                    }
                }
                if (Build.VERSION.SDK_INT >= 30) item {
                    Card(Modifier.fillMaxWidth().clip(CardDefaults.shape).clickable(onClick = abrirPapelera)) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.RestoreFromTrash, null, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                                Text("Papelera", fontWeight = FontWeight.SemiBold)
                                Text("Recupera o vacía lo eliminado (Android lo borra solo a los 30 días)",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
                        }
                    }
                }
                Limpieza.error?.let { e -> item { Text("Algo falló: $e", color = MaterialTheme.colorScheme.error) } }
                if (grupos != null && !Limpieza.buscando) {
                    item { Resumen(grupos, ver) { ver = it } }
                    if (grupos.isNotEmpty()) item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FichaVidrio("Por grupos", Limpieza.vista == 0) { Limpieza.vista = 0 }
                                FichaVidrio("Por carpeta", Limpieza.vista == 1) { Limpieza.vista = 1; Limpieza.soloCarpeta = null }
                            }
                            Button(onClick = { confirmarTodo = true }, enabled = Operaciones.actual == null, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Rounded.DeleteSweep, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                                Text("Eliminar todas las copias sugeridas · ${sugeridosTodos.size} · ${tamanoLegible(sugeridosTodos.sumOf { it.tamano })}")
                            }
                            solo?.let { c ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Solo copias en «${todos.firstOrNull { it.carpetaId == c }?.carpeta ?: "carpeta"}»", Modifier.weight(1f),
                                        style = MaterialTheme.typography.labelLarge)
                                    TextButton(onClick = { Limpieza.soloCarpeta = null }) { Text("Ver todo") }
                                }
                            }
                        }
                    }
                    if (Limpieza.vista == 1) {
                        val porCarpeta = sugeridosTodos.groupBy { it.carpetaId }.entries.sortedByDescending { e -> e.value.sumOf { it.tamano } }
                        items(porCarpeta.size, key = { "carpeta:" + porCarpeta[it].key }) { i ->
                            val (id, lista) = porCarpeta[i]
                            TarjetaCarpetaRepetidos(lista.first().carpeta.ifBlank { "Sin carpeta" }, lista,
                                alLimpiar = { acciones.eliminar(lista) { ok -> if (ok) acciones.aviso("Listo: ${tamanoLegible(lista.sumOf { it.tamano })} liberados") } },
                                alRevisar = { Limpieza.soloCarpeta = id; Limpieza.vista = 0 })
                        }
                    }
                    if (Limpieza.vista == 0 && visibles.isEmpty()) item {
                        Text(if (grupos.isEmpty()) "¡Todo limpio! No hay repetidos." else "Nada en este filtro.",
                            Modifier.fillMaxWidth().padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (Limpieza.vista == 0) items(visibles, key = { g -> g.criterio.name + g.conservar }) { g ->
                        TarjetaGrupo(g, Limpieza.seleccion,
                            alTocar = { m -> Limpieza.seleccion = if (m.id in Limpieza.seleccion) Limpieza.seleccion - m.id else Limpieza.seleccion + m.id },
                            alVer = { i -> abrirVisor(g.medios, i) },
                            alConservarTodo = { Limpieza.seleccion = Limpieza.seleccion - g.medios.map { it.id }.toSet() },
                            alSugerir = { Limpieza.seleccion = Limpieza.seleccion - g.medios.map { it.id }.toSet() + g.sugeridos })
                    }
                }
            }
            // Barra de acción
            androidx.compose.animation.AnimatedVisibility(visible = elegidos.isNotEmpty() && !Limpieza.buscando, modifier = Modifier.align(Alignment.BottomCenter)) {
                Surface(Modifier.navigationBarsPadding().fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 90.dp), shape = RoundedCornerShape(24.dp),
                    tonalElevation = 6.dp, shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${elegidos.size} para eliminar", fontWeight = FontWeight.SemiBold)
                            Text("Liberas ${tamanoLegible(total)}" + if (Prefs.usarPapelera && Build.VERSION.SDK_INT >= 30) " · van a la papelera" else "",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { Limpieza.seleccion = emptySet() }) { Text("Ninguno") }
                        Button(onClick = { acciones.eliminar(elegidos) { ok -> if (ok) acciones.aviso("Listo: ${tamanoLegible(total)} liberados") } }) {
                            Icon(Icons.Rounded.DeleteSweep, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Eliminar")
                        }
                    }
                }
            }
        }
    }
    if (confirmarTodo) AlertDialog(onDismissRequest = { confirmarTodo = false },
        title = { Text("¿Eliminar todas las copias sugeridas?") },
        text = { Text("${sugeridosTodos.size} archivos (${tamanoLegible(sugeridosTodos.sumOf { it.tamano })}). De cada grupo se conserva el mejor." +
            if (Prefs.usarPapelera && Build.VERSION.SDK_INT >= 30) " Irán a la papelera." else " Se borran para siempre.") },
        confirmButton = { TextButton(onClick = { confirmarTodo = false
            acciones.eliminar(sugeridosTodos) { ok -> if (ok) acciones.aviso("Listo: ${tamanoLegible(sugeridosTodos.sumOf { it.tamano })} liberados") } }) { Text("Eliminar") } },
        dismissButton = { TextButton(onClick = { confirmarTodo = false }) { Text("Cancelar") } })
}

/** Tarjeta de la vista «por carpeta»: cuántas copias hay en esa carpeta y un botón para limpiarla entera. */
@Composable
private fun TarjetaCarpetaRepetidos(nombre: String, lista: List<Medio>, alLimpiar: () -> Unit, alRevisar: () -> Unit) {
    Column(Modifier.fillMaxWidth().vidrio().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Folder, null, tint = TipoArchivo.Carpeta.color)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(nombre, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${lista.size} copias · ${tamanoLegible(lista.sumOf { it.tamano })}", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        LazyRow(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(lista.take(12), key = { it.id }) { m ->
                AsyncImage(Miniatura(m), null, Modifier.size(62.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = alRevisar, modifier = Modifier.weight(1f)) { Text("Revisar") }
            Button(onClick = alLimpiar, enabled = Operaciones.actual == null, modifier = Modifier.weight(1f)) { Text("Limpiar carpeta") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TarjetaBusqueda(ctx: Context) {
    var parecido by remember { mutableIntStateOf(Prefs.parecido) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(18.dp)) {
            Text("Buscar repetidos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Elige cómo comparar. Siempre se conserva el mejor de cada grupo y tú decides qué se borra.",
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
            Criterio.entries.forEach { c ->
                val activo = c in Limpieza.criterios
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = !Limpieza.buscando) { Limpieza.criterios = if (activo) Limpieza.criterios - c else Limpieza.criterios + c }
                    .padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(activo, null, enabled = !Limpieza.buscando)
                    Icon(c.icono(), null, Modifier.padding(horizontal = 6.dp).size(20.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.titulo, fontWeight = FontWeight.SemiBold)
                        Text(c.detalle, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (Criterio.Parecidas in Limpieza.criterios) {
                Text("Qué tan parecidas", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("Casi iguales", "Normal", "Flexible").forEachIndexed { i, n ->
                        SegmentedButton(selected = parecido == i, onClick = { parecido = i; Prefs.parecido = i },
                            shape = SegmentedButtonDefaults.itemShape(i, 3), enabled = !Limpieza.buscando) { Text(n) }
                    }
                }
            }
            Text("Dónde buscar", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
            var elegirCarpetas by remember { mutableStateOf(false) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FichaVidrio("Todas las carpetas", Limpieza.carpetas.isEmpty()) { if (!Limpieza.buscando) Limpieza.carpetas = emptySet() }
                FichaVidrio(if (Limpieza.carpetas.isEmpty()) "Elegir carpetas" else "${Limpieza.carpetas.size} carpetas", Limpieza.carpetas.isNotEmpty(),
                    Icons.Rounded.Folder) { if (!Limpieza.buscando) elegirCarpetas = true }
            }
            if (elegirCarpetas) DialogoCarpetas { elegirCarpetas = false }
            Spacer(Modifier.height(14.dp))
            val p = Limpieza.progreso
            if (p != null) {
                Text(p.fase, style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(progress = { if (p.total > 0) p.hecho.toFloat() / p.total else 0f },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${p.hecho} de ${p.total}", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                    OutlinedButton(onClick = { Limpieza.cancelar() }) { Text("Cancelar") }
                }
            } else Button(onClick = { Limpieza.buscar(ctx) }, enabled = Limpieza.criterios.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Search, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Buscar")
            }
        }
    }
}

@Composable
private fun Resumen(grupos: List<Grupo>, ver: Criterio?, alVer: (Criterio?) -> Unit) {
    val liberable = grupos.sumOf { it.liberable }
    Column {
        Text(if (grupos.isEmpty()) "Sin repetidos" else "${grupos.size} grupos · hasta ${tamanoLegible(liberable)} por liberar",
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
        if (grupos.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(ver == null, { alVer(null) }, label = { Text("Todos (${grupos.size})") })
            Criterio.entries.forEach { c ->
                val n = grupos.count { it.criterio == c }
                if (n > 0) FilterChip(ver == c, { alVer(c) }, label = { Text("${c.titulo} ($n)") },
                    leadingIcon = { Icon(c.icono(), null, Modifier.size(16.dp)) })
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TarjetaGrupo(
    g: Grupo, seleccion: Set<Long>, alTocar: (Medio) -> Unit, alVer: (Int) -> Unit,
    alConservarTodo: () -> Unit, alSugerir: () -> Unit,
) {
    val marcados = g.medios.count { it.id in seleccion }
    Column(Modifier.vidrio()) {
        Column(Modifier.padding(vertical = 12.dp)) {
            Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(g.criterio.icono(), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text("${g.criterio.titulo} · ${g.medios.size}", fontWeight = FontWeight.SemiBold)
                    Text("Se puede liberar ${tamanoLegible(g.liberable)}", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (marcados > 0) TextButton(onClick = alConservarTodo) { Text("Conservar todo") }
                else TextButton(onClick = alSugerir) { Text("Sugerir") }
            }
            LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 8.dp)) {
                items(g.medios.size, key = { g.medios[it].id }) { i ->
                    val m = g.medios[i]
                    val borrar = m.id in seleccion
                    Column(Modifier.width(118.dp)) {
                        Box(Modifier.size(118.dp).clip(RoundedCornerShape(16.dp))
                            .border(3.dp, if (borrar) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                            .combinedClickable(onClick = { alTocar(m) }, onLongClick = { alVer(i) })) {
                            AsyncImage(Miniatura(m), m.nombre, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            if (borrar) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
                            Text(if (borrar) "Borrar" else "Conservar", color = Color.White, style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.align(Alignment.TopStart).padding(6.dp).clip(RoundedCornerShape(50))
                                    .background(if (borrar) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                                    .padding(horizontal = 8.dp, vertical = 2.dp))
                            if (!borrar) Icon(Icons.Rounded.CheckCircle, null, tint = Color.White,
                                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).size(20.dp).clip(CircleShape))
                            if (m.esVideo) EtiquetaVideo(m, Modifier.align(Alignment.BottomStart).padding(5.dp))
                        }
                        Text(m.nombre, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp))
                        Text(m.carpeta.ifBlank { "—" }, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(buildString {
                            append(tamanoLegible(m.tamano))
                            if (m.ancho > 0) append(" · ${m.ancho}×${m.alto}")
                        }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
            }
            Text("Toca para cambiar · mantén para verla en grande", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 14.dp, top = 8.dp))
        }
    }
}


/** Elegir en qué álbumes buscar repetidos (WhatsApp, Descargas…). */
@Composable
private fun DialogoCarpetas(alCerrar: () -> Unit) {
    val todos by Galeria.medios.collectAsState()
    val albumes = remember(todos) { Galeria.albumes(todos, 2) }
    var elegidas by remember { mutableStateOf(Limpieza.carpetas) }
    AlertDialog(onDismissRequest = alCerrar, title = { Text("Buscar en…") },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(albumes, key = { it.id }) { a ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                        elegidas = if (a.id in elegidas) elegidas - a.id else elegidas + a.id
                    }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(a.id in elegidas, null)
                        AsyncImage(Miniatura(a.portada), null, Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)
                        Column(Modifier.padding(start = 10.dp)) {
                            Text(a.nombre, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${a.cantidad} · ${tamanoLegible(a.tamano)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { Limpieza.carpetas = elegidas; alCerrar() }) { Text(if (elegidas.isEmpty()) "Todas" else "Usar ${elegidas.size}") } },
        dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar") } })
}
