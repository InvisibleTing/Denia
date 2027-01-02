package io.github.invisibleting.denia

import androidx.compose.runtime.getValue

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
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
    // Predeterminada de Remi: rosa del cabello y violeta del vestido.
    Pal("denia", "Remi", 0xFFA43C86, 0xFFFAD8EC, 0xFFF4A9D6, 0xFF6A3A6E, 0xFF7B4BB0, 0xFFC7B3FF,
        0xFFFDF6FB, 0xFF17122A, 0xFF231B38, 0xFFE6CBDD, 0xFF40345E),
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

/** Letra de Remi: Nunito (redondeada). Se baja al compilar con tools/fuentes.sh. */
val NUNITO = FontFamily(
    Font(R.font.nunito_regular, FontWeight.Normal), Font(R.font.nunito_medium, FontWeight.Medium), Font(R.font.nunito_semibold, FontWeight.SemiBold),
    Font(R.font.nunito_bold, FontWeight.Bold), Font(R.font.nunito_extrabold, FontWeight.ExtraBold), Font(R.font.nunito_black, FontWeight.Black),
)

private fun TextStyle.n(peso: FontWeight? = null) = copy(fontFamily = NUNITO, fontWeight = peso ?: fontWeight)

val TIPOGRAFIA = Typography().let { b ->
    Typography(
        displayLarge = b.displayLarge.n(FontWeight.ExtraBold), displayMedium = b.displayMedium.n(FontWeight.ExtraBold), displaySmall = b.displaySmall.n(FontWeight.ExtraBold),
        headlineLarge = b.headlineLarge.n(FontWeight.ExtraBold), headlineMedium = b.headlineMedium.n(FontWeight.ExtraBold), headlineSmall = b.headlineSmall.n(FontWeight.Bold),
        titleLarge = b.titleLarge.n(FontWeight.Bold), titleMedium = b.titleMedium.n(FontWeight.Bold), titleSmall = b.titleSmall.n(FontWeight.Bold),
        bodyLarge = b.bodyLarge.n(), bodyMedium = b.bodyMedium.n(), bodySmall = b.bodySmall.n(),
        labelLarge = b.labelLarge.n(FontWeight.SemiBold), labelMedium = b.labelMedium.n(FontWeight.SemiBold), labelSmall = b.labelSmall.n(FontWeight.SemiBold),
    )
}

/** Colores del «cristal»: paneles translúcidos sobre el fondo desenfocado. */
class Vidrio(val oscuro: Boolean, val relleno: Color, val rellenoFuerte: Color, val borde: Brush, val velo: Color, val texto: Color, val textoSuave: Color)

val LocalVidrio = staticCompositionLocalOf {
    Vidrio(true, Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.14f),
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.05f))),
        Color.Black.copy(alpha = 0.5f), Color(0xFFF4EEFF), Color(0xFFCBC3E0))
}

@Composable
fun TemaApp(paleta: String, modo: Int, contenido: @Composable () -> Unit) {
    // Modo 3 «según la hora»: se revisa cada minuto.
    val hora by androidx.compose.runtime.produceState(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY), modo) {
        while (modo == 3) { kotlinx.coroutines.delay(60_000); value = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
    }
    val oscuro = when (modo) { 1 -> false; 2 -> true; 3 -> hora !in 6..17; else -> isSystemInDarkTheme() }
    val ctx = LocalContext.current
    val p = PALETAS.firstOrNull { it.id == paleta } ?: PALETAS.first()
    // Base: la paleta (o Material You), y encima las superficies de cristal.
    val base = when {
        paleta == DINAMICO && Build.VERSION.SDK_INT >= 31 -> if (oscuro) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        oscuro -> darkColorScheme(primary = Color(p.dp), primaryContainer = Color(p.dc), tertiary = Color(p.accD))
        else -> lightColorScheme(primary = Color(p.lp), primaryContainer = Color(p.lc), tertiary = Color(p.accL))
    }
    val esquema = if (oscuro) base.copy(
        onPrimary = Color(0xFF1E1030),
        primaryContainer = base.primaryContainer.copy(alpha = 0.75f), onPrimaryContainer = Color.White,
        secondaryContainer = base.primary.copy(alpha = 0.24f), onSecondaryContainer = Color.White,
        background = Color.Transparent, surface = Color.Transparent,
        onBackground = Color(0xFFF4EEFF), onSurface = Color(0xFFF4EEFF), onSurfaceVariant = Color(0xFFCBC3E0),
        surfaceVariant = Color.White.copy(alpha = 0.10f),
        surfaceContainerLowest = Color.White.copy(alpha = 0.04f),
        surfaceContainerLow = Color(0xF51A1630), surfaceContainer = Color(0xF21E1A37),
        surfaceContainerHigh = Color(0xF7231E3F), surfaceContainerHighest = Color.White.copy(alpha = 0.10f),
        outline = Color.White.copy(alpha = 0.30f), outlineVariant = Color.White.copy(alpha = 0.12f),
    ) else base.copy(
        secondaryContainer = base.primary.copy(alpha = 0.16f),
        background = Color.Transparent, surface = Color.Transparent,
        onBackground = Color(0xFF1E1530), onSurface = Color(0xFF1E1530), onSurfaceVariant = Color(0xFF50476A),
        surfaceVariant = Color.White.copy(alpha = 0.55f),
        surfaceContainerLowest = Color.White.copy(alpha = 0.35f),
        surfaceContainerLow = Color(0xFAFBF8FF), surfaceContainer = Color(0xF7FBF7FF),
        surfaceContainerHigh = Color(0xFAFFFFFF), surfaceContainerHighest = Color.White.copy(alpha = 0.55f),
        outline = Color.Black.copy(alpha = 0.22f), outlineVariant = Color.Black.copy(alpha = 0.10f),
    )
    val vidrio = if (oscuro) Vidrio(true, Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.14f),
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.05f))),
        Color(p.bgD).copy(alpha = 0.62f), Color(0xFFF4EEFF), Color(0xFFCBC3E0))
    else Vidrio(false, Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.75f),
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.9f), Color.White.copy(alpha = 0.35f))),
        Color.White.copy(alpha = 0.55f), Color(0xFF1E1530), Color(0xFF50476A))
    val view = LocalView.current
    if (!view.isInEditMode) SideEffect {
        val w = (view.context as Activity).window
        WindowCompat.getInsetsController(w, view).isAppearanceLightStatusBars = !oscuro
        WindowCompat.getInsetsController(w, view).isAppearanceLightNavigationBars = !oscuro
    }
    SideEffect { FondoDenia.oscuroActual = oscuro }
        CompositionLocalProvider(LocalVidrio provides vidrio, androidx.compose.material3.LocalContentColor provides esquema.onSurface) {
        MaterialTheme(colorScheme = esquema, typography = TIPOGRAFIA, content = contenido)
    }
}
