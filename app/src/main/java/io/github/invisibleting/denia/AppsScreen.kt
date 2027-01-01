package io.github.invisibleting.denia

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Date
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive

data class AppInstalada(
    val paquete: String,
    val nombre: String,
    val version: String,
    val tamano: Long,
    val instalada: Long,
    val actualizada: Long,
    val sistema: Boolean,
    val apk: String,
    val partes: List<String>,
)

object Apps {
    suspend fun cargar(ctx: Context): List<AppInstalada> = withContext(Dispatchers.IO) {
        val pm = ctx.packageManager
        @Suppress("DEPRECATION")
        val paquetes = pm.getInstalledPackages(0)
        paquetes.mapNotNull { p ->
            val ai = p.applicationInfo ?: return@mapNotNull null
            val partes = ai.splitSourceDirs?.toList().orEmpty()
            AppInstalada(
                paquete = p.packageName,
                nombre = ai.loadLabel(pm).toString(),
                version = p.versionName ?: "",
                tamano = File(ai.sourceDir).length() + partes.sumOf { File(it).length() },
                instalada = p.firstInstallTime,
                actualizada = p.lastUpdateTime,
                sistema = ai.flags and ApplicationInfo.FLAG_SYSTEM != 0 && ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP == 0,
                apk = ai.sourceDir,
                partes = partes,
            )
        }
    }

    val carpetaRespaldos: File get() = File(Environment.getExternalStorageDirectory(), "Remi/Respaldos")

    /** Copia el APK (o un .apks con todas sus partes) a Denia/Respaldos. */
    fun respaldar(ctx: Context, apps: List<AppInstalada>) {
        if (!Archivos.accesoTotal(ctx)) {
            Toast.makeText(ctx, "Da a Remi el acceso a todos los archivos para guardar respaldos", Toast.LENGTH_LONG).show()
            Archivos.pedirAccesoTotal(ctx); return
        }
        Operaciones.lanzar(ctx, "Respaldando") { avance, tocados ->
            carpetaRespaldos.mkdirs()
            val total = apps.sumOf { it.tamano }
            var hecho = 0L
            for (a in apps) {
                coroutineContext.ensureActive()
                val base = "${a.nombre.replace(Regex("[\\\\/:*?\"<>|]"), "_")}_${a.version.replace(Regex("[\\\\/:*?\"<>| ]"), "_")}"
                if (a.partes.isEmpty()) {
                    val dest = Archivos.libre(File(carpetaRespaldos, "$base.apk"))
                    File(a.apk).inputStream().use { i -> dest.outputStream().use { o -> i.copyTo(o) } }
                    tocados += dest.path
                } else {
                    val dest = Archivos.libre(File(carpetaRespaldos, "$base.apks"))
                    ZipOutputStream(dest.outputStream().buffered()).use { z ->
                        (listOf(a.apk) + a.partes).forEach { ruta ->
                            val f = File(ruta)
                            z.putNextEntry(ZipEntry(if (ruta == a.apk) "base.apk" else f.name))
                            f.inputStream().use { it.copyTo(z) }
                            z.closeEntry()
                        }
                    }
                    tocados += dest.path
                }
                hecho += a.tamano
                avance(a.nombre, hecho, total)
            }
            "Respaldado en Remi/Respaldos"
        }
    }

    fun compartir(ctx: Context, a: AppInstalada) {
        val f = File(a.apk)
        val uri = Archivos.uri(ctx, f)
        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/vnd.android.package-archive")
            .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Compartir ${a.nombre}"))
    }

    fun abrir(ctx: Context, a: AppInstalada) {
        val i = ctx.packageManager.getLaunchIntentForPackage(a.paquete)
        if (i != null) ctx.startActivity(i) else Toast.makeText(ctx, "Esta app no se puede abrir directamente", Toast.LENGTH_SHORT).show()
    }

    fun info(ctx: Context, a: AppInstalada) =
        ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${a.paquete}")))
}

private enum class OrdenApps(val titulo: String) { Nombre("Nombre"), Tamano("Tamaño"), Reciente("Recientes") }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PantallaApps(alVolver: () -> Unit) {
    val ctx = LocalContext.current
    var recarga by remember { mutableIntStateOf(0) }
    val apps by produceState<List<AppInstalada>?>(null, recarga) { value = Apps.cargar(ctx) }
    var sistema by remember { mutableStateOf(false) }
    var orden by remember { mutableStateOf(OrdenApps.Nombre) }
    var buscar by remember { mutableStateOf("") }
    var seleccion by remember { mutableStateOf(setOf<String>()) }
    var detalle by remember { mutableStateOf<AppInstalada?>(null) }
    var porDesinstalar by remember { mutableStateOf<List<String>>(emptyList()) }

