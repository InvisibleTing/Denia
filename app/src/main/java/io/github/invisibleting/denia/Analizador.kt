package io.github.invisibleting.denia

import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

enum class TipoBasura(val titulo: String, val detalle: String) {
    Apks("APK ya instalados", "Instaladores de apps que ya tienes en la misma versión o una más nueva."),
    Miniaturas("Miniaturas guardadas", "Carpetas .thumbnails: Android las vuelve a crear si hacen falta."),
    Temporales("Temporales y registros", "Archivos .tmp, .temp y .log que dejan las apps."),
    Vacias("Carpetas vacías", "Carpetas sin nada adentro."),
}

class ResultadoAnalisis(
    val porCarpeta: Map<String, Long>,
    val porTipo: Map<TipoArchivo, Long>,
    val grandes: List<File>,
    val basura: Map<TipoBasura, List<File>>,
    val raices: List<Almacen>,
    val archivos: Int,
)

/** Analiza qué ocupa espacio y busca basura. Vive fuera de la pantalla para no perder el resultado. */
object Analisis {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var trabajo: Job? = null
    var resultado by mutableStateOf<ResultadoAnalisis?>(null)
    var avance by mutableStateOf<Int?>(null)

    private val TEMPORALES = setOf("tmp", "temp", "log")
    // Carpetas estándar que no se proponen borrar aunque estén vacías.
    private val ESTANDAR = setOf("DCIM", "Download", "Pictures", "Movies", "Music", "Documents", "Alarms", "Notifications", "Podcasts",
        "Ringtones", "Audiobooks", "Recordings", "Android", "data", "obb", "media")

    fun analizar(ctx: Context) {
        trabajo?.cancel()
        val app = ctx.applicationContext
        avance = 0
        trabajo = scope.launch {
            try { resultado = withContext(Dispatchers.IO) { recorrer(app) } }
            finally { avance = null }
        }
    }

    fun cancelar() { trabajo?.cancel(); avance = null }

    private suspend fun recorrer(ctx: Context): ResultadoAnalisis {
        val raices = Archivos.almacenes(ctx)
        val porCarpeta = HashMap<String, Long>()
        val porTipo = HashMap<TipoArchivo, Long>()
        val grandes = java.util.PriorityQueue<File>(compareBy { it.length() })
        val basura = TipoBasura.entries.associateWith { ArrayList<File>() }
        val apks = ArrayList<File>()
        var cuenta = 0

        suspend fun carpeta(d: File, profundidad: Int): Long {
            coroutineContext.ensureActive()
            if (Archivos.esProtegida(d)) return 0
            val hijos = d.listFiles() ?: return 0
            if (d.name == ".thumbnails") {
                val t = d.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                basura.getValue(TipoBasura.Miniaturas).add(d)
                porCarpeta[d.path] = t; porTipo.merge(TipoArchivo.Imagen, t) { a, b -> a + b }
                return t
            }
            if (hijos.isEmpty() && profundidad > 1 && d.name !in ESTANDAR) basura.getValue(TipoBasura.Vacias).add(d)
            var total = 0L
            for (h in hijos) {
                if (h.isDirectory) total += carpeta(h, profundidad + 1)
                else {
                    val n = h.length(); total += n; cuenta++
                    if (cuenta % 500 == 0) avance = cuenta
                    porTipo.merge(Archivos.tipo(h).let { if (it == TipoArchivo.Carpeta) TipoArchivo.Otro else it }, n) { a, b -> a + b }
                    val ext = h.extension.lowercase()
                    if (ext in TEMPORALES) basura.getValue(TipoBasura.Temporales).add(h)
                    if (ext == "apk") apks += h
                    if (n > 20L * 1024 * 1024) { grandes.add(h); if (grandes.size > 40) grandes.poll() }
                }
            }
            porCarpeta[d.path] = total
            return total
        }
        raices.forEach { carpeta(it.raiz, 0) }

        // APK cuya app ya está instalada en esa versión o una más nueva
        val pm = ctx.packageManager
        for (f in apks) {
            coroutineContext.ensureActive()
            try {
                val info = pm.getPackageArchiveInfo(f.path, 0) ?: continue
                val inst = try { pm.getPackageInfo(info.packageName, 0) } catch (_: Exception) { null } ?: continue
                val vArchivo = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
                val vInst = if (Build.VERSION.SDK_INT >= 28) inst.longVersionCode else @Suppress("DEPRECATION") inst.versionCode.toLong()
                if (vInst >= vArchivo) basura.getValue(TipoBasura.Apks).add(f)
            } catch (_: Exception) { }
        }
        return ResultadoAnalisis(porCarpeta, porTipo, grandes.toList().sortedByDescending { it.length() },
            basura, raices, cuenta)
    }
}

