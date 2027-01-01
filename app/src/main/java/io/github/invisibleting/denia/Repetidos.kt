package io.github.invisibleting.denia

import android.content.Context
import android.graphics.Bitmap
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.coroutineContext

/** Las tres formas de encontrar repetidos. */
enum class Criterio(val titulo: String, val detalle: String) {
    Identicos("Copias idénticas", "El mismo archivo guardado dos o más veces, aunque tenga otro nombre o esté en otra carpeta."),
    Nombre("Mismo nombre", "«foto.jpg», «foto (1).jpg», «foto - copia.jpg» en distintas carpetas."),
    Parecidas("Fotos parecidas", "Ráfagas, fotos casi iguales, reenviadas o con otra calidad."),
}

/** Un grupo de repetidos. [sugeridos] son los que Denia propone borrar (se conserva el mejor). */
data class Grupo(val criterio: Criterio, val medios: List<Medio>, val conservar: Long) {
    val sugeridos: List<Long> get() = medios.filter { it.id != conservar }.map { it.id }
    val liberable: Long get() = medios.filter { it.id != conservar }.sumOf { it.tamano }
}

data class Progreso(val fase: String, val hecho: Int, val total: Int)

object Repetidos {

    /**
     * Busca repetidos con los criterios elegidos. Un archivo aparece en un solo grupo:
     * primero cuentan las copias idénticas, luego el nombre y al final el parecido.
     */
    suspend fun buscar(
        ctx: Context,
        medios: List<Medio>,
        criterios: Set<Criterio>,
        parecido: Int,
        progreso: (Progreso) -> Unit,
    ): List<Grupo> = withContext(Dispatchers.Default) {
        val usados = HashSet<Long>()
        val salida = ArrayList<Grupo>()
        if (Criterio.Identicos in criterios) {
            identicos(ctx, medios, progreso).forEach { g -> salida += g; g.medios.forEach { usados += it.id } }
        }
        if (Criterio.Nombre in criterios) {
            progreso(Progreso("Comparando nombres…", 0, 1))
            porNombre(medios.filter { it.id !in usados }).forEach { g -> salida += g; g.medios.forEach { usados += it.id } }
        }
        if (Criterio.Parecidas in criterios) {
            parecidas(ctx, medios.filter { !it.esVideo && it.id !in usados && !it.mime.contains("gif") }, parecido, progreso)
                .forEach { g -> salida += g }
        }
        salida.sortedByDescending { it.liberable }
    }

    // ───────────────────────── Mismo nombre ─────────────────────────

    private val sufijos = listOf(
        Regex("""\s*\(\d{1,3}\)$"""),                                   // foto (1)
        Regex("""\s*[-_]?\s*(copia|copy|copie|kopie|cópia)(\s*\(?\d{1,3}\)?)?$"""),  // foto - copia (2)
        Regex("""~\d{1,3}$"""),                                          // foto~2
    )

    /** «Foto - Copia (2).JPEG» → «foto.jpg» */
    fun nombreBase(n: String): String {
        var b = n.substringBeforeLast('.', n).lowercase().trim()
        var ext = n.substringAfterLast('.', "").lowercase()
        if (ext == "jpeg") ext = "jpg"
        repeat(3) { sufijos.forEach { r -> b = r.replace(b, "").trim() } }
        return "$b.$ext"
    }

    private fun tieneSufijo(n: String): Boolean {
        val b = n.substringBeforeLast('.', n).lowercase().trim()
        return sufijos.any { it.containsMatchIn(b) }
    }

    fun porNombre(medios: List<Medio>): List<Grupo> =
        medios.groupBy { (if (it.esVideo) "v:" else "f:") + nombreBase(it.nombre) }
            .values.filter { it.size > 1 }
            .map { g ->
                // Se conserva el que no tiene «(1)» / «copia», luego el más pesado (mejor calidad) y el más antiguo.
                val mejor = g.sortedWith(compareBy<Medio> { tieneSufijo(it.nombre) }.thenByDescending { it.tamano }.thenBy { it.modificado }).first()
                Grupo(Criterio.Nombre, g.sortedBy { it.id != mejor.id }, mejor.id)
            }

    // ───────────────────────── Copias idénticas ─────────────────────────

