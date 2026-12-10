package com.example.data.weather

import com.example.data.local.UserPreferencesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

data class WeatherUiModel(
    val cityName: String,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val weatherCode: Int,
    val conditionAr: String,
    val highC: Double?,
    val lowC: Double?,
    val windKmh: Double?,
    val humidityPercent: Int?,
    val updatedMillis: Long,
    val isFromCache: Boolean = false
)

data class CityPreset(
    val name: String,
    val country: String,
    val latitude: Double,
    val longitude: Double
)

object CuratedCities {
    val presets = listOf(
        CityPreset("الرياض", "السعودية", 24.7136, 46.6753),
        CityPreset("جدة", "السعودية", 21.4858, 39.1925),
        CityPreset("مكة المكرمة", "السعودية", 21.3891, 39.8579),
        CityPreset("دبي", "الإمارات", 25.2048, 55.2708),
        CityPreset("القاهرة", "مصر", 30.0444, 31.2357),
        CityPreset("عمّان", "الأردن", 31.9454, 35.9284),
        CityPreset("الدوحة", "قطر", 25.2854, 51.5310),
        CityPreset("الكويت", "الكويت", 29.3759, 47.9774),
        CityPreset("بيروت", "لبنان", 33.8938, 35.5018),
        CityPreset("الدار البيضاء", "المغرب", 33.5731, -7.5898),
        CityPreset("بغداد", "العراق", 33.3152, 44.3661),
        CityPreset("تونس", "تونس", 36.8065, 10.1815),
        CityPreset("لندن", "المملكة المتحدة", 51.5074, -0.1278)
    )
}

object WmoWeatherMapper {
    fun toArabicCondition(code: Int): String = when (code) {
        0 -> "سماء صافية"
        1 -> "صافٍ غالباً"
        2 -> "غائم جزئياً"
        3 -> "غائم كلياً"
        45, 48 -> "ضبابي"
        51, 53, 55 -> "رذاذ خفيف"
        56, 57 -> "رذاذ متجمد"
        61, 63, 65 -> "ممطر"
        66, 67 -> "مطر متجمد"
        71, 73, 75, 77 -> "ثلوج"
        80, 81, 82 -> "زخات مطر"
        85, 86 -> "زخات ثلجية"
        95 -> "عاصفة رعدية"
        96, 99 -> "عاصفة رعدية وبَرَد"
        else -> "معتدل"
    }
}

class WeatherRepository(
    private val userPrefsRepo: UserPreferencesRepository
) {
    // Only the newest weather request may update the persistent cache.
    private val latestWeatherRequestId = AtomicLong(0L)
    private val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    private val forecastApi: OpenMeteoForecastApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.open-meteo.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
            .create(OpenMeteoForecastApi::class.java)
    }

    private val geocodingApi: OpenMeteoGeocodingApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://geocoding-api.open-meteo.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
            .create(OpenMeteoGeocodingApi::class.java)
    }

    suspend fun fetchWeather(
        cityName: String,
        latitude: Double,
        longitude: Double
    ): Result<WeatherUiModel> {
        val requestId = latestWeatherRequestId.incrementAndGet()
        return withContext(Dispatchers.IO) {
            try {
                val response = forecastApi.getForecast(
                    latitude = latitude,
                    longitude = longitude
                )
                val current = response.current
                    ?: throw IllegalStateException("بيانات الطقس غير متوفرة حالياً")

                val high = response.daily?.temperature2mMax?.firstOrNull()
                val low = response.daily?.temperature2mMin?.firstOrNull()
                val feelsLike = current.apparentTemperature ?: current.temperature2m

                // A slow response for a previously selected city must never overwrite
                // the cache belonging to a newer selection or refresh.
                if (requestId == latestWeatherRequestId.get()) {
                    userPrefsRepo.saveCachedWeather(
                        tempC = current.temperature2m,
                        feelsLikeC = feelsLike,
                        weatherCode = current.weatherCode,
                        highC = high,
                        lowC = low,
                        windKmh = current.windSpeed10m,
                        humidity = current.relativeHumidity2m
                    )
                }

                Result.success(
                    WeatherUiModel(
                        cityName = cityName,
                        temperatureC = current.temperature2m,
                        feelsLikeC = feelsLike,
                        weatherCode = current.weatherCode,
                        conditionAr = WmoWeatherMapper.toArabicCondition(current.weatherCode),
                        highC = high,
                        lowC = low,
                        windKmh = current.windSpeed10m,
                        humidityPercent = current.relativeHumidity2m,
                        updatedMillis = System.currentTimeMillis(),
                        isFromCache = false
                    )
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                Result.failure(error)
            }
        }
    }

    suspend fun searchCities(query: String): Result<List<CityPreset>> = withContext(Dispatchers.IO) {
        try {
            val trimmed = query.trim()
            if (trimmed.length < 2) {
                Result.success(emptyList())
            } else {
                val response = geocodingApi.searchCities(query = trimmed)
                Result.success(
                    response.results.orEmpty().map { dto ->
                        CityPreset(
                            name = dto.name,
                            country = dto.country.orEmpty(),
                            latitude = dto.latitude,
                            longitude = dto.longitude
                        )
                    }
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            Result.failure(error)
        }
    }
}
}
