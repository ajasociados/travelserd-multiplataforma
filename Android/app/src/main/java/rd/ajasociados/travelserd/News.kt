package rd.ajasociados.travelserd

import android.net.Uri
import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale

data class NewsItem(val title: String, val source: String, val date: Long?, val link: String)

/**
 * Titulares de Google Noticias (RSS público, sin clave).
 * País del visitante: portada de su edición nacional. RD (no tiene edición propia): búsqueda "República Dominicana" en el idioma de la app.
 */
object NewsService {
    /** Ediciones nacionales: país → (hl, gl, ceid). */
    private val editions = mapOf(
        "US" to Triple("en-US", "US", "US:en"), "GB" to Triple("en-GB", "GB", "GB:en"), "CA" to Triple("en-CA", "CA", "CA:en"),
        "ES" to Triple("es", "ES", "ES:es"), "MX" to Triple("es-419", "MX", "MX:es-419"), "CO" to Triple("es-419", "CO", "CO:es-419"),
        "AR" to Triple("es-419", "AR", "AR:es-419"), "CL" to Triple("es-419", "CL", "CL:es-419"), "PE" to Triple("es-419", "PE", "PE:es-419"),
        "VE" to Triple("es-419", "VE", "VE:es-419"), "DE" to Triple("de", "DE", "DE:de"), "CH" to Triple("de", "CH", "CH:de"),
        "FR" to Triple("fr", "FR", "FR:fr"), "BE" to Triple("fr", "BE", "BE:fr"), "IT" to Triple("it", "IT", "IT:it"), "RU" to Triple("ru", "RU", "RU:ru"),
        "BR" to Triple("pt-BR", "BR", "BR:pt-419"), "PT" to Triple("pt-PT", "PT", "PT:pt-150"), "NL" to Triple("nl", "NL", "NL:nl"),
    )

    /** Búsqueda en el idioma de la app. */
    private val searchEdition get() = when (Lang.code) {
        "en" -> Triple("en-US", "US", "US:en"); "fr" -> Triple("fr", "FR", "FR:fr"); "de" -> Triple("de", "DE", "DE:de")
        "it" -> Triple("it", "IT", "IT:it"); "pt" -> Triple("pt-BR", "BR", "BR:pt-419"); "ru" -> Triple("ru", "RU", "RU:ru")
        else -> Triple("es-419", "US", "US:es-419")
    }

    suspend fun dominicanRepublic() = search(T("República Dominicana", "Dominican Republic"))

    suspend fun country(c: Country): List<NewsItem> {
        var e = editions[c.code]
        if (c.code == "CA" && Lang.code == "fr") e = Triple("fr-CA", "CA", "CA:fr")
        if (e == null) return search(c.name)
        val items = fetch("https://news.google.com/rss?hl=${e.first}&gl=${e.second}&ceid=${e.third}")
        return items.ifEmpty { search(c.name) }
    }

    private suspend fun search(q: String): List<NewsItem> {
        val e = searchEdition
        return fetch("https://news.google.com/rss/search?q=" + Uri.encode("$q when:2d") + "&hl=${e.first}&gl=${e.second}&ceid=" + Uri.encode(e.third))
    }

    private suspend fun fetch(url: String): List<NewsItem> = withContext(Dispatchers.IO) {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 20000
        val xml = c.inputStream.bufferedReader().use { it.readText() }
        val fmt = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US)
        val seen = mutableSetOf<String>()
        val out = mutableListOf<NewsItem>()
        for (item in xml.split("<item>").drop(1)) {
            var title = tag("title", item)?.let(::decode) ?: continue
            val link = tag("link", item)?.let(::decode) ?: continue
            val source = tag("source", item)?.let(::decode).orEmpty()
            if (source.isNotEmpty() && title.endsWith(" - $source")) title = title.dropLast(source.length + 3)
            if (!seen.add(title.take(40).lowercase())) continue
            out += NewsItem(title, source, tag("pubDate", item)?.let { runCatching { fmt.parse(it)?.time }.getOrNull() }, link)
            if (out.size == 6) break
        }
        out
    }

    private fun tag(name: String, s: String): String? {
        val a = s.indexOf("<$name").takeIf { it >= 0 } ?: return null
        val gt = s.indexOf('>', a).takeIf { it >= 0 } ?: return null
        val b = s.indexOf("</$name>", gt).takeIf { it >= 0 } ?: return null
        return s.substring(gt + 1, b).trim()
    }

    private fun decode(s: String): String {
        var r = s.replace("<![CDATA[", "").replace("]]>", "")
        listOf("&quot;" to "\"", "&#39;" to "'", "&apos;" to "'", "&lt;" to "<", "&gt;" to ">", "&nbsp;" to " ", "&amp;" to "&")
            .forEach { (a, b) -> r = r.replace(a, b) }
        return r
    }
}

/** Noticias importantes del país del visitante y de RD. */
@Composable
fun NewsView(store: AppStore, refresh: Int) {
    val country = store.country
    NewsCard(store, "${country.flag} ${country.name}", "${country.code}#${Lang.code}#$refresh") { NewsService.country(country) }
    NewsCard(store, "🇩🇴 " + T("República Dominicana", "Dominican Republic"), "DO#${Lang.code}#$refresh") { NewsService.dominicanRepublic() }
    Text(T("Noticias: Google Noticias. Toca un titular para leerlo completo.", "News: Google News. Tap a headline to read it in full."),
        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun NewsCard(store: AppStore, title: String, key: String, load: suspend () -> List<NewsItem>) {
    var items by remember { mutableStateOf<List<NewsItem>?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(key) {
        runCatching { load() }.onSuccess { items = it; failed = false }.onFailure { if (items == null) failed = true }
    }
    Card {
        Text(title, style = MaterialTheme.typography.titleMedium)
        val list = items
        when {
            !list.isNullOrEmpty() -> list.forEachIndexed { i, n ->
                Column(Modifier.fillMaxWidth().clickable { store.openWeb(n.link) }.padding(vertical = 6.dp)) {
                    Text(n.title, fontWeight = FontWeight.SemiBold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    val ago = n.date?.let { DateUtils.getRelativeTimeSpanString(it, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString() }.orEmpty()
                    Text(listOf(n.source, ago).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (i < list.lastIndex) HorizontalDivider()
            }
            failed || list != null -> Text(T("No se pudieron cargar las noticias. Revisa tu conexión.", "Couldn't load the news. Check your connection."),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
    }
}
