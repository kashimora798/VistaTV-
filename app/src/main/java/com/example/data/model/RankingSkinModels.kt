package com.example.data.model

import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

enum class RankingSkinFillType(val jsonValue: String, val label: String) {
  SOLID("solid", "Solid"),
  GRADIENT("gradient", "Gradient"),
  OUTLINE("outline", "Outline"),
  THEME("theme", "Theme");

  companion object {
    fun fromJson(raw: String?): RankingSkinFillType {
      val clean = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
      return entries.firstOrNull { it.jsonValue == clean || it.name.lowercase(Locale.ROOT) == clean }
        ?: THEME
    }
  }
}

enum class RankingSkinAnimation(val jsonValue: String, val label: String) {
  NONE("none", "Static"),
  SHIMMER("shimmer", "Shimmer"),
  GRADIENT_FLOW("gradient-flow", "Gradient Flow"),
  PULSE_GLOW("pulse-glow", "Pulse Glow");

  companion object {
    fun fromJson(raw: String?): RankingSkinAnimation {
      val clean = raw?.trim()?.lowercase(Locale.ROOT)?.replace('_', '-').orEmpty()
      return entries.firstOrNull { it.jsonValue == clean } ?: NONE
    }
  }
}

/**
 * Visual-only custom ranking numeral skin.
 * Layout/geometry properties (height, size, font-size, margins, padding, position, scale)
 * are intentionally excluded and ignored during parsing so ranking alignment stays locked.
 */
data class RankingSkin(
  val id: String = UUID.randomUUID().toString(),
  val name: String = "Custom Skin",
  val fillType: RankingSkinFillType = RankingSkinFillType.THEME,
  val colors: List<String> = listOf("accent"),
  val gradientAngle: Float = 180f,
  val fadeBottom: Boolean = true,
  val strokeColor: String? = null,
  val strokeWidth: Float = 0f,
  val glowColor: String? = null,
  val glowBlur: Float = 0f,
  val animation: RankingSkinAnimation = RankingSkinAnimation.NONE,
  val animationSpeed: Float = 4f,
)

object RankingSkinCodec {
  const val MAX_SKINS = 24
  const val MIN_STROKE_WIDTH = 0f
  const val MAX_STROKE_WIDTH = 3f
  const val MIN_GLOW_BLUR = 0f
  const val MAX_GLOW_BLUR = 28f
  const val MIN_ANIMATION_SPEED_SEC = 1.5f
  const val MAX_ANIMATION_SPEED_SEC = 10f

  private val HEX_3 = Regex("^#?([0-9A-Fa-f]{3})$")
  private val HEX_6 = Regex("^#?([0-9A-Fa-f]{6})$")
  private val HEX_8 = Regex("^#?([0-9A-Fa-f]{8})$")

  val SAMPLE_TEMPLATE_JSON: String =
    """
    {
      "name": "Cyber Accent Flow",
      "fillType": "gradient",
      "colors": ["accent", "#A855F7", "#22D3EE"],
      "gradientAngle": 180,
      "fadeBottom": true,
      "strokeColor": "#FFFFFF",
      "strokeWidth": 1.0,
      "glowColor": "accent",
      "glowBlur": 10,
      "animation": "shimmer",
      "animationSpeed": 3.5
    }
    """.trimIndent()

  val EXPORT_SAMPLE_JSON: String =
    """
    {
      "name": "Solar Gold Outline",
      "fillType": "outline",
      "colors": ["#FFD60A", "#FF8C00"],
      "gradientAngle": 160,
      "fadeBottom": true,
      "strokeColor": "#FFD60A",
      "strokeWidth": 2.2,
      "glowColor": "#FF8C00",
      "glowBlur": 12,
      "animation": "pulse-glow",
      "animationSpeed": 3.2
    }
    """.trimIndent()

  fun normalizeColorToken(raw: String?): String? {
    val clean = raw?.trim().orEmpty()
    if (clean.isEmpty()) return null
    if (clean.equals("accent", ignoreCase = true) || clean.equals("var(--accent)", ignoreCase = true)) {
      return "accent"
    }
    HEX_3.matchEntire(clean)?.let { match ->
      val digits = match.groupValues[1].uppercase(Locale.ROOT)
      val r = digits[0]
      val g = digits[1]
      val b = digits[2]
      return "#$r$r$g$g$b$b"
    }
    HEX_6.matchEntire(clean)?.let { match ->
      return "#${match.groupValues[1].uppercase(Locale.ROOT)}"
    }
    HEX_8.matchEntire(clean)?.let { match ->
      return "#${match.groupValues[1].uppercase(Locale.ROOT)}"
    }
    return null
  }

