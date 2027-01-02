package io.github.invisibleting.denia

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import coil.compose.AsyncImage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween

enum class Filtro(val titulo: String) { Todo("Todo"), Fotos("Fotos"), Videos("Videos"), Favoritos("Favoritos") }

fun List<Medio>.filtrar(f: Filtro) = when (f) {
    Filtro.Todo -> this
    Filtro.Fotos -> filter { !it.esVideo }
    Filtro.Videos -> filter { it.esVideo }
    Filtro.Favoritos -> filter { it.favorito }
}

/** Estado de la interfaz compartido: la barra inferior se esconde mientras hay una selección. */
object Interfaz {
    var seleccionando by mutableStateOf(false)
    /** Dónde se tocó la última miniatura (en la ventana): el visor crece desde ahí. */
    var origen by mutableStateOf(androidx.compose.ui.geometry.Offset.Unspecified)
    /** Modo limpio: solo el fondo y el botón de Remi; al tocarlo aparecen la cortina y la barra. */
    var limpio by mutableStateOf(true)
}

/** Estado de la cortina de Fotos, para que el botón de Remi y otros puedan moverla. */
object Cortina {
    /** 0 = arriba (solo fotos), 1 = a media pantalla, 2 = escondida (modo limpio). */
    var pedir by mutableStateOf<Int?>(null)
}

/**
 * Fotos: el fondo vivo ocupa toda la pantalla y las fotos van en una «cortina» de cristal.
 * Se arrastra hacia abajo para ver a Remi completa o hacia arriba para ver solo las fotos.
 */
