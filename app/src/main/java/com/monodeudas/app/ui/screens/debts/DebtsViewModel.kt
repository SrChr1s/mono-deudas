package com.monodeudas.app.ui.screens.debts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monodeudas.app.data.DebtData
import com.monodeudas.app.data.repository.DebtRepository
import com.monodeudas.app.domain.DebtProgress
import com.monodeudas.app.domain.DebtStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

data class DebtItem(val data: DebtData, val progress: DebtProgress) {
    val debt get() = data.debt

    /** Lo próximo que vence: la cuota vencida más vieja, o si no la próxima; en saldo libre, la fecha objetivo. */
    val dueDate: LocalDate? get() = progress.overdue.firstOrNull()?.dueDate ?: progress.next?.dueDate ?: debt.nextDueDate?.let(LocalDate::ofEpochDay)
}

data class DebtsUiState(val byStatus: Map<DebtStatus, List<DebtItem>>)

@HiltViewModel
class DebtsViewModel @Inject constructor(debts: DebtRepository) : ViewModel() {
    /** null = todavía cargando (así no se muestra un "sin deudas" falso al abrir). */
    val uiState: StateFlow<DebtsUiState?> = debts.observeAll().map { all ->
        val today = LocalDate.now()
        val items = all.map { DebtItem(it, it.progress(today)) }
        DebtsUiState(
            DebtStatus.entries.associateWith { status ->
                val ofStatus = items.filter { it.debt.status == status }
                if (status == DebtStatus.ACTIVE) {
                    // Primero lo que vence antes (las vencidas arriba de todo); sin fecha, por nombre.
                    ofStatus.sortedWith(compareBy({ it.dueDate?.toEpochDay() ?: Long.MAX_VALUE }, { it.debt.name.lowercase() }))
                } else {
                    ofStatus.sortedByDescending { it.debt.statusChangedAt }
                }
            },
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
