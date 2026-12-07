package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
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
import com.example.data.preferences.ThemePolarity
import com.example.domain.engine.PreferredCurrency

val LocalPreferredCurrency = staticCompositionLocalOf { PreferredCurrency.USD }

@Immutable
data class AuctumTokens(
    val polarity: ThemePolarity,
    val isDark: Boolean,
    val paper: Color,
    val paper2: Color,
    val plateHi: Color,
    val plateMid: Color,
    val plateLo: Color,
    val wellHi: Color,
    val wellLo: Color,
    val ink: Color,
    val ink2: Color,
    val muted: Color,
    val faint: Color,
    val rule: Color,
    val rimHi: Color,
    val accent: Color,
    val accentInk: Color,
    val cyan: Color,
    val gold: Color,
    val ok: Color,
    val warn: Color,
    val crit: Color,
    val okSoft: Color,
    val warnSoft: Color,
    val critSoft: Color,
    val circuitTrace: Color,
    val circuitVia: Color
)

private val CobaltTokens = AuctumTokens(
    polarity = ThemePolarity.COBALT,
    isDark = true,
    paper = Color(0xFF050D1B),
    paper2 = Color(0xFF081426),
    plateHi = Color(0xFF1B2C47),
    plateMid = Color(0xFF12203A),
    plateLo = Color(0xFF0A1628),
    wellHi = Color(0xFF050D1B),
    wellLo = Color(0xFF0C1A2E),
    ink = Color(0xFFEEF4FF),
    ink2 = Color(0xFFC9D9EF),
    muted = Color(0xFF95AAC8),
    faint = Color(0xFF7189A9),
    rule = Color(0x3D94BCFF),
    rimHi = Color(0x47DCEEFF),
    accent = Color(0xFF38BDF8),
    accentInk = Color(0xFF031322),
    cyan = Color(0xFF5EEAD4),
    gold = Color(0xFFE0B86B),
    ok = Color(0xFF34D399),
    warn = Color(0xFFFBBF24),
    crit = Color(0xFFFB7185),
    okSoft = Color(0x2434D399),
    warnSoft = Color(0x24FBBF24),
    critSoft = Color(0x24FB7185),
    circuitTrace = Color(0x3838BDF8),
    circuitVia = Color(0x80E0B86B)
)

private val ChromeTokens = AuctumTokens(
    polarity = ThemePolarity.CHROME,
    isDark = false,
    paper = Color(0xFFE1E8EF),
    paper2 = Color(0xFFD4DEE7),
    plateHi = Color(0xFFFFFFFF),
    plateMid = Color(0xFFF6F9FC),
    plateLo = Color(0xFFE2E9F1),
    wellHi = Color(0xFFD3DDE6),
    wellLo = Color(0xFFE8EEF4),
    ink = Color(0xFF0F1822),
    ink2 = Color(0xFF26333F),
    muted = Color(0xFF52616F),
    faint = Color(0xFF57656F),
    rule = Color(0x2B0F1822),
    rimHi = Color(0xF5FFFFFF),
    accent = Color(0xFF0B6A6D),
    accentInk = Color(0xFFF1FBFB),
    cyan = Color(0xFF177F92),
    gold = Color(0xFF75500F),
    ok = Color(0xFF1C6B45),
    warn = Color(0xFF8A5A10),
    crit = Color(0xFF9C2A2A),
    okSoft = Color(0x1A1C6B45),
    warnSoft = Color(0x1F8A5A10),
    critSoft = Color(0x1A9C2A2A),
    circuitTrace = Color(0x4D0B6A6D),
    circuitVia = Color(0x858A6418)
)

