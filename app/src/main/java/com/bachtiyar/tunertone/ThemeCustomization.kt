package com.bachtiyar.tunertone

import androidx.compose.ui.graphics.Color
import org.json.JSONObject

private const val THEME_SCHEMA = "tunertone.theme"
private const val THEME_SCHEMA_VERSION = 1

enum class ThemeFontFamily { DEFAULT, SERIF, MONOSPACE, CURSIVE }
enum class ThemeFontWeight { NORMAL, MEDIUM, BOLD }
enum class ThemeShadowDirection { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, CENTER }
enum class ThemeBackgroundStyle { SOLID, GRADIENT, TRANSPARENT }

data class ComponentStyle(
    val bgStyle: ThemeBackgroundStyle = ThemeBackgroundStyle.SOLID,
    val bgColorHex: String = "#182446",
    val bgGradientEndHex: String = "#141B3A",
    val textColorHex: String = "#EAF1FF",
    val subtextColorHex: String = "#BAC9E6",
    val accentColorHex: String = "#43D9FF",
    val borderColorHex: String = "#344C7B",
    val borderWidthDp: Float = 1.0f,
    val cornerRadiusDp: Float = 20f,
    val shadowStrength: Float = 1.0f
)

data class PlayButtonProperties(
    val bgColorHex: String = "#43D9FF",
    val iconColorHex: String = "#002D42",
    val cornerRadiusDp: Float = 50f,
    val shadowStrength: Float = 1.0f
)

data class NextButtonProperties(
    val bgColorHex: String = "#182446",
    val iconColorHex: String = "#43D9FF",
    val cornerRadiusDp: Float = 50f,
    val shadowStrength: Float = 0.8f
)

data class PrevButtonProperties(
    val bgColorHex: String = "#182446",
    val iconColorHex: String = "#43D9FF",
    val cornerRadiusDp: Float = 50f,
    val shadowStrength: Float = 0.8f
)

data class ShuffleButtonProperties(
    val activeColorHex: String = "#C9A7FF",
    val inactiveColorHex: String = "#BAC9E6",
    val cornerRadiusDp: Float = 50f
)

data class RepeatButtonProperties(
    val activeColorHex: String = "#C9A7FF",
    val inactiveColorHex: String = "#BAC9E6",
    val cornerRadiusDp: Float = 50f
)

data class CardProperties(
    val bgColorHex: String = "#182446",
    val textColorHex: String = "#EAF1FF",
    val subtextColorHex: String = "#BAC9E6",
    val cornerRadiusDp: Float = 24f,
    val shadowStrength: Float = 1.0f
)

data class ProfileProperties(
    val bgColorHex: String = "#182446",
    val textColorHex: String = "#EAF1FF",
    val accentColorHex: String = "#43D9FF",
    val cornerRadiusDp: Float = 24f,
    val shadowStrength: Float = 1.0f
)

data class FriendsProperties(
    val bgColorHex: String = "#182446",
    val textColorHex: String = "#EAF1FF",
    val accentColorHex: String = "#C9A7FF",
    val cornerRadiusDp: Float = 24f,
    val shadowStrength: Float = 1.0f
)

data class NavbarProperties(
    val bgColorHex: String = "#182446",
    val activeColorHex: String = "#43D9FF",
    val inactiveColorHex: String = "#BAC9E6",
    val cornerRadiusDp: Float = 24f,
    val shadowStrength: Float = 1.0f
)

