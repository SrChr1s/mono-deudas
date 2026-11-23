package com.monodeudas.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DebtProgressTest {
    private val today = LocalDate.of(2026, 11, 23)

    private fun inst(n: Int, due: LocalDate, paid: Long? = null) = InstallmentState(id = n.toLong(), number = n, dueDate = due, amountCents = 1000, paidCents = paid)

    private val plan = listOf(
        inst(1, LocalDate.of(2026, 9, 23), paid = 1000),
        inst(2, LocalDate.of(2026, 10, 23)), // vencida
        inst(3, LocalDate.of(2026, 11, 23)), // vence hoy: no está vencida
        inst(4, LocalDate.of(2026, 12, 23)),
    )

    @Test fun `suma lo pagado y lo que falta`() {
        val p = installmentsProgress(3500, plan, today)
        assertEquals(4000L, p.totalCents)
        assertEquals(1000L, p.paidCents)
        assertEquals(3000L, p.remainingCents)
        assertEquals(1, p.paidCount)
        assertEquals(4, p.totalCount)
        assertEquals(0.25f, p.fractionPaid, 0.0001f)
    }

    @Test fun `detecta vencidas, la proxima y el fin estimado`() {
        val p = installmentsProgress(3500, plan, today)
        assertEquals(listOf(2), p.overdue.map { it.number })
        assertEquals(3, p.next?.number)
        assertEquals(LocalDate.of(2026, 12, 23), p.estimatedEnd)
    }

    @Test fun `el interes es la suma de cuotas menos el capital`() {
        assertEquals(500L, installmentsProgress(3500, plan, today).interestCents)
        assertEquals(0L, installmentsProgress(5000, plan, today).interestCents)
    }

    @Test fun `con todas las cuotas pagadas esta saldada`() {
        val paid = plan.map { it.copy(paidCents = 1000) }
        val p = installmentsProgress(3500, paid, today)
        assertTrue(p.isSettled)
        assertEquals(0L, p.remainingCents)
        assertNull(p.next)
        assertNull(p.estimatedEnd)
    }

    @Test fun `sin cuotas no esta saldada`() {
        assertFalse(installmentsProgress(0, emptyList(), today).isSettled)
    }

    @Test fun `saldo libre resta los pagos del capital`() {
        val p = freeProgress(100_000, listOf(20_000, 5_000))
        assertEquals(75_000L, p.remainingCents)
        assertEquals(25_000L, p.paidCents)
        assertEquals(0.25f, p.fractionPaid, 0.0001f)
        assertFalse(p.isSettled)
    }

    @Test fun `saldo libre se salda al llegar a cero y no baja de cero`() {
        val p = freeProgress(100_000, listOf(60_000, 50_000))
        assertEquals(0L, p.remainingCents)
        assertEquals(1f, p.fractionPaid, 0.0001f)
        assertTrue(p.isSettled)
    }
}