private val DuskTokens = AuctumTokens(
    polarity = ThemePolarity.DUSK,
    isDark = true,
    paper = Color(0xFF1F2233),
    paper2 = Color(0xFF282C40),
    plateHi = Color(0xFF353B54),
    plateMid = Color(0xFF2B3046),
    plateLo = Color(0xFF222638),
    wellHi = Color(0xFF181B29),
    wellLo = Color(0xFF23273A),
    ink = Color(0xFFF5F6FA),
    ink2 = Color(0xFFDADFF0),
    muted = Color(0xFFADB6CE),
    faint = Color(0xFF838DA8),
    rule = Color(0x2EFFFFFF),
    rimHi = Color(0x38FFFFFF),
    accent = Color(0xFFC4B5FD),
    accentInk = Color(0xFF181B29),
    cyan = Color(0xFF6FE3D2),
    gold = Color(0xFFF0C674),
    ok = Color(0xFF74D6A4),
    warn = Color(0xFFE8B96B),
    crit = Color(0xFFFF9A9A),
    okSoft = Color(0x2474D6A4),
    warnSoft = Color(0x29E8B96B),
    critSoft = Color(0x24FF9A9A),
    circuitTrace = Color(0x45C4B5FD),
    circuitVia = Color(0x70F0C674)
)

val LocalAuctumTokens = staticCompositionLocalOf { CobaltTokens }

fun AuctumTokens.toColorScheme(): ColorScheme = if (isDark) {
    darkColorScheme(
        primary = accent,
        onPrimary = accentInk,
        primaryContainer = plateHi,
        onPrimaryContainer = ink,
        secondary = cyan,
        onSecondary = accentInk,
        secondaryContainer = wellLo,
        onSecondaryContainer = ink2,
        tertiary = gold,
        onTertiary = accentInk,
        background = paper,
        onBackground = ink,
        surface = paper2,
        onSurface = ink,
        surfaceVariant = plateMid,
        onSurfaceVariant = muted,
        outline = rule,
        error = crit,
        onError = accentInk
    )
} else {
    lightColorScheme(
        primary = accent,
        onPrimary = accentInk,
        primaryContainer = plateHi,
        onPrimaryContainer = ink,
        secondary = cyan,
        onSecondary = accentInk,
        secondaryContainer = wellLo,
        onSecondaryContainer = ink2,
        tertiary = gold,
        onTertiary = accentInk,
        background = paper,
        onBackground = ink,
        surface = paper2,
        onSurface = ink,
        surfaceVariant = plateMid,
        onSurfaceVariant = muted,
        outline = rule,
        error = crit,
        onError = accentInk
    )
}

val FiduciaryShapes = Shapes(
    small = RoundedCornerShape(9.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp)
)

@Composable
fun FiduciaryTheme(
    polarity: ThemePolarity = ThemePolarity.COBALT,
    currency: PreferredCurrency = PreferredCurrency.USD,
    content: @Composable () -> Unit
) {
    val tokens = when (polarity) {
        ThemePolarity.COBALT -> CobaltTokens
        ThemePolarity.CHROME -> ChromeTokens
        ThemePolarity.DUSK -> DuskTokens
    }

    val view = androidx.compose.ui.platform.LocalView.current
    if (!view.isInEditMode) {
        androidx.compose.runtime.SideEffect {
            val window = (view.context as? android.app.Activity)?.window
            if (window != null) {
                window.decorView.setBackgroundColor(android.graphics.Color.argb(
                    (tokens.paper.alpha * 255).toInt(),
                    (tokens.paper.red * 255).toInt(),
                    (tokens.paper.green * 255).toInt(),
                    (tokens.paper.blue * 255).toInt()
                ))
                val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !tokens.isDark
                controller.isAppearanceLightNavigationBars = !tokens.isDark
            }
        }
    }

    CompositionLocalProvider(
        LocalAuctumTokens provides tokens,
        LocalPreferredCurrency provides currency
    ) {
        MaterialTheme(
            colorScheme = tokens.toColorScheme(),
            typography = FiduciaryTypography,
            shapes = FiduciaryShapes,
            content = content
        )
    }
}