    private suspend fun identicos(ctx: Context, medios: List<Medio>, progreso: (Progreso) -> Unit): List<Grupo> {
        // 1) Solo pueden ser idénticos los que pesan exactamente lo mismo.
        val candidatos = medios.groupBy { it.tamano }.values.filter { it.size > 1 }.flatten()
        if (candidatos.isEmpty()) return emptyList()
        // 2) Huella rápida (principio + final del archivo) y 3) huella completa para confirmar.
        val hecho = AtomicInteger(0)
        val rapidas = ConcurrentHashMap<Long, String>()
        coroutineScope {
            candidatos.chunked((candidatos.size / 4).coerceAtLeast(1)).map { parte ->
                async(Dispatchers.IO) {
                    for (m in parte) {
                        ensureActive()
                        huella(ctx, m, completa = false)?.let { rapidas[m.id] = it }
                        progreso(Progreso("Revisando contenido…", hecho.incrementAndGet(), candidatos.size))
                    }
                }
            }.awaitAll()
        }
        val grupos = ArrayList<Grupo>()
        val porRapida = candidatos.filter { rapidas[it.id] != null }.groupBy { "${it.tamano}:${rapidas[it.id]}" }.values.filter { it.size > 1 }
        var i = 0
        for (g in porRapida) {
            coroutineContext.ensureActive()
            progreso(Progreso("Confirmando copias…", ++i, porRapida.size))
            val completas = withContext(Dispatchers.IO) { g.associateWith { huella(ctx, it, completa = true) } }
            completas.entries.filter { it.value != null }.groupBy({ it.value }, { it.key }).values.filter { it.size > 1 }.forEach { iguales ->
                val mejor = iguales.sortedWith(
                    compareByDescending<Medio> { it.rutaRelativa.startsWith("DCIM/", true) }
                        .thenBy { tieneSufijo(it.nombre) }
                        .thenBy { it.modificado }
                ).first()
                grupos += Grupo(Criterio.Identicos, iguales.sortedBy { it.id != mejor.id }, mejor.id)
            }
        }
        return grupos
    }

