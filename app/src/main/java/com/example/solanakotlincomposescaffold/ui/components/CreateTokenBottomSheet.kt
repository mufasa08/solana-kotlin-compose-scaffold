package com.example.solanakotlincomposescaffold.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanakotlincomposescaffold.ui.theme.BorderSubtle
import com.example.solanakotlincomposescaffold.ui.theme.ElectricCyan
import com.example.solanakotlincomposescaffold.ui.theme.NeonViolet
import com.example.solanakotlincomposescaffold.ui.theme.TextDim
import com.example.solanakotlincomposescaffold.ui.theme.TextPrimary
import com.example.solanakotlincomposescaffold.ui.theme.TextSecondary
import com.example.solanakotlincomposescaffold.usecase.AiDescriptionUseCase
import com.example.solanakotlincomposescaffold.util.TokenIconGenerator
import com.example.solanakotlincomposescaffold.viewmodel.TokenCreationParams
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateTokenBottomSheet(
    onDismiss: () -> Unit,
    onConfirm: (TokenCreationParams) -> Unit
) {
    var tokenName by remember { mutableStateOf("") }
    var tokenSymbol by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var totalSupply by remember { mutableStateOf(1_000_000L) }
    var customSupplyText by remember { mutableStateOf("") }
    var creatorSharePct by remember { mutableStateOf(5f) }
    var swapFeePct by remember { mutableStateOf(0f) }
    var burnFees by remember { mutableStateOf(false) }
    var isGeneratingDescription by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    val previewIcon = remember(tokenName, tokenSymbol) {
        if (tokenName.isNotBlank() && tokenSymbol.length >= 2) {
            TokenIconGenerator.generateIcon(tokenName, tokenSymbol.uppercase())
        } else null
    }

    val isValid = tokenName.isNotBlank() && tokenSymbol.length >= 2

    val numberFormat = remember { NumberFormat.getNumberInstance(Locale.US) }
    val creatorPctInt: Int = creatorSharePct.toInt()
    val lpPct: Int = 100 - creatorPctInt
    val creatorTokens: Long = totalSupply * creatorPctInt.toLong() / 100L
    val lpTokens: Long = totalSupply - creatorTokens

    SupernovaSheet(onDismiss = onDismiss) {
        Text(
            text = "Launch Token",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Live icon preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            if (previewIcon != null) {
                Image(
                    bitmap = previewIcon.asImageBitmap(),
                    contentDescription = "Token icon preview",
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(TextDim),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (tokenSymbol.isNotEmpty()) tokenSymbol.first().uppercase() else "?",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp
                    )
                }
            }
        }

        // Gallery picker placeholder
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            OutlinedButton(
                onClick = { },
                enabled = false,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Pick from gallery — Coming soon", color = TextDim, fontSize = 12.sp)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Token name input
        OutlinedTextField(
            value = tokenName,
            onValueChange = { if (it.length <= 32) tokenName = it },
            label = { Text("Token Name", color = TextDim) },
            placeholder = { Text("e.g. Doge Moon Rocket", color = TextDim) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = TextFieldDefaults.outlinedTextFieldColors(
                textColor = TextPrimary,
                focusedBorderColor = ElectricCyan,
                unfocusedBorderColor = BorderSubtle,
                cursorColor = ElectricCyan
            )
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Symbol input
        OutlinedTextField(
            value = tokenSymbol,
            onValueChange = { value ->
                val filtered = value.uppercase().filter { it.isLetter() }
                if (filtered.length <= 8) tokenSymbol = filtered
            },
            label = { Text("Symbol", color = TextDim) },
            placeholder = { Text("e.g. DMR", color = TextDim) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = TextFieldDefaults.outlinedTextFieldColors(
                textColor = TextPrimary,
                focusedBorderColor = ElectricCyan,
                unfocusedBorderColor = BorderSubtle,
                cursorColor = ElectricCyan
            )
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Description input with AI button
        OutlinedTextField(
            value = description,
            onValueChange = { if (it.length <= 280) description = it },
            label = { Text("Description", color = TextDim) },
            placeholder = { Text("Brief description of your token", color = TextDim) },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth(),
            colors = TextFieldDefaults.outlinedTextFieldColors(
                textColor = TextPrimary,
                focusedBorderColor = ElectricCyan,
                unfocusedBorderColor = BorderSubtle,
                cursorColor = ElectricCyan
            )
        )

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${description.length}/280",
                style = MaterialTheme.typography.bodySmall,
                color = TextDim
            )
            OutlinedButton(
                onClick = {
                    if (tokenName.isNotBlank() && tokenSymbol.length >= 2 && !isGeneratingDescription) {
                        isGeneratingDescription = true
                        scope.launch {
                            val generated = AiDescriptionUseCase(tokenName, tokenSymbol.uppercase())
                            description = generated.take(280)
                            isGeneratingDescription = false
                        }
                    }
                },
                enabled = tokenName.isNotBlank() && tokenSymbol.length >= 2 && !isGeneratingDescription,
                shape = RoundedCornerShape(8.dp)
            ) {
                if (isGeneratingDescription) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = ElectricCyan
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    "Auto-generate",
                    fontSize = 12.sp,
                    color = if (tokenName.isNotBlank() && tokenSymbol.length >= 2) ElectricCyan else TextDim
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Total Supply section
        Text(
            text = "Total Supply",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Preset chips
        val presets = listOf(100_000L to "100K", 1_000_000L to "1M", 10_000_000L to "10M", 100_000_000L to "100M")
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { (value, label) ->
                val isSelected = totalSupply == value && customSupplyText.isEmpty()
                SupplyChip(
                    label = label,
                    isSelected = isSelected,
                    onClick = {
                        totalSupply = value
                        customSupplyText = ""
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Custom supply input
        OutlinedTextField(
            value = customSupplyText,
            onValueChange = { value ->
                val filtered = value.filter { it.isDigit() }
                if (filtered.length <= 12) {
                    customSupplyText = filtered
                    filtered.toLongOrNull()?.let { if (it > 0) totalSupply = it }
                }
            },
            label = { Text("Custom supply", color = TextDim) },
            placeholder = { Text("e.g. 5000000", color = TextDim) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = TextFieldDefaults.outlinedTextFieldColors(
                textColor = TextPrimary,
                focusedBorderColor = ElectricCyan,
                unfocusedBorderColor = BorderSubtle,
                cursorColor = ElectricCyan
            )
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Creator/LP Split Slider
        Text(
            text = "Creator / LP Split",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )

        Spacer(modifier = Modifier.height(8.dp))

        SplitSlider(
            value = creatorSharePct,
            onValueChange = { creatorSharePct = it },
            creatorTokens = creatorTokens,
            lpTokens = lpTokens,
            creatorPct = creatorPctInt,
            lpPct = lpPct,
            numberFormat = numberFormat
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Swap Fee section
        val swapFeeInt = swapFeePct.toInt()
        Text(
            text = "Swap Fee",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )

        Spacer(modifier = Modifier.height(8.dp))

        Column(modifier = Modifier.fillMaxWidth()) {
            Slider(
                value = swapFeePct,
                onValueChange = { swapFeePct = it },
                valueRange = 0f..10f,
                steps = 9,
                colors = SliderDefaults.colors(
                    thumbColor = ElectricCyan,
                    activeTrackColor = ElectricCyan,
                    inactiveTrackColor = NeonViolet.copy(alpha = 0.4f),
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "$swapFeeInt% fee on each buy/sell",
                style = MaterialTheme.typography.bodySmall,
                color = if (swapFeeInt > 0) ElectricCyan else TextDim
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Burn toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Burn Fees",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "Accumulate fees for later burn",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextDim
                )
            }
            Switch(
                checked = burnFees,
                onCheckedChange = { burnFees = it },
                enabled = swapFeeInt > 0,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ElectricCyan,
                    checkedTrackColor = ElectricCyan.copy(alpha = 0.3f),
                    uncheckedThumbColor = TextDim,
                    uncheckedTrackColor = TextDim.copy(alpha = 0.3f)
                )
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Tokenomics summary card
        GlassCard(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Tokenomics",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                TokenomicsRow("Total Supply", numberFormat.format(totalSupply))
                TokenomicsRow("Decimals", "6")
                TokenomicsRow("Creator Share", "$creatorPctInt% (${numberFormat.format(creatorTokens)})")
                TokenomicsRow("LP Locked", "$lpPct% (${numberFormat.format(lpTokens)})")
                TokenomicsRow("LP SOL Seed", "0.5 SOL")
                TokenomicsRow("Swap Fee", if (swapFeeInt > 0) "$swapFeeInt%" else "None")
                TokenomicsRow("Fee Burn", if (burnFees && swapFeeInt > 0) "Enabled" else "Disabled")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Cost: ~0.5 SOL + rent + fees",
            style = MaterialTheme.typography.bodySmall,
            color = TextDim
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Create button
        GradientButton(
            text = "Create",
            onClick = {
                if (isValid) {
                    onConfirm(
                        TokenCreationParams(
                            name = tokenName.trim(),
                            symbol = tokenSymbol.uppercase().trim(),
                            description = description.trim(),
                            totalSupply = totalSupply,
                            creatorSharePct = creatorPctInt,
                            imageBitmap = previewIcon,
                            swapFeePct = swapFeeInt,
                            burnFees = burnFees && swapFeeInt > 0
                        )
                    )
                }
            },
            enabled = isValid
        )
    }
}

@Composable
private fun SupplyChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val bgColor = if (isSelected) ElectricCyan.copy(alpha = 0.15f) else Color.Transparent
    val borderColor = if (isSelected) ElectricCyan else BorderSubtle
    val textColor = if (isSelected) ElectricCyan else TextSecondary

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SplitSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    creatorTokens: Long,
    lpTokens: Long,
    creatorPct: Int,
    lpPct: Int,
    numberFormat: NumberFormat
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Slider(
            value = value,
            onValueChange = { onValueChange(it) },
            valueRange = 1f..50f,
            steps = 48, // 49 discrete values (1 through 50)
            colors = SliderDefaults.colors(
                thumbColor = ElectricCyan,
                activeTrackColor = ElectricCyan,
                inactiveTrackColor = NeonViolet.copy(alpha = 0.4f),
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Creator: $creatorPct%",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = ElectricCyan
                )
                Text(
                    text = "${numberFormat.format(creatorTokens)} tokens",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextDim
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "LP: $lpPct%",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = NeonViolet
                )
                Text(
                    text = "${numberFormat.format(lpTokens)} tokens",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextDim
                )
            }
        }
    }
}

@Composable
private fun TokenomicsRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
    }
}
