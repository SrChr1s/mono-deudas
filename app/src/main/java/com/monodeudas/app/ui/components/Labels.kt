package com.monodeudas.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.monodeudas.app.R
import com.monodeudas.app.domain.Cycle
import com.monodeudas.app.domain.CycleUnit
import com.monodeudas.app.domain.DebtMode
import com.monodeudas.app.domain.DebtStatus
import com.monodeudas.app.domain.DebtType

/** "día/días", "mes/meses"... según [count]. */
@Composable
fun cycleUnitLabel(unit: CycleUnit, count: Int): String = pluralStringResource(
    when (unit) {
        CycleUnit.DAY -> R.plurals.unit_day
        CycleUnit.WEEK -> R.plurals.unit_week
        CycleUnit.MONTH -> R.plurals.unit_month
        CycleUnit.YEAR -> R.plurals.unit_year
    },
    count,
)

/** "cada mes", "cada 3 meses", "cada 2 semanas"... */
@Composable
fun cycleLabel(cycle: Cycle): String = pluralStringResource(
    when (cycle.unit) {
        CycleUnit.DAY -> R.plurals.cycle_every_day
        CycleUnit.WEEK -> R.plurals.cycle_every_week
        CycleUnit.MONTH -> R.plurals.cycle_every_month
        CycleUnit.YEAR -> R.plurals.cycle_every_year
    },
    cycle.every,
    cycle.every,
)

@Composable
fun debtTypeLabel(type: DebtType): String = stringResource(
    when (type) {
        DebtType.CARD -> R.string.type_card
        DebtType.BANK_LOAN -> R.string.type_bank_loan
        DebtType.PERSONAL_LOAN -> R.string.type_personal_loan
        DebtType.MORTGAGE -> R.string.type_mortgage
        DebtType.CAR -> R.string.type_car
        DebtType.STORE -> R.string.type_store
        DebtType.PERSON -> R.string.type_person
        DebtType.OTHER -> R.string.type_other
    },
)

@Composable
fun debtModeLabel(mode: DebtMode): String = stringResource(
    when (mode) {
        DebtMode.INSTALLMENTS -> R.string.mode_installments
        DebtMode.FREE -> R.string.mode_free
    },
)

@Composable
fun statusLabel(status: DebtStatus): String = stringResource(
    when (status) {
        DebtStatus.ACTIVE -> R.string.status_active
        DebtStatus.PAID_OFF -> R.string.status_paid_off
        DebtStatus.ARCHIVED -> R.string.status_archived
    },
)

/** Anticipación del aviso: null = lo que diga Ajustes (solo en la edición de una deuda). */
val RemindOptions: List<Int?> = listOf(null, 0, 1, 2, 3, 7)

@Composable
fun remindLabel(days: Int?): String = when (days) {
    null -> stringResource(R.string.remind_default)
    0 -> stringResource(R.string.remind_same_day)
    else -> pluralStringResource(R.plurals.remind_days_before, days, days)
}
