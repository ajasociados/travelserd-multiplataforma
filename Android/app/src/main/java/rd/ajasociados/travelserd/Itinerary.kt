@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package rd.ajasociados.travelserd

// Itinerario: días del viaje (total, vividos, restantes) y varias paradas (tour por ciudades o países).
// Este archivo es igual en TravelsERD y Travels2World (Itinerary.swift en iPhone y Mac).

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.UUID

/** Una parada del viaje: otra ciudad o país durante las mismas vacaciones. */
data class TripStop(
    val id: String = UUID.randomUUID().toString(),
    val place: String = "",        // ciudad o lugar
    val country: String = "",      // país
    val from: Long = System.currentTimeMillis(),   // día en que llegas
    val to: Long = System.currentTimeMillis(),     // día en que te vas
    val transport: String = "",    // cómo llegas (vuelo, tren, bus, auto…)
    val hotel: String = "",
    val notes: String = "",
) {
    val title: String get() = listOf(place, country).filter { it.isNotBlank() }.joinToString(", ").ifBlank { T("Parada sin nombre", "Unnamed stop") }
}

object TripStops {
    fun toJson(list: List<TripStop>) = JSONArray().apply {
        list.forEach { s ->
            put(JSONObject().put("id", s.id).put("place", s.place).put("country", s.country).put("from", s.from).put("to", s.to)
                .put("transport", s.transport).put("hotel", s.hotel).put("notes", s.notes))
        }
    }

    fun fromJson(a: JSONArray?): List<TripStop> = if (a == null) emptyList() else (0 until a.length()).mapNotNull { i ->
        runCatching {
            val o = a.getJSONObject(i)
            val from = o.getLong("from")
            TripStop(o.optString("id").ifBlank { UUID.randomUUID().toString() }, o.optString("place"), o.optString("country"), from,
                o.optLong("to", from), o.optString("transport"), o.optString("hotel"), o.optString("notes"))
        }.getOrNull()
    }
}

