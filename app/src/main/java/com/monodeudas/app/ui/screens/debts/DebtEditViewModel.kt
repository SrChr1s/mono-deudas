package com.monodeudas.app.ui.screens.debts

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.monodeudas.app.R
import com.monodeudas.app.data.MascotEventBus
import com.monodeudas.app.data.entity.DebtEntity
import com.monodeudas.app.data.repository.DebtRepository
import com.monodeudas.app.data.repository.SettingsRepository
import com.monodeudas.app.domain.Cycle
import com.monodeudas.app.domain.CycleUnit
import com.monodeudas.app.domain.DebtMode
import com.monodeudas.app.domain.DebtType
import com.monodeudas.app.domain.MonoMood
import com.monodeudas.app.domain.PlannedInstallment
import com.monodeudas.app.domain.buildSchedule
import com.monodeudas.app.domain.installmentAmounts
import com.monodeudas.app.ui.navigation.DebtEdit
import com.monodeudas.app.util.Money
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

private const val MAX_EVERY = 999
private const val MAX_COUNT = 600
private const val MAX_RATE_BP = 100_000 // 1000 %

@HiltViewModel
class DebtEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val debts: DebtRepository,
    settingsRepository: SettingsRepository,
    private val mascot: MascotEventBus,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<DebtEdit>()
    val editingId: Long = route.id
    val isEditing get() = editingId != 0L

    var name by mutableStateOf("")
    var creditor by mutableStateOf("")
    var type by mutableStateOf(DebtType.BANK_LOAN)
    var currency by mutableStateOf("ARS")
    var mode by mutableStateOf(DebtMode.INSTALLMENTS)
    var principalText by mutableStateOf("")

    // Con cuotas
    var countText by mutableStateOf("12")
    /** Vacío = la cuota se calcula sola (con la tasa, o repartiendo el monto). */
    var installmentText by mutableStateOf("")
    var rateText by mutableStateOf("")
    var cycleUnit by mutableStateOf(CycleUnit.MONTH)
    var everyText by mutableStateOf("1")
    var firstDue by mutableStateOf(LocalDate.now().plusMonths(1))

    // Saldo libre
    var hasTarget by mutableStateOf(false)
    var targetDate by mutableStateOf(LocalDate.now().plusMonths(1))

    var note by mutableStateOf("")
    /** null = usar la anticipación general de Ajustes. */
    var remindDaysBefore by mutableStateOf<Int?>(null)

    /** El usuario ya tocó "Guardar" con datos inválidos: recién ahí se muestran los errores. */
    var showErrors by mutableStateOf(false)
        private set
    var loading by mutableStateOf(true)
        private set
    var finished by mutableStateOf(false)
        private set

    /** Cuotas ya pagadas de la deuda que se edita: el cronograma no puede quedar con menos. */
    var paidCount by mutableIntStateOf(0)
        private set

    private var original: DebtEntity? = null

    init {
        viewModelScope.launch {
            val existing = if (isEditing) debts.get(editingId) else null
            when {
                existing != null -> {
                    val d = existing.debt
                    original = d
                    paidCount = existing.installments.count { it.paidCents != null }
                    name = d.name
                    creditor = d.creditor
                    type = d.type
                    currency = d.currency
                    mode = d.mode
                    principalText = Money.toInputString(d.principalCents)
                    d.installmentCount?.let { countText = it.toString() }
                    // La cuota solo queda "manual" si no hay tasa que la explique.
                    installmentText = if (d.annualRateBp == null) d.installmentCents?.let(Money::toInputString).orEmpty() else ""
                    rateText = d.annualRateBp?.let { Money.toInputString(it.toLong()) }.orEmpty()
                    cycleUnit = d.cycleUnit
                    everyText = d.cycleEvery.toString()
                    d.firstDueDate?.let { firstDue = LocalDate.ofEpochDay(it) }
                    d.nextDueDate?.let { hasTarget = true; targetDate = LocalDate.ofEpochDay(it) }
                    note = d.note
                    remindDaysBefore = d.remindDaysBefore
                }
                isEditing -> finished = true // la deuda ya no existe
                else -> currency = settingsRepository.settings.first().mainCurrency
            }
            loading = false
        }
    }

    val principalCents: Long? get() = Money.parseCents(principalText)?.takeIf { it > 0 }
    val count: Int? get() = countText.toIntOrNull()?.takeIf { it in 1..MAX_COUNT }
    val every: Int? get() = everyText.toIntOrNull()?.takeIf { it in 1..MAX_EVERY }
    /** Cuota escrita a mano, o null si se calcula sola. */
    val manualInstallment: Long? get() = Money.parseCents(installmentText)?.takeIf { it > 0 }
    /** Tasa en puntos básicos; null si no se cargó. */
    val rateBp: Int? get() = Money.parseCents(rateText)?.takeIf { it in 0..MAX_RATE_BP }?.toInt()

    val nameError get() = showErrors && name.isBlank()
    val principalError get() = showErrors && principalCents == null
    val countError get() = showErrors && mode == DebtMode.INSTALLMENTS && (count == null || count!! < paidCount)
    val everyError get() = showErrors && mode == DebtMode.INSTALLMENTS && every == null
    val installmentError get() = showErrors && installmentText.isNotBlank() && manualInstallment == null
    val rateError get() = showErrors && rateText.isNotBlank() && rateBp == null

    /** Importes de cada cuota con lo cargado hasta ahora; null si todavía no alcanza para calcular. */
    val plannedAmounts: List<Long>?
        get() {
            val principal = principalCents ?: return null
            val n = count ?: return null
            val e = every ?: return null
            if (installmentText.isNotBlank() && manualInstallment == null) return null
            if (rateText.isNotBlank() && rateBp == null) return null
            return installmentAmounts(principal, n, manualInstallment, rateBp, Cycle(cycleUnit, e))
        }

    val schedule: List<PlannedInstallment>?
        get() {
            val amounts = plannedAmounts ?: return null
            val e = every ?: return null
            return buildSchedule(firstDue, Cycle(cycleUnit, e), amounts)
        }

    fun setPreset(unit: CycleUnit, every: Int) {
        cycleUnit = unit
        everyText = every.toString()
    }

    fun save() {
        val principal = principalCents
        val invalid = name.isBlank() || principal == null ||
            (installmentText.isNotBlank() && manualInstallment == null) ||
            (rateText.isNotBlank() && rateBp == null) ||
            (mode == DebtMode.INSTALLMENTS && (count == null || every == null || count!! < paidCount))
        if (invalid || principal == null) {
            showErrors = true
            return
        }
        viewModelScope.launch {
            val base = original ?: DebtEntity(name = "", currency = currency, principalCents = 0, startDate = LocalDate.now().toEpochDay())
            val installments = if (mode == DebtMode.INSTALLMENTS) schedule else null
            val entity = base.copy(
                id = editingId,
                name = name.trim(),
                creditor = creditor.trim(),
                type = type,
                currency = currency,
                mode = mode,
                principalCents = principal,
                installmentCount = if (mode == DebtMode.INSTALLMENTS) count else null,
                installmentCents = installments?.firstOrNull()?.amountCents,
                firstDueDate = if (mode == DebtMode.INSTALLMENTS) firstDue.toEpochDay() else null,
                cycleUnit = if (mode == DebtMode.INSTALLMENTS) cycleUnit else CycleUnit.MONTH,
                cycleEvery = if (mode == DebtMode.INSTALLMENTS) every ?: 1 else 1,
                annualRateBp = if (mode == DebtMode.INSTALLMENTS) rateBp else null,
                nextDueDate = if (mode == DebtMode.FREE && hasTarget) targetDate.toEpochDay() else null,
                note = note.trim(),
                remindDaysBefore = remindDaysBefore,
            )
            debts.save(entity, installments.orEmpty())
            if (!isEditing) mascot.emit(MonoMood.WAVE, R.string.mascot_debt_added)
            finished = true
        }
    }
}
