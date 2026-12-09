@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package rd.ajasociados.travelserd

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.UUID

// ---------- Modelos ----------

data class PersonalInfo(
    val fullName: String = "", val nationality: String = "", val birthDate: Long? = null, val phone: String = "", val email: String = "",
    val passportNumber: String = "", val passportExpiry: Long? = null,
    val bloodType: String = "", val allergies: String = "", val medications: String = "",
    val address: String = "", val sex: String = "", val height: String = "", val weight: String = "", val conditions: String = "",
    val insuranceCompany: String = "", val insurancePolicy: String = "", val insurancePhone: String = "", val notes: String = "",
)

data class EmergencyContact(val id: String = UUID.randomUUID().toString(), val name: String = "", val phone: String = "", val relation: String = "")

enum class DocKind(val icon: ImageVector) {
    PASSPORT(Icons.Filled.Badge), ID(Icons.Filled.CreditCard), VISA(Icons.Filled.Verified), INSURANCE(Icons.Filled.HealthAndSafety),
    VACCINE(Icons.Filled.Vaccines), LICENSE(Icons.Filled.DirectionsCar), TICKET(Icons.Filled.ConfirmationNumber), OTHER(Icons.Filled.Description);
    val title get() = when (this) {
        PASSPORT -> T("Pasaporte", "Passport"); ID -> T("Documento de identidad", "ID card"); VISA -> T("Visa", "Visa")
        INSURANCE -> T("Seguro de viaje", "Travel insurance"); VACCINE -> T("Certificado de vacunas", "Vaccination certificate")
        LICENSE -> T("Licencia de conducir", "Driver's license"); TICKET -> T("Boleto de avión / reserva", "Plane ticket / booking")
        OTHER -> T("Otro documento", "Other document")
    }
}

data class TravelDocument(
    val id: String = UUID.randomUUID().toString(), val kind: DocKind = DocKind.PASSPORT, val title: String = "",
    val number: String = "", val expiry: Long? = null, val files: List<String> = emptyList(),
) { val displayTitle get() = title.ifBlank { kind.title } }

// ---------- Almacén (carpeta privada de la app) ----------

class DocStore(private val ctx: Context) {
    val folder = File(ctx.filesDir, "docs").apply { mkdirs() }
    private val dataFile = File(folder, "datos.json")
    var info by mutableStateOf(PersonalInfo())
    val contacts = mutableStateListOf<EmergencyContact>()

    /** Foto de perfil (de la tarjeta de contacto), guardada como archivo aparte. */
    private val photoFile = File(folder, "perfil.jpg")
    var profilePhoto by mutableStateOf<Bitmap?>(null); private set
    fun profilePhotoBytes(): ByteArray? = if (photoFile.exists()) runCatching { photoFile.readBytes() }.getOrNull() else null
    fun setProfilePhoto(bytes: ByteArray?) {
        val bmp = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
        if (bytes != null && bmp != null) { photoFile.writeBytes(bytes); profilePhoto = bmp } else { photoFile.delete(); profilePhoto = null }
    }
    val documents = mutableStateListOf<TravelDocument>()

    init { load(); profilePhoto = if (photoFile.exists()) BitmapFactory.decodeFile(photoFile.path) else null; scheduleExpiry() }

    private fun Long?.orNull(): Any = this ?: JSONObject.NULL
    private fun JSONObject.optLongOrNull(k: String): Long? = if (isNull(k) || !has(k)) null else getLong(k)