    private fun huella(ctx: Context, m: Medio, completa: Boolean): String? = try {
        val md = MessageDigest.getInstance(if (completa) "SHA-256" else "SHA-1")
        ctx.contentResolver.openFileDescriptor(m.uri, "r")?.use { pfd ->
            FileInputStream(pfd.fileDescriptor).use { ent ->
                val buf = ByteArray(64 * 1024)
                if (completa || m.tamano <= 256 * 1024) {
                    while (true) { val n = ent.read(buf); if (n <= 0) break; md.update(buf, 0, n) }
                } else {
                    val canal = ent.channel
                    fun trozo(desde: Long) {
                        canal.position(desde)
                        var leido = 0
                        while (leido < buf.size) { val n = ent.read(buf, leido, buf.size - leido); if (n <= 0) break; leido += n }
                        md.update(buf, 0, leido)
                    }
                    trozo(0); trozo(m.tamano / 2); trozo((m.tamano - buf.size).coerceAtLeast(0))
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }
        }
    } catch (_: Exception) { null }

    // ───────────────────────── Fotos parecidas ─────────────────────────

    private const val SIN_HUELLA = Long.MIN_VALUE

    /**
     * Huella de diferencias (dHash) de 64 bits sobre la miniatura: compara el brillo de cada píxel con el de al lado.
     * Dos fotos con pocas diferencias de bits se ven casi iguales aunque cambie el tamaño, la calidad o el formato.
     */
    private fun dHash(ctx: Context, m: Medio): Long = try {
        val mini = ctx.contentResolver.loadThumbnail(m.uri, Size(96, 96), null)
        val chica = Bitmap.createScaledBitmap(mini, 9, 8, true)
        val px = IntArray(72)
        chica.getPixels(px, 0, 9, 0, 0, 9, 8)
        if (chica !== mini) chica.recycle()
        mini.recycle()
        val gris = IntArray(72) { i -> val c = px[i]; ((c shr 16 and 0xFF) * 299 + (c shr 8 and 0xFF) * 587 + (c and 0xFF) * 114) / 1000 }
        // Fotos de un solo color (negras, en blanco…) se parecen todas: se dejan fuera.
        if (gris.max() - gris.min() < 14) SIN_HUELLA
        else {
            var h = 0L
            var bit = 0
            for (y in 0 until 8) for (x in 0 until 8) {
                if (gris[y * 9 + x] > gris[y * 9 + x + 1]) h = h or (1L shl bit)
                bit++
            }
            h
        }
    } catch (_: Exception) { SIN_HUELLA }

    private suspend fun parecidas(ctx: Context, fotos: List<Medio>, parecido: Int, progreso: (Progreso) -> Unit): List<Grupo> {
        if (fotos.size < 2) return emptyList()
        val cache = CacheHuellas(ctx)
        val huellas = LongArray(fotos.size)
        val hecho = AtomicInteger(0)
        coroutineScope {
            fotos.indices.chunked((fotos.size / 4).coerceAtLeast(1)).map { parte ->
                async(Dispatchers.IO) {
                    for (i in parte) {
                        ensureActive()
                        val m = fotos[i]
                        huellas[i] = cache.leer(m) ?: dHash(ctx, m).also { cache.poner(m, it) }
                        val n = hecho.incrementAndGet()
                        if (n % 20 == 0 || n == fotos.size) progreso(Progreso("Mirando las fotos…", n, fotos.size))
                    }
                }
            }.awaitAll()
        }
        cache.guardar()

        val limite = when (parecido) { 0 -> 3; 2 -> 10; else -> 6 }
        // Unión de conjuntos: si A≈B y B≈C, quedan en el mismo grupo.
        val padre = IntArray(fotos.size) { it }
        fun raiz(x: Int): Int { var r = x; while (padre[r] != r) { padre[r] = padre[padre[r]]; r = padre[r] }; return r }
        val n = fotos.size
        for (i in 0 until n) {
            if (i % 200 == 0) { coroutineContext.ensureActive(); progreso(Progreso("Comparando fotos…", i, n)) }
            val hi = huellas[i]
            if (hi == SIN_HUELLA) continue
            for (j in i + 1 until n) {
                val hj = huellas[j]
                if (hj != SIN_HUELLA && java.lang.Long.bitCount(hi xor hj) <= limite) {
                    val a = raiz(i); val b = raiz(j)
                    if (a != b) padre[b] = a
                }
            }
        }
        return fotos.indices.groupBy { raiz(it) }.values.filter { it.size > 1 }.map { idx ->
            val g = idx.map { fotos[it] }
            // Se conserva la de más resolución; a igualdad, la más pesada (menos comprimida).
            val mejor = g.sortedWith(compareByDescending<Medio> { it.ancho.toLong() * it.alto }.thenByDescending { it.tamano }).first()
            Grupo(Criterio.Parecidas, g.sortedBy { it.id != mejor.id }, mejor.id)
        }
    }
}

/** Guarda las huellas de las fotos para que la segunda búsqueda sea casi instantánea. */
private class CacheHuellas(ctx: Context) {
    private val archivo = File(ctx.filesDir, "huellas.bin")
    private val mapa = ConcurrentHashMap<Long, LongArray>()   // id → [modificado, huella]
    private var cambios = false

    init {
        try {
            if (archivo.exists()) DataInputStream(archivo.inputStream().buffered()).use { ent ->
                val n = ent.readInt()
                repeat(n) { val id = ent.readLong(); mapa[id] = longArrayOf(ent.readLong(), ent.readLong()) }
            }
        } catch (_: Exception) { mapa.clear() }
    }

    fun leer(m: Medio): Long? = mapa[m.id]?.takeIf { it[0] == m.modificado }?.get(1)
    fun poner(m: Medio, h: Long) { mapa[m.id] = longArrayOf(m.modificado, h); cambios = true }

    fun guardar() {
        if (!cambios) return
        try {
            val tmp = File(archivo.path + ".tmp")
            DataOutputStream(tmp.outputStream().buffered()).use { s ->
                val copia = mapa.entries.toList()
                s.writeInt(copia.size)
                copia.forEach { (id, v) -> s.writeLong(id); s.writeLong(v[0]); s.writeLong(v[1]) }
            }
            tmp.renameTo(archivo)
        } catch (_: Exception) { }
    }
}
