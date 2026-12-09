@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package rd.ajasociados.travelserd

import android.annotation.SuppressLint
import android.graphics.BitmapFactory
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.text.DateFormat
import java.util.Date

const val ETICKET_PORTAL = "https://eticket.migracion.gob.do/"

@Composable
fun ETicketScreen(store: AppStore) {
    var portal by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ETicket?>(null) }
    var showing by remember { mutableStateOf<ETicket?>(null) }
    var deletingTicket by remember { mutableStateOf<ETicket?>(null) }
    LaunchedEffect(Unit) { store.rememberFlights() }

    var page by rememberSaveable { mutableIntStateOf(0) }   // 0 = Mi viaje, 1 = Itinerario

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { ScreenTitle(T("Mi viaje", "My trip")) }
        item {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(selected = page == 0, onClick = { page = 0 }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text(T("Mi viaje", "My trip")) }
                SegmentedButton(selected = page == 1, onClick = { page = 1 }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text(T("Itinerario", "Itinerary")) }
            }
        }
        if (page == 1) {
            item { ItineraryPage(store) }
        } else {
        item { TripCard(store) }
        item { FlightHistoryCard(store) }
        item { SectionLabel("E-Ticket", Icons.Filled.QrCode2) }
        item {
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Flight, null, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(8.dp))
                    Text(T("¿Qué es el E-Ticket?", "What is the E-Ticket?"), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                }
                Text(T("Es el formulario electrónico obligatorio de Migración, Aduanas y Salud Pública para entrar y salir de República Dominicana por avión. Es GRATIS: no pagues en sitios que lo cobran.",
                    "It is the mandatory electronic form of Immigration, Customs and Public Health to enter and leave the Dominican Republic by air. It is FREE: don't pay on websites that charge for it."))
                Button(onClick = { portal = true }, Modifier.fillMaxWidth().height(50.dp)) {
                    Icon(Icons.Filled.EditNote, null); Spacer(Modifier.width(8.dp)); Text(T("Crear mi E-Ticket", "Create my E-Ticket"))
                }
                Text(T("Se abre el portal oficial (eticket.migracion.gob.do) dentro de la app. Al terminar, guarda una captura del código QR y añádela abajo para tenerla sin conexión.",
                    "The official portal (eticket.migracion.gob.do) opens inside the app. When done, take a screenshot of the QR code and add it below to have it offline."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ETicketNotice()
            }
        }
        item { SectionLabel(T("Ten a mano", "Have at hand")) }
        item {
            Card {
                listOf(
                    Icons.Filled.Badge to T("Pasaporte de cada viajero", "Passport of each traveler"),
                    Icons.Filled.Flight to T("Aerolínea, número de vuelo y fecha", "Airline, flight number and date"),
                    Icons.Filled.Hotel to T("Dirección del hotel o alojamiento en RD", "Hotel or accommodation address in the DR"),
                    Icons.Filled.Email to T("Correo electrónico para recibir el código", "Email to receive the code"),
                    Icons.Filled.FamilyRestroom to T("Datos de familiares que viajan contigo (un formulario por grupo familiar)", "Details of family traveling with you (one form per family group)"),
                ).forEach { (icon, text) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(12.dp)); Text(text)
                    }
                }
            }
        }
        item { SectionLabel(T("Mis E-Tickets", "My E-Tickets")) }
        if (store.tickets.isEmpty()) {
            item { Text(T("Aún no tienes E-Tickets guardados.", "You have no saved E-Tickets yet."), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(store.tickets.sortedByDescending { it.date }, key = { it.id }) { t ->
            Row(Modifier.fillMaxWidth().glass()
                .clickable { showing = t }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (t.arrival) Icons.Filled.FlightLand else Icons.Filled.FlightTakeoff, null, tint = if (t.arrival) Brand.sea else Brand.sun)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.travelerName.ifBlank { T("Viajero", "Traveler") }, fontWeight = FontWeight.SemiBold)
                    Text(listOf(if (t.arrival) T("Llegada", "Arrival") else T("Salida", "Departure"), t.flight,
                        DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(t.date))).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (t.qrFile != null) Icon(Icons.Filled.QrCode2, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                IconButton(onClick = { deletingTicket = t }) { Icon(Icons.Filled.Delete, T("Borrar", "Delete")) }
            }
        }
        item {
            OutlinedButton(onClick = { editing = newTicket(store) }, Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, null); Spacer(Modifier.width(8.dp)); Text(T("Guardar un E-Ticket", "Save an E-Ticket"))
            }
        }
        }
    }

    if (portal) PortalDialog { portal = false }
    deletingTicket?.let { t ->
        AlertDialog(onDismissRequest = { deletingTicket = null },
            title = { Text(T("¿Borrar este comprobante?", "Delete this entry pass?")) },
            confirmButton = { TextButton(onClick = { store.delete(t); deletingTicket = null }) { Text(T("Borrar", "Delete")) } },
            dismissButton = { TextButton(onClick = { deletingTicket = null }) { Text(T("Cancelar", "Cancel")) } })
    }
    editing?.let { t -> TicketEditor(store, t) { editing = null } }
    showing?.let { t ->
        TicketDetail(store, t, onClose = { showing = null }, onEdit = { showing = null; editing = it }, onDelete = { store.delete(it); showing = null })
    }
}

