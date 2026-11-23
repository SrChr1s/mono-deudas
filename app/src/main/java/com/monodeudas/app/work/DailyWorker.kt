package com.monodeudas.app.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.monodeudas.app.data.repository.DebtRepository
import com.monodeudas.app.data.repository.SettingsRepository
import com.monodeudas.app.domain.dueReminders
import com.monodeudas.app.widget.DebtsWidget
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/** Corrida diaria: avisa las cuotas que están por vencer y las que ya vencieron. */
@HiltWorker
class DailyWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val debts: DebtRepository,
    private val settingsRepository: SettingsRepository,
    private val notifications: Notifications,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        // El widget muestra fechas relativas ("mañana", "hace 2 días"): se redibuja todos los días.
        DebtsWidget.refresh(applicationContext)

        val today = LocalDate.now()
        val settings = settingsRepository.settings.first()
        // Sin permiso o con los avisos apagados no se marca nada como enviado: si el usuario los activa
        // después, todavía le llegan los que sigan vigentes.
        if (!settings.remindersEnabled || !notifications.canPost()) return Result.success()

        val items = debts.getAll().mapNotNull { it.nextDueItem() }
        val due = dueReminders(items, today, settings.defaultRemindDaysBefore, settingsRepository.sentReminders())
        due.forEach(notifications::show)
        settingsRepository.markReminded(due.map { it.key }, today)
        return Result.success()
    }
}
