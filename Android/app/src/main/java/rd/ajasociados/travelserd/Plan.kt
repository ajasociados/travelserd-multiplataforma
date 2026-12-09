@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package rd.ajasociados.travelserd

// Pestaña "Itinerario" de Mi viaje: vuelos, trenes, buses o autos a otras ciudades o países,
// hoteles con su hora de check-in y check-out, y actividades, ordenados por día.
// Cada entrada puede guardar sus boletos (PDF o fotos) y, si es un vuelo, el pase de Wallet.
// Este archivo es igual en TravelsERD y Travels2World (Plan.swift en iPhone y Mac).

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

enum class PlanKind(val key: String) {
    FLIGHT("flight"), TRANSFER("transfer"), STAY("stay"), ACTIVITY("activity");

    val label: String get() = when (this) {
        FLIGHT -> T("Vuelo", "Flight")
        TRANSFER -> T("Tren, bus o auto", "Train, bus or car")
        STAY -> T("Hotel o alojamiento", "Hotel or accommodation")
        ACTIVITY -> T("Actividad o visita", "Activity or visit")
    }
    val icon: ImageVector get() = when (this) {
        FLIGHT -> Icons.Filled.Flight
        TRANSFER -> Icons.Filled.DirectionsBus
        STAY -> Icons.Filled.Hotel
        ACTIVITY -> Icons.Filled.Star
    }
    val color: Color get() = when (this) {
        FLIGHT -> Brand.sea
        TRANSFER -> Color(0xFF5856D6)
        STAY -> Brand.sun
        ACTIVITY -> Color(0xFFFF2D55)
    }

    companion object { fun of(k: String) = entries.firstOrNull { it.key == k } ?: ACTIVITY }
}

/** Una entrada del itinerario. */
data class PlanItem(
    val id: String = UUID.randomUUID().toString(),
    val kind: PlanKind = PlanKind.FLIGHT,
    val name: String = "",       // aerolínea, medio de transporte, hotel o actividad
    val number: String = "",     // número de vuelo, tren o bus
    val from: String = "",       // desde (ciudad, país o aeropuerto)
    val to: String = "",         // hacia; en un hotel o actividad: dirección o lugar
    val start: Long = System.currentTimeMillis(),   // salida, check-in o inicio
    val end: Long = System.currentTimeMillis(),     // llegada, check-out o fin
    val hasEnd: Boolean = true,
    val code: String = "",       // código de reserva o confirmación
    val notes: String = "",
    val files: List<String> = emptyList(),   // boletos guardados (PDF o fotos)
    val walletPass: String = "",             // pase de abordar de la aerolínea (.pkpass)
    val late: Boolean = false,               // hotel: late check-out
    val lateEnd: Long = end,                 // hora del late check-out
    val address: String = "",                // vuelo o traslado: dirección del aeropuerto o estación de salida
) {
    /** Hora real de salida del hotel (la del late check-out si lo tienes). */
    val checkout: Long get() = if (late) lateEnd else end
    val title: String get() {
        val nn = listOf(name, number).filter { it.isNotBlank() }.joinToString(" ")
        return when (kind) {
            PlanKind.FLIGHT -> if (nn.isBlank()) T("Vuelo", "Flight") else TF("Vuelo {0}", "Flight {0}", nn)
            PlanKind.TRANSFER -> nn.ifBlank { T("Traslado", "Transfer") }
            PlanKind.STAY -> name.ifBlank { T("Alojamiento", "Accommodation") }
            PlanKind.ACTIVITY -> name.ifBlank { T("Actividad", "Activity") }
        }
    }
    /** Dirección para "Cómo llegar": el aeropuerto o estación de salida, el hotel o el lugar de la visita. */
    val directionsAddress: String? get() {
        val a = address.trim(); val place = to.trim()
        return when (kind) {
            PlanKind.FLIGHT -> a.ifBlank { if (from.isBlank()) null else TF("Aeropuerto {0}", "{0} Airport", from) }
            PlanKind.TRANSFER -> a.ifBlank { null }
            PlanKind.STAY, PlanKind.ACTIVITY ->
                if (place.isNotBlank()) (if (kind == PlanKind.STAY && name.isNotBlank()) "$name, $place" else place) else name.ifBlank { null }
        }
    }
    val route: String? get() =
        if (kind != PlanKind.FLIGHT && kind != PlanKind.TRANSFER) null
        else listOf(from, to).filter { it.isNotBlank() }.joinToString(" → ").ifBlank { null }
}

