package io.github.invisibleting.denia

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Papelera de Android 11+: recuperar o borrar para siempre. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaPapelera(alVolver: () -> Unit) {
    val ctx = LocalContext.current
    val acciones = rememberAcciones()
    val galeria by Galeria.medios.collectAsState()   // cambia cuando algo entra o sale de la papelera
    var recarga by remember { mutableIntStateOf(0) }
    var lista by remember { mutableStateOf<List<Medio>?>(null) }
    var seleccion by remember { mutableStateOf(setOf<Long>()) }
    var vaciar by remember { mutableStateOf(false) }
    LaunchedEffect(recarga, galeria) {
        val l = Galeria.papelera(ctx)
        lista = l
        seleccion = seleccion.filter { id -> l.any { it.id == id } }.toSet()
    }
    BackHandler { if (seleccion.isNotEmpty()) seleccion = emptySet() else alVolver() }
    val l = lista
    val elegidos = l.orEmpty().filter { it.id in seleccion }
    val objetivo = elegidos.ifEmpty { l.orEmpty() }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            navigationIcon = { IconButton(onClick = alVolver) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver") } },
            title = { Column {
                Text("Papelera", fontWeight = FontWeight.Bold)
                if (l != null) Text(if (seleccion.isEmpty()) "${l.size} elementos · ${tamanoLegible(l.sumOf { it.tamano })}" else "${seleccion.size} elegidos",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } },
        )
        Box(Modifier.weight(1f)) {
            when {
                l == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                l.isEmpty() -> Text("La papelera está vacía", Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> CuadriculaMedios(
                    medios = l, columnas = 4, seleccion = seleccion, agrupar = false,
                    alTocar = { i -> val id = l[i].id; seleccion = if (id in seleccion) seleccion - id else seleccion + id },
                    alMantener = { i -> seleccion = seleccion + l[i].id },
                    alSeleccionarGrupo = {},
                )
            }
        }
        if (!l.isNullOrEmpty()) Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { vaciar = true }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.DeleteForever, null); Text(if (seleccion.isEmpty()) " Vaciar" else " Borrar")
            }
            Button(onClick = { acciones.recuperar(objetivo) { seleccion = emptySet(); recarga++ } }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.RestoreFromTrash, null); Text(if (seleccion.isEmpty()) " Recuperar todo" else " Recuperar")
            }
        }
    }

    if (vaciar) AlertDialog(onDismissRequest = { vaciar = false },
        title = { Text(if (seleccion.isEmpty()) "¿Vaciar la papelera?" else "¿Borrar ${seleccion.size} para siempre?") },
        text = { Text("${objetivo.size} archivos (${tamanoLegible(objetivo.sumOf { it.tamano })}) se borrarán y no se podrán recuperar.") },
        confirmButton = { TextButton(onClick = { vaciar = false; acciones.borrarParaSiempre(objetivo) { seleccion = emptySet(); recarga++ } }) { Text("Borrar para siempre") } },
        dismissButton = { TextButton(onClick = { vaciar = false }) { Text("Cancelar") } })
}
