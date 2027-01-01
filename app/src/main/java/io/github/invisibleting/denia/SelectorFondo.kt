package io.github.invisibleting.denia

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.launch

/** Tira de fondos para elegir en Ajustes, con «Mi galería» para poner uno propio. */
@Composable
fun SelectorFondo() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val elegido = FondoDenia.elegido
    val version = FondoDenia.version
    var guardando by remember { mutableStateOf(false) }
    val selector = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            guardando = true
            scope.launch {
                val ok = FondoDenia.guardarPropio(ctx, uri)
                guardando = false
                if (!ok) android.widget.Toast.makeText(ctx, "No se pudo usar esa imagen", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
    val opciones = FONDOS + if (FondoDenia.hayPropio(ctx) || elegido.id == FondoDenia.propio.id) listOf(FondoDenia.propio) else emptyList()

    LazyRow(contentPadding = PaddingValues(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        item(key = "auto") {
            // Automático: mitad «Noche» y mitad «Ángel»
            TarjetaFondo("Automático", FondoDenia.automatico, { FondoDenia.elegirAutomatico() }) {
                androidx.compose.foundation.layout.Row(Modifier.fillMaxSize()) {
                    AsyncImage(ImageRequest.Builder(ctx).data(NOCHE.res).size(300).build(), null, Modifier.weight(1f).fillMaxSize(), contentScale = ContentScale.Crop)
                    AsyncImage(ImageRequest.Builder(ctx).data(ANGEL.res).size(300).build(), null, Modifier.weight(1f).fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
        }
        items(opciones, key = { it.id }) { f ->
            val modelo: Any = if (f.id == FondoDenia.propio.id)
                ImageRequest.Builder(ctx).data(FondoDenia.archivoPropio(ctx)).memoryCacheKey("fondo_propio_$version").size(300).build()
            else ImageRequest.Builder(ctx).data(f.res).size(300).build()
            TarjetaFondo(f.nombre, !FondoDenia.automatico && f.id == elegido.id, { FondoDenia.elegir(f) }) {
                AsyncImage(modelo, f.nombre, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        item(key = "galeria") {
            TarjetaFondo("Mi galería", false, { if (!guardando) selector.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                    if (guardando) CircularProgressIndicator(Modifier.size(28.dp))
                    else Icon(Icons.Rounded.AddPhotoAlternate, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                }
            }
        }
    }
}

@Composable
private fun TarjetaFondo(nombre: String, marcado: Boolean, alTocar: () -> Unit, contenido: @Composable () -> Unit) {
    val forma = RoundedCornerShape(16.dp)
    Column(Modifier.width(92.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(92.dp, 160.dp).clip(forma)
            .border(if (marcado) 3.dp else 1.dp, if (marcado) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, forma)
            .clickable(onClick = alTocar)) {
            contenido()
            if (marcado) Icon(Icons.Rounded.CheckCircle, null, tint = Color.White,
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp))
        }
        Text(nombre, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
    }
}
