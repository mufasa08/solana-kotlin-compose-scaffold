package com.example.solanakotlincomposescaffold

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.solanakotlincomposescaffold.ui.theme.SolanaKotlinComposeScaffoldTheme
import com.example.solanakotlincomposescaffold.util.NumberFormatter
import com.example.solanakotlincomposescaffold.util.TokenIconGenerator
import com.example.solanakotlincomposescaffold.viewmodel.MainViewModel
import com.example.solanakotlincomposescaffold.viewmodel.NetworkType
import com.example.solanakotlincomposescaffold.viewmodel.TokenItem
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender
import dagger.hilt.android.AndroidEntryPoint
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.platform.LocalContext
import com.solana.publickey.SolanaPublicKey
import androidx.compose.foundation.text.ClickableText
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextDecoration
import com.funkatronics.encoders.Base58

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sender = ActivityResultSender(this)

        setContent {
            SolanaKotlinComposeScaffoldTheme {
                // A surface container using the 'background' color from the theme
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Column() {
                        MainScreen(sender)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(showBackground = true)
@Composable
fun MainScreen(
    intentSender: ActivityResultSender? = null,
    viewModel: MainViewModel = hiltViewModel()
) {
    val viewState by viewModel.viewState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            Text(
                text = "Solana Compose dApp Scaffold",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .padding(all = 24.dp)
            )
        },
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = WindowInsets(12, 12, 12, 12),
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->

        LaunchedEffect(Unit) {
            viewModel.loadConnection()
        }

        LaunchedEffect(viewState.snackbarMessage) {
            viewState.snackbarMessage?.let { message ->
                snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
                viewModel.clearSnackBar()
            }
        }

        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {

            Section(
                sectionTitle = "Messages:",
            ) {
                Button(
                    onClick = {
                        if (intentSender != null && viewState.canTransact)
                            viewModel.signMessage(intentSender, "Hello Solana!")
                        else
                            viewModel.disconnect()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = "Sign a message")
                }
            }

            Section(
                sectionTitle = "Transactions:",
            ) {
                Button(
                    onClick = {
                        if (intentSender != null && viewState.canTransact)
                            viewModel.signTransaction(intentSender)
                        else
                            viewModel.disconnect()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = "Sign a Transaction (deprecated)")
                }
                Button(
                    onClick = {
                        if (intentSender != null && viewState.canTransact)
                            viewModel.publishMemo(intentSender, "Hello Solana!")
                        else
                            viewModel.disconnect()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = "Send a Memo Transaction")
                }

                val memoTxSignature = viewState.memoTxSignature
                if (memoTxSignature != null) {
                    ExplorerHyperlink(memoTxSignature)
                }
            }

            TokensSection(
                tokens = viewState.tokens,
                solBalance = viewState.solBalance,
                canTransact = viewState.canTransact,
                currentNetwork = viewState.currentNetwork,
                isCreatingToken = viewState.isCreatingToken,
                onBuyClick = { token -> viewModel.openBuyDialog(token) },
                onSellClick = { token -> viewModel.openSellDialog(token) },
                onCreateTokenClick = { viewModel.openCreateTokenDialog() },
                isTokenAvailable = { token -> viewModel.isTokenAvailable(token) }
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (viewState.canTransact)
                AccountInfo(
                    walletName = viewState.userLabel,
                    address = viewState.userAddress,
                    balance = viewState.solBalance
                )

            Row() {
                if (viewState.canTransact)
                    Button(
                        onClick = {
                            viewModel.requestAirdrop(SolanaPublicKey(Base58.decode(viewState.userAddress)))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 4.dp)
                            .fillMaxWidth()

                    ) {
                        Text("Request Airdrop")
                    }
                Button(
                    onClick = {
                        if (intentSender != null && !viewState.canTransact)
                            viewModel.connect(intentSender)
                        else
                            viewModel.disconnect()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp)
                        .fillMaxWidth()
                ) {
                    Text(if (viewState.canTransact) "Disconnect" else "Connect")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        // Buy Dialog
        if (viewState.showBuyDialog && viewState.selectedToken != null) {
            BuyDialog(
                token = viewState.selectedToken!!,
                onDismiss = { viewModel.closeBuyDialog() },
                onConfirm = { solAmount ->
                    if (intentSender != null) {
                        viewModel.buyToken(intentSender, solAmount)
                    }
                }
            )
        }

        // Sell Dialog
        if (viewState.showSellDialog && viewState.selectedToken != null) {
            SellDialog(
                token = viewState.selectedToken!!,
                onDismiss = { viewModel.closeSellDialog() },
                onConfirm = { tokenAmount ->
                    if (intentSender != null) {
                        viewModel.sellToken(intentSender, tokenAmount)
                    }
                }
            )
        }

        // Create Token Dialog
        if (viewState.showCreateTokenDialog) {
            CreateTokenDialog(
                onDismiss = { viewModel.closeCreateTokenDialog() },
                onConfirm = { tokenName, tokenSymbol ->
                    if (intentSender != null) {
                        viewModel.createToken(intentSender, tokenName, tokenSymbol)
                    }
                }
            )
        }
    }
}


@Composable
fun Section(sectionTitle: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.padding(bottom = 16.dp)) {
        Text(
            text = sectionTitle,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        content()
    }
}

@Composable
fun AccountInfo(walletName: String, address: String, balance: Double) {
    Card(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .padding(bottom = 8.dp)
            .fillMaxWidth()
            .border(1.dp, Color.Black, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "Connected Wallet",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
            )
            // Wallet name and address
            Text(
                text = "$walletName ($address)",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.Gray
            )


            Spacer(modifier = Modifier.height(8.dp))

            // Account balance
            Text(
                text = "${NumberFormatter.formatBalance(balance, 4)} SOL",
                style = MaterialTheme.typography.headlineLarge
            )
        }
    }
}

@Composable
fun ExplorerHyperlink(txSignature: String) {
    val context = LocalContext.current
    val url = "https://explorer.solana.com/tx/${txSignature}?cluster=devnet"
    val annotatedText = AnnotatedString.Builder("View your memo on the ").apply {
        pushStyle(
            SpanStyle(
                color = Color.Blue,
                textDecoration = TextDecoration.Underline,
                fontSize = 16.sp
            )
        )
        append("explorer.")
    }

    ClickableText(
        text = annotatedText.toAnnotatedString(),
        onClick = {
            openUrl(context, url)
        }
    )
}

fun openUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    context.startActivity(intent)
}

@Composable
fun TokensSection(
    tokens: List<TokenItem>,
    solBalance: Double,
    canTransact: Boolean,
    currentNetwork: NetworkType,
    isCreatingToken: Boolean,
    onBuyClick: (TokenItem) -> Unit,
    onSellClick: (TokenItem) -> Unit,
    onCreateTokenClick: () -> Unit,
    isTokenAvailable: (TokenItem) -> Boolean
) {
    Section(sectionTitle = "Tokens:") {
        Card(
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .border(1.dp, Color(0xFF9C27B0), RoundedCornerShape(12.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SOL Balance",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${NumberFormatter.formatBalance(solBalance, 4)} SOL",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Create New Token button
        Button(
            onClick = onCreateTokenClick,
            enabled = canTransact && !isCreatingToken,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            if (isCreatingToken) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Creating Token...")
            } else {
                Text("Create New Token")
            }
        }

        // Network indicator
        Text(
            text = "Network: ${currentNetwork.name.lowercase().replaceFirstChar { it.uppercase() }}",
            style = MaterialTheme.typography.bodySmall,
            color = Color.Gray,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        tokens.forEach { token ->
            val available = isTokenAvailable(token)
            TokenRow(
                token = token,
                enabled = canTransact && available,
                isAvailable = available,
                onBuyClick = { onBuyClick(token) },
                onSellClick = { onSellClick(token) }
            )
        }
    }
}

@Composable
fun TokenRow(
    token: TokenItem,
    enabled: Boolean,
    isAvailable: Boolean,
    onBuyClick: () -> Unit,
    onSellClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Token icon — use generated bitmap or fallback letter circle
                if (token.iconBitmap != null) {
                    Image(
                        bitmap = token.iconBitmap.asImageBitmap(),
                        contentDescription = "${token.symbol} icon",
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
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

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = token.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = token.symbol,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    Text(
                        text = NumberFormatter.formatTokenPrice(token.priceInSol),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Bal: ${NumberFormatter.formatLargeNumber(token.userBalance)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                }

                Button(
                    onClick = onBuyClick,
                    enabled = enabled,
                    modifier = Modifier.height(32.dp),
                    contentPadding = ButtonDefaults.TextButtonContentPadding
                ) {
                    Text("Buy", fontSize = 12.sp)
                }

                Spacer(modifier = Modifier.width(4.dp))

                OutlinedButton(
                    onClick = onSellClick,
                    enabled = enabled && token.userBalance > 0,
                    modifier = Modifier.height(32.dp),
                    contentPadding = ButtonDefaults.TextButtonContentPadding
                ) {
                    Text("Sell", fontSize = 12.sp)
                }
            }

            // "Not on this network" badge
            if (!isAvailable) {
                Card(
                    shape = RoundedCornerShape(4.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFFFF3E0)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
                ) {
                    Text(
                        text = "Not available on this network",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE65100),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuyDialog(
    token: TokenItem,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var solAmountText by remember { mutableStateOf("") }
    var selectedChip by remember { mutableStateOf(-1) }
    val quickAmounts = listOf(0.01, 0.1, 1.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (token.iconBitmap != null) {
                    Image(
                        bitmap = token.iconBitmap.asImageBitmap(),
                        contentDescription = "${token.symbol} icon",
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(token.color)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = token.symbol.first().toString(),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text("Buy ${token.symbol}")
            }
        },
        text = {
            Column {
                Text(
                    text = "Price: ${NumberFormatter.formatTokenPrice(token.priceInSol)} per ${token.symbol}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    quickAmounts.forEachIndexed { index, amount ->
                        FilterChip(
                            selected = selectedChip == index,
                            onClick = {
                                selectedChip = index
                                solAmountText = amount.toString()
                            },
                            label = { Text("$amount SOL") }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = solAmountText,
                    onValueChange = {
                        solAmountText = it
                        selectedChip = -1
                    },
                    label = { Text("SOL Amount") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                val amount = solAmountText.toDoubleOrNull()
                if (amount != null && amount > 0 && token.priceInSol > 0) {
                    val tokensReceived = amount / token.priceInSol
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "You will receive ~${NumberFormatter.formatLargeNumber(tokensReceived)} ${token.symbol}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = solAmountText.toDoubleOrNull()
                    if (amount != null && amount > 0) {
                        onConfirm(amount)
                    }
                },
                enabled = solAmountText.toDoubleOrNull()?.let { it > 0 } == true
            ) {
                Text("Confirm Buy")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SellDialog(
    token: TokenItem,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var tokenAmountText by remember { mutableStateOf("") }
    var selectedChip by remember { mutableStateOf(-1) }
    val quickPercentages = listOf(0.25, 0.50, 1.0)
    val quickLabels = listOf("25%", "50%", "100%")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (token.iconBitmap != null) {
                    Image(
                        bitmap = token.iconBitmap.asImageBitmap(),
                        contentDescription = "${token.symbol} icon",
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(token.color)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = token.symbol.first().toString(),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sell ${token.symbol}")
            }
        },
        text = {
            Column {
                Text(
                    text = "Balance: ${NumberFormatter.formatLargeNumber(token.userBalance)} ${token.symbol}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                Text(
                    text = "Price: ${NumberFormatter.formatTokenPrice(token.priceInSol)} per ${token.symbol}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    quickPercentages.forEachIndexed { index, pct ->
                        FilterChip(
                            selected = selectedChip == index,
                            onClick = {
                                selectedChip = index
                                val amount = token.userBalance * pct
                                tokenAmountText = String.format("%.2f", amount)
                            },
                            label = { Text(quickLabels[index]) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = tokenAmountText,
                    onValueChange = {
                        tokenAmountText = it
                        selectedChip = -1
                    },
                    label = { Text("${token.symbol} Amount") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                val amount = tokenAmountText.toDoubleOrNull()
                if (amount != null && amount > 0) {
                    val solReceived = amount * token.priceInSol
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "You will receive ~${NumberFormatter.formatSmallPrice(solReceived)} SOL",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = tokenAmountText.toDoubleOrNull()
                    if (amount != null && amount > 0) {
                        onConfirm(amount)
                    }
                },
                enabled = tokenAmountText.toDoubleOrNull()?.let { it > 0 && it <= token.userBalance } == true
            ) {
                Text("Confirm Sell")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateTokenDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var tokenName by remember { mutableStateOf("") }
    var tokenSymbol by remember { mutableStateOf("") }

    // Generate live preview icon
    val previewIcon = remember(tokenName, tokenSymbol) {
        if (tokenName.isNotBlank() && tokenSymbol.length >= 2) {
            TokenIconGenerator.generateIcon(tokenName, tokenSymbol.uppercase())
        } else null
    }

    val isValid = tokenName.isNotBlank() && tokenSymbol.length >= 2

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Create Memecoin")
        },
        text = {
            Column {
                // Live icon preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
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
                                .background(Color(0xFFBDBDBD)),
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

                OutlinedTextField(
                    value = tokenName,
                    onValueChange = {
                        if (it.length <= 32) tokenName = it
                    },
                    label = { Text("Token Name") },
                    placeholder = { Text("e.g. Doge Moon Rocket") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = tokenSymbol,
                    onValueChange = { value ->
                        val filtered = value.uppercase().filter { it.isLetter() }
                        if (filtered.length <= 8) tokenSymbol = filtered
                    },
                    label = { Text("Symbol") },
                    placeholder = { Text("e.g. DMR") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Tokenomics summary
                Card(
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Tokenomics",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        TokenomicsRow("Total Supply", "1,000,000")
                        TokenomicsRow("Decimals", "6")
                        TokenomicsRow("Creator Share", "5% (50K)")
                        TokenomicsRow("LP Locked", "95% (950K)")
                        TokenomicsRow("LP SOL Seed", "0.5 SOL")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Cost: ~0.5 SOL + rent + fees",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isValid) {
                        onConfirm(tokenName.trim(), tokenSymbol.uppercase().trim())
                    }
                },
                enabled = isValid
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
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
            color = Color.Gray
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold
        )
    }
}
