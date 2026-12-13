package live.faucher.trips

import org.json.JSONArray
import org.json.JSONObject

private fun JSONObject.str(k: String): String? =
    if (isNull(k) || !has(k)) null else optString(k).takeIf { it.isNotEmpty() && it != "null" }

data class Airport(val code: String?, val city: String?, val name: String?, val tz: String? = null) {
    val label get() = code ?: "—"
}

data class Flight(
    val id: String,
    val ident: String,
    val date: String,
    val tripId: String?,
    val error: String?,
    val final: Boolean,
    val diverted: Boolean,
    val status: String?,
    val airline: String?,
    val origin: Airport?,
    val destination: Airport?,
    val scheduledOut: String?,
    val estimatedOut: String?,
    val actualOut: String?,
    val scheduledIn: String?,
    val estimatedIn: String?,
    val actualIn: String?,
    val terminalOrigin: String?,
    val gateOrigin: String?,
    val terminalDest: String?,
    val gateDest: String?,
    val cancelled: Boolean,
    val progress: Int?,
    val lastFetched: String?,
    val cc: String? = null,
) {
    val departure get() = actualOut ?: estimatedOut ?: scheduledOut
    val arrival get() = actualIn ?: estimatedIn ?: scheduledIn

    companion object {
        private fun airport(o: JSONObject?): Airport? =
            o?.let { Airport(it.str("iata") ?: it.str("code"), it.str("city"), it.str("name"), it.str("timezone")) }

        fun from(o: JSONObject): Flight {
            val d = o.optJSONObject("data")
            return Flight(
                id = o.getString("id"),
                ident = o.optString("ident"),
                date = o.optString("date"),
                tripId = o.str("trip_id"),
                error = o.str("error"),
                final = o.optBoolean("final"),
                diverted = o.optBoolean("diverted"),
                status = d?.str("status"),
                airline = d?.str("airline"),
                origin = airport(d?.optJSONObject("origin")),
                destination = airport(d?.optJSONObject("destination")),
                scheduledOut = d?.str("scheduled_out"),
                estimatedOut = d?.str("estimated_out"),
                actualOut = d?.str("actual_out"),
                scheduledIn = d?.str("scheduled_in"),
                estimatedIn = d?.str("estimated_in"),
                actualIn = d?.str("actual_in"),
                terminalOrigin = d?.str("terminal_origin"),
                gateOrigin = d?.str("gate_origin"),
                terminalDest = d?.str("terminal_destination"),
                gateDest = d?.str("gate_destination"),
                cancelled = d?.optBoolean("cancelled") ?: false,
                progress = d?.takeIf { !it.isNull("progress_percent") }?.optInt("progress_percent"),
                lastFetched = o.str("last_fetched"),
                cc = o.str("cc"),
            )
        }
    }
}

/** Itinerary item. Fields vary by type, so keep them as a string map. */
data class TrainStatus(
    val departure: String?,
    val arrival: String?,
    val arrivalStatus: String?,
    val location: String?,
    val cancelled: Boolean,
)

data class TripItem(
    val id: String,
    val type: String,
    val name: String,
    val linkedFlightId: String?,
    val fields: Map<String, String>,
    val train: TrainStatus? = null,
) {
    companion object {
        fun from(o: JSONObject): TripItem {
            val map = mutableMapOf<String, String>()
            for (k in o.keys()) {
                // Skip nested objects and server bookkeeping (amtrak_*, *_ts, ...).
                val v = o.opt(k)
                if (v is JSONObject || v is JSONArray || k.startsWith("amtrak_") || k.endsWith("_ts")) continue
                o.str(k)?.let { map[k] = it }
            }
            val st = o.optJSONObject("amtrak_status")
            val train = st?.let {
                TrainStatus(
                    departure = it.optJSONObject("departure")?.str("message"),
                    arrival = it.optJSONObject("arrival")?.str("message"),
                    arrivalStatus = it.optJSONObject("arrival")?.str("status"),
                    location = it.str("current_location"),
                    cancelled = it.optBoolean("cancelled"),
                )
            }
            return TripItem(
                id = o.optString("id"),
                type = o.optString("type"),
                name = o.optString("name"),
                linkedFlightId = o.str("linked_flight_id"),
                fields = map,
                train = train,
            )
        }
    }
}

data class Trip(
    val id: String,
    val name: String,
    val destination: String,
    val startDate: String,
    val endDate: String,
    val notes: String,
    val items: List<TripItem>,
) {
    companion object {
        fun from(o: JSONObject): Trip {
            val arr = o.optJSONArray("items") ?: JSONArray()
            return Trip(
                id = o.getString("id"),
                name = o.optString("name"),
                destination = o.optString("destination"),
                startDate = o.optString("start_date"),
                endDate = o.optString("end_date"),
                notes = o.optString("notes"),
                items = (0 until arr.length()).map { TripItem.from(arr.getJSONObject(it)) },
            )
        }
    }
}

data class Snapshot(
    val trips: List<Trip>,
    val archived: List<Trip>,
    val flights: List<Flight>,
)

data class Station(val id: String, val name: String, val region: String, val country: String, val label: String)
