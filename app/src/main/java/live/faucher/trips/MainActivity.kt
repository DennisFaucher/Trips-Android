package live.faucher.trips

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.*
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    private fun openTripFrom(i: android.content.Intent?) {
        i?.getStringExtra("trip_id")?.let { vm.selectedTripId = it; i.removeExtra("trip_id") }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        openTripFrom(intent)
        vm.refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openTripFrom(intent)
        setContent { TripsTheme { Surface(Modifier.fillMaxSize(), color = Pwa.bg) { Root(vm) } } }
    }
}

// ---- time helpers ---------------------------------------------------------
private fun parseInstant(iso: String?): Instant? = iso?.let {
    try { Instant.parse(it) } catch (_: Exception) { try { OffsetDateTime.parse(it).toInstant() } catch (_: Exception) { null } }
}
private fun zone(tz: String?): ZoneId = try { ZoneId.of(tz) } catch (_: Exception) { ZoneId.systemDefault() }
private fun fmtIn(iso: String?, tz: String?, pattern: String): String? =
    parseInstant(iso)?.let { DateTimeFormatter.ofPattern(pattern).withZone(zone(tz)).format(it) }

private val dayFmt = DateTimeFormatter.ofPattern("EEE MMM d")
private val dayTimeFmt = DateTimeFormatter.ofPattern("EEE MMM d, h:mm a")
/** Format a naive local value: "2026-12-09" or "2026-12-09T09:20". */
private fun fmtLocal(v: String?): String? {
    if (v.isNullOrBlank()) return null
    return try {
        if (v.length <= 10) LocalDate.parse(v).format(dayFmt) else LocalDateTime.parse(v).format(dayTimeFmt)
    } catch (_: Exception) { v }
}
private fun placeName(s: String?) = s?.substringBefore(" — ")
private fun dateRange(a: String, b: String): String {
    fun p(s: String) = try { LocalDate.parse(s).format(DateTimeFormatter.ofPattern("MMM d, yyyy")) } catch (_: Exception) { s }
    return if (a.isEmpty() && b.isEmpty()) "" else "${p(a)} – ${p(b)}"
}

