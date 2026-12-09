package rd.ajasociados.travelserd

// "Cómo llegar": abrir una dirección en Google Maps, Waze, Uber u otra app de mapas, o copiarla y compartirla.
// Este archivo es igual en TravelsERD y Travels2World (Directions.swift en iPhone y Mac).

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.location.Geocoder
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URLEncoder
import java.util.Locale

object Directions {
    enum class Target(val label: String) { GOOGLE_MAPS("Google Maps"), WAZE("Waze"), UBER("Uber") }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    /** Busca las coordenadas de la dirección (Waze y Uber funcionan mejor con ellas). */
    @Suppress("DEPRECATION")
    suspend fun coordinate(ctx: Context, address: String): Pair<Double, Double>? = withContext(Dispatchers.IO) {
        runCatching { Geocoder(ctx, Locale(Lang.code)).getFromLocationName(address, 1)?.firstOrNull()?.let { it.latitude to it.longitude } }.getOrNull()
    }

    fun link(t: Target, address: String, ll: Pair<Double, Double>?): String = when (t) {
        Target.GOOGLE_MAPS -> "https://www.google.com/maps/dir/?api=1&destination=${enc(address)}"
        Target.WAZE -> if (ll != null) "https://waze.com/ul?ll=${ll.first},${ll.second}&navigate=yes" else "https://waze.com/ul?q=${enc(address)}&navigate=yes"
        Target.UBER -> "https://m.uber.com/ul/?action=setPickup&pickup=my_location&dropoff%5Bformatted_address%5D=${enc(address)}&dropoff%5Bnickname%5D=${enc(address)}" +
            (if (ll != null) "&dropoff%5Blatitude%5D=${ll.first}&dropoff%5Blongitude%5D=${ll.second}" else "")
    }

    private fun pkg(t: Target) = when (t) {
        Target.GOOGLE_MAPS -> "com.google.android.apps.maps"
        Target.WAZE -> "com.waze"
        Target.UBER -> "com.ubercab"
    }

    private fun start(ctx: Context, i: Intent) = runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

    /** Abre la app si está instalada; si no, el enlace en el navegador. */
    suspend fun open(ctx: Context, t: Target, address: String) {
        val ll = if (t == Target.GOOGLE_MAPS) null else coordinate(ctx, address)
        val uri = Uri.parse(link(t, address, ll))
        PickerGuard.active = true
        if (!start(ctx, Intent(Intent.ACTION_VIEW, uri).setPackage(pkg(t)))) start(ctx, Intent(Intent.ACTION_VIEW, uri))
    }

    /** Cualquier app de mapas instalada (Maps, Waze, Here, Citymapper…). */
    fun openAny(ctx: Context, address: String) {
        PickerGuard.active = true
        start(ctx, Intent.createChooser(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${enc(address)}")), T("Cómo llegar", "Get directions")))
    }

    fun copy(ctx: Context, text: String) {
        ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(T("Dirección", "Address"), text))
    }

    fun share(ctx: Context, text: String) {
        PickerGuard.active = true
        start(ctx, Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), T("Compartir la dirección", "Share the address")))
    }
}

/** Botón "Cómo llegar" con las opciones. `compact` muestra solo el icono. */
@Composable
fun DirectionsButton(address: String, compact: Boolean = false) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    Box {
        if (compact) IconButton(onClick = { open = true }) { Icon(Icons.Filled.Map, T("Cómo llegar", "Get directions"), tint = Brand.sea) }
        else OutlinedButton(onClick = { open = true }) { Icon(Icons.Filled.Map, null); Spacer(Modifier.width(6.dp)); Text(T("Cómo llegar", "Get directions")) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Text(address, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
            HorizontalDivider()
            Directions.Target.entries.forEach { t ->
                DropdownMenuItem(text = { Text(t.label) },
                    leadingIcon = { Icon(if (t == Directions.Target.GOOGLE_MAPS) Icons.Filled.Map else Icons.Filled.DirectionsCar, null) },
                    onClick = { open = false; scope.launch { Directions.open(ctx, t, address) } })
            }
            DropdownMenuItem(text = { Text(T("Otra app de mapas", "Another map app")) }, leadingIcon = { Icon(Icons.Filled.Place, null) },
                onClick = { open = false; Directions.openAny(ctx, address) })
            DropdownMenuItem(text = { Text(T("Copiar la dirección", "Copy the address")) }, leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                onClick = { open = false; Directions.copy(ctx, address) })
            DropdownMenuItem(text = { Text(T("Compartir la dirección", "Share the address")) }, leadingIcon = { Icon(Icons.Filled.Share, null) },
                onClick = { open = false; Directions.share(ctx, address) })
        }
    }
}

