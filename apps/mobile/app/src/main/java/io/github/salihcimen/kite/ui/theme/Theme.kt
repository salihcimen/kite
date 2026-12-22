package io.github.salihcimen.kite.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import io.github.salihcimen.kite.R

object RC {
    val Bg = Color(0xFF010A13)
    val Bg2 = Color(0xFF091428)
    val Panel = Color(0xFF0A1428)
    val PanelHi = Color(0xFF111D2E)
    val Line = Color(0xFF1E2D3D)

    val Gold1 = Color(0xFFF0E6D2)
    val Gold2 = Color(0xFFC8AA6E)
    val Gold3 = Color(0xFFC89B3C)
    val Gold4 = Color(0xFF785A28)
    val Gold5 = Color(0xFF463714)

    val Grey1 = Color(0xFFA09B8C)
    val Grey2 = Color(0xFF5B5A56)
    val Grey3 = Color(0xFF3C3C41)

    val Blue1 = Color(0xFFCDFAFA)
    val Blue2 = Color(0xFF0AC8B9)
    val Blue3 = Color(0xFF0397AB)
    val Blue4 = Color(0xFF005A82)
    val Blue5 = Color(0xFF0A323C)
    val Blue6 = Color(0xFF091428)

    val Red1 = Color(0xFFFF8A9A)
    val Red = Color(0xFFE84057)
    val Red3 = Color(0xFF9E1A2B)
    val Red4 = Color(0xFF3A0A12)

    val goldBorder = Brush.verticalGradient(listOf(Gold2, Gold4))
    val goldBorderBright = Brush.verticalGradient(listOf(Gold1, Gold2, Gold3))
}

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
val Cinzel = FontFamily(
    Font(R.font.cinzel, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.cinzel, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.cinzel, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    Font(R.font.cinzel, FontWeight.Black, variationSettings = FontVariation.Settings(FontVariation.weight(900))),
)

fun display(size: TextUnit, weight: FontWeight = FontWeight.Bold, color: Color = RC.Gold1, spacing: TextUnit = 1.5.sp) =
    TextStyle(fontFamily = io.github.salihcimen.kite.data.LolFx.display ?: Cinzel, fontWeight = weight, fontSize = size, color = color, letterSpacing = spacing)

fun body(size: TextUnit, color: Color = RC.Grey1, weight: FontWeight = FontWeight.Normal, spacing: TextUnit = 0.2.sp) =
    TextStyle(fontFamily = io.github.salihcimen.kite.data.LolFx.body ?: FontFamily.Default, fontSize = size, color = color, fontWeight = weight, letterSpacing = spacing)

@Composable
fun RiftTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = RC.Gold2, onPrimary = RC.Bg, secondary = RC.Blue2, background = RC.Bg, surface = RC.Panel,
            onSurface = RC.Gold1, onBackground = RC.Gold1, error = RC.Red,
        ),
        content = content,
    )
}
