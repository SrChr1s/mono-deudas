package com.monodeudas.app.ui.screens.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monodeudas.app.data.repository.ExchangeRateRepository
import com.monodeudas.app.data.repository.SettingsRepository
import com.monodeudas.app.data.repository.DebtRepository
import com.monodeudas.app.util.RateFormat
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ExchangeRatesViewModel @Inject constructor(
    private val rates: ExchangeRateRepository,
    debts: DebtRepository,
    settings: SettingsRepository,
) : ViewModel() {
    var main by mutableStateOf("")
        private set
    /** Monedas que hay que cotizar: las que usa alguna deuda (o ya tenían cotización), menos la principal. */
    var currencies by mutableStateOf<List<String>>(emptyList())
        private set
    /** Texto editable por moneda (ej. "1250,5"). */
    val texts = mutableStateMapOf<String, String>()
    var loading by mutableStateOf(true)
        private set
    var showErrors by mutableStateOf(false)
        private set
    var finished by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            val stored = rates.observeMicros().first()
            main = settings.settings.first().mainCurrency
            currencies = (debts.observeAll().first().map { it.debt.currency } + stored.keys).distinct().filter { it != main }.sorted()
            currencies.forEach { texts[it] = stored[it]?.let(RateFormat::formatMicros).orEmpty() }
            loading = false
        }
    }

    /** Vacío significa "sin cotización" (se borra la guardada); un texto inválido bloquea el guardado. */
    fun isInvalid(currency: String): Boolean {
        val text = texts[currency].orEmpty()
        return text.isNotBlank() && RateFormat.parseMicros(text) == null
    }

    fun save() {
        if (currencies.any(::isInvalid)) {
            showErrors = true
            return
        }
        viewModelScope.launch {
            currencies.forEach { currency ->
                val micros = RateFormat.parseMicros(texts[currency].orEmpty())
                if (micros != null) rates.set(currency, micros) else rates.remove(currency)
            }
            finished = true
        }
    }
}
