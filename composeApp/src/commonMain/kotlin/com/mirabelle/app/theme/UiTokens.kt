package com.mirabelle.app.theme

import androidx.compose.ui.unit.dp
import com.mirabelle.brand.BrandRadius
import com.mirabelle.brand.BrandSize
import com.mirabelle.brand.BrandSpacing

object MirabelleSpacing {
    val xs = BrandSpacing.Xs.value.dp
    val sm = BrandSpacing.Sm.value.dp
    val md = BrandSpacing.Md.value.dp
    val lg = BrandSpacing.Lg.value.dp
    val xl = BrandSpacing.Xl.value.dp
    val xxl = BrandSpacing.Xxl.value.dp
}

object MirabelleRadius {
    val sm = BrandRadius.Sm.value.dp
    val md = BrandRadius.Md.value.dp
    val pill = BrandRadius.Pill.value.dp
    val field = BrandRadius.Field.value.dp
    val card = BrandRadius.Card.value.dp
    val panelCompact = BrandRadius.PanelCompact.value.dp
    val panel = BrandRadius.Panel.value.dp
    val heroCompact = BrandRadius.HeroCompact.value.dp
    val hero = BrandRadius.Hero.value.dp
}

object MirabelleSize {
    val formActionMinHeight = BrandSize.FormActionMinHeight.value.dp
    val imageChipMinHeight = BrandSize.ImageChipMinHeight.value.dp
    val formMaxWidth = BrandSize.FormMaxWidth.value.dp
}
