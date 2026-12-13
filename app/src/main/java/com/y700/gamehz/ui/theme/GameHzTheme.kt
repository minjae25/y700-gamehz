package com.y700.gamehz.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.y700.gamehz.AppThemeMode

@Immutable
data class GameHzExtendedColors(
    val activeFill: Color,
    val activeDarkFill: Color,
    val activeBorder: Color,
    val activeOnFill: Color,
    val inactiveFill: Color,
    val inactiveBorder: Color,
    val inactiveOnFill: Color,
    val cardBorder: Color,
    val subtleGrayText: Color,
    val memoTabBg: Color,
    val memoTabText: Color,
    val memoBodyBg: Color,
    val memoBorder: Color,
    val memoStripe: Color,
    val memoTipBg: Color,
    val navBarBg: Color,
    val navSelectedBg: Color,
    val navSelectedFg: Color,
    val navUnselectedFg: Color,
    val statusOkBg: Color,
    val statusOkFg: Color,
    val statusOffBg: Color,
    val statusOffFg: Color,
    val infoIconTint: Color,
    val infoIconBg: Color,
    val fileFoldBg: Color
)

private val GameHzDarkColors = GameHzExtendedColors(
    activeFill = Color(0xFFFF7A1A),
    activeDarkFill = Color(0xFFBF360C),
    activeBorder = Color(0xFFFFA04D),
    activeOnFill = Color(0xFFFFFFFF),
    inactiveFill = Color(0xFF261E19),
    inactiveBorder = Color(0xFF47372E),
    inactiveOnFill = Color(0xFFA6988E),
    cardBorder = Color(0xFF3A2D25),
    subtleGrayText = Color(0xFF8C8580),
    memoTabBg = Color(0xFFBF360C),
    memoTabText = Color(0xFFFFF3E8),
    memoBodyBg = Color(0xFF221A15),
    memoBorder = Color(0xFF9A3412),
    memoStripe = Color(0xFFFF7A1A),
    memoTipBg = Color(0xFF2E2119),
    navBarBg = Color(0xFF1A1411),
    navSelectedBg = Color(0xFFD84315),
    navSelectedFg = Color(0xFFFFFFFF),
    navUnselectedFg = Color(0xFF9B8E85),
    statusOkBg = Color(0xFF3E1C0B),
    statusOkFg = Color(0xFFFFAB66),
    statusOffBg = Color(0xFF28221E),
    statusOffFg = Color(0xFF9A8F88),
    infoIconTint = Color(0xFFA64A1E),
    infoIconBg = Color(0xFF261C16),
    fileFoldBg = Color(0xFF422112)
)

private val GameHzLightColors = GameHzExtendedColors(
    activeFill = Color(0xFFE65100),
    activeDarkFill = Color(0xFFB73608),
    activeBorder = Color(0xFFFF8F3F),
    activeOnFill = Color(0xFFFFFFFF),
    inactiveFill = Color(0xFFF3EAE3),
    inactiveBorder = Color(0xFFD8C5B8),
    inactiveOnFill = Color(0xFF6E5E54),
    cardBorder = Color(0xFFE6D4C7),
    subtleGrayText = Color(0xFF9A9591),
    memoTabBg = Color(0xFFBF360C),
    memoTabText = Color(0xFFFFFFFF),
    memoBodyBg = Color(0xFFFFFBF7),
    memoBorder = Color(0xFFE06D2B),
    memoStripe = Color(0xFFE65100),
    memoTipBg = Color(0xFFFFEFE2),
    navBarBg = Color(0xFFFFF4EC),
    navSelectedBg = Color(0xFFE65100),
    navSelectedFg = Color(0xFFFFFFFF),
    navUnselectedFg = Color(0xFF7D6A5E),
    statusOkBg = Color(0xFFFFE5D1),
    statusOkFg = Color(0xFFB73608),
    statusOffBg = Color(0xFFEDE5DF),
    statusOffFg = Color(0xFF6F655F),
    infoIconTint = Color(0xFF9C4316),
    infoIconBg = Color(0xFFF3E6DC),
    fileFoldBg = Color(0xFFF3D5BF)
)

private val DarkMaterialColors = darkColorScheme(
    primary = Color(0xFFFF7A1A),
    onPrimary = Color(0xFF1F0C00),
    primaryContainer = Color(0xFF8C2B08),
    onPrimaryContainer = Color(0xFFFFE0CC),
    secondary = Color(0xFFFF9E4D),
    onSecondary = Color(0xFF281202),
    secondaryContainer = Color(0xFF472512),
    onSecondaryContainer = Color(0xFFFFDEC6),
    background = Color(0xFF14110F),
    onBackground = Color(0xFFF5ECE6),
    surface = Color(0xFF1E1815),
    onSurface = Color(0xFFF5ECE6),
    surfaceVariant = Color(0xFF2B221D),
    onSurfaceVariant = Color(0xFFCBBDB4),
    outline = Color(0xFF5A483E),
    error = Color(0xFFFF6B5B),
    errorContainer = Color(0xFF5F1410),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val LightMaterialColors = lightColorScheme(
    primary = Color(0xFFD84315),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDCC7),
    onPrimaryContainer = Color(0xFF4D1500),
    secondary = Color(0xFFBF360C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFE6D6),
    onSecondaryContainer = Color(0xFF451907),
    background = Color(0xFFFFF8F3),
    onBackground = Color(0xFF221A15),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF221A15),
    surfaceVariant = Color(0xFFF6ECE5),
    onSurfaceVariant = Color(0xFF5E4E45),
    outline = Color(0xFFD0BCAE),
    error = Color(0xFFC62828),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

val LocalGameHzColors = staticCompositionLocalOf { GameHzDarkColors }

@Composable
fun GameHzTheme(
    themeMode: AppThemeMode,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
    }
    val materialColors = if (isDark) DarkMaterialColors else LightMaterialColors
    val extendedColors = if (isDark) GameHzDarkColors else GameHzLightColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = materialColors.background.toArgb()
                window.navigationBarColor = extendedColors.navBarBg.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(LocalGameHzColors provides extendedColors) {
        MaterialTheme(
            colorScheme = materialColors,
            content = content
        )
    }
}
