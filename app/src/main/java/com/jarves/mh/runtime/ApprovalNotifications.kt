package com.jarves.mh.runtime

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.jarves.mh.MainActivity
import com.jarves.mh.R
import com.jarves.mh.ui.AppStrings
import kotlinx.coroutines.flow.MutableStateFlow

/** Carries Approve/Deny taps from system notifications into the ViewModel. */
object ApprovalActionBus {
    val pending = MutableStateFlow<Boolean?>(null)

    fun offer(approved: Boolean) {
        pending.value = approved
    }
}

/**
 * Heads-up notification posted while an agent waits for approval, with
 * Allow once / Reject actions that answer the pending request directly.
 */
object ApprovalNotifications {
    const val EXTRA_APPROVAL_ACTION = "approval_action"
    private const val ACTION_ALLOW = "allow"
    private const val ACTION_DENY = "deny"
    private const val CHANNEL_ID = "task-approvals"
    private const val NOTIFICATION_ID = 43

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                AppStrings.get(context, R.string.rt_exec_channel_approvals),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = AppStrings.get(context, R.string.rt_exec_channel_approvals_description)
            },
        )
    }

    fun notifyApproval(context: Context, title: String, body: String) {
        ensureChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(actionIntent(context, null, 1))
            .addAction(0, AppStrings.get(context, R.string.ws_allow_once), actionIntent(context, ACTION_ALLOW, 2))
            .addAction(0, AppStrings.get(context, R.string.ws_reject), actionIntent(context, ACTION_DENY, 3))
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    fun cancel(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
    }

    private fun actionIntent(context: Context, action: String?, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (action != null) putExtra(EXTRA_APPROVAL_ACTION, action)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
