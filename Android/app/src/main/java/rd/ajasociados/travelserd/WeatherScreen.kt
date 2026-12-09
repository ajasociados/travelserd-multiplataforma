package rd.ajasociados.travelserd

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

@Composable
fun WeatherScreen(store: AppStore, permissionAsked: Int, requestLocation: () -> Unit, openSettings: () -> Unit) {
    val ctx = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    var searchDR by remember { mutableStateOf(false) }
    var searchHome by remember { mutableStateOf(false) }
    var drMenu by remember { mutableStateOf(false) }
    val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    LaunchedEffect(permissionAsked, refresh) {
        if (granted) store.locate() else if (permissionAsked == 0 && !store.locationDenied) requestLocation()
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { ScreenTitle(T("Clima y hora", "Weather & time")) }
            IconButton(onClick = { refresh++ }) { Icon(Icons.Filled.Refresh, T("Actualizar", "Refresh")) }
            IconButton(onClick = openSettings) { Icon(Icons.Filled.Settings, T("Ajustes", "Settings")) }
        }

        run {
            val sw = Sky.weather; val sc = Sky.city; val mood = Sky.mood
            if (Appearance.weatherBackground && sw != null && sc != null && mood != null) {
                // Explica el fondo: el cielo de la ciudad de RD donde estás.
                GlassChip {
                    Text(WeatherCode.emoji(sw.code, sw.isDay))
                    Text("${sc.name} · ${store.temp(sw.temp)} · ${mood.feeling}", style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold, color = androidx.compose.ui.graphics.Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            // 1. País del visitante
            WeatherCard(store, "${store.country.flag} " + T("Tu país", "Your country"), null, store.homeCity, refresh, compareToDR = true) {
                TextButton(onClick = { searchHome = true }) { Text(T("Cambiar", "Change")) }
            }

            // 2. República Dominicana
            Text("🇩🇴 " + T("República Dominicana", "Dominican Republic"), style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 8.dp))
            // Automático: el clima de donde estás. Manual: el de la ciudad de RD que elijas.
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(true to T("Por mi ubicación", "By my location"), false to T("Elegir a mano", "Pick by hand")).forEachIndexed { i, (v, label) ->
                    SegmentedButton(selected = store.drAuto == v, onClick = { store.updateDrAuto(v) }, shape = SegmentedButtonDefaults.itemShape(i, 2),
                        colors = SegmentedButtonDefaults.colors(activeContentColor = MaterialTheme.colorScheme.onSurface, inactiveContentColor = MaterialTheme.colorScheme.onSurface)) {
                        Text(label)
                    }
                }
            }
            val here = store.here
            if (!store.drAuto) Unit
            else if (here != null) {
                WeatherCard(store, T("Donde estás", "Where you are"), Icons.Filled.MyLocation, here, refresh)
            } else {
                Card {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.MyLocation, null); Spacer(Modifier.width(8.dp))
                        Text(T("Donde estás", "Where you are"), style = MaterialTheme.typography.titleMedium)
                    }
                    when {
                        store.locating -> Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
                            Text(T("Buscando tu ubicación…", "Finding your location…"))
                        }
                        store.locationDenied && !granted -> {
                            Text(T("Permite el acceso a tu ubicación para ver el clima de la ciudad donde estás.",
                                "Allow location access to see the weather where you are."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(onClick = requestLocation) { Text(T("Permitir ubicación", "Allow location")) }
                        }
                        else -> Button(onClick = { if (granted) refresh++ else requestLocation() }) { Text(T("Usar mi ubicación", "Use my location")) }
                    }
                }
            }
            WeatherCard(store, if (store.drAuto) T("Otra ciudad de RD", "Another city in the DR") else T("Clima en RD", "Weather in the DR"), Icons.Filled.BeachAccess, store.drCity, refresh) {
                Box {
                    TextButton(onClick = { drMenu = true }) { Text(T("Cambiar", "Change")) }
                    DropdownMenu(expanded = drMenu, onDismissRequest = { drMenu = false }) {
                        Catalog.drCities.forEach { c ->
                            DropdownMenuItem(text = { Text(c.name) }, onClick = { store.updateDrCity(c); drMenu = false })
                        }
                        HorizontalDivider()
                        DropdownMenuItem(text = { Text(T("Buscar otra…", "Search another…")) }, onClick = { drMenu = false; searchDR = true })
                    }
                }
            }

            Text(T("Datos del clima: Open-Meteo.com", "Weather data: Open-Meteo.com"),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }

    if (searchDR) CitySearchDialog(T("Ciudad de RD", "City in the DR"), "DO", { searchDR = false }) { c, _ -> store.updateDrCity(c) }
    if (searchHome) CitySearchDialog(T("Tu ciudad", "Your city"), store.countryCode, { searchHome = false }, chooseCountry = true) { c, code -> store.pickHome(c, code) }
}

@Composable
fun WeatherCard(
    store: AppStore, title: String, icon: androidx.compose.ui.graphics.vector.ImageVector?, city: City, refresh: Int,
    compareToDR: Boolean = false, accessory: @Composable () -> Unit = {},
) {
    var weather by remember(city.id) { mutableStateOf<Weather?>(null) }
    var failed by remember(city.id) { mutableStateOf(false) }
    LaunchedEffect(city.id, refresh) {
        runCatching { Net.weather(city) }.onSuccess { weather = it; failed = false }.onFailure { if (weather == null) failed = true }
    }

    val w = weather
    val mood = w?.let { WeatherMood.of(it) } ?: WeatherMood.CLEAR_DAY
    val dim = androidx.compose.ui.graphics.Color.White
    val tile = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.13f)
    GradientCard(mood.colors) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) { Icon(icon, null, tint = dim, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)) }
            Text(title, style = MaterialTheme.typography.titleSmall, color = dim, modifier = Modifier.weight(1f))
            CompositionLocalProvider(LocalContentColor provides androidx.compose.ui.graphics.Color.White) {
                Box(Modifier.background(tile, androidx.compose.foundation.shape.CircleShape)) {
                    ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(color = androidx.compose.ui.graphics.Color.White)) { accessory() }
                }
            }
        }
        when {
            w != null -> {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(city.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 2)
                        if (city.subtitle.isNotBlank()) Text(city.subtitle, color = dim, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(store.temp(w.temp), fontSize = 68.sp, fontWeight = FontWeight.Bold, lineHeight = 72.sp)
                        Text(WeatherCode.text(w.code), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Text(WeatherCode.emoji(w.code, w.isDay), fontSize = 64.sp)
                }
                CompositionLocalProvider(LocalContentColor provides androidx.compose.ui.graphics.Color.White) { Clock(w.timezone, compareToDR) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple("🌡️", T("Sensación", "Feels like"), store.temp(w.feels)),
                        Triple("💧", T("Humedad", "Humidity"), "${w.humidity}%"),
                        Triple("💨", T("Viento", "Wind"), store.wind(w.wind)),
                    ).forEach { (e, label, value) ->
                        Column(Modifier.weight(1f).background(tile, RoundedCornerShape(14.dp)).padding(10.dp)) {
                            Text("$e $label", style = MaterialTheme.typography.labelSmall, color = dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().background(tile, RoundedCornerShape(18.dp)).padding(vertical = 10.dp)) {
                    w.days.take(6).forEachIndexed { i, d ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(dayName(d.date, i == 0), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = dim)
                            Text(WeatherCode.emoji(d.code), fontSize = 22.sp)
                            Text(store.temp(d.max), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(store.temp(d.min), style = MaterialTheme.typography.labelMedium, color = dim)
                            // Siempre ocupa su línea para que los días queden alineados.
                            Text(d.rain?.takeIf { it > 0 }?.let { "$it%" } ?: " ", style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold, color = androidx.compose.ui.graphics.Color.White)
                        }
                    }
                }
            }
            failed -> {
                Text(city.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(T("No se pudo cargar el clima. Revisa tu conexión.", "Couldn't load the weather. Check your connection."), color = dim)
            }
            else -> {
                Text(city.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = androidx.compose.ui.graphics.Color.White)
                }
            }
        }
    }
}

private fun dayName(iso: String, first: Boolean): String {
    if (first) return T("Hoy", "Today")
    return runCatching {
        LocalDate.parse(iso).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale(Lang.code)).replaceFirstChar { it.uppercase() }
    }.getOrDefault(iso)
}