@Composable
fun PantallaFotos(abrirVisor: (List<Medio>, Int) -> Unit, cambiarFondo: () -> Unit, alDiaNoche: () -> Unit) {
    val todos by Galeria.medios.collectAsState()
    val cargando by Galeria.cargando.collectAsState()
    var filtro by rememberSaveable { mutableStateOf(Filtro.Todo) }
    var columnas by remember { mutableIntStateOf(Prefs.columnas) }
    val lista = remember(todos, filtro) { todos.filtrar(filtro) }
    val recuerdos = remember(todos) { calcularRecuerdos(todos) }
    val nFotos = remember(todos) { todos.count { !it.esVideo } }
    val nVideos = todos.size - nFotos
    val cambiarColumnas = { columnas = if (columnas >= 6) 2 else columnas + 1; Prefs.columnas = columnas }
    val scope = rememberCoroutineScope()
    val dens = LocalDensity.current
    val oscuro = LocalVidrio.current.oscuro

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val altoTotal = constraints.maxHeight.toFloat()
        val anchoTotal = constraints.maxWidth
        val arriba = WindowInsets.statusBars.getTop(dens).toFloat()
        val medio = altoTotal * 0.42f
        val abajo = altoTotal + with(dens) { 30.dp.toPx() }   // escondida del todo (modo limpio), sombra incluida
        val anclas = remember(altoTotal) { listOf(arriba, medio, abajo) }
        var pos by remember(altoTotal) { mutableFloatStateOf(if (Interfaz.limpio) abajo else medio) }
        var animacion by remember { mutableStateOf<Job?>(null) }

        fun irA(destino: Float, velocidad: Float = 0f) {
            animacion?.cancel()
            if (destino >= abajo - 1f) Interfaz.limpio = true   // bajarla del todo = modo limpio
            animacion = scope.launch {
                animate(pos, destino, velocidad, spring(dampingRatio = 0.82f, stiffness = 320f)) { v, _ -> pos = v }
            }
        }
        fun asentar(vel: Float) {
            val destino = when {
                vel < -900f -> anclas.lastOrNull { it < pos - 1f } ?: arriba
                vel > 900f -> anclas.firstOrNull { it > pos + 1f } ?: abajo
                else -> anclas.minBy { kotlin.math.abs(it - pos) }
            }
            irA(destino, vel)
        }
        val conexion = remember(anclas) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (available.y < 0 && pos > arriba) {       // el dedo sube: primero sube la cortina
                        animacion?.cancel()
                        val nuevo = (pos + available.y).coerceAtLeast(arriba)
                        val usado = nuevo - pos
                        pos = nuevo
                        return Offset(0f, usado)
                    }
                    return Offset.Zero
                }
                @Suppress("DEPRECATION")
                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    if (available.y > 0 && source == NestedScrollSource.Drag) {   // la lista ya está arriba: baja la cortina
                        animacion?.cancel()
                        val nuevo = (pos + available.y).coerceAtMost(abajo)
                        val usado = nuevo - pos
                        pos = nuevo
                        return Offset(0f, usado)
                    }
                    return Offset.Zero
                }
                override suspend fun onPreFling(available: Velocity): Velocity {
                    if (pos > arriba + 0.5f && anclas.none { kotlin.math.abs(it - pos) < 0.5f }) { asentar(available.y); return available }
                    if (pos > arriba + 0.5f && available.y < 0) { asentar(available.y); return available }
                    return Velocity.Zero
                }
            }
        }
        // Al seleccionar, la cortina sube para que se vea la barra de acciones.
        LaunchedEffect(Interfaz.seleccionando) { if (Interfaz.seleccionando) irA(arriba) }
        LaunchedEffect(Interfaz.limpio) {
            if (Interfaz.limpio) { if (pos < abajo - 1f) irA(abajo) }
            else if (pos > medio + 1f) irA(medio)
        }
        LaunchedEffect(Cortina.pedir) { Cortina.pedir?.let { irA(anclas[it]); Cortina.pedir = null } }

        // 1) El fondo, a pantalla completa y nítido.
        FondoVivo(Modifier.fillMaxSize(), intensidad = 1f)
        // Sombra arriba para que la hora y la batería se lean aunque el fondo sea claro.
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.5f), 0.07f to Color.Black.copy(alpha = 0.22f), 0.16f to Color.Transparent,
            0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.35f))))

        // 2) Saludo pequeño arriba a la izquierda, para que no tape el dibujo; se desvanece al subir la cortina.
        val sombra = Shadow(Color.Black.copy(alpha = 0.75f), Offset(0f, 2f), 12f)
        Column(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(start = 20.dp, top = 8.dp)
            .graphicsLayer { alpha = ((pos - arriba) / (medio - arriba)).coerceIn(0f, 1f) }) {
            Text(saludo(), color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelLarge.copy(shadow = sombra))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(androidx.compose.ui.res.stringResource(R.string.app_name), color = Color.White, fontSize = 28.sp,
                    style = MaterialTheme.typography.titleLarge.copy(shadow = sombra, fontWeight = FontWeight.Black))
                Destello(Modifier.padding(start = 4.dp, bottom = 12.dp), tam = 13.dp, gira = true, colores = listOf(Color.White, Color(0xFFFFC6EC)))
            }
        }
        Row(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(10.dp)
            .graphicsLayer { alpha = ((pos - arriba) / (medio - arriba)).coerceIn(0f, 1f) },
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotonVidrio(if (LocalVidrio.current.oscuro) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                if (LocalVidrio.current.oscuro) "Cambiar a día" else "Cambiar a noche", color = Color.White) { alDiaNoche() }
            BotonVidrio(Icons.Rounded.Wallpaper, "Cambiar fondo", color = Color.White) { cambiarFondo() }
            BotonVidrio(if (Interfaz.limpio) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                "Ver el fondo", color = Color.White) { if (Interfaz.limpio) Interfaz.limpio = false else irA(abajo) }
        }

        // 3) La cortina de cristal con las fotos.
        val altoCortina = with(dens) { (altoTotal - arriba).toDp() }
        Box(Modifier
            .offset { IntOffset(0, pos.roundToInt()) }
            .fillMaxWidth().height(altoCortina)
            .shadow(24.dp, RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp), ambientColor = Color.Black, spotColor = Color.Black)
            .clip(RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp))
            .nestedScroll(conexion)
            .draggable(rememberDraggableState { d -> animacion?.cancel(); pos = (pos + d).coerceIn(arriba, abajo) }, Orientation.Vertical,
                onDragStopped = { v -> asentar(v) })) {
            // Cristal esmerilado: la versión borrosa del fondo, alineada con la pantalla.
            Box(Modifier.fillMaxSize().layout { m, c ->
                val pl = m.measure(Constraints.fixed(anchoTotal, altoTotal.roundToInt()))
                layout(c.maxWidth, c.maxHeight) { pl.place(0, -pos.roundToInt()) }
            }) { FondoApp(Modifier.fillMaxSize()) }
            // Tinte según el fondo: morado profundo con Noche, rosado con Ángel/Cielo (o lechoso en modo claro).
            val arteClaro = FondoDenia.efectivo.id != NOCHE.id
            Box(Modifier.fillMaxSize().background(when {
                oscuro && arteClaro -> Color(0xC22A1436)
                oscuro -> Color(0x8C110C24)
                arteClaro -> Color(0xA6FFF2F8)
                else -> Color(0x99F6F0FF)
            }))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent))))

            ZonaSeleccionable(
                lista = lista,
                columnas = columnas,
                titulo = "Fotos",
                subtitulo = null,
                alVolver = null,
                extra = {},
                filtros = {},
                vacio = {
                    if (cargando) CargaEstrella()
                    else Text(if (filtro == Filtro.Todo) "No hay fotos ni videos todavía" else "Nada en «${filtro.titulo}»",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                abrirVisor = abrirVisor,
                encabezadoPropio = {
                    // La cabecera se arrastra directo (además de la lista): así siempre mueve la cortina.
                    Column(Modifier.fillMaxWidth().draggable(rememberDraggableState { d -> animacion?.cancel(); pos = (pos + d).coerceIn(arriba, abajo) },
                        Orientation.Vertical, onDragStopped = { v -> asentar(v) })) {
                        // Asa para arrastrar
                        Box(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(44.dp, 5.dp).clip(RoundedCornerShape(50)).background(degradadoMarca()))
                        }
                        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 4.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Tu galería", style = MaterialTheme.typography.headlineSmall.copy(brush = degradadoMarca(), fontWeight = FontWeight.ExtraBold))
                                    Destello(Modifier.padding(start = 6.dp, bottom = 10.dp), tam = 12.dp, gira = true)
                                }
                                if (todos.isNotEmpty()) Text("$nFotos fotos · $nVideos videos", style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            BotonVidrio(Icons.Rounded.GridView, "Cambiar tamaño") { cambiarColumnas() }
                        }
                        if (filtro == Filtro.Todo && recuerdos.isNotEmpty()) FilaRecuerdos(recuerdos, abrirVisor)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FichaVidrio("Todo", filtro == Filtro.Todo, Icons.Rounded.PhotoLibrary) { filtro = Filtro.Todo }
                            FichaVidrio("Fotos", filtro == Filtro.Fotos, Icons.Rounded.Image) { filtro = Filtro.Fotos }
                            FichaVidrio("Videos", filtro == Filtro.Videos, Icons.Rounded.PlayCircle) { filtro = Filtro.Videos }
                            FichaVidrio("Favoritos", filtro == Filtro.Favoritos, Icons.Rounded.Favorite) { filtro = Filtro.Favoritos }
                        }
                    }
                },
            )
        }
    }
}

