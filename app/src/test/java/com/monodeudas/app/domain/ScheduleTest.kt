package com.monodeudas.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ScheduleTest {
    private val monthly = Cycle(CycleUnit.MONTH)

    @Test fun `numera desde 1 y espacia las cuotas por el ciclo`() {
        val s = buildSchedule(LocalDate.of(2026, 12, 10), monthly, listOf(100, 100, 100))
        assertEquals(listOf(1, 2, 3), s.map { it.number })
        assertEquals(listOf(LocalDate.of(2026, 12, 10), LocalDate.of(2027, 1, 10), LocalDate.of(2027, 2, 10)), s.map { it.dueDate })
    }

    @Test fun `un primer vencimiento a fin de mes no se arrastra`() {
        val s = buildSchedule(LocalDate.of(2027, 1, 31), monthly, listOf(1, 1, 1))
        assertEquals(listOf(LocalDate.of(2027, 1, 31), LocalDate.of(2027, 2, 28), LocalDate.of(2027, 3, 31)), s.map { it.dueDate })
    }

    @Test fun `respeta el importe de cada cuota`() {
        val s = buildSchedule(LocalDate.of(2026, 12, 1), Cycle(CycleUnit.WEEK, 2), listOf(333, 333, 334))
        assertEquals(listOf(333L, 333L, 334L), s.map { it.amountCents })
        assertEquals(LocalDate.of(2026, 12, 15), s[1].dueDate)
    }

    @Test fun `lista vacia da cronograma vacio`() {
        assertEquals(emptyList<PlannedInstallment>(), buildSchedule(LocalDate.of(2026, 12, 1), monthly, emptyList()))
    }
}
