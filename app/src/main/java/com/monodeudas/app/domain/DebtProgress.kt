package com.monodeudas.app.domain

import java.time.LocalDate

/** Estado de una cuota guardada. Está pagada si [paidCents] no es null. */
data class InstallmentState(val id: Long, val number: Int, val dueDate: LocalDate, val amountCents: Long, val paidCents: Long? = null) {
    val isPaid: Boolean get() = paidCents != null
}

data class DebtProgress(
    /** Lo que hay que pagar en total: la suma de las cuotas, o el capital en una deuda de saldo libre. */
    val totalCents: Long,
    val paidCents: Long,
    val remainingCents: Long,
    /** 0f..1f */
    val fractionPaid: Float,
    val paidCount: Int,
    val totalCount: Int,
    /** Cuotas impagas con vencimiento anterior a hoy, de la más vieja a la más nueva. */
    val overdue: List<InstallmentState>,
    /** La primera cuota impaga que vence hoy o después. */
    val next: InstallmentState?,
    /** Vencimiento de la última cuota impaga; null en saldo libre. */
    val estimatedEnd: LocalDate?,
    /** Intereses totales: lo que suman las cuotas menos el capital (nunca negativo). */
    val interestCents: Long,
    /** Saldada: no queda nada por pagar. */
    val isSettled: Boolean,
)

/** Progreso de una deuda con cronograma. Pagar una cuota cancela su importe aunque lo pagado difiera. */
fun installmentsProgress(principalCents: Long, installments: List<InstallmentState>, today: LocalDate): DebtProgress {
    val sorted = installments.sortedBy { it.number }
    val unpaid = sorted.filterNot { it.isPaid }
    val total = sorted.sumOf { it.amountCents }
    val remaining = unpaid.sumOf { it.amountCents }
    val paid = sorted.sumOf { it.paidCents ?: 0L }
    return DebtProgress(
        totalCents = total,
        paidCents = paid,
        remainingCents = remaining,
        fractionPaid = if (sorted.isEmpty()) 0f else (sorted.size - unpaid.size).toFloat() / sorted.size,
        paidCount = sorted.size - unpaid.size,
        totalCount = sorted.size,
        overdue = unpaid.filter { it.dueDate < today },
        next = unpaid.firstOrNull { it.dueDate >= today },
        estimatedEnd = unpaid.maxOfOrNull { it.dueDate },
        interestCents = (total - principalCents).coerceAtLeast(0),
        isSettled = sorted.isNotEmpty() && unpaid.isEmpty(),
    )
}

/** Progreso de una deuda de saldo libre: el capital menos los pagos registrados. */
fun freeProgress(principalCents: Long, payments: List<Long>): DebtProgress {
    val paid = payments.sum()
    val remaining = (principalCents - paid).coerceAtLeast(0)
    return DebtProgress(
        totalCents = principalCents,
        paidCents = paid,
        remainingCents = remaining,
        fractionPaid = if (principalCents <= 0) 0f else (paid.toFloat() / principalCents).coerceIn(0f, 1f),
        paidCount = payments.size,
        totalCount = 0,
        overdue = emptyList(),
        next = null,
        estimatedEnd = null,
        interestCents = 0,
        isSettled = principalCents > 0 && remaining == 0L,
    )
}