object PlanItems {
    fun toJson(list: List<PlanItem>) = JSONArray().apply {
        list.forEach { p ->
            put(JSONObject().put("id", p.id).put("kind", p.kind.key).put("name", p.name).put("number", p.number)
                .put("from", p.from).put("to", p.to).put("start", p.start).put("end", p.end).put("hasEnd", p.hasEnd)
                .put("code", p.code).put("notes", p.notes).put("files", JSONArray(p.files)).put("walletPass", p.walletPass)
                .put("late", p.late).put("lateEnd", p.lateEnd).put("address", p.address))
        }
    }

    fun fromJson(a: JSONArray?): List<PlanItem> = if (a == null) emptyList() else (0 until a.length()).mapNotNull { i ->
        runCatching {
            val o = a.getJSONObject(i)
            val start = o.getLong("start")
            val f = o.optJSONArray("files")
            PlanItem(o.optString("id").ifBlank { UUID.randomUUID().toString() }, PlanKind.of(o.optString("kind")), o.optString("name"),
                o.optString("number"), o.optString("from"), o.optString("to"), start, o.optLong("end", start), o.optBoolean("hasEnd", true),
                o.optString("code"), o.optString("notes"), if (f == null) emptyList() else (0 until f.length()).map { f.getString(it) },
                o.optString("walletPass"), o.optBoolean("late"), o.optLong("lateEnd", o.optLong("end", start)), o.optString("address"))
        }.getOrNull()
    }
}

/** Boletos guardados (PDF o fotos) en la carpeta de la app. */
object PlanFiles {
    private fun folder(ctx: Context) = File(ctx.filesDir, "tickets").apply { mkdirs() }
    fun file(ctx: Context, name: String): File? = name.takeIf { it.isNotBlank() }?.let { File(folder(ctx), it) }?.takeIf { it.exists() }
    fun delete(ctx: Context, name: String) { file(ctx, name)?.delete() }
    fun deleteAll(ctx: Context, p: PlanItem) { p.files.forEach { delete(ctx, it) }; WalletPasses.delete(ctx, p.walletPass) }
    fun isPDF(name: String) = name.lowercase().endsWith(".pdf")

    fun import(ctx: Context, uri: Uri): String? = runCatching {
        val type = ctx.contentResolver.getType(uri) ?: ""
        val ext = when {
            type == "application/pdf" -> "pdf"
            type == "image/png" -> "png"
            type.startsWith("image/") -> "jpg"
            else -> uri.lastPathSegment?.substringAfterLast('.', "pdf")?.lowercase()?.take(4) ?: "pdf"
        }
        val name = "${UUID.randomUUID()}.$ext"
        ctx.contentResolver.openInputStream(uri)!!.use { i -> File(folder(ctx), name).outputStream().use { i.copyTo(it) } }
        name
    }.getOrNull()

