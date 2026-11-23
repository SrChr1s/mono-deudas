package com.monodeudas.app.data

import com.monodeudas.app.data.entity.DebtEntity
import com.monodeudas.app.data.entity.InstallmentEntity
import com.monodeudas.app.data.entity.PaymentEntity
import com.monodeudas.app.domain.DebtMode
import com.monodeudas.app.domain.DebtStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class DebtDataTest {
    private val today = LocalDate.now()
    private fun day(offset: Long) = today.plusDays(offset).toEpochDay()

    private fun installmentsDebt(status: DebtStatus = DebtStatus.ACTIVE) =
        DebtEntity(id = 1, name = "Crédito", currency = "ARS", mode = DebtMode.INSTALLMENTS, principalCents = 3000, startDate = day(-60), remindDaysBefore = 2, status = status)

    private fun inst(n: Int, dueOffset: Long, paid: Boolean = false) =
        InstallmentEntity(id = n.toLong(), debtId = 1, number = n, dueDate = day(dueOffset), amountCents = 1000, paidDate = if (paid) day(dueOffset) else null, paidCents = if (paid) 1000 else null)

    @Test fun `el proximo vencimiento es la cuota impaga mas vieja, vencida o no`() {
        val data = DebtData(installmentsDebt(), listOf(inst(1, -30, paid = true), inst(2, -2), inst(3, 28)), emptyList())
        val item = data.nextDueItem()!!
        assertEquals(day(-2), item.date.toEpochDay())
        assertEquals(1000L, item.amount.cents)
        assertEquals(2, item.remindDaysBefore)
    }

    @Test fun `una deuda inactiva o sin cuotas impagas no tiene proximo vencimiento`() {
        assertNull(DebtData(installmentsDebt(DebtStatus.ARCHIVED), listOf(inst(1, 5)), emptyList()).nextDueItem())
        assertNull(DebtData(installmentsDebt(), listOf(inst(1, -5, paid = true)), emptyList()).nextDueItem())
    }

    @Test fun `en saldo libre el vencimiento es la fecha objetivo con el saldo pendiente`() {
        val free = DebtEntity(id = 2, name = "Amigo", currency = "ARS", mode = DebtMode.FREE, principalCents = 10_000, startDate = day(-10), nextDueDate = day(7))
        val data = DebtData(free, emptyList(), listOf(PaymentEntity(debtId = 2, date = day(-1), amountCents = 4_000)))
        val item = data.nextDueItem()!!
        assertEquals(6_000L, item.amount.cents)
        assertEquals(day(7), item.date.toEpochDay())
    }

    @Test fun `en saldo libre sin fecha o ya saldado no hay vencimiento`() {
        val noDate = DebtEntity(id = 2, name = "Amigo", currency = "ARS", mode = DebtMode.FREE, principalCents = 10_000, startDate = day(-10))
        assertNull(DebtData(noDate, emptyList(), emptyList()).nextDueItem())
        val settled = noDate.copy(nextDueDate = day(3))
        assertNull(DebtData(settled, emptyList(), listOf(PaymentEntity(debtId = 2, date = day(0), amountCents = 10_000))).nextDueItem())
    }

    @Test fun `el snapshot de una deuda con cuotas lista solo las impagas`() {
        val s = DebtData(installmentsDebt(), listOf(inst(1, -30, paid = true), inst(2, 5), inst(3, 35)), emptyList()).toSnapshot(today)!!
        assertEquals(listOf(2, 3), s.dueEntries.map { it.installmentNumber })
        assertEquals(2000L, s.remainingCents)
    }

    @Test fun `una deuda no activa no genera snapshot`() {
        assertNull(DebtData(installmentsDebt(DebtStatus.PAID_OFF), emptyList(), emptyList()).toSnapshot(today))
    }
}