    fun save() {
        val i = info
        val j = JSONObject()
            .put("info", JSONObject().put("fullName", i.fullName).put("nationality", i.nationality).put("birthDate", i.birthDate.orNull())
                .put("phone", i.phone).put("email", i.email)
                .put("passportNumber", i.passportNumber).put("passportExpiry", i.passportExpiry.orNull()).put("bloodType", i.bloodType)
                .put("allergies", i.allergies).put("medications", i.medications).put("insuranceCompany", i.insuranceCompany)
                .put("insurancePolicy", i.insurancePolicy).put("insurancePhone", i.insurancePhone).put("notes", i.notes)
                .put("address", i.address).put("sex", i.sex).put("height", i.height).put("weight", i.weight).put("conditions", i.conditions))
            .put("contacts", JSONArray().apply { contacts.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("phone", it.phone).put("relation", it.relation)) } })
            .put("documents", JSONArray().apply {
                documents.forEach { d ->
                    put(JSONObject().put("id", d.id).put("kind", d.kind.name).put("title", d.title).put("number", d.number)
                        .put("expiry", d.expiry.orNull()).put("files", JSONArray(d.files)))
                }
            })
        dataFile.writeText(j.toString())
        scheduleExpiry()
    }

    /** Avisos de vencimiento de cada documento (y del pasaporte de "Datos personales"). */
    private fun scheduleExpiry() {
        val items = documents.mapNotNull { d -> d.expiry?.let { Notifier.ExpiryItem(d.id, d.displayTitle, it) } }.toMutableList()
        info.passportExpiry?.let { p ->
            if (documents.none { it.kind == DocKind.PASSPORT && it.expiry != null }) items += Notifier.ExpiryItem("passport", T("Pasaporte", "Passport"), p)
        }
        runCatching { Notifier.documentsChanged(ctx, items) }
    }

    private fun load() {
        val j = runCatching { JSONObject(dataFile.readText()) }.getOrNull() ?: return
        j.optJSONObject("info")?.let { o ->
            info = PersonalInfo(o.optString("fullName"), o.optString("nationality"), o.optLongOrNull("birthDate"), o.optString("phone"), o.optString("email"), o.optString("passportNumber"),
                o.optLongOrNull("passportExpiry"), o.optString("bloodType"), o.optString("allergies"), o.optString("medications"),
                o.optString("address"), o.optString("sex"), o.optString("height"), o.optString("weight"), o.optString("conditions"),
                o.optString("insuranceCompany"), o.optString("insurancePolicy"), o.optString("insurancePhone"), o.optString("notes"))
        }
        j.optJSONArray("contacts")?.let { a -> for (k in 0 until a.length()) a.getJSONObject(k).let { contacts += EmergencyContact(it.getString("id"), it.optString("name"), it.optString("phone"), it.optString("relation")) } }
        j.optJSONArray("documents")?.let { a ->
            for (k in 0 until a.length()) a.getJSONObject(k).let { o ->
                val f = o.optJSONArray("files") ?: JSONArray()
                documents += TravelDocument(o.getString("id"), runCatching { DocKind.valueOf(o.getString("kind")) }.getOrDefault(DocKind.OTHER),
                    o.optString("title"), o.optString("number"), o.optLongOrNull("expiry"), (0 until f.length()).map { f.getString(it) })
            }
        }
    }

    /** Copia el archivo elegido a la carpeta privada y devuelve su nombre. */
    fun importFile(uri: Uri, pdf: Boolean = false): String? = runCatching {
        val type = ctx.contentResolver.getType(uri) ?: ""
        val name = "${UUID.randomUUID()}.${if (pdf || type.contains("pdf")) "pdf" else "jpg"}"
        ctx.contentResolver.openInputStream(uri)!!.use { input -> File(folder, name).outputStream().use { input.copyTo(it) } }
        name
    }.getOrNull()

    fun file(name: String) = File(folder, name)

    fun upsert(d: TravelDocument) { val i = documents.indexOfFirst { it.id == d.id }; if (i >= 0) documents[i] = d else documents += d; save() }
    fun delete(d: TravelDocument) { d.files.forEach { file(it).delete() }; documents.removeAll { it.id == d.id }; save() }
    fun upsert(c: EmergencyContact) { val i = contacts.indexOfFirst { it.id == c.id }; if (i >= 0) contacts[i] = c else contacts += c; save() }
    fun delete(c: EmergencyContact) { contacts.removeAll { it.id == c.id }; save() }

    fun share(name: String) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file(name))
        val send = Intent(Intent.ACTION_SEND).setType(if (name.endsWith("pdf")) "application/pdf" else "image/jpeg")
            .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** Las fechas sin hora (nacimiento, vencimiento) se guardan como medianoche UTC: se muestran en UTC para no correr un día. */
private fun dateText(ms: Long?, style: Int = DateFormat.MEDIUM) = ms?.let {
    DateFormat.getDateInstance(style, Lang.locale).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }.format(Date(it))
} ?: ""

// ---------- Mis datos (sin bloqueo): datos personales y contactos de emergencia ----------

