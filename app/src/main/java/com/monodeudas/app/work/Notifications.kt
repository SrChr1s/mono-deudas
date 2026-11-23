package com.monodeudas.app.work

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.monodeudas.app.MainActivity
import com.monodeudas.app.R
import com.monodeudas.app.domain.Reminder
import com.monodeudas.app.util.Money
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/** Esquema del deep link que abre el detalle de una deuda desde una notificación. */
const val DEEP_LINK_BASE = "monodeudas://debt"

@Singleton
class Notifications @Inject constructor(@ApplicationContext private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, context.getString(R.string.reminder_channel_name), NotificationManager.IMPORTANCE_DEFAULT)
            .apply { description = context.getString(R.string.reminder_channel_description) }
        manager.createNotificationChannel(channel)
    }

    fun canPost(): Boolean = context.canPostNotifications()

    @SuppressLint("MissingPermission") // canPost() ya lo verificó el llamador
    fun show(reminder: Reminder) {
        ensureChannel()
        val name = reminder.item.name
        val days = reminder.daysUntil
        val title = when {
            days < 0 -> context.getString(R.string.reminder_overdue, name, abs(days))
            days == 0 -> context.getString(R.string.reminder_due_today, name)
            days == 1 -> context.getString(R.string.reminder_due_tomorrow, name)
            else -> context.getString(R.string.reminder_due_days, name, days)
        }
        val money = Money.format(reminder.item.amount.cents, reminder.item.amount.currency)
        val text = context.getString(if (reminder.isOverdue) R.string.reminder_overdue_amount else R.string.reminder_amount, money)
        val open = PendingIntent.getActivity(
            context,
            reminder.item.debtId.toInt(),
            Intent(Intent.ACTION_VIEW, Uri.parse("$DEEP_LINK_BASE/${reminder.item.debtId}"), context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_mono)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        // Un id por aviso (no por deuda): el aviso de "vence" y el de "venció" no se pisan.
        manager.notify(reminder.key.hashCode(), notification)
    }

    private companion object {
        const val CHANNEL_ID = "due"
    }
}

/** En Android 13+ hace falta el permiso; antes alcanza con que el usuario no las haya silenciado. */
fun Context.canPostNotifications(): Boolean {
    val permitted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    return permitted && NotificationManagerCompat.from(this).areNotificationsEnabled()
}
