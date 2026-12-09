package rd.ajasociados.travelserd

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Event
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.Relation
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

/**
 * Completa "Datos personales" desde una tarjeta de Contactos (la «Yo» del teléfono o la que elijas)
 * y desde Health Connect (como en iPhone con Contactos y Salud). Si un dato vino de Health Connect, la tarjeta no lo cambia.
 */
object ProfileImport {
    class Result {
        val filled = mutableListOf<String>()
        val contacts = mutableListOf<EmergencyContact>()
        val notes = mutableListOf<String>()
        var photo: ByteArray? = null
    }

    fun canReadContacts(ctx: Context) = ContactBook.canRead(ctx)

    fun summary(r: Result): String {
        val parts = mutableListOf<String>()
        if (r.filled.isNotEmpty()) parts += T("Se completó: ", "Filled in: ") + r.filled.distinct().joinToString(", ") + "."
        if (r.contacts.isNotEmpty()) parts += TF("Contactos de emergencia añadidos desde tus familiares: {0}.",
            "Emergency contacts added from your relatives: {0}.", r.contacts.joinToString(", ") { it.name })
        parts += r.notes
        return if (parts.isEmpty()) T("Tus datos ya estaban al día.", "Your details were already up to date.") else parts.joinToString("\n\n")
    }

    fun digits(s: String) = ContactBook.digits(s)

    /** Campos que trajo Health Connect: la tarjeta de contacto no los cambia. */
    private fun healthFields(ctx: Context): Set<String> =
        ctx.getSharedPreferences("travelserd", Context.MODE_PRIVATE).getStringSet("health.fields", emptySet()).orEmpty()

    private fun rememberHealthFields(ctx: Context, fields: Set<String>) {
        if (fields.isEmpty()) return
        ctx.getSharedPreferences("travelserd", Context.MODE_PRIVATE).edit().putStringSet("health.fields", healthFields(ctx) + fields).apply()
    }

    // ---------- Tarjeta de contacto ----------

    private class Row(val mime: String, val d1: String?, val d2: String?, val d3: String?, val d10: String?, val primary: Boolean)

    private fun rows(ctx: Context, uri: Uri, where: String?, args: Array<String>?): List<Row> =
        ctx.contentResolver.query(uri, arrayOf(ContactsContract.Data.MIMETYPE, "data1", "data2", "data3", "data10", ContactsContract.Data.IS_PRIMARY),
            where, args, null)?.use { c ->
            buildList { while (c.moveToNext()) add(Row(c.getString(0) ?: "", c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getInt(5) != 0)) }
        } ?: emptyList()

    private val profileData: Uri = Uri.withAppendedPath(ContactsContract.Profile.CONTENT_URI, ContactsContract.Contacts.Data.CONTENT_DIRECTORY)

    /** ¿El teléfono tiene tarjeta «Yo» con algo más que el nombre y la foto? */
    fun profileHasDetails(ctx: Context): Boolean = runCatching {
        rows(ctx, profileData, null, null).any { it.mime != StructuredName.CONTENT_ITEM_TYPE && it.mime != ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE }
    }.getOrDefault(false)

    /** Foto del contacto (la grande si está, si no la miniatura). */
    private fun photo(ctx: Context, contactUri: Uri): ByteArray? = runCatching {
        ContactsContract.Contacts.openContactPhotoInputStream(ctx.contentResolver, contactUri, true)?.use { it.readBytes() }
    }.getOrNull()?.takeIf { it.isNotEmpty() }

