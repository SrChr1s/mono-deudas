package com.monodeudas.app.domain

import java.time.LocalDate
import java.time.YearMonth

/** Un pago (hecho o proyectado) con lo necesario para agruparlo. */
data class DatedAmount(val date: LocalDate, val amount: Amount, val type: DebtType)

/** Total de un mes en la moneda principal. [isFuture] = proyección de cuotas que todavía no se pagaron. */
data class MonthTotal(val month: YearMonth, val cents: Long, val isFuture: Boolean, val isCurrent: Boolean)

data class TypeTotal(val type: DebtType, val cents: Long)

data class StatsSummary(
    /** Del más viejo al más nuevo: [pastMonths] anteriores, el actual y [futureMonths] proyectados. */
    val months: List<MonthTotal>,
    /** Lo efectivamente pagado dentro de la ventana. */
    val paidCents: Long,
    val paidByType: List<TypeTotal>,
    /** Monedas sin cotización: esos montos quedan fuera de todos los totales. */
    val missingCurrencies: Set<String>,
)

/**
 * Estadísticas en la moneda principal. [paid] son los pagos registrados y [projected] las cuotas impagas.
 * El mes actual suma ambos: lo pagado más lo que falta. Las cuotas vencidas deben llegar con fecha de hoy
 * para que cuenten en el mes actual. Se convierte con las cotizaciones de hoy.
 */
fun computeStats(
    paid: List<DatedAmount>,
    projected: List<DatedAmount>,
    rates: Rates,
    today: LocalDate,
    pastMonths: Int,
    futureMonths: Int,
): StatsSummary {
    val current = YearMonth.from(today)
    val first = current.minusMonths(pastMonths.toLong())
    val last = current.plusMonths(futureMonths.toLong())
    val totals = LinkedHashMap<YearMonth, Long>().apply {
        var m = first
        while (m <= last) { put(m, 0L); m = m.plusMonths(1) }
    }
    val missing = linkedSetOf<String>()
    var paidCents = 0L
    val byType = LinkedHashMap<DebtType, Long>()

    fun add(item: DatedAmount, isPaid: Boolean) {
        val month = YearMonth.from(item.date)
        if (month !in totals) return
        val converted = rates.convert(item.amount)
        if (converted == null) { missing += item.amount.currency; return }
        totals.merge(month, converted, Long::plus)
        if (isPaid) {
            paidCents += converted
            byType.merge(item.type, converted, Long::plus)
        }
    }
    paid.forEach { add(it, isPaid = true) }
    projected.forEach { add(it, isPaid = false) }

    return StatsSummary(
        months = totals.map { (month, cents) -> MonthTotal(month, cents, isFuture = month > current, isCurrent = month == current) },
        paidCents = paidCents,
        paidByType = byType.map { (type, cents) -> TypeTotal(type, cents) }.sortedByDescending { it.cents },
        missingCurrencies = missing,
    )
}

/**
 * Cuándo quedás libre de deudas: el último vencimiento entre las deudas activas. Null si no hay deudas
 * o si alguna no tiene fecha de fin conocida (saldo libre).
 */
fun debtFreeDate(endDates: List<LocalDate?>): LocalDate? =
    if (endDates.isEmpty() || endDates.any { it == null }) null else endDates.filterNotNull().max()
