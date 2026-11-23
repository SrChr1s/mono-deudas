package com.monodeudas.app.ui.screens.home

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
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monodeudas.app.R
import com.monodeudas.app.domain.DueRow
import com.monodeudas.app.domain.MonoMood
import com.monodeudas.app.ui.components.EmptyState
import com.monodeudas.app.ui.components.HeroMoney
import com.monodeudas.app.ui.components.IconAvatar
import com.monodeudas.app.ui.components.MoneyText
import com.monodeudas.app.ui.components.NoticeCard
import com.monodeudas.app.ui.components.SectionTitle
import com.monodeudas.app.ui.components.categoryIcon
import com.monodeudas.app.ui.theme.MonoTheme
import com.monodeudas.app.util.Money
import com.monodeudas.app.util.relativeLabel
import com.monodeudas.app.util.shortDate
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenDebt: (Long) -> Unit,
    onAddDebt: () -> Unit,
    onOpenRates: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        containerColor = Color.Transparent,
        topBar = { CenterAlignedTopAppBar(title = { Text(stringResource(R.string.home_title)) }) },
    ) { padding ->
        val ui = state ?: return@Scaffold
        if (ui.activeCount == 0) {
            EmptyState(
                title = stringResource(R.string.home_empty_title),
                message = stringResource(R.string.home_empty_message),
                modifier = Modifier.padding(padding),
                mood = MonoMood.WAVE,
                actionLabel = stringResource(R.string.add_debt),
                onAction = onAddDebt,
            )
            return@Scaffold
        }
        val today = LocalDate.now()
        val summary = ui.summary
        val finance = MonoTheme.finance
        LazyColumn(Modifier.padding(padding)) {
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.home_owed), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HeroMoney(summary.totalOwedCents, ui.mainCurrency)
                    Text(
                        pluralStringResource(R.plurals.active_count, ui.activeCount, ui.activeCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        stringResource(R.string.home_this_month, Money.format(summary.dueThisMonthCents, ui.mainCurrency)),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    ui.debtFree?.let {
                        Text(stringResource(R.string.home_debt_free, it.shortDate(today)), style = MaterialTheme.typography.bodyMedium, color = finance.good)
                    }
                }
            }
            if (summary.missingCurrencies.isNotEmpty()) {
                item {
                    NoticeCard(
                        text = stringResource(R.string.missing_rate_message, summary.missingCurrencies.joinToString(", ")),
                        action = stringResource(R.string.load_rate),
                        onAction = onOpenRates,
                    )
                }
            }
            if (summary.overdue.isNotEmpty()) {
                item {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle(stringResource(R.string.overdue_section), Modifier.weight(1f))
                        MoneyText(summary.overdueCents, ui.mainCurrency, color = finance.expense, fontWeight = FontWeight.Bold)
                    }
                }
                items(summary.overdue, key = { "od-${it.debtId}-${it.date}-${it.installmentNumber}" }) { row ->
                    DueLine(row, today, onOpenDebt, overdue = true)
                }
            }
            item { SectionTitle(stringResource(R.string.upcoming_30), Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
            if (summary.upcoming.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.no_upcoming),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
            }
            summary.upcoming.groupBy { it.date }.forEach { (date, rows) ->
                item(key = "day-$date") {
                    Text(
                        "${date.relativeLabel(today).replaceFirstChar { it.titlecase() }} · ${date.shortDate(today)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 2.dp),
                    )
                }
                items(rows, key = { "up-${it.debtId}-${it.date}-${it.installmentNumber}" }) { row -> DueLine(row, today, onOpenDebt, overdue = false) }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun DueLine(row: DueRow, today: LocalDate, onOpenDebt: (Long) -> Unit, overdue: Boolean) {
    val finance = MonoTheme.finance
    val detail = row.installmentNumber?.let { stringResource(R.string.due_row_installment, it) } ?: stringResource(R.string.due_row_balance)
    Row(
        Modifier.fillMaxWidth().clickable { onOpenDebt(row.debtId) }.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconAvatar(categoryIcon(row.type.iconKey), Color(row.type.colorArgb), size = 36.dp)
        Column(Modifier.weight(1f)) {
            Text(row.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (overdue) "$detail · ${row.date.relativeLabel(today).lowercase()}" else detail,
                style = MaterialTheme.typography.bodySmall,
                color = if (overdue) finance.expense else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        MoneyText(row.amount.cents, row.amount.currency, fontWeight = FontWeight.SemiBold)
    }
}
