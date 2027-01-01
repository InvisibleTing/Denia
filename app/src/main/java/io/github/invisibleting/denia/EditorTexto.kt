package io.github.invisibleting.denia

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.WrapText
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val MAX_EDITABLE = 2L * 1024 * 1024

/** Editor de texto sencillo: notas, subtítulos, configuraciones, registros… Los archivos muy grandes se abren solo para leer. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorTexto(archivo: File, alCerrar: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var texto by remember { mutableStateOf<String?>(null) }
    var original by remember { mutableStateOf("") }
    var soloLeer by remember { mutableStateOf(false) }
    var ajustar by remember { mutableStateOf(true) }
    var preguntar by remember { mutableStateOf(false) }
    LaunchedEffect(archivo) {
        val r = withContext(Dispatchers.IO) {
            try {
                if (archivo.length() > MAX_EDITABLE) {
                    soloLeer = true
                    archivo.inputStream().use { String(it.readNBytesCompat(256 * 1024)) } + "\n\n… (archivo muy grande: se muestran los primeros 256 KB)"
                } else archivo.readText()
            } catch (e: Exception) { soloLeer = true; "No se pudo leer: ${e.message}" }
        }
        original = r; texto = r
        if (!archivo.canWrite()) soloLeer = true
    }
    val cambiado = texto != null && texto != original
    fun guardar(despues: () -> Unit = {}) {
        val t = texto ?: return
        scope.launch {
            val ok = withContext(Dispatchers.IO) { try { archivo.writeText(t); true } catch (_: Exception) { false } }
            if (ok) { original = t; Archivos.avisarCambios(ctx, listOf(archivo.path)); despues() }
            Toast.makeText(ctx, if (ok) "Guardado" else "No se pudo guardar", Toast.LENGTH_SHORT).show()
        }
    }
    BackHandler { if (cambiado) preguntar = true else alCerrar() }

    Column(Modifier.fillMaxSize().imePadding()) {
        TopAppBar(
            navigationIcon = { IconButton(onClick = { if (cambiado) preguntar = true else alCerrar() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver") } },
            title = { Column {
                Text(archivo.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (soloLeer) "Solo lectura" else if (cambiado) "Sin guardar" else tamanoLegible(archivo.length()),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } },
            actions = {
                IconButton(onClick = { ajustar = !ajustar }) { Icon(Icons.AutoMirrored.Rounded.WrapText, "Ajustar líneas") }
                if (!soloLeer) IconButton(onClick = { guardar() }, enabled = cambiado) { Icon(Icons.Rounded.Save, "Guardar") }
            },
        )
        val t = texto
        if (t == null) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        else {
            val vertical = rememberScrollState()
            val horizontal = rememberScrollState()
            var mod = Modifier.fillMaxSize().verticalScroll(vertical)
            if (!ajustar) mod = mod.horizontalScroll(horizontal)
            BasicTextField(
                value = t, onValueChange = { if (!soloLeer) texto = it }, readOnly = soloLeer,
                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface, lineHeight = 19.sp),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = mod.padding(horizontal = 14.dp, vertical = 8.dp).navigationBarsPadding(),
            )
        }
    }

    if (preguntar) AlertDialog(onDismissRequest = { preguntar = false },
        title = { Text("¿Guardar los cambios?") },
        confirmButton = { TextButton(onClick = { preguntar = false; guardar { alCerrar() } }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = { preguntar = false; alCerrar() }) { Text("Descartar") } })
}

/** readNBytes llegó en Java 11 (Android 13); esta versión funciona en todos. */
private fun java.io.InputStream.readNBytesCompat(n: Int): ByteArray {
    val buf = ByteArray(n); var leido = 0
    while (leido < n) { val r = read(buf, leido, n - leido); if (r <= 0) break; leido += r }
    return buf.copyOf(leido)
}
