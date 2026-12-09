package rd.ajasociados.travelserd

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.FormatStyle
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Avisos locales: recordatorios del viaje y lluvia en camino. Todo se calcula en el teléfono. */
object Notifier {
    private const val TRIP = "trip"
    private const val RAIN = "rain"
    private const val DOCS = "docs"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("travelserd", Context.MODE_PRIVATE)
    fun tripAlerts(ctx: Context) = prefs(ctx).getBoolean("alerts.trip", true)
    fun rainAlerts(ctx: Context) = prefs(ctx).getBoolean("alerts.rain", true)
    fun setTripAlerts(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean("alerts.trip", v).apply()
    fun setRainAlerts(ctx: Context, v: Boolean) { prefs(ctx).edit().putBoolean("alerts.rain", v).apply(); scheduleRainChecks(ctx) }
    fun docAlerts(ctx: Context) = prefs(ctx).getBoolean("alerts.docs", true)
    fun setDocAlerts(ctx: Context, v: Boolean) { prefs(ctx).edit().putBoolean("alerts.docs", v).apply(); documentsChanged(ctx, lastDocs) }

    fun createChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(TRIP, T("Mi viaje", "My trip"), NotificationManager.IMPORTANCE_HIGH))
        nm.createNotificationChannel(NotificationChannel(RAIN, T("Aviso de lluvia", "Rain alerts"), NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(DOCS, T("Vencimiento de documentos", "Document expiry"), NotificationManager.IMPORTANCE_DEFAULT))
    }

