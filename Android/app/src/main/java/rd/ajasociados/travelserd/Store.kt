package rd.ajasociados.travelserd

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.math.roundToInt

data class ETicket(
    val id: String = UUID.randomUUID().toString(),
    val arrival: Boolean = true,
    val travelerName: String = "",
    val passport: String = "",
    val flight: String = "",
    val code: String = "",
    val date: Long = System.currentTimeMillis(),
    val qrFile: String? = null,   // imagen del QR guardada en la app
)

/** Un vuelo del viaje (llegada a RD o regreso). */
data class FlightLeg(
    val isSet: Boolean = false,
    val date: Long = System.currentTimeMillis(),
    val airline: String = "",
    val flight: String = "",
    val airport: String = "SDQ",
    val city: String = "",   // de dónde viene (llegada) o a dónde va (regreso)
    val booking: String = "",   // código de reserva (localizador)
    val walletPass: String = "",   // pase de abordar (.pkpass) guardado en la app
)

data class Trip(val arrival: FlightLeg = FlightLeg(), val departure: FlightLeg = FlightLeg(), val hotel: String = "", val hotelAddress: String = "",
    val isTour: Boolean = false, val stops: List<TripStop> = emptyList(),
    val plan: List<PlanItem> = emptyList())   // pestaña Itinerario (Plan.kt)   // tour por varias ciudades o países (Itinerary.kt)

