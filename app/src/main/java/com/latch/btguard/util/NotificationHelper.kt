package com.latch.btguard.util

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.latch.btguard.MainActivity
import com.latch.btguard.R
import com.latch.btguard.receiver.NotificationActionReceiver

object NotificationHelper {

    const val CHANNEL_BUS_MODE = "latch_bus_mode"
    const val CHANNEL_STANDBY = "latch_guard_standby"
    const val CHANNEL_ALERTS = "latch_intruder_alerts"

    const val NOTIF_ID_BUS_MODE = 1001
    const val NOTIF_ID_STANDBY = 1002
    const val NOTIF_ID_STATUS = 1003
    const val NOTIF_ID_LOW_BAT = 1004
    const val NOTIF_ID_INTRUDER_BASE = 2000

    fun createChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val busChannel = NotificationChannel(
            CHANNEL_BUS_MODE,
            "Bus Mode Fast-Claim",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Live countdown while LATCH hunts for your priority earbuds"
            setShowBadge(false)
        }

        val standbyChannel = NotificationChannel(
            CHANNEL_STANDBY,
            "Top Bar Quick Controls",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Persistent LATCH status bar icon & 1-tap Bus Mode / Guard buttons"
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }

        val alertChannel = NotificationChannel(
            CHANNEL_ALERTS,
            "Intruder & Battery Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Heads-up alerts for unknown Bluetooth connections and low earbud battery"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 40, 50, 65)
        }

        manager.createNotificationChannel(busChannel)
        manager.createNotificationChannel(standbyChannel)
        manager.createNotificationChannel(alertChannel)
    }

    private fun openAppPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            10,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun buildBusModeNotification(
        context: Context,
        targetName: String,
        remainingSec: Int
    ): Notification {
        val cancelIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_CANCEL_BUS_MODE
        }
        val cancelPending = PendingIntent.getBroadcast(
            context,
            11,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_BUS_MODE)
            .setSmallIcon(R.drawable.ic_qs_latch)
            .setContentTitle("LATCH Bus Mode Armed · ${remainingSec}s")
            .setContentText("Hunting $targetName every 800ms")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setColor(0xFFD71921.toInt())
            .setContentIntent(openAppPendingIntent(context))
            .addAction(0, "Cancel", cancelPending)
            .build()
    }

    fun buildStandbyNotification(
        context: Context,
        trustedCount: Int,
        guardEnabled: Boolean = true,
        busTimeoutSec: Int = 45,
        busArmed: Boolean = false
    ): Notification {
        val toggleBusIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_TOGGLE_BUS_MODE
        }
        val toggleBusPending = PendingIntent.getBroadcast(
            context,
            12,
            toggleBusIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleGuardIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_TOGGLE_GUARD
        }
        val toggleGuardPending = PendingIntent.getBroadcast(
            context,
            13,
            toggleGuardIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val busActionTitle = if (busArmed) "Cancel Bus" else "Arm Bus (${busTimeoutSec}s)"
        val guardActionTitle = if (guardEnabled) "Pause Guard" else "Resume Guard"

        return NotificationCompat.Builder(context, CHANNEL_STANDBY)
            .setSmallIcon(R.drawable.ic_notif_latch)
            .setContentTitle(if (guardEnabled) "LATCH. Guard Active" else "LATCH. Guard Paused")
            .setContentText("Whitelist · $trustedCount trusted · Tap below for Bus Mode")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setColor(if (busArmed) 0xFFD71921.toInt() else 0xFF161616.toInt())
            .setContentIntent(openAppPendingIntent(context))
            .addAction(0, busActionTitle, toggleBusPending)
            .addAction(0, guardActionTitle, toggleGuardPending)
            .build()
    }

    fun showLatchResultAlert(context: Context, title: String, message: String) {
        if (!PermissionHelper.hasNotifications(context)) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notif = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_notif_latch)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent(context))
            .build()
        manager.notify(NOTIF_ID_STATUS, notif)
    }

    fun showLowBatteryAlert(context: Context, deviceName: String, batteryPct: Int) {
        if (!PermissionHelper.hasNotifications(context)) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notif = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_notif_latch)
            .setContentTitle("Low Battery · $deviceName ($batteryPct%)")
            .setContentText("Charge soon or switch to Single-Bud Mono mode to stretch playback.")
            .setColor(0xFFD71921.toInt())
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent(context))
            .build()
        manager.notify(NOTIF_ID_LOW_BAT, notif)
    }

    fun showIntruderHeadsUp(
        context: Context,
        deviceName: String,
        macAddress: String
    ) {
        if (!PermissionHelper.hasNotifications(context)) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notifId = NOTIF_ID_INTRUDER_BASE + (macAddress.hashCode() and 0x3FF)

        val title = "Unknown Device: $deviceName"
        val detail = "$macAddress connected without whitelist approval. Tap BT Settings to disconnect."

        val approveOnceIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_APPROVE_ONCE
            putExtra(NotificationActionReceiver.EXTRA_MAC, macAddress)
            putExtra(NotificationActionReceiver.EXTRA_NAME, deviceName)
            putExtra(NotificationActionReceiver.EXTRA_NOTIF_ID, notifId)
        }
        val approveOncePending = PendingIntent.getBroadcast(
            context,
            notifId * 3 + 1,
            approveOnceIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val trustForeverIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_TRUST_FOREVER
            putExtra(NotificationActionReceiver.EXTRA_MAC, macAddress)
            putExtra(NotificationActionReceiver.EXTRA_NAME, deviceName)
            putExtra(NotificationActionReceiver.EXTRA_NOTIF_ID, notifId)
        }
        val trustForeverPending = PendingIntent.getBroadcast(
            context,
            notifId * 3 + 2,
            trustForeverIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val btSettingsIntent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val btSettingsPending = PendingIntent.getActivity(
            context,
            notifId * 3 + 3,
            btSettingsIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_notif_latch)
            .setContentTitle(title)
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setColor(0xFFD71921.toInt())
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent(context))
            .addAction(0, "Approve Once", approveOncePending)
            .addAction(0, "Trust Forever", trustForeverPending)
            .addAction(0, "BT Settings", btSettingsPending)

        manager.notify(notifId, builder.build())
    }

    fun cancelNotification(context: Context, notifId: Int) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(notifId)
    }
}