@Composable
fun Root(vm: MainViewModel) {
    val askPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(vm.loggedIn) {
        if (vm.loggedIn && Build.VERSION.SDK_INT >= 33) askPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    LaunchedEffect(vm.loggedIn) { while (vm.loggedIn) { delay(60_000); vm.refresh() } }
    when {
        !vm.loggedIn -> LoginScreen(vm)
        vm.selectedTripId != null -> TripScreen(vm)
        else -> TripListScreen(vm)
    }
}

@Composable
fun LoginScreen(vm: MainViewModel) {
    var server by remember { mutableStateOf(vm.savedServer) }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        PwaTopBar("✈ Travel Planner", serifCaps = true)
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
            Panel(Modifier.fillMaxWidth(), accentTop = true) {
                Eyebrow("Your journeys, at a glance")
                Text("Sign in", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    server, { server = it }, label = { Text("Server (https://trips.example.com)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(user, { user = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    pass, { pass = it }, label = { Text("Password") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
                PrimaryButton(if (vm.loading) "Signing in…" else "Sign in", enabled = !vm.loading && server.isNotBlank() && user.isNotBlank() && pass.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { vm.login(server, user, pass) }
                vm.error?.let { Spacer(Modifier.height(12.dp)); Text(it, color = Pwa.red) }
            }
        }
    }
}

@Composable
fun ErrorBar(vm: MainViewModel) {
    vm.error?.let {
        Row(
            Modifier.fillMaxWidth().background(Color(0xFFF1DCD4)).padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(it, color = Color(0xFF7F1A14), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            GhostButton("Dismiss") { vm.clearError() }
        }
    }
}

@Composable
private fun TabButton(label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.clickable(onClick = onClick).background(if (selected) Pwa.panel else Color.Transparent).padding(top = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, fontWeight = FontWeight.Bold, color = if (selected) Pwa.accent else Pwa.muted, modifier = Modifier.padding(horizontal = 18.dp))
        Spacer(Modifier.height(8.dp))
        Box(Modifier.width(IntrinsicSize.Max).fillMaxWidth().height(3.dp).background(if (selected) Pwa.accent else Color.Transparent))
    }
}

@Composable
fun TripListScreen(vm: MainViewModel) {
    var adding by remember { mutableStateOf(false) }
    val snap = vm.snapshot
    val trips = if (vm.showArchived) snap?.archived.orEmpty() else snap?.trips.orEmpty()
    val unassigned = snap?.flights.orEmpty().filter { it.tripId == null }
    Scaffold(
        containerColor = Pwa.bg,
        topBar = {
            PwaTopBar("✈ Travel Planner", serifCaps = true, actions = {
                BarButton("Refresh") { vm.refresh() }
                BarButton("Sign out") { vm.logout() }
            })
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true }, containerColor = Pwa.accent, contentColor = Pwa.cream,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(3.dp),
            ) { Text("+ NEW TRIP", style = MaterialTheme.typography.labelMedium) }
        },
    ) { pad ->
        Column(Modifier.padding(pad)) {
            if (vm.loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Pwa.accent, trackColor = Pwa.panel2)
            ErrorBar(vm)
            LazyColumn(contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    Eyebrow("Your journeys, at a glance")
                    Text("Trips & itinerary", style = MaterialTheme.typography.headlineLarge)
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Pwa.border))
                    Row(Modifier.padding(top = 12.dp)) {
                        TabButton("Active", !vm.showArchived) { vm.showArchived = false }
                        TabButton("Archive", vm.showArchived) { vm.showArchived = true }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Pwa.border))
                }
                if (trips.isEmpty() && !vm.loading) item {
                    Text(
                        if (vm.showArchived) "No archived trips yet. Trips are archived after their end date."
                        else "No active trips. Create one, then add the details of your itinerary.",
                        color = Pwa.muted, modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    )
                }
                items(trips, key = { it.id }) { trip ->
                    Panel(Modifier.fillMaxWidth().clickable { vm.selectedTripId = trip.id }, accentTop = true) {
                        Text(trip.name, style = MaterialTheme.typography.titleLarge)
                        if (trip.destination.isNotEmpty()) Text(trip.destination, color = Pwa.muted)
                        val range = dateRange(trip.startDate, trip.endDate)
                        if (range.isNotEmpty()) Text(range, style = MaterialTheme.typography.bodySmall, color = Pwa.muted)
                        Spacer(Modifier.height(8.dp))
                        // Item type tags give a quick summary of what's in the trip.
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            trip.items.map { itemType(it.type)?.label ?: it.type }.groupingBy { it }.eachCount().entries.take(4).forEach { (k, n) ->
                                TypeTag(if (n > 1) "$k ×$n" else k)
                            }
                        }
                    }
                }
                if (unassigned.isNotEmpty() && !vm.showArchived) {
                    item { SectionHeading("Unassigned flights") }
                    items(unassigned, key = { it.id }) { f ->
                        Panel(Modifier.fillMaxWidth(), accentTop = true) { FlightBody(f, onRefresh = { vm.refreshFlight(f.id) }, onEdit = null) }
                    }
                }
            }
        }
    }
    if (adding) AddTripDialog(onDismiss = { adding = false }) { n, d, s, e -> vm.addTrip(n, d, s, e); adding = false }
}

