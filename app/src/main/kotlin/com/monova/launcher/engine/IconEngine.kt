package com.monova.launcher.engine

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import com.monova.engine.ThemeApplier

/** Bundled icon drawables a theme/user may map an app to. */
val BundledIcons = listOf("ic_globe", "ic_phone", "ic_camera", "ic_chat")

fun shapeFor(name: String): Shape = when (name) {
    "circle" -> CircleShape
    "square" -> RoundedCornerShape(6.dp)
    "teardrop" -> RoundedCornerShape(topStartPercent = 50, topEndPercent = 50, bottomEndPercent = 50, bottomStartPercent = 8)
    else -> RoundedCornerShape(30)
}

fun fontFor(name: String): FontFamily = when (name) {
    "serif" -> FontFamily.Serif
    "mono" -> FontFamily.Monospace
    "cursive" -> FontFamily.Cursive
    else -> FontFamily.SansSerif
}

fun color(hex: String) = Color(ThemeApplier.parseColor(hex))
