package io.github.invisibleting.denia

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.MediaStore
import android.provider.Settings
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.TextSnippet
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.github.junrar.Junrar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.ArchiveInputStream
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.File
import java.io.InputStream
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.coroutines.coroutineContext

/** Un lugar donde guardar archivos: la memoria interna o una tarjeta SD / USB. */
data class Almacen(val nombre: String, val raiz: File, val total: Long, val libre: Long, val extraible: Boolean) {
    val usado get() = total - libre
}

enum class TipoArchivo(val icono: ImageVector, val color: Color) {
    Carpeta(Icons.Rounded.Folder, Color(0xFFF2B84B)),
    Imagen(Icons.Rounded.Image, Color(0xFF4FB286)),
    Video(Icons.Rounded.Movie, Color(0xFFE05A6F)),
    Audio(Icons.Rounded.Audiotrack, Color(0xFF9B6BEA)),
    Texto(Icons.AutoMirrored.Rounded.TextSnippet, Color(0xFF6C8AA8)),
    Pdf(Icons.Rounded.PictureAsPdf, Color(0xFFD9483B)),
    Documento(Icons.Rounded.Description, Color(0xFF3F7FE0)),
    Apk(Icons.Rounded.Android, Color(0xFF63B84A)),
    Comprimido(Icons.Rounded.FolderZip, Color(0xFFB5834A)),
    Otro(Icons.AutoMirrored.Rounded.InsertDriveFile, Color(0xFF8A8F98)),
}

enum class Orden(val titulo: String) { Nombre("Nombre"), Fecha("Fecha"), Tamano("Tamaño"), Tipo("Tipo") }

/** Categorías del inicio del explorador: reúnen archivos de todo el teléfono. */
enum class Categoria(val titulo: String, val tipo: TipoArchivo) {
    Musica("Música", TipoArchivo.Audio),
    Documentos("Documentos", TipoArchivo.Documento),
    Apks("APK", TipoArchivo.Apk),
    Comprimidos("Comprimidos", TipoArchivo.Comprimido),
    Descargas("Descargas", TipoArchivo.Carpeta),
}

