package com.bachtiyar.tunertone

import androidx.compose.ui.graphics.Color
import org.json.JSONObject

private const val THEME_SCHEMA = "tunertone.theme"
private const val THEME_SCHEMA_VERSION = 1

enum class ThemeFontFamily { DEFAULT, SERIF, MONOSPACE, CURSIVE }
enum class ThemeFontWeight { NORMAL, MEDIUM, BOLD }
enum class ThemeShadowDirection { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, CENTER }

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
    val shadowDirection: ThemeShadowDirection = ThemeShadowDirection.TOP_LEFT
)

data class ThemeImportResult(
    val customization: ThemeCustomization,
    val ignoredMarketplaceMetadata: Boolean
)

object ThemeCustomizationCodec {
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

        val customization = ThemeCustomization(
            name = root.optString("name").ifBlank { "Tema impor" }.take(40),
            accentHex = readColorHex(tokens, "accent", "#43D9FF"),
            secondaryHex = readColorHex(tokens, "secondary", "#C9A7FF"),
            surfaceHex = readColorHex(tokens, "surface", "#182446"),
            onSurfaceHex = readColorHex(tokens, "onSurface", "#EAF1FF"),
            backgroundTopHex = readColorHex(tokens, "backgroundTop", "#102849"),
            backgroundMiddleHex = readColorHex(tokens, "backgroundMiddle", "#141B3A"),
            backgroundBottomHex = readColorHex(tokens, "backgroundBottom", "#29183F"),
            fontFamily = ThemeFontFamily.entries.firstOrNull { it.name == tokens.optString("fontFamily") } ?: ThemeFontFamily.DEFAULT,
            typographyScale = tokens.optDouble("typographyScale", 1.0).toFloat().coerceIn(0.85f, 1.25f),
            fontWeight = ThemeFontWeight.entries.firstOrNull { it.name == tokens.optString("fontWeight") } ?: ThemeFontWeight.NORMAL,
            shapeScale = tokens.optDouble("shapeScale", 1.0).toFloat().coerceIn(0.5f, 1.5f),
            buttonCornerRadiusDp = tokens.optDouble("buttonCornerRadius", 50.0).toFloat().coerceIn(0f, 50f),
            cardCornerRadiusDp = tokens.optDouble("cardCornerRadius", 24.0).toFloat().coerceIn(4f, 36f),
            shadowStrength = tokens.optDouble("shadowStrength", 1.0).toFloat().coerceIn(0.1f, 2.0f),
            shadowDirection = ThemeShadowDirection.entries.firstOrNull { it.name == tokens.optString("shadowDirection") } ?: ThemeShadowDirection.TOP_LEFT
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
