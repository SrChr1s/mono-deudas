package com.monodeudas.app.domain

/** Tipo de deuda. Define ícono y color fijos: no hay categorías editables como en mono-gastos. */
enum class DebtType(val iconKey: String, val colorArgb: Long) {
    CARD("card", 0xFF3F5FA8),
    BANK_LOAN("bank", 0xFF1B7F45),
    PERSONAL_LOAN("wallet", 0xFF8A5A2B),
    MORTGAGE("home", 0xFF7E57C2),
    CAR("car", 0xFFEF6C00),
    STORE("store", 0xFFC2185B),
    PERSON("person", 0xFF00838F),
    OTHER("category", 0xFF6D7B6D),
}

/** Cómo se paga la deuda: cronograma de cuotas o saldo libre con pagos sueltos. */
enum class DebtMode { INSTALLMENTS, FREE }

enum class DebtStatus { ACTIVE, PAID_OFF, ARCHIVED }
