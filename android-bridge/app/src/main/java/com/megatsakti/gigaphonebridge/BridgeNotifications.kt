package com.megatsakti.gigaphonebridge

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object BridgeNotifications {
    private const val MUTATION_CHANNEL = "seabank_mutations"
    private const val REVIEW_CHANNEL = "seabank_review"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                MUTATION_CHANNEL,
                "Mutasi SeaBank",
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
        manager.createNotificationChannel(
            NotificationChannel(
                REVIEW_CHANNEL,
                "Perlu Review",
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
    }

    fun showMutation(context: Context, mutation: PendingMutation) {
        if (!canPost(context)) return
        createChannels(context)
        val amount = java.text.NumberFormat.getIntegerInstance(java.util.Locale("id", "ID"))
            .format(mutation.amount)
        val direction = if (mutation.direction == "incoming") "incoming" else "outgoing"
        val uri = Uri.parse(BuildConfig.GIGAPHONE_URL).buildUpon()
            .appendQueryParameter("bridge", "1")
            .appendQueryParameter("mutationId", mutation.mutationId)
            .appendQueryParameter("amount", mutation.amount.toString())
            .appendQueryParameter("direction", mutation.direction)
            .appendQueryParameter("account", mutation.accountId)
            .appendQueryParameter("description", mutation.description)
            .appendQueryParameter("transactionAt", mutation.transactionAt)
            .appendQueryParameter("review", if (mutation.needsReview) "1" else "0")
            .build()
        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pendingIntent = PendingIntent.getActivity(
            context,
            mutation.mutationId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, MUTATION_CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("Mutasi SeaBank terdeteksi")
            .setContentText("Rp$amount — $direction")
            .setAutoCancel(true)
            .addAction(android.R.drawable.ic_menu_send, "Input ke GigaPhone", pendingIntent)
            .build()
        NotificationManagerCompat.from(context).notify(mutation.mutationId.hashCode(), notification)
    }

    fun showNeedsReview(context: Context) {
        if (!canPost(context)) return
        createChannels(context)
        val notification = NotificationCompat.Builder(context, REVIEW_CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("Mutasi SeaBank terdeteksi")
            .setContentText("Perlu Review. Notifikasi tidak cukup jelas dan tidak disimpan.")
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(System.currentTimeMillis().toInt(), notification)
    }

    fun showQueueFailure(context: Context) {
        if (!canPost(context)) return
        createChannels(context)
        val notification = NotificationCompat.Builder(context, REVIEW_CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("GigaPhone Bridge perlu diperiksa")
            .setContentText("Antrean lokal gagal disimpan. Mutasi ini belum dicatat.")
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(System.currentTimeMillis().toInt(), notification)
    }

    private fun canPost(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()
}
