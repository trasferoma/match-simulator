package org.tasktelemetry.matchsimulator.android.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import org.tasktelemetry.matchsimulator.android.R

private const val PIXEL_FONT_WEIGHT = 700

object MatchTypography {

    internal val pixelFontFamily: FontFamily = boldPixelFontFamily()

    val retro: Typography = withPixelHeadings(Typography())

    private fun boldPixelFontFamily(): FontFamily {
        val weightSetting = FontVariation.weight(PIXEL_FONT_WEIGHT)
        val boldWeight = FontVariation.Settings(weightSetting)
        val boldFont = Font(R.font.pixelify_sans_variable, FontWeight.Bold, variationSettings = boldWeight)
        return FontFamily(boldFont)
    }

    private fun withPixelHeadings(base: Typography): Typography {
        val displayLarge = pixel(base.displayLarge)
        val displayMedium = pixel(base.displayMedium)
        val displaySmall = pixel(base.displaySmall)
        val headlineLarge = pixel(base.headlineLarge)
        val headlineMedium = pixel(base.headlineMedium)
        val headlineSmall = pixel(base.headlineSmall)
        return base.copy(
            displayLarge = displayLarge,
            displayMedium = displayMedium,
            displaySmall = displaySmall,
            headlineLarge = headlineLarge,
            headlineMedium = headlineMedium,
            headlineSmall = headlineSmall,
        )
    }

    private fun pixel(style: TextStyle): TextStyle =
        style.copy(fontFamily = pixelFontFamily, fontWeight = FontWeight.Bold)
}
