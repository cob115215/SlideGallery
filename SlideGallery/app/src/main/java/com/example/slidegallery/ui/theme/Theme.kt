package com.example.slidegallery.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** 品牌主色：原创紫，与应用图标一致 */
val BrandPurple = Color(0xFF5B3BE8)
val BrandPurpleLight = Color(0xFF8A6BFF)

private val AppLightColors = lightColorScheme(
    primary = BrandPurple,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7E0FF),
    onPrimaryContainer = Color(0xFF1B005E),
    secondary = Color(0xFF625B71),
    background = Color(0xFFF5F5F7),
    onBackground = Color(0xFF1A1A1E),
    surface = Color.White,
    onSurface = Color(0xFF1A1A1E),
    surfaceVariant = Color(0xFFEDEDF2),
    onSurfaceVariant = Color(0xFF4A4A55),
    outline = Color(0xFFD0D0D8)
)

private val AppDarkColors = darkColorScheme(
    primary = BrandPurpleLight,
    onPrimary = Color(0xFF23007A),
    primaryContainer = Color(0xFF3A1F8F),
    onPrimaryContainer = Color(0xFFE7E0FF),
    secondary = Color(0xFFCCC2DC),
    background = Color(0xFF0E0E10),
    onBackground = Color(0xFFF2F2F5),
    surface = Color(0xFF1A1A1E),
    onSurface = Color(0xFFF2F2F5),
    surfaceVariant = Color(0xFF26262C),
    onSurfaceVariant = Color(0xFFB8B8C2),
    outline = Color(0xFF3A3A44)
)

/**
 * 应用主题。
 * darkTheme 由系统设置驱动；Android 12+ 额外叠加动态取色以贴合壁纸。
 * useDynamicColor 传 false 可固定为原创配色，便于视觉验收。
 */
@Composable
fun SlideGalleryTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    useDynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> AppDarkColors
        else -> AppLightColors
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = Color.Transparent.toArgb()
            val insets = WindowCompat.getInsetsController(window, view)
            insets.isAppearanceLightStatusBars = !darkTheme
            insets.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SlideTypography,
        content = content
    )
}
