package io.github.invisibleting.denia

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.IntentSender
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.DecimalFormat

/** Una foto o un video del teléfono, tal como lo conoce Android (MediaStore). */
data class Medio(
    val id: Long,
    val uri: Uri,
    val nombre: String,
    val carpeta: String,
    val carpetaId: Long,
    val rutaRelativa: String,
    val rutaCompleta: String,
    val esVideo: Boolean,
    val mime: String,
    val tamano: Long,
    /** Milisegundos: fecha en que se tomó (o, si no hay, la de modificación). */
    val fecha: Long,
    /** Segundos: cambia cuando el archivo se modifica (sirve para la caché de huellas). */
    val modificado: Long,
    val ancho: Int,
    val alto: Int,
    val duracion: Long,
    val favorito: Boolean,
    /** Solo en la papelera: cuándo la borra Android para siempre (segundos). */
    val expira: Long = 0,
)

data class Album(
    val id: Long,
    val nombre: String,
    val ruta: String,
    val portada: Medio,
    val cantidad: Int,
    val videos: Int,
    val tamano: Long,
)

/** Fuente única de fotos y videos. Se recarga sola cuando algo cambia en el teléfono. */
object Galeria {
    private val _medios = MutableStateFlow<List<Medio>>(emptyList())
    val medios: StateFlow<List<Medio>> = _medios
    private val _cargando = MutableStateFlow(true)
    val cargando: StateFlow<Boolean> = _cargando
    private val candado = Mutex()
    private var observador: ContentObserver? = null
    @Volatile private var pendiente = false

    fun vigilar(ctx: Context, alCambiar: () -> Unit) {
        if (observador != null) return
        val h = Handler(Looper.getMainLooper())
        val r = Runnable { pendiente = false; alCambiar() }
        observador = object : ContentObserver(h) {
            override fun onChange(selfChange: Boolean) {
                // Muchos cambios seguidos (p. ej. al borrar 200 archivos) → una sola recarga.
                if (pendiente) h.removeCallbacks(r)
                pendiente = true
                h.postDelayed(r, 800)
            }
        }
        val cr = ctx.contentResolver
        cr.registerContentObserver(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, observador!!)
        cr.registerContentObserver(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, observador!!)
    }

    suspend fun cargar(ctx: Context) = candado.withLock {
        _cargando.value = true
        try {
            val excluidas = Prefs.excluidas.map { it.substringBefore('\t') }.toSet()
            _medios.value = withContext(Dispatchers.IO) { consultar(ctx.applicationContext, papelera = false) }
                .filter { it.carpetaId.toString() !in excluidas }
        } catch (_: SecurityException) {
            _medios.value = emptyList()
        } finally {
            _cargando.value = false
        }
    }

