package rd.ajasociados.travelserd

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.text.DateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.TimeZone

// Compartir documentos, vuelos y estadía con las mismas opciones de Facturación RD:
// WhatsApp, correo (con el PDF adjunto), otras opciones e imprimir.

/** Lo que se comparte: un texto y, si hay, un PDF. Por WhatsApp va el PDF (documentos) o solo el texto (viaje). */
data class SharePayload(val subject: String, val text: String, val pdf: File?, val whatsappSendsPDF: Boolean = false)

/** Qué partes del viaje se comparten. */
data class TripParts(val arrival: Boolean = true, val departure: Boolean = true, val stay: Boolean = true, val booking: Boolean = false)

object Sharing {
    private const val W = 612; private const val H = 792   // carta, en puntos

    private fun folder(ctx: Context) = File(ctx.cacheDir, "share").apply { mkdirs() }
    private fun out(ctx: Context, name: String) = File(folder(ctx), name.replace(Regex("[/\\\\:?*\"<>|]"), "-") + ".pdf")
    private fun uri(ctx: Context, f: File): Uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)

    // ---------- PDF ----------

    /** Une las fotos y los PDF de un documento en un solo PDF. */
    fun documentPDF(ctx: Context, d: TravelDocument, store: DocStore): File? = runCatching {
        val pdf = PdfDocument()
        var n = 0
        fun addPage(bmp: Bitmap) {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(W, H, ++n).create())
            val m = 24f; val s = minOf((W - 2 * m) / bmp.width, (H - 2 * m) / bmp.height)
            val w = bmp.width * s; val h = bmp.height * s
            page.canvas.drawBitmap(bmp, null, RectF((W - w) / 2, (H - h) / 2, (W + w) / 2, (H + h) / 2), Paint(Paint.FILTER_BITMAP_FLAG))
            pdf.finishPage(page)
        }
        for (name in d.files) {
            val f = store.file(name)
            if (name.endsWith("pdf")) {
                PdfRenderer(ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)).use { r ->
                    for (i in 0 until r.pageCount) r.openPage(i).use { p ->
                        val b = Bitmap.createBitmap(p.width * 2, p.height * 2, Bitmap.Config.ARGB_8888)
                        b.eraseColor(Color.WHITE); p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                        addPage(b); b.recycle()
                    }
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(f.path, bounds)
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2400) sample *= 2
                BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })?.let { addPage(it); it.recycle() }
            }
        }
        if (n == 0) { pdf.close(); return null }
        val file = out(ctx, d.displayTitle)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        file
    }.getOrNull()

    /** PDF de texto (itinerario): título y texto en páginas tamaño carta. */
    fun textPDF(ctx: Context, title: String, body: String, name: String): File? = runCatching {
        val pdf = PdfDocument()
        val m = 54; val width = W - 2 * m
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 20f; typeface = Typeface.DEFAULT_BOLD; color = Color.rgb(25, 25, 25) }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 13f; color = Color.rgb(25, 25, 25) }
        val titleLayout = StaticLayout.Builder.obtain(title, 0, title.length, titlePaint, width).build()
        val layout = StaticLayout.Builder.obtain(body, 0, body.length, bodyPaint, width).setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(2f, 1f).build()
        var line = 0; var n = 0
        while (line < layout.lineCount || n == 0) {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(W, H, ++n).create())
            val c = page.canvas
            var top = m.toFloat()
            if (n == 1) { c.save(); c.translate(m.toFloat(), top); titleLayout.draw(c); c.restore(); top += titleLayout.height + 18 }
            val startY = layout.getLineTop(line)
            var last = line
            while (last < layout.lineCount && layout.getLineBottom(last) - startY <= H - m - top) last++
            if (last == line && line < layout.lineCount) last = line + 1
            if (line < layout.lineCount) {
                c.save(); c.translate(m.toFloat(), top - startY)
                c.clipRect(0f, startY.toFloat(), width.toFloat(), layout.getLineBottom(last - 1).toFloat())
                layout.draw(c); c.restore()
            }
            pdf.finishPage(page)
            line = last
        }
        val file = out(ctx, name)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        file
    }.getOrNull()

    // ---------- Textos ----------

    /** Fechas sin hora (vencimiento): se guardan como medianoche UTC. */
    private fun dayUTC(ms: Long) = DateFormat.getDateInstance(DateFormat.LONG, Lang.locale).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(ms))
    private fun dayLocal(ms: Long) = DateFormat.getDateInstance(DateFormat.LONG, Lang.locale).format(Date(ms))

    fun documentText(d: TravelDocument) = buildList {
        add(d.displayTitle)
        if (d.displayTitle != d.kind.title) add(d.kind.title)
        if (d.number.isNotBlank()) add(T("Número", "Number") + ": " + d.number)
        d.expiry?.let { add(T("Vence", "Expires") + ": " + dayUTC(it)) }
    }.joinToString("\n")

    fun documentPayload(ctx: Context, d: TravelDocument, store: DocStore) =
        SharePayload(d.displayTitle, documentText(d), documentPDF(ctx, d, store), whatsappSendsPDF = true)

    fun hasStay(t: Trip) = t.hotel.isNotBlank() || t.hotelAddress.isNotBlank()

    fun tripText(t: Trip, parts: TripParts, destName: String, airportName: (String) -> String): String {
        fun leg(l: FlightLeg, arrival: Boolean) = buildList {
            add(if (arrival) "🛬 " + TF("Llegada a {0}", "Arrival in {0}", destName) else "🛫 " + T("Regreso", "Return"))
            add(formatLegDate(l.date))
            val flight = listOf(l.airline, l.flight).filter { it.isNotBlank() }.joinToString(" ")
            if (flight.isNotBlank()) add(T("Vuelo", "Flight") + ": " + flight)
            val route = (if (arrival) listOf(l.city, l.airport) else listOf(l.airport, l.city)).filter { it.isNotBlank() }
            if (route.size > 1) add(T("Ruta", "Route") + ": " + route.joinToString(" → "))
            if (l.airport.isNotBlank()) {
                val name = airportName(l.airport)
                add(T("Aeropuerto", "Airport") + ": " + if (name.isBlank() || name == l.airport) l.airport else "$name (${l.airport})")
            }
            if (parts.booking && l.booking.isNotBlank()) add(T("Reserva", "Booking") + ": " + l.booking)
        }.joinToString("\n")

        val blocks = mutableListOf<String>()
        if (parts.arrival && t.arrival.isSet) blocks += leg(t.arrival, true)
        if (parts.stay && hasStay(t)) blocks += buildList {
            add("🏨 " + T("Estadía", "Stay"))
            if (t.hotel.isNotBlank()) add(t.hotel)
            if (t.hotelAddress.isNotBlank()) add(t.hotelAddress)
            if (t.arrival.isSet && t.departure.isSet) {
                val z = ZoneId.systemDefault()
                val nights = ChronoUnit.DAYS.between(Instant.ofEpochMilli(t.arrival.date).atZone(z).toLocalDate(), Instant.ofEpochMilli(t.departure.date).atZone(z).toLocalDate())
                add(TF("Del {0} al {1}", "From {0} to {1}", dayLocal(t.arrival.date), dayLocal(t.departure.date)) +
                    if (nights > 0) " · " + TF("{0} noches", "{0} nights", nights) else "")
            }
            val q = listOf(t.hotel, t.hotelAddress).filter { it.isNotBlank() }.joinToString(", ")
            add(T("Mapa", "Map") + ": https://maps.google.com/?q=" + URLEncoder.encode(q, "UTF-8"))
        }.joinToString("\n")
        if (parts.stay) stopsText(t)?.let { blocks += it }
        if (parts.departure && t.departure.isSet) blocks += leg(t.departure, false)
        return blocks.joinToString("\n\n")
    }

    fun tripPayload(ctx: Context, t: Trip, parts: TripParts, destName: String, airportName: (String) -> String): SharePayload {
        val title = TF("Mi viaje a {0}", "My trip to {0}", destName)
        val body = tripText(t, parts, destName, airportName)
        return SharePayload(title, "✈️ $title\n\n$body", textPDF(ctx, title, body, title))
    }

    // ---------- Acciones ----------

    private fun start(ctx: Context, i: Intent): Boolean {
        PickerGuard.active = true   // al volver, Documentos sigue abierto
        return runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    }

    private fun send(ctx: Context, p: SharePayload, withPdf: Boolean = true) = Intent(Intent.ACTION_SEND).apply {
        val f = p.pdf.takeIf { withPdf }
        type = if (f != null) "application/pdf" else "text/plain"
        if (f != null) { putExtra(Intent.EXTRA_STREAM, uri(ctx, f)); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        putExtra(Intent.EXTRA_SUBJECT, p.subject)
        putExtra(Intent.EXTRA_TEXT, p.text)
    }

    fun whatsApp(ctx: Context, p: SharePayload) {
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            if (start(ctx, send(ctx, p, withPdf = p.whatsappSendsPDF).setPackage(pkg))) return
        }
        more(ctx, p)
    }

    fun email(ctx: Context, p: SharePayload) {
        val i = send(ctx, p).apply { selector = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")) }
        if (!start(ctx, Intent.createChooser(i, T("Enviar por correo", "Send by email")))) more(ctx, p)
    }

    fun more(ctx: Context, p: SharePayload) { start(ctx, Intent.createChooser(send(ctx, p), T("Compartir", "Share"))) }

    fun print(ctx: Context, p: SharePayload) {
        val f = p.pdf ?: return
        val pm = ctx.getSystemService(Context.PRINT_SERVICE) as PrintManager
        PickerGuard.active = true
        pm.print(p.subject, object : PrintDocumentAdapter() {
            override fun onLayout(old: PrintAttributes?, new: PrintAttributes?, cancel: CancellationSignal?, cb: LayoutResultCallback, extras: Bundle?) {
                if (cancel?.isCanceled == true) { cb.onLayoutCancelled(); return }
                cb.onLayoutFinished(PrintDocumentInfo.Builder(f.name).setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build(), true)
            }
            override fun onWrite(pages: Array<out PageRange>?, dest: ParcelFileDescriptor, cancel: CancellationSignal?, cb: WriteResultCallback) {
                runCatching { f.inputStream().use { i -> FileOutputStream(dest.fileDescriptor).use { o -> i.copyTo(o) } } }
                    .onSuccess { cb.onWriteFinished(arrayOf(PageRange.ALL_PAGES)) }
                    .onFailure { cb.onWriteFailed(it.message) }
            }
        }, PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.NA_LETTER).build())
    }
}

