package rd.ajasociados.travelserd

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.UUID

// Historial de vuelos y pase de abordar de la aerolínea (.pkpass) para Wallet.

/** Un vuelo guardado en el historial. */
data class FlightRecord(val id: String = UUID.randomUUID().toString(), val arrival: Boolean, val leg: FlightLeg, val place: String)

const val HISTORY_LIMIT = 20

object WalletPasses {
    private const val TYPE = "application/vnd.apple.pkpass"
    private fun folder(ctx: Context) = File(ctx.filesDir, "passes").apply { mkdirs() }
    fun file(ctx: Context, name: String): File? = name.takeIf { it.isNotBlank() }?.let { File(folder(ctx), it) }?.takeIf { it.exists() }
    fun delete(ctx: Context, name: String) { file(ctx, name)?.delete() }

    /** Copia el pase elegido a la carpeta de la app y devuelve su nombre. */
    fun import(ctx: Context, uri: Uri): String? = runCatching {
        val name = "${UUID.randomUUID()}.pkpass"
        ctx.contentResolver.openInputStream(uri)!!.use { i -> File(folder(ctx), name).outputStream().use { i.copyTo(it) } }
        name
    }.getOrNull()

    /** Abre el pase con Google Wallet u otra app de pases. Devuelve false si no hay ninguna. */
    fun open(ctx: Context, name: String): Boolean {
        val f = file(ctx, name) ?: return false
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, TYPE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        PickerGuard.active = true
        return runCatching { ctx.startActivity(Intent.createChooser(i, T("Abrir pase de abordar", "Open boarding pass")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    }
}

/** Botón para abrir el pase de la aerolínea en Google Wallet u otra app de pases. */
@Composable
fun WalletPassButton(name: String) {
    val ctx = LocalContext.current
    var missing by remember { mutableStateOf(false) }
    if (WalletPasses.file(ctx, name) == null) return
    OutlinedButton(onClick = { missing = !WalletPasses.open(ctx, name) }, Modifier.fillMaxWidth()) {
        Icon(Icons.Filled.Wallet, null); Spacer(Modifier.width(6.dp)); Text(T("Abrir en Google Wallet", "Open in Google Wallet"))
    }
    if (missing) Text(T("No hay ninguna app para abrir pases. Instala Google Wallet u otra app de pases.",
        "There's no app to open passes. Install Google Wallet or another pass app."),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}

/** Parte del editor de vuelo: guardar el pase de abordar (.pkpass) que da la aerolínea. */
@Composable
fun WalletPassEditor(leg: FlightLeg, onChange: (FlightLeg) -> Unit) {
    val ctx = LocalContext.current
    var failed by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) WalletPasses.import(ctx, uri)?.let { onChange(leg.copy(walletPass = it)); failed = false } ?: run { failed = true }
    }
    SectionLabel(T("Pase de abordar (Wallet)", "Boarding pass (Wallet)"), Icons.Filled.Wallet)
    if (WalletPasses.file(ctx, leg.walletPass) != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CheckCircle, null, tint = Brand.sea); Spacer(Modifier.width(6.dp))
            Text(T("Pase de abordar guardado", "Boarding pass saved"), Modifier.weight(1f))
            TextButton(onClick = { WalletPasses.delete(ctx, leg.walletPass); onChange(leg.copy(walletPass = "")) },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) { Text(T("Quitar el pase", "Remove the pass")) }
        }
        WalletPassButton(leg.walletPass)
    } else {
        OutlinedButton(onClick = { runCatching { pick.launch(arrayOf("application/vnd.apple.pkpass", "application/octet-stream", "*/*")) } }, Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Wallet, null); Spacer(Modifier.width(6.dp)); Text(T("Añadir pase de abordar (.pkpass)", "Add boarding pass (.pkpass)"))
        }
    }
    if (failed) Text(T("No se pudo leer ese archivo.", "Couldn't read that file."), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    Text(T("Guarda el archivo .pkpass que te da la aerolínea (por correo o en su web) para abrirlo en Google Wallet u otra app de pases cuando quieras.",
        "Save the .pkpass file your airline gives you (by email or on its website) to open it in Google Wallet or another pass app whenever you want."),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Historial de los últimos vuelos. */
@Composable
fun FlightHistoryCard(store: AppStore) {
    if (store.flightHistory.isEmpty()) return
    var confirmClear by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(TF("Historial de vuelos (últimos {0})", "Flight history (last {0})", HISTORY_LIMIT), Icons.Filled.History)
        Card {
            store.flightHistory.forEachIndexed { i, r ->
                if (i > 0) HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (r.arrival) Icons.Filled.FlightLand else Icons.Filled.FlightTakeoff, null, tint = if (r.arrival) Brand.sea else Brand.sun)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        val l = r.leg
                        Text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Lang.locale).format(Date(l.date)), fontWeight = FontWeight.SemiBold)
                        val flight = listOf(l.airline, l.flight).filter { it.isNotBlank() }.joinToString(" ")
                        val route = (if (r.arrival) listOf(l.city, l.airport) else listOf(l.airport, l.city)).filter { it.isNotBlank() }.joinToString(" → ")
                        Text(listOf(flight, route).filter { it.isNotBlank() }.joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text((if (r.arrival) T("Llegada a ", "Arrival in ") else T("Regreso desde ", "Return from ")) + r.place,
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { store.deleteHistory(r) }) { Icon(Icons.Filled.Delete, T("Borrar del historial", "Delete from history")) }
                }
            }
            HorizontalDivider()
            TextButton(onClick = { confirmClear = true }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) {
                Icon(Icons.Filled.DeleteSweep, null); Spacer(Modifier.width(6.dp)); Text(T("Borrar el historial", "Clear history"))
            }
        }
        Text(T("Tus vuelos quedan aquí aunque los quites del viaje.", "Your flights stay here even if you remove them from the trip."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (confirmClear) AlertDialog(onDismissRequest = { confirmClear = false },
        title = { Text(T("¿Borrar todo el historial de vuelos?", "Clear the whole flight history?")) },
        confirmButton = { TextButton(onClick = { store.clearHistory(); confirmClear = false }) { Text(T("Borrar el historial", "Clear history")) } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(T("Cancelar", "Cancel")) } })
}
