package com.monodeudas.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HomeSummaryTest {
    private val today = LocalDate.of(2026, 11, 23)
    private val rates = Rates("ARS", mapOf("USD" to 1_000L * Rates.MICROS))

    private fun debt(id: Long, remaining: Long, currency: String = "ARS", vararg entries: DueEntry) =
        DebtSnapshot(id, "Deuda $id", DebtType.BANK_LOAN, currency, remaining, entries.toList())

    private fun due(date: LocalDate, cents: Long, n: Int? = 1) = DueEntry(date, cents, n)

    @Test fun `suma lo que se debe en la moneda principal`() {
        val s = summarizeDebts(listOf(debt(1, 5_000), debt(2, 100, "USD")), rates, today)
        assertEquals(5_000L + 100_000L, s.totalOwedCents)
    }

    @Test fun `una moneda sin cotizacion queda fuera y se avisa`() {
        val s = summarizeDebts(listOf(debt(1, 5_000), debt(2, 100, "EUR", due(today, 100))), rates, today)
        assertEquals(5_000L, s.totalOwedCents)
        assertEquals(setOf("EUR"), s.missingCurrencies)
        assertTrue(s.upcoming.isEmpty())
    }

    @Test fun `separa vencidas de proximas y deja afuera lo lejano`() {
        val d = debt(1, 9_000, "ARS", due(today.minusDays(5), 1000, 1), due(today, 1000, 2), due(today.plusDays(30), 1000, 3), due(today.plusDays(31), 1000, 4))
        val s = summarizeDebts(listOf(d), rates, today)
        assertEquals(listOf(1), s.overdue.map { it.installmentNumber })
        assertEquals(1000L, s.overdueCents)
        assertEquals(listOf(2, 3), s.upcoming.map { it.installmentNumber })
    }

    @Test fun `lo que vence este mes incluye lo vencido del mes y excluye otros meses`() {
        val d = debt(
            1, 9_000, "ARS",
            due(LocalDate.of(2026, 10, 30), 500, 1), // vencida de octubre: no es de este mes
            due(LocalDate.of(2026, 11, 2), 1000, 2), // vencida de noviembre: cuenta
            due(LocalDate.of(2026, 11, 28), 1000, 3),
            due(LocalDate.of(2026, 12, 1), 1000, 4),
        )
        assertEquals(2000L, summarizeDebts(listOf(d), rates, today).dueThisMonthCents)
    }

    @Test fun `convierte los vencimientos de otras monedas en los totales`() {
        val d = debt(1, 300, "USD", due(today.plusDays(1), 100, 1))
        val s = summarizeDebts(listOf(d), rates, today)
        assertEquals(100_000L, s.dueThisMonthCents)
        assertEquals(Amount(100, "USD"), s.upcoming.single().amount)
    }

    @Test fun `ordena las proximas por fecha y luego por nombre`() {
        val a = debt(1, 100, "ARS", due(today.plusDays(2), 10)).copy(name = "Zeta")
        val b = debt(2, 100, "ARS", due(today.plusDays(2), 10)).copy(name = "Alfa")
        val c = debt(3, 100, "ARS", due(today.plusDays(1), 10)).copy(name = "Medio")
        assertEquals(listOf("Medio", "Alfa", "Zeta"), summarizeDebts(listOf(a, b, c), rates, today).upcoming.map { it.name })
    }
}