data class ThemeCustomization(
    val name: String = "Aurora",
    val accentHex: String = "#43D9FF",
    val secondaryHex: String = "#C9A7FF",
    val surfaceHex: String = "#182446",
    val onSurfaceHex: String = "#EAF1FF",
    val backgroundTopHex: String = "#102849",
    val backgroundMiddleHex: String = "#141B3A",
    val backgroundBottomHex: String = "#29183F",
    val fontFamily: ThemeFontFamily = ThemeFontFamily.DEFAULT,
    val typographyScale: Float = 1f,
    val fontWeight: ThemeFontWeight = ThemeFontWeight.NORMAL,
    val shapeScale: Float = 1f,
    val buttonCornerRadiusDp: Float = 50f,
    val cardCornerRadiusDp: Float = 24f,
    val shadowStrength: Float = 1f,
    val shadowDirection: ThemeShadowDirection = ThemeShadowDirection.TOP_LEFT,

    // Independent Component Customizations
    val trackCard: ComponentStyle = ComponentStyle(bgColorHex = "#182446", textColorHex = "#EAF1FF", subtextColorHex = "#BAC9E6", cornerRadiusDp = 18f, borderWidthDp = 1f, borderColorHex = "#344C7B"),
    val playerCard: ComponentStyle = ComponentStyle(bgColorHex = "#182446", textColorHex = "#EAF1FF", subtextColorHex = "#BAC9E6", cornerRadiusDp = 24f, borderWidthDp = 1f, borderColorHex = "#344C7B"),
    val playControllerPanel: ComponentStyle = ComponentStyle(bgColorHex = "#182446", cornerRadiusDp = 24f, borderWidthDp = 1f, borderColorHex = "#344C7B"),
    val navbar: ComponentStyle = ComponentStyle(bgColorHex = "#182446", accentColorHex = "#43D9FF", textColorHex = "#BAC9E6", cornerRadiusDp = 24f, borderWidthDp = 1f, borderColorHex = "#344C7B"),
    val profileCard: ComponentStyle = ComponentStyle(bgColorHex = "#182446", textColorHex = "#EAF1FF", subtextColorHex = "#BAC9E6", accentColorHex = "#43D9FF", cornerRadiusDp = 24f, borderWidthDp = 1f, borderColorHex = "#344C7B"),
    val friendsCard: ComponentStyle = ComponentStyle(bgColorHex = "#182446", textColorHex = "#EAF1FF", subtextColorHex = "#BAC9E6", accentColorHex = "#C9A7FF", cornerRadiusDp = 24f, borderWidthDp = 1f, borderColorHex = "#344C7B"),

    // Buttons
    val playButton: PlayButtonProperties = PlayButtonProperties(),
    val nextButton: NextButtonProperties = NextButtonProperties(),
    val prevButton: PrevButtonProperties = PrevButtonProperties(),
    val shuffleButton: ShuffleButtonProperties = ShuffleButtonProperties(),
    val repeatButton: RepeatButtonProperties = RepeatButtonProperties(),
    val card: CardProperties = CardProperties(),
    val profile: ProfileProperties = ProfileProperties(),
    val friends: FriendsProperties = FriendsProperties(),
    val navbarProps: NavbarProperties = NavbarProperties()
) {
    val playButtonHex: String get() = playButton.bgColorHex
    val nextButtonHex: String get() = nextButton.iconColorHex
    val prevButtonHex: String get() = prevButton.iconColorHex
    val shuffleButtonHex: String get() = shuffleButton.activeColorHex
    val repeatButtonHex: String get() = repeatButton.activeColorHex
    val playButtonRadiusDp: Float get() = playButton.cornerRadiusDp
    val nextButtonRadiusDp: Float get() = nextButton.cornerRadiusDp
    val prevButtonRadiusDp: Float get() = prevButton.cornerRadiusDp
}

data class ThemeImportResult(
    val customization: ThemeCustomization,
    val ignoredMarketplaceMetadata: Boolean
)

object ThemeCustomizationCodec {
    private fun encodeStyle(style: ComponentStyle): JSONObject = JSONObject().apply {
        put("bgStyle", style.bgStyle.name)
        put("bgColor", style.bgColorHex)
        put("bgGradientEnd", style.bgGradientEndHex)
        put("textColor", style.textColorHex)
        put("subtextColor", style.subtextColorHex)
        put("accentColor", style.accentColorHex)
        put("borderColor", style.borderColorHex)
        put("borderWidth", style.borderWidthDp.toDouble())
        put("cornerRadius", style.cornerRadiusDp.toDouble())
        put("shadow", style.shadowStrength.toDouble())
    }