@Composable
fun PersonalScreen(store: DocStore, openSettings: () -> Unit) {
    val ctx = LocalContext.current
    var editInfo by remember { mutableStateOf(false) }
    var editContact by remember { mutableStateOf<EmergencyContact?>(null) }
    var searchContacts by remember { mutableStateOf(false) }
    var searchCard by remember { mutableStateOf(false) }

    fun add(c: EmergencyContact) { if (store.contacts.none { ProfileImport.digits(it.phone) == ProfileImport.digits(c.phone) }) store.upsert(c) }

    // Al abrir "Mis datos" se completa solo: tu tarjeta (la «Yo» o la que elegiste), familiares y favoritos como
    // contactos de emergencia, y Health Connect. La primera vez se piden los permisos y, si hace falta, que busques tu tarjeta.
    val prefs = remember { ctx.getSharedPreferences("travelserd", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    var autoMessage by remember { mutableStateOf<String?>(null) }
    var askCard by remember { mutableStateOf(false) }
    fun fromCard(id: Long?) {
        id?.let { ProfileImport.rememberCard(ctx, it) }
        val r = ProfileImport.Result()
        store.info = ProfileImport.fillFromCard(ctx, id, store.info, store.contacts, r)
        r.photo?.let { store.setProfilePhoto(it) }
        r.contacts.forEach { add(it) }
        store.save()
        autoMessage = ProfileImport.summary(r)
    }
    fun autoRun(first: Boolean) {
        scope.launch {
            val (info, r) = ProfileImport.autoFill(ctx, store.info, store.contacts, store.profilePhotoBytes())
            if (info != store.info) store.info = info
            r.photo?.let { store.setProfilePhoto(it) }
            r.contacts.forEach { add(it) }
            store.save()
            if (r.filled.isNotEmpty() || r.contacts.isNotEmpty())
                autoMessage = ProfileImport.summary(r) + "\n\n" + T("Puedes cambiar o borrar lo que quieras. Esto se hace solo cada vez que abres Mis datos; se apaga en Datos personales.",
                    "You can change or delete anything. This happens on its own each time you open My info; turn it off in Personal details.")
            if (first && !ProfileImport.hasCard(ctx) && (store.info.fullName.isBlank() || store.info.phone.isBlank())) askCard = true
        }
    }
    val healthPerm = rememberLauncherForActivityResult(androidx.health.connect.client.PermissionController.createRequestPermissionResultContract()) { autoRun(true) }
    fun firstHealth() {
        if (ProfileImport.healthAvailable(ctx)) runCatching { healthPerm.launch(ProfileImport.healthPermissions) }.onFailure { autoRun(true) }
        else autoRun(true)
    }
    val askAuto = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { firstHealth() }
    LaunchedEffect(Unit) {
        if (!prefs.getBoolean("autofill.done", false)) {
            prefs.edit().putBoolean("autofill.done", true).apply()
            if (ProfileImport.canReadContacts(ctx)) firstHealth() else askAuto.launch(android.Manifest.permission.READ_CONTACTS)
        } else if (!prefs.getBoolean("autofill.v2", false)) {
            // Quien ya tenía la app: una vez se piden Health Connect y se completa todo.
            prefs.edit().putBoolean("autofill.v2", true).apply()
            firstHealth()
        } else if (ProfileImport.autoEnabled(ctx)) autoRun(false)
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { ScreenTitle(T("Mis datos", "My info")) }
                IconButton(onClick = openSettings) { Icon(Icons.Filled.Settings, T("Ajustes", "Settings")) }
            }
        }
        item { SectionLabel(T("Datos personales", "Personal details")) }
        item {
            Row(Modifier.fillMaxWidth().glass().clickable { editInfo = true }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                ProfileAvatar(store, 56.dp); Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(store.info.fullName.ifBlank { T("Añade tus datos personales", "Add your personal details") }, fontWeight = FontWeight.SemiBold)
                    val sub = listOf(if (store.info.passportNumber.isBlank()) "" else T("Pasaporte ", "Passport ") + store.info.passportNumber,
                        if (store.info.bloodType.isBlank()) "" else "🩸 " + store.info.bloodType).filter { it.isNotBlank() }.joinToString(" · ")
                    if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Filled.ChevronRight, null)
            }
        }

        item { SectionLabel(T("Contactos de emergencia", "Emergency contacts") + if (store.contacts.isEmpty()) "" else " (${store.contacts.size})") }
        items(store.contacts, key = { it.id }) { c ->
            Row(Modifier.fillMaxWidth().glass().clickable { editContact = c }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Edit, T("Editar", "Edit"), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(c.name, fontWeight = FontWeight.SemiBold)
                    Text(listOf(c.relation, c.phone).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (c.phone.isNotBlank()) FilledIconButton(onClick = {
                    ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + c.phone.filter { it.isDigit() || it == '+' })))
                }, colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFF2E9E4F))) { Icon(Icons.Filled.Call, T("Llamar", "Call")) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { searchContacts = true }, Modifier.weight(1f)) {
                    Icon(Icons.Filled.Search, null); Spacer(Modifier.width(6.dp)); Text(T("Buscar en mis contactos", "Search my contacts"), maxLines = 1)
                }
                OutlinedButton(onClick = { editContact = EmergencyContact() }) { Icon(Icons.Filled.Add, T("Añadir manualmente", "Add manually")) }
            }
            Text(T("Añade todos los que necesites (te recomendamos al menos 5): escribe parte del nombre o del número y marca varios a la vez. Toca uno para cambiarlo o borrarlo. En RD, para emergencias marca 911.",
                "Add as many as you need (we recommend at least 5): type part of the name or number and tick several at once. Tap one to change or delete it. In the DR, dial 911 for emergencies."), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        }
    }

    if (editInfo) PersonalInfoDialog(store) { editInfo = false }
    editContact?.let { c -> ContactDialog(store, c) { editContact = null } }
    if (searchContacts) ContactSearchDialog(T("Contactos de emergencia", "Emergency contacts"), multiple = true,
        onDismiss = { searchContacts = false },
        added = { e -> store.contacts.any { ProfileImport.digits(it.phone) == ProfileImport.digits(e.phone) } }) { picked ->
        searchContacts = false
        picked.forEach { e -> add(EmergencyContact(name = e.name, phone = e.phone)) }
    }
    if (searchCard) ContactSearchDialog(T("Elige tu tarjeta", "Choose your card"), multiple = false, cards = true,
        onDismiss = { searchCard = false }) { picked -> searchCard = false; picked.firstOrNull()?.let { fromCard(it.contactId) } }
    if (askCard) AlertDialog(onDismissRequest = { askCard = false },
        title = { Text(T("Completa tus datos", "Fill in your details")) },
        text = { Text(T("Busca tu propia tarjeta en tus contactos para completar tu nombre, teléfono, correo, cumpleaños, dirección y foto.",
            "Find your own card in your contacts to fill in your name, phone, email, birthday, address and photo.")) },
        confirmButton = { TextButton(onClick = { askCard = false; searchCard = true }) { Text(T("Buscar mi tarjeta", "Find my card")) } },
        dismissButton = { TextButton(onClick = { askCard = false }) { Text(T("Ahora no", "Not now")) } })
    else autoMessage?.let { m ->
        AlertDialog(onDismissRequest = { autoMessage = null }, title = { Text(T("Datos personales", "Personal details")) }, text = { Text(m) },
            confirmButton = { TextButton(onClick = { autoMessage = null }) { Text("OK") } })
    }
}

