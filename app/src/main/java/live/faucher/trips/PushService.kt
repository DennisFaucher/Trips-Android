package live.faucher.trips

import android.app.PendingIntent
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PushService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        val app = application as TripsApp
        app.store.pendingFcm = token
        if (app.store.token != null) {
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    app.api.registerDevice(token)
                    app.store.pendingFcm = null
                } catch (_: Exception) { /* retried on next app start */ }
            }
        }
    }

    // The server sends data-only messages so we always build the notification
    // ourselves (consistent icon, tap-to-open-trip) whether the app is foreground or not.
    override fun onMessageReceived(message: RemoteMessage) {
        val d = message.data
        val title = d["title"] ?: message.notification?.title ?: return
        val body = d["body"] ?: message.notification?.body ?: ""
        val tripId = d["trip_id"]
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .also { i -> tripId?.let { i.putExtra("trip_id", it) } }
        val pi = PendingIntent.getActivity(
            this, (tripId ?: "").hashCode(), intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val isCheckin = d["kind"] == "checkin"
        val checkinUrl = d["url"]?.takeIf { isCheckin && it.startsWith("https://") }
        val builder = NotificationCompat.Builder(this, if (isCheckin) "checkin_reminders" else "flight_alerts")
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(getColor(R.color.icon_bg))
            .setLargeIcon(appIconBitmap())
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
        checkinUrl?.let { url ->
            val open = PendingIntent.getActivity(
                this, url.hashCode(), Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            builder.addAction(0, "Check in", open)
        }
        val notification = builder.build()
        try {
            NotificationManagerCompat.from(this).notify(System.currentTimeMillis().toInt(), notification)
        } catch (_: SecurityException) { /* notification permission not granted */ }
    }

    private fun appIconBitmap(): Bitmap? {
        val drawable = ContextCompat.getDrawable(this, R.mipmap.ic_launcher) ?: return null
        val size = 192
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(Canvas(bmp))
        return bmp
    }
}
