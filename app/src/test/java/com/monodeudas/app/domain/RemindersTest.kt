package com.monodeudas.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

class RemindersTest {
    private val today = LocalDate.of(2026, 11, 23)

    private fun item(id: Long, date: LocalDate, own: Int? = null) =
        DueItem(id, "Deuda $id", Amount(100_000, "ARS"), date, own)

    @Test fun `avisa el mismo dia del vencimiento`() {
        val r = dueReminders(listOf(item(1, today)), today, 0, emptySet())
        assertEquals(1, r.size)
        assertEquals(0, r[0].daysUntil)
    }

    @Test fun `avisa dentro de la ventana y no antes`() {
        val items = listOf(item(1, today.plusDays(1)), item(2, today.plusDays(2)))
        val r = dueReminders(items, today, 1, emptySet())
        assertEquals(listOf(1L), r.map { it.item.debtId })
    }

    @Test fun `la anticipacion propia pisa la general`() {
        val r = dueReminders(listOf(item(1, today.plusDays(5), own = 7), item(2, today.plusDays(5), own = 2)), today, 1, emptySet())
        assertEquals(listOf(1L), r.map { it.item.debtId })
    }

    @Test fun `una vencida se avisa como vencida`() {
        val r = dueReminders(listOf(item(1, today.minusDays(3))), today, 0, emptySet())
        assertTrue(r.single().isOverdue)
        assertEquals(-3, r.single().daysUntil)
    }

    @Test fun `no repite un aviso ya enviado`() {
        val first = dueReminders(listOf(item(1, today)), today, 1, emptySet())
        val second = dueReminders(listOf(item(1, today)), today, 1, first.map { it.key }.toSet())
        assertTrue(second.isEmpty())
    }

    @Test fun `el aviso de proximo y el de vencida tienen claves distintas`() {
        val upcoming = Reminder(item(1, today), 0).key
        val overdue = Reminder(item(1, today), -1).key
        assertTrue(upcoming != overdue)
        assertTrue(upcoming.endsWith(":${today.toEpochDay()}"))
    }

    @Test fun `ordena por fecha`() {
        val r = dueReminders(listOf(item(1, today.plusDays(1)), item(2, today.minusDays(2)), item(3, today)), today, 1, emptySet())
        assertEquals(listOf(2L, 3L, 1L), r.map { it.item.debtId })
    }

    @Test fun `el worker corre hoy si todavia no es la hora y manana si ya paso`() {
        assertEquals(Duration.ofHours(1), delayUntilNextRun(9, LocalDateTime.of(2026, 11, 23, 8, 0)))
        assertEquals(Duration.ofHours(24), delayUntilNextRun(9, LocalDateTime.of(2026, 11, 23, 9, 0)))
        assertEquals(Duration.ofHours(23), delayUntilNextRun(9, LocalDateTime.of(2026, 11, 23, 10, 0)))
    }
}
