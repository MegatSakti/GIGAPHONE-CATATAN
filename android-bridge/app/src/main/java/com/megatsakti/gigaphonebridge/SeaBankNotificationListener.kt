package com.megatsakti.gigaphonebridge

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.app.Notification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class SeaBankNotificationListener : NotificationListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onListenerConnected() {
        super.onListenerConnected()
        BridgeUploadWorker.schedulePeriodic(this)
        BridgeUploadWorker.enqueuePending(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != BuildConfig.SEABANK_PACKAGE) return

        val extras = sbn.notification.extras
        val result = SeaBankNotificationParser.parse(
            packageName = sbn.packageName,
            title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
            text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString(),
            notificationKey = sbn.key,
            postedAtMillis = sbn.postTime
        )

        when (result) {
            is NotificationParseResult.Valid -> serviceScope.launch {
                try {
                    val inserted = BridgeDatabase.get(applicationContext)
                        .pendingMutationDao()
                        .insert(result.mutation)
                    if (inserted != -1L) {
                        BridgeNotifications.showMutation(applicationContext, result.mutation)
                        BridgeUploadWorker.enqueueUpload(applicationContext, result.mutation.mutationId)
                    }
                } catch (_: Exception) {
                    BridgeNotifications.showQueueFailure(applicationContext)
                }
            }
            NotificationParseResult.NeedsReview -> BridgeNotifications.showNeedsReview(this)
            NotificationParseResult.Ignored -> Unit
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