/** Foto de perfil redonda, o un icono si no hay foto. */
@Composable
fun ProfileAvatar(store: DocStore, size: androidx.compose.ui.unit.Dp) {
    val bmp = store.profilePhoto
    if (bmp != null) Image(bmp.asImageBitmap(), T("Foto de perfil", "Profile photo"),
        Modifier.size(size).clip(CircleShape), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
    else Icon(Icons.Filled.AccountCircle, null, tint = Brand.sea, modifier = Modifier.size(size))
}

// ---------- Documentos (privado, con huella o PIN) ----------

/** Mientras se usa un selector del sistema (fotos, archivos, compartir) la app pasa a segundo plano: no se bloquea. */
object PickerGuard { var active = false }

@Composable
fun DocumentsScreen(store: DocStore) {
    val ctx = LocalContext.current
    var unlocked by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val owner = LocalLifecycleOwner.current

    // Se vuelve a bloquear al salir de la app (pero no al abrir el selector de fotos o archivos).
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_STOP -> if (!PickerGuard.active) unlocked = false
                Lifecycle.Event.ON_START -> PickerGuard.active = false
                else -> {}
            }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }

    fun unlock() {
        val activity = ctx as? FragmentActivity ?: run { unlocked = true; return }
        val authenticators = if (Build.VERSION.SDK_INT >= 30) BIOMETRIC_WEAK or DEVICE_CREDENTIAL else BIOMETRIC_WEAK
        if (BiometricManager.from(ctx).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            // Sin huella ni bloqueo de pantalla configurados no se puede proteger: se abre directamente.
            unlocked = true; return
        }
        val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(ctx), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { unlocked = true; error = null }
            override fun onAuthenticationError(code: Int, msg: CharSequence) { error = T("No se pudo desbloquear.", "Couldn't unlock.") }
        })
        val info = BiometricPrompt.PromptInfo.Builder().setTitle(T("Ver tus documentos de viaje", "View your travel documents"))
        if (Build.VERSION.SDK_INT >= 30) info.setAllowedAuthenticators(authenticators) else info.setNegativeButtonText(T("Cancelar", "Cancel"))
        prompt.authenticate(info.build())
    }

    LaunchedEffect(Unit) { unlock() }

    if (unlocked) DocumentsList(store)
    else Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Filled.Lock, null, tint = Brand.sea, modifier = Modifier.size(64.dp))
        Spacer(Modifier.height(12.dp))
        Text(T("Tus documentos están protegidos", "Your documents are protected"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(T("Copias de tu pasaporte y otros documentos. Solo se guardan en este dispositivo.",
            "Copies of your passport and other documents. They are stored only on this device."),
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Button(onClick = { unlock() }) { Icon(Icons.Filled.Fingerprint, null); Spacer(Modifier.width(8.dp)); Text(T("Desbloquear", "Unlock")) }
        error?.let { Text(it, color = MaterialTheme.colorScheme.onSurface) }
    }
}

@Composable
private fun DocumentsList(store: DocStore) {
    val ctx = LocalContext.current
    var editDoc by remember { mutableStateOf<TravelDocument?>(null) }
    var showDoc by remember { mutableStateOf<TravelDocument?>(null) }
    var deleting by remember { mutableStateOf<TravelDocument?>(null) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { ScreenTitle(T("Documentos", "Documents")) }
        item { SectionLabel(T("Copias de documentos", "Document copies") + if (store.documents.isEmpty()) "" else " (${store.documents.size})") }
        if (store.documents.isEmpty()) item {
            Text(T("Guarda aquí fotos o PDF de tu pasaporte, visa, seguro y otros documentos.",
                "Keep photos or PDFs of your passport, visa, insurance and other documents here."), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(store.documents, key = { it.id }) { d ->
            val expired = (d.expiry ?: Long.MAX_VALUE) < System.currentTimeMillis()
            val soon = (d.expiry ?: Long.MAX_VALUE) < System.currentTimeMillis() + 183L * 86_400_000L
            Row(Modifier.fillMaxWidth().glass().clickable { showDoc = d }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(d.kind.icon, null, tint = Brand.sea); Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(d.displayTitle, fontWeight = FontWeight.SemiBold)
                    val parts = buildList {
                        if (d.number.isNotBlank()) add(d.number)
                        d.expiry?.let { add((if (expired) T("Vencido ", "Expired ") else if (soon) "⚠️ " + T("Vence ", "Expires ") else T("Vence ", "Expires ")) + dateText(it)) }
                        add(TF("{0} archivo(s)", "{0} file(s)", d.files.size))
                    }
                    Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface)
                }
                if (d.files.isNotEmpty() || d.number.isNotBlank()) ShareMenuButton { Sharing.documentPayload(ctx, d, store) }
                IconButton(onClick = { editDoc = d }) { Icon(Icons.Filled.Edit, T("Editar", "Edit")) }
                IconButton(onClick = { deleting = d }) { Icon(Icons.Filled.Delete, T("Borrar", "Delete")) }
            }
        }
        item {
            OutlinedButton(onClick = { editDoc = TravelDocument() }, Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.NoteAdd, null); Spacer(Modifier.width(6.dp)); Text(T("Añadir documento", "Add document"))
            }
            Text(T("Te avisamos 6, 3 y 1 mes antes de que venza cada documento, una semana antes y el mismo día.",
                "We remind you 6, 3 and 1 month before each document expires, one week before and on the day."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        }
    }
    deleting?.let { d ->
        AlertDialog(onDismissRequest = { deleting = null },
            title = { Text(T("¿Borrar este documento?", "Delete this document?")) }, text = { Text(d.displayTitle) },
            confirmButton = { TextButton(onClick = { store.delete(d); deleting = null }) { Text(T("Borrar", "Delete")) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(T("Cancelar", "Cancel")) } })
    }

    editDoc?.let { d -> DocumentEditor(store, d) { editDoc = null } }
    showDoc?.let { d ->
        DocumentDetail(store, d, onClose = { showDoc = null }, onEdit = { showDoc = null; editDoc = it }, onDelete = { store.delete(it); showDoc = null })
    }
}

// ---------- Formularios ----------

@Composable
private fun FullDialog(title: String, onClose: () -> Unit, onSave: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().padding(12.dp), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, T("Volver", "Back")) }
                    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    onSave?.let { Button(onClick = it) { Text(T("Guardar", "Save")) } }
                }
                content()
            }
        }
    }
}

