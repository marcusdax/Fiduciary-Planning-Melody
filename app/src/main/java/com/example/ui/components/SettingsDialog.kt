package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.preferences.ThemePolarity
import com.example.domain.engine.Formatters
import com.example.domain.engine.PreferredCurrency
import com.example.ui.theme.LocalAuctumTokens

@Composable
fun SettingsDialog(
    currentCurrency: PreferredCurrency,
    currentPolarity: ThemePolarity,
    onSelectCurrency: (PreferredCurrency) -> Unit,
    onSelectPolarity: (ThemePolarity) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalAuctumTokens.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.paper2,
        titleContentColor = tokens.ink,
        textContentColor = tokens.ink2,
        title = {
            Text(
                text = "Preferences & Display",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "PREFERRED CURRENCY",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.gold
                )
                Text(
                    text = "Updates all goal targets, balances, and planning figures across the app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.muted
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PreferredCurrency.entries.forEach { currency ->
                        FilterChip(
                            selected = currentCurrency == currency,
                            onClick = { onSelectCurrency(currency) },
                            label = { Text("${currency.code} (${currency.symbol})") },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("settings_currency_${currency.code}")
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = tokens.wellHi,
                    border = BorderStroke(1.dp, tokens.rule),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "FORMATTING PREVIEW · ${currentCurrency.displayName.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.faint
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${Formatters.money(74_500.0, currency = currentCurrency)} of ${Formatters.money(120_000.0, currency = currentCurrency)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.accent
                        )
                    }
                }

                Text(
                    text = "SURFACE FINISH POLARITY",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.gold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ThemePolarity.entries.forEach { polarity ->
                        FilterChip(
                            selected = currentPolarity == polarity,
                            onClick = { onSelectPolarity(polarity) },
                            label = { Text(polarity.label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("settings_polarity_${polarity.id}")
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("settings_done_button")
            ) {
                Text("Done", color = tokens.accent)
            }
        }
    )
}