  fun resolveColor(token: String?, accentColor: Color, fallback: Color = accentColor): Color {
    val normalized = normalizeColorToken(token) ?: return fallback
    if (normalized == "accent") return accentColor
    return runCatching {
      Color(android.graphics.Color.parseColor(normalized))
    }.getOrDefault(fallback)
  }

  private fun normalizeAngle(raw: Double): Float {
    if (raw.isNaN() || raw.isInfinite()) return 180f
    val mod = (raw % 360.0).let { if (it < 0.0) it + 360.0 else it }
    return mod.toFloat()
  }

  private fun clampFloat(raw: Double, minVal: Float, maxVal: Float, fallback: Float): Float {
    if (raw.isNaN() || raw.isInfinite()) return fallback
    return raw.toFloat().coerceIn(minVal, maxVal)
  }

  /**
   * Shared strict validator & sanitizer for BOTH pasted JSON and imported `.json` files.
   * Only whitelisted visual fields are read; layout/geometry keys are strictly ignored.
   */
  fun parseAndSanitize(rawJson: String?): Result<RankingSkin> {
    val trimmed = rawJson?.trim().orEmpty()
    if (trimmed.isEmpty()) {
      return Result.failure(IllegalArgumentException("Paste ranking-skin JSON or import a .json file first."))
    }
    val obj =
      try {
        JSONObject(trimmed)
      } catch (_: Exception) {
        return Result.failure(IllegalArgumentException("Invalid JSON format. Please check brackets and quotes."))
      }

    val rawName =
      if (obj.has("name") && !obj.isNull("name")) obj.optString("name", "").trim() else ""
    val safeName =
      rawName
        .replace(Regex("[\\r\\n\\t]+"), " ")
        .take(48)
        .ifBlank { "Custom Ranking Skin" }

    val fillTypeRaw = if (obj.has("fillType") && !obj.isNull("fillType")) obj.optString("fillType") else null
    if (fillTypeRaw != null) {
      val lc = fillTypeRaw.trim().lowercase(Locale.ROOT)
      if (lc.isNotEmpty() && lc !in setOf("solid", "gradient", "outline", "theme")) {
        return Result.failure(
          IllegalArgumentException("Unsupported fillType '$fillTypeRaw'. Use solid, gradient, outline, or theme.")
        )
      }
    }
    val fillType = RankingSkinFillType.fromJson(fillTypeRaw)

    val parsedColors = mutableListOf<String>()
    if (obj.has("colors") && !obj.isNull("colors")) {
      val arr = obj.opt("colors")
      if (arr !is JSONArray) {
        return Result.failure(IllegalArgumentException("\"colors\" must be a JSON array of hex colors or \"accent\"."))
      }
      for (i in 0 until arr.length().coerceAtMost(8)) {
        val rawToken = arr.optString(i, "")
        val normalized = normalizeColorToken(rawToken)
        if (normalized != null) {
          parsedColors.add(normalized)
        }
      }
      if (parsedColors.isEmpty()) {
        return Result.failure(IllegalArgumentException("No valid colors found. Use hex (#RRGGBB) or \"accent\"."))
      }
    }
    val safeColors =
      when {
        parsedColors.isNotEmpty() -> parsedColors.take(6)
        fillType == RankingSkinFillType.THEME -> listOf("accent")
        else -> listOf("accent")
      }

    val angle =
      if (obj.has("gradientAngle") && !obj.isNull("gradientAngle")) {
        normalizeAngle(obj.optDouble("gradientAngle", 180.0))
      } else {
        180f
      }

    val fadeBottom =
      if (obj.has("fadeBottom") && !obj.isNull("fadeBottom")) {
        obj.optBoolean("fadeBottom", true)
      } else {
        true
      }

    val strokeColor =
      if (obj.has("strokeColor") && !obj.isNull("strokeColor")) {
        normalizeColorToken(obj.optString("strokeColor"))
      } else {
        null
      }

    val strokeWidth =
      if (obj.has("strokeWidth") && !obj.isNull("strokeWidth")) {
        clampFloat(obj.optDouble("strokeWidth", 0.0), MIN_STROKE_WIDTH, MAX_STROKE_WIDTH, 0f)
      } else {
        if (fillType == RankingSkinFillType.OUTLINE) 2f else 0f
      }

    val glowColor =
      if (obj.has("glowColor") && !obj.isNull("glowColor")) {
        normalizeColorToken(obj.optString("glowColor"))
      } else {
        null
      }

    val glowBlur =
      if (obj.has("glowBlur") && !obj.isNull("glowBlur")) {
        clampFloat(obj.optDouble("glowBlur", 0.0), MIN_GLOW_BLUR, MAX_GLOW_BLUR, 0f)
      } else {
        0f
      }

    val animRaw = if (obj.has("animation") && !obj.isNull("animation")) obj.optString("animation") else null
    if (animRaw != null) {
      val lc = animRaw.trim().lowercase(Locale.ROOT).replace('_', '-')
      if (lc.isNotEmpty() && lc !in setOf("none", "shimmer", "gradient-flow", "pulse-glow")) {
        return Result.failure(
          IllegalArgumentException("Unsupported animation '$animRaw'. Use none, shimmer, gradient-flow, or pulse-glow.")
        )
      }
    }
    val animation = RankingSkinAnimation.fromJson(animRaw)

    val animationSpeed =
      if (obj.has("animationSpeed") && !obj.isNull("animationSpeed")) {
        clampFloat(
          obj.optDouble("animationSpeed", 4.0),
          MIN_ANIMATION_SPEED_SEC,
          MAX_ANIMATION_SPEED_SEC,
          4f,
        )
      } else {
        4f
      }

    return Result.success(
      RankingSkin(
        id = "skin_${UUID.randomUUID().toString().replace("-", "").take(12)}",
        name = safeName,
        fillType = fillType,
        colors = safeColors,
        gradientAngle = angle,
        fadeBottom = fadeBottom,
        strokeColor = strokeColor,
        strokeWidth = strokeWidth,
        glowColor = glowColor,
        glowBlur = glowBlur,
        animation = animation,
        animationSpeed = animationSpeed,
      )
    )
  }

