@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package rd.ajasociados.travelserd

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.launch

private fun day(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()
private fun daysBetween(a: Long, b: Long) = ChronoUnit.DAYS.between(day(a), day(b)).toInt()

fun formatLegDate(ms: Long): String =
    Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern(if (Lang.isSpanish) "EEEE d 'de' MMMM, h:mm a" else if (Lang.code == "en") "EEEE, MMMM d, h:mm a" else "EEEE d MMMM, HH:mm", Lang.locale))
        .replaceFirstChar { it.uppercase() }

/** Tarjeta "Mi viaje": cuenta regresiva, llegada y regreso. */
@Composable
fun TripCard(store: AppStore) {
    var editing by remember { mutableStateOf<Boolean?>(null) }   // true = llegada, false = regreso
    var sharing by remember { mutableStateOf(false) }
    var deletingLeg by remember { mutableStateOf<Boolean?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val trip = store.trip
    Card {
        TripStatus.make(trip, T("RD", "the DR"))?.let {
            TripStatusView(it)
            HorizontalDivider()
        }
        LegRow(true, trip.arrival, trip.hotel, tour = trip.isTour && trip.stops.isNotEmpty()) { editing = true }
        if (Sharing.hasStay(trip)) DirectionsButton(listOf(trip.hotel, trip.hotelAddress).filter { it.isNotBlank() }.joinToString(", "))
        if (trip.arrival.isSet) Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { WalletPassButton(trip.arrival.walletPass) }
            TextButton(onClick = { deletingLeg = true }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) {
                Icon(Icons.Filled.Delete, null); Spacer(Modifier.width(4.dp)); Text(T("Borrar vuelo", "Delete flight"))
            }
        }
        HorizontalDivider()
        LegRow(false, trip.departure, "") { editing = false }
        if (trip.departure.isSet) Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { WalletPassButton(trip.departure.walletPass) }
            TextButton(onClick = { deletingLeg = false }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) {
                Icon(Icons.Filled.Delete, null); Spacer(Modifier.width(4.dp)); Text(T("Borrar vuelo", "Delete flight"))
            }
        }
        if (trip.arrival.isSet || trip.departure.isSet || Sharing.hasStay(trip)) {
            HorizontalDivider()
            TextButton(onClick = { sharing = true }) {
                Icon(Icons.Filled.Share, null); Spacer(Modifier.width(6.dp)); Text(T("Compartir vuelos y estadía", "Share flights and stay"))
            }
            Row {
                if (Sharing.hasStay(trip)) TextButton(onClick = { store.clearStay() }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) {
                    Icon(Icons.Filled.Hotel, null); Spacer(Modifier.width(4.dp)); Text(T("Borrar la estadía", "Delete the stay"))
                }
                TextButton(onClick = { confirmClear = true }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) {
                    Icon(Icons.Filled.DeleteSweep, null); Spacer(Modifier.width(4.dp)); Text(T("Borrar todo el viaje", "Delete the whole trip"))
                }
            }
        }
    }
    deletingLeg?.let { arr ->
        AlertDialog(onDismissRequest = { deletingLeg = null },
            title = { Text(T("¿Borrar este vuelo?", "Delete this flight?")) },
            text = { Text(T("Seguirá en tu historial de vuelos.", "It stays in your flight history.")) },
            confirmButton = { TextButton(onClick = { store.removeLeg(arr); deletingLeg = null }) { Text(T("Borrar", "Delete")) } },
            dismissButton = { TextButton(onClick = { deletingLeg = null }) { Text(T("Cancelar", "Cancel")) } })
    }
    if (confirmClear) AlertDialog(onDismissRequest = { confirmClear = false },
        title = { Text(T("¿Borrar todo el viaje?", "Delete the whole trip?")) },
        text = { Text(T("Se borran los vuelos, la estadía, el itinerario, los boletos y los pases de abordar guardados. Los vuelos siguen en tu historial.",
            "Flights, stay, itinerary, tickets and saved boarding passes are deleted. The flights stay in your history.")) },
        confirmButton = { TextButton(onClick = { store.clearTrip(); confirmClear = false }) { Text(T("Borrar todo el viaje", "Delete the whole trip")) } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(T("Cancelar", "Cancel")) } })
    editing?.let { LegEditor(store, it) { editing = null } }
    if (sharing) TripShareDialog(trip, T("República Dominicana", "the Dominican Republic"),
        { code -> Airports.all.firstOrNull { it.code == code }?.name ?: code }) { sharing = false }
}

