package com.example.solanakotlincomposescaffold.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.solanakotlincomposescaffold.ui.theme.BorderSubtle
import com.example.solanakotlincomposescaffold.ui.theme.DeepSpace
import com.example.solanakotlincomposescaffold.ui.theme.ElectricCyan
import com.example.solanakotlincomposescaffold.ui.theme.NegativeRed
import com.example.solanakotlincomposescaffold.ui.theme.NeonViolet
import com.example.solanakotlincomposescaffold.ui.theme.TextPrimary
import com.example.solanakotlincomposescaffold.ui.theme.TextSecondary
import com.example.solanakotlincomposescaffold.viewmodel.NotificationType
import kotlinx.coroutines.delay

private fun inferType(message: String): NotificationType {
    val lower = message.lowercase()
    return when {
        lower.contains("failed") || lower.contains("error") ||
            lower.contains("exception") || lower.contains("invalid") ||
            lower.contains("no wallet found") -> NotificationType.ERROR
        lower.contains("bought") || lower.contains("sold") ||
            lower.contains("created") || lower.contains("succeeded") ||
            lower.contains("signed") || lower.contains("submitted") ||
            lower.contains("connected") || lower.contains("airdrop") ||
            lower.contains("disconnected") -> NotificationType.SUCCESS
        else -> NotificationType.INFO
    }
}

@Composable
fun SupernovaToast(
    message: String?,
    explicitType: NotificationType = NotificationType.INFO,
    onDismiss: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    var currentMessage by remember { mutableStateOf<String?>(null) }
    var currentType by remember { mutableStateOf(NotificationType.INFO) }

    LaunchedEffect(message) {
        if (message != null) {
            currentMessage = message
            currentType = if (explicitType != NotificationType.INFO) explicitType
                          else inferType(message)
            visible = true
            delay(3500)
            visible = false
            delay(400) // wait for exit animation
            onDismiss()
        } else {
            visible = false
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedVisibility(
            visible = visible && currentMessage != null,
            enter = slideInVertically(
                initialOffsetY = { -it },
                animationSpec = tween(350)
            ),
            exit = slideOutVertically(
                targetOffsetY = { -it },
                animationSpec = tween(300)
            )
        ) {
            val accentColor = when (currentType) {
                NotificationType.SUCCESS -> ElectricCyan
                NotificationType.ERROR -> NegativeRed
                NotificationType.INFO -> NeonViolet
            }

            Surface(
                color = DeepSpace,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(0.5.dp, accentColor.copy(alpha = 0.4f)),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Accent dot
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(accentColor, CircleShape)
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    // Message
                    Text(
                        text = currentMessage ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
