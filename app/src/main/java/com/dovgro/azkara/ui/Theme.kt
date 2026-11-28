package com.dovgro.azkara.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalLayoutDirection
import com.dovgro.azkara.R

val FrankRuehl = FontFamily(
    Font(R.font.frank_ruehl_clm_medium, FontWeight.Normal),
    Font(R.font.frank_ruehl_clm_bold, FontWeight.Bold),
)
val Aharoni = FontFamily(
    Font(R.font.aharoni_clm_book, FontWeight.Normal),
    Font(R.font.aharoni_clm_bold, FontWeight.Bold),
)

private val Light = lightColorScheme(
    primary = Color(0xFF1F2A44), onPrimary = Color(0xFFF6F1E7),
    secondary = Color(0xFF8A6D2B), onSecondary = Color.White,
    background = Color(0xFFF6F1E7), onBackground = Color(0xFF1E2433),
    surface = Color(0xFFFFFBF2), onSurface = Color(0xFF1E2433),
    surfaceVariant = Color(0xFFE9E0CC), onSurfaceVariant = Color(0xFF4A4636),
    outline = Color(0xFFB9AD8C), primaryContainer = Color(0xFFDCE1F0), onPrimaryContainer = Color(0xFF1F2A44),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFD8B65C), onPrimary = Color(0xFF1B1608),
    secondary = Color(0xFFD8B65C), onSecondary = Color(0xFF1B1608),
    background = Color(0xFF12151D), onBackground = Color(0xFFECE6D6),
    surface = Color(0xFF1B2030), onSurface = Color(0xFFECE6D6),
    surfaceVariant = Color(0xFF2A3045), onSurfaceVariant = Color(0xFFCFC8B4),
    outline = Color(0xFF6E6A5A), primaryContainer = Color(0xFF2E3550), onPrimaryContainer = Color(0xFFECE6D6),
)

private fun typography(): Typography {
    val d = TextStyle(fontFamily = Aharoni, textDirection = TextDirection.Rtl)
    return Typography(
        displayLarge = d, displayMedium = d, displaySmall = d,
        headlineLarge = d.copy(fontFamily = FrankRuehl, fontWeight = FontWeight.Bold),
        headlineMedium = d.copy(fontFamily = FrankRuehl, fontWeight = FontWeight.Bold),
        headlineSmall = d.copy(fontFamily = FrankRuehl, fontWeight = FontWeight.Bold),
        titleLarge = d.copy(fontFamily = FrankRuehl, fontWeight = FontWeight.Bold, fontSize = 26.sp),
        titleMedium = d.copy(fontFamily = FrankRuehl, fontWeight = FontWeight.Bold, fontSize = 20.sp),
        titleSmall = d.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
        bodyLarge = d.copy(fontSize = 18.sp), bodyMedium = d.copy(fontSize = 16.sp), bodySmall = d.copy(fontSize = 14.sp),
        labelLarge = d.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
        labelMedium = d.copy(fontSize = 14.sp), labelSmall = d.copy(fontSize = 12.sp),
    )
}

/** The app is Hebrew: always right-to-left regardless of the phone's language. */
@Composable
fun AzkaraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = typography(),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, content = content)
    }
}
