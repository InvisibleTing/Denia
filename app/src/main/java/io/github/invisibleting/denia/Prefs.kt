package io.github.invisibleting.denia

import android.content.Context
import android.content.SharedPreferences

/** Ajustes guardados de la app. Se inicia una vez en MainActivity. */
object Prefs {
    private lateinit var sp: SharedPreferences
    fun init(ctx: Context) { if (!::sp.isInitialized) sp = ctx.getSharedPreferences("denia", Context.MODE_PRIVATE) }

    var entrada: Boolean
        get() = sp.getBoolean("entrada", true)
        set(v) = sp.edit().putBoolean("entrada", v).apply()
    var paleta: String
        get() = sp.getString("paleta", PALETAS.first().id) ?: PALETAS.first().id
        set(v) = sp.edit().putString("paleta", v).apply()
    /** 0 = según el sistema, 1 = claro, 2 = oscuro. */
    var modo: Int
        get() = sp.getInt("modo", 2)   // Denia: cristal oscuro por defecto
        set(v) = sp.edit().putInt("modo", v).apply()
    /** Última versión cuyas novedades ya vio el usuario. */
    var vistas: String
        get() = sp.getString("vistas", "") ?: ""
        set(v) = sp.edit().putString("vistas", v).apply()

    /** Columnas de la cuadrícula de fotos (3 a 6). */
    var columnas: Int
        get() = sp.getInt("columnas", 4)
        set(v) = sp.edit().putInt("columnas", v).apply()
    /** 0 = recientes, 1 = nombre, 2 = cantidad, 3 = tamaño. */
    var ordenAlbumes: Int
        get() = sp.getInt("orden_albumes", 0)
        set(v) = sp.edit().putInt("orden_albumes", v).apply()
    /** true = al eliminar, va a la papelera de Android (se recupera en 30 días). */
    var usarPapelera: Boolean
        get() = sp.getBoolean("usar_papelera", true)
        set(v) = sp.edit().putBoolean("usar_papelera", v).apply()
    /** Qué tan parecidas deben ser dos fotos para agruparlas: 0 = casi idénticas, 1 = normal, 2 = flexible. */
    var parecido: Int
        get() = sp.getInt("parecido", 1)
        set(v) = sp.edit().putInt("parecido", v).apply()
    /** Reproductor: recordar dónde se quedó cada video. */
    var recordarPosicion: Boolean
        get() = sp.getBoolean("recordar_posicion", true)
        set(v) = sp.edit().putBoolean("recordar_posicion", v).apply()
    fun posicion(clave: String): Long = sp.getLong("pos_$clave", 0L)
    fun guardarPosicion(clave: String, ms: Long) { sp.edit().putLong("pos_$clave", ms).apply() }

    /** Burbujas, estrellas, brillo y paralaje sobre el fondo. */
    var fondoAnimado: Boolean
        get() = sp.getBoolean("fondo_animado", true)
        set(v) = sp.edit().putBoolean("fondo_animado", v).apply()
    /** Portada con el fondo arriba de la línea de tiempo de Fotos. */
    var portada: Boolean
        get() = sp.getBoolean("portada", true)
        set(v) = sp.edit().putBoolean("portada", v).apply()

    /** Fondo elegido: esfera, mirada, calma, de_pie o propio. */
    var fondo: String
        get() = sp.getString("fondo", "esfera") ?: "esfera"
        set(v) = sp.edit().putString("fondo", v).apply()

    /** Explorador: carpetas favoritas (una ruta por línea). */
    var favoritos: List<String>
        get() = (sp.getString("favoritos", "") ?: "").split("\n").filter { it.isNotBlank() }
        set(v) = sp.edit().putString("favoritos", v.joinToString("\n")).apply()
    var verOcultos: Boolean
        get() = sp.getBoolean("ver_ocultos", false)
        set(v) = sp.edit().putBoolean("ver_ocultos", v).apply()
    var ordenArchivos: Int
        get() = sp.getInt("orden_archivos", 0)
        set(v) = sp.edit().putInt("orden_archivos", v).apply()
    var ordenDescendente: Boolean
        get() = sp.getBoolean("orden_desc", false)
        set(v) = sp.edit().putBoolean("orden_desc", v).apply()
    var vistaCuadricula: Boolean
        get() = sp.getBoolean("vista_cuadricula", false)
        set(v) = sp.edit().putBoolean("vista_cuadricula", v).apply()

    // ── Visor ──
    var videoAuto: Boolean
        get() = sp.getBoolean("video_auto", true)
        set(v) = sp.edit().putBoolean("video_auto", v).apply()
    var videoBucle: Boolean
        get() = sp.getBoolean("video_bucle", false)
        set(v) = sp.edit().putBoolean("video_bucle", v).apply()
    var gestosVideo: Boolean
        get() = sp.getBoolean("gestos_video", true)
        set(v) = sp.edit().putBoolean("gestos_video", v).apply()
    var zoomProfundo: Boolean
        get() = sp.getBoolean("zoom_profundo", false)
        set(v) = sp.edit().putBoolean("zoom_profundo", v).apply()
    var deslizarCerrar: Boolean
        get() = sp.getBoolean("deslizar_cerrar", true)
        set(v) = sp.edit().putBoolean("deslizar_cerrar", v).apply()
    var brilloMaximo: Boolean
        get() = sp.getBoolean("brillo_maximo", false)
        set(v) = sp.edit().putBoolean("brillo_maximo", v).apply()
    var confirmarEliminar: Boolean
        get() = sp.getBoolean("confirmar_eliminar", true)
        set(v) = sp.edit().putBoolean("confirmar_eliminar", v).apply()
    var segundosPresentacion: Int
        get() = sp.getInt("seg_presentacion", 3)
        set(v) = sp.edit().putInt("seg_presentacion", v).apply()

    // ── Álbumes ──
    private fun conjunto(k: String): Set<String> = sp.getStringSet(k, emptySet())?.toSet() ?: emptySet()
    private fun guardar(k: String, v: Set<String>) = sp.edit().putStringSet(k, v).apply()
    var ancladas: Set<String>
        get() = conjunto("ancladas")
        set(v) = guardar("ancladas", v)
    var excluidas: Set<String>
        get() = conjunto("excluidas")
        set(v) = guardar("excluidas", v)
    var bloqueadas: Set<String>
        get() = conjunto("bloqueadas")
        set(v) = guardar("bloqueadas", v)
    /** Carpetas escondidas con .nomedia (se guardan sus rutas para poder mostrarlas de nuevo). */
    var ocultas: Set<String>
        get() = conjunto("ocultas")
        set(v) = guardar("ocultas", v)
    fun portada(album: Long): Long = sp.getLong("portada_$album", -1L)
    fun guardarPortada(album: Long, medio: Long) { sp.edit().putLong("portada_$album", medio).apply() }

    // ── Seguridad ──
    var pinHash: String
        get() = sp.getString("pin_hash", "") ?: ""
        set(v) = sp.edit().putString("pin_hash", v).apply()
    var pinApp: Boolean
        get() = sp.getBoolean("pin_app", false)
        set(v) = sp.edit().putBoolean("pin_app", v).apply()

    internal fun int(k: String) = sp.getInt(k, 0)
    internal fun putInt(k: String, v: Int) = sp.edit().putInt(k, v).commit()   // commit: debe quedar guardado aunque la app se cierre ya
}