    private fun decodeStyle(obj: JSONObject?, fallbackBg: String, fallbackText: String, fallbackSubtext: String, fallbackAccent: String, fallbackRadius: Float): ComponentStyle {
        if (obj == null) return ComponentStyle(bgColorHex = fallbackBg, textColorHex = fallbackText, subtextColorHex = fallbackSubtext, accentColorHex = fallbackAccent, cornerRadiusDp = fallbackRadius)
        val styleEnum = ThemeBackgroundStyle.entries.firstOrNull { it.name == obj.optString("bgStyle") } ?: ThemeBackgroundStyle.SOLID
        return ComponentStyle(
            bgStyle = styleEnum,
            bgColorHex = readColorHex(obj, "bgColor", fallbackBg),
            bgGradientEndHex = readColorHex(obj, "bgGradientEnd", fallbackBg),
            textColorHex = readColorHex(obj, "textColor", fallbackText),
            subtextColorHex = readColorHex(obj, "subtextColor", fallbackSubtext),
            accentColorHex = readColorHex(obj, "accentColor", fallbackAccent),
            borderColorHex = readColorHex(obj, "borderColor", "#344C7B"),
            borderWidthDp = obj.optDouble("borderWidth", 1.0).toFloat().coerceIn(0f, 6f),
            cornerRadiusDp = obj.optDouble("cornerRadius", fallbackRadius.toDouble()).toFloat().coerceIn(0f, 50f),
            shadowStrength = obj.optDouble("shadow", 1.0).toFloat().coerceIn(0f, 2f)
        )
    }

    fun encode(customization: ThemeCustomization): String {
        return JSONObject().apply {
            put("schema", THEME_SCHEMA)
            put("version", THEME_SCHEMA_VERSION)
            put("name", customization.name)
            put(
                "tokens",
                JSONObject().apply {
                    put("accent", customization.accentHex)
                    put("secondary", customization.secondaryHex)
                    put("surface", customization.surfaceHex)
                    put("onSurface", customization.onSurfaceHex)
                    put("backgroundTop", customization.backgroundTopHex)
                    put("backgroundMiddle", customization.backgroundMiddleHex)
                    put("backgroundBottom", customization.backgroundBottomHex)
                    put("fontFamily", customization.fontFamily.name)
                    put("typographyScale", customization.typographyScale.toDouble())
                    put("fontWeight", customization.fontWeight.name)
                    put("shapeScale", customization.shapeScale.toDouble())
                    put("buttonCornerRadius", customization.buttonCornerRadiusDp.toDouble())
                    put("cardCornerRadius", customization.cardCornerRadiusDp.toDouble())
                    put("shadowStrength", customization.shadowStrength.toDouble())
                    put("shadowDirection", customization.shadowDirection.name)

                    // Scoped Component Properties
                    put("trackCardStyle", encodeStyle(customization.trackCard))
                    put("playerCardStyle", encodeStyle(customization.playerCard))
                    put("playControllerStyle", encodeStyle(customization.playControllerPanel))
                    put("navbarStyle", encodeStyle(customization.navbar))
                    put("profileCardStyle", encodeStyle(customization.profileCard))
                    put("friendsCardStyle", encodeStyle(customization.friendsCard))

                    put("playButton", JSONObject().apply {
                        put("bgColor", customization.playButton.bgColorHex)
                        put("iconColor", customization.playButton.iconColorHex)
                        put("cornerRadius", customization.playButton.cornerRadiusDp.toDouble())
                        put("shadow", customization.playButton.shadowStrength.toDouble())
                    })
                    put("nextButton", JSONObject().apply {
                        put("bgColor", customization.nextButton.bgColorHex)
                        put("iconColor", customization.nextButton.iconColorHex)
                        put("cornerRadius", customization.nextButton.cornerRadiusDp.toDouble())
                        put("shadow", customization.nextButton.shadowStrength.toDouble())
                    })
                    put("prevButton", JSONObject().apply {
                        put("bgColor", customization.prevButton.bgColorHex)
                        put("iconColor", customization.prevButton.iconColorHex)
                        put("cornerRadius", customization.prevButton.cornerRadiusDp.toDouble())
                        put("shadow", customization.prevButton.shadowStrength.toDouble())
                    })
                    put("shuffleButton", JSONObject().apply {
                        put("activeColor", customization.shuffleButton.activeColorHex)
                        put("inactiveColor", customization.shuffleButton.inactiveColorHex)
                        put("cornerRadius", customization.shuffleButton.cornerRadiusDp.toDouble())
                    })
                    put("repeatButton", JSONObject().apply {
                        put("activeColor", customization.repeatButton.activeColorHex)
                        put("inactiveColor", customization.repeatButton.inactiveColorHex)
                        put("cornerRadius", customization.repeatButton.cornerRadiusDp.toDouble())
                    })
                }
            )
        }.toString(2)
    }

