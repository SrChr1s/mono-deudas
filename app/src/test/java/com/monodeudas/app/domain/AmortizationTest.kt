package com.monodeudas.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AmortizationTest {
    private val monthly = Cycle(CycleUnit.MONTH)

    @Test fun `cuota francesa de 100 mil a 12 meses con TNA 36 por ciento`() {
        assertEquals(1_004_621L, frenchInstallmentCents(10_000_000, 3600, 12, monthly))
    }

    @Test fun `cuota francesa de 50 mil a 24 meses con TNA 12 por ciento`() {
        assertEquals(235_367L, frenchInstallmentCents(5_000_000, 1200, 24, monthly))
    }

    @Test fun `la tasa se ajusta a la frecuencia quincenal y semanal`() {
        // 200.000 en 10 cuotas cada 2 semanas con TNA 18 %: i = 0,18 / 52 * 2
        assertEquals(2_076_942L, frenchInstallmentCents(20_000_000, 1800, 10, Cycle(CycleUnit.WEEK, 2)))
    }

    @Test fun `sin tasa la cuota es el capital partido en partes iguales`() {
        assertEquals(100_000L, frenchInstallmentCents(1_200_000, null, 12, monthly))
        assertEquals(100_000L, frenchInstallmentCents(1_200_000, 0, 12, monthly))
    }

    @Test fun `una sola cuota con tasa devuelve capital mas un periodo de interes`() {
        assertEquals(1_010_000L, frenchInstallmentCents(1_000_000, 1200, 1, monthly))
    }

    @Test fun `el reparto en partes iguales manda el resto a la ultima cuota`() {
        assertEquals(listOf(333L, 333L, 334L), equalSplit(1000, 3))
        assertEquals(1000L, equalSplit(1000, 3).sum())
    }

    @Test fun `una cuota fijada por el usuario pisa el calculo`() {
        assertEquals(List(3) { 50_000L }, installmentAmounts(1_000_000, 3, 50_000, 3600, monthly))
    }

    @Test fun `sin cuota fijada y sin tasa se reparte el capital`() {
        assertEquals(listOf(333L, 333L, 334L), installmentAmounts(1000, 3, null, null, monthly))
    }

    @Test fun `con tasa y sin cuota fijada se calcula la cuota francesa`() {
        assertEquals(List(12) { 1_004_621L }, installmentAmounts(10_000_000, 12, null, 3600, monthly))
    }

    @Test fun `cero cuotas es un error`() {
        assertThrows(IllegalArgumentException::class.java) { frenchInstallmentCents(1000, 1200, 0, monthly) }
        assertThrows(IllegalArgumentException::class.java) { equalSplit(1000, 0) }
    }
}
