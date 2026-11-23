package com.monodeudas.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.monodeudas.app.domain.MonoMood
import com.monodeudas.app.ui.components.MonoMascot

/** Pantalla provisoria del esqueleto: se reemplaza etapa por etapa. */
@Composable
fun PlaceholderScreen(title: String, mood: MonoMood = MonoMood.SITTING) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MonoMascot(mood, size = 160.dp)
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 16.dp))
    }
}