@Composable
private fun Field(value: String, label: String, singleLine: Boolean = true, onChange: (String) -> Unit) =
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = singleLine)

@Composable
private fun OptionalDateField(label: String, value: Long?, onChange: (Long?) -> Unit) {
    var pick by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = { pick = true }, Modifier.weight(1f)) {
            Icon(Icons.Filled.CalendarMonth, null); Spacer(Modifier.width(6.dp))
            Text(if (value == null) label else "$label: ${dateText(value)}")
        }
        if (value != null) IconButton(onClick = { onChange(null) }) { Icon(Icons.Filled.Clear, null) }
    }
    if (pick) {
        val state = rememberDatePickerState(initialSelectedDateMillis = value ?: System.currentTimeMillis())
        DatePickerDialog(onDismissRequest = { pick = false },
            confirmButton = { TextButton(onClick = { onChange(state.selectedDateMillis); pick = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { pick = false }) { Text(T("Cancelar", "Cancel")) } }) { DatePicker(state) }
    }
}

@Composable
private fun PersonalInfoDialog(store: DocStore, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var i by remember { mutableStateOf(store.info) }
    var message by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var searchCard by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val healthAvailable = remember { ProfileImport.healthAvailable(ctx) }
    var auto by remember { mutableStateOf(ProfileImport.autoEnabled(ctx)) }
    fun fromCard(id: Long?) {
        id?.let { ProfileImport.rememberCard(ctx, it) }
        val r = ProfileImport.Result()
        i = ProfileImport.fillFromCard(ctx, id, i, store.contacts, r)
        r.photo?.let { store.setProfilePhoto(it) }
        r.contacts.forEach { c -> if (store.contacts.none { ProfileImport.digits(it.phone) == ProfileImport.digits(c.phone) }) store.upsert(c) }
        message = ProfileImport.summary(r)
    }
    fun importProfile() {
        if (ProfileImport.profileHasDetails(ctx)) fromCard(null)
        else message = T("Tu teléfono no tiene un perfil propio con datos. Usa «Buscar mi tarjeta» o complétalo en la app Contactos.",
            "Your phone has no personal profile with details. Use “Find my card” or fill it in in the Contacts app.")
    }
    val askContacts = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) importProfile() else message = T("Sin permiso de contactos no se puede leer tu perfil.", "Without contacts permission your profile can't be read.")
    }
    fun readHealth() {
        scope.launch {
            busy = true
            val r = ProfileImport.Result()
            i = ProfileImport.fillFromHealth(ctx, i, r)
            busy = false
            message = ProfileImport.summary(r)
        }
    }
    val healthPerm = rememberLauncherForActivityResult(androidx.health.connect.client.PermissionController.createRequestPermissionResultContract()) { readHealth() }
    fun fromHealth() {
        scope.launch {
            if (ProfileImport.missingHealthPermissions(ctx).isEmpty()) readHealth()
            else runCatching { healthPerm.launch(ProfileImport.healthPermissions) }.onFailure { readHealth() }
        }
    }
    FullDialog(T("Datos personales", "Personal details"), onClose, { store.info = i; store.save(); onClose() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProfileAvatar(store, 84.dp); Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(if (store.profilePhoto == null) T("Tu foto se toma de tu tarjeta de contacto.", "Your photo is taken from your contact card.")
                    else T("Foto de tu tarjeta de contacto", "Photo from your contact card"),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (store.profilePhoto != null) TextButton(onClick = { store.setProfilePhoto(null) },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) { Text(T("Quitar foto", "Remove photo")) }
            }
        }
        SectionLabel(T("Completar desde el teléfono", "Fill in from my phone"))
        OutlinedButton(onClick = {
            if (ProfileImport.canReadContacts(ctx)) importProfile() else askContacts.launch(android.Manifest.permission.READ_CONTACTS)
        }, Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.PermContactCalendar, null); Spacer(Modifier.width(6.dp)); Text(T("Desde mi perfil del teléfono", "From my phone profile"))
        }
        OutlinedButton(onClick = { searchCard = true }, Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Search, null); Spacer(Modifier.width(6.dp)); Text(T("Buscar mi tarjeta en Contactos", "Find my card in Contacts"))
        }
        if (healthAvailable) OutlinedButton(onClick = { fromHealth() }, Modifier.fillMaxWidth(), enabled = !busy) {
            Icon(Icons.Filled.MonitorHeart, null); Spacer(Modifier.width(6.dp)); Text(T("Desde Health Connect", "From Health Connect"))
        }
        if (busy) Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Spacer(Modifier.width(10.dp))
            Text(T("Leyendo Health Connect…", "Reading Health Connect…"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(T("Completar automáticamente", "Fill in automatically"), fontWeight = FontWeight.SemiBold)
                Text(T("Al abrir Mis datos se vuelven a leer tu tarjeta y Health Connect, y se añaden como contactos de emergencia tus familiares (Mamá, Papá, tu pareja…) y favoritos. Si borras uno, no vuelve.",
                    "When you open My info, your card and Health Connect are read again, and your relatives (Mom, Dad, your partner…) and favorites are added as emergency contacts. If you delete one, it doesn't come back."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            Switch(auto, { auto = it; ProfileImport.setAutoEnabled(ctx, it) })
        }
        Text(T("De tu tarjeta se copian nombre, teléfono, correo, cumpleaños, dirección y foto, y tus familiares de la tarjeta pasan a contactos de emergencia. De Health Connect se leen tu estatura y tu peso; lo que viene de Health Connect manda sobre la tarjeta. El tipo de sangre, alergias y medicamentos de la información de emergencia de Android no se pueden leer desde otras apps: cópialos a mano.",
            "Name, phone, email, birthday, address and photo are copied from your card, and the relatives on your card become emergency contacts. Your height and weight are read from Health Connect; what comes from Health Connect wins over the card. Blood type, allergies and medications in Android's emergency information can't be read by other apps: copy them by hand."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        message?.let { Text(it, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium) }
        SectionLabel(T("Viajero", "Traveler"))
        Field(i.fullName, T("Nombre completo", "Full name")) { i = i.copy(fullName = it) }
        Field(i.nationality, T("Nacionalidad", "Nationality")) { i = i.copy(nationality = it) }
        OptionalDateField(T("Fecha de nacimiento", "Date of birth"), i.birthDate) { i = i.copy(birthDate = it) }
        Field(i.phone, T("Teléfono", "Phone")) { i = i.copy(phone = it) }
        Field(i.email, T("Correo electrónico", "Email")) { i = i.copy(email = it) }
        Field(i.address, T("Dirección", "Address"), false) { i = i.copy(address = it) }
        SectionLabel(T("Pasaporte", "Passport"))
        Field(i.passportNumber, T("Número de pasaporte", "Passport number")) { i = i.copy(passportNumber = it) }
        OptionalDateField(T("Fecha de vencimiento", "Expiry date"), i.passportExpiry) { i = i.copy(passportExpiry = it) }
        SectionLabel(T("Salud", "Health"))
        Field(i.bloodType, T("Tipo de sangre", "Blood type")) { i = i.copy(bloodType = it) }
        Field(i.sex, T("Sexo", "Sex")) { i = i.copy(sex = it) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { Field(i.height, T("Estatura", "Height")) { i = i.copy(height = it) } }
            Box(Modifier.weight(1f)) { Field(i.weight, T("Peso", "Weight")) { i = i.copy(weight = it) } }
        }
        Field(i.allergies, T("Alergias", "Allergies"), false) { i = i.copy(allergies = it) }
        Field(i.medications, T("Medicamentos", "Medications"), false) { i = i.copy(medications = it) }
        Field(i.conditions, T("Condiciones médicas", "Medical conditions"), false) { i = i.copy(conditions = it) }
        SectionLabel(T("Seguro de viaje", "Travel insurance"))
        Field(i.insuranceCompany, T("Compañía", "Company")) { i = i.copy(insuranceCompany = it) }
        Field(i.insurancePolicy, T("Número de póliza", "Policy number")) { i = i.copy(insurancePolicy = it) }
        Field(i.insurancePhone, T("Teléfono de asistencia", "Assistance phone")) { i = i.copy(insurancePhone = it) }
        SectionLabel(T("Notas", "Notes"))
        Field(i.notes, T("Otra información importante", "Other important information"), false) { i = i.copy(notes = it) }
        TextButton(onClick = { confirmClear = true }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) {
            Icon(Icons.Filled.Delete, null); Spacer(Modifier.width(6.dp)); Text(T("Borrar mis datos personales", "Delete my personal details"))
        }
    }
    if (searchCard) ContactSearchDialog(T("Elige tu tarjeta", "Choose your card"), multiple = false, cards = true,
        onDismiss = { searchCard = false }) { picked -> searchCard = false; picked.firstOrNull()?.let { fromCard(it.contactId) } }
    if (confirmClear) AlertDialog(onDismissRequest = { confirmClear = false },
        title = { Text(T("¿Borrar todos tus datos personales?", "Delete all your personal details?")) },
        text = { Text(T("Tus contactos de emergencia y documentos no se borran.", "Your emergency contacts and documents are kept.")) },
        confirmButton = { TextButton(onClick = { confirmClear = false; i = PersonalInfo(); store.info = i; store.setProfilePhoto(null); store.save() }) { Text(T("Borrar", "Delete")) } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(T("Cancelar", "Cancel")) } })
}

@Composable
private fun ContactDialog(store: DocStore, original: EmergencyContact, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var c by remember { mutableStateOf(original) }
    var search by remember { mutableStateOf(false) }
    FullDialog(T("Contacto de emergencia", "Emergency contact"), onClose, { store.upsert(c); onClose() }) {
        Field(c.name, T("Nombre", "Name")) { c = c.copy(name = it) }
        Field(c.phone, T("Teléfono", "Phone")) { c = c.copy(phone = it) }
        Field(c.relation, T("Parentesco (ej. madre, pareja)", "Relationship (e.g. mother, partner)")) { c = c.copy(relation = it) }
        OutlinedButton(onClick = { search = true }, Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Search, null); Spacer(Modifier.width(6.dp)); Text(T("Buscar en mis contactos", "Search my contacts"))
        }
        if (store.contacts.any { it.id == c.id }) TextButton(onClick = { store.delete(c); onClose() },
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) {
            Icon(Icons.Filled.Delete, null); Spacer(Modifier.width(6.dp)); Text(T("Borrar contacto", "Delete contact"))
        }
    }
    if (search) ContactSearchDialog(T("Contacto de emergencia", "Emergency contact"), multiple = false, onDismiss = { search = false }) { picked ->
        search = false
        picked.firstOrNull()?.let { p -> c = c.copy(name = p.name, phone = p.phone) }
    }
}

@Composable
private fun DocumentEditor(store: DocStore, original: TravelDocument, onClose: () -> Unit) {
    var d by remember { mutableStateOf(original) }
    var kindMenu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        d = d.copy(files = d.files + uris.mapNotNull { store.importFile(it) })
    }
    val files = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        d = d.copy(files = d.files + uris.mapNotNull { store.importFile(it) })
    }
    // Escanear con la cámara: el escáner de Google endereza las páginas y las guarda en un PDF.
    val activity = LocalContext.current as? Activity
    var scanError by remember { mutableStateOf(false) }
    val scanner = remember {
        GmsDocumentScanning.getClient(GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(false)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_PDF)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build())
    }
    val scan = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        if (r.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = GmsDocumentScanningResult.fromActivityResultIntent(r.data)?.pdf?.uri ?: return@rememberLauncherForActivityResult
        store.importFile(uri, pdf = true)?.let { d = d.copy(files = d.files + it) }
    }
    FullDialog(T("Documento", "Document"), onClose, { store.upsert(d); onClose() }) {
        Box {
            OutlinedButton(onClick = { kindMenu = true }, Modifier.fillMaxWidth()) {
                Icon(d.kind.icon, null); Spacer(Modifier.width(8.dp)); Text(d.kind.title, Modifier.weight(1f)); Icon(Icons.Filled.ArrowDropDown, null)
            }
            DropdownMenu(kindMenu, { kindMenu = false }) {
                DocKind.entries.forEach { k ->
                    DropdownMenuItem(text = { Text(k.title) }, leadingIcon = { Icon(k.icon, null) }, onClick = { d = d.copy(kind = k); kindMenu = false })
                }
            }
        }
        Field(d.title, T("Nombre (opcional)", "Name (optional)")) { d = d.copy(title = it) }
        Field(d.number, T("Número del documento", "Document number")) { d = d.copy(number = it) }
        OptionalDateField(T("Fecha de vencimiento", "Expiry date"), d.expiry) { d = d.copy(expiry = it) }
        if (d.expiry != null) Text(T("Te avisaremos 6 meses antes de que venza.", "We'll remind you 6 months before it expires."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SectionLabel(T("Archivos", "Files"))
        d.files.forEach { f ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                FileThumb(store, f, Modifier.size(56.dp)); Spacer(Modifier.width(10.dp))
                Text(if (f.endsWith("pdf")) "PDF" else T("Imagen", "Image"), Modifier.weight(1f))
                IconButton(onClick = { d = d.copy(files = d.files - f) }) { Icon(Icons.Filled.Delete, null) }
            }
        }
        OutlinedButton(onClick = {
            if (activity == null) { scanError = true; return@OutlinedButton }
            PickerGuard.active = true
            scanner.getStartScanIntent(activity)
                .addOnSuccessListener { scan.launch(IntentSenderRequest.Builder(it).build()) }
                .addOnFailureListener { PickerGuard.active = false; scanError = true }
        }, Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.DocumentScanner, null); Spacer(Modifier.width(6.dp)); Text(T("Escanear con la cámara", "Scan with the camera"))
        }
        OutlinedButton(onClick = { PickerGuard.active = true; photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Image, null); Spacer(Modifier.width(6.dp)); Text(T("Añadir fotos", "Add photos"))
        }
        OutlinedButton(onClick = { PickerGuard.active = true; files.launch(arrayOf("application/pdf", "image/*")) }, Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.AttachFile, null); Spacer(Modifier.width(6.dp)); Text(T("Añadir archivo (PDF o imagen)", "Add file (PDF or image)"))
        }
        if (store.documents.any { it.id == d.id }) TextButton(onClick = { confirmDelete = true },
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) {
            Icon(Icons.Filled.Delete, null); Spacer(Modifier.width(6.dp)); Text(T("Borrar documento", "Delete document"))
        }
    }
    if (scanError) AlertDialog(onDismissRequest = { scanError = false },
        confirmButton = { TextButton(onClick = { scanError = false }) { Text("OK") } },
        text = { Text(T("No se pudo abrir el escáner. Revisa que Google Play Services esté actualizado, o añade una foto del documento.",
            "Couldn't open the scanner. Make sure Google Play Services is up to date, or add a photo of the document.")) })
    if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false },
        title = { Text(T("¿Borrar este documento?", "Delete this document?")) },
        confirmButton = { TextButton(onClick = { confirmDelete = false; store.documents.firstOrNull { it.id == d.id }?.let { store.delete(it) }; onClose() }) { Text(T("Borrar", "Delete")) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(T("Cancelar", "Cancel")) } })
}