/** Las cuatro opciones en fila: WhatsApp, Correo, Más e Imprimir. `payload` se arma al tocar una opción. */
@Composable
fun ShareRow(enabled: Boolean = true, payload: () -> SharePayload?) {
    val ctx = LocalContext.current
    fun go(action: (Context, SharePayload) -> Unit) { payload()?.let { action(ctx, it) } }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        TextButton(enabled = enabled, onClick = { go(Sharing::whatsApp) }) { Icon(Icons.AutoMirrored.Filled.Send, null); Spacer(Modifier.width(4.dp)); Text("WhatsApp") }
        TextButton(enabled = enabled, onClick = { go(Sharing::email) }) { Icon(Icons.Filled.Email, null); Spacer(Modifier.width(4.dp)); Text(T("Correo", "Email")) }
        TextButton(enabled = enabled, onClick = { go(Sharing::more) }) { Icon(Icons.Filled.Share, null); Spacer(Modifier.width(4.dp)); Text(T("Más", "More")) }
        IconButton(enabled = enabled, onClick = { go(Sharing::print) }) { Icon(Icons.Filled.Print, T("Imprimir", "Print")) }
    }
}

/** Botón con menú de las cuatro opciones (para filas de listas). */
@Composable
fun ShareMenuButton(payload: () -> SharePayload?) {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Filled.Share, T("Compartir", "Share")) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            listOf<Triple<String, androidx.compose.ui.graphics.vector.ImageVector, (Context, SharePayload) -> Unit>>(
                Triple("WhatsApp", Icons.AutoMirrored.Filled.Send, Sharing::whatsApp),
                Triple(T("Correo (PDF adjunto)", "Email (PDF attached)"), Icons.Filled.Email, Sharing::email),
                Triple(T("Otras opciones", "More options"), Icons.Filled.Share, Sharing::more),
                Triple(T("Imprimir", "Print"), Icons.Filled.Print, Sharing::print),
            ).forEach { (label, icon, action) ->
                DropdownMenuItem(text = { Text(label) }, leadingIcon = { Icon(icon, null) },
                    onClick = { open = false; payload()?.let { action(ctx, it) } })
            }
        }
    }
}

