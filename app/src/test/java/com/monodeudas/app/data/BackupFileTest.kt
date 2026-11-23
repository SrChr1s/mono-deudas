package com.monodeudas.app.data

import com.monodeudas.app.data.backup.BackupFile
import com.monodeudas.app.data.entity.DebtEntity
import com.monodeudas.app.data.entity.ExchangeRateEntity
import com.monodeudas.app.data.entity.InstallmentEntity
import com.monodeudas.app.data.entity.PaymentEntity
import com.monodeudas.app.domain.CycleUnit
import com.monodeudas.app.domain.DebtMode
import com.monodeudas.app.domain.DebtStatus
import com.monodeudas.app.domain.DebtType
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupFileTest {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    private val backup = BackupFile(
        exportedAt = 1_700_000_000_000,
        mainCurrency = "ARS",
        debts = listOf(
            DebtEntity(
                id = 1, name = "Crédito, \"auto\"", creditor = "Banco", type = DebtType.CAR, currency = "USD", mode = DebtMode.INSTALLMENTS,
                principalCents = 1_000_000, startDate = 20_000, installmentCount = 12, installmentCents = 90_000, firstDueDate = 20_030,
                cycleUnit = CycleUnit.WEEK, cycleEvery = 2, annualRateBp = 3650, remindDaysBefore = 3, status = DebtStatus.PAID_OFF,
                createdAt = 5, statusChangedAt = 6,
            ),
            DebtEntity(id = 2, name = "Amigo", currency = "ARS", mode = DebtMode.FREE, principalCents = 5_000, startDate = 20_001, nextDueDate = 20_100, createdAt = 7, statusChangedAt = 8),
        ),
        installments = listOf(InstallmentEntity(id = 10, debtId = 1, number = 1, dueDate = 20_030, amountCents = 90_000, paidDate = 20_031, paidCents = 90_000)),
        payments = listOf(
            PaymentEntity(id = 20, debtId = 1, installmentId = 10, date = 20_031, amountCents = 90_000),
            PaymentEntity(id = 21, debtId = 2, date = 20_002, amountCents = 1_000, note = "primer pago"),
        ),
        exchangeRates = listOf(ExchangeRateEntity("USD", 1_250_000_000, updatedAt = 9)),
    )

    @Test fun `el backup sobrevive a ida y vuelta por JSON`() {
        val text = json.encodeToString(BackupFile.serializer(), backup)
        assertEquals(backup, json.decodeFromString(BackupFile.serializer(), text))
    }

    @Test fun `un campo desconocido de una version futura se ignora`() {
        val text = json.encodeToString(BackupFile.serializer(), backup).replaceFirst("\"version\"", "\"nuevo\": 1,\n    \"version\"")
        assertEquals(backup, json.decodeFromString(BackupFile.serializer(), text))
    }
}
