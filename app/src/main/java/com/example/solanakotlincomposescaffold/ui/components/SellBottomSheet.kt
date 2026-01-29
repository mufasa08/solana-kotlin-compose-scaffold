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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanakotlincomposescaffold.ui.theme.BorderSubtle
import com.example.solanakotlincomposescaffold.ui.theme.NeonViolet
import com.example.solanakotlincomposescaffold.ui.theme.TextDim
import com.example.solanakotlincomposescaffold.ui.theme.TextPrimary
import com.example.solanakotlincomposescaffold.ui.theme.TextSecondary
import com.example.solanakotlincomposescaffold.util.NumberFormatter
import com.example.solanakotlincomposescaffold.viewmodel.TokenItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SellBottomSheet(
    token: TokenItem,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var tokenAmountText by remember { mutableStateOf("") }
    var selectedChip by remember { mutableStateOf(-1) }
    val quickPercentages = listOf(0.25, 0.50, 1.0)
    val quickLabels = listOf("25%", "50%", "100%")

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
                    text = "Sell ${token.symbol}",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = "Balance: ${NumberFormatter.formatLargeNumber(token.userBalance)} ${token.symbol}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Price: ${NumberFormatter.formatTokenPrice(token.priceInSol)}",
            style = MaterialTheme.typography.bodySmall,
            color = TextDim
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Percentage chips
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            quickPercentages.forEachIndexed { index, pct ->
                FilterChip(
                    selected = selectedChip == index,
                    onClick = {
                        selectedChip = index
                        val amount = token.userBalance * pct
                        tokenAmountText = String.format("%.2f", amount)
                    },
                    label = { Text(quickLabels[index]) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color.Transparent,
                        labelColor = TextSecondary,
                        selectedContainerColor = NeonViolet.copy(alpha = 0.15f),
                        selectedLabelColor = NeonViolet
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        borderColor = if (selectedChip == index) NeonViolet else BorderSubtle,
                        selectedBorderColor = NeonViolet
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Amount input
        OutlinedTextField(
            value = tokenAmountText,
            onValueChange = {
                tokenAmountText = it
                selectedChip = -1
            },
            label = { Text("${token.symbol} Amount", color = TextDim) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = TextFieldDefaults.outlinedTextFieldColors(
                textColor = TextPrimary,
                focusedBorderColor = NeonViolet,
                unfocusedBorderColor = BorderSubtle,
                cursorColor = NeonViolet
            )
        )

        // SOL calculation
        val amount = tokenAmountText.toDoubleOrNull()
        if (amount != null && amount > 0) {
            val solReceived = amount * token.priceInSol
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "You will receive ~${NumberFormatter.formatSmallPrice(solReceived)} SOL",
                style = MaterialTheme.typography.bodyMedium,
                color = NeonViolet,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Confirm button
        GradientButton(
            text = "Confirm Sell",
            onClick = {
                val amt = tokenAmountText.toDoubleOrNull()
                if (amt != null && amt > 0) {
                    onConfirm(amt)
                }
            },
            enabled = tokenAmountText.toDoubleOrNull()?.let { it > 0 && it <= token.userBalance } == true
        )
    }
}
