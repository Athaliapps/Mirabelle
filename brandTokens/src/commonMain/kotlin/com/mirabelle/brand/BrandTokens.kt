package com.mirabelle.brand

/** Framework-independent palette. Compose and the web export adapt these same values. */
enum class BrandColor(val argb: Long) {
    Background(0xFFF3ECE0),
    CardBackground(0xFFFDFBF8),
    CreamBackground(0xFFFAF6F0),
    InkPrimary(0xFF2A2420),
    InkSecondary(0xFF6B5F56),
    InkTertiary(0xFFA89890),
    Accent(0xFFC1613A),
    AccentLight(0xFFF7EDE7),
    AccentDark(0xFF9E4A28),
    SidebarBg(0xFF231F1B),
    SidebarText(0xFFE8DFD4),
    SidebarDim(0xFF9A8E84),
    BorderRule(0xFFE0D6CA),
    GreenCheck(0xFF4A7C5A),
    AmberStar(0xFFB8860B),
    WineRed(0xFF7A1818),
    DangerRed(0xFF8F2D2D),
    RoseDisplay(0xFFD85C94),
    ShoppingDarkPanel(0xFF2A1F24),
    ShoppingDarkBorder(0xFF6A4A44),
    RecipePlaceholderTerracotta(0xFFC1613A),
    RecipePlaceholderHerb(0xFF7A8439),
    RecipePlaceholderYolk(0xFFF7D16D),
    CellarSurface(0xFF331D20),
    CellarPanel(0xFF3E252A),
    CellarBorder(0xFF67434B),
    CellarText(0xFFFFF4DF),
    CellarMuted(0xFFD9BBA2),
    WhiskeyColor(0xFFB86B2F),
    RumColor(0xFF8B4A2B),
    GinColor(0xFF4F8F7B),
    TequilaColor(0xFF6E8F3D),
    BrandyColor(0xFFA95538),
    LiqueurColor(0xFFB05A8C),
    CocktailColor(0xFFC1613A),
    BeerColor(0xFFC79732),
    CiderColor(0xFF9B8C35),
    NonAlcoholicDrinkColor(0xFF4F7D9D),
}

enum class BrandSpacing(val value: Int) {
    Xs(4),
    Sm(8),
    Md(12),
    Lg(16),
    Xl(20),
    Xxl(28),
}

enum class BrandRadius(val value: Int) {
    Sm(8),
    Md(12),
    Pill(999),
    Field(16),
    Card(18),
    PanelCompact(22),
    Panel(26),
    HeroCompact(24),
    Hero(30),
}

enum class BrandSize(val value: Int) {
    FormActionMinHeight(54),
    ImageChipMinHeight(42),
    FormMaxWidth(1040),
}

enum class BrandTextStyle(val fontSize: Int, val lineHeight: Int, val fontWeight: Int) {
    DisplayLarge(32, 36, 700),
    HeadlineMedium(22, 28, 700),
    TitleMedium(16, 22, 600),
    BodyLarge(14, 22, 400),
    BodyMedium(13, 20, 400),
    LabelSmall(11, 14, 500),
}

enum class BrandFont(val fileName: String, val weight: Int) {
    Light("dm_sans_light.ttf", 300),
    Regular("dm_sans_regular.ttf", 400),
    Medium("dm_sans_medium.ttf", 500),
    Semibold("dm_sans_semibold.ttf", 600),
    Bold("dm_sans_bold.ttf", 700),
}