@Composable
private fun TicketDetail(store: AppStore, t: ETicket, onClose: () -> Unit, onEdit: (ETicket) -> Unit, onDelete: (ETicket) -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().padding(12.dp), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, T("Volver", "Back")) }
                    Text(if (t.arrival) T("Llegada", "Arrival") else T("Salida", "Departure"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onEdit(t) }) { Text(T("Editar", "Edit")) }
                }
                val bmp = remember(t.qrFile) { t.qrFile?.let { BitmapFactory.decodeFile(store.imageFile(it).path) } }
                if (bmp != null) {
                    Image(bmp.asImageBitmap(), "QR", Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(16.dp)).padding(12.dp))
                } else {
                    Text(T("Sin imagen del QR. Edita el E-Ticket para añadirla.", "No QR image. Edit the E-Ticket to add it."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Card {
                    Info(T("Viajero", "Traveler"), t.travelerName)
                    Info(T("Pasaporte", "Passport"), t.passport)
                    Info(T("Vuelo", "Flight"), t.flight)
                    Info(T("Fecha", "Date"), DateFormat.getDateInstance(DateFormat.LONG).format(Date(t.date)))
                    Info(T("Código", "Code"), t.code)
                }
                Text(T("Muestra el QR del portal oficial al oficial de Migración y Aduanas.", "Show the QR from the official portal to Immigration and Customs officers."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { confirm = true }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) {
                    Icon(Icons.Filled.Delete, null); Spacer(Modifier.width(6.dp)); Text(T("Borrar", "Delete"))
                }
            }
        }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text(T("¿Borrar este E-Ticket?", "Delete this E-Ticket?")) },
        confirmButton = { TextButton(onClick = { confirm = false; onDelete(t) }) { Text(T("Borrar", "Delete")) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(T("Cancelar", "Cancel")) } })
}

@Composable
private fun Info(k: String, v: String) {
    if (v.isBlank()) return
    Row { Text(k, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f)); Text(v, fontWeight = FontWeight.Bold) }
}