private val EXT_IMAGEN = setOf("jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "bmp", "avif", "dng")
private val EXT_VIDEO = setOf("mp4", "mkv", "avi", "webm", "mov", "3gp", "m4v", "ts", "flv", "wmv", "mpg", "mpeg")
private val EXT_AUDIO = setOf("mp3", "m4a", "aac", "flac", "ogg", "opus", "wav", "wma", "amr", "mid")
val EXT_TEXTO = setOf("txt", "md", "json", "xml", "log", "csv", "ini", "conf", "cfg", "srt", "ass", "vtt", "kt", "java", "js", "ts", "html", "htm",
    "css", "py", "sh", "yml", "yaml", "properties", "gradle", "kts", "sql", "c", "cpp", "h", "lua", "nfo", "m3u")
private val EXT_DOC = setOf("doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "rtf", "epub", "mobi", "azw3")
val EXT_COMPRIMIDO = setOf("zip", "rar", "7z", "tar", "gz", "tgz", "xz", "bz2", "apks", "xapk", "cbz", "cbr")

object Archivos {

    fun tipo(f: File): TipoArchivo {
        if (f.isDirectory) return TipoArchivo.Carpeta
        val e = f.extension.lowercase()
        return when {
            e in EXT_IMAGEN -> TipoArchivo.Imagen
            e in EXT_VIDEO && !(e == "ts" && f.length() < 200_000) -> TipoArchivo.Video
            e in EXT_AUDIO -> TipoArchivo.Audio
            e == "pdf" -> TipoArchivo.Pdf
            e == "apk" -> TipoArchivo.Apk
            e in EXT_COMPRIMIDO -> TipoArchivo.Comprimido
            e in EXT_TEXTO -> TipoArchivo.Texto
            e in EXT_DOC -> TipoArchivo.Documento
            else -> TipoArchivo.Otro
        }
    }

    fun mime(f: File): String {
        val e = f.extension.lowercase()
        return when (e) {
            "mkv" -> "video/x-matroska"; "avi" -> "video/x-msvideo"; "apk" -> "application/vnd.android.package-archive"
            "rar" -> "application/vnd.rar"; "7z" -> "application/x-7z-compressed"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(e) ?: if (e in EXT_TEXTO) "text/plain" else "*/*"
        }
    }

    fun uri(ctx: Context, f: File): Uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)

    // ───────── Permiso de «todos los archivos» ─────────

    fun accesoTotal(ctx: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    /** Android 11+: abre la pantalla del sistema para activar «Permitir acceso a todos los archivos». */
    fun pedirAccesoTotal(ctx: Context) {
        if (Build.VERSION.SDK_INT < 30) { Permisos.abrirAjustesDeLaApp(ctx); return }
        try {
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    // ───────── Almacenes ─────────

    @Suppress("DEPRECATION")
    fun almacenes(ctx: Context): List<Almacen> {
        val salida = ArrayList<Almacen>()
        fun agregar(nombre: String, raiz: File, extraible: Boolean) {
            if (!raiz.exists() || salida.any { it.raiz == raiz }) return
            try { val st = StatFs(raiz.path); salida += Almacen(nombre, raiz, st.totalBytes, st.availableBytes, extraible) } catch (_: Exception) { }
        }
        if (Build.VERSION.SDK_INT >= 30) {
            val sm = ctx.getSystemService(StorageManager::class.java)
            sm?.storageVolumes?.forEach { v ->
                val dir = v.directory ?: return@forEach
                agregar(if (v.isPrimary) "Memoria interna" else (v.getDescription(ctx) ?: "Tarjeta SD"), dir, v.isRemovable)
            }
        }
        agregar("Memoria interna", Environment.getExternalStorageDirectory(), false)
        // Android 10: las tarjetas se deducen de las carpetas propias de la app en cada almacén.
        ctx.getExternalFilesDirs(null).filterNotNull().forEach { d ->
            val raiz = d.path.substringBefore("/Android/data/")
            if (raiz != d.path) agregar("Tarjeta SD", File(raiz), true)
        }
        return salida
    }

    fun raizDe(ctx: Context, f: File): Almacen? = almacenes(ctx).filter { f.path.startsWith(it.raiz.path) }.maxByOrNull { it.raiz.path.length }

    // ───────── Listar ─────────

    fun listar(dir: File, ocultos: Boolean, orden: Orden, descendente: Boolean): List<File> {
        val todo = dir.listFiles()?.filter { ocultos || !it.name.startsWith(".") } ?: emptyList()
        val cmp: Comparator<File> = when (orden) {
            Orden.Nombre -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            Orden.Fecha -> compareBy { it.lastModified() }
            Orden.Tamano -> compareBy { if (it.isDirectory) (it.list()?.size ?: 0).toLong() else it.length() }
            Orden.Tipo -> compareBy<File> { it.extension.lowercase() }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        }
        val c = if (descendente) cmp.reversed() else cmp
        return todo.sortedWith(compareBy<File> { !it.isDirectory }.then(c))
    }

    /** Archivos de una categoría en todo el teléfono, usando el índice de Android (rápido). */
    suspend fun categoria(ctx: Context, c: Categoria): List<File> = withContext(Dispatchers.IO) {
        if (c == Categoria.Descargas) return@withContext listar(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), false, Orden.Fecha, true)
        val exts = when (c) {
            Categoria.Musica -> EXT_AUDIO
            Categoria.Documentos -> EXT_DOC + setOf("pdf", "txt", "md", "csv")
            Categoria.Apks -> setOf("apk", "apks", "xapk")
            Categoria.Comprimidos -> EXT_COMPRIMIDO - setOf("apks", "xapk")
            Categoria.Descargas -> emptySet()
        }
        @Suppress("DEPRECATION") val col = MediaStore.MediaColumns.DATA
        val sel = exts.joinToString(" OR ") { "$col LIKE ?" }
        val args = exts.map { "%.$it" }.toTypedArray()
        val salida = ArrayList<File>()
        try {
            ctx.contentResolver.query(MediaStore.Files.getContentUri("external"), arrayOf(col), sel, args,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC")?.use { cur ->
                while (cur.moveToNext()) cur.getString(0)?.let { p -> val f = File(p); if (f.isFile) salida += f }
            }
        } catch (_: Exception) { }
        salida
    }

    /** Busca por nombre dentro de [dir] y sus subcarpetas (máximo 500 resultados). */
    suspend fun buscar(dir: File, texto: String, ocultos: Boolean): List<File> = withContext(Dispatchers.IO) {
        val q = texto.trim().lowercase()
        val salida = ArrayList<File>()
        if (q.isEmpty()) return@withContext salida
        val pila = ArrayDeque<File>().apply { add(dir) }
        while (pila.isNotEmpty() && salida.size < 500) {
            coroutineContext.ensureActive()
            val d = pila.removeLast()
            d.listFiles()?.forEach { f ->
                if (!ocultos && f.name.startsWith(".")) return@forEach
                if (f.name.lowercase().contains(q)) salida += f
                if (f.isDirectory && !esProtegida(f)) pila.add(f)
            }
        }
        salida
    }

    /** Carpetas de otras apps que Android 11+ no deja tocar. */
    fun esProtegida(f: File) = f.path.endsWith("/Android/data") || f.path.endsWith("/Android/obb")

    fun tamanoCarpeta(f: File): Pair<Long, Int> {
        var bytes = 0L; var n = 0
        f.walkTopDown().onEnter { !esProtegida(it) }.forEach { if (it.isFile) { bytes += it.length(); n++ } }
        return bytes to n
    }

    /** Avisa a la galería (MediaStore) que estos archivos cambiaron. */
    fun avisarCambios(ctx: Context, rutas: Collection<String>) {
        val lista = rutas.filter { it.isNotBlank() }.distinct()
        if (lista.isNotEmpty()) MediaScannerConnection.scanFile(ctx.applicationContext, lista.toTypedArray(), null, null)
    }

    /** «foto.jpg» → «foto (1).jpg» si ya existe. */
    fun libre(destino: File): File {
        if (!destino.exists()) return destino
        val base = destino.nameWithoutExtension; val ext = destino.extension.let { if (it.isEmpty() || destino.isDirectory) "" else ".$it" }
        var i = 1
        while (true) { val f = File(destino.parentFile, "$base ($i)$ext"); if (!f.exists()) return f; i++ }
    }

    // ───────── Favoritos ─────────
    var favoritos by mutableStateOf<List<String>>(emptyList())
        private set
    fun cargarFavoritos() { favoritos = Prefs.favoritos }
    fun alternarFavorito(f: File) {
        favoritos = if (f.path in favoritos) favoritos - f.path else favoritos + f.path
        Prefs.favoritos = favoritos
    }
}

/** Lo copiado o cortado, listo para pegar en otra carpeta. */
object Portapapeles {
    var archivos by mutableStateOf<List<File>>(emptyList())
    var cortar by mutableStateOf(false)
    fun vaciar() { archivos = emptyList(); cortar = false }
}

data class ProgresoOp(val titulo: String, val detalle: String, val hecho: Long, val total: Long)

/** Copiar, mover, borrar, comprimir y extraer en segundo plano, con avance y «Cancelar». */
object Operaciones {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var trabajo: Job? = null
    var actual by mutableStateOf<ProgresoOp?>(null)
        private set
    /** Cambia al terminar cada operación: las pantallas lo usan para volver a listar. */
    var cambios by mutableStateOf(0)
        private set

    internal fun lanzar(ctx: Context, titulo: String, bloque: suspend (avance: (String, Long, Long) -> Unit, tocados: MutableSet<String>) -> String?) {
        if (trabajo?.isActive == true) { Toast.makeText(ctx, "Espera a que termine la operación actual", Toast.LENGTH_SHORT).show(); return }
        val app = ctx.applicationContext
        actual = ProgresoOp(titulo, "Preparando…", 0, 0)
        trabajo = scope.launch {
            val tocados = HashSet<String>()
            var mensaje: String?
            try {
                mensaje = withContext(Dispatchers.IO) {
                    bloque({ d, h, t -> actual = ProgresoOp(titulo, d, h, t) }, tocados)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                mensaje = "Cancelado"
            } catch (e: Exception) {
                mensaje = "Error: ${e.message ?: e.javaClass.simpleName}"
            }
            actual = null
            cambios++
            Archivos.avisarCambios(app, tocados)
            mensaje?.let { Toast.makeText(app, it, Toast.LENGTH_SHORT).show() }
        }
    }

    fun cancelar() { trabajo?.cancel() }

    private fun todosLosArchivos(fuentes: List<File>) = fuentes.flatMap { f -> if (f.isDirectory) f.walkTopDown().filter { it.isFile }.toList() else listOf(f) }

    fun pegar(ctx: Context, destino: File) {
        copiarA(ctx, Portapapeles.archivos, destino, Portapapeles.cortar) { if (Portapapeles.cortar) Portapapeles.vaciar() }
    }

    /** Copia o mueve [fuentes] dentro de [destino] (también lo usan la galería y el visor). */
    fun copiarA(ctx: Context, fuentes: List<File>, destino: File, mover: Boolean, alTerminar: () -> Unit = {}) {
        if (fuentes.isEmpty()) return
        if (fuentes.any { destino.path == it.path || destino.path.startsWith(it.path + "/") }) {
            Toast.makeText(ctx, "No se puede pegar una carpeta dentro de sí misma", Toast.LENGTH_SHORT).show(); return
        }
        lanzar(ctx, if (mover) "Moviendo" else "Copiando") { avance, tocados ->
            destino.mkdirs()
            val total = todosLosArchivos(fuentes).sumOf { it.length() }
            var hecho = 0L
            for (f in fuentes) {
                coroutineContext.ensureActive()
                val dest = Archivos.libre(File(destino, f.name))
                // Mover dentro del mismo almacén es instantáneo (solo cambia la ruta).
                if (mover && f.renameTo(dest)) {
                    tocados += f.path; tocados += dest.path
                    if (dest.isDirectory) dest.walkTopDown().forEach { tocados += it.path }
                    hecho += if (dest.isDirectory) 0 else dest.length()
                    continue
                }
                copiarRecursivo(f, dest, tocados) { n, nombre -> hecho += n; avance(nombre, hecho, total) }
                if (mover) { f.walkBottomUp().forEach { tocados += it.path }; f.deleteRecursively() }
            }
            withContext(Dispatchers.Main) { alTerminar() }
            if (mover) "Movido a ${destino.name}" else "Copiado a ${destino.name}"
        }
    }

    private suspend fun copiarRecursivo(f: File, dest: File, tocados: MutableSet<String>, avance: (Long, String) -> Unit) {
        coroutineContext.ensureActive()
        if (f.isDirectory) {
            dest.mkdirs()
            f.listFiles()?.forEach { copiarRecursivo(it, File(dest, it.name), tocados, avance) }
        } else {
            f.inputStream().use { ent ->
                dest.outputStream().use { sal ->
                    val buf = ByteArray(256 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val n = ent.read(buf); if (n <= 0) break
                        sal.write(buf, 0, n); avance(n.toLong(), f.name)
                    }
                }
            }
            dest.setLastModified(f.lastModified())
            tocados += dest.path
        }
    }

    fun borrar(ctx: Context, archivos: List<File>) = lanzar(ctx, "Eliminando") { avance, tocados ->
        val todos = archivos.flatMap { if (it.isDirectory) it.walkBottomUp().toList() else listOf(it) }
        var n = 0L
        todos.forEach { coroutineContext.ensureActive(); tocados += it.path; it.delete(); avance(it.name, ++n, todos.size.toLong()) }
        "Eliminado"
    }

    fun renombrar(ctx: Context, f: File, nuevo: String): Boolean {
        val dest = File(f.parentFile, nuevo.trim())
        if (nuevo.isBlank() || nuevo.contains('/') || dest.exists()) return false
        val ok = f.renameTo(dest)
        if (ok) { Archivos.avisarCambios(ctx, listOf(f.path, dest.path)); cambios++ }
        return ok
    }

    /** Renombrar en lote: «Vacaciones {n}» → «Vacaciones 1.jpg», «Vacaciones 2.jpg»… (se conserva la extensión). */
    fun renombrarLote(ctx: Context, archivos: List<File>, patron: String, desde: Int) = lanzar(ctx, "Renombrando") { avance, tocados ->
        var i = desde
        archivos.sortedBy { it.name.lowercase() }.forEachIndexed { k, f ->
            val ext = if (f.isDirectory || f.extension.isEmpty()) "" else ".${f.extension}"
            val nombre = (if (patron.contains("{n}")) patron.replace("{n}", i.toString()) else "$patron $i") + ext
            val dest = Archivos.libre(File(f.parentFile, nombre))
            if (f.renameTo(dest)) { tocados += f.path; tocados += dest.path }
            i++; avance(f.name, (k + 1).toLong(), archivos.size.toLong())
        }
        "Renombrados ${archivos.size}"
    }

    fun nuevaCarpeta(ctx: Context, dentro: File, nombre: String): Boolean {
        val d = File(dentro, nombre.trim())
        val ok = nombre.isNotBlank() && !nombre.contains('/') && !d.exists() && d.mkdirs()
        if (ok) cambios++
        return ok
    }

    fun comprimir(ctx: Context, archivos: List<File>, zip: File) = lanzar(ctx, "Comprimiendo") { avance, tocados ->
        val base = archivos.first().parentFile!!
        val todos = todosLosArchivos(archivos)
        val total = todos.sumOf { it.length() }
        var hecho = 0L
        ZipOutputStream(zip.outputStream().buffered()).use { z ->
            for (f in archivos) f.walkTopDown().forEach { x ->
                coroutineContext.ensureActive()
                val nombre = x.relativeTo(base).path.replace('\\', '/') + if (x.isDirectory) "/" else ""
                z.putNextEntry(ZipEntry(nombre).apply { time = x.lastModified() })
                if (x.isFile) x.inputStream().use { ent ->
                    val buf = ByteArray(128 * 1024)
                    while (true) { val n = ent.read(buf); if (n <= 0) break; z.write(buf, 0, n); hecho += n; avance(x.name, hecho, total) }
                }
                z.closeEntry()
            }
        }
        tocados += zip.path
        "Creado ${zip.name}"
    }

    /** Extrae ZIP, RAR, 7z, TAR (también .tar.gz / .tar.xz / .tar.bz2) y GZ/XZ/BZ2 sueltos. */
    fun extraer(ctx: Context, archivo: File, destino: File) = lanzar(ctx, "Extrayendo") { avance, tocados ->
        destino.mkdirs()
        val raizDestino = destino.canonicalPath + File.separator
        fun seguro(nombre: String): File? {
            val f = File(destino, nombre)
            return if (f.canonicalPath.startsWith(raizDestino) || f.canonicalPath == destino.canonicalPath) f else null   // evita «../» maliciosos
        }
        val nombre = archivo.name.lowercase()
        val total = archivo.length()
        when {
            nombre.endsWith(".zip") || nombre.endsWith(".cbz") || nombre.endsWith(".apks") || nombre.endsWith(".xapk") -> {
                val zf = try { ZipFile(archivo) } catch (_: Exception) { ZipFile(archivo, Charset.forName("CP437")) }
                zf.use { z ->
                    var hecho = 0L
                    for (e in z.entries()) {
                        coroutineContext.ensureActive()
                        val f = seguro(e.name) ?: continue
                        if (e.isDirectory) { f.mkdirs(); continue }
                        f.parentFile?.mkdirs()
                        z.getInputStream(e).use { ent -> f.outputStream().use { ent.copyTo(it) } }
                        if (e.time > 0) f.setLastModified(e.time)
                        tocados += f.path; hecho += e.compressedSize.coerceAtLeast(0); avance(e.name, hecho, total)
                    }
                }
            }
            nombre.endsWith(".rar") || nombre.endsWith(".cbr") -> {
                avance(archivo.name, 0, 0)
                Junrar.extract(archivo, destino)
                destino.walkTopDown().forEach { tocados += it.path }
            }
            nombre.endsWith(".7z") -> {
                @Suppress("DEPRECATION")
                SevenZFile(archivo).use { z ->
                    var hecho = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        val e = z.nextEntry ?: break
                        val f = seguro(e.name) ?: continue
                        if (e.isDirectory) { f.mkdirs(); continue }
                        f.parentFile?.mkdirs()
                        f.outputStream().use { sal ->
                            val buf = ByteArray(128 * 1024)
                            while (true) { val n = z.read(buf); if (n <= 0) break; sal.write(buf, 0, n) }
                        }
                        tocados += f.path; hecho += e.size; avance(e.name, hecho, total.coerceAtLeast(hecho))
                    }
                }
            }
            else -> {
                // TAR y comprimidos de un solo archivo (gz, xz, bz2)
                val crudo: InputStream = archivo.inputStream().buffered()
                val flujo: InputStream = when {
                    nombre.endsWith(".gz") || nombre.endsWith(".tgz") -> GzipCompressorInputStream(crudo)
                    nombre.endsWith(".xz") -> XZCompressorInputStream(crudo)
                    nombre.endsWith(".bz2") -> BZip2CompressorInputStream(crudo)
                    else -> crudo
                }
                val esTar = nombre.endsWith(".tar") || nombre.contains(".tar.") || nombre.endsWith(".tgz")
                flujo.use { ent ->
                    if (esTar) {
                        val tar: ArchiveInputStream<*> = TarArchiveInputStream(ent)
                        while (true) {
                            coroutineContext.ensureActive()
                            val e = tar.nextEntry ?: break
                            val f = seguro(e.name) ?: continue
                            if (e.isDirectory) { f.mkdirs(); continue }
                            f.parentFile?.mkdirs()
                            f.outputStream().use { tar.copyTo(it) }
                            tocados += f.path; avance(e.name, 0, 0)
                        }
                    } else {
                        val f = Archivos.libre(File(destino, archivo.nameWithoutExtension))
                        f.outputStream().use { ent.copyTo(it) }
                        tocados += f.path
                    }
                }
            }
        }
        "Extraído en ${destino.name}"
    }
}
