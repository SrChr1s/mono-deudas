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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monodeudas.app.R
import com.monodeudas.app.domain.DebtMode
import com.monodeudas.app.domain.DebtStatus
import com.monodeudas.app.domain.MonoMood
import com.monodeudas.app.ui.components.EmptyState
import com.monodeudas.app.ui.components.IconAvatar
import com.monodeudas.app.ui.components.LinearBar
import com.monodeudas.app.ui.components.ListDivider
import com.monodeudas.app.ui.components.MoneyText
import com.monodeudas.app.ui.components.categoryIcon
import com.monodeudas.app.ui.components.debtTypeLabel
import com.monodeudas.app.ui.theme.MonoTheme
import com.monodeudas.app.util.relativeLabel
import com.monodeudas.app.util.shortDate
import com.monodeudas.app.util.toLocalDate
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtsScreen(
    onOpen: (Long) -> Unit,
    onAdd: () -> Unit,
    viewModel: DebtsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(DebtStatus.ACTIVE) }
    val listState = rememberLazyListState()
    // El botón muestra el texto arriba de todo y solo el ícono cuando se baja por la lista.
    val fabExpanded by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 } }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { CenterAlignedTopAppBar(title = { Text(stringResource(R.string.debts_title)) }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                expanded = fabExpanded,
                icon = { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_debt)) },
                text = { Text(stringResource(R.string.add_short)) },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            PrimaryTabRow(selectedTabIndex = tab.ordinal, containerColor = Color.Transparent) {
                DebtStatus.entries.forEach { status ->
                    Tab(
                        selected = status == tab,
                        onClick = { tab = status },
                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        text = {
                            Text(
                                stringResource(
                                    when (status) {
                                        DebtStatus.ACTIVE -> R.string.tab_active
                                        DebtStatus.PAID_OFF -> R.string.tab_paid_off
                                        DebtStatus.ARCHIVED -> R.string.tab_archived
                                    },
                                ),
                            )
                        },
                    )
                }
            }
            val ui = state ?: return@Column
            val items = ui.byStatus[tab].orEmpty()
            if (items.isEmpty()) {
                val (title, message, mood) = when (tab) {
                    DebtStatus.ACTIVE -> Triple(R.string.debts_empty_title, R.string.debts_empty_message, MonoMood.SLEEPING)
                    DebtStatus.PAID_OFF -> Triple(R.string.paid_off_empty_title, R.string.paid_off_empty_message, MonoMood.SAVING)
                    DebtStatus.ARCHIVED -> Triple(R.string.archived_empty_title, R.string.archived_empty_message, MonoMood.SITTING)
                }
                EmptyState(stringResource(title), stringResource(message), mood = mood)
            } else {
                LazyColumn(state = listState) {
                    items(items, key = { it.debt.id }) { item ->
                        DebtRow(item, onClick = { onOpen(item.debt.id) })
                        ListDivider()
                    }
                    // Aire al final para que el botón flotante no tape el último ítem.
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }
}

@Composable
private fun DebtRow(item: DebtItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val debt = item.debt
    val progress = item.progress
    val today = LocalDate.now()
    val finance = MonoTheme.finance
    val overdue = progress.overdue.isNotEmpty() && debt.status == DebtStatus.ACTIVE

    val statusText: String? = when (debt.status) {
        DebtStatus.ACTIVE -> item.dueDate?.let { date ->
            stringResource(if (overdue) R.string.row_overdue else R.string.row_next_due, date.relativeLabel(today).lowercase())
        }
        DebtStatus.PAID_OFF -> stringResource(R.string.row_paid_off_on, debt.statusChangedAt.toLocalDate().shortDate(today))
        DebtStatus.ARCHIVED -> stringResource(R.string.row_archived_on, debt.statusChangedAt.toLocalDate().shortDate(today))
    }
    val installmentsText = if (debt.mode == DebtMode.INSTALLMENTS && debt.status == DebtStatus.ACTIVE) {
        stringResource(R.string.row_installments, (progress.paidCount + 1).coerceAtMost(progress.totalCount), progress.totalCount)
    } else null
    val subtitle = listOfNotNull(debt.creditor.ifBlank { debtTypeLabel(debt.type) }, installmentsText, statusText).joinToString(" · ")
    val color = Color(debt.type.colorArgb)

    Column(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconAvatar(categoryIcon(debt.type.iconKey), color, size = 40.dp)
            Column(Modifier.weight(1f)) {
                Text(debt.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (overdue) finance.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                MoneyText(progress.remainingCents, debt.currency, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.detail_remaining), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (debt.status == DebtStatus.ACTIVE) {
            LinearBar(progress.fractionPaid, if (overdue) finance.expense else finance.good, Modifier.fillMaxWidth())
        }
    }
}