    // Desinstalar de una en una: Android pide confirmar cada app.
    val desinstalador = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        porDesinstalar = porDesinstalar.drop(1)
        if (porDesinstalar.isEmpty()) recarga++
    }
    androidx.compose.runtime.LaunchedEffect(porDesinstalar) {
        porDesinstalar.firstOrNull()?.let { desinstalador.launch(Intent(Intent.ACTION_DELETE, Uri.parse("package:$it"))) }
    }
    BackHandler { if (seleccion.isNotEmpty()) seleccion = emptySet() else alVolver() }

    val lista = remember(apps, sistema, orden, buscar) {
        apps.orEmpty().filter { (sistema || !it.sistema) && it.paquete != ctx.packageName }
            .filter { buscar.isBlank() || it.nombre.contains(buscar, true) || it.paquete.contains(buscar, true) }
            .let { l -> when (orden) {
                OrdenApps.Nombre -> l.sortedBy { it.nombre.lowercase() }
                OrdenApps.Tamano -> l.sortedByDescending { it.tamano }
                OrdenApps.Reciente -> l.sortedByDescending { it.actualizada }
            } }
    }
    val elegidas = lista.filter { it.paquete in seleccion }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (seleccion.isNotEmpty()) TopAppBar(
                navigationIcon = { IconButton(onClick = { seleccion = emptySet() }) { Icon(Icons.Rounded.Close, "Cancelar") } },
                title = { Text("${seleccion.size} apps · ${tamanoLegible(elegidas.sumOf { it.tamano })}") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                actions = {
                    IconButton(onClick = { Apps.respaldar(ctx, elegidas); seleccion = emptySet() }) { Icon(Icons.Rounded.Archive, "Respaldar APK") }
                    IconButton(onClick = { porDesinstalar = elegidas.map { it.paquete }; seleccion = emptySet() }) { Icon(Icons.Rounded.Delete, "Desinstalar") }
                },
            ) else TopAppBar(
                navigationIcon = { IconButton(onClick = alVolver) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver") } },
                title = { Column {
                    Text("Apps", fontWeight = FontWeight.Bold)
                    apps?.let { Text("${lista.size} apps · ${tamanoLegible(lista.sumOf { it.tamano })}", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant) }
                } },
            )
            OutlinedTextField(buscar, { buscar = it }, Modifier.fillMaxWidth().padding(horizontal = 12.dp), singleLine = true,
                placeholder = { Text("Buscar app") }, leadingIcon = { Icon(Icons.Rounded.Search, null) }, shape = RoundedCornerShape(50))
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(sistema, { sistema = !sistema }, label = { Text("Del sistema") })
                OrdenApps.entries.forEach { o -> FilterChip(orden == o, { orden = o }, label = { Text(o.titulo) }) }
            }
            if (apps == null) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            else LazyColumn(contentPadding = PaddingValues(bottom = 140.dp)) {
                items(lista, key = { it.paquete }) { a ->
                    val marcada = a.paquete in seleccion
                    Row(Modifier.fillMaxWidth()
                        .background(if (marcada) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f) else Color.Transparent)
                        .combinedClickable(
                            onClick = { if (seleccion.isNotEmpty()) seleccion = if (marcada) seleccion - a.paquete else seleccion + a.paquete else detalle = a },
                            onLongClick = { seleccion = seleccion + a.paquete })
                        .padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconoApp(a.paquete, Modifier.size(44.dp))
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text(a.nombre, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${a.version.ifBlank { "—" }} · ${tamanoLegible(a.tamano)} · ${DateFormat.format("d MMM yyyy", Date(a.actualizada))}",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (seleccion.isNotEmpty()) Icon(if (marcada) Icons.Rounded.CheckCircle else Icons.Outlined.Circle, null,
                            tint = if (marcada) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                    }
                }
            }
        }
        TarjetaProgreso(Modifier.align(Alignment.BottomCenter))
    }

    detalle?.let { a ->
        ModalBottomSheet(onDismissRequest = { detalle = null }) {
            Column(Modifier.padding(bottom = 24.dp)) {
                Row(Modifier.padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconoApp(a.paquete, Modifier.size(52.dp))
                    Column(Modifier.padding(start = 16.dp)) {
                        Text(a.nombre, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(a.paquete, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Versión ${a.version} · ${tamanoLegible(a.tamano)}" + if (a.partes.isNotEmpty()) " · ${a.partes.size + 1} partes" else "",
                            style = MaterialTheme.typography.labelMedium)
                    }
                }
                ListItem(headlineContent = { Text("Abrir") }, leadingContent = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null) },
                    modifier = Modifier.clickable { detalle = null; Apps.abrir(ctx, a) })
                ListItem(headlineContent = { Text("Respaldar APK") }, supportingContent = { Text("Se guarda en Remi/Respaldos") },
                    leadingContent = { Icon(Icons.Rounded.Archive, null) }, modifier = Modifier.clickable { detalle = null; Apps.respaldar(ctx, listOf(a)) })
                ListItem(headlineContent = { Text("Compartir APK") }, leadingContent = { Icon(Icons.Rounded.Share, null) },
                    modifier = Modifier.clickable { detalle = null; Apps.compartir(ctx, a) })
                if (!a.sistema) ListItem(headlineContent = { Text("Desinstalar") }, leadingContent = { Icon(Icons.Rounded.Delete, null) },
                    modifier = Modifier.clickable { detalle = null; porDesinstalar = listOf(a.paquete) })
                ListItem(headlineContent = { Text("Información del sistema") }, supportingContent = { Text("Permisos, almacenamiento, forzar detención") },
                    leadingContent = { Icon(Icons.Rounded.Info, null) }, modifier = Modifier.clickable { detalle = null; Apps.info(ctx, a) })
            }
        }
    }
}

@Composable
private fun IconoApp(paquete: String, modifier: Modifier) {
    val ctx = LocalContext.current
    val icono by produceState<ImageBitmap?>(null, paquete) {
        value = withContext(Dispatchers.IO) {
            try { ctx.packageManager.getApplicationIcon(paquete).toBitmap(128, 128).asImageBitmap() } catch (_: Throwable) { null }
        }
    }
    val i = icono
    if (i != null) Image(i, null, modifier) else Box(modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant))
}
