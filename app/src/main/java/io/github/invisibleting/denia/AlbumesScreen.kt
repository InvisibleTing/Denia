package io.github.invisibleting.denia

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

private val ORDENES = listOf("Más recientes", "Nombre", "Cantidad", "Tamaño")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaAlbumes(abrirAlbum: (Album) -> Unit) {
    val todos by Galeria.medios.collectAsState()
    var orden by remember { mutableIntStateOf(Prefs.ordenAlbumes) }
    var menu by remember { mutableStateOf(false) }
    val albumes = remember(todos, orden) { Galeria.albumes(todos, orden) }
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Column {
                Text("Álbumes", fontWeight = FontWeight.Bold)
                Text("${albumes.size} carpetas", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } },
            actions = {
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.AutoMirrored.Filled.Sort, "Ordenar") }
                    DropdownMenu(menu, { menu = false }) {
                        ORDENES.forEachIndexed { i, n ->
                            DropdownMenuItem(text = { Text(n) }, onClick = { orden = i; Prefs.ordenAlbumes = i; menu = false },
                                trailingIcon = { if (i == orden) Icon(Icons.Filled.Check, null) })
                        }
                    }
                }
            },
        )
        if (albumes.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Sin álbumes", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else LazyVerticalGrid(
            columns = GridCells.Adaptive(160.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(albumes, key = { it.id }) { a -> TarjetaAlbum(a) { abrirAlbum(a) } }
        }
    }
}

@Composable
private fun TarjetaAlbum(a: Album, alTocar: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(22.dp)).clickable(onClick = alTocar)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            AsyncImage(Miniatura(a.portada, 512), a.nombre, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            // Velo inferior para que el número se lea sobre cualquier foto
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.6f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f))))
            Text(if (a.videos > 0) "${a.cantidad} · ${a.videos} ▶" else "${a.cantidad}", color = Color.White,
                style = MaterialTheme.typography.labelLarge, modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp))
        }
        Text(a.nombre, Modifier.padding(start = 6.dp, top = 8.dp, end = 6.dp), style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(tamanoLegible(a.tamano), Modifier.padding(start = 6.dp, bottom = 4.dp), style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Contenido de un álbum: la misma cuadrícula con selección de la línea de tiempo. */
@Composable
fun PantallaAlbum(album: Album, alVolver: () -> Unit, abrirVisor: (List<Medio>, Int) -> Unit) {
    val todos by Galeria.medios.collectAsState()
    val lista = remember(todos, album.id) { todos.filter { it.carpetaId == album.id } }
    var columnas by remember { mutableIntStateOf(Prefs.columnas) }
    ZonaSeleccionable(
        lista = lista,
        columnas = columnas,
        titulo = album.nombre,
        subtitulo = "${lista.size} elementos · ${tamanoLegible(lista.sumOf { it.tamano })}",
        alVolver = alVolver,
        extra = {
            IconButton(onClick = { columnas = if (columnas >= 6) 3 else columnas + 1; Prefs.columnas = columnas }) {
                Icon(Icons.Filled.GridView, "Cambiar tamaño")
            }
        },
        filtros = {},
        vacio = { Text("Este álbum quedó vacío", color = MaterialTheme.colorScheme.onSurfaceVariant) },
        abrirVisor = abrirVisor,
    )
}
