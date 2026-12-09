package rd.ajasociados.travelserd

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.DateFormat
import java.util.Date

@Composable
fun CurrencyScreen(store: AppStore) {
    val ctx = LocalContext.current
    var rates by remember { mutableStateOf<Rates?>(null) }
    var failed by remember { mutableStateOf(false) }
    var amount by remember { mutableStateOf("100") }
    var toPesos by remember { mutableStateOf(true) }
    var menu by remember { mutableStateOf(false) }
    val cur = store.currency

    LaunchedEffect(cur) {
        if (rates?.base != cur) rates = Net.cachedRates(ctx, cur)
        runCatching { Net.rates(ctx, cur) }.onSuccess { rates = it; failed = false }.onFailure { failed = rates == null }
    }
    val rate = rates?.takeIf { it.base == cur }?.rates?.get("DOP")

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ScreenTitle(T("Tasa de cambio", "Exchange rate"))
        HeroCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(T("Tu moneda", "Your currency"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Box {
                    TextButton(onClick = { menu = true }, colors = ButtonDefaults.textButtonColors(contentColor = androidx.compose.ui.graphics.Color.White)) {
                        Text("${Catalog.currencyFlag(cur)} $cur"); Icon(Icons.Filled.ArrowDropDown, null)
                    }
                    DropdownMenu(menu, { menu = false }) {
                        Catalog.currencies.forEach { c ->
                            DropdownMenuItem(text = { Text("${Catalog.currencyFlag(c)} $c") }, onClick = { store.updateCurrency(c); menu = false })
                        }
                    }
                }
            }
            when {
                rate != null -> {
                    Text("1 $cur = ${fmt(rate, 2)} DOP", fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    Text("1 DOP = ${fmt(1 / rate, if (rate > 1000) 6 else 4)} $cur", color = androidx.compose.ui.graphics.Color.White)
                    Text(T("Actualizado: ", "Updated: ") + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(rates!!.updated)),
                        style = MaterialTheme.typography.bodySmall, color = androidx.compose.ui.graphics.Color.White)
                }
                failed -> Text(T("Sin conexión y sin tasa guardada.", "Offline and no saved rate."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> CircularProgressIndicator(color = androidx.compose.ui.graphics.Color.White)
            }
        }

        if (rate != null) {
            val value = amount.replace(",", ".").toDoubleOrNull() ?: 0.0
            val from = if (toPesos) cur else "DOP"
            val to = if (toPesos) "DOP" else cur
            val result = if (toPesos) value * rate else value / rate
            Card {
                Text(T("Convertir", "Convert"), style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(amount, { amount = it }, Modifier.weight(1f), singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), textStyle = MaterialTheme.typography.titleLarge)
                    Text(from, Modifier.width(60.dp), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                    FilledIconButton(onClick = { toPesos = !toPesos }) { Icon(Icons.Filled.SwapHoriz, T("Invertir", "Swap")) }
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("= ${fmt(result, 2)}", fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(8.dp))
                    Text(to, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
                }
            }
            Card {
                Text(T("Referencia rápida", "Quick reference"), style = MaterialTheme.typography.titleMedium)
                val rows = listOf(1.0 to 100.0, 5.0 to 200.0, 10.0 to 500.0, 20.0 to 1000.0, 50.0 to 2000.0, 100.0 to 5000.0, 500.0 to 10000.0)
                QuickRow(cur, "DOP", "DOP", cur, header = true)
                rows.forEach { (v, p) -> QuickRow(fmt(v, 0), fmt(v * rate, 2), fmt(p, 0), fmt(p / rate, 2)) }
                Text(T("Billetes dominicanos: 50, 100, 200, 500, 1000 y 2000 pesos.", "Dominican bills: 50, 100, 200, 500, 1000 and 2000 pesos."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Card {
            Text(T("Ten en cuenta", "Keep in mind"), style = MaterialTheme.typography.titleMedium)
            Text(T("Esta es la tasa de referencia del mercado. Los bancos y casas de cambio aplican su propia tasa de compra, normalmente un poco menor. La tasa oficial la publica el Banco Central.",
                "This is the market reference rate. Banks and exchange houses apply their own buying rate, usually slightly lower. The official rate is published by the Central Bank."),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        Text(T("Tasas por ExchangeRate-API (open.er-api.com)", "Rates by ExchangeRate-API (open.er-api.com)"),
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun QuickRow(a: String, b: String, c: String, d: String, header: Boolean = false) {
    val color = if (header) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    val weight = if (header) FontWeight.Bold else FontWeight.Normal
    Row(Modifier.fillMaxWidth()) {
        listOf(a, b, c, d).forEach {
            Text(it, Modifier.weight(1f), textAlign = TextAlign.End, color = color, fontWeight = weight, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
