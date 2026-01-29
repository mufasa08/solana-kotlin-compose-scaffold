package com.example.solanakotlincomposescaffold

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.solanakotlincomposescaffold.ui.navigation.AppNavigation
import com.example.solanakotlincomposescaffold.ui.theme.Obsidian
import com.example.solanakotlincomposescaffold.ui.theme.SolanaKotlinComposeScaffoldTheme
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sender = ActivityResultSender(this)

        setContent {
            SolanaKotlinComposeScaffoldTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Obsidian
                ) {
                    AppNavigation(intentSender = sender)
                }
            }
        }
    }
}