    fun decode(json: String): ThemeImportResult {
        val root = JSONObject(json)
        val schema = root.optString("schema")
        if (schema != THEME_SCHEMA) {
            throw IllegalArgumentException("Skema tema tidak dikenali.")
        }
        val version = root.optInt("version", -1)
        if (version != THEME_SCHEMA_VERSION) {
            throw IllegalArgumentException("Versi tema tidak didukung.")
        }
        val tokens = root.optJSONObject("tokens")
            ?: throw IllegalArgumentException("Token tema tidak ditemukan.")

        val accent = readColorHex(tokens, "accent", "#43D9FF")
        val secondary = readColorHex(tokens, "secondary", "#C9A7FF")
        val surface = readColorHex(tokens, "surface", "#182446")
        val onSurface = readColorHex(tokens, "onSurface", "#EAF1FF")
        val cardRadius = tokens.optDouble("cardCornerRadius", 24.0).toFloat().coerceIn(4f, 36f)
        val btnRadius = tokens.optDouble("buttonCornerRadius", 50.0).toFloat().coerceIn(0f, 50f)
        val shadowStr = tokens.optDouble("shadowStrength", 1.0).toFloat().coerceIn(0.1f, 2.0f)

        val pbObj = tokens.optJSONObject("playButton")
        val nbObj = tokens.optJSONObject("nextButton")
        val prevObj = tokens.optJSONObject("prevButton")
        val shObj = tokens.optJSONObject("shuffleButton")
        val rpObj = tokens.optJSONObject("repeatButton")

        val trackCardStyle = decodeStyle(tokens.optJSONObject("trackCardStyle"), surface, onSurface, "#BAC9E6", accent, 18f)
        val playerCardStyle = decodeStyle(tokens.optJSONObject("playerCardStyle"), surface, onSurface, "#BAC9E6", accent, cardRadius)
        val playControllerStyle = decodeStyle(tokens.optJSONObject("playControllerStyle"), surface, onSurface, "#BAC9E6", accent, cardRadius)
        val navbarStyle = decodeStyle(tokens.optJSONObject("navbarStyle"), surface, onSurface, "#BAC9E6", accent, cardRadius)
        val profileCardStyle = decodeStyle(tokens.optJSONObject("profileCardStyle"), surface, onSurface, "#BAC9E6", accent, cardRadius)
        val friendsCardStyle = decodeStyle(tokens.optJSONObject("friendsCardStyle"), surface, onSurface, "#BAC9E6", secondary, cardRadius)

        val playBtn = PlayButtonProperties(
            bgColorHex = readColorHex(pbObj ?: JSONObject(), "bgColor", accent),
            iconColorHex = readColorHex(pbObj ?: JSONObject(), "iconColor", "#002D42"),
            cornerRadiusDp = (pbObj?.optDouble("cornerRadius", btnRadius.toDouble()) ?: btnRadius.toDouble()).toFloat().coerceIn(0f, 50f),
            shadowStrength = (pbObj?.optDouble("shadow", shadowStr.toDouble()) ?: shadowStr.toDouble()).toFloat().coerceIn(0.1f, 2.0f)
        )

        val nextBtn = NextButtonProperties(
            bgColorHex = readColorHex(nbObj ?: JSONObject(), "bgColor", surface),
            iconColorHex = readColorHex(nbObj ?: JSONObject(), "iconColor", accent),
            cornerRadiusDp = (nbObj?.optDouble("cornerRadius", btnRadius.toDouble()) ?: btnRadius.toDouble()).toFloat().coerceIn(0f, 50f),
            shadowStrength = (nbObj?.optDouble("shadow", shadowStr.toDouble()) ?: shadowStr.toDouble()).toFloat().coerceIn(0.1f, 2.0f)
        )

        val prevBtn = PrevButtonProperties(
            bgColorHex = readColorHex(prevObj ?: JSONObject(), "bgColor", surface),
            iconColorHex = readColorHex(prevObj ?: JSONObject(), "iconColor", accent),
            cornerRadiusDp = (prevObj?.optDouble("cornerRadius", btnRadius.toDouble()) ?: btnRadius.toDouble()).toFloat().coerceIn(0f, 50f),
            shadowStrength = (prevObj?.optDouble("shadow", shadowStr.toDouble()) ?: shadowStr.toDouble()).toFloat().coerceIn(0.1f, 2.0f)
        )

        val shuffleBtn = ShuffleButtonProperties(
            activeColorHex = readColorHex(shObj ?: JSONObject(), "activeColor", secondary),
            inactiveColorHex = readColorHex(shObj ?: JSONObject(), "inactiveColor", "#BAC9E6"),
            cornerRadiusDp = (shObj?.optDouble("cornerRadius", btnRadius.toDouble()) ?: btnRadius.toDouble()).toFloat().coerceIn(0f, 50f)
        )

        val repeatBtn = RepeatButtonProperties(
            activeColorHex = readColorHex(rpObj ?: JSONObject(), "activeColor", secondary),
            inactiveColorHex = readColorHex(rpObj ?: JSONObject(), "inactiveColor", "#BAC9E6"),
            cornerRadiusDp = (rpObj?.optDouble("cornerRadius", btnRadius.toDouble()) ?: btnRadius.toDouble()).toFloat().coerceIn(0f, 50f)
        )

        val customization = ThemeCustomization(
            name = root.optString("name").ifBlank { "Tema impor" }.take(40),
            accentHex = accent,
            secondaryHex = secondary,
            surfaceHex = surface,
            onSurfaceHex = onSurface,
            backgroundTopHex = readColorHex(tokens, "backgroundTop", "#102849"),
            backgroundMiddleHex = readColorHex(tokens, "backgroundMiddle", "#141B3A"),
            backgroundBottomHex = readColorHex(tokens, "backgroundBottom", "#29183F"),
            fontFamily = ThemeFontFamily.entries.firstOrNull { it.name == tokens.optString("fontFamily") } ?: ThemeFontFamily.DEFAULT,
            typographyScale = tokens.optDouble("typographyScale", 1.0).toFloat().coerceIn(0.85f, 1.25f),
            fontWeight = ThemeFontWeight.entries.firstOrNull { it.name == tokens.optString("fontWeight") } ?: ThemeFontWeight.NORMAL,
            shapeScale = tokens.optDouble("shapeScale", 1.0).toFloat().coerceIn(0.5f, 1.5f),
            buttonCornerRadiusDp = btnRadius,
            cardCornerRadiusDp = cardRadius,
            shadowStrength = shadowStr,
            shadowDirection = ThemeShadowDirection.entries.firstOrNull { it.name == tokens.optString("shadowDirection") } ?: ThemeShadowDirection.TOP_LEFT,

            trackCard = trackCardStyle,
            playerCard = playerCardStyle,
            playControllerPanel = playControllerStyle,
            navbar = navbarStyle,
            profileCard = profileCardStyle,
            friendsCard = friendsCardStyle,

            playButton = playBtn,
            nextButton = nextBtn,
            prevButton = prevBtn,
            shuffleButton = shuffleBtn,
            repeatButton = repeatBtn
        )
        val marketplace = root.optJSONObject("marketplace")
        val ignoredMetadata = marketplace?.has("price") == true || marketplace?.has("entitlement") == true
        return ThemeImportResult(customization, ignoredMetadata)
    }

