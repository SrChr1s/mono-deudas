package com.monodeudas.app.domain

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

private val MC = MathContext(20, RoundingMode.HALF_EVEN)

/** Tasa de un período del [cycle] a partir de la TNA en puntos básicos (3600 = 36 %). */
private fun periodRate(annualRateBp: Int, cycle: Cycle): BigDecimal {
    val annual = BigDecimal(annualRateBp).divide(BigDecimal(10_000), MC)
    val periodsPerYear = when (cycle.unit) {
        CycleUnit.DAY -> BigDecimal(365)
        CycleUnit.WEEK -> BigDecimal(52)
        CycleUnit.MONTH -> BigDecimal(12)
        CycleUnit.YEAR -> BigDecimal.ONE
    }
    return annual.divide(periodsPerYear, MC).multiply(BigDecimal(cycle.every), MC)
}

/**
 * Cuota constante del sistema francés: `P·i / (1 − (1+i)^−n)`. Sin tasa (null o 0) es el capital partido
 * en partes iguales. Redondea la mitad hacia arriba al centavo.
 */
fun frenchInstallmentCents(principalCents: Long, annualRateBp: Int?, count: Int, cycle: Cycle): Long {
    require(count >= 1) { "count debe ser al menos 1" }
    if (annualRateBp == null || annualRateBp <= 0) {
        return BigDecimal(principalCents).divide(BigDecimal(count), 0, RoundingMode.HALF_UP).toLong()
    }
    val i = periodRate(annualRateBp, cycle)
    val growth = BigDecimal.ONE.add(i).pow(count, MC) // (1+i)^n
    val payment = BigDecimal(principalCents).multiply(i, MC).multiply(growth, MC).divide(growth.subtract(BigDecimal.ONE), MC)
    return payment.setScale(0, RoundingMode.HALF_UP).toLong()
}

/** Reparte [totalCents] en [count] partes; el resto de centavos va a la última cuota. */
fun equalSplit(totalCents: Long, count: Int): List<Long> {
    require(count >= 1) { "count debe ser al menos 1" }
    val base = totalCents / count
    val remainder = totalCents - base * count
    return List(count) { if (it == count - 1) base + remainder else base }
}

/**
 * Importes de cada cuota. Si el usuario fijó la cuota ([installmentCents]) todas valen eso (típico de una
 * tarjeta con el interés ya incluido); si no, se calcula con la TNA, o se reparte el capital sin interés.
 */
fun installmentAmounts(principalCents: Long, count: Int, installmentCents: Long?, annualRateBp: Int?, cycle: Cycle): List<Long> = when {
    installmentCents != null -> List(count) { installmentCents }
    annualRateBp != null && annualRateBp > 0 -> List(count) { frenchInstallmentCents(principalCents, annualRateBp, count, cycle) }
    else -> equalSplit(principalCents, count)
}
