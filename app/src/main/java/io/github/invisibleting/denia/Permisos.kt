package io.github.invisibleting.denia

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

enum class Acceso { Ninguno, Parcial, Completo }

object Permisos {
    val pedir: Array<String>
        get() = when {
            Build.VERSION.SDK_INT >= 34 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
            Build.VERSION.SDK_INT == 29 -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)
            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

    private fun tiene(ctx: Context, p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

    fun acceso(ctx: Context): Acceso = when {
        Build.VERSION.SDK_INT >= 33 -> when {
            tiene(ctx, Manifest.permission.READ_MEDIA_IMAGES) && tiene(ctx, Manifest.permission.READ_MEDIA_VIDEO) -> Acceso.Completo
            tiene(ctx, Manifest.permission.READ_MEDIA_IMAGES) || tiene(ctx, Manifest.permission.READ_MEDIA_VIDEO) -> Acceso.Parcial
            Build.VERSION.SDK_INT >= 34 && tiene(ctx, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) -> Acceso.Parcial
            else -> Acceso.Ninguno
        }
        tiene(ctx, Manifest.permission.READ_EXTERNAL_STORAGE) -> Acceso.Completo
        else -> Acceso.Ninguno
    }

    fun abrirAjustesDeLaApp(ctx: Context) {
        ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** Pantalla de bienvenida que pide acceso a fotos y videos. */
@Composable
fun PantallaPermiso(alCambiar: (Acceso) -> Unit) {
    val ctx = LocalContext.current
    var intentos by remember { mutableIntStateOf(0) }
    val lanzador = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        intentos++
        alCambiar(Permisos.acceso(ctx))
    }
    val primario = MaterialTheme.colorScheme.primary
    val acento = MaterialTheme.colorScheme.tertiary
    Box(Modifier.fillMaxSize()) {
    FondoVivo(Modifier.fillMaxSize())
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.78f)))))
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        // Tres fotos en abanico
        Canvas(Modifier.size(140.dp)) {
            val w = size.width * 0.5f; val h = size.height * 0.62f
            listOf(-14f to primario.copy(alpha = 0.35f), 0f to primario.copy(alpha = 0.6f), 14f to acento).forEach { (g, col) ->
                rotate(g, Offset(size.width / 2, size.height * 0.9f)) {
                    drawRoundRect(col, Offset((size.width - w) / 2, (size.height - h) / 2), Size(w, h), CornerRadius(18f, 18f))
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("Tus recuerdos, en orden", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, color = Color.White)
        Spacer(Modifier.height(8.dp))
        Text("Denia necesita ver tus fotos y videos para mostrarlos, reproducirlos y encontrar los repetidos. Nada sale de tu teléfono.",
            style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = Color.White.copy(alpha = 0.85f))
        Spacer(Modifier.height(24.dp))
        Button(onClick = { lanzador.launch(Permisos.pedir) }) { Text("Permitir acceso") }
        if (intentos > 0) TextButton(onClick = { Permisos.abrirAjustesDeLaApp(ctx) }) { Text("Abrir ajustes de la app", color = Color.White) }
    }
    }
}
