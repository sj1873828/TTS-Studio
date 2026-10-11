package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

enum class AppTheme(
    val id: String,
    val displayName: String,
    val description: String
) {
    CURRENT("current", "Tema actual", "Predeterminado según el sistema"),
    LIGHT("light", "Tema claro", "Fondo blanco y colores limpios"),
    AMOLED("amoled", "Tema oscuro (AMOLED)", "Fondo negro puro (#000000)"),
    NORD("nord", "Nord", "Paleta ártica elegante azulada"),
    DRACULA("dracula", "Dracula", "Fondo oscuro con acentos violeta");

    companion object {
        fun fromId(id: String): AppTheme {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: CURRENT
        }
    }
}

private val DarkColorScheme = darkColorScheme(
    primary = StudioDarkPrimary,
    onPrimary = StudioDarkOnPrimary,
    primaryContainer = StudioDarkPrimaryContainer,
    onPrimaryContainer = StudioDarkOnPrimaryContainer,
    secondary = StudioDarkSecondary,
    onSecondary = StudioDarkOnSecondary,
    secondaryContainer = StudioDarkSecondaryContainer,
    onSecondaryContainer = StudioDarkOnSecondaryContainer,
    tertiary = StudioDarkTertiary,
    onTertiary = StudioDarkOnTertiary,
    tertiaryContainer = StudioDarkTertiaryContainer,
    onTertiaryContainer = StudioDarkOnTertiaryContainer,
    background = DarkBackground,
    surface = DarkSurface,
    surfaceVariant = DarkSurfaceVariant,
    onBackground = Color(0xFFF1F5F9),
    onSurface = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF94A3B8)
)

private val AmoledColorScheme = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF0369A1),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFF818CF8),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF1E1B4B),
    onSecondaryContainer = Color(0xFFE0E7FF),
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF000000),
    tertiaryContainer = Color(0xFF064E3B),
    onTertiaryContainer = Color(0xFFD1FAE5),
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceVariant = Color(0xFF121212),
    onBackground = Color(0xFFFFFFFF),
    onSurface = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFFA1A1AA),
    outline = Color(0xFF27272A),
    outlineVariant = Color(0xFF18181B)
)

private val NordColorScheme = darkColorScheme(
    primary = Color(0xFF88C0D0),
    onPrimary = Color(0xFF2E3440),
    primaryContainer = Color(0xFF434C5E),
    onPrimaryContainer = Color(0xFFECEFF4),
    secondary = Color(0xFF81A1C1),
    onSecondary = Color(0xFF2E3440),
    secondaryContainer = Color(0xFF3B4252),
    onSecondaryContainer = Color(0xFFE5E9F0),
    tertiary = Color(0xFFB48EAD),
    onTertiary = Color(0xFF2E3440),
    tertiaryContainer = Color(0xFF4C566A),
    onTertiaryContainer = Color(0xFFECEFF4),
    background = Color(0xFF2E3440),
    surface = Color(0xFF3B4252),
    surfaceVariant = Color(0xFF434C5E),
    onBackground = Color(0xFFECEFF4),
    onSurface = Color(0xFFECEFF4),
    onSurfaceVariant = Color(0xFFD8DEE9),
    outline = Color(0xFF4C566A),
    outlineVariant = Color(0xFF3B4252)
)

private val DraculaColorScheme = darkColorScheme(
    primary = Color(0xFFBD93F9),
    onPrimary = Color(0xFF282A36),
    primaryContainer = Color(0xFF6272A4),
    onPrimaryContainer = Color(0xFFF8F8F2),
    secondary = Color(0xFF50FA7B),
    onSecondary = Color(0xFF282A36),
    secondaryContainer = Color(0xFF384A3E),
    onSecondaryContainer = Color(0xFF50FA7B),
    tertiary = Color(0xFFFF79C6),
    onTertiary = Color(0xFF282A36),
    tertiaryContainer = Color(0xFF44475A),
    onTertiaryContainer = Color(0xFFF8F8F2),
    background = Color(0xFF282A36),
    surface = Color(0xFF343746),
    surfaceVariant = Color(0xFF44475A),
    onBackground = Color(0xFFF8F8F2),
    onSurface = Color(0xFFF8F8F2),
    onSurfaceVariant = Color(0xFFBFBFBF),
    outline = Color(0xFF6272A4),
    outlineVariant = Color(0xFF44475A)
)

private val LightColorScheme = lightColorScheme(
    primary = StudioPrimary,
    onPrimary = StudioOnPrimary,
    primaryContainer = StudioPrimaryContainer,
    onPrimaryContainer = StudioOnPrimaryContainer,
    secondary = StudioSecondary,
    onSecondary = StudioOnSecondary,
    secondaryContainer = StudioSecondaryContainer,
    onSecondaryContainer = StudioOnSecondaryContainer,
    tertiary = StudioTertiary,
    onTertiary = StudioOnTertiary,
    tertiaryContainer = StudioTertiaryContainer,
    onTertiaryContainer = StudioOnTertiaryContainer,
    background = LightBackground,
    surface = LightSurface,
    surfaceVariant = LightSurfaceVariant,
    onBackground = Color(0xFF0F172A),
    onSurface = Color(0xFF0F172A),
    onSurfaceVariant = Color(0xFF475569)
)

@Composable
fun MyApplicationTheme(
    appTheme: AppTheme = AppTheme.CURRENT,
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemInDark = isSystemInDarkTheme()
    val colorScheme = when (appTheme) {
        AppTheme.CURRENT -> {
            if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val context = LocalContext.current
                if (systemInDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else if (systemInDark) DarkColorScheme else LightColorScheme
        }
        AppTheme.LIGHT -> LightColorScheme
        AppTheme.AMOLED -> AmoledColorScheme
        AppTheme.NORD -> NordColorScheme
        AppTheme.DRACULA -> DraculaColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
