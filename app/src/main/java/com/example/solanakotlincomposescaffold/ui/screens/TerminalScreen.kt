package com.example.solanakotlincomposescaffold.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.solanakotlincomposescaffold.ui.components.GlassCard
import com.example.solanakotlincomposescaffold.ui.components.GradientButton
import com.example.solanakotlincomposescaffold.ui.components.NetworkStatusDot
import com.example.solanakotlincomposescaffold.ui.theme.BorderSubtle
import com.example.solanakotlincomposescaffold.ui.theme.ElectricCyan
import com.example.solanakotlincomposescaffold.ui.theme.NeonViolet
import com.example.solanakotlincomposescaffold.ui.theme.TextDim
import com.example.solanakotlincomposescaffold.ui.theme.TextPrimary
import com.example.solanakotlincomposescaffold.ui.theme.TextSecondary
import com.example.solanakotlincomposescaffold.util.NumberFormatter
import com.example.solanakotlincomposescaffold.viewmodel.MainViewModel
import com.funkatronics.encoders.Base58
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender
import com.solana.publickey.SolanaPublicKey

@Composable
fun TerminalScreen(
    viewModel: MainViewModel,
    intentSender: ActivityResultSender
) {
    val viewState by viewModel.viewState.collectAsState()
    val context = LocalContext.current
    val view = LocalView.current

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
                text = "Terminal",
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.width(8.dp))
            NetworkStatusDot(isConnected = viewState.canTransact)
        }
        Text(
            text = "Wallet management & developer tools",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            modifier = Modifier.padding(bottom = 24.dp)
        )

        // Account info card
        AnimatedVisibility(
            visible = viewState.canTransact,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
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
                    Text(
                        text = "Connected Wallet",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = viewState.userLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Text(
                        text = viewState.userAddress.take(20) + "..." + viewState.userAddress.takeLast(8),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "${NumberFormatter.formatBalance(viewState.solBalance, 4)} SOL",
                        style = MaterialTheme.typography.headlineLarge,
                        color = ElectricCyan,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Action buttons
        if (viewState.canTransact) {
            GradientButton(
                text = "Request Airdrop",
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    viewModel.requestAirdrop(SolanaPublicKey(Base58.decode(viewState.userAddress)))
                },
                isLoading = viewState.isAirdropping
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    viewModel.disconnect()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, ElectricCyan),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = ElectricCyan
                )
            ) {
                Text(
                    text = "Disconnect",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        } else {
            GradientButton(
                text = "Connect Wallet",
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    viewModel.connect(intentSender)
                }
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        // Dev tools section
        if (viewState.canTransact) {
            Text(
                text = "Developer Tools",
                style = MaterialTheme.typography.titleMedium,
                color = TextSecondary,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            GlassCard(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Sign message
                    OutlinedButton(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            viewModel.signMessage(intentSender, "Hello Solana!")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.5.dp, BorderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = TextPrimary
                        ),
                        enabled = !viewState.isSigning
                    ) {
                        Text("Sign a Message")
                    }

                    // Send memo
                    OutlinedButton(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            viewModel.publishMemo(intentSender, "Hello Solana!")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.5.dp, BorderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = TextPrimary
                        )
                    ) {
                        Text("Send a Memo Transaction")
                    }

                    // Explorer link
                    val memoTxSig = viewState.memoTxSignature
                    if (memoTxSig != null) {
                        OutlinedButton(
                            onClick = {
                                val url = "https://explorer.solana.com/tx/${memoTxSig}?cluster=devnet"
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                context.startActivity(intent)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.5.dp, NeonViolet),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = NeonViolet
                            )
                        ) {
                            Text("View Memo on Explorer")
                        }
                    }

                    // Sign transaction (deprecated)
                    OutlinedButton(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            viewModel.signTransaction(intentSender)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.5.dp, BorderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = TextDim
                        )
                    ) {
                        Text("Sign Transaction (deprecated)")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}
