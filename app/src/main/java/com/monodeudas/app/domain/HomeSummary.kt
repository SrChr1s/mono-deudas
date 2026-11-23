package com.monodeudas.app.domain

import java.time.LocalDate
import java.time.YearMonth

/** Un vencimiento pendiente: una cuota impaga, o la fecha objetivo de una deuda de saldo libre. */
data class DueEntry(val date: LocalDate, val amountCents: Long, val installmentNumber: Int?)

/** Lo que el resumen necesita de una deuda activa. */
data class DebtSnapshot(
    val debtId: Long,
    val name: String,
    val type: DebtType,
    val currency: String,
    val remainingCents: Long,
    val dueEntries: List<DueEntry>,
)

data class DueRow(val debtId: Long, val name: String, val type: DebtType, val amount: Amount, val date: LocalDate, val installmentNumber: Int?)

data class HomeSummary(
    val totalOwedCents: Long,
    /** Lo que vence dentro del mes en curso (incluye lo ya vencido de este mes). */
    val dueThisMonthCents: Long,
    val overdueCents: Long,
    /** De la más vieja a la más nueva. */
    val overdue: List<DueRow>,
    /** Hoy y los próximos [upcomingDays] días, por fecha. */
    val upcoming: List<DueRow>,
    /** Monedas sin cotización: esas deudas quedan fuera de los totales. */
    val missingCurrencies: Set<String>,
)

fun summarizeDebts(debts: List<DebtSnapshot>, rates: Rates, today: LocalDate, upcomingDays: Long = 30): HomeSummary {
    val month = YearMonth.from(today)
    val missing = linkedSetOf<String>()
    var owed = 0L
    var dueMonth = 0L
    var overdueTotal = 0L
    val overdue = mutableListOf<DueRow>()
    val upcoming = mutableListOf<DueRow>()

    for (debt in debts) {
        val remaining = rates.convert(Amount(debt.remainingCents, debt.currency))
        if (remaining == null) { missing += debt.currency; continue }
        owed += remaining
        for (entry in debt.dueEntries) {
            val converted = rates.convert(Amount(entry.amountCents, debt.currency)) ?: continue
            val row = DueRow(debt.debtId, debt.name, debt.type, Amount(entry.amountCents, debt.currency), entry.date, entry.installmentNumber)
            if (YearMonth.from(entry.date) == month) dueMonth += converted
            when {
                entry.date < today -> { overdue += row; overdueTotal += converted }
                entry.date <= today.plusDays(upcomingDays) -> upcoming += row
            }
        }
    }
    return HomeSummary(
        totalOwedCents = owed,
        dueThisMonthCents = dueMonth,
        overdueCents = overdueTotal,
        overdue = overdue.sortedBy { it.date },
        upcoming = upcoming.sortedWith(compareBy({ it.date }, { it.name.lowercase() })),
        missingCurrencies = missing,
    )
}
