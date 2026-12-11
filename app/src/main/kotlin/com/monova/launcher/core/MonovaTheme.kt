package com.monova.launcher.core

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import com.monova.engine.Palette
import com.monova.launcher.engine.color
import com.monova.launcher.engine.fontFor

val DefaultPalette = Palette("#0D0D0F", "#18181B", "#D4AF37", "#0D0D0F", "#F4F1EA", "#8C8A84")

@Composable
fun MonovaTheme(p: Palette = DefaultPalette, font: String = "sans", content: @Composable () -> Unit) {
    val bg = color(p.background)
    val scheme = (if (bg.luminance() < 0.5f) darkColorScheme() else lightColorScheme()).copy(
        primary = color(p.primary), onPrimary = color(p.onPrimary), background = bg, surface = color(p.surface),
        onBackground = color(p.text), onSurface = color(p.text), secondary = color(p.accent),
        surfaceVariant = color(p.surface), onSurfaceVariant = color(p.text), primaryContainer = color(p.surface), onPrimaryContainer = color(p.text),
        secondaryContainer = color(p.primary), onSecondaryContainer = color(p.onPrimary))
    MaterialTheme(colorScheme = scheme) { ProvideTextStyle(TextStyle(fontFamily = fontFor(font)), content) }
}