/** Cuentas de días del viaje. */
object TripDays {
    private fun day(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()
    fun days(a: Long, b: Long) = ChronoUnit.DAYS.between(day(a), day(b)).toInt()

    /** Días de una parada, contando el día de llegada y el de salida. */
    fun length(s: TripStop) = maxOf(1, days(s.from, s.to) + 1)

    fun sorted(t: Trip) = t.stops.sortedBy { it.from }

    /** Inicio y fin del viaje: los vuelos, o la primera y la última parada si no hay vuelos. */
    fun span(t: Trip): Pair<Long, Long>? {
        val stops = if (t.isTour) sorted(t) else emptyList()
        val start = if (t.arrival.isSet) t.arrival.date else stops.firstOrNull()?.from
        val end = if (t.departure.isSet) t.departure.date else stops.maxOfOrNull { it.to }
        return if (start != null && end != null && end >= start) start to end else null
    }

    fun current(t: Trip, now: Long) = if (!t.isTour) null else sorted(t).lastOrNull { days(it.from, now) >= 0 && days(now, it.to) >= 0 }
    fun next(t: Trip, now: Long) = if (!t.isTour) null else sorted(t).firstOrNull { days(now, it.from) > 0 }

    /** "12 – 15 nov" */
    fun range(s: TripStop): String {
        val f = DateTimeFormatter.ofPattern("d MMM", Lang.locale)
        val a = day(s.from).format(f); val b = day(s.to).format(f)
        return if (days(s.from, s.to) == 0) a else "$a – $b"
    }

    fun dayCount(n: Int) = if (n == 1) T("1 día", "1 day") else TF("{0} días", "{0} days", n)

    /** Estado de una parada: "Ahora aquí · te quedan 2 días", "Empieza en 5 días", "Terminada". */
    fun stopStatus(s: TripStop, now: Long): String {
        val toStart = days(now, s.from); val left = days(now, s.to)
        return when {
            toStart > 0 -> if (toStart == 1) T("Empieza mañana", "Starts tomorrow") else TF("Empieza en {0} días", "Starts in {0} days", toStart)
            left < 0 -> T("Terminada", "Done")
            left == 0 -> T("Ahora aquí · último día", "Here now · last day")
            else -> T("Ahora aquí", "Here now") + " · " + if (left == 1) T("te queda 1 día más", "1 more day") else TF("te quedan {0} días más", "{0} more days", left)
        }
    }

    /** Medianoche local de un día elegido en el selector (que trabaja en UTC). */
    fun fromPicker(utcMs: Long): Long = Instant.ofEpochMilli(utcMs).atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    fun toPicker(ms: Long): Long = day(ms).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    fun startOfDay(ms: Long): Long = day(ms).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    fun plusDays(ms: Long, n: Long): Long = day(ms).plusDays(n).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
}

/** Lo que se muestra arriba en "Mi viaje". */
data class TripStatus(
    val emoji: String, val title: String, val detail: String?,
    val total: Int? = null,      // días del viaje
    val lived: Int = 0,          // días ya vividos (contando hoy)
    val left: Int? = null,       // días que quedan (sin contar hoy)
    val here: String? = null,    // parada actual o próxima
) {
    companion object {
        /** destName: el país o lugar principal del viaje. */
        fun make(t: Trip, destName: String, now: Long = System.currentTimeMillis()): TripStatus? {
            val a = t.arrival; val d = t.departure
            val span = TripDays.span(t)
            val total = span?.let { TripDays.days(it.first, it.second) + 1 }
            val places = if (t.isTour) t.stops.size else 0
            // En un tour se habla del viaje entero, no de un solo país.
            val arriveName = TripDays.sorted(t).firstOrNull()?.takeIf { t.isTour }?.let { it.place.ifBlank { it.title } } ?: destName
            var s: TripStatus = when {
                span != null && (now < span.first || (a.isSet && now < a.date)) -> {
                    val n = TripDays.days(now, if (a.isSet) a.date else span.first)
                    val title = when (n) {
                        0 -> TF("¡Llegas hoy a {0}!", "You arrive in {0} today!", arriveName)
                        1 -> TF("Llegas mañana a {0}", "You arrive in {0} tomorrow", arriveName)
                        else -> TF("Faltan {0} días para tu llegada", "{0} days until you arrive", n)
                    }
                    var detail = total?.let { TF("Vas a estar {0} días de viaje", "You'll be traveling for {0} days", it) }
                    if (places > 0 && detail != null) detail += " · " + TF("{0} destinos", "{0} destinations", places)
                    TripStatus("🛬", title, detail, total, 0, total)
                }
                span != null && (now <= span.second || (d.isSet && now < d.date)) -> {
                    val left = TripDays.days(now, span.second)
                    val lived = TripDays.days(span.first, now) + 1
                    val title = when (left) {
                        0 -> if (d.isSet) T("Tu vuelo de regreso es hoy", "Your return flight is today") else T("Hoy es el último día del viaje", "Today is the last day of the trip")
                        1 -> if (d.isSet) T("Regresas mañana", "You fly home tomorrow") else T("Mañana termina el viaje", "The trip ends tomorrow")
                        else -> if (places > 0) TF("Te quedan {0} días de viaje", "{0} days of travel left", left)
                            else TF("Te quedan {0} días en {1}", "{0} days left in {1}", left, destName)
                    }
                    TripStatus("🏝️", title, total?.let { TF("Día {0} de {1}", "Day {0} of {1}", lived, it) }, total, minOf(lived, total ?: lived), left)
                }
                d.isSet || span != null -> TripStatus("✈️", T("¡Buen viaje de regreso!", "Have a safe trip home!"),
                    if (places > 0) TF("Visitaste {0} destinos", "You visited {0} destinations", places) else TF("Gracias por visitar {0}", "Thanks for visiting {0}", destName),
                    total, total ?: 0, 0)
                a.isSet -> TripStatus("🏝️", T("¡Disfruta tu estadía!", "Enjoy your stay!"),
                    T("Añade tu vuelo de regreso para ver los días que te quedan", "Add your return flight to see the days you have left"))
                else -> return null
            }
            val c = TripDays.current(t, now)
            val n = TripDays.next(t, now)
            if (c != null) {
                val left = TripDays.days(now, c.to)
                s = s.copy(here = "📍 " + c.title + " · " + TF("día {0} de {1}", "day {0} of {1}", TripDays.days(c.from, now) + 1, TripDays.length(c)) +
                    (if (left > 0) " · " + (if (left == 1) T("queda 1 día aquí", "1 day left here") else TF("quedan {0} días aquí", "{0} days left here", left)) else ""))
            } else if (n != null && (s.left != null || a.isSet)) {
                val k = TripDays.days(now, n.from)
                s = s.copy(here = "➡️ " + TF("Próximo destino: {0}", "Next destination: {0}", n.title) + " · " +
                    if (k == 1) T("mañana", "tomorrow") else TF("en {0} días", "in {0} days", k))
            }
            return s
        }
    }
}

/** Resumen del viaje: título, días (total, vividos, restantes) y parada actual. */
@Composable
fun TripStatusView(s: TripStatus) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(s.emoji, fontSize = 36.sp); Spacer(Modifier.width(12.dp))
            Column {
                Text(s.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                s.detail?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
            }
        }
        val total = s.total
        if (total != null && total > 0) {
            LinearProgressIndicator(progress = { s.lived.coerceAtMost(total).toFloat() / total }, modifier = Modifier.fillMaxWidth(), color = Brand.sea)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                DayStat(T("en total", "in total"), total)
                DayStat(T("vividos", "done"), s.lived.coerceAtMost(total))
                DayStat(T("restantes", "left"), s.left ?: 0)
            }
        }
        s.here?.let { Text(it, fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
private fun DayStat(label: String, n: Int) {
    Column {
        Text(TripDays.dayCount(n), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

/** Tipo de viaje y lista de paradas. */
@Composable
fun ItineraryCard(store: AppStore) {
    var editing by remember { mutableStateOf<TripStop?>(null) }
    var deleting by remember { mutableStateOf<TripStop?>(null) }
    val trip = store.trip
    Card {
        Text(T("Ciudades y países del viaje", "Cities and countries of the trip"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            SegmentedButton(selected = !trip.isTour, onClick = { store.updateTrip(trip.copy(isTour = false)) }, shape = SegmentedButtonDefaults.itemShape(0, 2)) {
                Text(T("Un destino", "One destination"))
            }
            SegmentedButton(selected = trip.isTour, onClick = { store.updateTrip(trip.copy(isTour = true)) }, shape = SegmentedButtonDefaults.itemShape(1, 2)) {
                Text(T("Tour", "Tour"))
            }
        }
        if (trip.isTour) {
            Text(T("Añade cada ciudad o país del viaje con sus fechas: la app te dice dónde estás, cuántos días te quedan en cada lugar y cuál es el próximo destino.",
                "Add each city or country of the trip with its dates: the app tells you where you are, how many days you have left in each place and what's next."),
                style = MaterialTheme.typography.bodySmall)
            TripDays.sorted(trip).forEachIndexed { i, s ->
                HorizontalDivider()
                StopRow(i + 1, s, onEdit = { editing = s }, onDelete = { deleting = s })
            }
            HorizontalDivider()
            TextButton(onClick = { editing = newStop(trip) }) {
                Icon(Icons.Filled.AddCircle, null); Spacer(Modifier.width(6.dp)); Text(T("Añadir otra ciudad o país", "Add another city or country"))
            }
        } else {
            Text(T("¿Vas a varias ciudades o países en estas vacaciones? Elige Tour y añade cada parada.",
                "Visiting several cities or countries on this vacation? Choose Tour and add each stop."), style = MaterialTheme.typography.bodySmall)
        }
    }
    deleting?.let { s ->
        AlertDialog(onDismissRequest = { deleting = null },
            title = { Text(T("¿Borrar esta parada?", "Delete this stop?")) },
            text = { Text(s.title) },
            confirmButton = { TextButton(onClick = { store.updateTrip(store.trip.copy(stops = store.trip.stops.filter { it.id != s.id })); deleting = null }) { Text(T("Borrar", "Delete")) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(T("Cancelar", "Cancel")) } })
    }
    editing?.let { StopEditor(store, it) { editing = null } }
}

/** Nueva parada que empieza donde termina la anterior. */
private fun newStop(trip: Trip): TripStop {
    val last = TripDays.sorted(trip).lastOrNull()
    val from = TripDays.startOfDay(last?.to ?: if (trip.arrival.isSet) trip.arrival.date else System.currentTimeMillis())
    var to = TripDays.plusDays(from, 3)
    if (trip.departure.isSet && to > trip.departure.date && from <= trip.departure.date) to = TripDays.startOfDay(trip.departure.date)
    return TripStop(from = from, to = to)
}

@Composable
private fun StopRow(number: Int, s: TripStop, onEdit: () -> Unit, onDelete: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onEdit).padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.size(30.dp).background(Brand.sea, CircleShape), contentAlignment = Alignment.Center) {
            Text("$number", color = Color.White, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(s.title, style = MaterialTheme.typography.titleMedium)
            Text(TripDays.range(s) + " · " + TripDays.dayCount(TripDays.length(s)), fontWeight = FontWeight.SemiBold)
            Text(TripDays.stopStatus(s, System.currentTimeMillis()))
            if (s.transport.isNotBlank()) Text("🔁 " + s.transport, style = MaterialTheme.typography.bodySmall)
            if (s.hotel.isNotBlank()) Text("🛏️ " + s.hotel, style = MaterialTheme.typography.bodySmall)
            if (s.notes.isNotBlank()) Text(s.notes, style = MaterialTheme.typography.bodySmall)
        }
        IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, T("Borrar", "Delete")) }
    }
}

@Composable
private fun StopEditor(store: AppStore, initial: TripStop, onClose: () -> Unit) {
    var s by remember { mutableStateOf(initial) }
    var pick by remember { mutableStateOf<Boolean?>(null) }   // true = llegada, false = salida
    val isNew = store.trip.stops.none { it.id == initial.id }
    val fmt = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Lang.locale)
    fun shown(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(fmt).replaceFirstChar { it.uppercase() }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().padding(12.dp), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onClose) { Text(T("Cancelar", "Cancel")) }
                    Text(if (isNew) T("Nueva parada", "New stop") else T("Parada", "Stop"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    Button(enabled = s.place.isNotBlank() || s.country.isNotBlank(), onClick = {
                        val clean = s.copy(place = s.place.trim(), country = s.country.trim(), to = maxOf(s.to, s.from))
                        val list = store.trip.stops.toMutableList()
                        val i = list.indexOfFirst { it.id == clean.id }
                        if (i >= 0) list[i] = clean else list += clean
                        store.updateTrip(store.trip.copy(stops = list))
                        onClose()
                    }) { Text(T("Guardar", "Save")) }
                }
                OutlinedTextField(s.place, { s = s.copy(place = it) }, label = { Text(T("Ciudad (ej. Madrid)", "City (e.g. Madrid)")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(s.country, { s = s.copy(country = it) }, label = { Text(T("País (ej. España)", "Country (e.g. Spain)")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Text(T("Fechas", "Dates"), style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pick = true }, Modifier.weight(1f)) {
                        Column { Text(T("Llegas", "You arrive"), style = MaterialTheme.typography.labelSmall); Text(shown(s.from)) }
                    }
                    OutlinedButton(onClick = { pick = false }, Modifier.weight(1f)) {
                        Column { Text(T("Te vas", "You leave"), style = MaterialTheme.typography.labelSmall); Text(shown(s.to)) }
                    }
                }
                Text(TF("Vas a estar {0} aquí", "You'll be here {0}", TripDays.dayCount(TripDays.length(s))))
                OutlinedTextField(s.transport, { s = s.copy(transport = it) }, label = { Text(T("Cómo llegas (vuelo, tren, bus, auto…)", "How you get there (flight, train, bus, car…)")) }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(s.hotel, { s = s.copy(hotel = it) }, label = { Text(T("Hotel o alojamiento", "Hotel or accommodation")) }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(s.notes, { s = s.copy(notes = it) }, label = { Text(T("Notas", "Notes")) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                if (!isNew) TextButton(onClick = { store.updateTrip(store.trip.copy(stops = store.trip.stops.filter { it.id != s.id })); onClose() },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Icon(Icons.Filled.Delete, null); Spacer(Modifier.width(6.dp)); Text(T("Borrar esta parada", "Delete this stop"))
                }
            }
        }
    }

    pick?.let { arriving ->
        val state = rememberDatePickerState(initialSelectedDateMillis = TripDays.toPicker(if (arriving) s.from else s.to))
        DatePickerDialog(onDismissRequest = { pick = null },
            confirmButton = { TextButton(onClick = {
                state.selectedDateMillis?.let { ms ->
                    val d = TripDays.fromPicker(ms)
                    s = if (arriving) s.copy(from = d, to = maxOf(s.to, d)) else s.copy(to = maxOf(d, s.from))
                }
                pick = null
            }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { pick = null }) { Text(T("Cancelar", "Cancel")) } }) { DatePicker(state) }
    }
}

/** Texto del itinerario con todas las paradas (para compartir). */
fun stopsText(t: Trip): String? {
    if (!t.isTour || t.stops.isEmpty()) return null
    val lines = mutableListOf("🗺️ " + T("Itinerario", "Itinerary"))
    TripDays.sorted(t).forEachIndexed { i, s ->
        var l = "${i + 1}. ${s.title} · ${TripDays.range(s)} (${TripDays.dayCount(TripDays.length(s))})"
        if (s.transport.isNotBlank()) l += "\n   " + s.transport
        if (s.hotel.isNotBlank()) l += "\n   🛏️ " + s.hotel
        lines += l
    }
    return lines.joinToString("\n")
}