    private fun readColorHex(tokens: JSONObject, key: String, fallback: String): String {
        val value = tokens.optString(key, fallback)
        if (value.isBlank() || value.matches(Regex("^#[0-9A-Fa-f]{6,8}$")).not()) {
            return fallback
        }
        return value.uppercase()
    }
}

fun String.toComposeColorOr(fallback: Color): Color =
    try {
        val raw = removePrefix("#")
        when (raw.length) {
            6 -> Color(raw.toLong(16) or 0xFF000000)
            8 -> Color(raw.toLong(16))
            else -> fallback
        }
    } catch (_: NumberFormatException) {
        fallback
    }

object ThemePresets {
    val Aurora = ThemeCustomization(
        name = "Aurora",
        accentHex = "#43D9FF",
        secondaryHex = "#C9A7FF",
        surfaceHex = "#182446",
        onSurfaceHex = "#EAF1FF",
        backgroundTopHex = "#102849",
        backgroundMiddleHex = "#141B3A",
        backgroundBottomHex = "#29183F",
        fontFamily = ThemeFontFamily.DEFAULT,
        typographyScale = 1f,
        fontWeight = ThemeFontWeight.NORMAL,
        shapeScale = 1f,
        buttonCornerRadiusDp = 50f,
        cardCornerRadiusDp = 24f,
        shadowStrength = 1f,
        shadowDirection = ThemeShadowDirection.TOP_LEFT
    )

