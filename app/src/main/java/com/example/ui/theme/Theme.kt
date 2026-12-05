package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class FleetExtendedColors(
    val headerBg: Color,
    val headerBorder: Color,
    val cardBorder: Color,
    val onHeader: Color,
    val onHeaderMuted: Color,
    val tableHeaderBg: Color,
    val tableHeaderInk: Color,
    val tableRowAlt: Color,
    val tableBorder: Color,
    val tableTotalBg: Color,
    val tableTotalInk: Color,
    val amber: Color,
    val amberContainer: Color,
    val onAmberContainer: Color,
    val emerald: Color,
    val emeraldContainer: Color,
    val onEmeraldContainer: Color,
    val crimson: Color,
    val crimsonContainer: Color,
    val onCrimsonContainer: Color,
    val signatureBg: Color,
    val signatureInk: Color
)

private val LightFleetExtended = FleetExtendedColors(
    headerBg = PaperSurface,
    headerBorder = CardBorderStrong,
    cardBorder = CardBorderStrong,
    onHeader = InkPrimary,
    onHeaderMuted = InkSecondary,
    tableHeaderBg = TableHeaderBg,
    tableHeaderInk = InkPrimary,
    tableRowAlt = TableRowAlt,
    tableBorder = TableGridBorder,
    tableTotalBg = TableTotalBg,
    tableTotalInk = InkPrimary,
    amber = SafetyAmber,
    amberContainer = SafetyAmberContainer,
    onAmberContainer = OnSafetyAmberContainer,
    emerald = LedgerEmerald,
    emeraldContainer = LedgerEmeraldContainer,
    onEmeraldContainer = OnLedgerEmeraldContainer,
    crimson = ExpenseCrimson,
    crimsonContainer = ExpenseCrimsonContainer,
    onCrimsonContainer = OnExpenseCrimsonContainer,
    signatureBg = Color.White,
    signatureInk = InkPrimary
)

val LocalFleetColors = staticCompositionLocalOf { LightFleetExtended }

private val LightColorScheme = lightColorScheme(
    primary = ActionBlue,
    onPrimary = Color.White,
    primaryContainer = ActionBlueContainer,
    onPrimaryContainer = OnActionBlueContainer,
    secondary = SecondarySlateBlue,
    onSecondary = Color.White,
    secondaryContainer = SecondaryContainer,
    onSecondaryContainer = InkPrimary,
    tertiary = SafetyAmber,
    onTertiary = Color.White,
    tertiaryContainer = SafetyAmberContainer,
    onTertiaryContainer = OnSafetyAmberContainer,
    background = PaperBackground,
    onBackground = InkPrimary,
    surface = PaperSurface,
    onSurface = InkPrimary,
    surfaceVariant = PaperSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = PaperSurface,
    surfaceContainerLow = PaperSurface,
    surfaceContainer = PaperSurface,
    surfaceContainerHigh = PaperSurfaceVariant,
    surfaceContainerHighest = SecondaryContainer,
    outline = InkOutline,
    outlineVariant = CardBorderStrong,
    error = ExpenseCrimson,
    onError = Color.White,
    errorContainer = ExpenseCrimsonContainer,
    onErrorContainer = OnExpenseCrimsonContainer
)

val FleetShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun FleetLogTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalFleetColors provides LightFleetExtended) {
        MaterialTheme(
            colorScheme = LightColorScheme,
            typography = FleetTypography,
            shapes = FleetShapes,
            content = content
        )
    }
}
