package com.example.ecodriver.data

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.ecodriver.MainActivity

private const val CHANNEL_ID = "obd_session"
private const val NOTIFICATION_ID = 1

/**
 * Foreground service held while the Bluetooth OBD session runs, so Android doesn't freeze or kill
 * the app when the screen is off. It does no work itself: the session stays in ObdViewModel.
 * shortcut: swiping the app away still ends the session (viewModelScope dies); move the session
 * in here if trips must survive that.
 */
class ObdService : Service() {
    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        NotificationManagerCompat.from(this).createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_LOW)
                .setName("Trip recording").build()
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle("EcoDriver is connected")
            .setContentText("Reading your car, also with the screen off")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        return START_NOT_STICKY
    }

    companion object {
        fun start(context: Context) = ContextCompat.startForegroundService(context, Intent(context, ObdService::class.java))
        fun stop(context: Context) = context.stopService(Intent(context, ObdService::class.java))
    }
}
