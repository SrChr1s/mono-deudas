package com.monodeudas.app.data

import com.monodeudas.app.data.entity.DebtEntity
import com.monodeudas.app.data.entity.InstallmentEntity
import com.monodeudas.app.data.entity.PaymentEntity
import com.monodeudas.app.domain.DebtMode
import com.monodeudas.app.domain.DebtProgress
import com.monodeudas.app.domain.freeProgress
import com.monodeudas.app.domain.installmentsProgress
import java.time.LocalDate

/** Una deuda con su cronograma y sus pagos: lo que hace falta para calcular saldo y progreso. */
data class DebtData(
    val debt: DebtEntity,
    val installments: List<InstallmentEntity>,
    val payments: List<PaymentEntity>,
) {
    fun progress(today: LocalDate): DebtProgress = when (debt.mode) {
        DebtMode.INSTALLMENTS -> installmentsProgress(debt.principalCents, installments.map { it.toState() }, today)
        DebtMode.FREE -> freeProgress(debt.principalCents, payments.map { it.amountCents })
    }
}
