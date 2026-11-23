package com.monodeudas.app.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monodeudas.app.data.repository.DebtRepository
import com.monodeudas.app.data.repository.ExchangeRateRepository
import com.monodeudas.app.data.repository.SettingsRepository
import com.monodeudas.app.data.toSnapshot
import com.monodeudas.app.domain.DebtStatus
import com.monodeudas.app.domain.HomeSummary
import com.monodeudas.app.domain.Rates
import com.monodeudas.app.domain.debtFreeDate
import com.monodeudas.app.domain.summarizeDebts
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

data class HomeUiState(
    val mainCurrency: String,
    val activeCount: Int,
    val summary: HomeSummary,
    /** Cuándo termina la última cuota; null si no se puede saber (hay deudas de saldo libre) o no hay deudas. */
    val debtFree: LocalDate?,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    debts: DebtRepository,
    exchangeRates: ExchangeRateRepository,
    settings: SettingsRepository,
) : ViewModel() {
    /** null = todavía cargando (así no se muestra un "$ 0" falso al abrir). */
    val uiState: StateFlow<HomeUiState?> = combine(
        debts.observeAll(),
        exchangeRates.observeMicros(),
        settings.settings.map { it.mainCurrency }.distinctUntilChanged(),
    ) { all, micros, main ->
        val today = LocalDate.now()
        val active = all.filter { it.debt.status == DebtStatus.ACTIVE }
        HomeUiState(
            mainCurrency = main,
            activeCount = active.size,
            summary = summarizeDebts(active.mapNotNull { it.toSnapshot(today) }, Rates(main, micros), today),
            debtFree = debtFreeDate(active.map { it.progress(today).estimatedEnd }),
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
