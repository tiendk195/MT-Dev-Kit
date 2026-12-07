@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.jarves.mh.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.jarves.mh.R

/**
 * One typeface for the whole app: Inter — full Vietnamese coverage, clean at
 * every size, weights differentiated only. Variable font from res/font.
 */
val AppFont = FontFamily(
    Font(R.font.inter, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.inter, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.inter, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.inter, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

fun mtTypography(): Typography {
    val base = Typography()
    return base.copy(
        displayLarge = base.displayLarge.copy(fontFamily = AppFont),
        displayMedium = base.displayMedium.copy(fontFamily = AppFont),
        displaySmall = base.displaySmall.copy(fontFamily = AppFont),
        headlineLarge = base.headlineLarge.copy(fontFamily = AppFont),
        headlineMedium = base.headlineMedium.copy(fontFamily = AppFont),
        headlineSmall = base.headlineSmall.copy(fontFamily = AppFont),
        titleLarge = base.titleLarge.copy(fontFamily = AppFont, fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.copy(fontFamily = AppFont, fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.copy(fontFamily = AppFont, fontWeight = FontWeight.Medium),
        bodyLarge = base.bodyLarge.copy(fontFamily = AppFont),
        bodyMedium = base.bodyMedium.copy(fontFamily = AppFont),
        bodySmall = base.bodySmall.copy(fontFamily = AppFont),
        labelLarge = base.labelLarge.copy(fontFamily = AppFont, fontWeight = FontWeight.Medium),
        labelMedium = base.labelMedium.copy(fontFamily = AppFont, fontWeight = FontWeight.Medium),
        labelSmall = base.labelSmall.copy(fontFamily = AppFont, fontWeight = FontWeight.Medium),
    )
}