/** Estado de la app, guardado en el teléfono. */
class AppStore(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("travelserd", Context.MODE_PRIVATE)

    var countryCode by mutableStateOf(prefs.getString("country", null) ?: guessCountry())
        private set
    var homeCity by mutableStateOf(loadCity("homeCity") ?: Catalog.country(countryCode).city)
        private set
    var drCity by mutableStateOf(loadCity("drCity") ?: Catalog.drCities[0])
        private set
    /** true: the weather and home background follow the DR city where you are. false: always the city you picked. */
    var drAuto by mutableStateOf(prefs.getBoolean("drAuto", true))
        private set
    fun updateDrAuto(v: Boolean) { drAuto = v; prefs.edit().putBoolean("drAuto", v).apply() }
    var currency by mutableStateOf(prefs.getString("currency", null) ?: Catalog.country(countryCode).currency)
        private set
    var fahrenheit by mutableStateOf(prefs.getBoolean("fahrenheit", countryCode in listOf("US", "PR")))
        private set
    var onboarded by mutableStateOf(prefs.getBoolean("onboarded", false))
        private set
    val tickets = mutableStateListOf<ETicket>()
    var trip by mutableStateOf(loadTrip())
        private set

    // Ubicación actual
    var here by mutableStateOf<City?>(null)
        private set
    var locating by mutableStateOf(false)
    var locationDenied by mutableStateOf(false)

    init {
        Lang.mode = prefs.getString("lang", "auto") ?: "auto"
        loadTickets()
    }

    val country get() = Catalog.country(countryCode)

    fun setCountry(c: Country) {
        countryCode = c.code; homeCity = c.city; currency = c.currency; fahrenheit = c.code in listOf("US", "PR")
        prefs.edit().putString("country", c.code).putString("currency", c.currency).putBoolean("fahrenheit", fahrenheit).apply()
        saveCity("homeCity", c.city)
    }
    fun updateHomeCity(c: City) { homeCity = c; saveCity("homeCity", c) }
    /** Ciudad de origen elegida en el buscador; si es de otro país, cambia también país y moneda. */
    fun pickHome(c: City, code: String?) { if (code != null && code != countryCode) setCountry(Catalog.country(code)); updateHomeCity(c) }
    fun updateDrCity(c: City) { drCity = c; saveCity("drCity", c) }
    fun updateCurrency(c: String) { currency = c; prefs.edit().putString("currency", c).apply() }
    fun updateFahrenheit(v: Boolean) { fahrenheit = v; prefs.edit().putBoolean("fahrenheit", v).apply() }
    fun updateLang(v: String) { Lang.mode = v; prefs.edit().putString("lang", v).apply() }
    fun finishOnboarding() { onboarded = true; prefs.edit().putBoolean("onboarded", true).apply() }

    fun temp(c: Double): String = "${(if (fahrenheit) c * 9 / 5 + 32 else c).roundToInt()}°"
    fun wind(kmh: Double): String = if (fahrenheit) "${(kmh / 1.609).roundToInt()} mph" else "${kmh.roundToInt()} km/h"

    private fun guessCountry(): String {
        val r = Locale.getDefault().country
        return if (Catalog.countries.any { it.code == r }) r else "US"
    }

    private fun saveCity(key: String, c: City) {
        prefs.edit().putString(key, JSONObject().put("n", c.name).put("r", c.region).put("c", c.country).put("lat", c.lat).put("lon", c.lon).toString()).apply()
    }

    private fun loadCity(key: String): City? = prefs.getString(key, null)?.let {
        val j = JSONObject(it); City(j.getString("n"), j.getString("r"), j.getString("c"), j.getDouble("lat"), j.getDouble("lon"))
    }

    // ---------- Ubicación ----------

    @SuppressLint("MissingPermission")
    suspend fun locate() {
        locating = true
        try {
            val lm = ContextCompat.getSystemService(ctx, LocationManager::class.java) ?: return
            val provider = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER)
                .firstOrNull { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) } ?: return
            val loc: Location? = suspendCancellableCoroutine { cont ->
                val callback = androidx.core.util.Consumer<Location?> { l -> if (cont.isActive) cont.resume(l) }
                LocationManagerCompat.getCurrentLocation(lm, provider, null as androidx.core.os.CancellationSignal?, ContextCompat.getMainExecutor(ctx), callback)
            } ?: lm.getLastKnownLocation(provider)
            if (loc != null) { val c = cityFor(loc.latitude, loc.longitude); here = c; saveCity("lastHere", c) }
        } catch (_: Exception) {
        } finally { locating = false }
    }

    @Suppress("DEPRECATION")
    private suspend fun cityFor(lat: Double, lon: Double): City = withContext(Dispatchers.IO) {
        val a = runCatching { Geocoder(ctx, Locale(Lang.code)).getFromLocation(lat, lon, 1)?.firstOrNull() }.getOrNull()
        val name = a?.locality ?: a?.subAdminArea ?: a?.adminArea
        if (a != null && name != null) City(name, a.adminArea ?: "", a.countryName ?: "", lat, lon)
        else {
            // Sin servicio de direcciones: se usa la ciudad dominicana más cercana.
            val (near, km) = Catalog.nearestDR(lat, lon)
            if (km < 60) near.copy(lat = lat, lon = lon) else City(T("Mi ubicación", "My location"), "", "", lat, lon)
        }
    }

    // ---------- Viaje ----------

    fun updateTrip(t: Trip) {
        val old = trip
        trip = t
        if (old != t) Notifier.tripChanged(ctx, t, old)
        prefs.edit().putString("trip", JSONObject().put("arrival", legJson(t.arrival)).put("departure", legJson(t.departure))
            .put("hotel", t.hotel).put("hotelAddress", t.hotelAddress)
            .put("tour", t.isTour).put("stops", TripStops.toJson(t.stops)).put("plan", PlanItems.toJson(t.plan)).toString()).apply()
        rememberFlights()
    }

    private fun legJson(l: FlightLeg) = JSONObject().put("set", l.isSet).put("date", l.date).put("airline", l.airline)
        .put("flight", l.flight).put("airport", l.airport).put("city", l.city).put("booking", l.booking).put("walletPass", l.walletPass)
    private fun legFrom(o: JSONObject) = FlightLeg(o.getBoolean("set"), o.getLong("date"), o.optString("airline"), o.optString("flight"),
        o.optString("airport", "SDQ"), o.optString("city"), o.optString("booking"), o.optString("walletPass"))

    /** Quita un vuelo del viaje (queda en el historial) y su pase guardado. */
    fun removeLeg(arrival: Boolean) {
        WalletPasses.delete(ctx, (if (arrival) trip.arrival else trip.departure).walletPass)
        updateTrip(if (arrival) trip.copy(arrival = FlightLeg()) else trip.copy(departure = FlightLeg()))
    }
    fun clearStay() = updateTrip(trip.copy(hotel = "", hotelAddress = ""))
    /** Borra todo el viaje: vuelos, estadía y pases guardados. El historial se mantiene. */
    fun clearTrip() {
        WalletPasses.delete(ctx, trip.arrival.walletPass); WalletPasses.delete(ctx, trip.departure.walletPass)
        trip.plan.forEach { PlanFiles.deleteAll(ctx, it) }
        updateTrip(Trip())
    }

    // ---------- Historial de vuelos ----------

    val flightHistory = mutableStateListOf<FlightRecord>().apply { addAll(loadHistory()) }
    private val placeName: String get() = T("República Dominicana", "Dominican Republic")

    private fun loadHistory() = runCatching {
        val a = JSONArray(prefs.getString("flightHistory", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map { o -> FlightRecord(o.getString("id"), o.getBoolean("arrival"), legFrom(o.getJSONObject("leg")), o.optString("place")) }
    }.getOrDefault(emptyList())

    private fun saveHistory() {
        val a = JSONArray()
        flightHistory.forEach { a.put(JSONObject().put("id", it.id).put("arrival", it.arrival).put("leg", legJson(it.leg)).put("place", it.place)) }
        prefs.edit().putString("flightHistory", a.toString()).apply()
    }

    /** Cada vuelo del viaje queda en el historial; si se edita, se actualiza el mismo registro. */
    fun rememberFlights() {
        val list = flightHistory.toMutableList()
        for (arrival in listOf(true, false)) {
            val leg = if (arrival) trip.arrival else trip.departure
            val key = if (arrival) "history.arrival" else "history.departure"
            if (!leg.isSet) { prefs.edit().remove(key).apply(); continue }
            val copy = leg.copy(walletPass = "")
            val i = list.indexOfFirst { it.id == prefs.getString(key, null) }
            if (i >= 0) list[i] = list[i].copy(leg = copy, place = placeName)
            else FlightRecord(arrival = arrival, leg = copy, place = placeName).also { list += it; prefs.edit().putString(key, it.id).apply() }
        }
        val sorted = list.sortedByDescending { it.leg.date }.take(HISTORY_LIMIT)
        if (sorted != flightHistory.toList()) { flightHistory.clear(); flightHistory.addAll(sorted); saveHistory() }
    }
    fun deleteHistory(r: FlightRecord) { flightHistory.removeAll { it.id == r.id }; saveHistory() }
    fun clearHistory() { flightHistory.clear(); saveHistory() }

    private fun loadTrip(): Trip = runCatching {
        val j = JSONObject(prefs.getString("trip", null)!!)
        Trip(legFrom(j.getJSONObject("arrival")), legFrom(j.getJSONObject("departure")), j.optString("hotel"), j.optString("hotelAddress"),
            j.optBoolean("tour"), TripStops.fromJson(j.optJSONArray("stops")), PlanItems.fromJson(j.optJSONArray("plan")))
    }.getOrDefault(Trip())

    // ---------- E-Tickets ----------

    private val ticketsFile get() = File(ctx.filesDir, "etickets.json")

    private fun loadTickets() {
        val f = ticketsFile
        if (!f.exists()) return
        val arr = runCatching { JSONArray(f.readText()) }.getOrNull() ?: return
        tickets.clear()
        for (i in 0 until arr.length()) {
            val j = arr.getJSONObject(i)
            tickets += ETicket(
                j.getString("id"), j.getBoolean("arrival"), j.optString("name"), j.optString("passport"),
                j.optString("flight"), j.optString("code"), j.getLong("date"), j.optString("qr").ifBlank { null },
            )
        }
    }

    private fun saveTickets() {
        val arr = JSONArray()
        tickets.forEach {
            arr.put(JSONObject().put("id", it.id).put("arrival", it.arrival).put("name", it.travelerName).put("passport", it.passport)
                .put("flight", it.flight).put("code", it.code).put("date", it.date).put("qr", it.qrFile ?: ""))
        }
        ticketsFile.writeText(arr.toString())
    }

    fun upsert(t: ETicket) {
        val i = tickets.indexOfFirst { it.id == t.id }
        if (i >= 0) tickets[i] = t else tickets += t
        saveTickets()
    }

    fun delete(t: ETicket) {
        t.qrFile?.let { File(ctx.filesDir, it).delete() }
        tickets.removeAll { it.id == t.id }
        saveTickets()
    }

    /** Copia la imagen elegida a la carpeta privada de la app y devuelve su nombre. */
    fun importImage(uri: Uri): String? = runCatching {
        val name = "qr-${UUID.randomUUID()}.img"
        ctx.contentResolver.openInputStream(uri)!!.use { input -> File(ctx.filesDir, name).outputStream().use { input.copyTo(it) } }
        name
    }.getOrNull()

    fun imageFile(name: String) = File(ctx.filesDir, name)

    // ---------- Enlaces ----------

    fun openMaps(query: String, near: City) {
        val uri = Uri.parse("geo:${near.lat},${near.lon}?q=${Uri.encode(query)}")
        val i = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(i) }.onFailure {
            openWeb("https://www.google.com/maps/search/${Uri.encode(query)}/@${near.lat},${near.lon},14z")
        }
    }

    fun openWeb(url: String) {
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