private fun saludo(): String = when (java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Buenos días"
    in 12..18 -> "Buenas tardes"
    else -> "Buenas noches"
}

/** Un recuerdo del carrusel: «Hace 1 año», «Este mes», «Favoritos»… */
class Recuerdo(val titulo: String, val detalle: String, val medios: List<Medio>)

private val ES_REC = java.util.Locale("es")

/** Arma los recuerdos: un día como hoy en años pasados, lo reciente, los favoritos y un mes al azar (cambia cada día). */
fun calcularRecuerdos(todos: List<Medio>): List<Recuerdo> {
    if (todos.isEmpty()) return emptyList()
    val out = ArrayList<Recuerdo>()
    val hoy = java.util.Calendar.getInstance()
    val anio = hoy.get(java.util.Calendar.YEAR)
    val c = java.util.Calendar.getInstance()
    // Un día como hoy (±3 días) en años anteriores
    val porAnio = HashMap<Int, MutableList<Medio>>()
    for (m in todos) {
        if (m.fecha <= 0) continue
        c.timeInMillis = m.fecha
        val a = c.get(java.util.Calendar.YEAR)
        if (a >= anio) continue
        c.set(java.util.Calendar.YEAR, anio)
        val dif = kotlin.math.abs(c.get(java.util.Calendar.DAY_OF_YEAR) - hoy.get(java.util.Calendar.DAY_OF_YEAR))
        if (dif <= 3 || dif >= 362) porAnio.getOrPut(a) { ArrayList() } += m
    }
    porAnio.keys.sortedDescending().forEach { a ->
        val n = anio - a
        out += Recuerdo(if (n == 1) "Hace 1 año" else "Hace $n años", "Un día como hoy · $a", porAnio[a]!!)
    }
    val mes = System.currentTimeMillis() - 30L * 24 * 3600 * 1000
    todos.filter { it.fecha >= mes }.takeIf { it.size >= 4 }?.let { out += Recuerdo("Este mes", "${it.size} recuerdos", it) }
    todos.filter { it.favorito }.takeIf { it.isNotEmpty() }?.let { out += Recuerdo("Favoritos", "${it.size} guardados", it) }
    // Un mes al azar del pasado (el mismo durante todo el día)
    val meses = todos.filter { it.fecha in 1 until mes }.groupBy { c.timeInMillis = it.fecha; c.get(java.util.Calendar.YEAR) * 12 + c.get(java.util.Calendar.MONTH) }
        .filterValues { it.size >= 6 }
    if (meses.isNotEmpty()) {
        val clave = meses.keys.sorted()[kotlin.random.Random(anio * 1000 + hoy.get(java.util.Calendar.DAY_OF_YEAR)).nextInt(meses.size)]
        val l = meses[clave]!!
        c.timeInMillis = l.first().fecha
        val nombre = java.text.SimpleDateFormat("MMMM yyyy", ES_REC).format(c.time).replaceFirstChar { it.uppercase() }
        out += Recuerdo(nombre, "Vuelve a ese mes", l)
    }
    return out
}

