package com.example

import androidx.test.core.app.ActivityScenario
import com.example.data.parser.ChannelNameCleaner
import com.example.data.parser.UniversalChannelCategorizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class AppStartupCompatTest {

  @Test
  @Config(sdk = [26])
  fun launchesMainActivityOnAndroid8() {
    assertEquals("Kids", UniversalChannelCategorizer.classify("IN| Discovery Kids HD", "India"))
    assertEquals("Discovery Kids", ChannelNameCleaner.getDisplayName("IN| Discovery Kids HD"))
    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.onActivity { activity ->
        assertNotNull(activity)
      }
    }
  }

  @Test
  @Config(sdk = [30])
  fun launchesMainActivityOnAndroid11() {
    assertEquals("Kids", UniversalChannelCategorizer.classify("IN| Cartoon Network HD", "India"))
    assertEquals("Cartoon Network", ChannelNameCleaner.getDisplayName("IN| Cartoon Network HD"))
    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.onActivity { activity ->
        assertNotNull(activity)
      }
    }
  }
}
