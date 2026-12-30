package com.example.data.local

import android.content.Context
import com.example.data.model.ProfileAccountSnapshot
import com.example.data.model.ProfileAvatarFrame
import com.example.data.model.ProfileAvatarType
import com.example.data.model.ProfileCoverStyle
import com.example.data.model.ProfileNameEffect
import com.example.data.model.ProfilePresetAvatar
import com.example.data.model.VistaUserProfile
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * Tiny synchronous SharedPreferences cache storing ONLY profile-chooser summary fields
 * (no library, history, addons, ranking skins, or vault payloads) so cold start can draw
 * "Who's watching?" on frame 1 in < 1–2ms without waiting for Room or full DataStore decoding.
 */
data class StartupProfileSlotSummary(
  val slotId: String = "profile_1",
  val name: String = "",
  val avatarType: String = ProfileAvatarType.INITIAL.name,
  val presetAvatarId: String = ProfilePresetAvatar.NOVA.id,
  val photoPath: String? = null,
  val avatarFrame: String = ProfileAvatarFrame.NONE.name,
  val accentColorHex: Long = 0xFF3B8EF3L,
  val nameEffect: String = ProfileNameEffect.SOLID.name,
  val coverStyle: String = ProfileCoverStyle.COLOR.name,
) {
  fun toSnapshot(): ProfileAccountSnapshot =
    ProfileAccountSnapshot(
      slotId = slotId.ifBlank { "profile_1" },
      profile =
        VistaUserProfile(
          name = name,
          avatarType = runCatching { ProfileAvatarType.valueOf(avatarType) }.getOrDefault(ProfileAvatarType.INITIAL),
          presetAvatarId = presetAvatarId.ifBlank { ProfilePresetAvatar.NOVA.id },
          photoPath = photoPath?.takeIf { it.isNotBlank() },
          avatarFrame = runCatching { ProfileAvatarFrame.valueOf(avatarFrame) }.getOrDefault(ProfileAvatarFrame.NONE),
          accentColorHex = accentColorHex,
          nameEffect = runCatching { ProfileNameEffect.valueOf(nameEffect) }.getOrDefault(ProfileNameEffect.SOLID),
          coverStyle = runCatching { ProfileCoverStyle.valueOf(coverStyle) }.getOrDefault(ProfileCoverStyle.COLOR),
        ),
    )
}

data class StartupProfileSnapshot(
  val onboardingComplete: Boolean = false,
  val activeProfileSlotId: String = "profile_1",
  val slots: List<ProfileAccountSnapshot> = emptyList(),
  val hasAppearance: Boolean = false,
  val themeMode: String? = null,
  val accentColor: String? = null,
  val customAccentHue: Float? = null,
  val customAccentHex: String? = null,
  val useGradientBackground: Boolean? = null,
  val homeHeroStyle: String? = null,
  val uiScale: Float? = null,
)

object StartupProfileCache {
  private const val PREFS_NAME = "vista_startup_profile_cache"
  private const val KEY_ONBOARDING_COMPLETE = "onboarding_complete"
  private const val KEY_ACTIVE_SLOT_ID = "active_slot_id"
  private const val KEY_SLOTS_JSON = "slots_json"
  private const val KEY_HAS_APPEARANCE = "has_appearance"
  private const val KEY_THEME_MODE = "theme_mode"
  private const val KEY_ACCENT_COLOR = "accent_color"
  private const val KEY_CUSTOM_ACCENT_HUE = "custom_accent_hue"
  private const val KEY_HAS_CUSTOM_ACCENT_HUE = "has_custom_accent_hue"
  private const val KEY_CUSTOM_ACCENT_HEX = "custom_accent_hex"
  private const val KEY_USE_GRADIENT_BG = "use_gradient_background"
  private const val KEY_HOME_HERO_STYLE = "home_hero_style"
  private const val KEY_UI_SCALE = "ui_scale"

  private val gson = Gson()
  private val listType = object : TypeToken<List<StartupProfileSlotSummary>>() {}.type

