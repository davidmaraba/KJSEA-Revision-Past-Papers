package com.fedha.kjsearevision.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fedha.kjsearevision.domain.model.ThemeMode

// Brand palette aligned with PRD Section 8.1: Deep Blue primary + restrained Teal secondary
val DeepBlue = Color(0xFF123A63)
val DeepBlueDark = Color(0xFF0B2542)
val DeepBlueContainer = Color(0xFFD6E4F5)
val OnDeepBlueContainer = Color(0xFF081F3A)

val TealAccent = Color(0xFF0E7C70)
val TealContainer = Color(0xFFCDEEE9)
val OnTealContainer = Color(0xFF063731)

val NeutralBgLight = Color(0xFFF6F8FB)
val NeutralSurfaceLight = Color(0xFFFFFFFF)
val NeutralSurfaceVariantLight = Color(0xFFEAF0F6)
val NeutralOnSurfaceLight = Color(0xFF132030)
val NeutralOnSurfaceVariantLight = Color(0xFF4B5B6E)
val NeutralOutlineLight = Color(0xFFCBD5E1)

val ErrorRedLight = Color(0xFFB3261E)
val ErrorContainerLight = Color(0xFFFCE8E6)
val OnErrorContainerLight = Color(0xFF410E0B)

val LightColorScheme = lightColorScheme(
    primary = DeepBlue,
    onPrimary = Color.White,
    primaryContainer = DeepBlueContainer,
    onPrimaryContainer = OnDeepBlueContainer,
    secondary = TealAccent,
    onSecondary = Color.White,
    secondaryContainer = TealContainer,
    onSecondaryContainer = OnTealContainer,
    background = NeutralBgLight,
    onBackground = NeutralOnSurfaceLight,
    surface = NeutralSurfaceLight,
    onSurface = NeutralOnSurfaceLight,
    surfaceVariant = NeutralSurfaceVariantLight,
    onSurfaceVariant = NeutralOnSurfaceVariantLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF9FBFD),
    surfaceContainer = Color(0xFFF1F5F9),
    surfaceContainerHigh = Color(0xFFE9EFF6),
    surfaceContainerHighest = Color(0xFFE0E8F1),
    outline = NeutralOutlineLight,
    outlineVariant = Color(0xFFDEE6EF),
    error = ErrorRedLight,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF9AC6F7),
    onPrimary = Color(0xFF062544),
    primaryContainer = Color(0xFF1B4570),
    onPrimaryContainer = Color(0xFFD6E7FB),
    secondary = Color(0xFF6AD5C8),
    onSecondary = Color(0xFF003731),
    secondaryContainer = Color(0xFF0F4F48),
    onSecondaryContainer = Color(0xFFC2F2EC),
    background = Color(0xFF0E141C),
    onBackground = Color(0xFFE3EAF2),
    surface = Color(0xFF141C26),
    onSurface = Color(0xFFE3EAF2),
    surfaceVariant = Color(0xFF202B39),
    onSurfaceVariant = Color(0xFFB0BDCC),
    surfaceContainerLowest = Color(0xFF0A0F16),
    surfaceContainerLow = Color(0xFF121A24),
    surfaceContainer = Color(0xFF18222E),
    surfaceContainerHigh = Color(0xFF1F2B39),
    surfaceContainerHighest = Color(0xFF283546),
    outline = Color(0xFF3E4E63),
    outlineVariant = Color(0xFF2A3748),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF5D1916),
    onErrorContainer = Color(0xFFF9DEDC)
)

val KjseaTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 28.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium
    )
)

val KjseaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun KjseaRevisionTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = KjseaTypography,
        shapes = KjseaShapes,
        content = content
    )
}
