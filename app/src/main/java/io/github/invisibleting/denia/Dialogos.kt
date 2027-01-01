package io.github.invisibleting.denia

import android.content.Context
import android.os.Environment
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.io.File
import java.security.MessageDigest

/** PIN de Denia: protege la app y las carpetas bloqueadas. Se guarda solo su huella (SHA-256 con sal). */
object Seguridad {
    var desbloqueadaSesion = false
    val carpetasAbiertas = HashSet<Long>()
    fun hayPin() = Prefs.pinHash.isNotEmpty()
    private fun huella(pin: String) = MessageDigest.getInstance("SHA-256").digest("denia:$pin".toByteArray()).joinToString("") { "%02x".format(it) }
    fun fijar(pin: String) { Prefs.pinHash = huella(pin) }
    fun verificar(pin: String) = hayPin() && huella(pin) == Prefs.pinHash
    fun quitar() { Prefs.pinHash = ""; Prefs.pinApp = false; Prefs.bloqueadas = emptySet() }
}

/**
 * Pide el PIN. Si todavía no hay PIN, pide crear uno (dos veces).
 * [alAcertar] se llama cuando el PIN es correcto o se creó.
 */
@Composable
fun DialogoPin(titulo: String, alCancelar: () -> Unit, alAcertar: () -> Unit) {
    val crear = !Seguridad.hayPin()
    var pin by remember { mutableStateOf("") }
    var primero by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = alCancelar,
        icon = { Icon(Icons.Rounded.Lock, null) },
        title = { Text(if (crear) (if (primero == null) "Crea un PIN" else "Repite el PIN") else titulo, textAlign = TextAlign.Center) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (crear && primero == null) Text("De 4 a 8 números. Lo usarás para abrir Remi y las carpetas bloqueadas.",
                    style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.padding(bottom = 10.dp))
                OutlinedTextField(pin, { if (it.length <= 8) pin = it.filter(Char::isDigit); error = null }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), isError = error != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    supportingText = { error?.let { Text(it) } })
            }
        },
        confirmButton = {
            Button(enabled = pin.length >= 4, onClick = {
                when {
                    crear && primero == null -> { primero = pin; pin = "" }
                    crear -> if (pin == primero) { Seguridad.fijar(pin); alAcertar() } else { error = "No coincide, inténtalo de nuevo"; primero = null; pin = "" }
                    Seguridad.verificar(pin) -> alAcertar()
                    else -> { error = "PIN incorrecto"; pin = "" }
                }
            }) { Text(if (crear && primero == null) "Siguiente" else "Aceptar") }
        },
        dismissButton = { TextButton(onClick = alCancelar) { Text("Cancelar") } })
}

/** Pantalla de bloqueo al abrir la app. */
@Composable
fun PantallaBloqueo(alAbrir: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        FondoApp(Modifier.fillMaxSize())
        DialogoPin("Remi está protegida", alCancelar = {}, alAcertar = { Seguridad.desbloqueadaSesion = true; alAbrir() })
    }
}

/** Elegir carpeta de destino para copiar o mover: las carpetas de la galería, y navegar por la memoria. */
@Composable
fun DialogoDestino(titulo: String, alCancelar: () -> Unit, alElegir: (File) -> Unit) {
    val ctx = LocalContext.current
    val raiz = Environment.getExternalStorageDirectory()
    var actual by remember { mutableStateOf<File?>(null) }
    var nueva by remember { mutableStateOf<String?>(null) }
    val sugeridas = remember {
        val desdeGaleria = Galeria.medios.value.mapNotNull { File(it.rutaCompleta).parentFile }.distinct()
        val fijas = listOf("DCIM/Camera", "Pictures", "Download", "Movies", "Pictures/Remi").map { File(raiz, it) }
        (fijas.filter { it.exists() || it.name == "Remi" } + desdeGaleria).distinctBy { it.path }.sortedBy { it.path.lowercase() }
    }
    val hijos = remember(actual) { actual?.listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") && !Archivos.esProtegida(it) }?.sortedBy { it.name.lowercase() }.orEmpty() }
    AlertDialog(onDismissRequest = alCancelar,
        title = { Text(titulo) },
        text = {
            Column {
                if (actual != null) Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { val a = actual!!; actual = if (a.path == raiz.path) null else a.parentFile }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Subir") }
                    Text(actual!!.path.removePrefix(raiz.path).ifBlank { "Memoria interna" }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                }
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    if (actual == null) {
                        item { FilaCarpeta("Explorar la memoria interna…", null) { actual = raiz } }
                        items(sugeridas, key = { it.path }) { f -> FilaCarpeta(f.name, f.path.removePrefix(raiz.path + "/")) { alElegir(f) } }
                    } else {
                        items(hijos, key = { it.path }) { f -> FilaCarpeta(f.name, null) { actual = f } }
                        if (hijos.isEmpty()) item { Text("Sin subcarpetas", Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
                nueva?.let { n ->
                    OutlinedTextField(n, { nueva = it }, singleLine = true, label = { Text("Nombre de la carpeta nueva") }, modifier = Modifier.padding(top = 8.dp))
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val base = actual ?: File(raiz, "Pictures")
                if (nueva == null) TextButton(onClick = { nueva = "" }) { Icon(Icons.Rounded.CreateNewFolder, null, Modifier.size(18.dp)); Text(" Nueva") }
                else TextButton(enabled = nueva!!.isNotBlank(), onClick = { alElegir(File(base, nueva!!.trim())) }) { Text("Crear y usar") }
                if (actual != null) Button(onClick = { alElegir(actual!!) }) { Text("Aquí") }
            }
        },
        dismissButton = { TextButton(onClick = alCancelar) { Text("Cancelar") } })
}

@Composable
private fun FilaCarpeta(nombre: String, detalle: String?, alTocar: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = alTocar).padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Folder, null, tint = TipoArchivo.Carpeta.color)
        Column(Modifier.padding(start = 12.dp)) {
            Text(nombre, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detalle != null) Text(detalle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Copiar o mover fotos/videos de la galería a otra carpeta (necesita el acceso a todos los archivos). */
fun copiarMedios(ctx: Context, medios: List<Medio>, destino: File, mover: Boolean, alTerminar: () -> Unit = {}) {
    if (!Archivos.accesoTotal(ctx)) {
        Toast.makeText(ctx, "Para copiar y mover, da a Remi el acceso a todos los archivos", Toast.LENGTH_LONG).show()
        Archivos.pedirAccesoTotal(ctx); return
    }
    val archivos = medios.mapNotNull { m -> m.rutaCompleta.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() } }
    Operaciones.copiarA(ctx, archivos, destino, mover, alTerminar)
}
