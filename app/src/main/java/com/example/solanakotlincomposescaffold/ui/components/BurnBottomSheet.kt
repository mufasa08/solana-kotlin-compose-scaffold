package com.example.solanakotlincomposescaffold.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanakotlincomposescaffold.ui.theme.BurnCore
import com.example.solanakotlincomposescaffold.ui.theme.EmberGlow
import com.example.solanakotlincomposescaffold.ui.theme.FireOrange
import com.example.solanakotlincomposescaffold.ui.theme.FireRed
import com.example.solanakotlincomposescaffold.ui.theme.Obsidian
import com.example.solanakotlincomposescaffold.ui.theme.TextDim
import com.example.solanakotlincomposescaffold.ui.theme.TextPrimary
import com.example.solanakotlincomposescaffold.ui.theme.TextSecondary
import com.example.solanakotlincomposescaffold.util.NumberFormatter
import com.example.solanakotlincomposescaffold.viewmodel.TokenItem

@Composable
fun BurnBottomSheet(
    token: TokenItem,
    onDismiss: () -> Unit,
    onConfirmBurn: () -> Unit
) {
    val view = LocalView.current

    SupernovaSheet(onDismiss = onDismiss) {
        // Fire-themed header
        Text(
            text = "Token Pyre",
            style = MaterialTheme.typography.headlineSmall,
            color = FireOrange,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Permanently remove tokens from circulation",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            modifier = Modifier.padding(bottom = 24.dp)
        )

        // Token info card with fire accent
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            FireRed.copy(alpha = 0.1f),
                            FireOrange.copy(alpha = 0.05f),
                            Color.Transparent
                        )
                    )
                )
                .background(Color.White.copy(alpha = 0.05f))
                .padding(20.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Token icon
                if (token.iconBitmap != null) {
                    Image(
                        bitmap = token.iconBitmap.asImageBitmap(),
                        contentDescription = "${token.symbol} icon",
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color(token.color)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = token.symbol.first().toString(),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = token.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = token.symbol,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextDim
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Burn amount — large prominent display
                Text(
                    text = "BURN AMOUNT",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextDim,
                    letterSpacing = 2.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = NumberFormatter.formatLargeNumber(token.accumulatedFees),
                    style = MaterialTheme.typography.headlineMedium,
                    color = BurnCore,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${token.symbol} tokens",
                    style = MaterialTheme.typography.bodySmall,
                    color = EmberGlow
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Warning text
        Text(
            text = "This action is irreversible. Burned tokens are permanently removed from the token supply.",
            style = MaterialTheme.typography.bodySmall,
            color = TextDim,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Ignite Burn button
        val fireGradient = Brush.horizontalGradient(
            colors = listOf(FireRed, FireOrange, EmberGlow)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(fireGradient)
                .clickable {
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    onConfirmBurn()
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Ignite Burn",
                style = MaterialTheme.typography.labelLarge,
                color = Obsidian,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Cancel
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { onDismiss() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Cancel",
                style = MaterialTheme.typography.labelLarge,
                color = TextDim
            )
        }
    }
}
