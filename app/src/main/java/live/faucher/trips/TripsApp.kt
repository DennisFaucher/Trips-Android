package live.faucher.trips

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager

class TripsApp : Application() {
    val store by lazy { SecureStore(this) }
    val api by lazy { Api(store) }

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(
                "checkin_reminders",
                getString(R.string.channel_checkin_reminders),
                NotificationManager.IMPORTANCE_HIGH,
            )
        )
        nm.createNotificationChannel(
            NotificationChannel(
                "flight_alerts",
                getString(R.string.channel_flight_alerts),
                NotificationManager.IMPORTANCE_HIGH,
            )
        )
    }
}