/** Elegir qué partes del viaje compartir y por dónde. */
@Composable
fun TripShareDialog(trip: Trip, destName: String, airportName: (String) -> String, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var parts by remember { mutableStateOf(TripParts()) }
    val text = Sharing.tripText(trip, parts, destName, airportName)
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(T("Compartir mi viaje", "Share my trip"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = onClose) { Icon(Icons.Filled.Close, T("Cerrar", "Close")) }
                }
                Text(T("Qué compartir", "What to share"), style = MaterialTheme.typography.titleSmall)
                @Composable fun check(label: String, on: Boolean, set: (Boolean) -> Unit) =
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(on, set); Text(label) }
                if (trip.arrival.isSet) check(T("Vuelo de llegada", "Arrival flight"), parts.arrival) { parts = parts.copy(arrival = it) }
                if (Sharing.hasStay(trip)) check(T("Estadía (hotel y dirección)", "Stay (hotel and address)"), parts.stay) { parts = parts.copy(stay = it) }
                if (trip.departure.isSet) check(T("Vuelo de regreso", "Return flight"), parts.departure) { parts = parts.copy(departure = it) }
                if ((trip.arrival.booking + trip.departure.booking).isNotBlank())
                    check(T("Incluir el código de reserva", "Include the booking code"), parts.booking) { parts = parts.copy(booking = it) }
                Text(T("Vista previa", "Preview"), style = MaterialTheme.typography.titleSmall)
                Card(Modifier.fillMaxWidth()) {
                    Text(text.ifBlank { T("Elige al menos una parte del viaje.", "Pick at least one part of the trip.") }, Modifier.padding(12.dp))
                }
                Text(T("Por WhatsApp se envía como texto. Por correo, otras opciones o al imprimir también va en PDF.",
                    "WhatsApp gets it as text. Email, more options and printing also include a PDF."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ShareRow(enabled = text.isNotBlank()) { Sharing.tripPayload(ctx, trip, parts, destName, airportName) }
            }
        }
    }
}
