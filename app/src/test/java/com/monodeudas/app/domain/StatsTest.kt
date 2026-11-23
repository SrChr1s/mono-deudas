package com.monodeudas.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class StatsTest {
    private val today = LocalDate.of(2026, 11, 23)
    private val rates = Rates("ARS", mapOf("USD" to 1_000L * Rates.MICROS))

    private fun ars(date: LocalDate, cents: Long, type: DebtType = DebtType.CARD) = DatedAmount(date, Amount(cents, "ARS"), type)

    @Test fun `arma la ventana de meses con pasados, actual y futuros`() {
        val s = computeStats(emptyList(), emptyList(), rates, today, pastMonths = 2, futureMonths = 3)
        assertEquals(6, s.months.size)
        assertEquals(YearMonth.of(2026, 9), s.months.first().month)
        assertEquals(YearMonth.of(2027, 2), s.months.last().month)
        assertEquals(listOf(false, false, false, true, true, true), s.months.map { it.isFuture })
        assertTrue(s.months[2].isCurrent)
    }

    @Test fun `el mes actual suma lo pagado y lo que falta`() {
        val s = computeStats(listOf(ars(LocalDate.of(2026, 11, 5), 1000)), listOf(ars(today, 500)), rates, today, 1, 1)
        assertEquals(1500L, s.months.single { it.isCurrent }.cents)
        assertEquals(1000L, s.paidCents)
    }

    @Test fun `separa lo pagado por tipo y ordena de mayor a menor`() {
        val paid = listOf(ars(LocalDate.of(2026, 11, 1), 100, DebtType.CARD), ars(LocalDate.of(2026, 11, 2), 900, DebtType.CAR))
        val s = computeStats(paid, emptyList(), rates, today, 1, 0)
        assertEquals(listOf(DebtType.CAR, DebtType.CARD), s.paidByType.map { it.type })
    }

    @Test fun `convierte con las cotizaciones y avisa de las que faltan`() {
        val usd = DatedAmount(today, Amount(100, "USD"), DebtType.BANK_LOAN)
        val eur = DatedAmount(today, Amount(100, "EUR"), DebtType.BANK_LOAN)
        val s = computeStats(emptyList(), listOf(usd, eur), rates, today, 0, 0)
        assertEquals(100_000L, s.months.single().cents)
        assertEquals(setOf("EUR"), s.missingCurrencies)
    }

    @Test fun `ignora lo que cae fuera de la ventana`() {
        val s = computeStats(listOf(ars(LocalDate.of(2020, 1, 1), 999)), listOf(ars(LocalDate.of(2030, 1, 1), 999)), rates, today, 1, 1)
        assertEquals(0L, s.months.sumOf { it.cents })
        assertEquals(0L, s.paidCents)
    }

    @Test fun `la fecha libre de deudas es el ultimo vencimiento`() {
        assertEquals(LocalDate.of(2028, 3, 1), debtFreeDate(listOf(LocalDate.of(2027, 1, 1), LocalDate.of(2028, 3, 1))))
    }

    @Test fun `sin deudas o con una de saldo libre no hay fecha libre de deudas`() {
        assertNull(debtFreeDate(emptyList()))
        assertNull(debtFreeDate(listOf(LocalDate.of(2027, 1, 1), null)))
    }
}
