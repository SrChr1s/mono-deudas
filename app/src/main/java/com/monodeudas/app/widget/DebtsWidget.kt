package com.monodeudas.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.monodeudas.app.MainActivity
import com.monodeudas.app.R
import com.monodeudas.app.data.repository.DebtRepository
import com.monodeudas.app.data.repository.ExchangeRateRepository
import com.monodeudas.app.data.repository.SettingsRepository
import com.monodeudas.app.data.summarizeActive
import com.monodeudas.app.domain.DebtStatus
import com.monodeudas.app.domain.DueRow
import com.monodeudas.app.domain.Rates
import com.monodeudas.app.util.Money
import com.monodeudas.app.util.relativeLabel
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/** Lo que muestra el widget, ya resuelto (el dibujo no toca la base). */
data class WidgetData(
    val currency: String,
    val hasDebts: Boolean,
    /** La próxima cuota a pagar: la vencida más vieja o, si no hay, la que vence primero. */
    val next: DueRow?,
    val overdueCount: Int,
    val overdueCents: Long,
    val dueThisMonthCents: Long,
    val today: LocalDate,
)

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun debts(): DebtRepository
    fun exchangeRates(): ExchangeRateRepository
    fun settings(): SettingsRepository
}

class DebtsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = load(context)
        provideContent { GlanceTheme { WidgetContent(context, data) } }
    }

    private suspend fun load(context: Context): WidgetData {
        val entry = EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)
        val today = LocalDate.now()
        val main = entry.settings().settings.first().mainCurrency
        val all = entry.debts().getAll()
        val summary = all.summarizeActive(Rates(main, entry.exchangeRates().observeMicros().first()), today)
        return WidgetData(
            currency = main,
            hasDebts = all.any { it.debt.status == DebtStatus.ACTIVE },
            next = summary.overdue.firstOrNull() ?: summary.upcoming.firstOrNull(),
            overdueCount = summary.overdue.size,
            overdueCents = summary.overdueCents,
            dueThisMonthCents = summary.dueThisMonthCents,
            today = today,
        )
    }

    companion object {
        /** Pide redibujar todos los widgets puestos; no hace nada si no hay ninguno. */
        suspend fun refresh(context: Context) = DebtsWidget().updateAll(context)
    }
}

class DebtsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DebtsWidget()
}

private val OverdueColor = ColorProvider(day = Color(0xFFC62828), night = Color(0xFFFF8A80))

@Composable
private fun WidgetContent(context: Context, data: WidgetData) {
    val onSurface = GlanceTheme.colors.onSurface
    val muted = GlanceTheme.colors.onSurfaceVariant
    Column(
        modifier = GlanceModifier.fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(20.dp)
            .padding(14.dp)
            .clickable(actionStartActivity(Intent(context, MainActivity::class.java))),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        Text(
            context.getString(R.string.app_name),
            style = TextStyle(color = muted, fontSize = 12.sp, fontWeight = FontWeight.Medium),
        )
        Spacer(GlanceModifier.height(4.dp))
        val next = data.next
        if (!data.hasDebts || next == null) {
            Text(
                context.getString(if (data.hasDebts) R.string.widget_all_clear else R.string.widget_empty),
                style = TextStyle(color = onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold),
            )
            return@Column
        }
        val overdue = next.date < data.today
        Text(
            context.getString(if (overdue) R.string.widget_overdue else R.string.widget_next),
            style = TextStyle(color = if (overdue) OverdueColor else muted, fontSize = 12.sp),
        )
        Text(
            next.name,
            maxLines = 1,
            style = TextStyle(color = onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold),
        )
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Vertical.CenterVertically) {
            Text(
                Money.format(next.amount.cents, next.amount.currency),
                style = TextStyle(color = onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium),
            )
            Text(
                " · " + next.date.relativeLabel(data.today).lowercase(),
                style = TextStyle(color = if (overdue) OverdueColor else muted, fontSize = 13.sp),
            )
        }
        Spacer(GlanceModifier.height(6.dp))
        if (data.overdueCount > 0) {
            Text(
                context.getString(R.string.widget_overdue_total, data.overdueCount, Money.format(data.overdueCents, data.currency)),
                style = TextStyle(color = OverdueColor, fontSize = 12.sp, fontWeight = FontWeight.Medium),
            )
        }
        Text(
            context.getString(R.string.widget_this_month, Money.format(data.dueThisMonthCents, data.currency)),
            style = TextStyle(color = muted, fontSize = 12.sp),
        )
    }
}
