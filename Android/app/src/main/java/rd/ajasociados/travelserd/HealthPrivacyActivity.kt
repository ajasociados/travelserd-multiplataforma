package rd.ajasociados.travelserd

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Pantalla que Health Connect muestra cuando preguntan para qué usa la app sus datos. */
class HealthPrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TravelsTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(T("TravelsERD y Health Connect", "TravelsERD and Health Connect"), style = MaterialTheme.typography.headlineSmall)
                        Text(T("TravelsERD lee tu estatura y tu peso más recientes solo cuando tocas «Desde Health Connect» en Mis datos, para ponerlos en tus datos de salud del viaje.",
                            "TravelsERD reads your latest height and weight only when you tap “From Health Connect” in My info, to put them in your trip health details."))
                        Text(T("Los datos se guardan solo en este teléfono. TravelsERD no escribe en Health Connect, no tiene servidores y no envía tus datos a nadie.",
                            "The data is stored only on this phone. TravelsERD doesn't write to Health Connect, has no servers and doesn't send your data to anyone."))
                        Button(onClick = { finish() }) { Text("OK") }
                    }
                }
            }
        }
    }
}
