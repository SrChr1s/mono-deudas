package com.monodeudas.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.monodeudas.app.data.repository.DebtRepository
import com.monodeudas.app.data.repository.SettingsRepository
import com.monodeudas.app.widget.DebtsWidget
import com.monodeudas.app.work.Notifications
import com.monodeudas.app.work.ReminderScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(FlowPreview::class)
@HiltAndroidApp
class MonoDeudasApp : Application(), Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var scheduler: ReminderScheduler
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var notifications: Notifications
    @Inject lateinit var debts: DebtRepository

    // WorkManager se inicializa solo al usarlo, con la fábrica de Hilt (el initializer por defecto está quitado del manifest).
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        notifications.ensureChannel()
        // Al arrancar se asegura que la corrida diaria exista (o no, si los avisos están apagados).
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            val current = settings.settings.first()
            if (current.remindersEnabled) scheduler.schedule(current.reminderHour, replace = false) else scheduler.cancel()
        }
        // El widget se redibuja cuando cambia algo en las deudas (un pago, una edición...).
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            debts.observeAll().debounce(500).collect { DebtsWidget.refresh(this@MonoDeudasApp) }
        }
    }
}
