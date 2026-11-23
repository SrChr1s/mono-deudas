package com.monodeudas.app.ui.screens.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monodeudas.app.data.repository.DebtRepository
import com.monodeudas.app.data.repository.ExchangeRateRepository
import com.monodeudas.app.data.repository.SettingsRepository
import com.monodeudas.app.data.toSnapshot
import com.monodeudas.app.domain.Amount
import com.monodeudas.app.domain.DatedAmount
import com.monodeudas.app.domain.DebtStatus
import com.monodeudas.app.domain.Rates
import com.monodeudas.app.domain.StatsSummary
import com.monodeudas.app.domain.computeStats
import com.monodeudas.app.domain.debtFreeDate
import com.monodeudas.app.domain.sum
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

const val PAST_MONTHS = 5
const val FUTURE_MONTHS = 6

data class StatsUiState(
    val mainCurrency: String,
    val stats: StatsSummary,
    /** Lo que falta pagar de las deudas activas, en la moneda principal. */
    val remainingCents: Long,
    /** Intereses totales de las deudas activas con cuotas (cuotas menos capital). */
    val interestCents: Long,
    val debtFree: LocalDate?,
    /** Hay algo para mostrar (pagos registrados o cuotas pendientes). */
    val hasData: Boolean,
)

@HiltViewModel
class StatsViewModel @Inject constructor(
    debts: DebtRepository,
    exchangeRates: ExchangeRateRepository,
    settings: SettingsRepository,
) : ViewModel() {
    /** null = todavía cargando. */
    val uiState: StateFlow<StatsUiState?> = combine(
        debts.observeAll(),
        exchangeRates.observeMicros(),
        settings.settings.map { it.mainCurrency }.distinctUntilChanged(),
    ) { all, micros, main ->
        val today = LocalDate.now()
        val rates = Rates(main, micros)

        val paid = all.flatMap { data ->
            data.payments.map { DatedAmount(LocalDate.ofEpochDay(it.date), Amount(it.amountCents, data.debt.currency), data.debt.type) }
        }
        // Las cuotas ya vencidas sin pagar cuentan en el mes actual: es lo que hay que pagar ahora.
        val active = all.filter { it.debt.status == DebtStatus.ACTIVE }
        val snapshots = active.mapNotNull { it.toSnapshot(today) }
        val projected = snapshots.flatMap { snap ->
            snap.dueEntries.map { DatedAmount(maxOf(it.date, today), Amount(it.amountCents, snap.currency), snap.type) }
        }
        val progress = active.map { it.progress(today) }

        StatsUiState(
            mainCurrency = main,
            stats = computeStats(paid, projected, rates, today, PAST_MONTHS, FUTURE_MONTHS),
            remainingCents = rates.sum(snapshots.map { Amount(it.remainingCents, it.currency) }).cents,
            interestCents = rates.sum(active.zip(progress).map { (d, p) -> Amount(p.interestCents, d.debt.currency) }).cents,
            debtFree = debtFreeDate(progress.map { it.estimatedEnd }),
            hasData = paid.isNotEmpty() || projected.isNotEmpty(),
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
