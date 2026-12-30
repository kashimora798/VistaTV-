package com.example

import com.example.data.update.AppUpdateVersionComparator
import com.example.data.update.RemoteUpdateInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateVersionComparatorTest {
  @Test
  fun detectsNewerByVersionCode() {
    val remote =
      RemoteUpdateInfo(
        version = "1.1.0",
        versionCode = 3,
        apkUrl = "https://example.com/vista-tv.apk",
      )
    assertTrue(AppUpdateVersionComparator.isNewerUpdate(remote, installedVersionCode = 2, installedVersionName = "1.1.0"))
  }

  @Test
  fun ignoresOlderVersionCodeEvenIfStringDiffers() {
    val remote =
      RemoteUpdateInfo(
        version = "2.0.0",
        versionCode = 1,
        apkUrl = "https://example.com/vista-tv.apk",
      )
    assertFalse(AppUpdateVersionComparator.isNewerUpdate(remote, installedVersionCode = 2, installedVersionName = "1.1.0"))
  }

  @Test
  fun fallsBackToSemanticVersionWhenVersionCodeMatches() {
    val newer =
      RemoteUpdateInfo(
        version = "v1.2.0",
        versionCode = 2,
        apkUrl = "https://example.com/vista-tv.apk",
      )
    val same =
      RemoteUpdateInfo(
        version = "1.1.0",
        versionCode = 2,
        apkUrl = "https://example.com/vista-tv.apk",
      )
    assertTrue(AppUpdateVersionComparator.isNewerUpdate(newer, installedVersionCode = 2, installedVersionName = "1.1.0"))
    assertFalse(AppUpdateVersionComparator.isNewerUpdate(same, installedVersionCode = 2, installedVersionName = "1.1.0"))
  }

  @Test
  fun rejectsMissingApkUrl() {
    val remote =
      RemoteUpdateInfo(
        version = "9.9.9",
        versionCode = 99,
        apkUrl = "   ",
      )
    assertFalse(AppUpdateVersionComparator.isNewerUpdate(remote, installedVersionCode = 2, installedVersionName = "1.1.0"))
  }

  @Test
  fun comparesSemanticVersionsProperly() {
    assertTrue(AppUpdateVersionComparator.compareSemanticVersions("1.10.0", "1.2.9") > 0)
    assertEquals(0, AppUpdateVersionComparator.compareSemanticVersions("v1.1.0", "1.1"))
    assertTrue(AppUpdateVersionComparator.compareSemanticVersions("1.0.9-beta", "1.1.0") < 0)
  }
}
