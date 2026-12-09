package rd.ajasociados.travelserd

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale
import kotlin.math.*

// ---------- Idioma ----------

object Lang {
    /** Idiomas de los visitantes que más llegan a RD. */
    val supported = listOf("es", "en", "fr", "de", "it", "pt", "ru")
    val names = mapOf("es" to "Español", "en" to "English", "fr" to "Français", "de" to "Deutsch", "it" to "Italiano", "pt" to "Português", "ru" to "Русский")

    /** "auto" o un código de idioma. Es estado de Compose: al cambiarlo se redibuja todo. */
    var mode by mutableStateOf("auto")
    val code: String
        get() = if (mode in supported) mode else Locale.getDefault().language.let { if (it in supported) it else "en" }
    val isSpanish get() = code == "es"
    val locale: Locale get() = if (code == "es") Locale("es", "DO") else Locale(code)

    /** Traducciones de Shared/translations.json (clave: texto en inglés). */
    var table: Map<String, Map<String, String>> = emptyMap()

    fun load(ctx: android.content.Context) {
        if (table.isNotEmpty()) return
        table = runCatching {
            val j = org.json.JSONObject(ctx.assets.open("translations.json").bufferedReader().use { it.readText() })
            j.keys().asSequence().associateWith { k -> j.getJSONObject(k).let { o -> o.keys().asSequence().associateWith { o.getString(it) } } }
        }.getOrDefault(emptyMap())
    }
}

/** Texto traducido: se escribe en español e inglés; los demás idiomas salen de la tabla. */
fun T(es: String, en: String): String = when (Lang.code) {
    "es" -> es
    "en" -> en
    else -> Lang.table[en]?.get(Lang.code) ?: en
}

/** Igual que T, con valores en los huecos {0}, {1}… */
fun TF(es: String, en: String, vararg args: Any): String {
    var s = T(es, en)
    args.forEachIndexed { i, a -> s = s.replace("{$i}", a.toString()) }
    return s
}

// ---------- Modelos ----------

data class City(val name: String, val region: String, val country: String, val lat: Double, val lon: Double) {
    val id get() = "$name|$lat|$lon"
    val subtitle get() = listOf(region, country).filter { it.isNotBlank() }.joinToString(", ")
}

data class Country(val code: String, val nameES: String, val nameEN: String, val currency: String, val city: City) {
    val name: String get() = when (Lang.code) {
        "es" -> nameES
        "en" -> nameEN
        else -> Locale("", code).getDisplayCountry(Locale(Lang.code)).ifBlank { nameEN }
    }
    val flag: String
        get() = code.uppercase().map { String(Character.toChars(127397 + it.code)) }.joinToString("")
}

private fun c(code: String, es: String, en: String, cur: String, city: String, lat: Double, lon: Double) =
    Country(code, es, en, cur, City(city, "", es, lat, lon))

private fun d(n: String, p: String, lat: Double, lon: Double) = City(n, p, "República Dominicana", lat, lon)