    fun open(ctx: Context, name: String): Boolean {
        val f = file(ctx, name) ?: return false
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        val type = if (isPDF(name)) "application/pdf" else "image/*"
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        PickerGuard.active = true
        return runCatching { ctx.startActivity(Intent.createChooser(i, T("Abrir boleto", "Open ticket")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    }
}

/** Un momento del itinerario: la salida de un vuelo, un check-in, un check-out… */
data class PlanEvent(val item: PlanItem, val isEnd: Boolean = false, val fromTrip: Boolean? = null) {
    val key: String get() = item.id + if (isEnd) ".end" else ""
    val date: Long get() = if (isEnd) (if (item.kind == PlanKind.STAY) item.checkout else item.end) else item.start
    val headline: String get() = if (item.kind == PlanKind.STAY) (if (isEnd) T("Check-out", "Check-out") else T("Check-in", "Check-in")) + " · " + item.title else item.title
}

object PlanTimeline {
    private val zone: ZoneId get() = ZoneId.systemDefault()
    private fun zdt(ms: Long): ZonedDateTime = Instant.ofEpochMilli(ms).atZone(zone)
    private fun day(ms: Long): LocalDate = zdt(ms).toLocalDate()

    /** Los vuelos de "Mi viaje" también salen en el itinerario. */
    fun tripFlights(t: Trip): List<PlanEvent> = listOf(true, false).mapNotNull { arrival ->
        val l = if (arrival) t.arrival else t.departure
        if (!l.isSet) null else PlanEvent(PlanItem(if (arrival) "trip.arrival" else "trip.departure", PlanKind.FLIGHT, l.airline, l.flight,
            if (arrival) l.city else l.airport, if (arrival) l.airport else l.city, l.date, l.date, false, l.booking, walletPass = l.walletPass), fromTrip = arrival)
    }

    fun events(t: Trip): List<PlanEvent> = (tripFlights(t) + t.plan.flatMap { p ->
        listOfNotNull(PlanEvent(p), if (p.kind == PlanKind.STAY && p.hasEnd) PlanEvent(p, isEnd = true) else null)
    }).sortedBy { it.date }

    fun days(t: Trip): List<Pair<LocalDate, List<PlanEvent>>> = events(t).groupBy { day(it.date) }.toSortedMap().map { it.key to it.value }

    fun next(t: Trip, now: Long = System.currentTimeMillis()) = events(t).firstOrNull { it.date >= now }

    fun dayTitle(d: LocalDate): String {
        val s = d.format(DateTimeFormatter.ofPattern(if (Lang.code == "en") "EEEE, MMMM d" else "EEEE d MMMM", Lang.locale))
        val t = s.replaceFirstChar { it.uppercase() }
        val today = LocalDate.now(zone)
        return when (d) {
            today -> T("Hoy", "Today") + " · " + t
            today.plusDays(1) -> T("Mañana", "Tomorrow") + " · " + t
            else -> t
        }
    }

    fun time(ms: Long): String = zdt(ms).format(DateTimeFormatter.ofPattern("h:mm a", Lang.locale))
    private fun short(ms: Long): String = zdt(ms).format(DateTimeFormatter.ofPattern("EEE d MMM, h:mm a", Lang.locale))
    fun dateLabel(ms: Long): String = zdt(ms).format(DateTimeFormatter.ofPattern("EEE d MMM yyyy", Lang.locale)).replaceFirstChar { it.uppercase() }

    fun `when`(ms: Long): String {
        val d = day(ms); val today = LocalDate.now(zone)
        return when (d) {
            today -> T("hoy", "today") + " " + time(ms)
            today.plusDays(1) -> T("mañana", "tomorrow") + " " + time(ms)
            else -> short(ms)
        }
    }

    fun arrivalText(p: PlanItem): String? {
        if ((p.kind != PlanKind.FLIGHT && p.kind != PlanKind.TRANSFER) || !p.hasEnd || p.end <= p.start) return null
        return if (day(p.start) == day(p.end)) TF("Llega {0}", "Arrives {0}", time(p.end)) else TF("Llega el {0}", "Arrives on {0}", short(p.end))
    }

    fun details(e: PlanEvent): List<String> {
        val p = e.item
        val out = mutableListOf<String>()
        p.route?.let { out += it }
        if ((p.kind == PlanKind.FLIGHT || p.kind == PlanKind.TRANSFER) && p.address.isNotBlank()) out += "📍 " + p.address
        arrivalText(p)?.let { out += it }
        if (p.kind == PlanKind.STAY) {
            if (p.to.isNotBlank()) out += p.to
            if (!e.isEnd && p.hasEnd) {
                val n = maxOf(0, TripDays.days(p.start, p.end))
                out += TF("Check-out {0}", "Check-out {0}", `when`(p.checkout)) + if (n > 0) " · " + (if (n == 1) T("1 noche", "1 night") else TF("{0} noches", "{0} nights", n)) else ""
            }
        }
        if (p.kind == PlanKind.STAY && p.late) out += T("Late check-out confirmado", "Late check-out confirmed")
        if (p.kind == PlanKind.ACTIVITY) {
            if (p.to.isNotBlank()) out += p.to
            if (p.hasEnd && p.end > p.start) out += TF("Hasta {0}", "Until {0}", time(p.end))
        }
        if (p.code.isNotBlank()) out += T("Reserva", "Booking") + ": " + p.code
        return out
    }

    /** El itinerario completo, día por día (para compartir). */
    fun text(t: Trip): String {
        val lines = mutableListOf<String>()
        days(t).forEach { (d, events) ->
            if (lines.isNotEmpty()) lines += ""
            lines += "📅 " + dayTitle(d)
            events.forEach { e ->
                var l = "• " + time(e.date) + " · " + e.headline
                details(e).forEach { l += "\n   $it" }
                if (!e.isEnd && e.item.notes.isNotBlank()) l += "\n   " + e.item.notes
                lines += l
            }
        }
        stopsText(t)?.let { lines += ""; lines += it }
        return lines.joinToString("\n")
    }

    fun payload(ctx: Context, t: Trip): SharePayload {
        val title = T("Itinerario de viaje", "Travel itinerary")
        val body = text(t)
        return SharePayload(title, "🗺️ $title\n\n$body", Sharing.textPDF(ctx, title, body, title))
    }
}

// ---------- Pestaña Itinerario ----------

@Composable
fun ItineraryPage(store: AppStore) {
    var editing by remember { mutableStateOf<PlanItem?>(null) }
    var deleting by remember { mutableStateOf<PlanItem?>(null) }
    var editingLeg by remember { mutableStateOf<Boolean?>(null) }
    var addMenu by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val trip = store.trip
    val days = PlanTimeline.days(trip)

    fun open(e: PlanEvent) {
        if (e.fromTrip != null) editingLeg = e.fromTrip
        else trip.plan.firstOrNull { it.id == e.item.id }?.let { editing = it }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card {
            val n = PlanTimeline.next(trip)
            if (n != null) Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(n.item.kind.icon, null, tint = n.item.kind.color, modifier = Modifier.size(32.dp)); Spacer(Modifier.width(12.dp))
                Column {
                    Text(T("Lo próximo", "Coming up"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Text(n.headline, style = MaterialTheme.typography.titleMedium)
                    Text(PlanTimeline.`when`(n.date))
                }
            } else Text(if (days.isEmpty()) T("Añade tus vuelos, trenes o buses a otras ciudades o países, tus hoteles con la hora de check-in y check-out, y lo que vas a visitar. Todo queda ordenado por día.",
                    "Add your flights, trains or buses to other cities or countries, your hotels with check-in and check-out times, and what you'll visit. Everything is sorted by day.")
                else T("No tienes nada más programado.", "You have nothing else planned."))
            Box {
                Button(onClick = { addMenu = true }, Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.AddCircle, null); Spacer(Modifier.width(8.dp)); Text(T("Añadir al itinerario", "Add to itinerary"))
                }
                DropdownMenu(addMenu, { addMenu = false }) {
                    PlanKind.entries.forEach { k ->
                        DropdownMenuItem(text = { Text(k.label) }, leadingIcon = { Icon(k.icon, null) }, onClick = { addMenu = false; editing = newItem(trip, k) })
                    }
                }
            }
            if (days.isNotEmpty()) {
                Text(T("Compartir el itinerario", "Share the itinerary"), style = MaterialTheme.typography.labelLarge)
                ShareRow { PlanTimeline.payload(ctx, store.trip) }
            }
        }

        days.forEach { (d, events) ->
            SectionLabel(PlanTimeline.dayTitle(d), Icons.Filled.CalendarMonth)
            Card {
                events.forEachIndexed { i, e ->
                    if (i > 0) HorizontalDivider()
                    PlanRow(e, onOpen = { open(e) }, onDelete = if (e.fromTrip == null) ({ deleting = e.item }) else null)
                }
            }
        }

        ItineraryCard(store)
    }

    deleting?.let { p ->
        AlertDialog(onDismissRequest = { deleting = null },
            title = { Text(T("¿Borrar del itinerario?", "Delete from itinerary?")) },
            text = { Text(T("También se borran los boletos guardados en esta entrada.", "The tickets saved in this entry are deleted too.")) },
            confirmButton = { TextButton(onClick = {
                PlanFiles.deleteAll(ctx, p); store.updateTrip(store.trip.copy(plan = store.trip.plan.filter { it.id != p.id })); deleting = null
            }) { Text(T("Borrar", "Delete")) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(T("Cancelar", "Cancel")) } })
    }
    editing?.let { PlanEditor(store, it) { editing = null } }
    editingLeg?.let { LegEditor(store, it) { editingLeg = null } }
}

/** Nueva entrada con fechas razonables: después de lo último que tengas programado. */
private fun newItem(trip: Trip, kind: PlanKind): PlanItem {
    val zone = ZoneId.systemDefault()
    val last = PlanTimeline.events(trip).lastOrNull()?.date
    var base = Instant.ofEpochMilli(maxOf(last ?: 0L, System.currentTimeMillis())).atZone(zone).toLocalDate()
    if (last != null) base = base.plusDays(1)
    fun at(d: LocalDate, h: Int) = d.atTime(h, 0).atZone(zone).toInstant().toEpochMilli()
    return when (kind) {
        PlanKind.FLIGHT -> PlanItem(kind = kind, start = at(base, 10), end = at(base, 13))
        PlanKind.TRANSFER -> PlanItem(kind = kind, start = at(base, 10), end = at(base, 12))
        PlanKind.STAY -> PlanItem(kind = kind, start = at(base, 15), end = at(base.plusDays(2), 12), lateEnd = at(base.plusDays(2), 14))
        PlanKind.ACTIVITY -> PlanItem(kind = kind, start = at(base, 9), end = at(base, 12), hasEnd = false)
    }
}

@Composable
private fun PlanRow(e: PlanEvent, onOpen: () -> Unit, onDelete: (() -> Unit)?) {
    val ctx = LocalContext.current
    val p = e.item
    Row(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
        Text(PlanTimeline.time(e.date), fontWeight = FontWeight.SemiBold, modifier = Modifier.width(72.dp).padding(top = 4.dp))
        Box(Modifier.size(30.dp).background(p.kind.color, CircleShape), contentAlignment = Alignment.Center) {
            val icon = if (p.kind == PlanKind.STAY) (if (e.isEnd) Icons.Filled.MeetingRoom else Icons.Filled.Key) else p.kind.icon
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(e.headline, style = MaterialTheme.typography.titleMedium)
            e.fromTrip?.let { Text(if (it) T("Vuelo de llegada · de Mi viaje", "Arrival flight · from My trip") else T("Vuelo de regreso · de Mi viaje", "Return flight · from My trip"),
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold) }
            PlanTimeline.details(e).forEach { Text(it) }
            if (!e.isEnd && p.notes.isNotBlank()) Text(p.notes, style = MaterialTheme.typography.bodySmall)
            if (!e.isEnd) {
                val files = p.files.count { PlanFiles.file(ctx, it) != null }
                val pass = WalletPasses.file(ctx, p.walletPass) != null
                if (files > 0 || pass) Text(listOfNotNull(
                    if (files > 0) "📎 " + (if (files == 1) T("1 boleto", "1 ticket") else TF("{0} boletos", "{0} tickets", files)) else null,
                    if (pass) "🎫 Wallet" else null).joinToString("   "), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
        }
        if (!e.isEnd) p.directionsAddress?.let { DirectionsButton(it, compact = true) }
        if (onDelete != null) IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, T("Borrar", "Delete")) }
    }
}

// ---------- Editor ----------

@Composable
private fun PlanField(v: String, label: String, single: Boolean = true, set: (String) -> Unit) =
    OutlinedTextField(v, set, Modifier.fillMaxWidth(), singleLine = single, label = { Text(label) })

/** Botones de fecha y hora. */
@Composable
private fun DateTimeRow(label: String, ms: Long, onChange: (Long) -> Unit) {
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    val dt = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
    Text(label, style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { pickDate = true }, Modifier.weight(1.4f)) {
            Icon(Icons.Filled.CalendarMonth, null); Spacer(Modifier.width(6.dp)); Text(PlanTimeline.dateLabel(ms))
        }
        OutlinedButton(onClick = { pickTime = true }, Modifier.weight(1f)) {
            Icon(Icons.Filled.Schedule, null); Spacer(Modifier.width(6.dp)); Text(PlanTimeline.time(ms))
        }
    }
    if (pickDate) {
        // El selector de fecha trabaja en UTC: se convierte para no perder un día.
        val state = rememberDatePickerState(initialSelectedDateMillis = dt.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(onDismissRequest = { pickDate = false },
            confirmButton = { TextButton(onClick = {
                state.selectedDateMillis?.let { d -> onChange(dt.with(Instant.ofEpochMilli(d).atZone(ZoneOffset.UTC).toLocalDate()).toInstant().toEpochMilli()) }
                pickDate = false
            }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text(T("Cancelar", "Cancel")) } }) { DatePicker(state) }
    }
    if (pickTime) {
        val state = rememberTimePickerState(dt.hour, dt.minute)
        AlertDialog(onDismissRequest = { pickTime = false },
            confirmButton = { TextButton(onClick = { onChange(dt.withHour(state.hour).withMinute(state.minute).toInstant().toEpochMilli()); pickTime = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text(T("Cancelar", "Cancel")) } },
            text = { TimePicker(state) })
    }
}

@Composable
private fun PlanEditor(store: AppStore, initial: PlanItem, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var p by remember { mutableStateOf(initial) }
    var kindMenu by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val isNew = store.trip.plan.none { it.id == initial.id }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val names = uris.mapNotNull { PlanFiles.import(ctx, it) }
        failed = names.size < uris.size
        p = p.copy(files = p.files + names)
    }
    fun moveStart(ms: Long) { p = p.copy(start = ms, end = maxOf(ms, p.end + (ms - p.start))) }
    fun close(saved: Boolean) {
        if (saved) {
            initial.files.filter { it !in p.files }.forEach { PlanFiles.delete(ctx, it) }
            if (initial.walletPass.isNotBlank() && initial.walletPass != p.walletPass) WalletPasses.delete(ctx, initial.walletPass)
        } else {
            p.files.filter { it !in initial.files }.forEach { PlanFiles.delete(ctx, it) }
            if (p.walletPass != initial.walletPass) WalletPasses.delete(ctx, p.walletPass)
        }
        onClose()
    }

    Dialog(onDismissRequest = { close(false) }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().padding(12.dp), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { close(false) }) { Text(T("Cancelar", "Cancel")) }
                    Text(if (isNew) T("Nueva entrada", "New entry") else p.kind.label, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    Button(onClick = {
                        val clean = p.copy(name = p.name.trim(), number = p.number.trim(), from = p.from.trim(), to = p.to.trim(), address = p.address.trim(), code = p.code.trim(),
                            hasEnd = p.hasEnd || p.kind == PlanKind.STAY, end = maxOf(p.end, p.start), lateEnd = maxOf(p.lateEnd, p.end, p.start))
                        val list = store.trip.plan.toMutableList()
                        val i = list.indexOfFirst { it.id == clean.id }
                        if (i >= 0) list[i] = clean else list += clean
                        store.updateTrip(store.trip.copy(plan = list))
                        p = clean; close(true)
                    }) { Text(T("Guardar", "Save")) }
                }
                Box {
                    OutlinedButton(onClick = { kindMenu = true }, Modifier.fillMaxWidth()) {
                        Icon(p.kind.icon, null); Spacer(Modifier.width(8.dp)); Text(p.kind.label, Modifier.weight(1f)); Icon(Icons.Filled.ArrowDropDown, null)
                    }
                    DropdownMenu(kindMenu, { kindMenu = false }) {
                        PlanKind.entries.forEach { k -> DropdownMenuItem(text = { Text(k.label) }, leadingIcon = { Icon(k.icon, null) }, onClick = { p = p.copy(kind = k); kindMenu = false }) }
                    }
                }
                when (p.kind) {
                    PlanKind.FLIGHT -> {
                        PlanField(p.name, T("Aerolínea (ej. JetBlue)", "Airline (e.g. JetBlue)")) { p = p.copy(name = it) }
                        PlanField(p.number, T("Número de vuelo (ej. B6 509)", "Flight number (e.g. B6 509)")) { p = p.copy(number = it) }
                        PlanField(p.from, T("Desde (ciudad o aeropuerto)", "From (city or airport)")) { p = p.copy(from = it) }
                        PlanField(p.to, T("Hacia (ciudad o aeropuerto)", "To (city or airport)")) { p = p.copy(to = it) }
                        PlanField(p.address, T("Dirección del aeropuerto de salida (opcional)", "Departure airport address (optional)"), single = false) { p = p.copy(address = it) }
                    }
                    PlanKind.TRANSFER -> {
                        PlanField(p.name, T("Cómo vas (tren, bus, auto, ferry…)", "How you go (train, bus, car, ferry…)")) { p = p.copy(name = it) }
                        PlanField(p.number, T("Número o compañía", "Number or company")) { p = p.copy(number = it) }
                        PlanField(p.from, T("Desde (ciudad o país)", "From (city or country)")) { p = p.copy(from = it) }
                        PlanField(p.to, T("Hacia (ciudad o país)", "To (city or country)")) { p = p.copy(to = it) }
                        PlanField(p.address, T("Dirección de salida (estación, terminal…)", "Departure address (station, terminal…)"), single = false) { p = p.copy(address = it) }
                    }
                    PlanKind.STAY -> {
                        PlanField(p.name, T("Hotel o alojamiento", "Hotel or accommodation")) { p = p.copy(name = it) }
                        PlanField(p.to, T("Dirección", "Address"), single = false) { p = p.copy(to = it) }
                    }
                    PlanKind.ACTIVITY -> {
                        PlanField(p.name, T("Qué vas a hacer (ej. Tour por la ciudad)", "What you'll do (e.g. City tour)")) { p = p.copy(name = it) }
                        PlanField(p.to, T("Lugar o dirección", "Place or address"), single = false) { p = p.copy(to = it) }
                    }
                }

                p.directionsAddress?.let { DirectionsButton(it) }

                if (p.kind == PlanKind.STAY) {
                    SectionLabel(T("Llegada y salida", "Check-in and check-out"), Icons.Filled.Key)
                    DateTimeRow(T("Check-in", "Check-in"), p.start) { p = p.copy(start = it, end = maxOf(it, p.end)) }
                    DateTimeRow(T("Check-out", "Check-out"), p.end) { p = p.copy(end = maxOf(it, p.start), lateEnd = maxOf(p.lateEnd, it)) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(T("Tengo late check-out", "I have late check-out"), Modifier.weight(1f))
                        Switch(p.late, { p = p.copy(late = it, lateEnd = if (it && p.lateEnd <= p.end) p.end + 2 * 3_600_000L else p.lateEnd) })
                    }
                    if (p.late) DateTimeRow(T("Hora del late check-out", "Late check-out time"), p.lateEnd) { p = p.copy(lateEnd = maxOf(it, p.end)) }
                    Text(T("Te avisamos a las 11:00 del día del check-in y una hora antes del check-out (o del late check-out).",
                        "We remind you at 11:00 on check-in day and one hour before check-out (or late check-out)."), style = MaterialTheme.typography.bodySmall)
                    val n = maxOf(0, TripDays.days(p.start, p.end))
                    Text(if (n == 1) T("1 noche", "1 night") else TF("{0} noches", "{0} nights", n))
                } else {
                    val (startLabel, endLabel) = if (p.kind == PlanKind.ACTIVITY) T("Empieza", "Starts") to T("Termina", "Ends") else T("Sale", "Departs") to T("Llega", "Arrives")
                    SectionLabel(T("Fecha y hora", "Date and time"), Icons.Filled.Schedule)
                    DateTimeRow(startLabel, p.start) { moveStart(it) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (p.kind == PlanKind.ACTIVITY) T("Añadir hora de fin", "Add end time") else T("Añadir hora de llegada", "Add arrival time"), Modifier.weight(1f))
                        Switch(p.hasEnd, { p = p.copy(hasEnd = it) })
                    }
                    if (p.hasEnd) DateTimeRow(endLabel, p.end) { p = p.copy(end = maxOf(it, p.start)) }
                }

                SectionLabel(T("Mi reserva", "My booking"), Icons.Filled.ConfirmationNumber)
                PlanField(p.code, when (p.kind) {
                    PlanKind.FLIGHT -> T("Código de reserva (localizador)", "Booking code (record locator)")
                    PlanKind.STAY -> T("Código de confirmación", "Confirmation code")
                    else -> T("Código de reserva", "Booking code")
                }) { p = p.copy(code = it) }
                PlanField(p.notes, T("Notas", "Notes"), single = false) { p = p.copy(notes = it) }

                SectionLabel(T("Boletos", "Tickets"), Icons.Filled.AttachFile)
                p.files.forEach { f ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { PlanFiles.open(ctx, f) }, Modifier.weight(1f)) {
                            Icon(if (PlanFiles.isPDF(f)) Icons.Filled.PictureAsPdf else Icons.Filled.Image, null); Spacer(Modifier.width(6.dp))
                            Text(if (PlanFiles.isPDF(f)) T("Boleto (PDF)", "Ticket (PDF)") else T("Boleto (foto)", "Ticket (photo)"), Modifier.weight(1f))
                        }
                        IconButton(onClick = { p = p.copy(files = p.files - f) }) { Icon(Icons.Filled.Delete, T("Quitar", "Remove")) }
                    }
                }
                OutlinedButton(onClick = { PickerGuard.active = true; runCatching { pick.launch(arrayOf("application/pdf", "image/*")) } }, Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.NoteAdd, null); Spacer(Modifier.width(6.dp)); Text(T("Añadir boleto (PDF o imagen)", "Add ticket (PDF or image)"))
                }
                if (failed) Text(T("No se pudo leer ese archivo.", "Couldn't read that file."), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                Text(T("Guarda aquí tus boletos de avión, tren o bus, o la reserva del hotel, para tenerlos a mano sin conexión. Los boletos se quedan en este dispositivo.",
                    "Save your plane, train or bus tickets, or the hotel booking, here to have them at hand offline. Tickets stay on this device."),
                    style = MaterialTheme.typography.bodySmall)

                if (p.kind == PlanKind.FLIGHT) {
                    WalletPassEditor(FlightLeg(walletPass = p.walletPass)) { p = p.copy(walletPass = it.walletPass) }
                }

                if (!isNew) TextButton(onClick = { confirmDelete = true }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Icon(Icons.Filled.Delete, null); Spacer(Modifier.width(6.dp)); Text(T("Borrar del itinerario", "Delete from itinerary"))
                }
            }
        }
    }

    if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false },
        title = { Text(T("¿Borrar del itinerario?", "Delete from itinerary?")) },
        text = { Text(T("También se borran los boletos guardados en esta entrada.", "The tickets saved in this entry are deleted too.")) },
        confirmButton = { TextButton(onClick = {
            PlanFiles.deleteAll(ctx, p); PlanFiles.deleteAll(ctx, initial)
            store.updateTrip(store.trip.copy(plan = store.trip.plan.filter { it.id != p.id }))
            confirmDelete = false; onClose()
        }) { Text(T("Borrar", "Delete")) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(T("Cancelar", "Cancel")) } })
}
