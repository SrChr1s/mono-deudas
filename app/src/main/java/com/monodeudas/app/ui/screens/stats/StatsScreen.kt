package com.monodeudas.app.ui.screens.stats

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
import androidx.compose.runtime.remember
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
import com.monodeudas.app.domain.MonoMood
import com.monodeudas.app.domain.percentages
import com.monodeudas.app.ui.components.Bar
import com.monodeudas.app.ui.components.EmptyState
import com.monodeudas.app.ui.components.HeroMoney
import com.monodeudas.app.ui.components.IconAvatar
import com.monodeudas.app.ui.components.LinearBar
import com.monodeudas.app.ui.components.MoneyText
import com.monodeudas.app.ui.components.NoticeCard
import com.monodeudas.app.ui.components.SectionTitle
import com.monodeudas.app.ui.components.SpendingBarChart
import com.monodeudas.app.ui.components.categoryIcon
import com.monodeudas.app.ui.components.debtTypeLabel
import com.monodeudas.app.ui.theme.MonoTheme
import com.monodeudas.app.util.Money
import com.monodeudas.app.util.label
import com.monodeudas.app.util.shortDate
import com.monodeudas.app.util.shortLabel
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(onOpenRates: () -> Unit, viewModel: StatsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        containerColor = Color.Transparent,
        topBar = { CenterAlignedTopAppBar(title = { Text(stringResource(R.string.stats_title)) }) },
    ) { padding ->
        val ui = state ?: return@Scaffold
        if (!ui.hasData) {
            EmptyState(
                title = stringResource(R.string.stats_empty_title),
                message = stringResource(R.string.stats_empty_message),
                modifier = Modifier.padding(padding),
                mood = MonoMood.THINKING,
            )
            return@Scaffold
        }
        val stats = ui.stats
        val finance = MonoTheme.finance
        val bars = remember(stats) {
            stats.months.map { Bar(it.month.label(), it.month.shortLabel(), it.cents, isFuture = it.isFuture) }
        }
        val typeShares = remember(stats) { percentages(stats.paidByType.map { it.cents }) }

        LazyColumn(Modifier.padding(padding)) {
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(R.string.stats_paid_title, PAST_MONTHS + 1),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HeroMoney(stats.paidCents, ui.mainCurrency, color = finance.good)
                }
            }
            if (stats.missingCurrencies.isNotEmpty()) {
                item {
                    NoticeCard(
                        text = stringResource(R.string.missing_rate_stats, stats.missingCurrencies.joinToString(", ")),
                        action = stringResource(R.string.load_rate),
                        onAction = onOpenRates,
                    )
                }
            }
            item {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    SectionTitle(stringResource(R.string.stats_by_month), Modifier.padding(top = 8.dp))
                    SpendingBarChart(bars, MaterialTheme.colorScheme.primary, ui.mainCurrency)
                    Text(
                        stringResource(R.string.stats_by_month_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle(stringResource(R.string.stats_outlook))
                    SummaryLine(stringResource(R.string.stats_remaining), Money.format(ui.remainingCents, ui.mainCurrency))
                    if (ui.interestCents > 0) SummaryLine(stringResource(R.string.stats_interest), Money.format(ui.interestCents, ui.mainCurrency))
                    ui.debtFree?.let { SummaryLine(stringResource(R.string.stats_debt_free), it.shortDate(LocalDate.now())) }
                }
            }
            if (stats.paidByType.isNotEmpty()) {
                item { SectionTitle(stringResource(R.string.stats_by_type), Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
                items(stats.paidByType.size, key = { "type-${stats.paidByType[it].type}" }) { i ->
                    val row = stats.paidByType[i]
                    val color = Color(row.type.colorArgb)
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            IconAvatar(categoryIcon(row.type.iconKey), color, size = 32.dp)
                            Text(debtTypeLabel(row.type), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${typeShares[i]} %", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            MoneyText(row.cents, ui.mainCurrency, fontWeight = FontWeight.SemiBold)
                        }
                        LinearBar(typeShares[i] / 100f, color)
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun SummaryLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
