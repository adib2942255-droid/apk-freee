package app.shilex.android.tools

import android.content.Intent
import android.net.Uri
import app.shilex.android.Branding
import app.shilex.android.data.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/** Rich weather snapshot for the Home screen weather card (defaults to Brahmanbaria). */
data class WeatherSnapshot(
    val city: String,
    val tempC: Int,
    val feelsLikeC: Int,
    val condition: String,
    val highC: Int,
    val lowC: Int,
    val humidityPercent: Int,
)

/** Date and time, weather, and opening a web search. */
object InfoTools {
    fun all(): List<PhoneTool> = listOf(DateTime, GetWeather, OpenWebSearch)

    private object DateTime : PhoneTool {
        override val name = "get_current_datetime"

        override fun declaration() = Schema.function(name, "The phone's current local date, time and time zone.")

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject =
            Results.done(ZonedDateTime.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy, HH:mm VV")))
    }

    private object GetWeather : PhoneTool {
        override val name = "get_weather"

        override fun declaration() = Schema.function(
            name,
            "Current weather and today's forecast for a city (default: ${Branding.DEVELOPER_LOCATION} or the last city asked about).",
            Schema.string("city", "City; empty for the usual one."),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val settings = Settings(host.context)
            val city = args.text("city").ifEmpty { settings.homeCity }
            if (city.isEmpty()) return Results.failed("needs_city", "Ask which city.")
            return try {
                val line = withContext(Dispatchers.IO) { Weather.fetch(host.http, city) }
                    ?: return Results.failed("not_found", "I couldn't find a place called $city.")
                settings.homeCity = city
                Results.done(line)
            } catch (_: IOException) {
                Results.failed("weather_failed", "The weather service didn't answer.")
            }
        }
    }

    private object OpenWebSearch : PhoneTool {
        override val name = "open_web_search"

        override fun declaration() = Schema.function(
            name,
            "Opens Google search results in the browser for the user to read. Use for news, prices, " +
                "scores and anything recent.",
            Schema.string("query", "The search words.", required = true),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val query = args.text("query")
            if (query.isEmpty()) return Results.failed("no_query", "Ask what to search for.")
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}"))
            return host.openApp(intent, "browser", "The browser will open with results for \"$query\" after you speak.")
        }
    }
}

/** Open-Meteo, the same free source as desktop (non-commercial; see docs/PROVENANCE.md). */
object Weather {
    private val CODES = mapOf(
        0 to "clear", 1 to "mostly clear", 2 to "partly cloudy", 3 to "cloudy", 45 to "foggy", 48 to "foggy",
        51 to "light drizzle", 53 to "drizzle", 55 to "heavy drizzle", 61 to "light rain", 63 to "rain",
        65 to "heavy rain", 71 to "light snow", 73 to "snow", 75 to "heavy snow", 80 to "rain showers",
        81 to "rain showers", 82 to "heavy showers", 95 to "thunderstorm", 96 to "thunderstorm with hail",
        99 to "thunderstorm with hail",
    )

    private val DISPLAY_CODES = mapOf(
        0 to "Clear Sky", 1 to "Mostly Clear", 2 to "Partly Cloudy", 3 to "Cloudy", 45 to "Foggy", 48 to "Foggy",
        51 to "Light Drizzle", 53 to "Drizzle", 55 to "Heavy Drizzle", 61 to "Light Rain", 63 to "Rain",
        65 to "Heavy Rain", 71 to "Light Snow", 73 to "Snow", 75 to "Heavy Snow", 80 to "Showers",
        81 to "Rain Showers", 82 to "Heavy Showers", 95 to "Thunderstorm", 96 to "Storm & Hail",
        99 to "Storm & Hail",
    )

    /** One line, or null if the place isn't found. Only the city name is sent. */
    fun fetch(http: OkHttpClient, city: String): String? {
        val geo = get(
            http,
            "https://geocoding-api.open-meteo.com/v1/search".toHttpUrl().newBuilder()
                .addQueryParameter("name", city).addQueryParameter("count", "1").build().toString(),
        )
        val place = geo.optJSONArray("results")?.optJSONObject(0) ?: return null
        val forecast = get(
            http,
            "https://api.open-meteo.com/v1/forecast".toHttpUrl().newBuilder()
                .addQueryParameter("latitude", place.optDouble("latitude").toString())
                .addQueryParameter("longitude", place.optDouble("longitude").toString())
                .addQueryParameter("current", "temperature_2m,weather_code")
                .addQueryParameter("daily", "temperature_2m_max,temperature_2m_min,precipitation_probability_max")
                .addQueryParameter("forecast_days", "1")
                .addQueryParameter("timezone", "auto")
                .build().toString(),
        )
        return summary(place.optString("name", city), forecast)
    }

    /** Detailed weather snapshot for the Home widget. */
    fun fetchDetailed(http: OkHttpClient, city: String): WeatherSnapshot? {
        val geo = get(
            http,
            "https://geocoding-api.open-meteo.com/v1/search".toHttpUrl().newBuilder()
                .addQueryParameter("name", city).addQueryParameter("count", "1").build().toString(),
        )
        val place = geo.optJSONArray("results")?.optJSONObject(0) ?: return null
        val forecast = get(
            http,
            "https://api.open-meteo.com/v1/forecast".toHttpUrl().newBuilder()
                .addQueryParameter("latitude", place.optDouble("latitude").toString())
                .addQueryParameter("longitude", place.optDouble("longitude").toString())
                .addQueryParameter("current", "temperature_2m,apparent_temperature,relative_humidity_2m,weather_code")
                .addQueryParameter("daily", "temperature_2m_max,temperature_2m_min")
                .addQueryParameter("forecast_days", "1")
                .addQueryParameter("timezone", "auto")
                .build().toString(),
        )
        val current = forecast.optJSONObject("current") ?: return null
        val daily = forecast.optJSONObject("daily") ?: JSONObject()
        val temp = current.optDouble("temperature_2m", 24.0).roundToInt()
        val feels = current.optDouble("apparent_temperature", temp.toDouble()).roundToInt()
        val humidity = current.optInt("relative_humidity_2m", 70)
        val code = current.optInt("weather_code", 0)
        val high = daily.optJSONArray("temperature_2m_max")?.optDouble(0)?.roundToInt() ?: (temp + 4)
        val low = daily.optJSONArray("temperature_2m_min")?.optDouble(0)?.roundToInt() ?: (temp - 3)
        return WeatherSnapshot(
            city = place.optString("name", city),
            tempC = temp,
            feelsLikeC = feels,
            condition = DISPLAY_CODES[code] ?: "Clear Sky",
            highC = high,
            lowC = low,
            humidityPercent = humidity,
        )
    }

    fun summary(name: String, forecast: JSONObject): String {
        val current = forecast.optJSONObject("current") ?: JSONObject()
        val daily = forecast.optJSONObject("daily") ?: JSONObject()
        fun first(key: String) = daily.optJSONArray(key)?.opt(0)?.takeUnless { it == JSONObject.NULL }
        val sky = CODES[current.optInt("weather_code", -1)].orEmpty()
        val rain = first("precipitation_probability_max")
        val now = current.opt("temperature_2m")
        val low = first("temperature_2m_min")
        val high = first("temperature_2m_max")
        val today = if (low != null && high != null) "; today $low–$high°C" else ""
        return "$name: $now°C now, $sky$today" + if (rain != null) ", $rain% chance of rain." else "."
    }

    private fun get(http: OkHttpClient, url: String): JSONObject =
        http.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            runCatching { JSONObject(response.body?.string().orEmpty()) }.getOrElse { throw IOException("bad JSON") }
        }
}
