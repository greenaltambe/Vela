package com.greenaltambe.vela.playback

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.greenaltambe.vela.MainActivity
import com.greenaltambe.vela.wellbeing.Hold
import com.greenaltambe.vela.wellbeing.LimitKind

/** Says why playback stopped when a wellbeing limit paused it with the app not on screen; opening it shows the question. */
object WellbeingNotifier {
    const val CHANNEL = "wellbeing"
    private const val ID = 4200

    fun show(context: Context, hold: Hold) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL, "Digital wellbeing", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val (title, text) = when (hold.kind) {
            LimitKind.BREAK -> "Time for a break" to "Vela paused after about ${hold.minutes} minutes of watching."
            LimitKind.SHORTS -> "Daily Shorts limit reached" to "You have watched ${hold.minutes} minutes of Shorts today."
            LimitKind.BEDTIME -> "It's bedtime" to "Vela paused for the night."
        }
        val open = PendingIntent.getActivity(context, 1, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(com.greenaltambe.vela.R.drawable.ic_stat_vela).setContentTitle(title).setContentText(text)
            .setAutoCancel(true).setContentIntent(open).build()
        runCatching { NotificationManagerCompat.from(context).notify(ID, n) }
    }
}