object Catalog {
    val countries = listOf(
        c("US", "Estados Unidos", "United States", "USD", "New York", 40.7128, -74.0060),
        c("CA", "Canadá", "Canada", "CAD", "Toronto", 43.6532, -79.3832),
        c("PR", "Puerto Rico", "Puerto Rico", "USD", "San Juan", 18.4655, -66.1057),
        c("MX", "México", "Mexico", "MXN", "Ciudad de México", 19.4326, -99.1332),
        c("CO", "Colombia", "Colombia", "COP", "Bogotá", 4.7110, -74.0721),
        c("VE", "Venezuela", "Venezuela", "VES", "Caracas", 10.4806, -66.9036),
        c("AR", "Argentina", "Argentina", "ARS", "Buenos Aires", -34.6037, -58.3816),
        c("BR", "Brasil", "Brazil", "BRL", "São Paulo", -23.5505, -46.6333),
        c("CL", "Chile", "Chile", "CLP", "Santiago de Chile", -33.4489, -70.6693),
        c("PE", "Perú", "Peru", "PEN", "Lima", -12.0464, -77.0428),
        c("EC", "Ecuador", "Ecuador", "USD", "Quito", -0.1807, -78.4678),
        c("PA", "Panamá", "Panama", "USD", "Ciudad de Panamá", 8.9824, -79.5199),
        c("CR", "Costa Rica", "Costa Rica", "CRC", "San José", 9.9281, -84.0907),
        c("GT", "Guatemala", "Guatemala", "GTQ", "Ciudad de Guatemala", 14.6349, -90.5069),
        c("HT", "Haití", "Haiti", "HTG", "Puerto Príncipe", 18.5944, -72.3074),
        c("JM", "Jamaica", "Jamaica", "JMD", "Kingston", 17.9714, -76.7920),
        c("CU", "Cuba", "Cuba", "CUP", "La Habana", 23.1136, -82.3666),
        c("ES", "España", "Spain", "EUR", "Madrid", 40.4168, -3.7038),
        c("FR", "Francia", "France", "EUR", "París", 48.8566, 2.3522),
        c("DE", "Alemania", "Germany", "EUR", "Berlín", 52.5200, 13.4050),
        c("IT", "Italia", "Italy", "EUR", "Roma", 41.9028, 12.4964),
        c("GB", "Reino Unido", "United Kingdom", "GBP", "Londres", 51.5074, -0.1278),
        c("IE", "Irlanda", "Ireland", "EUR", "Dublín", 53.3498, -6.2603),
        c("NL", "Países Bajos", "Netherlands", "EUR", "Ámsterdam", 52.3676, 4.9041),
        c("BE", "Bélgica", "Belgium", "EUR", "Bruselas", 50.8503, 4.3517),
        c("PT", "Portugal", "Portugal", "EUR", "Lisboa", 38.7223, -9.1393),
        c("CH", "Suiza", "Switzerland", "CHF", "Zúrich", 47.3769, 8.5417),
        c("AT", "Austria", "Austria", "EUR", "Viena", 48.2082, 16.3738),
        c("SE", "Suecia", "Sweden", "SEK", "Estocolmo", 59.3293, 18.0686),
        c("NO", "Noruega", "Norway", "NOK", "Oslo", 59.9139, 10.7522),
        c("DK", "Dinamarca", "Denmark", "DKK", "Copenhague", 55.6761, 12.5683),
        c("PL", "Polonia", "Poland", "PLN", "Varsovia", 52.2297, 21.0122),
        c("CZ", "Chequia", "Czechia", "CZK", "Praga", 50.0755, 14.4378),
        c("RU", "Rusia", "Russia", "RUB", "Moscú", 55.7558, 37.6173),
        c("UA", "Ucrania", "Ukraine", "UAH", "Kiev", 50.4501, 30.5234),
        c("IL", "Israel", "Israel", "ILS", "Tel Aviv", 32.0853, 34.7818),
        c("CN", "China", "China", "CNY", "Pekín", 39.9042, 116.4074),
        c("JP", "Japón", "Japan", "JPY", "Tokio", 35.6762, 139.6503),
        c("KR", "Corea del Sur", "South Korea", "KRW", "Seúl", 37.5665, 126.9780),
        c("IN", "India", "India", "INR", "Nueva Delhi", 28.6139, 77.2090),
        c("AU", "Australia", "Australia", "AUD", "Sídney", -33.8688, 151.2093),
    )

    fun country(code: String) = countries.firstOrNull { it.code == code } ?: countries[0]
    val sortedCountries get() = countries.sortedBy { it.name }
    val currencies: List<String> get() = (listOf("USD", "EUR", "CAD", "GBP") + countries.map { it.currency }).distinct()

    fun currencyFlag(code: String) = when (code) {
        "EUR" -> "🇪🇺"; "USD" -> "🇺🇸"
        else -> countries.firstOrNull { it.currency == code }?.flag ?: ""
    }

    val drCities = listOf(
        d("Santo Domingo", "Distrito Nacional", 18.4861, -69.9312),
        d("Punta Cana", "La Altagracia", 18.5818, -68.4043),
        d("Bávaro", "La Altagracia", 18.6800, -68.4500),
        d("Santiago de los Caballeros", "Santiago", 19.4517, -70.6970),
        d("Puerto Plata", "Puerto Plata", 19.7934, -70.6884),
        d("La Romana", "La Romana", 18.4273, -68.9728),
        d("Bayahíbe", "La Altagracia", 18.3700, -68.8400),
        d("Samaná", "Samaná", 19.2050, -69.3360),
        d("Las Terrenas", "Samaná", 19.3110, -69.5420),
        d("Las Galeras", "Samaná", 19.2870, -69.2000),
        d("Sosúa", "Puerto Plata", 19.7520, -70.5170),
        d("Cabarete", "Puerto Plata", 19.7500, -70.4080),
        d("Boca Chica", "Santo Domingo", 18.4500, -69.6060),
        d("Juan Dolio", "San Pedro de Macorís", 18.4250, -69.4300),
        d("San Pedro de Macorís", "San Pedro de Macorís", 18.4610, -69.3080),
        d("Higüey", "La Altagracia", 18.6150, -68.7080),
        d("Miches", "El Seibo", 18.9830, -69.0480),
        d("Jarabacoa", "La Vega", 19.1160, -70.6370),
        d("Constanza", "La Vega", 18.9090, -70.7450),
        d("La Vega", "La Vega", 19.2220, -70.5290),
        d("Barahona", "Barahona", 18.2085, -71.1008),
        d("Pedernales", "Pedernales", 18.0380, -71.7440),
        d("Monte Cristi", "Monte Cristi", 19.8480, -71.6450),
    )

