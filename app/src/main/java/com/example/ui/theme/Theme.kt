package com.example.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PacSoulsColorScheme = darkColorScheme(
    primary = MutedGold,
    onPrimary = VoidBlack,
    primaryContainer = GoldDim,
    onPrimaryContainer = BrightGold,
    secondary = ElectricBlue,
    onSecondary = VoidBlack,
    secondaryContainer = ElectricBlueDim,
    onSecondaryContainer = ElectricBlue,
    tertiary = WraithViolet,
    onTertiary = BoneWhite,
    tertiaryContainer = WraithVioletDark,
    onTertiaryContainer = WraithVioletBright,
    error = CrimsonBright,
    onError = BoneWhite,
    errorContainer = CrimsonDark,
    onErrorContainer = BoneWhite,
    background = VoidBlack,
    onBackground = BoneWhite,
    surface = DeepNavy,
    onSurface = BoneWhite,
    surfaceVariant = CryptSlate,
    onSurfaceVariant = AshText,
    outline = SteelBorder,
    outlineVariant = CabinetBezel
)

private val ArcadeShapes = Shapes(
    extraSmall = CutCornerShape(2.dp),
    small = CutCornerShape(4.dp),
    medium = CutCornerShape(4.dp),
    large = CutCornerShape(6.dp),
    extraLarge = CutCornerShape(8.dp)
)

@Composable
fun PacSoulsTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PacSoulsColorScheme,
        typography = PacSoulsTypography,
        shapes = ArcadeShapes,
        content = content
    )
}