    /** Lo que está en la papelera de Android (11 o más). */
    suspend fun papelera(ctx: Context): List<Medio> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < 30) emptyList() else try { consultar(ctx, papelera = true) } catch (_: Exception) { emptyList() }
    }

    fun albumes(lista: List<Medio>, orden: Int): List<Album> {
        val a = lista.groupBy { it.carpetaId }.map { (id, m) ->
            val ordenados = m.sortedByDescending { it.fecha }
            val elegida = Prefs.portada(id).let { p -> m.firstOrNull { it.id == p } }
            // Las capturas de la propia Remi no sirven de portada
            val natural = ordenados.firstOrNull { val n = it.nombre.lowercase(); "remi" !in n && "denia" !in n } ?: ordenados.first()
            Album(id, m.first().carpeta.ifBlank { "Sin carpeta" }, m.first().rutaRelativa, elegida ?: natural,
                m.size, m.count { it.esVideo }, m.sumOf { it.tamano })
        }
        val ordenados = when (orden) {
            1 -> a.sortedBy { it.nombre.lowercase() }
            2 -> a.sortedByDescending { it.cantidad }
            3 -> a.sortedByDescending { it.tamano }
            else -> a.sortedByDescending { it.portada.fecha }
        }
        val anc = Prefs.ancladas
        return ordenados.sortedByDescending { it.id.toString() in anc }   // ancladas primero (orden estable)
    }

    /** Carpeta real de un álbum (de la ruta de uno de sus archivos). */
    fun carpetaDe(album: Album): java.io.File? = album.portada.rutaCompleta.takeIf { it.isNotBlank() }?.let { java.io.File(it).parentFile }

    /** Esconde la carpeta para todas las apps de galería creando .nomedia (y la recuerda para poder mostrarla). */
    fun ocultarCarpeta(ctx: Context, dir: java.io.File): Boolean = try {
        val ok = java.io.File(dir, ".nomedia").let { it.exists() || it.createNewFile() }
        if (ok) { Prefs.ocultas = Prefs.ocultas + dir.path; reescanear(ctx, dir) }
        ok
    } catch (_: Exception) { false }

    fun mostrarCarpeta(ctx: Context, ruta: String) {
        val dir = java.io.File(ruta)
        java.io.File(dir, ".nomedia").delete()
        Prefs.ocultas = Prefs.ocultas - ruta
        reescanear(ctx, dir)
    }

    private fun reescanear(ctx: Context, dir: java.io.File) {
        val rutas = dir.listFiles()?.filter { it.isFile }?.map { it.path }.orEmpty() + java.io.File(dir, ".nomedia").path
        android.media.MediaScannerConnection.scanFile(ctx.applicationContext, rutas.toTypedArray(), null, null)
    }

    private fun consultar(ctx: Context, papelera: Boolean): List<Medio> {
        val col = MediaStore.Files.getContentUri("external")
        val proy = buildList {
            add(MediaStore.Files.FileColumns._ID)
            add(MediaStore.Files.FileColumns.MEDIA_TYPE)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            add(MediaStore.MediaColumns.BUCKET_ID)
            add(MediaStore.MediaColumns.RELATIVE_PATH)
            @Suppress("DEPRECATION") add(MediaStore.MediaColumns.DATA)
            add(MediaStore.MediaColumns.MIME_TYPE)
            add(MediaStore.MediaColumns.SIZE)
            add(MediaStore.MediaColumns.DATE_TAKEN)
            add(MediaStore.MediaColumns.DATE_MODIFIED)
            add(MediaStore.MediaColumns.WIDTH)
            add(MediaStore.MediaColumns.HEIGHT)
            add(MediaStore.MediaColumns.DURATION)
            if (Build.VERSION.SDK_INT >= 30) add(MediaStore.MediaColumns.IS_FAVORITE)
            if (Build.VERSION.SDK_INT >= 30 && papelera) add(MediaStore.MediaColumns.DATE_EXPIRES)
        }.toTypedArray()
        val sel = "${MediaStore.Files.FileColumns.MEDIA_TYPE} IN (${MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE}, ${MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO}) AND ${MediaStore.MediaColumns.SIZE} > 0"
        val orden = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        val cursor: Cursor? = if (Build.VERSION.SDK_INT >= 30) {
            val args = Bundle().apply {
                putString(ContentResolver.QUERY_ARG_SQL_SELECTION, sel)
                putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, orden)
                putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, if (papelera) MediaStore.MATCH_ONLY else MediaStore.MATCH_EXCLUDE)
                putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_EXCLUDE)
            }
            ctx.contentResolver.query(col, proy, args, null)
        } else {
            ctx.contentResolver.query(col, proy, sel, null, orden)
        }
        val salida = ArrayList<Medio>()
        cursor?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
            val iTipo = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
            val iNombre = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val iCarpeta = c.getColumnIndexOrThrow(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            val iCarpetaId = c.getColumnIndexOrThrow(MediaStore.MediaColumns.BUCKET_ID)
            val iRel = c.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
            @Suppress("DEPRECATION") val iData = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATA)
            val iMime = c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
            val iTam = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            val iTomada = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_TAKEN)
            val iMod = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
            val iAncho = c.getColumnIndexOrThrow(MediaStore.MediaColumns.WIDTH)
            val iAlto = c.getColumnIndexOrThrow(MediaStore.MediaColumns.HEIGHT)
            val iDur = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DURATION)
            val iFav = if (Build.VERSION.SDK_INT >= 30) c.getColumnIndex(MediaStore.MediaColumns.IS_FAVORITE) else -1
            val iExp = if (Build.VERSION.SDK_INT >= 30 && papelera) c.getColumnIndex(MediaStore.MediaColumns.DATE_EXPIRES) else -1
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                val video = c.getInt(iTipo) == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                val base = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                val mod = c.getLong(iMod)
                val tomada = c.getLong(iTomada)
                val nombre = c.getString(iNombre) ?: "sin nombre"
                salida += Medio(
                    id = id,
                    uri = ContentUris.withAppendedId(base, id),
                    nombre = nombre,
                    carpeta = c.getString(iCarpeta) ?: "",
                    carpetaId = c.getLong(iCarpetaId),
                    rutaRelativa = c.getString(iRel) ?: "",
                    rutaCompleta = c.getString(iData) ?: "",
                    esVideo = video,
                    mime = c.getString(iMime) ?: mimeDeNombre(nombre, video),
                    tamano = c.getLong(iTam),
                    fecha = if (tomada > 0) tomada else mod * 1000,
                    modificado = mod,
                    ancho = c.getInt(iAncho),
                    alto = c.getInt(iAlto),
                    duracion = c.getLong(iDur),
                    favorito = iFav >= 0 && c.getInt(iFav) == 1,
                    expira = if (iExp >= 0) c.getLong(iExp) else 0,
                )
            }
        }
        salida.sortByDescending { it.fecha }
        return salida
    }

    private fun mimeDeNombre(n: String, video: Boolean): String = when (n.substringAfterLast('.', "").lowercase()) {
        "mkv" -> "video/x-matroska"
        "avi" -> "video/x-msvideo"
        "mp4", "m4v" -> "video/mp4"
        "webm" -> "video/webm"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "heic", "heif" -> "image/heif"
        else -> if (video) "video/*" else "image/*"
    }
}

