package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.addon.HomeFeedCatalogs
import com.example.data.addon.VodLibraryItem
import com.example.data.local.PreferencesRepository
import com.example.data.model.ProfileAudioPreference
import com.example.data.model.ProfileAvatarFrame
import com.example.data.model.ProfileAvatarType
import com.example.data.model.ProfileCatalogs
import com.example.data.model.ProfileContentInterest
import com.example.data.model.ProfileCoverStyle
import com.example.data.model.ProfileNameEffect
import com.example.data.model.ProfilePresetAvatar
import com.example.data.model.VistaUserProfile
import com.example.data.model.VistaVaultBackup
import com.example.data.model.VistaVaultSerializer
import com.example.ui.theme.vistaStringsFor
import com.example.ui.viewmodel.VodViewModel
import com.example.ui.viewmodel.WatchCategory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProfileAndOnboardingTest {

  @Test
  fun profileDefaultsAndHelpersWorkCleanly() {
    val guest = VistaUserProfile()
    assertEquals("Guest", guest.displayName())
    assertEquals("V", guest.initialLetter())
    assertEquals("English", guest.languageOption().englishName)

    val named =
      VistaUserProfile(
        name = "  aryan  ",
        languageCode = "hi",
        avatarType = ProfileAvatarType.PRESET,
        presetAvatarId = ProfilePresetAvatar.AURORA.id,
      )
    assertEquals("aryan", named.displayName())
    assertEquals("A", named.initialLetter())
    assertEquals("Hindi", named.languageOption().englishName)
    assertEquals("हिन्दी", named.languageOption().nativeName)
    assertEquals(listOf("en", "hi", "es", "ja", "pt"), ProfileCatalogs.languages.map { it.code })
    assertEquals("आगे बढ़ें", vistaStringsFor("hi").continueCta)
    assertEquals("Continuar", vistaStringsFor("es").continueCta)
    assertEquals("続ける", vistaStringsFor("ja").continueCta)
    assertEquals("Continuar", vistaStringsFor("pt").continueCta)
    assertTrue(ProfileCatalogs.genres.containsAll(listOf("Action", "Comedy", "Sci-Fi")))
  }

  @Test
  fun vaultBackupRoundTripAndValidation() {
    val profile =
      VistaUserProfile(
        name = "Kaito",
        languageCode = "ja",
        avatarType = ProfileAvatarType.PRESET,
        presetAvatarId = ProfilePresetAvatar.AMETHYST.id,
        avatarFrame = ProfileAvatarFrame.ORBIT,
        accentColorHex = 0xFF8B5CF6L,
        nameEffect = ProfileNameEffect.AURORA,
        coverStyle = ProfileCoverStyle.MIDNIGHT_AURORA,
        contentInterests = listOf(ProfileContentInterest.ANIME, ProfileContentInterest.MOVIES),
        favoriteGenres = listOf("Action", "Sci-Fi", "Thriller"),
        audioPreference = ProfileAudioPreference.SUBTITLES,
      )
    val backup =
      VistaVaultBackup(
        profile = profile,
        themeMode = "DARK",
        accentColor = "VIOLET",
        homeHeroStyle = "CURVED_SHEET",
        tmdbApiKey = "demo_tmdb_key",
        libraryItems =
          listOf(
            VodLibraryItem(
              id = "tt1375666",
              type = "movie",
              name = "Inception",
              poster = "https://example.com/p.jpg",
              year = "2010",
            )
          ),
      )

    val encoded = VistaVaultSerializer.encode(backup)
    val decodedResult = VistaVaultSerializer.decode(encoded)
    assertTrue(decodedResult.isSuccess)
    val restored = decodedResult.getOrNull()!!
    assertEquals("Kaito", restored.profile.name)
    assertEquals("ja", restored.profile.languageCode)
    assertEquals(ProfileAvatarFrame.ORBIT, restored.profile.avatarFrame)
    assertEquals(ProfileNameEffect.AURORA, restored.profile.nameEffect)
    assertEquals(ProfileCoverStyle.MIDNIGHT_AURORA, restored.profile.coverStyle)
    assertEquals(ProfileAudioPreference.SUBTITLES, restored.profile.audioPreference)
    assertEquals(listOf("Action", "Sci-Fi", "Thriller"), restored.profile.favoriteGenres)
    assertEquals(1, restored.libraryItems.size)

    assertTrue(VistaVaultSerializer.decode("").isFailure)
    assertTrue(VistaVaultSerializer.decode("{\"magic\":\"OTHER\"}").isFailure)
  }

  @Test
  fun preferencesRepositoryPersistsProfileAndOnboardingState() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = PreferencesRepository(context)

    val initialPrefs = repo.preferencesFlow.first()
    assertEquals(1.08f, initialPrefs.uiScale, 0.001f)
    assertEquals(HomeFeedCatalogs.HERO_CATALOG_MIXED, initialPrefs.homeHeroCatalogId)

    val profile =
      VistaUserProfile(
        name = "Maya",
        languageCode = "es",
        avatarFrame = ProfileAvatarFrame.FLAMES,
        nameEffect = ProfileNameEffect.BRIGHTNESS,
        contentInterests = listOf(ProfileContentInterest.ANIME, ProfileContentInterest.LIVE_TV),
        favoriteGenres = listOf("Sci-Fi", "Action"),
      )
    repo.completeOnboarding(profile)
    repo.setHomeHeroCatalogId(HomeFeedCatalogs.ROW_ANIME_HITS)

    val loaded = repo.preferencesFlow.first()
    assertTrue(loaded.onboardingComplete)
    assertNotNull(loaded.userProfile)
    assertEquals("Maya", loaded.userProfile?.name)
    assertEquals("es", loaded.userProfile?.languageCode)
    assertEquals(ProfileAvatarFrame.FLAMES, loaded.userProfile?.avatarFrame)
    assertEquals(ProfileNameEffect.BRIGHTNESS, loaded.userProfile?.nameEffect)
    assertEquals(HomeFeedCatalogs.ROW_ANIME_HITS, loaded.homeHeroCatalogId)

    val orderedIds =
      HomeFeedCatalogs.buildTasteOrderedRows(
        interests = profile.contentInterests,
        genres = profile.favoriteGenres,
        languageCode = "es",
      ).map { it.id }
    assertTrue(orderedIds.indexOf(HomeFeedCatalogs.ROW_ANIME_HITS) < orderedIds.indexOf(HomeFeedCatalogs.ROW_HORROR_MOVIES))
    assertTrue(orderedIds.indexOf(HomeFeedCatalogs.ROW_SCIFI_MOVIES) < orderedIds.indexOf(HomeFeedCatalogs.ROW_HORROR_MOVIES))

    repo.setOnboardingComplete(false)
    val reset = repo.preferencesFlow.first()
    assertFalse(reset.onboardingComplete)
  }

  @Test
  fun vodViewModelMapsProfileInterestsToInitialWatchCategory() {
    val vm = VodViewModel()
    vm.applyPreferredWatchCategoryFromInterests(
      listOf(ProfileContentInterest.ANIME),
      force = true,
    )
    assertEquals(WatchCategory.ANIME, vm.state.value.selectedWatchCategory)

    vm.applyPreferredWatchCategoryFromInterests(
      listOf(ProfileContentInterest.TV_SHOWS),
      force = true,
    )
    assertEquals(WatchCategory.SERIES, vm.state.value.selectedWatchCategory)

    vm.applyPreferredWatchCategoryFromInterests(
      listOf(ProfileContentInterest.MOVIES, ProfileContentInterest.LIVE_TV),
      force = true,
    )
    assertEquals(WatchCategory.MOVIES, vm.state.value.selectedWatchCategory)
  }

  @Test
  fun multiProfileIsolationSupportsUpToThreeSlotsAndClampsThreshold() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = PreferencesRepository(context)

    val p1 = VistaUserProfile(name = "Alex", languageCode = "en")
    repo.completeOnboarding(p1)
    repo.saveTmdbApiKey("tmdb_key_profile_1")
    repo.setWatchedThresholdPercent(96.5f)
    repo.saveWatchedEpisodeIds(setOf("tt111:1:1"))
    repo.saveVodWatchStatuses(mapOf("movie:tt222" to com.example.data.addon.WatchStatus.COMPLETED))

    val slot1Id = repo.preferencesFlow.first().activeProfileSlotId

    val slot2 = repo.createNewProfileSlot(VistaUserProfile(name = "Riya", languageCode = "hi"))
    assertNotNull(slot2)
    val prefs2 = repo.preferencesFlow.first()
    assertEquals(2, prefs2.profileSlots.size)
    assertEquals("", prefs2.tmdbApiKey)
    assertEquals(98.0f, prefs2.watchedThresholdPercent, 0.01f)
    assertTrue(prefs2.watchedEpisodeIds.isEmpty())
    assertTrue(prefs2.vodWatchStatuses.isEmpty())

    repo.saveTmdbApiKey("tmdb_key_profile_2")
    repo.saveVodWatchStatuses(mapOf("series:tt333" to com.example.data.addon.WatchStatus.WATCHING))

    val slot3 = repo.createNewProfileSlot(VistaUserProfile(name = "Kenji", languageCode = "ja"))
    assertNotNull(slot3)
    assertEquals(3, repo.preferencesFlow.first().profileSlots.size)

    // 4th profile must be rejected
    val slot4 = repo.createNewProfileSlot(VistaUserProfile(name = "Fourth", languageCode = "es"))
    assertEquals(null, slot4)
    assertEquals(3, repo.preferencesFlow.first().profileSlots.size)

    // Switching back to profile 1 restores profile 1's isolated state
    assertTrue(repo.switchProfileSlot(slot1Id))
    val restored1 = repo.preferencesFlow.first()
    assertEquals("Alex", restored1.userProfile?.name)
    assertEquals("tmdb_key_profile_1", restored1.tmdbApiKey)
    assertEquals(96.5f, restored1.watchedThresholdPercent, 0.01f)
    assertEquals(setOf("tt111:1:1"), restored1.watchedEpisodeIds)
    assertEquals(com.example.data.addon.WatchStatus.COMPLETED, restored1.vodWatchStatuses["movie:tt222"])

    // Deleting a non-active slot reduces count safely
    assertTrue(repo.deleteProfileSlot(slot3!!.slotId))
    assertEquals(2, repo.preferencesFlow.first().profileSlots.size)
  }

  @Test
  fun profileBackupStorageEncodeDecodeRoundTripPreservesFields() {
    val store =
      com.example.data.model.MultiProfileStore(
        activeSlotId = "profile_2",
        slots =
          listOf(
            com.example.data.model.ProfileAccountSnapshot(
              slotId = "profile_1",
              profile = VistaUserProfile(name = "One", languageCode = "en"),
              tmdbApiKey = "key_one",
              watchedThresholdPercent = 95.5f,
            ),
            com.example.data.model.ProfileAccountSnapshot(
              slotId = "profile_2",
              profile = VistaUserProfile(name = "Two", languageCode = "hi"),
              tmdbApiKey = "key_two",
              watchedThresholdPercent = 99.0f,
            ),
          ),
      )
    val encoded = com.example.data.model.ProfileBackupStorage.encodeStore(store)
    val decoded = com.example.data.model.ProfileBackupStorage.decodeStore(encoded)
    assertNotNull(decoded)
    assertEquals("profile_2", decoded!!.activeSlotId)
    assertEquals(2, decoded.slots.size)
    assertEquals("key_two", decoded.slots[1].tmdbApiKey)
    assertEquals(95.5f, decoded.slots[0].watchedThresholdPercent, 0.01f)
    assertEquals(99.0f, decoded.slots[1].watchedThresholdPercent, 0.01f)
  }

  @Test
  fun watchedThresholdClampsAndSnapsToHalfPercentSteps() {
    assertEquals(95.0f, com.example.data.model.sanitizeWatchedThresholdPercent(90.0f), 0.01f)
    assertEquals(99.0f, com.example.data.model.sanitizeWatchedThresholdPercent(99.9f), 0.01f)
    assertEquals(96.5f, com.example.data.model.sanitizeWatchedThresholdPercent(96.4f), 0.01f)
    assertEquals("95%", com.example.data.model.formatWatchedThresholdPercent(95.0f))
    assertEquals("96.5%", com.example.data.model.formatWatchedThresholdPercent(96.5f))
  }
}
