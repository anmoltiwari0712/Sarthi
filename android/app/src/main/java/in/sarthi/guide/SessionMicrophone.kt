package `in`.sarthi.guide

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder

/** Started from the visible setup screen so voice turns can continue over Settings. */
class SessionMicrophone : Service() {
    companion object { private const val CHANNEL = "live_voice" }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stop") {
            LiveGuide.instance?.stopGuide()
            stopSelf()
            return START_NOT_STICKY
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.live_title), NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 0, Intent(this, SessionMicrophone::class.java).setAction("stop"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle(getString(R.string.live_title))
            .setContentText(getString(R.string.voice_session_notice)).setOngoing(true)
            .addAction(Notification.Action.Builder(null, getString(R.string.live_stop), stop).build()).build()
        try {
            startForeground(41, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            if (LiveGuide.instance?.enableSessionMic() != true) stopSelf()
        } catch (_: SecurityException) {
            stopSelf()
        }
        return START_NOT_STICKY
    }
    override fun onDestroy() {
        LiveGuide.instance?.disableSessionMic()
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
