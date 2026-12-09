package rd.ajasociados.travelserd

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class DayForecast(val date: String, val code: Int, val max: Double, val min: Double, val rain: Int?)

data class Weather(
    val timezone: String, val temp: Double, val feels: Double, val humidity: Int, val wind: Double,
    val code: Int, val isDay: Boolean, val days: List<DayForecast>,
    val sunrise: String? = null, val sunset: String? = null,
)

data class RainAlert(val start: Long, val code: Int, val probability: Int, val nowCode: Int)

data class Rates(val base: String, val updated: Long, val rates: Map<String, Double>)

object Net {
    private suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 12000; c.readTimeout = 12000
        c.setRequestProperty("User-Agent", "TravelsERD/1.0")
        try {
            if (c.responseCode !in 200..299) error("HTTP ${c.responseCode}")
            c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    /** Clima actual y pronóstico de 6 días (Open-Meteo, gratis y sin clave). */
    suspend fun weather(city: City): Weather {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=${city.lat}&longitude=${city.lon}" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m,is_day" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset&timezone=auto&forecast_days=6"
        val j = JSONObject(get(url))
        val cur = j.getJSONObject("current")
        val d = j.getJSONObject("daily")
        val time = d.getJSONArray("time")
        val rain = d.optJSONArray("precipitation_probability_max")
        val days = (0 until time.length()).map { i ->
            DayForecast(
                time.getString(i), d.getJSONArray("weather_code").getInt(i),
                d.getJSONArray("temperature_2m_max").getDouble(i), d.getJSONArray("temperature_2m_min").getDouble(i),
                rain?.let { if (it.isNull(i)) null else it.getInt(i) },
            )
        }
        return Weather(
            j.getString("timezone"), cur.getDouble("temperature_2m"), cur.getDouble("apparent_temperature"),
            cur.getInt("relative_humidity_2m"), cur.getDouble("wind_speed_10m"), cur.getInt("weather_code"),
            cur.getInt("is_day") == 1, days,
            d.optJSONArray("sunrise")?.optString(0), d.optJSONArray("sunset")?.optString(0),
        )
    }

    /** Si ahora está seco y en las próximas 12 horas se espera lluvia (≥50 %), devuelve cuándo. */
    suspend fun rainSoon(city: City): RainAlert? {
        val j = JSONObject(get("https://api.open-meteo.com/v1/forecast?latitude=${city.lat}&longitude=${city.lon}" +
            "&current=weather_code&hourly=weather_code,precipitation_probability&forecast_hours=12&timeformat=unixtime&timezone=auto"))
        val now = j.getJSONObject("current").getInt("weather_code")
        if (!(now <= 3 || now == 45 || now == 48)) return null
        val h = j.getJSONObject("hourly")
        val t = h.getJSONArray("time"); val c = h.getJSONArray("weather_code"); val p = h.getJSONArray("precipitation_probability")
        for (i in 0 until t.length()) {
            val ms = t.getLong(i) * 1000
            if (ms <= System.currentTimeMillis()) continue
            val code = c.getInt(i); val prob = if (p.isNull(i)) 0 else p.getInt(i)
            val rain = code in 51..67 || code in 80..82 || code >= 95
            if (rain && prob >= 50) return RainAlert(ms, code, prob, now)
        }
        return null
    }

    /** Busca ciudades por nombre (Open-Meteo Geocoding). */
    suspend fun searchCities(text: String, countryCode: String?): List<City> {
        var url = "https://geocoding-api.open-meteo.com/v1/search?name=${enc(text)}&count=15&language=${Lang.code}"
        if (countryCode != null) url += "&countryCode=$countryCode"
        val arr = JSONObject(get(url)).optJSONArray("results") ?: return emptyList()
        return (0 until arr.length()).map {
            val r = arr.getJSONObject(it)
            City(r.getString("name"), r.optString("admin1", ""), r.optString("country", ""), r.getDouble("latitude"), r.getDouble("longitude"))
        }
    }

    /** Tasas de cambio con base en la moneda dada (ExchangeRate-API). Se guardan para usarlas sin conexión. */
    suspend fun rates(ctx: Context, base: String): Rates {
        val body = get("https://open.er-api.com/v6/latest/$base")
        val r = parseRates(body) ?: error("bad response")
        ctx.getSharedPreferences("rates", Context.MODE_PRIVATE).edit().putString(base, body).apply()
        return r
    }

    fun cachedRates(ctx: Context, base: String): Rates? =
        ctx.getSharedPreferences("rates", Context.MODE_PRIVATE).getString(base, null)?.let { parseRates(it) }

    private fun parseRates(body: String): Rates? {
        val j = JSONObject(body)
        if (j.optString("result") != "success") return null
        val rj = j.getJSONObject("rates")
        val map = rj.keys().asSequence().associateWith { rj.getDouble(it) }
        return Rates(j.getString("base_code"), j.getLong("time_last_update_unix") * 1000, map)
    }
}
