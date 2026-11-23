package com.monodeudas.app.ui.screens.debts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.monodeudas.app.R
import com.monodeudas.app.data.DebtData
import com.monodeudas.app.data.MascotEventBus
import com.monodeudas.app.data.repository.DebtRepository
import com.monodeudas.app.domain.DebtProgress
import com.monodeudas.app.domain.DebtStatus
import com.monodeudas.app.domain.MonoMood
import com.monodeudas.app.ui.navigation.DebtDetail
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class DebtDetailState(val data: DebtData, val progress: DebtProgress)

/** Mensaje de un solo uso (snackbar). [undo] es lo que se ejecuta si el usuario toca "Deshacer". */
data class SnackMessage(val textRes: Int, val undo: (suspend () -> Unit)? = null)

@HiltViewModel
class DebtDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val debts: DebtRepository,
    private val mascot: MascotEventBus,
) : ViewModel() {
    private val debtId = savedStateHandle.toRoute<DebtDetail>().id

    /** null mientras carga; si la deuda deja de existir (se eliminó) pasa a [deleted]. */
    val state: StateFlow<DebtDetailState?> = debts.observe(debtId).map { data ->
        data?.let { DebtDetailState(it, it.progress(LocalDate.now())) }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _messages = Channel<SnackMessage>(Channel.BUFFERED)
    val messages: Flow<SnackMessage> = _messages.receiveAsFlow()

    private val _deleted = Channel<Unit>(Channel.CONFLATED)
    val deleted: Flow<Unit> = _deleted.receiveAsFlow()

    fun payInstallment(installmentId: Long, date: LocalDate, cents: Long) = viewModelScope.launch {
        val settled = debts.payInstallment(installmentId, date, cents)
        celebrate(settled)
        _messages.send(SnackMessage(R.string.snack_paid, undo = { debts.undoInstallmentPayment(installmentId) }))
    }

    fun addPayment(date: LocalDate, cents: Long, note: String) = viewModelScope.launch {
        val added = debts.addPayment(debtId, date, cents, note)
        celebrate(added.settled)
        _messages.send(SnackMessage(R.string.snack_paid, undo = { debts.deletePayment(added.id) }))
    }

    fun undoInstallmentPayment(installmentId: Long) = viewModelScope.launch { debts.undoInstallmentPayment(installmentId) }

    fun deletePayment(paymentId: Long) = viewModelScope.launch { debts.deletePayment(paymentId) }

    fun setStatus(status: DebtStatus) = viewModelScope.launch { debts.setStatus(debtId, status) }

    /** Se pide confirmación antes en la pantalla; al borrar se cierra el detalle y el mono lo comenta. */
    fun delete() = viewModelScope.launch {
        debts.delete(debtId) ?: return@launch
        _deleted.send(Unit)
        mascot.emit(MonoMood.CONFUSED, R.string.snack_debt_deleted)
    }

    private fun celebrate(settled: Boolean) {
        if (settled) mascot.emit(MonoMood.CELEBRATE, R.string.mascot_settled) else mascot.emit(MonoMood.SAVING, R.string.mascot_paid)
    }
}
