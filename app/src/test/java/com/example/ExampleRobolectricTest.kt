package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import com.example.data.local.UserPreferencesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("منبه فجر", appName)
  }

  @Test
  fun savingWeatherWithoutOptionalFieldsClearsOldCachedValues() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repository = UserPreferencesRepository(context)

    repository.saveCachedWeather(
      tempC = 20.0,
      feelsLikeC = 19.0,
      weatherCode = 2,
      highC = 25.0,
      lowC = 15.0,
      windKmh = 8.0,
      humidity = 40
    )
    repository.saveCachedWeather(
      tempC = 21.0,
      feelsLikeC = 20.0,
      weatherCode = 3,
      highC = null,
      lowC = null,
      windKmh = null,
      humidity = null
    )

    val cached = repository.userPrefs.first()
    assertNull(cached.cachedHighC)
    assertNull(cached.cachedLowC)
    assertNull(cached.cachedWindKmh)
    assertNull(cached.cachedHumidity)
  }

}
