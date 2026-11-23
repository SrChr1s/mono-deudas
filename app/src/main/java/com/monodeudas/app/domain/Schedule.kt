package com.monodeudas.app.domain

import java.time.LocalDate

/** Una cuota del cronograma, todavía sin guardar. [number] empieza en 1. */
data class PlannedInstallment(val number: Int, val dueDate: LocalDate, val amountCents: Long)

/**
 * Cronograma de cuotas: la n-ésima vence en `nthChargeDate(firstDue, cycle, n-1)`, siempre contada desde
 * la primera fecha (un primer vencimiento 31/01 da 28/02 y vuelve a 31/03).
 */
fun buildSchedule(firstDue: LocalDate, cycle: Cycle, amounts: List<Long>): List<PlannedInstallment> =
    amounts.mapIndexed { index, cents -> PlannedInstallment(index + 1, nthChargeDate(firstDue, cycle, index.toLong()), cents) }
