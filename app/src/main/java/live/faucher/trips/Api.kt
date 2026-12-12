package live.faucher.trips

import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class ApiException(val code: Int, message: String) : Exception(message)

class Api(private val store: SecureStore) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
    private val json = "application/json".toMediaType()

    /** Called when the server rejects our token (revoked / account removed). */
    var onUnauthorized: () -> Unit = {}

    private suspend fun call(
        method: String,
        path: String,
        body: JSONObject? = null,
        authed: Boolean = true,
        base: String? = store.serverUrl ?: BuildConfig.DEFAULT_SERVER.ifBlank { null },
    ): JSONObject = withContext(Dispatchers.IO) {
        if (base.isNullOrBlank()) throw ApiException(0, "Set the server address first")
        val builder = Request.Builder().url(base + path)
        if (authed) store.token?.let { builder.header("Authorization", "Bearer $it") }
        builder.method(method, body?.toString()?.toRequestBody(json) ?: if (method == "GET") null else "{}".toRequestBody(json))
        try {
            http.newCall(builder.build()).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                val obj = try { JSONObject(text) } catch (_: Exception) { JSONObject() }
                if (!resp.isSuccessful) {
                    if (resp.code == 401 && authed) onUnauthorized()
                    throw ApiException(resp.code, obj.optString("error").ifEmpty { "HTTP ${resp.code}" })
                }
                obj
            }
        } catch (e: java.io.IOException) {
            throw ApiException(0, "Can't reach the server")
        }
    }

    suspend fun login(server: String, username: String, password: String): String {
        val base = normalizeServer(server)
        val r = call(
            "POST", "/api/token",
            JSONObject().put("username", username).put("password", password)
                .put("device", "${Build.MANUFACTURER} ${Build.MODEL}"),
            authed = false,
            base = base,
        )
        store.serverUrl = base
        store.token = r.getString("token")
        store.user = r.optString("user", username)
        return store.user!!
    }

    suspend fun logout() {
        try { call("DELETE", "/api/token") } catch (_: Exception) {}
        store.token = null
        store.user = null
    }

    suspend fun snapshot(): Snapshot {
        val t = call("GET", "/api/trips")
        val f = call("GET", "/api/flights")
        fun trips(k: String) = t.optJSONArray(k)?.let { a -> (0 until a.length()).map { Trip.from(a.getJSONObject(it)) } } ?: emptyList()
        val fl = f.optJSONArray("flights")?.let { a -> (0 until a.length()).map { Flight.from(a.getJSONObject(it)) } } ?: emptyList()
        return Snapshot(trips("trips"), trips("archived_trips"), fl)
    }

    suspend fun addTrip(name: String, destination: String, start: String, end: String) {
        call("POST", "/api/trips", JSONObject().put("name", name).put("destination", destination)
            .put("start_date", start).put("end_date", end))
    }

    suspend fun deleteTrip(id: String) { call("DELETE", "/api/trips/$id") }

    suspend fun updateTrip(id: String, name: String, dest: String, start: String, end: String, notes: String) {
        call("PATCH", "/api/trips/$id", JSONObject().put("name", name).put("destination", dest)
            .put("start_date", start).put("end_date", end).put("notes", notes))
    }

    private fun itemBody(type: String, fields: Map<String, String>) =
        JSONObject().put("type", type).also { o -> fields.forEach { (k, v) -> o.put(k, v.trim()) } }

    suspend fun addItem(tripId: String, type: String, fields: Map<String, String>) {
        call("POST", "/api/trips/$tripId/items", itemBody(type, fields))
    }

    suspend fun updateItem(tripId: String, itemId: String, type: String, fields: Map<String, String>) {
        call("PUT", "/api/trips/$tripId/items/$itemId", itemBody(type, fields))
    }

    suspend fun searchStations(query: String): List<Station> {
        val r = call("GET", "/api/stations/search?q=" + java.net.URLEncoder.encode(query, "UTF-8"))
        val arr = r.optJSONArray("stations") ?: return emptyList()
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Station(o.optString("id"), o.optString("name"), o.optString("region"), o.optString("country"), o.optString("label"))
        }
    }

    suspend fun deleteItem(tripId: String, itemId: String) {
        call("DELETE", "/api/trips/$tripId/items/$itemId")
    }

    suspend fun refreshFlight(id: String) { call("POST", "/api/flights/$id/refresh") }

    suspend fun registerDevice(fcmToken: String) {
        call("POST", "/api/devices", JSONObject().put("fcm_token", fcmToken)
            .put("name", "${Build.MANUFACTURER} ${Build.MODEL}"))
    }

    companion object {
        /** "trips.example.com" -> "https://trips.example.com"; rejects non-HTTPS and junk. */
        fun normalizeServer(raw: String): String {
            var s = raw.trim().trimEnd('/')
            if (s.isEmpty()) throw ApiException(0, "Enter your server address")
            if (!s.contains("://")) s = "https://$s"
            if (!s.startsWith("https://", ignoreCase = true)) throw ApiException(0, "The server address must start with https://")
            val host = android.net.Uri.parse(s).host
            if (host.isNullOrBlank()) throw ApiException(0, "That doesn't look like a valid address")
            return s
        }
    }
}
