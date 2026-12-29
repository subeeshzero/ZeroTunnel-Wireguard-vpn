package com.zero.tunnel7.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDeep = Color(0xFF061118)
val BgMid = Color(0xFF0A1A24)
val CardBg = Color(0xFF0D202C)
val CardBgElevated = Color(0xFF112938)
val CardBorder = Color(0xFF1B3A4B)
val CyanNeon = Color(0xFF16E4E4)
val GreenGood = Color(0xFF1EE89A)
val AmberWarn = Color(0xFFFFC145)
val TextPrimary = Color(0xFFF1F7FA)
val TextSecondary = Color(0xFF7FA3B5)

private val ZeroTunnelDarkScheme = darkColorScheme(
    primary = CyanNeon,
    onPrimary = BgDeep,
    secondary = GreenGood,
    background = BgDeep,
    surface = CardBg,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    outline = CardBorder
)

@Composable
fun ZeroTunnelTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ZeroTunnelDarkScheme,
        content = content
    )
}