@Composable
fun AddTripDialog(onDismiss: () -> Unit, onSave: (String, String, String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var dest by remember { mutableStateOf("") }
    var start by remember { mutableStateOf("") }
    var end by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New trip") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(dest, { dest = it }, label = { Text("Destination") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                PickerField("From", start, false) { start = it }
                PickerField("To", end, false) { end = it }
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(name, dest, start, end) }) { Text("Create trip") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun TripScreen(vm: MainViewModel) {
    val snap = vm.snapshot
    val trip = (snap?.trips.orEmpty() + snap?.archived.orEmpty()).firstOrNull { it.id == vm.selectedTripId }
    BackHandler { vm.selectedTripId = null }
    if (trip == null) {
        // Snapshot still loading (e.g. opened from a notification): wait rather than bounce back.
        if (snap != null) vm.selectedTripId = null
        return
    }
    var choosing by remember { mutableStateOf(false) }
    var newType by remember { mutableStateOf<ItemType?>(null) }
    var editing by remember { mutableStateOf<TripItem?>(null) }
    var editingTrip by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val flights = snap?.flights.orEmpty().associateBy { it.id }
    Scaffold(
        containerColor = Pwa.bg,
        topBar = {
            PwaTopBar(trip.name,
                navigation = { BarButton("‹ Back") { vm.selectedTripId = null } },
                actions = { BarButton("Edit") { editingTrip = true }; BarButton("Delete") { confirmDelete = true } })
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { choosing = true }, containerColor = Pwa.accent, contentColor = Pwa.cream,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(3.dp),
            ) { Text("+ ADD ITEM", style = MaterialTheme.typography.labelMedium) }
        },
    ) { pad ->
        Column(Modifier.padding(pad)) {
            if (vm.loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Pwa.accent, trackColor = Pwa.panel2)
            ErrorBar(vm)
            LazyColumn(contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 96.dp)) {
                item {
                    Panel(Modifier.fillMaxWidth(), accentTop = true) {
                        Text(trip.name, style = MaterialTheme.typography.titleLarge)
                        if (trip.destination.isNotEmpty()) Text(trip.destination, color = Pwa.muted)
                        val range = dateRange(trip.startDate, trip.endDate)
                        if (range.isNotEmpty()) Text(range, style = MaterialTheme.typography.bodySmall, color = Pwa.muted)
                        if (trip.notes.isNotEmpty()) { Spacer(Modifier.height(6.dp)); Text(trip.notes, style = MaterialTheme.typography.bodySmall, color = Pwa.muted) }
                        if (trip.items.isEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            Text("No itinerary yet. Tap + Add item.", color = Pwa.muted)
                        }
                        trip.items.forEach { item ->
                            Spacer(Modifier.height(12.dp)); DottedDivider(); Spacer(Modifier.height(12.dp))
                            val flight = item.linkedFlightId?.let { flights[it] }
                            Row {
                                TypeTag(typeLabel(item.type), Modifier.width(64.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    if (item.type == "flight" && flight != null) FlightBody(flight, onRefresh = { vm.refreshFlight(flight.id) }, onEdit = { editing = item })
                                    else ItemBody(item, onEdit = { editing = item })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (choosing) TypeChooserDialog(onDismiss = { choosing = false }) { choosing = false; newType = it }
    newType?.let { t ->
        ItemFormDialog(t, null, onDismiss = { newType = null }, onDelete = null,
            onSave = { vm.addItem(trip.id, t.key, it); newType = null },
            search = { vm.searchStations(it) })
    }
    editing?.let { item ->
        val t = itemType(item.type)
        // The linked flight's CC is authoritative (it may have been changed from the web app).
        val shown = if (item.type == "flight") {
            val cc = item.linkedFlightId?.let { flights[it]?.cc } ?: item.fields["cc"].orEmpty()
            item.copy(fields = item.fields + ("cc" to cc))
        } else item
        if (t != null) ItemFormDialog(t, shown, onDismiss = { editing = null },
            onSave = { vm.updateItem(trip.id, item.id, t.key, it); editing = null },
            onDelete = { vm.deleteItem(trip.id, item.id); editing = null },
            search = { vm.searchStations(it) })
        else editing = null
    }
    if (editingTrip) EditTripDialog(trip, onDismiss = { editingTrip = false }) { n, d, s, e, notes ->
        vm.updateTrip(trip.id, n, d, s, e, notes); editingTrip = false
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete trip?") },
        text = { Text("Tracked flights are kept and become unassigned.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; vm.deleteTrip(trip.id) }) { Text("Delete", color = Pwa.red) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
    )
}

private fun typeLabel(t: String) = when (t) {
    "amtrak", "train" -> "Train"; "rental_car" -> "Car"; "restaurant" -> "Dining"; else -> t.replace('_', ' ')
}

// ---- flights --------------------------------------------------------------
private fun hhmm(mins: Long) = "%d:%02d".format(mins / 60, mins % 60)

private fun delta(sched: String?, est: String?): Pair<String, Color>? {
    val s = parseInstant(sched) ?: return null
    val e = parseInstant(est) ?: return null
    val mins = Duration.between(s, e).toMinutes()
    return when {
        mins >= 5 -> "+${hhmm(mins)}" to Color(0xFF80520D)
        mins <= -5 -> "-${hhmm(-mins)}" to Color(0xFF3C5C35)
        else -> null
    }
}

@Composable
fun FlightBody(f: Flight, onRefresh: () -> Unit, onEdit: (() -> Unit)?) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(f.ident, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            f.airline?.let { Text("  $it", color = Pwa.muted, fontSize = 13.sp) }
            Spacer(Modifier.weight(1f))
            Text("${f.origin?.label ?: "—"} → ${f.destination?.label ?: "—"}", color = Pwa.muted)
        }
        val status = f.status.orEmpty().lowercase()
        when {
            f.cancelled -> Badge("Cancelled", BadgeKind.BAD)
            f.diverted -> Badge("Diverted", BadgeKind.BAD)
            f.actualIn != null || "arriv" in status || "landed" in status -> Badge(f.status ?: "Arrived", BadgeKind.DONE)
            f.actualOut != null || "en route" in status || "airborne" in status -> Badge(f.status ?: "En route", BadgeKind.ACTIVE)
            delta(f.scheduledOut, f.estimatedOut)?.first?.startsWith("+") == true -> Badge("Delayed", BadgeKind.WARN)
            else -> Badge(f.status ?: "Pending", BadgeKind.SCHEDULED)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Endpoint("Departs", f.origin, f.departure, f.scheduledOut, f.estimatedOut ?: f.actualOut, f.terminalOrigin, f.gateOrigin, Modifier.weight(1f))
            Endpoint("Arrives", f.destination, f.arrival, f.scheduledIn, f.estimatedIn ?: f.actualIn, f.terminalDest, f.gateDest, Modifier.weight(1f))
        }
        f.error?.let { Text(it, color = Color(0xFF8B2018), style = MaterialTheme.typography.bodySmall) }
        f.cc?.let { Text("CC: $it", style = MaterialTheme.typography.bodySmall, color = Pwa.muted) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                f.lastFetched?.let { "Updated ${fmtIn(it, null, "h:mm a")}" } ?: "Not yet updated",
                style = MaterialTheme.typography.bodySmall, color = Pwa.muted, modifier = Modifier.weight(1f),
            )
            GhostButton("Refresh", onRefresh)
            onEdit?.let { GhostButton("Edit", it) }
        }
    }
}

@Composable
private fun Endpoint(
    label: String, airport: Airport?, best: String?, sched: String?, est: String?,
    terminal: String?, gate: String?, modifier: Modifier,
) {
    val tz = airport?.tz
    Column(modifier) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Pwa.border))
        Spacer(Modifier.height(6.dp))
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Pwa.muted)
        Text(listOfNotNull(airport?.label, airport?.city).joinToString(" · "), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Text(fmtIn(best, tz, "h:mm a") ?: "—", fontSize = 24.sp)
        fmtIn(best, tz, "EEE MMM d")?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Pwa.muted) }
        val d = delta(sched, est)
        if (d != null) Text(d.first, color = d.second, style = MaterialTheme.typography.bodySmall)
        else if (sched != null) Text("Sched ${fmtIn(sched, tz, "h:mm a")}", style = MaterialTheme.typography.bodySmall, color = Pwa.muted)
        val meta = listOfNotNull(terminal?.let { "Terminal $it" }, gate?.let { "Gate $it" }).joinToString(" · ")
        if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodySmall)
    }
}

// ---- other items ----------------------------------------------------------
@Composable
private fun Line(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Row {
        Text("$label  ", style = MaterialTheme.typography.bodySmall, color = Pwa.muted)
        Text(value, style = MaterialTheme.typography.bodySmall, color = Pwa.text, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ItemBody(item: TripItem, onEdit: () -> Unit) {
    val f = item.fields
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(item.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            GhostButton("Edit", onEdit)
        }
        when (item.type) {
            "hotel" -> { Line("Check in", fmtLocal(f["check_in"])); Line("Check out", fmtLocal(f["check_out"])); Line("Address", f["address"]); Line("Phone", f["phone"]) }
            "amtrak", "train" -> {
                Line("Train", f["train_number"])
                Line("From", placeName(f["depart_from"])); Line("Departs", fmtLocal(f["departure_at"]))
                Line("To", placeName(f["arrive_at"])); Line("Arrives", fmtLocal(f["arrival_at"]))
                item.train?.let { t ->
                    val text = if (t.cancelled) "Cancelled" else listOfNotNull(
                        t.arrivalStatus, t.arrival?.let { "($it)" } ?: t.departure?.let { "(dep. $it)" }
                    ).joinToString(" ")
                    if (text.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Row(Modifier.fillMaxWidth().background(Pwa.panel2).padding(horizontal = 10.dp, vertical = 8.dp)) {
                            Box(Modifier.width(3.dp).height(36.dp).background(Pwa.blue))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(text, fontWeight = FontWeight.SemiBold, color = if (t.cancelled) Pwa.red else Pwa.blue)
                                t.location?.let { Text("Last seen $it", style = MaterialTheme.typography.bodySmall, color = Pwa.muted) }
                            }
                        }
                    }
                }
            }
            "rental_car" -> { Line("Pickup", fmtLocal(f["pickup_at"])); Line("At", f["pickup_location"]); Line("Return", fmtLocal(f["return_at"])); Line("At", f["return_location"]); Line("Phone", f["phone"]) }
            "activity" -> { Line("Provider", f["provider"]); Line("Start", fmtLocal(f["start_at"])); Line("End", fmtLocal(f["end_at"])); Line("Where", f["location"]) }
            "restaurant" -> { Line("Reservation", fmtLocal(f["reservation_at"])); Line("Where", f["location"]); Line("Phone", f["phone"]) }
            else -> { Line("Start", fmtLocal(f["start_at"])); Line("End", fmtLocal(f["end_at"])); Line("Where", f["location"]) }
        }
        Line("Confirmation", f["confirmation"])
        Line("Link", f["url"])
        f["notes"]?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}