    fun nearestDR(lat: Double, lon: Double): Pair<City, Double> =
        drCities.map { it to distanceKm(lat, lon, it.lat, it.lon) }.minBy { it.second }

    fun distanceKm(a1: Double, o1: Double, a2: Double, o2: Double): Double {
        val dLat = Math.toRadians(a2 - a1); val dLon = Math.toRadians(o2 - o1)
        val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a1)) * cos(Math.toRadians(a2)) * sin(dLon / 2).pow(2)
        return 2 * 6371 * asin(min(1.0, sqrt(h)))
    }
}

// ---------- Aeropuertos internacionales de RD ----------

data class Airport(val code: String, val name: String, val city: String)

object Airports {
    val all = listOf(
        Airport("SDQ", "Aeropuerto Internacional de Las Américas", "Santo Domingo"),
        Airport("PUJ", "Aeropuerto Internacional de Punta Cana", "Punta Cana"),
        Airport("STI", "Aeropuerto Internacional del Cibao", "Santiago"),
        Airport("POP", "Aeropuerto Internacional Gregorio Luperón", "Puerto Plata"),
        Airport("LRM", "Aeropuerto Internacional de La Romana", "La Romana"),
        Airport("AZS", "Aeropuerto Internacional Presidente Juan Bosch (El Catey)", "Samaná"),
        Airport("JBQ", "Aeropuerto Internacional La Isabela", "Santo Domingo"),
    )
    fun find(code: String) = all.firstOrNull { it.code == code } ?: all[0]
}

// ---------- Lugares para cambiar dinero ----------

enum class PlaceKind { BANK, EXCHANGE, OFFICIAL;
    val title get() = when (this) {
        BANK -> T("Bancos", "Banks")
        EXCHANGE -> T("Casas de cambio y remesadoras", "Exchange & remittance houses")
        OFFICIAL -> T("Información oficial", "Official information")
    }
}

data class Place(val nameES: String, val nameEN: String, val kind: PlaceKind, val es: String, val en: String, val web: String?, val search: String) {
    val name get() = T(nameES, nameEN)
    val detail get() = T(es, en)
}

private fun bank(n: String, es: String, en: String, web: String, q: String = n) = Place(n, n, PlaceKind.BANK, es, en, web, q)

object Places {
    val all = listOf(
        bank("Banreservas", "Banco del Estado dominicano. La red de sucursales y cajeros más amplia del país.", "The Dominican state bank. Largest branch and ATM network in the country.", "https://www.banreservas.com"),
        bank("Banco Popular Dominicano", "Uno de los bancos más grandes; muchas sucursales y cajeros en zonas turísticas.", "One of the largest banks; many branches and ATMs in tourist areas.", "https://popularenlinea.com"),
        bank("Banco BHD", "Banco privado con amplia red de sucursales y cajeros.", "Private bank with a wide branch and ATM network.", "https://www.bhd.com.do"),
        bank("Scotiabank", "Banco internacional con sucursales en las principales ciudades.", "International bank with branches in the main cities.", "https://www.scotiabank.com.do"),
        bank("Banco Santa Cruz", "Banco privado dominicano.", "Dominican private bank.", "https://www.bsc.com.do"),
        bank("Banesco", "Banco privado con sucursales en Santo Domingo, Santiago y otras ciudades.", "Private bank with branches in Santo Domingo, Santiago and other cities.", "https://www.banesco.com.do"),
        bank("Banco Promerica", "Banco privado de capital regional.", "Regional private bank.", "https://www.promerica.com.do"),
        bank("Banco Caribe", "Banco privado dominicano.", "Dominican private bank.", "https://www.bancocaribe.com.do"),
        bank("Banco BDI", "Banco privado dominicano.", "Dominican private bank.", "https://www.bdi.com.do"),
        bank("Banco Vimenca", "Banco del grupo Vimenca, agente de Western Union en el país: envíos, remesas y cambio.", "Bank of the Vimenca group, Western Union agent in the country: transfers, remittances and exchange.", "https://www.bancovimenca.com", "Vimenca Western Union"),
        bank("Asociación Popular (APAP)", "Asociación de ahorros y préstamos con muchas oficinas.", "Savings and loan association with many offices.", "https://www.apap.com.do", "APAP"),
        bank("Asociación Cibao", "Asociación de ahorros y préstamos, fuerte en la región norte (Cibao).", "Savings and loan association, strong in the northern (Cibao) region.", "https://www.cibao.com.do"),
        Place("Caribe Express", "Caribe Express", PlaceKind.EXCHANGE, "Remesadora y casa de cambio con muchas oficinas en todo el país.", "Remittance and currency exchange company with offices across the country.", "https://www.caribeexpress.com.do", "Caribe Express"),
        Place("Casas de cambio cerca de mí", "Exchange houses near me", PlaceKind.EXCHANGE, "Busca en el mapa las casas de cambio más cercanas. Usa solo agentes de cambio autorizados (tienen el letrero de la Superintendencia de Bancos).", "Find the nearest exchange houses on the map. Only use authorized exchange agents (they display the Superintendencia de Bancos sign).", null, "casa de cambio"),
        Place("Cajeros automáticos cerca de mí", "ATMs near me", PlaceKind.EXCHANGE, "Los cajeros entregan pesos dominicanos (DOP). Tu banco puede cobrar comisión por retiro internacional.", "ATMs dispense Dominican pesos (DOP). Your bank may charge an international withdrawal fee.", null, "cajero automático ATM"),
        Place("Banco Central (BCRD)", "Central Bank (BCRD)", PlaceKind.OFFICIAL, "Publica la tasa oficial del dólar y el euro cada día.", "Publishes the official dollar and euro rate every day.", "https://www.bancentral.gov.do", "Banco Central de la República Dominicana"),
        Place("Superintendencia de Bancos", "Superintendencia de Bancos", PlaceKind.OFFICIAL, "Supervisa a bancos y agentes de cambio. Aquí puedes verificar si una entidad está autorizada.", "Supervises banks and exchange agents. Check here whether a company is authorized.", "https://www.sb.gob.do", "Superintendencia de Bancos"),
    )

