package com.monodeudas.app.ui.screens.debts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monodeudas.app.R
import com.monodeudas.app.data.entity.InstallmentEntity
import com.monodeudas.app.data.entity.PaymentEntity
import com.monodeudas.app.domain.DebtMode
import com.monodeudas.app.domain.DebtStatus
import com.monodeudas.app.ui.components.DatePickerField
import com.monodeudas.app.ui.components.HeroMoney
import com.monodeudas.app.ui.components.IconAvatar
import com.monodeudas.app.ui.components.LinearBar
import com.monodeudas.app.ui.components.ListDivider
import com.monodeudas.app.ui.components.MoneyText
import com.monodeudas.app.ui.components.SectionTitle
import com.monodeudas.app.ui.components.categoryIcon
import com.monodeudas.app.ui.components.debtTypeLabel
import com.monodeudas.app.ui.components.statusLabel
import com.monodeudas.app.ui.theme.MonoTheme
import com.monodeudas.app.util.Money
import com.monodeudas.app.util.relativeLabel
import com.monodeudas.app.util.shortDate
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Diálogo de pago abierto: de una cuota concreta, o un pago suelto de saldo libre. */
private sealed interface PayDialog {
    data class ForInstallment(val installment: InstallmentEntity) : PayDialog
    data object Free : PayDialog
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtDetailScreen(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    viewModel: DebtDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var menuOpen by remember { mutableStateOf(false) }
    var payDialog by remember { mutableStateOf<PayDialog?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var paymentToDelete by remember { mutableStateOf<PaymentEntity?>(null) }

    val resources = LocalResources.current
    val undoLabel = stringResource(R.string.undo)
    LaunchedEffect(viewModel) { viewModel.deleted.collect { onBack() } }
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(
                message = resources.getString(message.textRes),
                actionLabel = if (message.undo != null) undoLabel else null,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) scope.launch { message.undo?.invoke() }
        }
    }