    val Sunset = ThemeCustomization(
        name = "Sunset",
        accentHex = "#FF8A65",
        secondaryHex = "#FFD54F",
        surfaceHex = "#2A1815",
        onSurfaceHex = "#FFEBE6",
        backgroundTopHex = "#3A1C17",
        backgroundMiddleHex = "#2A1216",
        backgroundBottomHex = "#1A1025",
        fontFamily = ThemeFontFamily.SERIF,
        typographyScale = 1f,
        fontWeight = ThemeFontWeight.NORMAL,
        shapeScale = 1f,
        buttonCornerRadiusDp = 24f,
        cardCornerRadiusDp = 20f,
        shadowStrength = 1.1f,
        shadowDirection = ThemeShadowDirection.TOP_LEFT,
        trackCard = ComponentStyle(bgColorHex = "#2A1815", textColorHex = "#FFEBE6", subtextColorHex = "#FFD54F", cornerRadiusDp = 18f, borderWidthDp = 1f, borderColorHex = "#FF8A65"),
        playButton = PlayButtonProperties(bgColorHex = "#FF8A65", iconColorHex = "#FFFFFF", cornerRadiusDp = 24f),
        nextButton = NextButtonProperties(bgColorHex = "#2A1815", iconColorHex = "#FFD54F", cornerRadiusDp = 20f),
        prevButton = PrevButtonProperties(bgColorHex = "#2A1815", iconColorHex = "#FFD54F", cornerRadiusDp = 20f)
    )

    val Mint = ThemeCustomization(
        name = "Mint",
        accentHex = "#78FFD6",
        secondaryHex = "#80D8FF",
        surfaceHex = "#122623",
        onSurfaceHex = "#E0FFF7",
        backgroundTopHex = "#122A2B",
        backgroundMiddleHex = "#0F1F2B",
        backgroundBottomHex = "#1A1433",
        fontFamily = ThemeFontFamily.MONOSPACE,
        typographyScale = 1f,
        fontWeight = ThemeFontWeight.NORMAL,
        shapeScale = 1f,
        buttonCornerRadiusDp = 16f,
        cardCornerRadiusDp = 18f,
        shadowStrength = 0.9f,
        shadowDirection = ThemeShadowDirection.BOTTOM_RIGHT,
        trackCard = ComponentStyle(bgColorHex = "#122623", textColorHex = "#E0FFF7", subtextColorHex = "#80D8FF", cornerRadiusDp = 16f, borderWidthDp = 1f, borderColorHex = "#78FFD6"),
        playButton = PlayButtonProperties(bgColorHex = "#78FFD6", iconColorHex = "#0F1F2B", cornerRadiusDp = 16f),
        nextButton = NextButtonProperties(bgColorHex = "#122623", iconColorHex = "#80D8FF", cornerRadiusDp = 16f),
        prevButton = PrevButtonProperties(bgColorHex = "#122623", iconColorHex = "#80D8FF", cornerRadiusDp = 16f)
    )

    val Royal = ThemeCustomization(
        name = "Royal Purple",
        accentHex = "#C084FC",
        secondaryHex = "#F472B6",
        surfaceHex = "#25173B",
        onSurfaceHex = "#FAF5FF",
        backgroundTopHex = "#2C124D",
        backgroundMiddleHex = "#1E0E38",
        backgroundBottomHex = "#130726",
        fontFamily = ThemeFontFamily.CURSIVE,
        typographyScale = 1.05f,
        fontWeight = ThemeFontWeight.MEDIUM,
        shapeScale = 1.1f,
        buttonCornerRadiusDp = 50f,
        cardCornerRadiusDp = 28f,
        shadowStrength = 1.15f,
        shadowDirection = ThemeShadowDirection.TOP_RIGHT,
        trackCard = ComponentStyle(bgColorHex = "#25173B", textColorHex = "#FAF5FF", subtextColorHex = "#F472B6", cornerRadiusDp = 22f, borderWidthDp = 1f, borderColorHex = "#C084FC"),
        playButton = PlayButtonProperties(bgColorHex = "#C084FC", iconColorHex = "#FFFFFF", cornerRadiusDp = 50f),
        nextButton = NextButtonProperties(bgColorHex = "#25173B", iconColorHex = "#F472B6", cornerRadiusDp = 50f),
        prevButton = PrevButtonProperties(bgColorHex = "#25173B", iconColorHex = "#F472B6", cornerRadiusDp = 50f)
    )

