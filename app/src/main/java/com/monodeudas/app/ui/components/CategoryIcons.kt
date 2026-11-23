package com.monodeudas.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Claves de ícono de [com.monodeudas.app.domain.DebtType] -> ícono de Material. Las claves no se renombran nunca. */
val CategoryIconMap: Map<String, ImageVector> = linkedMapOf(
    "card" to Icons.Filled.CreditCard,
    "bank" to Icons.Filled.AccountBalance,
    "wallet" to Icons.Filled.AccountBalanceWallet,
    "home" to Icons.Filled.Home,
    "car" to Icons.Filled.DirectionsCar,
    "store" to Icons.Filled.Storefront,
    "person" to Icons.Filled.Person,
    "category" to Icons.Filled.Category,
)

fun categoryIcon(key: String?): ImageVector = CategoryIconMap[key] ?: Icons.Filled.Category

/** Círculo con el ícono teñido del color de la categoría. */
@Composable
fun IconAvatar(icon: ImageVector, color: Color, modifier: Modifier = Modifier, size: Dp = 40.dp, contentDescription: String? = null) {
    Box(
        modifier = modifier.size(size).clip(CircleShape).background(color.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = color, modifier = Modifier.size(size * 0.55f))
    }
}
