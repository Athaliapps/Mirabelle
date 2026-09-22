package com.mirabelle.app.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.mirabelle.brand.BrandFont
import com.mirabelle.brand.BrandTextStyle
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.dm_sans_bold
import mirabelle.composeapp.generated.resources.dm_sans_light
import mirabelle.composeapp.generated.resources.dm_sans_medium
import mirabelle.composeapp.generated.resources.dm_sans_regular
import mirabelle.composeapp.generated.resources.dm_sans_semibold
import org.jetbrains.compose.resources.Font

@Composable
fun dmSansFontFamily(): FontFamily =
    FontFamily(
        Font(Res.font.dm_sans_light, FontWeight(BrandFont.Light.weight)),
        Font(Res.font.dm_sans_regular, FontWeight(BrandFont.Regular.weight)),
        Font(Res.font.dm_sans_medium, FontWeight(BrandFont.Medium.weight)),
        Font(Res.font.dm_sans_semibold, FontWeight(BrandFont.Semibold.weight)),
        Font(Res.font.dm_sans_bold, FontWeight(BrandFont.Bold.weight)),
    )

@Composable
fun mirabelleTypography(): Typography {
    val fontFamily = dmSansFontFamily()

    return Typography(
        displayLarge =
            TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight(BrandTextStyle.DisplayLarge.fontWeight),
                fontSize = BrandTextStyle.DisplayLarge.fontSize.sp,
                lineHeight = BrandTextStyle.DisplayLarge.lineHeight.sp,
                color = InkPrimary,
            ),
        headlineMedium =
            TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight(BrandTextStyle.HeadlineMedium.fontWeight),
                fontSize = BrandTextStyle.HeadlineMedium.fontSize.sp,
                lineHeight = BrandTextStyle.HeadlineMedium.lineHeight.sp,
                color = InkPrimary,
            ),
        titleMedium =
            TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight(BrandTextStyle.TitleMedium.fontWeight),
                fontSize = BrandTextStyle.TitleMedium.fontSize.sp,
                lineHeight = BrandTextStyle.TitleMedium.lineHeight.sp,
                color = InkPrimary,
            ),
        bodyLarge =
            TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight(BrandTextStyle.BodyLarge.fontWeight),
                fontSize = BrandTextStyle.BodyLarge.fontSize.sp,
                lineHeight = BrandTextStyle.BodyLarge.lineHeight.sp,
                color = InkSecondary,
            ),
        bodyMedium =
            TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight(BrandTextStyle.BodyMedium.fontWeight),
                fontSize = BrandTextStyle.BodyMedium.fontSize.sp,
                lineHeight = BrandTextStyle.BodyMedium.lineHeight.sp,
                color = InkSecondary,
            ),
        labelSmall =
            TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight(BrandTextStyle.LabelSmall.fontWeight),
                fontSize = BrandTextStyle.LabelSmall.fontSize.sp,
                lineHeight = BrandTextStyle.LabelSmall.lineHeight.sp,
                color = InkTertiary,
            ),
    )
}
