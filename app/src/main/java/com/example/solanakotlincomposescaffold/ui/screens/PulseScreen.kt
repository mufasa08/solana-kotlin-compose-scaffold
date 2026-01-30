package com.example.solanakotlincomposescaffold.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanakotlincomposescaffold.ui.components.GlassCard
import com.example.solanakotlincomposescaffold.ui.components.NetworkStatusDot
import com.example.solanakotlincomposescaffold.ui.components.SparklineChart
import com.example.solanakotlincomposescaffold.ui.theme.BorderSubtle
import com.example.solanakotlincomposescaffold.ui.theme.ElectricCyan
import com.example.solanakotlincomposescaffold.ui.theme.NeonViolet
import com.example.solanakotlincomposescaffold.ui.theme.SurfaceGlass
import com.example.solanakotlincomposescaffold.ui.theme.TextDim
import com.example.solanakotlincomposescaffold.ui.theme.TextPrimary
import com.example.solanakotlincomposescaffold.ui.theme.TextSecondary
import com.example.solanakotlincomposescaffold.util.NumberFormatter
import com.example.solanakotlincomposescaffold.viewmodel.MainViewModel
import com.example.solanakotlincomposescaffold.viewmodel.TokenItem
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender

@Composable
fun PulseScreen(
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
        // Portfolio header
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Portfolio",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    NetworkStatusDot(isConnected = viewState.canTransact)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${NumberFormatter.formatBalance(viewState.solBalance, 4)} SOL",
                    style = MaterialTheme.typography.headlineLarge,
                    color = ElectricCyan,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Network: ${viewState.currentNetwork.name.lowercase().replaceFirstChar { it.uppercase() }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextDim
                )
            }
        }

        // Transaction in-progress indicator
        val isTransacting = viewState.isBuying || viewState.isSelling
        AnimatedVisibility(
            visible = isTransacting,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                color = SurfaceGlass,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(0.5.dp, BorderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = if (viewState.isBuying) ElectricCyan else NeonViolet
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = if (viewState.isBuying) "Processing purchase..." else "Processing sale...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
            }
        }

        // Token list header with filter
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Tokens",
                style = MaterialTheme.typography.titleMedium,
                color = TextSecondary
            )
            NetworkFilterChip(
                showAll = viewState.showAllTokens,
                networkName = viewState.currentNetwork.name.lowercase()
                    .replaceFirstChar { it.uppercase() },
                onToggle = { viewModel.toggleShowAllTokens() }
            )
        }

        // Filtered token list
        val filteredTokens = viewModel.getFilteredTokens()
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.animateContentSize()
        ) {
            if (filteredTokens.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No tokens on ${viewState.currentNetwork.name.lowercase()
                            .replaceFirstChar { it.uppercase() }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextDim
                    )
                }
            }
            filteredTokens.forEach { token ->
                TokenCard(
                    token = token,
                    enabled = viewState.canTransact && viewModel.isTokenAvailable(token),
                    onBuyClick = { viewModel.openBuyDialog(token) },
                    onSellClick = { viewModel.openSellDialog(token) }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NetworkFilterChip(
    showAll: Boolean,
    networkName: String,
    onToggle: () -> Unit
) {
    FilterChip(
        selected = showAll,
        onClick = onToggle,
        label = {
            Text(
                text = if (showAll) "All Networks" else networkName,
                fontSize = 12.sp
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = TextSecondary,
            selectedContainerColor = ElectricCyan.copy(alpha = 0.15f),
            selectedLabelColor = ElectricCyan
        ),
        border = FilterChipDefaults.filterChipBorder(
            borderColor = BorderSubtle,
            selectedBorderColor = ElectricCyan
        )
    )
}

@Composable
private fun TokenCard(
    token: TokenItem,
    enabled: Boolean,
    onBuyClick: () -> Unit,
    onSellClick: () -> Unit
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            // Top row: icon, name, sparkline, price
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Token icon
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

                Spacer(modifier = Modifier.width(10.dp))

                // Name & symbol
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = token.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = token.symbol,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextDim
                    )
                }

                // Sparkline
                SparklineChart(
                    tokenName = token.name,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )

                // Price & balance
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = NumberFormatter.formatTokenPrice(token.priceInSol),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = "Bal: ${NumberFormatter.formatLargeNumber(token.userBalance)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextDim,
                        maxLines = 1
                    )
                }
            }

            // Bottom row: Buy/Sell buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onBuyClick,
                    enabled = enabled,
                    modifier = Modifier.height(32.dp),
                    contentPadding = ButtonDefaults.TextButtonContentPadding,
                    border = BorderStroke(0.5.dp, if (enabled) ElectricCyan else BorderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = ElectricCyan,
                        disabledContentColor = TextDim
                    )
                ) {
                    Text("Buy", fontSize = 12.sp)
                }

                Spacer(modifier = Modifier.width(8.dp))

                OutlinedButton(
                    onClick = onSellClick,
                    enabled = enabled && token.userBalance > 0,
                    modifier = Modifier.height(32.dp),
                    contentPadding = ButtonDefaults.TextButtonContentPadding,
                    border = BorderStroke(0.5.dp, if (enabled && token.userBalance > 0) NeonViolet else BorderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = NeonViolet,
                        disabledContentColor = TextDim
                    )
                ) {
                    Text("Sell", fontSize = 12.sp)
                }
            }

        }
    }
}