private fun tamano(f: File, r: ResultadoAnalisis) = if (f.isDirectory) r.porCarpeta[f.path] ?: 0L else f.length()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaAnalizador(alVolver: () -> Unit, abrirEnArchivos: (File) -> Unit) {
    val ctx = LocalContext.current
    val r = Analisis.resultado
    var carpeta by remember { mutableStateOf<File?>(null) }
    BackHandler { val c = carpeta; if (c != null && r != null && r.raices.none { it.raiz == c }) carpeta = c.parentFile else if (c != null) carpeta = null else alVolver() }
    val almacenes by produceState(emptyList<Almacen>(), Operaciones.cambios) { value = withContext(Dispatchers.IO) { Archivos.almacenes(ctx) } }
    val cambios = Operaciones.cambios

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            navigationIcon = { IconButton(onClick = alVolver) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver") } },
            title = { Text("Espacio y basura", fontWeight = FontWeight.Bold) },
            actions = { if (r != null && Analisis.avance == null) IconButton(onClick = { Analisis.analizar(ctx) }) { Icon(Icons.Rounded.Refresh, "Analizar de nuevo") } },
        )
        Box(Modifier.weight(1f)) {
            LazyColumn(contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 140.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(almacenes, key = { "alm:" + it.raiz.path }) { a ->
                    Card {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Text(a.nombre, fontWeight = FontWeight.SemiBold)
                            LinearProgressIndicator(progress = { if (a.total > 0) a.usado.toFloat() / a.total else 0f },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).height(10.dp).clip(RoundedCornerShape(50)))
                            Text("${tamanoLegible(a.libre)} libres de ${tamanoLegible(a.total)}", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                if (!Archivos.accesoTotal(ctx)) item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Para analizar todas las carpetas, Remi necesita el acceso a todos los archivos.", style = MaterialTheme.typography.bodyMedium)
                            FilledTonalButton(onClick = { Archivos.pedirAccesoTotal(ctx) }, modifier = Modifier.padding(top = 8.dp)) { Text("Dar acceso") }
                        }
                    }
                }
                item {
                    val av = Analisis.avance
                    if (av != null) Card {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Text("Revisando… $av archivos", style = MaterialTheme.typography.bodyMedium)
                            LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 8.dp))
                            OutlinedButton(onClick = { Analisis.cancelar() }) { Text("Cancelar") }
                        }
                    } else if (r == null) Button(onClick = { Analisis.analizar(ctx) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.CleaningServices, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Analizar el almacenamiento")
                    }
                }
                if (r != null && Analisis.avance == null) {
                    item { PorTipo(r) }
                    item { Text("Basura", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    TipoBasura.entries.forEach { t ->
                        val lista = r.basura.getValue(t).filter { cambios >= 0 && it.exists() }
                        if (lista.isNotEmpty()) item(key = "basura:" + t.name) { TarjetaBasura(t, lista, r) }
                    }
                    if (TipoBasura.entries.all { t -> r.basura.getValue(t).none { it.exists() } }) item {
                        Text("No hay basura que limpiar.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val grandes = r.grandes.filter { cambios >= 0 && it.exists() }
                    if (grandes.isNotEmpty()) item(key = "grandes") { TarjetaGrandes(grandes) }
                    item(key = "carpetas") { TarjetaCarpetas(r, carpeta, { carpeta = it }, abrirEnArchivos) }
                }
            }
            TarjetaProgreso(Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun PorTipo(r: ResultadoAnalisis) {
    val total = r.porTipo.values.sum().coerceAtLeast(1)
    val orden = r.porTipo.entries.filter { it.value > 0 }.sortedByDescending { it.value }
    Card {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("Qué ocupa espacio", fontWeight = FontWeight.SemiBold)
            Text("${r.archivos} archivos · ${tamanoLegible(total)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp).height(16.dp).clip(RoundedCornerShape(50))) {
                orden.forEach { (t, v) -> Box(Modifier.weight((v.toFloat() / total).coerceAtLeast(0.004f)).fillMaxSize().background(t.color)) }
            }
            orden.forEach { (t, v) ->
                Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(t.color))
                    Text(nombreTipo(t), Modifier.weight(1f).padding(start = 10.dp), style = MaterialTheme.typography.bodyMedium)
                    Text("${tamanoLegible(v)} · ${(v * 100 / total)} %", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

private fun nombreTipo(t: TipoArchivo) = when (t) {
    TipoArchivo.Imagen -> "Imágenes"; TipoArchivo.Video -> "Videos"; TipoArchivo.Audio -> "Audio"; TipoArchivo.Texto -> "Texto"
    TipoArchivo.Pdf -> "PDF"; TipoArchivo.Documento -> "Documentos"; TipoArchivo.Apk -> "APK"; TipoArchivo.Comprimido -> "Comprimidos"
    TipoArchivo.Carpeta, TipoArchivo.Otro -> "Otros"
}

@Composable
private fun TarjetaBasura(t: TipoBasura, lista: List<File>, r: ResultadoAnalisis) {
    val ctx = LocalContext.current
    var abierta by remember { mutableStateOf(false) }
    var marcados by remember(lista) { mutableStateOf(lista.map { it.path }.toSet()) }
    val elegidos = lista.filter { it.path in marcados }
    val bytes = elegidos.sumOf { tamano(it, r) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth().clickable { abierta = !abierta }.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${t.titulo} · ${lista.size}", fontWeight = FontWeight.SemiBold)
                    Text(t.detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(if (abierta) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
            }
            if (abierta) lista.take(200).forEach { f ->
                Row(Modifier.fillMaxWidth().clickable { marcados = if (f.path in marcados) marcados - f.path else marcados + f.path }
                    .padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(f.path in marcados, null)
                    Column(Modifier.weight(1f)) {
                        Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                        Text(f.parent ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(tamanoLegible(tamano(f, r)), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(end = 8.dp))
                }
            }
            Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${elegidos.size} elegidos · ${tamanoLegible(bytes)}", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                Button(onClick = { Operaciones.borrar(ctx, elegidos) }, enabled = elegidos.isNotEmpty() && Operaciones.actual == null) { Text("Limpiar") }
            }
        }
    }
}

@Composable
private fun TarjetaGrandes(lista: List<File>) {
    val ctx = LocalContext.current
    var marcados by remember(lista) { mutableStateOf(setOf<String>()) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            Text("Archivos grandes", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp))
            Text("Los más pesados del teléfono (más de 20 MB). Revisa antes de borrar.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            lista.forEach { f ->
                Row(Modifier.fillMaxWidth().clickable { marcados = if (f.path in marcados) marcados - f.path else marcados + f.path }
                    .padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(f.path in marcados, null)
                    IconoArchivo(f, Modifier.size(36.dp))
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                        Text(f.parent ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(tamanoLegible(f.length()), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(end = 8.dp))
                }
            }
            if (marcados.isNotEmpty()) Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                val e = lista.filter { it.path in marcados }
                Text("${e.size} elegidos · ${tamanoLegible(e.sumOf { it.length() })}", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                Button(onClick = { Operaciones.borrar(ctx, e) }, enabled = Operaciones.actual == null) { Text("Eliminar") }
            }
        }
    }
}

/** Recorrido por carpetas, de la más pesada a la más liviana, con barras. */
@Composable
private fun TarjetaCarpetas(r: ResultadoAnalisis, actual: File?, alEntrar: (File?) -> Unit, abrirEnArchivos: (File) -> Unit) {
    val hijos = remember(r, actual, Operaciones.cambios) {
        val base = if (actual == null) r.raices.map { it.raiz } else actual.listFiles()?.filter { it.isDirectory }.orEmpty()
        base.map { it to (r.porCarpeta[it.path] ?: 0L) }.filter { it.second > 0 }.sortedByDescending { it.second }.take(60)
    }
    val maximo = hijos.firstOrNull()?.second?.coerceAtLeast(1) ?: 1
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (actual != null) IconButton(onClick = { alEntrar(if (r.raices.any { it.raiz == actual }) null else actual.parentFile) }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Subir")
                }
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text("Carpetas que más ocupan", fontWeight = FontWeight.SemiBold)
                    Text(actual?.path ?: "Toca una para entrar", style = MaterialTheme.typography.labelSmall, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (actual != null) TextButton(onClick = { abrirEnArchivos(actual) }) {
                    Icon(Icons.Rounded.FolderOpen, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Abrir")
                }
            }
            if (hijos.isEmpty()) Text("Sin subcarpetas con contenido", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            hijos.forEach { (f, b) ->
                Column(Modifier.fillMaxWidth().clickable { alEntrar(f) }.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(r.raices.firstOrNull { it.raiz == f }?.nombre ?: f.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium)
                        Text(tamanoLegible(b), style = MaterialTheme.typography.labelMedium)
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(18.dp))
                    }
                    Box(Modifier.fillMaxWidth().padding(top = 4.dp).height(6.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))) {
                        Box(Modifier.fillMaxWidth(b.toFloat() / maximo).fillMaxSize().clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
                    }
                }
            }
        }
    }
}