/** Carrusel de recuerdos: tarjetas altas que entran escalonadas. */
@Composable
private fun FilaRecuerdos(recuerdos: List<Recuerdo>, abrirVisor: (List<Medio>, Int) -> Unit) {
    TituloEstrella("Recuerdos", Modifier.padding(start = 14.dp).offset(y = (-6).dp))
    LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        itemsIndexed(recuerdos, key = { _, r -> r.titulo }) { i, r ->
            val entrada = remember { Animatable(0f) }
            LaunchedEffect(Unit) { delay(70L * i); entrada.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 260f)) }
            val portada = remember(r) {
                r.medios.firstOrNull { !it.esVideo && !esCaptura(it) } ?: r.medios.firstOrNull { !it.esVideo } ?: r.medios.first()
            }
            // Zoom lento de la foto (efecto «Ken Burns»), cada tarjeta a su ritmo.
            val zoom by rememberInfiniteTransition(label = "zoom").animateFloat(1f, 1.14f,
                infiniteRepeatable(tween(7000 + i * 900, easing = LinearEasing), RepeatMode.Reverse), label = "z")
            Box(Modifier.graphicsLayer { alpha = entrada.value.coerceIn(0f, 1f); translationY = (1f - entrada.value) * 60f }
                .size(96.dp, 128.dp).tocable { abrirVisor(r.medios, 0) }
                .clip(RoundedCornerShape(22.dp)).border(1.dp, LocalVidrio.current.borde, RoundedCornerShape(22.dp))) {
                AsyncImage(Miniatura(portada, 320), r.titulo, Modifier.fillMaxSize().graphicsLayer {
                    scaleX = zoom; scaleY = zoom; translationX = (zoom - 1f) * 40f * (if (i % 2 == 0) 1 else -1) }, contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.78f))))
                Destello(Modifier.align(Alignment.TopStart).padding(10.dp), tam = 14.dp, colores = listOf(Color.White, Color(0xFFFFC6EC)))
                Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
                    Text(r.titulo, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, lineHeight = 15.sp)
                    Text(r.detalle, color = Color.White.copy(alpha = 0.8f), fontSize = 10.sp, maxLines = 1)
                }
            }
        }
    }
}

