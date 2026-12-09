package rd.ajasociados.travelserd

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Un vuelo encontrado en línea. Las horas en milisegundos. */
data class FoundFlight(
    val number: String, val airline: String,
    val fromIATA: String, val fromCity: String, val toIATA: String, val toCity: String,
    val departure: Long?, val arrival: Long?, val terminal: String,
) {
    val summary: String get() {
        val time = departure?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM, h:mm a", Lang.locale)) } ?: ""
        val term = if (terminal.isBlank()) "" else T("Terminal ", "Terminal ") + terminal
        return listOf(number, "$fromIATA → $toIATA", time, term).filter { it.isNotBlank() }.joinToString(" · ")
    }
}

/** Búsqueda de vuelos por número y fecha con AeroDataBox (clave gratuita del usuario en RapidAPI). */
object FlightLookup {
    const val SIGNUP_URL = "https://rapidapi.com/aedbx-aedbx/api/aerodatabox"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("travelserd", Context.MODE_PRIVATE)
    fun apiKey(ctx: Context) = prefs(ctx).getString("flights.key", "") ?: ""
    fun setApiKey(ctx: Context, v: String) = prefs(ctx).edit().putString("flights.key", v.trim()).apply()

    enum class Failure {
        NO_KEY, NOT_FOUND, BAD_KEY, QUOTA, NETWORK;
        val message: String get() = when (this) {
            NO_KEY -> T("Para buscar en línea, añade tu clave gratuita de AeroDataBox en Ajustes › Búsqueda de vuelos.",
                "To search online, add your free AeroDataBox key in Settings › Flight search.")
            NOT_FOUND -> T("No se encontró ese vuelo en esa fecha. Revisa el número (con el código de la aerolínea, ej. B6 509) y la fecha, o complétalo a mano.",
                "That flight wasn't found on that date. Check the number (with the airline code, e.g. B6 509) and the date, or fill it in by hand.")
            BAD_KEY -> T("La clave de AeroDataBox no es válida. Revísala en Ajustes.", "The AeroDataBox key isn't valid. Check it in Settings.")
            QUOTA -> T("Se alcanzó el límite de búsquedas de tu plan. Inténtalo más tarde o completa el vuelo a mano.",
                "Your plan's search limit was reached. Try later or fill in the flight by hand.")
            NETWORK -> T("No se pudo conectar. Revisa tu conexión.", "Couldn't connect. Check your connection.")
        }
    }

    class LookupException(val failure: Failure) : Exception()

    /** Vuelos con ese número que salen o llegan ese día (fecha local del teléfono). */
    suspend fun search(ctx: Context, number: String, dateMs: Long): List<FoundFlight> = withContext(Dispatchers.IO) {
        val key = apiKey(ctx)
        if (key.isBlank()) throw LookupException(Failure.NO_KEY)
        val num = number.filter { it.isLetterOrDigit() }.uppercase()
        if (num.isEmpty()) throw LookupException(Failure.NOT_FOUND)
        val day = Instant.ofEpochMilli(dateMs).atZone(ZoneId.systemDefault()).toLocalDate()
        val body = try {
            val c = URL("https://aerodatabox.p.rapidapi.com/flights/number/$num/$day?withAircraftImage=false&withLocation=false").openConnection() as HttpURLConnection
            c.connectTimeout = 15000; c.readTimeout = 20000
            c.setRequestProperty("X-RapidAPI-Key", key)
            c.setRequestProperty("X-RapidAPI-Host", "aerodatabox.p.rapidapi.com")
            when (c.responseCode) {
                200 -> c.inputStream.bufferedReader().use { it.readText() }
                204, 400, 404 -> throw LookupException(Failure.NOT_FOUND)
                401, 403 -> throw LookupException(Failure.BAD_KEY)
                429 -> throw LookupException(Failure.QUOTA)
                else -> throw LookupException(Failure.NETWORK)
            }
        } catch (e: LookupException) { throw e } catch (_: Exception) { throw LookupException(Failure.NETWORK) }
        val list = runCatching { JSONArray(body) }.getOrNull()
        if (list == null || list.length() == 0) throw LookupException(Failure.NOT_FOUND)
        (0 until list.length()).map { parse(list.getJSONObject(it)) }
    }

    private fun parse(o: JSONObject): FoundFlight {
        val dep = o.optJSONObject("departure") ?: JSONObject()
        val arr = o.optJSONObject("arrival") ?: JSONObject()
        fun ap(m: JSONObject) = m.optJSONObject("airport") ?: JSONObject()
        fun city(a: JSONObject) = a.optString("municipalityName").ifBlank { a.optString("shortName").ifBlank { a.optString("name") } }
        fun time(m: JSONObject): Long? {
            val t = m.optJSONObject("scheduledTime") ?: return null
            return date(t.optString("utc")) ?: date(t.optString("local"))
        }
        return FoundFlight(o.optString("number"), o.optJSONObject("airline")?.optString("name").orEmpty(),
            ap(dep).optString("iata"), city(ap(dep)), ap(arr).optString("iata"), city(ap(arr)),
            time(dep), time(arr), dep.optString("terminal"))
    }

    /** Fechas como "2026-12-20 08:30-04:00" o "2026-12-20 12:30Z". */
    private fun date(s: String): Long? {
        if (s.isBlank()) return null
        val iso = s.trim().replace(' ', 'T')
        return listOf("yyyy-MM-dd'T'HH:mmXXX", "yyyy-MM-dd'T'HH:mm:ssXXX").firstNotNullOfOrNull { p ->
            runCatching { OffsetDateTime.parse(iso, DateTimeFormatter.ofPattern(p)).toInstant().toEpochMilli() }.getOrNull()
        }
    }

    /** Para la llegada interesa el vuelo que aterriza en RD; para el regreso, el que sale de RD. */
    fun best(flights: List<FoundFlight>, arrival: Boolean): List<FoundFlight> {
        val dr = Airports.all.map { it.code }.toSet()
        val match = flights.filter { (if (arrival) it.toIATA else it.fromIATA) in dr }
        return match.ifEmpty { flights }
    }

    /** Copia los datos del vuelo encontrado. La fecha es la hora de salida (la que importa para el check-in). */
    fun apply(f: FoundFlight, leg: FlightLeg, arrival: Boolean): FlightLeg {
        val dr = Airports.all.map { it.code }.toSet()
        var l = leg
        if (f.number.isNotBlank()) l = l.copy(flight = f.number)
        if (f.airline.isNotBlank()) l = l.copy(airline = f.airline)
        (f.departure ?: f.arrival)?.let { l = l.copy(date = it) }
        l = if (arrival) l.copy(city = f.fromCity.ifBlank { l.city }, airport = if (f.toIATA in dr) f.toIATA else l.airport)
            else l.copy(city = f.toCity.ifBlank { l.city }, airport = if (f.fromIATA in dr) f.fromIATA else l.airport)
        return l
    }
}

/** "Gestionar mi reserva": copia el código de reserva y abre la búsqueda de la página de la aerolínea. */
object ManageBooking {
    fun url(airline: String): String =
        "https://www.google.com/search?q=" + Uri.encode("$airline " + T("gestionar reserva", "manage booking"))

    fun copy(ctx: Context, code: String) {
        if (code.isBlank()) return
        ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("booking", code))
    }
}