    val Oled = ThemeCustomization(
        name = "Midnight OLED",
        accentHex = "#38BDF8",
        secondaryHex = "#818CF8",
        surfaceHex = "#0B0F17",
        onSurfaceHex = "#F8FAFC",
        backgroundTopHex = "#000000",
        backgroundMiddleHex = "#000000",
        backgroundBottomHex = "#000000",
        fontFamily = ThemeFontFamily.DEFAULT,
        typographyScale = 0.95f,
        fontWeight = ThemeFontWeight.NORMAL,
        shapeScale = 1f,
        buttonCornerRadiusDp = 8f,
        cardCornerRadiusDp = 16f,
        shadowStrength = 0.4f,
        shadowDirection = ThemeShadowDirection.CENTER,
        trackCard = ComponentStyle(bgColorHex = "#0B0F17", textColorHex = "#F8FAFC", subtextColorHex = "#818CF8", cornerRadiusDp = 12f, borderWidthDp = 1f, borderColorHex = "#38BDF8"),
        playButton = PlayButtonProperties(bgColorHex = "#38BDF8", iconColorHex = "#000000", cornerRadiusDp = 8f),
        nextButton = NextButtonProperties(bgColorHex = "#0B0F17", iconColorHex = "#818CF8", cornerRadiusDp = 8f),
        prevButton = PrevButtonProperties(bgColorHex = "#0B0F17", iconColorHex = "#818CF8", cornerRadiusDp = 8f)
    )

    val Amber = ThemeCustomization(
        name = "Retro Amber",
        accentHex = "#F59E0B",
        secondaryHex = "#D97706",
        surfaceHex = "#24180A",
        onSurfaceHex = "#FEF3C7",
        backgroundTopHex = "#2E1C0A",
        backgroundMiddleHex = "#1C1106",
        backgroundBottomHex = "#0F0903",
        fontFamily = ThemeFontFamily.MONOSPACE,
        typographyScale = 1f,
        fontWeight = ThemeFontWeight.BOLD,
        shapeScale = 0.95f,
        buttonCornerRadiusDp = 4f,
        cardCornerRadiusDp = 12f,
        shadowStrength = 1.2f,
        shadowDirection = ThemeShadowDirection.BOTTOM_LEFT,
        trackCard = ComponentStyle(bgColorHex = "#24180A", textColorHex = "#FEF3C7", subtextColorHex = "#D97706", cornerRadiusDp = 10f, borderWidthDp = 1f, borderColorHex = "#F59E0B"),
        playButton = PlayButtonProperties(bgColorHex = "#F59E0B", iconColorHex = "#0F0903", cornerRadiusDp = 4f),
        nextButton = NextButtonProperties(bgColorHex = "#24180A", iconColorHex = "#D97706", cornerRadiusDp = 4f),
        prevButton = PrevButtonProperties(bgColorHex = "#24180A", iconColorHex = "#D97706", cornerRadiusDp = 4f)
    )

    val all: List<ThemeCustomization> = listOf(Aurora, Sunset, Mint, Royal, Oled, Amber)
}

object ThemeColorPalettes {
    val SPECTRUM_BASE_COLORS = listOf(
        "#43D9FF", "#38BDF8", "#3B82F6", "#6366F1",
        "#8B5CF6", "#C084FC", "#EC4899", "#F43F5E",
        "#EF4444", "#F97316", "#F59E0B", "#10B981",
        "#84CC16", "#14B8A6", "#795548", "#182446",
        "#0B0F17", "#FFFFFF"
    )
    val ACCENTS = SPECTRUM_BASE_COLORS
    val SECONDARIES = SPECTRUM_BASE_COLORS
    val SURFACES = listOf(
        "#182446", "#122623", "#2A1815", "#1F1235",
        "#231C38", "#1E2229", "#111827", "#1E1E2E",
        "#0B0F17", "#2D3748"
    )
    val ON_SURFACES = listOf(
        "#EAF1FF", "#E0FFF7", "#FFEBE6", "#FBF9FE",
        "#F5EFFF", "#F8FAFC", "#FFFFFF", "#94A3B8"
    )
    val GRADIENTS = listOf(
        Triple("#102849", "#141B3A", "#29183F"),
        Triple("#3A1C17", "#2A1216", "#1A1025"),
        Triple("#122A2B", "#0F1F2B", "#1A1433"),
        Triple("#2B0938", "#19082B", "#0C061A"),
        Triple("#241A40", "#1A1633", "#131024"),
        Triple("#181B20", "#121418", "#0C0D10")
    )
}
