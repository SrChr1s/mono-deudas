package com.monodeudas.app.ui.screens.debts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.monodeudas.app.R
import com.monodeudas.app.domain.CycleUnit
import com.monodeudas.app.domain.DebtMode
import com.monodeudas.app.ui.components.AmountField
import com.monodeudas.app.ui.components.DatePickerField
import com.monodeudas.app.ui.components.DebtTypeGrid
import com.monodeudas.app.ui.components.DropdownField
import com.monodeudas.app.ui.components.RemindOptions
import com.monodeudas.app.ui.components.cycleUnitLabel
import com.monodeudas.app.ui.components.debtModeLabel
import com.monodeudas.app.ui.components.remindLabel
import com.monodeudas.app.util.Money
import com.monodeudas.app.util.SupportedCurrencies
import com.monodeudas.app.util.shortDate

private data class CyclePreset(val labelRes: Int, val unit: CycleUnit, val every: Int)

private val presets = listOf(
    CyclePreset(R.string.cycle_weekly, CycleUnit.WEEK, 1),
    CyclePreset(R.string.cycle_biweekly, CycleUnit.WEEK, 2),
    CyclePreset(R.string.cycle_monthly, CycleUnit.MONTH, 1),
    CyclePreset(R.string.cycle_quarterly, CycleUnit.MONTH, 3),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtEditScreen(onClose: () -> Unit, viewModel: DebtEditViewModel = hiltViewModel()) {
    val nameFocus = remember { FocusRequester() }

    LaunchedEffect(viewModel.finished) { if (viewModel.finished) onClose() }
    // Una deuda nueva arranca con el teclado abierto en el nombre; al editar una existente no.
    LaunchedEffect(viewModel.loading) {
        if (!viewModel.loading && !viewModel.isEditing) runCatching { nameFocus.requestFocus() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (viewModel.isEditing) R.string.edit_debt else R.string.new_debt)) },
                navigationIcon = {
                    IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) }
                },
            )
        },
        bottomBar = {
            Button(
                onClick = viewModel::save,
                enabled = !viewModel.loading,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 12.dp),
            ) { Text(stringResource(R.string.save)) }
        },
    ) { padding ->
        if (viewModel.loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ModePicker(viewModel)

            OutlinedTextField(
                value = viewModel.name,
                onValueChange = { viewModel.name = it },
                label = { Text(stringResource(R.string.name)) },
                isError = viewModel.nameError,
                supportingText = if (viewModel.nameError) ({ Text(stringResource(R.string.name_required)) }) else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth().focusRequester(nameFocus),
            )
            OutlinedTextField(
                value = viewModel.creditor,
                onValueChange = { viewModel.creditor = it },
                label = { Text(stringResource(R.string.creditor)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            SectionLabel(stringResource(R.string.debt_type))
            DebtTypeGrid(selected = viewModel.type, onSelect = { viewModel.type = it })

            AmountField(
                value = viewModel.principalText,
                onValueChange = { viewModel.principalText = it.filterAmount() },
                currency = viewModel.currency,
                isError = viewModel.principalError,
                label = stringResource(R.string.debt_amount),
            )
            DropdownField(
                label = stringResource(R.string.currency),
                selectedText = currencyLabel(viewModel.currency),
                options = SupportedCurrencies,
                optionLabel = { currencyLabel(it) },
                onSelect = { viewModel.currency = it },
                modifier = Modifier.fillMaxWidth(),
            )

            when (viewModel.mode) {
                DebtMode.INSTALLMENTS -> InstallmentsSection(viewModel)
                DebtMode.FREE -> FreeSection(viewModel)
            }

            DropdownField(
                label = stringResource(R.string.remind_label),
                selectedText = remindLabel(viewModel.remindDaysBefore),
                options = RemindOptions,
                optionLabel = { remindLabel(it) },
                onSelect = { viewModel.remindDaysBefore = it },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = viewModel.note,
                onValueChange = { viewModel.note = it },
                label = { Text(stringResource(R.string.note)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.size(4.dp))
        }
    }
}

@Composable
private fun ModePicker(viewModel: DebtEditViewModel) {
    val modes = DebtMode.entries
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            modes.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = viewModel.mode == mode,
                    onClick = { viewModel.mode = mode },
                    enabled = !viewModel.isEditing,
                    shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                ) { Text(debtModeLabel(mode)) }
            }
        }
        HintText(
            stringResource(
                when {
                    viewModel.isEditing -> R.string.mode_locked_hint
                    viewModel.mode == DebtMode.INSTALLMENTS -> R.string.mode_installments_hint
                    else -> R.string.mode_free_hint
                },
            ),
        )
    }
}

