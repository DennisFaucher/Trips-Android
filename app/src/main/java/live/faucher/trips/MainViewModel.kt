package live.faucher.trips

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val tripsApp = app as TripsApp
    private val api = tripsApp.api
    private val store = tripsApp.store

    var loggedIn by mutableStateOf(store.token != null)
    var snapshot by mutableStateOf<Snapshot?>(null)
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var selectedTripId by mutableStateOf<String?>(null)
    var showArchived by mutableStateOf(false)

    init {
        api.onUnauthorized = { loggedIn = false; snapshot = null }
        if (loggedIn) refresh()
    }

    private fun run(block: suspend () -> Unit) {
        viewModelScope.launch {
            loading = true
            try { block(); error = null } catch (e: ApiException) { error = e.message } catch (e: Exception) { error = e.message ?: "Something went wrong" }
            loading = false
        }
    }

    fun refresh() = run { snapshot = api.snapshot(); syncPush() }

    val savedServer: String get() = store.serverUrl ?: BuildConfig.DEFAULT_SERVER

    fun login(server: String, user: String, pass: String) = run {
        api.login(server, user.trim(), pass)
        loggedIn = true
        snapshot = api.snapshot()
        syncPush()
    }

    fun logout() = run {
        api.logout()
        loggedIn = false; snapshot = null; selectedTripId = null
    }

    fun addTrip(name: String, dest: String, start: String, end: String) = run {
        api.addTrip(name, dest, start, end); snapshot = api.snapshot()
    }

    fun deleteTrip(id: String) = run {
        api.deleteTrip(id); selectedTripId = null; snapshot = api.snapshot()
    }

    fun updateTrip(id: String, name: String, dest: String, start: String, end: String, notes: String) = run {
        api.updateTrip(id, name, dest, start, end, notes); snapshot = api.snapshot()
    }

    fun addItem(tripId: String, type: String, fields: Map<String, String>) = run {
        api.addItem(tripId, type, fields); snapshot = api.snapshot()
    }

    fun updateItem(tripId: String, itemId: String, type: String, fields: Map<String, String>) = run {
        api.updateItem(tripId, itemId, type, fields); snapshot = api.snapshot()
    }

    fun deleteItem(tripId: String, itemId: String) = run {
        api.deleteItem(tripId, itemId); snapshot = api.snapshot()
    }

    fun refreshFlight(id: String) = run { api.refreshFlight(id); snapshot = api.snapshot() }

    /** Station autocomplete for Amtrak items; callers handle failures themselves. */
    suspend fun searchStations(query: String): List<Station> = api.searchStations(query)

    fun clearError() { error = null }

    /** Make sure the server has this phone's current FCM token. */
    private suspend fun syncPush() {
        try {
            val token = store.pendingFcm ?: FirebaseMessaging.getInstance().token.await()
            api.registerDevice(token)
            store.pendingFcm = null
        } catch (_: Exception) { /* push is optional; don't block the UI */ }
    }
}
