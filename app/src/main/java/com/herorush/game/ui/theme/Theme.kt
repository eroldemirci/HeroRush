package com.herorush.game.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object GameColors {
    val Night = Color(0xFF12172E)
    val NightLight = Color(0xFF1A2142)
    val Panel = Color(0xFF1E2546)
    val PanelLight = Color(0xFF2A3360)
    val Stroke = Color(0xFF39437A)
    val Gold = Color(0xFFFFC94A)
    val GoldDark = Color(0xFFC48A12)
    val Green = Color(0xFF4CD964)
    val GreenDark = Color(0xFF2A9A44)
    val Blue = Color(0xFF4AA3FF)
    val BlueDark = Color(0xFF2560B8)
    val Red = Color(0xFFFF5A5A)
    val RedDark = Color(0xFFB8333A)
    val Purple = Color(0xFFB388FF)
    val TextDim = Color(0xFFAAB4D6)
}

@Composable
fun HeroRushTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = GameColors.Gold,
            onPrimary = Color.Black,
            background = GameColors.Night,
            surface = GameColors.Panel,
            onSurface = Color.White,
            onBackground = Color.White,
        ),
        content = content,
    )
}
