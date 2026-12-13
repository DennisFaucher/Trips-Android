package live.faucher.trips

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

enum class Kind { TEXT, DATE, DATETIME, NOTES, STATION }
/** idKey: for STATION fields, the key that stores the picked station's ID. */
data class Field(val key: String, val label: String, val kind: Kind = Kind.TEXT, val idKey: String? = null)
data class ItemType(val key: String, val label: String, val fields: List<Field>)

val ITEM_TYPES = listOf(
    ItemType("flight", "Flight", listOf(
        Field("flight_number", "Flight number (e.g. DL123)"), Field("flight_date", "Date", Kind.DATE),
        Field("cc", "CC (comma separated emails)"),
    )),
    ItemType("amtrak", "Train (Amtrak)", listOf(
        Field("name", "Name (e.g. Acela 2152)"), Field("train_number", "Train number"),
        Field("depart_from", "From", Kind.STATION, "depart_from_id"), Field("departure_at", "Departs", Kind.DATETIME),
        Field("arrive_at", "To", Kind.STATION, "arrive_at_id"), Field("arrival_at", "Arrives", Kind.DATETIME),
        Field("confirmation", "Confirmation"), Field("url", "Link"), Field("notes", "Notes", Kind.NOTES),
    )),
    ItemType("hotel", "Hotel", listOf(
        Field("name", "Name"), Field("check_in", "Check in", Kind.DATE), Field("check_out", "Check out", Kind.DATE),
        Field("address", "Address"), Field("phone", "Phone"), Field("confirmation", "Confirmation"),
        Field("url", "Link"), Field("notes", "Notes", Kind.NOTES),
    )),
    ItemType("rental_car", "Rental car", listOf(
        Field("name", "Name"), Field("pickup_at", "Pickup", Kind.DATETIME), Field("pickup_location", "Pickup location"),
        Field("return_at", "Return", Kind.DATETIME), Field("return_location", "Return location"),
        Field("phone", "Phone"), Field("confirmation", "Confirmation"), Field("url", "Link"), Field("notes", "Notes", Kind.NOTES),
    )),
    ItemType("activity", "Activity", listOf(
        Field("name", "Name"), Field("provider", "Provider"), Field("start_at", "Start", Kind.DATETIME),
        Field("end_at", "End", Kind.DATETIME), Field("location", "Location"),
        Field("confirmation", "Confirmation"), Field("url", "Link"), Field("notes", "Notes", Kind.NOTES),
    )),
    ItemType("restaurant", "Restaurant", listOf(
        Field("name", "Name"), Field("reservation_at", "Reservation", Kind.DATETIME), Field("location", "Location"),
        Field("phone", "Phone"), Field("confirmation", "Confirmation"), Field("url", "Link"), Field("notes", "Notes", Kind.NOTES),
    )),
    ItemType("other", "Other", listOf(
        Field("name", "Name"), Field("start_at", "Start", Kind.DATETIME), Field("end_at", "End", Kind.DATETIME),
        Field("location", "Location"), Field("confirmation", "Confirmation"), Field("url", "Link"), Field("notes", "Notes", Kind.NOTES),
    )),
)

fun itemType(key: String) = ITEM_TYPES.firstOrNull { it.key == (if (key == "train") "amtrak" else key) }