    /** Copia nombre, teléfono (primero el móvil), correo, cumpleaños, dirección, país y foto de la tarjeta (contactId null = tarjeta «Yo»).
     *  Los familiares de la tarjeta (madre, pareja…) que estén en tus contactos pasan a contactos de emergencia. */
    fun fillFromCard(ctx: Context, contactId: Long?, info: PersonalInfo, existing: List<EmergencyContact>, r: Result): PersonalInfo {
        val data = runCatching {
            if (contactId == null) rows(ctx, profileData, null, null)
            else rows(ctx, ContactsContract.Data.CONTENT_URI, "${ContactsContract.Data.CONTACT_ID} = ?", arrayOf(contactId.toString()))
        }.getOrElse {
            r.notes += T("No pude leer la tarjeta. Revisa que la app tenga permiso de Contactos.", "I couldn't read the card. Check that the app has Contacts permission.")
            return info
        }
        val fromHealth = healthFields(ctx)
        var i = info
        fun set(key: String, v: String?, label: String, get: (PersonalInfo) -> String, put: (PersonalInfo, String) -> PersonalInfo) {
            val t = v?.trim().orEmpty()
            if (key !in fromHealth && t.isNotEmpty() && get(i) != t) { i = put(i, t); r.filled += label }
        }
        fun of(mime: String) = data.filter { it.mime == mime }

        set("fullName", of(StructuredName.CONTENT_ITEM_TYPE).firstOrNull()?.d1, T("nombre", "name"), { it.fullName }) { p, v -> p.copy(fullName = v) }
        val phones = of(Phone.CONTENT_ITEM_TYPE)
        val phone = phones.firstOrNull { it.d2 == Phone.TYPE_MOBILE.toString() } ?: phones.firstOrNull { it.primary } ?: phones.firstOrNull()
        set("phone", phone?.d1, T("teléfono", "phone"), { it.phone }) { p, v -> p.copy(phone = v) }
        val emails = of(Email.CONTENT_ITEM_TYPE)
        set("email", (emails.firstOrNull { it.primary } ?: emails.firstOrNull())?.d1, T("correo", "email"), { it.email }) { p, v -> p.copy(email = v) }
        if ("birthDate" !in fromHealth) of(Event.CONTENT_ITEM_TYPE).firstOrNull { it.d2 == Event.TYPE_BIRTHDAY.toString() }?.d1?.let(::birthday)?.let { b ->
            if (i.birthDate != b) { i = i.copy(birthDate = b); r.filled += T("fecha de nacimiento", "date of birth") }
        }
        of(StructuredPostal.CONTENT_ITEM_TYPE).firstOrNull()?.let { a ->
            set("address", a.d1?.replace("\n", ", "), T("dirección", "address"), { it.address }) { p, v -> p.copy(address = v) }
            if (i.nationality.isBlank()) set("nationality", a.d10, T("país", "country"), { it.nationality }) { p, v -> p.copy(nationality = v) }
        }
        r.contacts += relativesOf(ctx, of(Relation.CONTENT_ITEM_TYPE), existing)
        val photoUri = if (contactId == null) ContactsContract.Profile.CONTENT_URI else ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
        photo(ctx, photoUri)?.let { r.photo = it; r.filled += T("foto", "photo") }
        return i
    }