  @Suppress("USELESS_CAST", "UNNECESSARY_SAFE_CALL")
  fun sanitizeSkin(raw: RankingSkin?): RankingSkin? {
    val item = raw ?: return null
    val cleanId = (item.id as String?)?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val cleanName =
      (item.name as String?)
        ?.trim()
        ?.replace(Regex("[\\r\\n\\t]+"), " ")
        ?.take(48)
        ?.ifBlank { "Custom Ranking Skin" }
        ?: "Custom Ranking Skin"
    val cleanColors =
      (item.colors as List<String?>?)
        .orEmpty()
        .mapNotNull { normalizeColorToken(it) }
        .take(6)
        .ifEmpty { listOf("accent") }
    val fill = (item.fillType as RankingSkinFillType?) ?: RankingSkinFillType.THEME
    val anim = (item.animation as RankingSkinAnimation?) ?: RankingSkinAnimation.NONE
    return RankingSkin(
      id = cleanId,
      name = cleanName,
      fillType = fill,
      colors = cleanColors,
      gradientAngle = if (item.gradientAngle.isNaN() || item.gradientAngle.isInfinite()) 180f else ((item.gradientAngle % 360f) + 360f) % 360f,
      fadeBottom = item.fadeBottom,
      strokeColor = normalizeColorToken(item.strokeColor as String?),
      strokeWidth = item.strokeWidth.coerceIn(MIN_STROKE_WIDTH, MAX_STROKE_WIDTH),
      glowColor = normalizeColorToken(item.glowColor as String?),
      glowBlur = item.glowBlur.coerceIn(MIN_GLOW_BLUR, MAX_GLOW_BLUR),
      animation = anim,
      animationSpeed = item.animationSpeed.coerceIn(MIN_ANIMATION_SPEED_SEC, MAX_ANIMATION_SPEED_SEC),
    )
  }

  fun sanitizeList(raw: List<RankingSkin?>?): List<RankingSkin> =
    raw.orEmpty()
      .mapNotNull(::sanitizeSkin)
      .distinctBy { it.id }
      .take(MAX_SKINS)
}
