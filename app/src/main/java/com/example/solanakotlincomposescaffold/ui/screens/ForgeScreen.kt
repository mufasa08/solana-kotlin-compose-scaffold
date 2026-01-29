package com.example.solanakotlincomposescaffold.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanakotlincomposescaffold.ui.components.GlassCard
import com.example.solanakotlincomposescaffold.ui.components.GradientButton
import com.example.solanakotlincomposescaffold.ui.components.NetworkStatusDot
import com.example.solanakotlincomposescaffold.ui.theme.BorderSubtle
import com.example.solanakotlincomposescaffold.ui.theme.ElectricCyan
import com.example.solanakotlincomposescaffold.ui.theme.FireOrange
import com.example.solanakotlincomposescaffold.ui.theme.FireRed
import com.example.solanakotlincomposescaffold.ui.theme.TextDim
import com.example.solanakotlincomposescaffold.ui.theme.TextPrimary
import com.example.solanakotlincomposescaffold.ui.theme.TextSecondary
import com.example.solanakotlincomposescaffold.ui.theme.WarningAmber
import com.example.solanakotlincomposescaffold.util.NumberFormatter
import com.example.solanakotlincomposescaffold.viewmodel.MainViewModel
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender

@Composable
fun ForgeScreen(
    viewModel: MainViewModel,
    intentSender: ActivityResultSender
) {
    val viewState by viewModel.viewState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 4.dp)
        ) {
            Text(
                text = "Token Forge",
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.width(8.dp))
            NetworkStatusDot(isConnected = viewState.canTransact)
        }
        Text(
            text = "Create and launch new tokens on Solana",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            modifier = Modifier.padding(bottom = 24.dp)
        )

        // Mint button
        GradientButton(
            text = "Mint New Token",
            onClick = { viewModel.openCreateTokenDialog() },
            enabled = viewState.canTransact && !viewState.isCreatingToken,
            isLoading = viewState.isCreatingToken
        )

        Spacer(modifier = Modifier.height(32.dp))

        // Recently created tokens
        val userTokens = viewState.tokens.filter { it.mintAddress != null }

        if (userTokens.isNotEmpty()) {
            Text(
                text = "Recently Created",
                style = MaterialTheme.typography.titleMedium,
                color = TextSecondary,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.animateContentSize()
            ) {
                userTokens.forEach { token ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (token.iconBitmap != null) {
                                    Image(
                                        bitmap = token.iconBitmap.asImageBitmap(),
                                        contentDescription = "${token.symbol} icon",
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(Color(token.color)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = token.symbol.first().toString(),
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 18.sp
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = token.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = token.symbol,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextDim
                                    )
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = NumberFormatter.formatTokenPrice(token.priceInSol),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ElectricCyan
                                    )
                                    Text(
                                        text = "Bal: ${NumberFormatter.formatLargeNumber(token.userBalance)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextDim
                                    )
                                }
                            }

                            // Fee info and burn toggle
                            if (token.swapFeePct > 0) {
                                Divider(color = BorderSubtle, thickness = 0.5.dp)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Swap Fee: ${token.swapFeePct}%",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                        if (token.burnFees && token.accumulatedFees > 0) {
                                            Text(
                                                text = "Pending burn: ${NumberFormatter.formatLargeNumber(token.accumulatedFees)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = WarningAmber
                                            )
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        // Burn action button (visible when fees accumulated)
                                        if (token.burnFees && token.accumulatedFees > 0) {
                                            val burnView = LocalView.current
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(
                                                        Brush.horizontalGradient(
                                                            colors = listOf(FireRed, FireOrange)
                                                        )
                                                    )
                                                    .clickable {
                                                        burnView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                                        viewModel.openBurnDialog(token)
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "BURN",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }
                                        Text(
                                            text = "Burn",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (token.burnFees) ElectricCyan else TextDim,
                                            modifier = Modifier.padding(end = 6.dp)
                                        )
                                        Switch(
                                            checked = token.burnFees,
                                            onCheckedChange = { viewModel.toggleBurnFees(token) },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = ElectricCyan,
                                                checkedTrackColor = ElectricCyan.copy(alpha = 0.3f),
                                                uncheckedThumbColor = TextDim,
                                                uncheckedTrackColor = TextDim.copy(alpha = 0.3f)
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Empty state
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "No tokens created yet",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextDim
                    )
                    Text(
                        text = "Mint your first token above",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextDim
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}