    /** «1980-05-12», «19800512» o «1980-05-12T00:00:00Z». Sin año («--05-12») no sirve como fecha de nacimiento. */
    private fun birthday(s: String): Long? {
        Regex("""^(\d{4})-?(\d{2})-?(\d{2})""").find(s.trim())?.let { m ->
            val (y, mo, d) = m.destructured
            return runCatching { LocalDate.of(y.toInt(), mo.toInt(), d.toInt()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull()
        }
        return null
    }

    /** Busca en Contactos el teléfono de cada familiar de la tarjeta. */
    private fun relativesOf(ctx: Context, relations: List<Row>, existing: List<EmergencyContact>): List<EmergencyContact> {
        val out = mutableListOf<EmergencyContact>()
        for (rel in relations) {
            val name = rel.d1?.trim().orEmpty()
            if (name.isEmpty()) continue
            val match = runCatching {
                ctx.contentResolver.query(Phone.CONTENT_URI, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER, Phone.TYPE),
                    "${Phone.DISPLAY_NAME} LIKE ?", arrayOf(name), "${Phone.IS_SUPER_PRIMARY} DESC")?.use { c ->
                    var best: Pair<String, String>? = null
                    while (c.moveToNext()) {
                        val p = c.getString(0).orEmpty() to c.getString(1).orEmpty()
                        if (best == null || c.getInt(2) == Phone.TYPE_MOBILE) best = p
                        if (c.getInt(2) == Phone.TYPE_MOBILE) break
                    }
                    best
                }
            }.getOrNull() ?: continue
            val (full, phone) = match
            if (phone.isBlank() || (existing + out).any { digits(it.phone) == digits(phone) }) continue
            out += EmergencyContact(name = full.ifBlank { name }, phone = phone, relation = relationLabel(rel.d2?.toIntOrNull(), rel.d3))
        }
        return out
    }

    private fun relationLabel(type: Int?, custom: String?): String = when (type) {
        Relation.TYPE_MOTHER -> T("Madre", "Mother"); Relation.TYPE_FATHER -> T("Padre", "Father")
        Relation.TYPE_SPOUSE -> T("Cónyuge", "Spouse"); Relation.TYPE_PARTNER, Relation.TYPE_DOMESTIC_PARTNER -> T("Pareja", "Partner")
        Relation.TYPE_CHILD -> T("Hijo/a", "Child"); Relation.TYPE_BROTHER -> T("Hermano", "Brother"); Relation.TYPE_SISTER -> T("Hermana", "Sister")
        Relation.TYPE_PARENT -> T("Padre/madre", "Parent"); Relation.TYPE_FRIEND -> T("Amigo/a", "Friend")
        Relation.TYPE_RELATIVE -> T("Familiar", "Relative"); Relation.TYPE_ASSISTANT -> T("Asistente", "Assistant")
        Relation.TYPE_MANAGER -> T("Jefe/a", "Manager"); Relation.TYPE_REFERRED_BY -> T("Referido por", "Referred by")
        else -> custom.orEmpty()
    }

    // ---------- Automático ----------

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("travelserd", Context.MODE_PRIVATE)

    /** Completar solo al abrir "Mis datos" (se puede apagar). */
    fun autoEnabled(ctx: Context) = prefs(ctx).getBoolean("autofill.auto", true)
    fun setAutoEnabled(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("autofill.auto", on).apply()

    /** La tarjeta propia que eligió el usuario (para volver a leerla sola). */
    fun rememberCard(ctx: Context, id: Long) = prefs(ctx).edit().putLong("card.id", id).apply()
    private fun cardId(ctx: Context) = prefs(ctx).getLong("card.id", -1L).takeIf { it > 0 }
    fun hasCard(ctx: Context) = cardId(ctx) != null || profileHasDetails(ctx)

    /** Números que ya se añadieron solos alguna vez: si el usuario los borra, no vuelven. */
    private fun autoAdded(ctx: Context) = prefs(ctx).getStringSet("auto.added", emptySet()).orEmpty()
    private fun rememberAutoAdded(ctx: Context, phones: List<String>) {
        if (phones.isEmpty()) return
        prefs(ctx).edit().putStringSet("auto.added", autoAdded(ctx) + phones.map { digits(it) }).apply()
    }

    /** Palabra del nombre → parentesco. «Mamá», «Papi», «Mi esposa», «Hermano Luis», «ICE Juan»… */
    private val family: List<Pair<List<String>, () -> String>> = listOf(
        listOf("mama", "mami", "madre", "mom", "mommy", "mother", "mum") to { T("Madre", "Mother") },
        listOf("papa", "papi", "padre", "dad", "daddy", "father") to { T("Padre", "Father") },
        listOf("esposa", "esposo", "wife", "husband", "conyuge") to { T("Cónyuge", "Spouse") },
        listOf("pareja", "novia", "novio", "amor", "partner") to { T("Pareja", "Partner") },
        listOf("hijo", "hija", "son", "daughter") to { T("Hijo/a", "Child") },
        listOf("hermano", "brother") to { T("Hermano", "Brother") },
        listOf("hermana", "sister") to { T("Hermana", "Sister") },
        listOf("abuela", "abuelo", "abu", "grandma", "grandpa", "grandmother", "grandfather") to { T("Familiar", "Relative") },
        listOf("tia", "tio", "aunt", "uncle", "prima", "primo", "cousin") to { T("Familiar", "Relative") },
        listOf("emergencia", "emergencias", "emergency", "ice") to { "" },
    )

    private fun relationOf(name: String): String? {
        val words = ContactBook.fold(name).split(Regex("[^a-z]+")).filter { it.isNotEmpty() }
        return family.firstOrNull { (keys, _) -> words.any { it in keys } }?.second?.invoke()
    }

    /** Contactos de emergencia que se pueden añadir solos: los que se llaman como un familiar (Mamá, Papá, Mi esposa…)
     *  y, si la lista tiene menos de 5, tus favoritos del teléfono. Un número por persona (primero el móvil). */
    fun suggestedContacts(ctx: Context, existing: List<EmergencyContact>): List<EmergencyContact> {
        if (!canReadContacts(ctx)) return emptyList()
        val skip = autoAdded(ctx) + existing.map { digits(it.phone) }
        val mobile = runCatching { Phone.getTypeLabel(ctx.resources, Phone.TYPE_MOBILE, null).toString() }.getOrDefault("")
        val best = ContactBook.phones(ctx).groupBy { it.contactId }.mapValues { (_, ps) -> ps.firstOrNull { it.label == mobile } ?: ps.first() }
        val out = mutableListOf<EmergencyContact>()
        fun take(e: PhoneEntry, relation: String) {
            val d = digits(e.phone)
            if (d.length < 7 || d in skip || out.any { digits(it.phone) == d }) return
            out += EmergencyContact(name = e.name, phone = e.phone, relation = relation)
        }
        best.values.forEach { e -> relationOf(e.name)?.let { take(e, it) } }
        if (existing.size + out.size < 5) {
            val starred = runCatching {
                ctx.contentResolver.query(ContactsContract.Contacts.CONTENT_URI, arrayOf(ContactsContract.Contacts._ID),
                    "${ContactsContract.Contacts.STARRED} = 1", null, null)?.use { c -> buildList { while (c.moveToNext()) add(c.getLong(0)) } }
            }.getOrNull().orEmpty()
            for (id in starred) { if (existing.size + out.size >= 5) break; best[id]?.let { take(it, "") } }
        }
        return out
    }

    /**
     * Lo que se hace solo al abrir "Mis datos", sin preguntar nada: vuelve a leer tu tarjeta (la «Yo» o la que elegiste),
     * añade como contactos de emergencia a tus familiares y favoritos, y lee Health Connect si ya diste permiso.
     * Lo de Health Connect manda sobre la tarjeta.
     */
    suspend fun autoFill(ctx: Context, info: PersonalInfo, existing: List<EmergencyContact>, currentPhoto: ByteArray?): Pair<PersonalInfo, Result> {
        val r = Result()
        var i = info
        val id = cardId(ctx)
        if (canReadContacts(ctx) && (id != null || profileHasDetails(ctx))) {
            i = fillFromCard(ctx, if (profileHasDetails(ctx)) null else id, i, existing, r)
            // La foto solo cuenta como cambio si es distinta.
            if (r.photo != null && currentPhoto != null && r.photo!!.contentEquals(currentPhoto)) { r.photo = null; r.filled.remove(T("foto", "photo")) }
        }
        r.notes.clear()
        val gone = autoAdded(ctx)
        r.contacts.removeAll { digits(it.phone) in gone }
        r.contacts += suggestedContacts(ctx, existing + r.contacts)
        if (healthAvailable(ctx) && missingHealthPermissions(ctx).size < healthPermissions.size) {
            val h = Result()
            i = fillFromHealth(ctx, i, h)
            r.filled += h.filled
        }
        rememberAutoAdded(ctx, r.contacts.map { it.phone })
        return i to r
    }

    // ---------- Health Connect ----------

    val healthPermissions = setOf(HealthPermission.getReadPermission(HeightRecord::class), HealthPermission.getReadPermission(WeightRecord::class))

    fun healthAvailable(ctx: Context) = HealthConnectClient.getSdkStatus(ctx) == HealthConnectClient.SDK_AVAILABLE

    suspend fun missingHealthPermissions(ctx: Context): Set<String> = runCatching {
        healthPermissions - HealthConnectClient.getOrCreate(ctx).permissionController.getGrantedPermissions()
    }.getOrDefault(healthPermissions)

    /** Lee la estatura y el peso más recientes. Lo que trae Health Connect manda sobre lo que haya. */
    suspend fun fillFromHealth(ctx: Context, info: PersonalInfo, r: Result): PersonalInfo {
        val client = runCatching { HealthConnectClient.getOrCreate(ctx) }.getOrElse {
            r.notes += T("Health Connect no está disponible en este teléfono.", "Health Connect isn't available on this phone."); return info
        }
        val granted = runCatching { client.permissionController.getGrantedPermissions() }.getOrDefault(emptySet())
        if (granted.intersect(healthPermissions).isEmpty()) {
            r.notes += T("La app no tiene permiso para leer Health Connect. Puedes darlo en Ajustes › Seguridad y privacidad › Privacidad › Health Connect.",
                "The app doesn't have permission to read Health Connect. You can allow it in Settings › Security & privacy › Privacy › Health Connect.")
            return info
        }
        var i = info
        val got = mutableSetOf<String>()
        val range = TimeRangeFilter.before(Instant.now())
        runCatching {
            client.readRecords(ReadRecordsRequest(HeightRecord::class, range, ascendingOrder = false, pageSize = 1)).records.firstOrNull()
        }.getOrNull()?.let { h ->
            val v = String.format(Locale.US, "%.0f cm", h.height.inMeters * 100)
            got += "height"
            if (i.height != v) { i = i.copy(height = v); r.filled += T("estatura", "height") }
        }
        runCatching {
            client.readRecords(ReadRecordsRequest(WeightRecord::class, range, ascendingOrder = false, pageSize = 1)).records.firstOrNull()
        }.getOrNull()?.let { w ->
            val kg = w.weight.inKilograms
            val v = String.format(Locale.US, "%.1f kg (%.0f lb)", kg, kg * 2.20462)
            got += "weight"
            if (i.weight != v) { i = i.copy(weight = v); r.filled += T("peso", "weight") }
        }
        rememberHealthFields(ctx, got)
        if (got.isEmpty())
            r.notes += T("Health Connect no tiene tu estatura ni tu peso. Las apps de salud (Fit, Samsung Health, tu báscula…) los guardan ahí si les das permiso.",
                "Health Connect has no height or weight for you. Health apps (Fit, Samsung Health, your scale…) save them there if you allow it.")
        return i
    }
}
