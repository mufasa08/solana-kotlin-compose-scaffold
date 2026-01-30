package com.example.solanakotlincomposescaffold.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanakotlincomposescaffold.ui.theme.BorderSubtle
import com.example.solanakotlincomposescaffold.ui.theme.ElectricCyan
import com.example.solanakotlincomposescaffold.ui.theme.TextDim
import com.example.solanakotlincomposescaffold.ui.theme.TextPrimary
import com.example.solanakotlincomposescaffold.ui.theme.TextSecondary
import com.example.solanakotlincomposescaffold.util.NumberFormatter
import com.example.solanakotlincomposescaffold.viewmodel.TokenItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuyBottomSheet(
    token: TokenItem,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var solAmountText by remember { mutableStateOf("") }
    var selectedChip by remember { mutableStateOf(-1) }
    val quickAmounts = listOf(0.01, 0.1, 1.0)

    SupernovaSheet(onDismiss = onDismiss) {
        // Token header
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (token.iconBitmap != null) {
                Image(
                    bitmap = token.iconBitmap.asImageBitmap(),
                    contentDescription = "${token.symbol} icon",
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(token.color)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = token.symbol.first().toString(),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Buy ${token.symbol}",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = "Price: ${NumberFormatter.formatTokenPrice(token.priceInSol)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Quick amount chips
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            quickAmounts.forEachIndexed { index, amount ->
                FilterChip(
                    selected = selectedChip == index,
                    onClick = {
                        selectedChip = index
                        solAmountText = amount.toString()
                    },
                    label = { Text("$amount SOL") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color.Transparent,
                        labelColor = TextSecondary,
                        selectedContainerColor = ElectricCyan.copy(alpha = 0.15f),
                        selectedLabelColor = ElectricCyan
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        borderColor = if (selectedChip == index) ElectricCyan else BorderSubtle,
                        selectedBorderColor = ElectricCyan
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Amount input
        OutlinedTextField(
            value = solAmountText,
            onValueChange = {
                solAmountText = it
                selectedChip = -1
            },
            label = { Text("SOL Amount", color = TextDim) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = TextFieldDefaults.outlinedTextFieldColors(
                textColor = TextPrimary,
                focusedBorderColor = ElectricCyan,
                unfocusedBorderColor = BorderSubtle,
                cursorColor = ElectricCyan
            )
        )

        // Token calculation
        val amount = solAmountText.toDoubleOrNull()
        if (amount != null && amount > 0 && token.priceInSol > 0) {
            val tokensReceived = amount / token.priceInSol
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "You will receive ~${NumberFormatter.formatLargeNumber(tokensReceived)} ${token.symbol}",
                style = MaterialTheme.typography.bodyMedium,
                color = ElectricCyan,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Confirm button
        GradientButton(
            text = "Confirm Buy",
            onClick = {
                val amt = solAmountText.toDoubleOrNull()
                if (amt != null && amt > 0) {
                    onConfirm(amt)
                }
            },
            enabled = solAmountText.toDoubleOrNull()?.let { it > 0 } == true
        )
    }
}