@Composable
private fun LegRow(arrival: Boolean, leg: FlightLeg, hotel: String, tour: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
        Icon(if (arrival) Icons.Filled.FlightLand else Icons.Filled.FlightTakeoff, null, tint = if (arrival) Brand.sea else Brand.sun,
            modifier = Modifier.padding(top = 2.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(if (arrival) (if (tour) T("Vuelo de ida", "Outbound flight") else T("Llegada a RD", "Arrival in the DR")) else T("Regreso", "Return"), style = MaterialTheme.typography.titleMedium)
            if (leg.isSet) {
                val ap = Airports.find(leg.airport)
                Text(formatLegDate(leg.date), fontWeight = FontWeight.SemiBold)
                val flight = listOf(leg.airline, leg.flight).filter { it.isNotBlank() }.joinToString(" ")
                val route = (if (arrival) listOf(leg.city, ap.code) else listOf(ap.code, leg.city)).filter { it.isNotBlank() }.joinToString(" → ")
                Text(listOf(flight, route).filter { it.isNotBlank() }.joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (leg.booking.isNotBlank()) Text(T("Reserva ", "Booking ") + leg.booking, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(ap.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (arrival && hotel.isNotBlank()) Text("🛏️ $hotel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text(if (arrival) T("Añade tu vuelo de llegada", "Add your arrival flight") else T("Añade tu vuelo de regreso", "Add your return flight"),
                    color = MaterialTheme.colorScheme.onSurface)
            }
        }
        Icon(if (leg.isSet) Icons.Filled.Edit else Icons.Filled.AddCircle, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun LegEditor(store: AppStore, arrival: Boolean, onClose: () -> Unit) {
    val trip = store.trip
    val initial = remember {
        val l = if (arrival) trip.arrival else trip.departure
        // El regreso sale por defecto del mismo aeropuerto, una semana después de la llegada.
        if (!l.isSet && !arrival && trip.arrival.isSet)
            l.copy(airport = trip.arrival.airport, city = trip.arrival.city, airline = trip.arrival.airline, date = trip.arrival.date + 7 * 86_400_000L)
        else l
    }
    var leg by remember { mutableStateOf(initial) }
    var hotel by remember { mutableStateOf(trip.hotel) }
    var address by remember { mutableStateOf(trip.hotelAddress) }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    var airportMenu by remember { mutableStateOf(false) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var searching by remember { mutableStateOf(false) }
    var found by remember { mutableStateOf<List<FoundFlight>>(emptyList()) }
    var searchMessage by remember { mutableStateOf<String?>(null) }
    var searchOK by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    fun choose(f: FoundFlight) {
        leg = FlightLookup.apply(f, leg, arrival); found = emptyList(); searchOK = true
        searchMessage = T("Vuelo encontrado: ", "Flight found: ") + f.summary
    }
    fun search() {
        searching = true; searchMessage = null; found = emptyList()
        scope.launch {
            try {
                val list = FlightLookup.best(FlightLookup.search(ctx, leg.flight, leg.date), arrival)
                if (list.size == 1) choose(list[0]) else { found = list; searchOK = true; searchMessage = T("Elige tu vuelo:", "Choose your flight:") }
            } catch (e: FlightLookup.LookupException) { searchOK = false; searchMessage = e.failure.message }
            searching = false
        }
    }
    val zone = ZoneId.systemDefault()
    val dt = Instant.ofEpochMilli(leg.date).atZone(zone)

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().padding(12.dp), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onClose) { Text(T("Cancelar", "Cancel")) }
                    Text(if (arrival) T("Llegada", "Arrival") else T("Regreso", "Return"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    Button(onClick = {
                        val l = leg.copy(isSet = true, booking = leg.booking.trim().uppercase())
                        store.updateTrip(if (arrival) trip.copy(arrival = l, hotel = hotel, hotelAddress = address) else trip.copy(departure = l))
                        onClose()
                    }) { Text(T("Guardar", "Save")) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickDate = true }, Modifier.weight(1.4f)) {
                        Icon(Icons.Filled.CalendarMonth, null); Spacer(Modifier.width(6.dp))
                        Text(dt.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale(Lang.code))))
                    }
                    OutlinedButton(onClick = { pickTime = true }, Modifier.weight(1f)) {
                        Icon(Icons.Filled.Schedule, null); Spacer(Modifier.width(6.dp))
                        Text(dt.format(DateTimeFormatter.ofPattern("h:mm a", Locale(Lang.code))))
                    }
                }
                OutlinedTextField(leg.airline, { leg = leg.copy(airline = it) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(T("Aerolínea (ej. JetBlue)", "Airline (e.g. JetBlue)")) })
                OutlinedTextField(leg.flight, { leg = leg.copy(flight = it) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(T("Número de vuelo (ej. B6 509)", "Flight number (e.g. B6 509)")) })
                OutlinedTextField(leg.city, { leg = leg.copy(city = it) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(if (arrival) T("Desde (ciudad de origen)", "From (departure city)") else T("Hacia (ciudad de destino)", "To (destination city)")) })
                Box {
                    val ap = Airports.find(leg.airport)
                    OutlinedButton(onClick = { airportMenu = true }, Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.LocalAirport, null); Spacer(Modifier.width(6.dp))
                        Text("${ap.code} · ${ap.city}", Modifier.weight(1f)); Icon(Icons.Filled.ArrowDropDown, null)
                    }
                    DropdownMenu(airportMenu, { airportMenu = false }) {
                        Airports.all.forEach { a ->
                            DropdownMenuItem(text = { Column { Text("${a.code} · ${a.city}"); Text(a.name, style = MaterialTheme.typography.bodySmall) } },
                                onClick = { leg = leg.copy(airport = a.code); airportMenu = false })
                        }
                    }
                }
                SectionLabel(T("Búsqueda en línea", "Online search"), Icons.Filled.Search)
                Button(onClick = { search() }, Modifier.fillMaxWidth(), enabled = leg.flight.isNotBlank() && !searching) {
                    if (searching) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Icon(Icons.Filled.Search, null)
                    Spacer(Modifier.width(8.dp)); Text(T("Buscar vuelo en línea", "Search flight online"))
                }
                found.forEach { f ->
                    OutlinedCard(onClick = { choose(f) }, Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(f.summary, fontWeight = FontWeight.SemiBold)
                            Text(listOf(f.airline, "${f.fromCity} → ${f.toCity}").filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                searchMessage?.let { Text(it, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium) }
                Text(T("Escribe el número de vuelo (ej. B6 509) y la fecha: la hora, la aerolínea, la ciudad y el aeropuerto se completan solos.",
                    "Type the flight number (e.g. B6 509) and the date: time, airline, city and airport fill in by themselves."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                SectionLabel(T("Mi reserva", "My booking"), Icons.Filled.ConfirmationNumber)
                OutlinedTextField(leg.booking, { leg = leg.copy(booking = it) }, Modifier.fillMaxWidth(), singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters),
                    label = { Text(T("Código de reserva (localizador)", "Booking code (record locator)")) })
                OutlinedButton(onClick = {
                    ManageBooking.copy(ctx, leg.booking); copied = leg.booking.isNotBlank(); store.openWeb(ManageBooking.url(leg.airline))
                }, Modifier.fillMaxWidth(), enabled = leg.airline.isNotBlank()) {
                    Icon(Icons.Filled.OpenInBrowser, null); Spacer(Modifier.width(6.dp)); Text(T("Gestionar mi reserva en la aerolínea", "Manage my booking with the airline"))
                }
                Text(if (copied) T("Código copiado: pégalo en la página de la aerolínea.", "Code copied: paste it on the airline's page.")
                    else T("Abre la página de tu aerolínea para ver tu reserva o hacer el check-in con tu código y apellido.",
                        "Opens your airline's page to see your booking or check in with your code and last name."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                WalletPassEditor(leg) { leg = it }

                if (arrival) {
                    SectionLabel(T("Alojamiento en RD", "Accommodation in the DR"), Icons.Filled.Hotel)
                    OutlinedTextField(hotel, { hotel = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(T("Hotel o alojamiento", "Hotel or accommodation")) })
                    OutlinedTextField(address, { address = it }, Modifier.fillMaxWidth(), label = { Text(T("Dirección", "Address")) })
                    if ((hotel + address).isNotBlank()) TextButton(onClick = { hotel = ""; address = "" },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) { Text(T("Quitar el alojamiento", "Remove the accommodation")) }
                } else {
                    Text(T("Llega al aeropuerto al menos 3 horas antes de un vuelo internacional.", "Arrive at the airport at least 3 hours before an international flight."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if ((if (arrival) trip.arrival else trip.departure).isSet) {
                    TextButton(onClick = {
                        store.removeLeg(arrival); onClose()
                    }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) {
                        Text(T("Quitar este vuelo", "Remove this flight"))
                    }
                }
            }
        }
    }

    if (pickDate) {
        // El selector de fecha trabaja en UTC: se convierte para no perder un día.
        val state = rememberDatePickerState(initialSelectedDateMillis = dt.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(onDismissRequest = { pickDate = false },
            confirmButton = { TextButton(onClick = {
                state.selectedDateMillis?.let { ms ->
                    val d = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                    leg = leg.copy(date = dt.with(d).toInstant().toEpochMilli())
                }
                pickDate = false
            }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text(T("Cancelar", "Cancel")) } }) { DatePicker(state) }
    }
    if (pickTime) {
        val state = rememberTimePickerState(dt.hour, dt.minute)
        AlertDialog(onDismissRequest = { pickTime = false },
            confirmButton = { TextButton(onClick = {
                leg = leg.copy(date = dt.withHour(state.hour).withMinute(state.minute).toInstant().toEpochMilli()); pickTime = false
            }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text(T("Cancelar", "Cancel")) } },
            text = { TimePicker(state) })
    }
}
