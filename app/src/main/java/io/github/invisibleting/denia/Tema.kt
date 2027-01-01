package io.github.invisibleting.denia

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Quetzal Design System: cada paleta tiene primario claro/oscuro, contenedores, acento, fondos y contornos.
 * La primera es la predeterminada y debe salir de los colores del ícono de la app.
 */
class Pal(
    val id: String, val nombre: String,
    val lp: Long, val lc: Long, val dp: Long, val dc: Long,
    val accL: Long, val accD: Long,
    val bgL: Long, val bgD: Long, val sfD: Long, val olL: Long, val olD: Long,
)

val PALETAS = listOf(
    // Predeterminada de Denia: sale del fondo (rosa, violeta y azul noche).
    Pal("denia", "Denia", 0xFF7B4BB0, 0xFFF1DDF3, 0xFFE3A8D9, 0xFF5D3C6A, 0xFFC2407F, 0xFFFF9FCB,
        0xFFFDF7FC, 0xFF14142A, 0xFF211F3A, 0xFFDCCBE3, 0xFF3B3560),
    Pal("quetzal", "Quetzal", 0xFF117A8A, 0xFFD3F1F2, 0xFF63D2C6, 0xFF0E4E5C, 0xFFB38600, 0xFFF2C14E,
        0xFFF4FAFB, 0xFF070924, 0xFF10133A, 0xFFC4DADD, 0xFF2B3070),
    Pal("bosque", "Bosque", 0xFF2E7D4F, 0xFFDDF2E4, 0xFFA8DDB8, 0xFF1F5A38, 0xFFB8860B, 0xFFE0B84C,
        0xFFF6FBF7, 0xFF101713, 0xFF18211B, 0xFFC5D9CB, 0xFF3B4C41),
    Pal("atardecer", "Atardecer", 0xFFC2551F, 0xFFFFE3D4, 0xFFFFB596, 0xFF8A3A12, 0xFF8E3B6B, 0xFFF0A0C8,
        0xFFFFF8F4, 0xFF1C1310, 0xFF271B16, 0xFFE6CDBF, 0xFF55403A),
    Pal("grafito", "Grafito", 0xFF3F4850, 0xFFE2E5E8, 0xFFC5CCD2, 0xFF3A4147, 0xFF8A6A00, 0xFFE0B84C,
        0xFFF7F7F8, 0xFF121314, 0xFF1B1C1E, 0xFFD0D3D6, 0xFF45484C),
)

const val DINAMICO = "dinamico"

@Composable
fun TemaApp(paleta: String, modo: Int, contenido: @Composable () -> Unit) {
    val oscuro = when (modo) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    val ctx = LocalContext.current
    val p = PALETAS.firstOrNull { it.id == paleta } ?: PALETAS.first()
    val esquema = when {
        paleta == DINAMICO && Build.VERSION.SDK_INT >= 31 -> if (oscuro) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        oscuro -> darkColorScheme(
            primary = Color(p.dp), primaryContainer = Color(p.dc), tertiary = Color(p.accD),
            background = Color(p.bgD), surface = Color(p.bgD), surfaceContainer = Color(p.sfD), outline = Color(p.olD),
        )
        else -> lightColorScheme(
            primary = Color(p.lp), primaryContainer = Color(p.lc), tertiary = Color(p.accL),
            background = Color(p.bgL), surface = Color(p.bgL), outline = Color(p.olL),
        )
    }
    val view = LocalView.current
    if (!view.isInEditMode) SideEffect {
        val w = (view.context as Activity).window
        WindowCompat.getInsetsController(w, view).isAppearanceLightStatusBars = !oscuro
        WindowCompat.getInsetsController(w, view).isAppearanceLightNavigationBars = !oscuro
    }
    MaterialTheme(colorScheme = esquema, content = contenido)
}