/**
 * Borrar, enviar a la papelera, recuperar y marcar favoritos.
 * En Android 11+ el sistema muestra su propia confirmación (un solo toque para muchos archivos).
 */
object Cambios {
    /** null si el teléfono no admite esa acción con confirmación del sistema (Android 10). */
    fun papelera(ctx: Context, medios: List<Medio>, enviar: Boolean = true): IntentSender? =
        if (Build.VERSION.SDK_INT >= 30 && medios.isNotEmpty())
            MediaStore.createTrashRequest(ctx.contentResolver, medios.map { it.uri }, enviar).intentSender else null

    fun borrar(ctx: Context, medios: List<Medio>): IntentSender? =
        if (Build.VERSION.SDK_INT >= 30 && medios.isNotEmpty())
            MediaStore.createDeleteRequest(ctx.contentResolver, medios.map { it.uri }).intentSender else null

    fun favorito(ctx: Context, medios: List<Medio>, valor: Boolean): IntentSender? =
        if (Build.VERSION.SDK_INT >= 30 && medios.isNotEmpty())
            MediaStore.createFavoriteRequest(ctx.contentResolver, medios.map { it.uri }, valor).intentSender else null

    /** Android 10: borra directamente (la app tiene acceso de escritura clásico). Devuelve cuántos borró. */
    suspend fun borrarDirecto(ctx: Context, medios: List<Medio>): Int = withContext(Dispatchers.IO) {
        var n = 0
        for (m in medios) {
            try { n += ctx.contentResolver.delete(m.uri, null, null) } catch (_: Exception) { }
        }
        n
    }
}

fun tamanoLegible(b: Long): String {
    if (b < 1024) return "$b B"
    val u = arrayOf("KB", "MB", "GB", "TB")
    var v = b / 1024.0
    var i = 0
    while (v >= 1024 && i < u.lastIndex) { v /= 1024; i++ }
    return DecimalFormat(if (v < 10) "0.0" else "0").format(v) + " " + u[i]
}

fun duracionLegible(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val h = s / 3600; val m = (s % 3600) / 60; val ss = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, ss) else "%d:%02d".format(m, ss)
}
