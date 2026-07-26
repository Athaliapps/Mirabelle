package com.mirabelle.app.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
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
        Font(Res.font.dm_sans_light, FontWeight.Light),
        Font(Res.font.dm_sans_regular, FontWeight.Normal),
        Font(Res.font.dm_sans_medium, FontWeight.Medium),
        Font(Res.font.dm_sans_semibold, FontWeight.SemiBold),
        Font(Res.font.dm_sans_bold, FontWeight.Bold),
    )

@Composable
fun mirabelleTypography(): Typography {
    val fontFamily = dmSansFontFamily()

    return Typography(
        displayLarge =
            TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp,
                lineHeight = 36.sp,
                color = InkPrimary,
            ),
        headlineMedium =
            TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                lineHeight = 28.sp,
                color = InkPrimary,
            ),
        titleMedium =
            TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                color = InkPrimary,
            ),
        bodyLarge =
            TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                lineHeight = 22.sp,
                color = InkSecondary,
            ),
        bodyMedium =
            TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = InkSecondary,
            ),
        labelSmall =
            TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = InkTertiary,
            ),
    )
}