/**
 * Cabecera + cuadrícula con selección múltiple (compartir, favoritos, copiar, mover, eliminar).
 * La usan la línea de tiempo y cada álbum.
 */
@Composable
fun ZonaSeleccionable(
    lista: List<Medio>,
    columnas: Int,
    titulo: String,
    subtitulo: String?,
    alVolver: (() -> Unit)?,
    extra: @Composable () -> Unit,
    filtros: @Composable () -> Unit,
    vacio: @Composable () -> Unit,
    abrirVisor: (List<Medio>, Int) -> Unit,
    agrupar: Boolean = true,
    encabezadoPropio: (@Composable () -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val acciones = rememberAcciones()
    val estado = rememberLazyGridState()
    var seleccion by remember { mutableStateOf(setOf<Long>()) }
    var destino by remember { mutableStateOf<Boolean?>(null) }     // true = mover, false = copiar
    var confirmar by remember { mutableStateOf(false) }
    // Si algo desaparece (borrado), se quita también de la selección.
    val ids = remember(lista) { lista.mapTo(HashSet()) { it.id } }
    LaunchedEffect(ids) { if (seleccion.any { it !in ids }) seleccion = seleccion.filter { it in ids }.toSet() }
    BackHandler(enabled = seleccion.isNotEmpty()) { seleccion = emptySet() }
    LaunchedEffect(seleccion.isNotEmpty()) { Interfaz.seleccionando = seleccion.isNotEmpty() }
    DisposableEffect(Unit) { onDispose { Interfaz.seleccionando = false } }
    val elegidos = { lista.filter { it.id in seleccion } }

    val encabezado: @Composable () -> Unit = {
        Column {
            if (encabezadoPropio != null) encabezadoPropio()
            else {
                EncabezadoVidrio(titulo, subtitulo) {
                    if (alVolver != null) BotonVidrio(Icons.AutoMirrored.Rounded.ArrowBack, "Volver", Modifier.padding(end = 8.dp)) { alVolver() }
                    extra()
                }
                filtros()
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (lista.isEmpty()) Column(Modifier.fillMaxSize()) {
            encabezado()
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { vacio() }
        } else CuadriculaMedios(
            medios = lista,
            columnas = columnas,
            seleccion = seleccion,
            agrupar = agrupar,
            estado = estado,
            encabezado = encabezado,
            relleno = PaddingValues(start = 4.dp, end = 4.dp, bottom = 120.dp),
            alTocar = { i ->
                val m = lista[i]
                if (seleccion.isNotEmpty()) seleccion = if (m.id in seleccion) seleccion - m.id else seleccion + m.id
                else abrirVisor(lista, i)
            },
            alMantener = { i -> seleccion = seleccion + lista[i].id },
            alSeleccionarGrupo = { g -> seleccion = if (seleccion.containsAll(g)) seleccion - g.toSet() else seleccion + g },
        )

        // Selección: cabecera arriba y acciones abajo, de cristal.
        AnimatedVisibility(seleccion.isNotEmpty(), enter = fadeIn() + slideInVertically { -it }, exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter)) {
            Row(Modifier.padding(12.dp).fillMaxWidth()
                .vidrio(RoundedCornerShape(26.dp), fuerte = true)
                .background(if (LocalVidrio.current.oscuro) Color(0xCC15122A) else Color(0xCCFFFFFF))
                .padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).clickable { seleccion = emptySet() }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Close, "Cancelar") }
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text("${seleccion.size} elegidos", fontWeight = FontWeight.SemiBold)
                    Text(tamanoLegible(lista.filter { it.id in seleccion }.sumOf { it.tamano }), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box(Modifier.size(44.dp).clip(CircleShape).clickable { seleccion = if (seleccion.size == lista.size) emptySet() else ids }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.SelectAll, "Elegir todo")
                }
            }
        }
        AnimatedVisibility(seleccion.isNotEmpty(), enter = fadeIn() + slideInVertically { it }, exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)) {
            Row(Modifier.navigationBarsPadding().padding(14.dp).fillMaxWidth().vidrio(RoundedCornerShape(30.dp), fuerte = true)
                .background(if (LocalVidrio.current.oscuro) Color(0xCC15122A) else Color(0xCCFFFFFF)).padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly) {
                AccionBarra(Icons.Rounded.Share, "Compartir") { acciones.compartir(elegidos()) }
                AccionBarra(Icons.Rounded.Favorite, "Favorito") { val e = elegidos(); acciones.favorito(e, !e.all { it.favorito }) { seleccion = emptySet() } }
                AccionBarra(Icons.Rounded.ContentCopy, "Copiar") { destino = false }
                AccionBarra(Icons.AutoMirrored.Rounded.DriveFileMove, "Mover") { destino = true }
                AccionBarra(Icons.Rounded.Delete, "Eliminar") {
                    if (Prefs.confirmarEliminar) confirmar = true else acciones.eliminar(elegidos()) { if (it) seleccion = emptySet() }
                }
            }
        }
    }

    destino?.let { mover ->
        DialogoDestino(if (mover) "Mover ${seleccion.size} a…" else "Copiar ${seleccion.size} a…", alCancelar = { destino = null }) { carpeta ->
            copiarMedios(ctx, elegidos(), carpeta, mover) { seleccion = emptySet() }
            destino = null
        }
    }
    if (confirmar) AlertDialog(onDismissRequest = { confirmar = false },
        title = { Text("¿Eliminar ${seleccion.size}?") },
        text = { Text(if (Prefs.usarPapelera && android.os.Build.VERSION.SDK_INT >= 30) "Irán a la papelera: puedes recuperarlos durante 30 días." else "Se borrarán para siempre.") },
        confirmButton = { TextButton(onClick = { confirmar = false; acciones.eliminar(elegidos()) { if (it) seleccion = emptySet() } }) { Text("Eliminar") } },
        dismissButton = { TextButton(onClick = { confirmar = false }) { Text("Cancelar") } })
}

@Composable
fun AccionBarra(icono: ImageVector, texto: String, color: Color = MaterialTheme.colorScheme.onSurface, alTocar: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(18.dp)).clickable(onClick = alTocar).padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icono, texto, tint = color, modifier = Modifier.size(22.dp))
        Text(texto, fontSize = 11.sp, color = color, modifier = Modifier.padding(top = 2.dp))
    }
}

/** ¿Es una captura de pantalla o de la propia Remi? (para no usarla de portada) */
fun esCaptura(m: Medio): Boolean {
    val n = (m.nombre + " " + m.carpeta).lowercase()
    return listOf("screenshot", "captura", "screen", "remi", "denia").any { it in n }
}