    val tips get() = listOf(
        T("Lleva tu pasaporte: los bancos y casas de cambio lo piden para cambiar divisas.", "Bring your passport: banks and exchange houses ask for it to exchange currency."),
        T("No cambies dinero en la calle con personas que lo ofrecen: hay billetes falsos y estafas.", "Don't exchange money with people offering it on the street: fake bills and scams are common."),
        T("Dólares (USD) y euros (EUR) son las monedas más fáciles de cambiar.", "US dollars (USD) and euros (EUR) are the easiest currencies to exchange."),
        T("Compara la tasa de compra antes de cambiar; en aeropuertos y hoteles suele ser peor.", "Compare the buying rate before exchanging; airports and hotels usually offer worse rates."),
        T("Al pagar con tarjeta, elige cobrar en pesos (DOP) para evitar la conversión del comercio.", "When paying by card, choose to be charged in pesos (DOP) to avoid the merchant's conversion."),
    )
}

// ---------- Clima (códigos WMO) ----------

object WeatherCode {
    fun emoji(code: Int, day: Boolean = true) = when (code) {
        0 -> if (day) "☀️" else "🌙"
        1 -> if (day) "🌤️" else "🌙"
        2 -> "⛅"; 3 -> "☁️"
        45, 48 -> "🌫️"
        51, 53, 55, 56, 57, 80, 81, 82 -> "🌦️"
        61, 63, 65, 66, 67 -> "🌧️"
        71, 73, 75, 77, 85, 86 -> "❄️"
        95, 96, 99 -> "⛈️"
        else -> "🌡️"
    }

    fun text(code: Int) = when (code) {
        0 -> T("Despejado", "Clear sky")
        1 -> T("Mayormente despejado", "Mostly clear")
        2 -> T("Parcialmente nublado", "Partly cloudy")
        3 -> T("Nublado", "Overcast")
        45, 48 -> T("Niebla", "Fog")
        51, 53, 55 -> T("Llovizna", "Drizzle")
        56, 57 -> T("Llovizna helada", "Freezing drizzle")
        61 -> T("Lluvia ligera", "Light rain")
        63 -> T("Lluvia", "Rain")
        65 -> T("Lluvia fuerte", "Heavy rain")
        66, 67 -> T("Lluvia helada", "Freezing rain")
        71, 73, 75, 77 -> T("Nieve", "Snow")
        80, 81 -> T("Chubascos", "Showers")
        82 -> T("Chubascos fuertes", "Heavy showers")
        85, 86 -> T("Chubascos de nieve", "Snow showers")
        95 -> T("Tormenta eléctrica", "Thunderstorm")
        96, 99 -> T("Tormenta con granizo", "Thunderstorm with hail")
        else -> "—"
    }
}