    val current = state
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) }
                },
                actions = {
                    if (current != null) {
                        val debt = current.data.debt
                        TextButton(onClick = { onEdit(debt.id) }) { Text(stringResource(R.string.edit)) }
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options))
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            if (debt.status == DebtStatus.ACTIVE) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.mark_paid_off)) }, onClick = { menuOpen = false; viewModel.setStatus(DebtStatus.PAID_OFF) })
                                DropdownMenuItem(text = { Text(stringResource(R.string.archive)) }, onClick = { menuOpen = false; viewModel.setStatus(DebtStatus.ARCHIVED) })
                            } else {
                                DropdownMenuItem(text = { Text(stringResource(R.string.reactivate)) }, onClick = { menuOpen = false; viewModel.setStatus(DebtStatus.ACTIVE) })
                            }
                            DropdownMenuItem(text = { Text(stringResource(R.string.delete)) }, onClick = { menuOpen = false; confirmDelete = true })
                        }
                    }
                },
            )
        },
    ) { padding ->
        val ui = current ?: return@Scaffold
        val debt = ui.data.debt
        val progress = ui.progress
        val finance = MonoTheme.finance
        val today = LocalDate.now()
        val isActive = debt.status == DebtStatus.ACTIVE

        LazyColumn(Modifier.padding(padding), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        IconAvatar(categoryIcon(debt.type.iconKey), Color(debt.type.colorArgb), size = 48.dp)
                        Column {
                            Text(debt.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            val sub = listOfNotNull(debtTypeLabel(debt.type), debt.creditor.ifBlank { null }).joinToString(" · ")
                            Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (!isActive) Text(statusLabel(debt.status), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)

                    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            stringResource(if (progress.isSettled) R.string.detail_paid_off else R.string.detail_remaining),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HeroMoney(progress.remainingCents, debt.currency, color = if (progress.isSettled) finance.good else Color.Unspecified)
                        Text(
                            stringResource(R.string.detail_of_total, Money.format(progress.totalCents, debt.currency)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LinearBar(progress.fractionPaid, finance.good, Modifier.fillMaxWidth(), height = 10.dp)
                    Text(
                        if (debt.mode == DebtMode.INSTALLMENTS) stringResource(R.string.detail_installments_progress, progress.paidCount, progress.totalCount)
                        else stringResource(R.string.detail_paid_so_far, Money.format(progress.paidCents, debt.currency)),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (progress.interestCents > 0) {
                        Text(
                            stringResource(R.string.detail_interest, Money.format(progress.interestCents, debt.currency)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    progress.estimatedEnd?.takeIf { isActive }?.let {
                        Text(
                            stringResource(R.string.detail_debt_free, it.shortDate(today)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (isActive && progress.overdue.isNotEmpty()) {
                item {
                    val overdueCents = progress.overdue.sumOf { it.amountCents }
                    Card(
                        Modifier.fillMaxWidth().padding(16.dp),
                        colors = CardDefaults.cardColors(containerColor = finance.expense.copy(alpha = 0.12f)),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                pluralStringResource(R.plurals.overdue_title, progress.overdue.size, progress.overdue.size),
                                style = MaterialTheme.typography.titleSmall,
                                color = finance.expense,
                            )
                            Text(stringResource(R.string.overdue_message, Money.format(overdueCents, debt.currency)), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            if (isActive && debt.mode == DebtMode.FREE) {
                item {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        debt.nextDueDate?.let {
                            val date = LocalDate.ofEpochDay(it)
                            Text(
                                stringResource(R.string.next_target) + ": " + date.relativeLabel(today).lowercase(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (date < today && !progress.isSettled) finance.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Button(onClick = { payDialog = PayDialog.Free }, enabled = !progress.isSettled, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.register_payment))
                        }
                    }
                }
            }

            if (debt.mode == DebtMode.INSTALLMENTS) {
                item { SectionTitle(stringResource(R.string.installments_section), Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp)) }
                items(ui.data.installments, key = { "i${it.id}" }) { installment ->
                    InstallmentRow(
                        installment = installment,
                        currency = debt.currency,
                        today = today,
                        isNext = progress.next?.id == installment.id || progress.overdue.firstOrNull()?.id == installment.id,
                        onPay = { payDialog = PayDialog.ForInstallment(installment) },
                        onUndo = { viewModel.undoInstallmentPayment(installment.id) },
                    )
                    ListDivider()
                }
            }

            item { SectionTitle(stringResource(R.string.payments_section), Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp)) }
            if (ui.data.payments.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.no_payments),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            } else {
                items(ui.data.payments.sortedWith(compareByDescending<PaymentEntity> { it.date }.thenByDescending { it.id }), key = { "p${it.id}" }) { payment ->
                    PaymentRow(payment, debt.currency, today, onDelete = { paymentToDelete = payment })
                    ListDivider()
                }
            }
            item { Spacer(Modifier.height(32.dp)) }
        }

        when (val dialog = payDialog) {
            is PayDialog.ForInstallment -> PayDialogContent(
                title = stringResource(R.string.pay_dialog_installment, dialog.installment.number),
                initialCents = dialog.installment.amountCents,
                currency = debt.currency,
                withNote = false,
                onDismiss = { payDialog = null },
                onConfirm = { date, cents, _ -> viewModel.payInstallment(dialog.installment.id, date, cents); payDialog = null },
            )
            PayDialog.Free -> PayDialogContent(
                title = stringResource(R.string.pay_dialog_free),
                initialCents = null,
                currency = debt.currency,
                withNote = true,
                onDismiss = { payDialog = null },
                onConfirm = { date, cents, note -> viewModel.addPayment(date, cents, note); payDialog = null },
            )
            null -> Unit
        }
        if (confirmDelete) {
            AlertDialog(
                onDismissRequest = { confirmDelete = false },
                title = { Text(stringResource(R.string.delete_debt_title)) },
                text = { Text(stringResource(R.string.delete_debt_message)) },
                confirmButton = { TextButton(onClick = { confirmDelete = false; viewModel.delete() }) { Text(stringResource(R.string.delete)) } },
                dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
            )
        }
        paymentToDelete?.let { payment ->
            AlertDialog(
                onDismissRequest = { paymentToDelete = null },
                title = { Text(stringResource(R.string.delete_payment_title)) },
                text = {
                    Text(stringResource(if (payment.installmentId != null) R.string.delete_payment_installment_message else R.string.delete_payment_free_message))
                },
                confirmButton = { TextButton(onClick = { paymentToDelete = null; viewModel.deletePayment(payment.id) }) { Text(stringResource(R.string.delete)) } },
                dismissButton = { TextButton(onClick = { paymentToDelete = null }) { Text(stringResource(R.string.cancel)) } },
            )
        }
    }
}

@Composable
private fun InstallmentRow(
    installment: InstallmentEntity,
    currency: String,
    today: LocalDate,
    isNext: Boolean,
    onPay: () -> Unit,
    onUndo: () -> Unit,
) {
    val finance = MonoTheme.finance
    val due = LocalDate.ofEpochDay(installment.dueDate)
    val paid = installment.paidCents != null
    val overdue = !paid && due < today
    val subtitle = when {
        paid -> stringResource(R.string.installment_paid_on, LocalDate.ofEpochDay(installment.paidDate ?: installment.dueDate).shortDate(today))
        overdue -> stringResource(R.string.installment_overdue, due.relativeLabel(today).lowercase())
        else -> stringResource(R.string.installment_due, due.relativeLabel(today).lowercase())
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            if (paid) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (paid) finance.good else MaterialTheme.colorScheme.outline,
        )
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.installment_title, installment.number), style = MaterialTheme.typography.bodyLarge, fontWeight = if (isNext) FontWeight.Bold else null)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = if (overdue) finance.expense else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        MoneyText(installment.paidCents ?: installment.amountCents, currency, fontWeight = FontWeight.SemiBold)
        if (paid) {
            TextButton(onClick = onUndo) { Text(stringResource(R.string.undo_payment)) }
        } else {
            TextButton(onClick = onPay) { Text(stringResource(R.string.pay)) }
        }
    }
}

@Composable
private fun PaymentRow(payment: PaymentEntity, currency: String, today: LocalDate, onDelete: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(LocalDate.ofEpochDay(payment.date).shortDate(today), style = MaterialTheme.typography.bodyLarge)
            if (payment.note.isNotBlank()) Text(payment.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        MoneyText(payment.amountCents, currency, fontWeight = FontWeight.SemiBold)
        IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete_payment)) }
    }
}

@Composable
private fun PayDialogContent(
    title: String,
    initialCents: Long?,
    currency: String,
    withNote: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate, Long, String) -> Unit,
) {
    var amountText by remember { mutableStateOf(initialCents?.let(Money::toInputString).orEmpty()) }
    var date by remember { mutableStateOf(LocalDate.now()) }
    var note by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }
    val cents = Money.parseCents(amountText)?.takeIf { it > 0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                    label = { Text(stringResource(R.string.amount)) },
                    prefix = { Text(Money.symbol(currency) + " ") },
                    isError = showError && cents == null,
                    supportingText = if (showError && cents == null) ({ Text(stringResource(R.string.invalid_amount)) }) else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                DatePickerField(stringResource(R.string.payment_date), date, { date = it }, Modifier.fillMaxWidth())
                if (withNote) {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(stringResource(R.string.note)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (cents == null) showError = true else onConfirm(date, cents, note.trim()) }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