/** Hora local de la ciudad, en vivo, y la diferencia con RD. */
@Composable
fun Clock(timezone: String, compareToDR: Boolean) {
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { now = ZonedDateTime.now(); delay(1000) } }
    val zone = runCatching { ZoneId.of(timezone) }.getOrDefault(ZoneId.systemDefault())
    val local = now.withZoneSameInstant(zone)
    val loc = Locale(Lang.code)
    val time = local.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(loc))
    val date = local.format(DateTimeFormatter.ofPattern("EEEE d MMM", loc))
    var line = "🕒 $time · $date"
    if (compareToDR) {
        val rd = now.withZoneSameInstant(ZoneId.of("America/Santo_Domingo")).offset.totalSeconds
        val h = (local.offset.totalSeconds - rd) / 3600.0
        val n = if (h == Math.floor(h)) abs(h).toInt().toString() else String.format(Locale.US, "%.1f", abs(h))
        line += " · " + when {
            h == 0.0 -> T("misma hora que RD", "same time as DR")
            h > 0 -> TF("{0} h más que RD", "{0} h ahead of DR", n)
            else -> TF("{0} h menos que RD", "{0} h behind DR", n)
        }
    }
    Text(line, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

/** Buscar ciudad. Con `chooseCountry`, primero se elige el país y, si se quiere, el estado o provincia. */
@Composable
fun CitySearchDialog(title: String, countryCode: String?, onClose: () -> Unit, chooseCountry: Boolean = false, onPick: (City, String?) -> Unit) {
    var text by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<City>>(emptyList()) }
    var country by remember { mutableStateOf(countryCode ?: "") }
    var region by remember { mutableStateOf("") }   // "" = todos
    var countryMenu by remember { mutableStateOf(false) }
    var regionMenu by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf("") }   // texto de la última búsqueda terminada
    val code = if (chooseCountry) country else countryCode
    LaunchedEffect(text, country) {
        region = ""
        if (text.length < 2) { results = emptyList(); return@LaunchedEffect }
        delay(350)
        results = runCatching { Net.searchCities(text, code) }.getOrDefault(emptyList())
        searched = text
    }
    val regions = results.map { it.region }.filter { it.isNotBlank() }.distinct().sorted()
    Dialog(onDismissRequest = onClose) {
        Surface(shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth().heightIn(max = 640.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                if (chooseCountry) {
                    Box {
                        val c = Catalog.country(country)
                        OutlinedButton(onClick = { countryMenu = true }, Modifier.fillMaxWidth()) {
                            Text("${c.flag} ${c.name}", Modifier.weight(1f)); Icon(Icons.Filled.ArrowDropDown, null)
                        }
                        DropdownMenu(countryMenu, { countryMenu = false }, Modifier.heightIn(max = 420.dp)) {
                            Catalog.sortedCountries.forEach { k ->
                                DropdownMenuItem(text = { Text("${k.flag} ${k.name}") }, onClick = { country = k.code; countryMenu = false })
                            }
                        }
                    }
                }
                OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text(T("Nombre de la ciudad", "City name")) }, leadingIcon = { Icon(Icons.Filled.Search, null) })
                if (chooseCountry) {
                    Box {
                        OutlinedButton(onClick = { regionMenu = true }, Modifier.fillMaxWidth(), enabled = regions.isNotEmpty()) {
                            Text(region.ifBlank { T("Estado o provincia (opcional)", "State or province (optional)") }, Modifier.weight(1f))
                            Icon(Icons.Filled.ArrowDropDown, null)
                        }
                        DropdownMenu(regionMenu, { regionMenu = false }, Modifier.heightIn(max = 420.dp)) {
                            DropdownMenuItem(text = { Text(T("Todos", "All")) }, onClick = { region = ""; regionMenu = false })
                            regions.forEach { r -> DropdownMenuItem(text = { Text(r) }, onClick = { region = r; regionMenu = false }) }
                        }
                    }
                }
                val list: List<Pair<City, String>> = when {
                    text.isNotEmpty() -> results.filter { region.isBlank() || it.region == region }.map { it to "" }
                    chooseCountry -> Catalog.country(country).let { listOf(it.city to it.flag) }
                    countryCode == "DO" -> Catalog.drCities.map { it to "" }
                    else -> Catalog.sortedCountries.map { it.city to it.flag }
                }
                if (text.isNotEmpty() && searched == text && list.isEmpty()) Text(T("Sin resultados", "No results"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyColumn(Modifier.weight(1f, fill = false)) {
                    items(list, key = { it.first.id }) { (c, flag) ->
                        Column(Modifier.fillMaxWidth().clickable { onPick(c, if (chooseCountry) country else null); onClose() }.padding(vertical = 10.dp)) {
                            Text((if (flag.isEmpty()) "" else "$flag ") + c.name)
                            if (c.subtitle.isNotBlank()) Text(c.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (chooseCountry) Text(T("Escribe tu ciudad arriba. Si hay varias con el mismo nombre, elige el estado o provincia.",
                    "Type your city above. If several share the same name, choose the state or province."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = onClose, modifier = Modifier.align(Alignment.End)) { Text(T("Cancelar", "Cancel")) }
            }
        }
    }
}
