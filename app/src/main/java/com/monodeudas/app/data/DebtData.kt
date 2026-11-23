package com.monodeudas.app.data

import com.monodeudas.app.data.entity.DebtEntity
import com.monodeudas.app.data.entity.InstallmentEntity
import com.monodeudas.app.data.entity.PaymentEntity
import com.monodeudas.app.domain.DebtMode
import com.monodeudas.app.domain.Amount
import com.monodeudas.app.domain.DebtProgress
import com.monodeudas.app.domain.DebtSnapshot
import com.monodeudas.app.domain.DebtStatus
import com.monodeudas.app.domain.DueEntry
import com.monodeudas.app.domain.DueItem
import com.monodeudas.app.domain.HomeSummary
import com.monodeudas.app.domain.Rates
import com.monodeudas.app.domain.summarizeDebts
import com.monodeudas.app.domain.freeProgress
import com.monodeudas.app.domain.installmentsProgress
import java.time.LocalDate

/** Una deuda con su cronograma y sus pagos: lo que hace falta para calcular saldo y progreso. */
data class DebtData(
    val debt: DebtEntity,
    val installments: List<InstallmentEntity>,
    val payments: List<PaymentEntity>,
) {
    fun progress(today: LocalDate): DebtProgress = when (debt.mode) {
        DebtMode.INSTALLMENTS -> installmentsProgress(debt.principalCents, installments.map { it.toState() }, today)
        DebtMode.FREE -> freeProgress(debt.principalCents, payments.map { it.amountCents })
    }

    /**
     * Lo próximo que hay que pagar, para los avisos: la cuota impaga más vieja (vencida o no) o la fecha
     * objetivo de una deuda de saldo libre. Null si la deuda no está activa, no queda saldo o no hay fecha.
     */
    fun nextDueItem(): DueItem? {
        if (debt.status != DebtStatus.ACTIVE) return null
        return when (debt.mode) {
            DebtMode.INSTALLMENTS -> installments.filter { it.paidCents == null }.minByOrNull { it.number }?.let {
                DueItem(debt.id, debt.name, Amount(it.amountCents, debt.currency), LocalDate.ofEpochDay(it.dueDate), debt.remindDaysBefore)
            }
            DebtMode.FREE -> {
                val remaining = progress(LocalDate.now()).remainingCents
                debt.nextDueDate?.takeIf { remaining > 0 }?.let {
                    DueItem(debt.id, debt.name, Amount(remaining, debt.currency), LocalDate.ofEpochDay(it), debt.remindDaysBefore)
                }
            }
        }
    }
}

/** Vista de una deuda activa para el resumen de Inicio; null si no está activa. */
fun DebtData.toSnapshot(today: LocalDate): DebtSnapshot? {
    if (debt.status != DebtStatus.ACTIVE) return null
    val progress = progress(today)
    val entries = when (debt.mode) {
        DebtMode.INSTALLMENTS -> installments.filter { it.paidCents == null }
            .map { DueEntry(LocalDate.ofEpochDay(it.dueDate), it.amountCents, it.number) }
        DebtMode.FREE -> listOfNotNull(
            debt.nextDueDate?.takeIf { progress.remainingCents > 0 }
                ?.let { DueEntry(LocalDate.ofEpochDay(it), progress.remainingCents, null) },
        )
    }
    return DebtSnapshot(debt.id, debt.name, debt.type, debt.currency, progress.remainingCents, entries)
}

/** Resumen de las deudas activas (el de Inicio y el del widget). */
fun List<DebtData>.summarizeActive(rates: Rates, today: LocalDate): HomeSummary =
    summarizeDebts(mapNotNull { it.toSnapshot(today) }, rates, today)