  fun load(context: Context): StartupProfileSnapshot =
    runCatching {
      val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      val onboardingComplete = prefs.getBoolean(KEY_ONBOARDING_COMPLETE, false)
      val activeSlotId = prefs.getString(KEY_ACTIVE_SLOT_ID, "profile_1").orEmpty().ifBlank { "profile_1" }
      val raw = prefs.getString(KEY_SLOTS_JSON, null)
      val summaries: List<StartupProfileSlotSummary> =
        if (raw.isNullOrBlank()) emptyList()
        else runCatching { gson.fromJson<List<StartupProfileSlotSummary>>(raw, listType) }.getOrNull().orEmpty()
      val hasAppearance = prefs.getBoolean(KEY_HAS_APPEARANCE, false)
      StartupProfileSnapshot(
        onboardingComplete = onboardingComplete,
        activeProfileSlotId = activeSlotId,
        slots = summaries.map { it.toSnapshot() },
        hasAppearance = hasAppearance,
        themeMode = prefs.getString(KEY_THEME_MODE, null)?.takeIf { it.isNotBlank() },
        accentColor = prefs.getString(KEY_ACCENT_COLOR, null)?.takeIf { it.isNotBlank() },
        customAccentHue = if (prefs.getBoolean(KEY_HAS_CUSTOM_ACCENT_HUE, false)) prefs.getFloat(KEY_CUSTOM_ACCENT_HUE, 212f) else null,
        customAccentHex = prefs.getString(KEY_CUSTOM_ACCENT_HEX, null)?.takeIf { it.isNotBlank() },
        useGradientBackground = if (hasAppearance) prefs.getBoolean(KEY_USE_GRADIENT_BG, false) else null,
        homeHeroStyle = prefs.getString(KEY_HOME_HERO_STYLE, null)?.takeIf { it.isNotBlank() },
        uiScale = if (hasAppearance) prefs.getFloat(KEY_UI_SCALE, 1f) else null,
      )
    }.getOrElse { StartupProfileSnapshot() }

  fun save(
    context: Context,
    onboardingComplete: Boolean,
    activeProfileSlotId: String,
    slots: List<ProfileAccountSnapshot>,
  ) {
    runCatching {
      val summaries =
        slots.map { slot ->
          StartupProfileSlotSummary(
            slotId = slot.slotId,
            name = slot.profile.name,
            avatarType = slot.profile.avatarType.name,
            presetAvatarId = slot.profile.presetAvatarId,
            photoPath = slot.profile.photoPath,
            avatarFrame = slot.profile.avatarFrame.name,
            accentColorHex = slot.profile.accentColorHex,
            nameEffect = slot.profile.nameEffect.name,
            coverStyle = slot.profile.coverStyle.name,
          )
        }
      context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_ONBOARDING_COMPLETE, onboardingComplete)
        .putString(KEY_ACTIVE_SLOT_ID, activeProfileSlotId.ifBlank { "profile_1" })
        .putString(KEY_SLOTS_JSON, gson.toJson(summaries))
        .apply()
    }
  }

  fun saveAppearance(
    context: Context,
    themeMode: String,
    accentColor: String,
    customAccentHue: Float?,
    customAccentHex: String?,
    useGradientBackground: Boolean,
    homeHeroStyle: String,
    uiScale: Float,
  ) {
    runCatching {
      val editor =
        context.applicationContext
          .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
          .edit()
          .putBoolean(KEY_HAS_APPEARANCE, true)
          .putString(KEY_THEME_MODE, themeMode)
          .putString(KEY_ACCENT_COLOR, accentColor)
          .putBoolean(KEY_HAS_CUSTOM_ACCENT_HUE, customAccentHue != null)
          .putBoolean(KEY_USE_GRADIENT_BG, useGradientBackground)
          .putString(KEY_HOME_HERO_STYLE, homeHeroStyle)
          .putFloat(KEY_UI_SCALE, uiScale)
      if (customAccentHue != null) {
        editor.putFloat(KEY_CUSTOM_ACCENT_HUE, customAccentHue)
      } else {
        editor.remove(KEY_CUSTOM_ACCENT_HUE)
      }
      if (!customAccentHex.isNullOrBlank()) {
        editor.putString(KEY_CUSTOM_ACCENT_HEX, customAccentHex)
      } else {
        editor.remove(KEY_CUSTOM_ACCENT_HEX)
      }
      editor.apply()
    }
  }

  private const val KEY_HIDDEN_HOME_PREFIX = "hidden_home_catalogs_"
  private val hiddenCatalogsCache = java.util.concurrent.ConcurrentHashMap<String, Set<String>>()

  private fun hiddenCatalogsKey(slotId: String): String =
    "$KEY_HIDDEN_HOME_PREFIX${slotId.trim().ifBlank { "profile_1" }}"

  fun loadHiddenHomeCatalogs(context: Context, slotId: String): Set<String> {
    val key = hiddenCatalogsKey(slotId)
    hiddenCatalogsCache[key]?.let { return it }
    return runCatching {
      context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getStringSet(key, emptySet())
        ?.map { it.trim() }
        ?.filter { it.isNotBlank() }
        ?.toSet()
        .orEmpty()
    }.getOrDefault(emptySet()).also { hiddenCatalogsCache[key] = it }
  }

  fun saveHiddenHomeCatalogs(context: Context, slotId: String, hiddenIds: Set<String>) {
    val key = hiddenCatalogsKey(slotId)
    val cleanSet = hiddenIds.map { it.trim() }.filter { it.isNotBlank() }.toSet()
    hiddenCatalogsCache[key] = cleanSet
    runCatching {
      val clean = HashSet<String>(cleanSet)
      context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putStringSet(key, clean)
        .apply()
    }
  }
}
