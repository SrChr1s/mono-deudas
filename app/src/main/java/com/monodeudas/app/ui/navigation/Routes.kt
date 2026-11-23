package com.monodeudas.app.ui.navigation

import kotlinx.serialization.Serializable

@Serializable object Onboarding
@Serializable object Home
@Serializable object Debts
@Serializable object Stats
@Serializable object Settings
@Serializable object ExchangeRates
@Serializable data class DebtEdit(val id: Long = 0)
@Serializable data class DebtDetail(val id: Long)