@Composable
private fun TicketEditor(store: AppStore, original: ETicket, onClose: () -> Unit) {
    var t by remember { mutableStateOf(original) }
    var pickDate by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) store.importImage(uri)?.let { t = t.copy(qrFile = it) }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().padding(12.dp), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onClose) { Text(T("Cancelar", "Cancel")) }
                    Text("E-Ticket", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    Button(onClick = { store.upsert(t); onClose() }) { Text(T("Guardar", "Save")) }
                }
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(t.arrival, { t = t.copy(arrival = true) }, SegmentedButtonDefaults.itemShape(0, 2)) { Text(T("Llegada", "Arrival")) }
                    SegmentedButton(!t.arrival, { t = t.copy(arrival = false) }, SegmentedButtonDefaults.itemShape(1, 2)) { Text(T("Salida", "Departure")) }
                }
                OutlinedTextField(t.travelerName, { t = t.copy(travelerName = it) }, Modifier.fillMaxWidth(), label = { Text(T("Nombre del viajero", "Traveler name")) }, singleLine = true)
                OutlinedTextField(t.passport, { t = t.copy(passport = it) }, Modifier.fillMaxWidth(), label = { Text(T("Pasaporte", "Passport")) }, singleLine = true)
                OutlinedTextField(t.flight, { t = t.copy(flight = it) }, Modifier.fillMaxWidth(), label = { Text(T("Vuelo (ej. B6 509)", "Flight (e.g. B6 509)")) }, singleLine = true)
                OutlinedButton(onClick = { pickDate = true }, Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.CalendarMonth, null); Spacer(Modifier.width(8.dp))
                    Text(T("Fecha del vuelo: ", "Flight date: ") + DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(t.date)))
                }
                OutlinedTextField(t.code, { t = t.copy(code = it) }, Modifier.fillMaxWidth(), label = { Text(T("Código del E-Ticket", "E-Ticket code")) }, singleLine = true)
                val bmp = remember(t.qrFile) { t.qrFile?.let { BitmapFactory.decodeFile(store.imageFile(it).path) } }
                bmp?.let { Image(it.asImageBitmap(), "QR", Modifier.fillMaxWidth().heightIn(max = 260.dp)) }
                OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Image, null); Spacer(Modifier.width(8.dp))
                    Text(if (t.qrFile == null) T("Elegir captura del QR", "Choose QR screenshot") else T("Cambiar imagen", "Change image"))
                }
            }
        }
    }
    if (pickDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = java.time.Instant.ofEpochMilli(t.date).atZone(java.time.ZoneId.systemDefault()).toLocalDate().atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(onDismissRequest = { pickDate = false },
            confirmButton = { TextButton(onClick = {
                // El selector devuelve medianoche UTC: se guarda ese día a mediodía, hora local.
                state.selectedDateMillis?.let { ms ->
                    val d = java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneOffset.UTC).toLocalDate()
                    t = t.copy(date = d.atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())
                }
                pickDate = false
            }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text(T("Cancelar", "Cancel")) } }) { DatePicker(state) }
    }
}

/** Portal oficial del E-Ticket dentro de la app. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PortalDialog(onClose: () -> Unit) {
    var web by remember { mutableStateOf<WebView?>(null) }
    var loading by remember { mutableStateOf(true) }
    BackHandler { if (web?.canGoBack() == true) web?.goBack() else onClose() }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.systemBarsPadding()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                    TextButton(onClick = onClose) { Text(T("Cerrar", "Close")) }
                    Text(T("E-Ticket oficial", "Official E-Ticket"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { web?.goBack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, T("Atrás", "Back")) }
                    IconButton(onClick = { web?.reload() }) { Icon(Icons.Filled.Refresh, T("Recargar", "Reload")) }
                }
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                AndroidView(factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.setSupportMultipleWindows(false)
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) { loading = false }
                        }
                        webChromeClient = WebChromeClient()
                        loadUrl(ETICKET_PORTAL)
                        web = this
                    }
                }, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

/** Nuevo E-Ticket con los datos del próximo vuelo del viaje. */
private fun newTicket(store: AppStore): ETicket {
    val a = store.trip.arrival; val d = store.trip.departure
    val useReturn = d.isSet && (!a.isSet || a.date < System.currentTimeMillis())
    val leg = if (useReturn) d else a
    if (!leg.isSet) return ETicket()
    return ETicket(arrival = !useReturn, flight = listOf(leg.airline, leg.flight).filter { it.isNotBlank() }.joinToString(" "), date = leg.date)
}
