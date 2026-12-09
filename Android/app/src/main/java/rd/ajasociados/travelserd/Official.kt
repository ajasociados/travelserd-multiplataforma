package rd.ajasociados.travelserd

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp

/// Official government sources for the information the app shows (Google Play: Misleading Claims policy).
object Official {
    data class Source(val name: String, val url: String)

    val sources = listOf(
        Source("E-Ticket — Dirección General de Migración", "https://eticket.migracion.gob.do"),
        Source("Dirección General de Migración", "https://migracion.gob.do"),
        Source("Dirección General de Aduanas", "https://www.aduanas.gob.do"),
        Source("Ministerio de Salud Pública", "https://www.msp.gob.do"),
        Source("Sistema Nacional de Emergencias 911", "https://911.gob.do"),
        Source("Politur — Policía de Turismo", "https://politur.gob.do"),
        Source("Banco Central de la República Dominicana", "https://www.bancentral.gov.do"),
        Source("Superintendencia de Bancos", "https://www.sb.gob.do"),
        Source("Ministerio de Turismo", "https://www.mitur.gob.do"),
    )

    val disclaimer get() = T(
        "TravelsERD es una app independiente y no oficial. No representa ni está afiliada al Gobierno de la República Dominicana, a la Dirección General de Migración ni a ninguna otra entidad del gobierno. La información del gobierno que muestra viene de estas fuentes oficiales:",
        "TravelsERD is an independent, unofficial app. It does not represent and is not affiliated with the Government of the Dominican Republic, the Dirección General de Migración or any other government entity. The government information it shows comes from these official sources:")

    /** Privacy policy (shared with Travels2World). */
    const val PRIVACY_URL = "https://www.ayjasociados.com/travels2world/privacidad.html"

    val eticketNotice get() = T(
        "TravelsERD no es una app del gobierno. El E-Ticket se hace en el portal oficial de la Dirección General de Migración:",
        "TravelsERD is not a government app. The E-Ticket is filled in on the official portal of the Dirección General de Migración:")
}

/// Disclaimer plus the list of official links (Settings).
@Composable
fun OfficialSourcesCard() {
    val uri = LocalUriHandler.current
    Card {
        Text(Official.disclaimer, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Official.sources.forEach { s ->
                Column(Modifier.fillMaxWidth().clickable { uri.openUri(s.url) }.padding(vertical = 6.dp)) {
                    Text(s.name, style = MaterialTheme.typography.bodyMedium)
                    Text(s.url.removePrefix("https://"), style = MaterialTheme.typography.bodySmall, textDecoration = TextDecoration.Underline)
                }
            }
        }
        Text(T("Política de privacidad", "Privacy policy"), style = MaterialTheme.typography.bodyMedium, textDecoration = TextDecoration.Underline,
            modifier = Modifier.fillMaxWidth().clickable { uri.openUri(Official.PRIVACY_URL) }.padding(vertical = 6.dp))
    }
}

/// Short notice with the official E-Ticket link (E-Ticket card).
@Composable
fun ETicketNotice() {
    val uri = LocalUriHandler.current
    Column {
        Text(Official.eticketNotice, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        Text("eticket.migracion.gob.do", style = MaterialTheme.typography.bodySmall, textDecoration = TextDecoration.Underline,
            modifier = Modifier.clickable { uri.openUri(Official.sources[0].url) }.padding(vertical = 4.dp))
    }
}
