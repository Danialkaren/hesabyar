package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class FinanceColors(
    val income: Color,
    val incomeContainer: Color,
    val savings: Color,
    val savingsContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val shop: Color,
    val shopContainer: Color,
    val home: Color,
    val homeContainer: Color,
    val life: Color,
    val lifeContainer: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val hairline: Color
)

private val LightFinanceColors = FinanceColors(
    income = SageIncome,
    incomeContainer = SageContainer,
    savings = GoldBurnished,
    savingsContainer = GoldContainer,
    warning = Color(0xFFB56A00),
    warningContainer = Color(0xFFFFEED2),
    danger = TerracottaDanger,
    dangerContainer = TerracottaContainer,
    shop = SlateShop,
    shopContainer = SlateShopContainer,
    home = WarmHome,
    homeContainer = WarmHomeContainer,
    life = PlumLife,
    lifeContainer = PlumLifeContainer,
    heroStart = Color(0xFF0A4742),
    heroEnd = Color(0xFF13685F),
    hairline = HairlineStoneLight
)

private val DarkFinanceColors = FinanceColors(
    income = SageDark,
    incomeContainer = SageContainerDark,
    savings = GoldDark,
    savingsContainer = GoldContainerDark,
    warning = Color(0xFFFFC15E),
    warningContainer = Color(0xFF4A3205),
    danger = TerracottaDark,
    dangerContainer = TerracottaContainerDark,
    shop = SlateShopDark,
    shopContainer = SlateShopContainerDark,
    home = WarmHomeDark,
    homeContainer = WarmHomeContainerDark,
    life = PlumLifeDark,
    lifeContainer = PlumLifeContainerDark,
    heroStart = Color(0xFF0A3935),
    heroEnd = Color(0xFF11544D),
    hairline = HairlineStoneDark
)

val LocalFinanceColors = staticCompositionLocalOf { LightFinanceColors }

private val LightColorScheme = lightColorScheme(
    primary = EmeraldDeep,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = OnEmeraldContainer,
    secondary = GoldBurnished,
    onSecondary = Color.White,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = OnGoldContainer,
    tertiary = SageIncome,
    onTertiary = Color.White,
    tertiaryContainer = SageContainer,
    onTertiaryContainer = OnSageContainer,
    error = TerracottaDanger,
    onError = Color.White,
    errorContainer = TerracottaContainer,
    onErrorContainer = OnTerracottaContainer,
    background = AlabasterCanvas,
    onBackground = InkDark,
    surface = CardPureLight,
    onSurface = InkDark,
    surfaceVariant = SurfaceMutedLight,
    onSurfaceVariant = InkSecondary,
    outline = HairlineStoneLight,
    outlineVariant = HairlineStoneLight
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldLightDark,
    onPrimary = OnEmeraldDark,
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = OnEmeraldContainerDark,
    secondary = GoldDark,
    onSecondary = OnGoldDark,
    secondaryContainer = GoldContainerDark,
    onSecondaryContainer = OnGoldContainerDark,
    tertiary = SageDark,
    onTertiary = Color(0xFF003824),
    tertiaryContainer = SageContainerDark,
    onTertiaryContainer = Color(0xFFB3F5DA),
    error = TerracottaDark,
    onError = Color(0xFF5A1109),
    errorContainer = TerracottaContainerDark,
    onErrorContainer = OnTerracottaContainerDark,
    background = ObsidianCanvas,
    onBackground = InkLight,
    surface = SurfaceCardDark,
    onSurface = InkLight,
    surfaceVariant = SurfaceElevatedDark,
    onSurfaceVariant = InkSecondaryDark,
    outline = HairlineStoneDark,
    outlineVariant = HairlineStoneDark
)

private val HesabyarShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun HesabyarTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val financeColors = if (darkTheme) DarkFinanceColors else LightFinanceColors

    CompositionLocalProvider(LocalFinanceColors provides financeColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = HesabyarTypography,
            shapes = HesabyarShapes,
            content = content
        )
    }
}