@Composable
private fun DocumentDetail(store: DocStore, d: TravelDocument, onClose: () -> Unit, onEdit: (TravelDocument) -> Unit, onDelete: (TravelDocument) -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    FullDialog(d.displayTitle, onClose, null) {
        Row { TextButton(onClick = { onEdit(d) }) { Text(T("Editar", "Edit")) }; Spacer(Modifier.weight(1f))
            TextButton(onClick = { confirm = true }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) { Text(T("Borrar", "Delete")) } }
        Text(T("Compartir el documento completo (PDF)", "Share the whole document (PDF)"), style = MaterialTheme.typography.titleSmall)
        ShareRow { Sharing.documentPayload(ctx, d, store) }
        Card {
            Text(d.kind.title, style = MaterialTheme.typography.titleMedium)
            if (d.number.isNotBlank()) Row { Text(T("Número", "Number"), Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant); Text(d.number, fontWeight = FontWeight.Bold) }
            d.expiry?.let { Row { Text(T("Vence", "Expires"), Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant); Text(dateText(it, DateFormat.LONG), fontWeight = FontWeight.Bold) } }
        }
        d.files.forEach { f ->
            pages(store, f).forEach { bmp ->
                Image(bmp.asImageBitmap(), null, Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(12.dp)))
            }
            TextButton(onClick = { PickerGuard.active = true; store.share(f) }) { Icon(Icons.Filled.Share, null); Spacer(Modifier.width(6.dp)); Text(T("Compartir", "Share")) }
        }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text(T("¿Borrar este documento?", "Delete this document?")) },
        confirmButton = { TextButton(onClick = { confirm = false; onDelete(d) }) { Text(T("Borrar", "Delete")) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(T("Cancelar", "Cancel")) } })
}

/** Imagen tal cual, o las primeras páginas de un PDF dibujadas como imágenes. */
@Composable
private fun pages(store: DocStore, name: String): List<Bitmap> = remember(name) {
    val f = store.file(name)
    if (!name.endsWith("pdf")) listOfNotNull(BitmapFactory.decodeFile(f.path))
    else runCatching {
        PdfRenderer(ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)).use { r ->
            (0 until minOf(r.pageCount, 10)).map { i ->
                r.openPage(i).use { p ->
                    Bitmap.createBitmap(p.width * 2, p.height * 2, Bitmap.Config.ARGB_8888).also {
                        it.eraseColor(android.graphics.Color.WHITE); p.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            }
        }
    }.getOrDefault(emptyList())
}

@Composable
private fun FileThumb(store: DocStore, name: String, modifier: Modifier) {
    val bmp = pages(store, name).firstOrNull()
    if (bmp != null) Image(bmp.asImageBitmap(), null, modifier.background(Color.White, RoundedCornerShape(6.dp)))
    else Icon(Icons.Filled.Description, null, modifier)
}
