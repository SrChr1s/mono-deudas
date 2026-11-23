package com.monodeudas.app.domain

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * Lo próximo que hay que pagar de una deuda activa: la cuota impaga más vieja, o la fecha objetivo de una
 * deuda de saldo libre. Quien arma la lista decide cuál es ([date] puede ser pasada: vencida).
 */
data class DueItem(
    val debtId: Long,
    val name: String,
    val amount: Amount,
    val date: LocalDate,
    /** Anticipación propia de la deuda; null usa la general de Ajustes. */
    val remindDaysBefore: Int?,
)

data class Reminder(val item: DueItem, val daysUntil: Int) {
    val isOverdue: Boolean get() = daysUntil < 0

    /** Identifica este aviso puntual para no repetirlo. Termina en el epochDay del vencimiento. */
    val key: String get() = "${if (isOverdue) "overdue" else "due"}:${item.debtId}:${item.date.toEpochDay()}"
}

/**
 * Avisos que corresponde mandar hoy. Se avisa cuando faltan [defaultDaysBefore] días o menos (no solo
 * exactamente ese día), así un día con el teléfono apagado no pierde el aviso. Una cuota vencida se avisa
 * una vez como vencida. [alreadySent] evita repetir en las corridas siguientes.
 */
fun dueReminders(items: List<DueItem>, today: LocalDate, defaultDaysBefore: Int, alreadySent: Set<String>): List<Reminder> =
    items.map { Reminder(it, ChronoUnit.DAYS.between(today, it.date).toInt()) }
        .filter { it.isOverdue || it.daysUntil <= (it.item.remindDaysBefore ?: defaultDaysBefore) }
        .filter { it.key !in alreadySent }
        .sortedBy { it.item.date }

/** Cuánto falta para la próxima vez que el reloj marque [hour]:00 (si ya pasó hoy, mañana). */
fun delayUntilNextRun(hour: Int, now: LocalDateTime): Duration {
    var target = now.toLocalDate().atTime(hour, 0)
    if (!target.isAfter(now)) target = target.plusDays(1)
    return Duration.between(now, target)
}
