package rd.ajasociados.travelserd

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun PlacesScreen(store: AppStore) {
    var filter by remember { mutableStateOf("") }
    // Busca alrededor de donde está el usuario; si no hay ubicación, alrededor de la ciudad elegida en RD.
    val center = store.here ?: store.drCity

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { ScreenTitle(T("Dónde cambiar", "Where to exchange")) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickButton(T("Bancos", "Banks"), Icons.Filled.AccountBalance, Modifier.weight(1f)) { store.openMaps("banco", center) }
                QuickButton(T("Casas de cambio", "Exchange"), Icons.Filled.CurrencyExchange, Modifier.weight(1f)) { store.openMaps("casa de cambio", center) }
                QuickButton(T("Cajeros", "ATMs"), Icons.Filled.LocalAtm, Modifier.weight(1f)) { store.openMaps("cajero automático ATM", center) }
            }
            Text(T("Cerca de: ", "Near: ") + center.name, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        }
        item {
            OutlinedTextField(filter, { filter = it }, Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text(T("Buscar banco o casa de cambio", "Search bank or exchange house")) },
                leadingIcon = { Icon(Icons.Filled.Search, null) })
        }
        PlaceKind.entries.forEach { kind ->
            val list = Places.all.filter { it.kind == kind && (filter.isBlank() || it.name.contains(filter, true) || it.detail.contains(filter, true)) }
            if (list.isNotEmpty()) {
                item {
                    val icon = when (kind) { PlaceKind.BANK -> Icons.Filled.AccountBalance; PlaceKind.EXCHANGE -> Icons.Filled.CurrencyExchange; PlaceKind.OFFICIAL -> Icons.Filled.Verified }
                    SectionLabel(kind.title, icon)
                }
                items(list, key = { it.nameES }) { p ->
                    Card {
                        Text(p.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(p.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(onClick = { store.openMaps(p.search, center) }, label = { Text(T("Cerca de mí", "Near me")) },
                                leadingIcon = { Icon(Icons.Filled.Map, null, Modifier.size(18.dp)) })
                            p.web?.let { url ->
                                AssistChip(onClick = { store.openWeb(url) }, label = { Text(T("Sitio web", "Website")) },
                                    leadingIcon = { Icon(Icons.Filled.Language, null, Modifier.size(18.dp)) })
                            }
                        }
                    }
                }
            }
        }
        item { SectionLabel(T("Consejos para cambiar dinero", "Money exchange tips"), Icons.Filled.Lightbulb) }
        items(Places.tips) { tip ->
            Row { Text("💡"); Spacer(Modifier.width(8.dp)); Text(tip, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
private fun QuickButton(title: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.height(76.dp).background(Brand.sea, RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = Color.White)
        Spacer(Modifier.height(4.dp))
        Text(title, color = Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}
