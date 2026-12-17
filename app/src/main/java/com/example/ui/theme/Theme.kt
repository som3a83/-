package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val MoratabiColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = Color.White,
    primaryContainer = NavySurface,
    onPrimaryContainer = GoldBright,
    secondary = GoldOnLight,
    onSecondary = Color.White,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = NavyPrimary,
    tertiary = GoldAccent,
    onTertiary = NavyPrimary,
    background = PaperBackground,
    onBackground = TextInk,
    surface = CardSurface,
    onSurface = TextInk,
    surfaceVariant = SurfaceSoft,
    onSurfaceVariant = TextMuted,
    outline = BorderSubtle,
    error = StatusAbsentFg,
    onError = Color.White,
    errorContainer = StatusAbsentBg,
    onErrorContainer = StatusAbsentFg
)

private val MoratabiShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun MoratabiTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = MoratabiColorScheme,
            typography = Typography,
            shapes = MoratabiShapes,
            content = content
        )
    }
}