@Composable
fun TypeChooserDialog(onDismiss: () -> Unit, onPick: (ItemType) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to itinerary") },
        text = {
            Column {
                ITEM_TYPES.forEach { t ->
                    Text(t.label, style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.fillMaxWidth().clickable { onPick(t) }.padding(vertical = 12.dp))
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Add (existing == null) or edit an itinerary item. */
@Composable
fun ItemFormDialog(
    type: ItemType,
    existing: TripItem?,
    onDismiss: () -> Unit,
    onSave: (Map<String, String>) -> Unit,
    onDelete: (() -> Unit)?,
    search: suspend (String) -> List<Station> = { emptyList() },
) {
    val values = remember {
        mutableStateMapOf<String, String>().apply {
            type.fields.forEach { fld ->
                put(fld.key, existing?.fields?.get(fld.key).orEmpty())
                fld.idKey?.let { put(it, existing?.fields?.get(it).orEmpty()) }
            }
        }
    }
    val required = if (type.key == "flight") "flight_number" else "name"
    var confirmDelete by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text((if (existing == null) "Add " else "Edit ") + type.label.lowercase()) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                type.fields.forEach { f ->
                    val v = values[f.key].orEmpty()
                    when (f.kind) {
                        Kind.DATE, Kind.DATETIME -> PickerField(f.label, v, f.kind == Kind.DATETIME) { values[f.key] = it }
                        Kind.STATION -> StationField(
                            f.label, v,
                            onText = { values[f.key] = it; f.idKey?.let { k -> values[k] = "" } },
                            onPick = { s -> values[f.key] = s.label; f.idKey?.let { k -> values[k] = s.id } },
                            search = search,
                        )
                        Kind.NOTES -> OutlinedTextField(v, { values[f.key] = it }, label = { Text(f.label) }, minLines = 2, modifier = Modifier.fillMaxWidth())
                        Kind.TEXT -> OutlinedTextField(
                            if (f.key == "flight_number") v.uppercase() else v,
                            { values[f.key] = it }, label = { Text(f.label) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                if (onDelete != null) {
                    TextButton(onClick = { confirmDelete = true }) { Text("Delete item", color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = values[required].orEmpty().isNotBlank() &&
                    (type.key != "flight" || (values["flight_date"].orEmpty().length == 10 && validCc(values["cc"].orEmpty()))),
                onClick = { onSave(values.toMap()) },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete this item?") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete?.invoke() }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickerField(label: String, value: String, withTime: Boolean, onChange: (String) -> Unit) {
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var pickedDate by remember { mutableStateOf<LocalDate?>(null) }
    val current = remember(value) {
        try { if (value.length <= 10) LocalDate.parse(value).atStartOfDay() else LocalDateTime.parse(value) } catch (_: Exception) { null }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            OutlinedTextField(value.replace('T', ' '), {}, readOnly = true, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Box(Modifier.matchParentSize().clickable { showDate = true })
        }
        if (value.isNotEmpty()) TextButton(onClick = { onChange("") }) { Text("✕") }
    }
    if (showDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (current?.toLocalDate() ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    showDate = false
                    state.selectedDateMillis?.let { ms ->
                        val d = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        if (withTime) { pickedDate = d; showTime = true } else onChange(d.toString())
                    }
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
    if (showTime) {
        val t = current?.toLocalTime() ?: LocalTime.of(9, 0)
        val ts = rememberTimePickerState(initialHour = t.hour, initialMinute = t.minute, is24Hour = false)
        AlertDialog(
            onDismissRequest = { showTime = false },
            text = { TimePicker(ts) },
            confirmButton = {
                TextButton(onClick = {
                    showTime = false
                    pickedDate?.let { onChange(LocalDateTime.of(it, LocalTime.of(ts.hour, ts.minute)).toString()) }
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showTime = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun EditTripDialog(trip: Trip, onDismiss: () -> Unit, onSave: (String, String, String, String, String) -> Unit) {
    var name by remember { mutableStateOf(trip.name) }
    var dest by remember { mutableStateOf(trip.destination) }
    var start by remember { mutableStateOf(trip.startDate) }
    var end by remember { mutableStateOf(trip.endDate) }
    var notes by remember { mutableStateOf(trip.notes) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit trip") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(dest, { dest = it }, label = { Text("Destination") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                PickerField("Start", start, false) { start = it }
                PickerField("End", end, false) { end = it }
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(name, dest, start, end, notes) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Text field with server-backed station suggestions. Typing clears the stored station ID. */
@Composable
fun StationField(
    label: String,
    text: String,
    onText: (String) -> Unit,
    onPick: (Station) -> Unit,
    search: suspend (String) -> List<Station>,
) {
    var touched by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<Station>>(emptyList()) }
    var note by remember { mutableStateOf<String?>(null) }
    var searching by remember { mutableStateOf(false) }
    LaunchedEffect(text) {
        if (!touched) return@LaunchedEffect
        val q = text.trim()
        if (q.length < 2) { results = emptyList(); note = null; return@LaunchedEffect }
        delay(300)
        searching = true
        try {
            results = search(q)
            note = if (results.isEmpty()) "No matches. You can keep this as a manual entry." else null
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } catch (e: Exception) {
            results = emptyList()
            note = "Station search is unavailable. You can enter the station manually."
        } finally {
            searching = false
        }
    }
    Column {
        OutlinedTextField(
            text, { touched = true; onText(it) }, label = { Text(label) }, singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (searching) Text("Searching stations…", style = MaterialTheme.typography.bodySmall, color = Pwa.muted, modifier = Modifier.padding(top = 4.dp))
        results.forEach { s ->
            Column(
                Modifier.fillMaxWidth().background(Pwa.panel2).clickable {
                    touched = false; results = emptyList(); note = null; onPick(s)
                }.padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Text(s.name, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                val where = listOf(s.region, s.country).filter { it.isNotBlank() }.joinToString(", ")
                if (where.isNotEmpty()) Text(where, style = MaterialTheme.typography.bodySmall, color = Pwa.muted)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Pwa.border.copy(alpha = 0.3f)))
        }
        note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Pwa.muted, modifier = Modifier.padding(top = 4.dp)) }
    }
}

private val EMAIL_RE = Regex("[^\\s@,]+@[^\\s@,]+\\.[^\\s@,]+")

/** Mirrors the server: blank, or up to 20 comma-separated email addresses. */
fun validCc(cc: String): Boolean {
    if (cc.isBlank()) return true
    val parts = cc.split(",").map { it.trim() }
    return parts.size <= 20 && parts.all { EMAIL_RE.matches(it) }
}