@Composable
private fun InstallmentsSection(viewModel: DebtEditViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        OutlinedTextField(
            value = viewModel.countText,
            onValueChange = { viewModel.countText = it.filter(Char::isDigit).take(3) },
            label = { Text(stringResource(R.string.installment_count)) },
            isError = viewModel.countError,
            supportingText = when {
                !viewModel.countError -> null
                viewModel.count != null -> ({ Text(stringResource(R.string.count_below_paid, viewModel.paidCount)) })
                else -> ({ Text(stringResource(R.string.invalid_count)) })
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = viewModel.installmentText,
            onValueChange = { viewModel.installmentText = it.filterAmount() },
            label = { Text(stringResource(R.string.installment_amount)) },
            placeholder = { Text(stringResource(R.string.installment_auto)) },
            prefix = { Text(Money.symbol(viewModel.currency) + " ") },
            isError = viewModel.installmentError,
            supportingText = {
                Text(stringResource(if (viewModel.installmentError) R.string.invalid_amount else R.string.installment_hint))
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = viewModel.rateText,
            onValueChange = { viewModel.rateText = it.filterAmount() },
            label = { Text(stringResource(R.string.annual_rate_label)) },
            suffix = { Text("%") },
            isError = viewModel.rateError,
            supportingText = if (viewModel.rateError) ({ Text(stringResource(R.string.invalid_rate)) }) else null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )

        SectionLabel(stringResource(R.string.frequency))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { preset ->
                FilterChip(
                    selected = viewModel.cycleUnit == preset.unit && viewModel.every == preset.every,
                    onClick = { viewModel.setPreset(preset.unit, preset.every) },
                    label = { Text(stringResource(preset.labelRes)) },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            OutlinedTextField(
                value = viewModel.everyText,
                onValueChange = { viewModel.everyText = it.filter(Char::isDigit).take(3) },
                label = { Text(stringResource(R.string.cycle_every)) },
                isError = viewModel.everyError,
                supportingText = if (viewModel.everyError) ({ Text(stringResource(R.string.invalid_every)) }) else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.4f),
            )
            val every = viewModel.every ?: 1
            DropdownField(
                label = stringResource(R.string.cycle_unit),
                selectedText = cycleUnitLabel(viewModel.cycleUnit, every),
                options = CycleUnit.entries,
                optionLabel = { cycleUnitLabel(it, every) },
                onSelect = { viewModel.cycleUnit = it },
                modifier = Modifier.weight(0.6f),
            )
        }
        DatePickerField(stringResource(R.string.first_due), viewModel.firstDue, { viewModel.firstDue = it }, Modifier.fillMaxWidth())

        SchedulePreview(viewModel)
    }
}

/** Vista previa del cronograma: las primeras cuotas, la última y el total con intereses. */
@Composable
private fun SchedulePreview(viewModel: DebtEditViewModel) {
    val schedule = viewModel.schedule ?: return
    val principal = viewModel.principalCents ?: return
    val currency = viewModel.currency
    val total = schedule.sumOf { it.amountCents }
    val shown = if (schedule.size <= 4) schedule else schedule.take(3) + schedule.last()
    Column(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SectionLabel(stringResource(R.string.schedule_preview))
        shown.forEachIndexed { index, row ->
            // Entre la tercera y la última se avisa que hay cuotas en el medio.
            if (schedule.size > 4 && index == 3) Text("⋮", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.schedule_row, row.number, row.dueDate.shortDate()), style = MaterialTheme.typography.bodyMedium)
                Text(Money.format(row.amountCents, currency), style = MaterialTheme.typography.bodyMedium)
            }
        }
        HintText(stringResource(R.string.schedule_total, Money.format(total, currency), Money.format((total - principal).coerceAtLeast(0), currency)))
    }
}

@Composable
private fun FreeSection(viewModel: DebtEditViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.target_date_switch), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Switch(checked = viewModel.hasTarget, onCheckedChange = { viewModel.hasTarget = it })
        }
        if (viewModel.hasTarget) {
            DatePickerField(stringResource(R.string.target_date), viewModel.targetDate, { viewModel.targetDate = it }, Modifier.fillMaxWidth())
        }
        HintText(stringResource(R.string.target_hint))
    }
}

/** Deja escribir solo dígitos y separadores decimales. */
private fun String.filterAmount() = filter { it.isDigit() || it == ',' || it == '.' }

/** "USD (US$)", pero solo "EUR" cuando el símbolo repite el código. */
private fun currencyLabel(code: String): String {
    val symbol = Money.symbol(code)
    return if (symbol == code) code else "$code ($symbol)"
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun HintText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