    fun post(ctx: Context, channel: String, id: Int, title: String, body: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        createChannels(ctx)
        val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(if (channel == RAIN) android.R.drawable.ic_dialog_info else android.R.drawable.ic_menu_send)
            .setContentTitle(title).setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open).setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(id, n) }
    }

    data class ActiveNotice(val id: Int, val title: String, val body: String)

    fun activeNotices(ctx: Context): List<ActiveNotice> = runCatching {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return emptyList()
        nm.activeNotifications.mapNotNull { sbn ->
            val extras = sbn.notification.extras
            val title = extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            val body = (extras.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(android.app.Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()
            if (title.isEmpty() && body.isEmpty()) null else ActiveNotice(sbn.id, title, body)
        }.distinctBy { "${it.title}|${it.body}" }
    }.getOrDefault(emptyList())

    fun clearAll(ctx: Context) {
        runCatching { NotificationManagerCompat.from(ctx).cancelAll() }
    }

    data class QuakeAlert(val id: String, val magnitude: Double, val place: String, val timeMs: Long, val depthKm: Double, val url: String)

    fun markQuakeSeen(ctx: Context, id: String) {
        prefs(ctx).edit().putBoolean("quake.seen.$id", true).apply()
    }

    /** Consulta sismos >= 4.5 en las últimas 24 h cerca del país/ciudad visitada (API oficial USGS). */
    suspend fun checkEarthquake(ctx: Context, city: City): QuakeAlert? = withContext(Dispatchers.IO) {
        runCatching {
            val since = Instant.now().minusSeconds(24 * 3600).toString()
            val url = "https://earthquake.usgs.gov/fdsnws/event/1/query?format=geojson&minmagnitude=4.5" +
                "&latitude=${city.lat}&longitude=${city.lon}&maxradiuskm=500&starttime=$since&orderby=time&limit=1"
            val conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 8000; readTimeout = 8000; setRequestProperty("User-Agent", "TravelsERD/3.1")
            }
            if (conn.responseCode !in 200..299) return@runCatching null
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val features = JSONObject(text).optJSONArray("features") ?: return@runCatching null
            if (features.length() == 0) return@runCatching null
            val f = features.getJSONObject(0)
            val id = f.optString("id")
            if (id.isBlank() || prefs(ctx).getBoolean("quake.seen.$id", false)) return@runCatching null
            val props = f.getJSONObject("properties")
            val mag = props.optDouble("mag", 0.0)
            if (mag < 4.5) return@runCatching null
            val coords = f.optJSONObject("geometry")?.optJSONArray("coordinates")
            val depth = if (coords != null && coords.length() >= 3) coords.optDouble(2, 0.0) else 0.0
            QuakeAlert(
                id = id,
                magnitude = mag,
                place = props.optString("place", city.name),
                timeMs = props.optLong("time", System.currentTimeMillis()),
                depthKm = depth,
                url = props.optString("url", "https://earthquake.usgs.gov/")
            )
        }.getOrNull()
    }

    // ---------- Viaje ----------

    private fun time(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT).withLocale(Lang.locale))

    private fun flight(l: FlightLeg) = listOf(l.airline, l.flight).filter { it.isNotBlank() }.joinToString(" ")

    private fun describe(label: String, l: FlightLeg): String =
        if (!l.isSet) "$label: " + T("eliminado", "removed")
        else "$label: ${flight(l)} · ${formatLegDate(l.date)}"

    private fun day(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("EEEE d MMMM", Lang.locale))

    /**
     * Vuelve a programar los recordatorios. Si hubo un cambio, también lo avisa.
     *  - 48 h antes de cada vuelo: hacer el E-Ticket (debe estar listo al menos 24 h antes).
     *  - 24 h antes de cada vuelo: hacer el check-in con la aerolínea.
     *  - 3 h antes de cada vuelo: estar ya en el aeropuerto.
     */
    fun tripChanged(ctx: Context, trip: Trip, old: Trip?) {
        val wm = WorkManager.getInstance(ctx)
        wm.cancelAllWorkByTag(TRIP)
        if (!tripAlerts(ctx)) return
        listOf(Triple(1, trip.arrival, true), Triple(3, trip.departure, false)).forEach { (id, leg, isArrival) ->
            if (!leg.isSet) return@forEach
            val kind = if (isArrival) T("llegada", "arrival") else T("salida", "departure")
            remind(wm, id, leg.date - 48 * 3_600_000L, T("📝 Haz tu E-Ticket", "📝 Fill in your E-Ticket"),
                TF("Completa el E-Ticket de {0} para el vuelo {1} del {2}. Debe estar listo al menos 24 horas antes del viaje. Es gratis en eticket.migracion.gob.do.",
                    "Complete the {0} E-Ticket for flight {1} on {2}. It must be ready at least 24 hours before the trip. It's free at eticket.migracion.gob.do.",
                    kind, flight(leg), day(leg.date)))
            remind(wm, id + 1, leg.date - 24 * 3_600_000L, T("✅ Haz el check-in de tu vuelo", "✅ Check in for your flight"),
                TF("Ya puedes hacer el check-in en línea del vuelo {0} con {1} (sale mañana a las {2}). Hazlo en la app o web de la aerolínea.",
                    "Online check-in is open for flight {0} with {1} (leaves tomorrow at {2}). Do it in the airline's app or website.",
                    flight(leg), leg.airline.ifBlank { T("tu aerolínea", "your airline") }, time(leg.date)))
        }
        if (trip.arrival.isSet) airport(wm, 6, flight(trip.arrival), trip.arrival.city, trip.arrival.date)
        val d = trip.departure
        if (d.isSet) airport(wm, 5, flight(d), Airports.find(d.airport).name, d.date)
        planReminders(wm, trip)
        if (old != null) {
            val lines = buildList {
                if (old.arrival != trip.arrival) add(describe(T("Llegada", "Arrival"), trip.arrival))
                if (old.departure != trip.departure) add(describe(T("Regreso", "Return"), trip.departure))
            }
            if (lines.isNotEmpty()) post(ctx, TRIP, 10, T("Tu viaje cambió", "Your trip changed"),
                lines.joinToString("\n") + "\n" + T("Los recordatorios se ajustaron.", "Reminders were updated."))
        }
    }

    /** 3 h antes de un vuelo: hay que estar ya en el aeropuerto. */
    private fun airport(wm: WorkManager, id: Int, f: String, from: String, at: Long) {
        val name = if (f.isBlank()) T("Tu vuelo", "Your flight") else TF("Tu vuelo {0}", "Your flight {0}", f)
        var body = TF("{0} sale a las {1}. Ya deberías estar en el aeropuerto: hay que llegar al menos 3 horas antes.",
            "{0} leaves at {1}. You should be at the airport by now: arrive at least 3 hours early.", name, time(at))
        if (from.isNotBlank()) body += " " + TF("Sale desde {0}.", "It departs from {0}.", from)
        remind(wm, id, at - 3 * 3_600_000L, T("Hora de ir al aeropuerto", "Time to head to the airport"), body)
    }

    /**
     * Recordatorios del itinerario:
     *  - Vuelos: 3 h antes, estar ya en el aeropuerto.
     *  - Hoteles: el día del check-in a las 11:00 (o 1 h antes si es más temprano) y 1 h antes del check-out o del late check-out.
     */
    private fun planReminders(wm: WorkManager, trip: Trip) {
        val zone = ZoneId.systemDefault()
        fun at(ms: Long, h: Int) = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate().atTime(h, 0).atZone(zone).toInstant().toEpochMilli()
        trip.plan.forEachIndexed { i, p ->
            val id = 100 + i * 3
            when (p.kind) {
                PlanKind.FLIGHT -> airport(wm, id, listOf(p.name, p.number).filter { it.isNotBlank() }.joinToString(" "), p.from, p.start)
                PlanKind.STAY -> {
                    val lines = listOfNotNull(TF("Tu check-in es a las {0}.", "Your check-in is at {0}.", time(p.start)),
                        p.to.ifBlank { null }, if (p.code.isBlank()) null else T("Reserva", "Booking") + ": " + p.code)
                    remind(wm, id + 1, minOf(at(p.start, 11), p.start - 3_600_000L),
                        TF("🏨 Hoy es tu check-in en {0}", "🏨 Check-in today at {0}", p.title), lines.joinToString("\n"))
                    if (p.hasEnd) remind(wm, id + 2, p.checkout - 3_600_000L,
                        TF("🧳 Tu check-out en {0} es en 1 hora", "🧳 Check-out at {0} in 1 hour", p.title),
                        (if (p.late) T("Tienes late check-out.", "You have late check-out.") + " " else "") +
                            TF("Tu check-out es a las {0}. Revisa que no se te quede nada.", "Your check-out is at {0}. Make sure you don't leave anything behind.", time(p.checkout)))
                }
                else -> {}
            }
        }
    }

    private fun remind(wm: WorkManager, id: Int, at: Long, title: String, body: String, channel: String = TRIP) {
        val delay = at - System.currentTimeMillis()
        if (delay <= 0) return
        wm.enqueue(OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("id" to id, "title" to title, "body" to body, "channel" to channel))
            .addTag(channel).build())
    }

    // ---------- Vencimiento de documentos ----------

    /** date = día de vencimiento guardado como medianoche UTC. */
    data class ExpiryItem(val id: String, val name: String, val date: Long)
    private var lastDocs = emptyList<ExpiryItem>()

    /**
     * Avisa 6, 3 y 1 mes antes de que venza cada documento, una semana antes y el mismo día (a las 9:00).
     * Si ya faltan menos de 6 meses, avisa una vez enseguida.
     */
    fun documentsChanged(ctx: Context, items: List<ExpiryItem>) {
        lastDocs = items
        val wm = WorkManager.getInstance(ctx)
        wm.cancelAllWorkByTag(DOCS)
        if (!docAlerts(ctx)) return
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        for (item in items) {
            val day = Instant.ofEpochMilli(item.date).atZone(ZoneOffset.UTC).toLocalDate()
            if (day.isBefore(today)) continue   // ya vencido
            val date = day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(Lang.locale))
            fun at(d: LocalDate) = d.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
            listOf(Triple("m6", day.minusMonths(6), T("6 meses", "6 months")), Triple("m3", day.minusMonths(3), T("3 meses", "3 months")),
                Triple("m1", day.minusMonths(1), T("1 mes", "1 month")), Triple("w1", day.minusDays(7), T("1 semana", "1 week"))).forEach { (key, d, left) ->
                remind(wm, "doc.${item.id}.$key".hashCode(), at(d), TF("📄 {0} vence en {1}", "📄 {0} expires in {1}", item.name, left),
                    TF("Vence el {0}. Renuévalo con tiempo: muchos países exigen que el pasaporte tenga al menos 6 meses de vigencia para viajar.",
                        "It expires on {0}. Renew it in time: many countries require your passport to be valid for at least 6 months to travel.", date), DOCS)
            }
            remind(wm, "doc.${item.id}.d0".hashCode(), at(day), TF("⚠️ {0} vence hoy", "⚠️ {0} expires today", item.name),
                T("Ya no será válido a partir de mañana.", "It won't be valid from tomorrow."), DOCS)
            // Ya faltan menos de 6 meses: un aviso ahora (una sola vez por documento y fecha).
            if (!day.minusMonths(6).isAfter(today)) {
                val once = "docnotice.${item.id}.${item.date}"
                if (!prefs(ctx).getBoolean(once, false)) {
                    prefs(ctx).edit().putBoolean(once, true).apply()
                    post(ctx, DOCS, "docnow.${item.id}".hashCode(), TF("📄 {0} vence pronto", "📄 {0} expires soon", item.name),
                        TF("Vence el {0} (en {1} días). Renuévalo con tiempo.", "It expires on {0} (in {1} days). Renew it in time.",
                            date, java.time.temporal.ChronoUnit.DAYS.between(today, day)))
                }
            }
        }
    }

    // ---------- Lluvia ----------

    /** Revisa la lluvia cada hora, con conexión, mientras el aviso esté activo. */
    fun scheduleRainChecks(ctx: Context) {
        val wm = WorkManager.getInstance(ctx)
        if (!rainAlerts(ctx)) { wm.cancelUniqueWork(RAIN); return }
        wm.enqueueUniquePeriodicWork(RAIN, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<RainWorker>(1, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build())
    }

    /** Ciudades a vigilar: donde está el usuario y la otra ciudad elegida de RD. */
    private fun watchedCities(ctx: Context): List<City> = listOf("lastHere", "drCity").mapNotNull { key ->
        prefs(ctx).getString(key, null)?.let {
            runCatching { val j = JSONObject(it); City(j.getString("n"), j.getString("r"), j.getString("c"), j.getDouble("lat"), j.getDouble("lon")) }.getOrNull()
        }
    }.distinctBy { it.name }

    suspend fun checkRain(ctx: Context) {
        if (!rainAlerts(ctx)) return
        Lang.mode = prefs(ctx).getString("lang", "auto") ?: "auto"
        Lang.load(ctx)
        for (city in watchedCities(ctx)) {
            val alert = runCatching { Net.rainSoon(city) }.getOrNull() ?: continue
            val key = "rain.${city.name}.${alert.start / 3_600_000L}"   // un solo aviso por ciudad y franja
            if (prefs(ctx).getBoolean(key, false)) continue
            prefs(ctx).edit().putBoolean(key, true).apply()
            post(ctx, RAIN, key.hashCode(), TF("🌧️ Lluvia en camino a {0}", "🌧️ Rain heading to {0}", city.name),
                TF("Ahora está {0}, pero se espera {1} cerca de las {2} ({3}% de probabilidad).",
                    "It's {0} now, but {1} is expected around {2} ({3}% chance).",
                    WeatherCode.text(alert.nowCode).lowercase(), WeatherCode.text(alert.code).lowercase(), time(alert.start), alert.probability))
        }
    }
}

class ReminderWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        Notifier.post(applicationContext, inputData.getString("channel") ?: "trip", inputData.getInt("id", 1), inputData.getString("title") ?: "", inputData.getString("body") ?: "")
        return Result.success()
    }
}

class RainWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        Notifier.checkRain(applicationContext); Result.success()
    }
}
