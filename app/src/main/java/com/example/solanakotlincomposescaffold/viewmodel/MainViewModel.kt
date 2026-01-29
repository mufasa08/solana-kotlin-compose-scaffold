package com.example.solanakotlincomposescaffold.viewmodel

import android.graphics.Bitmap
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanakotlincomposescaffold.BuildConfig
import com.example.solanakotlincomposescaffold.usecase.AccountBalanceUseCase
import com.example.solanakotlincomposescaffold.usecase.ConfirmTransactionUseCase
import com.example.solanakotlincomposescaffold.usecase.Connected
import com.example.solanakotlincomposescaffold.usecase.AiDescriptionUseCase
import com.example.solanakotlincomposescaffold.usecase.CreateTokenUseCase
import com.example.solanakotlincomposescaffold.usecase.IpfsUploadUseCase
import com.example.solanakotlincomposescaffold.usecase.MemoTransactionUseCase
import com.example.solanakotlincomposescaffold.usecase.MetaplexMetadataUseCase
import com.example.solanakotlincomposescaffold.usecase.PersistedToken
import com.example.solanakotlincomposescaffold.usecase.PersistenceUseCase
import com.example.solanakotlincomposescaffold.usecase.RequestAirdropUseCase
import com.example.solanakotlincomposescaffold.usecase.SendTransactionsUseCase
import com.example.solanakotlincomposescaffold.usecase.TransferSolUseCase
import com.example.solanakotlincomposescaffold.util.NumberFormatter
import com.example.solanakotlincomposescaffold.util.TokenIconGenerator
import com.funkatronics.encoders.Base58
import com.solana.publickey.SolanaPublicKey
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender
import com.solana.mobilewalletadapter.clientlib.MobileWalletAdapter
import com.solana.mobilewalletadapter.clientlib.TransactionResult
import com.solana.mobilewalletadapter.clientlib.successPayload
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.util.Log
import javax.inject.Inject

enum class NetworkType {
    MAINNET, DEVNET, TESTNET, ANY;

    companion object {
        fun fromRpcUri(uri: String): NetworkType {
            return when {
                uri.contains("mainnet") -> MAINNET
                uri.contains("testnet") -> TESTNET
                else -> DEVNET // default to devnet
            }
        }
    }
}

enum class NotificationType {
    SUCCESS, ERROR, INFO
}

data class TokenItem(
    val name: String,
    val symbol: String,
    val priceInSol: Double,
    val userBalance: Double = 0.0,
    val color: Long,
    val availableOn: NetworkType = NetworkType.ANY,
    val mintAddress: String? = null,
    val iconBitmap: Bitmap? = null,
    val swapFeePct: Int = 0,
    val burnFees: Boolean = false,
    val accumulatedFees: Double = 0.0
)

data class MainViewState(
    val isLoading: Boolean = false,
    val canTransact: Boolean = false,
    val solBalance: Double = 0.0,
    val userAddress: String = "",
    val userLabel: String = "",
    val walletFound: Boolean = true,
    val memoTxSignature: String? = null,
    val snackbarMessage: String? = null,
    val notificationType: NotificationType = NotificationType.INFO,
    val tokens: List<TokenItem> = emptyList(),
    val showBuyDialog: Boolean = false,
    val showSellDialog: Boolean = false,
    val selectedToken: TokenItem? = null,
    val lastSwapTxSignature: String? = null,
    val showCreateTokenDialog: Boolean = false,
    val isCreatingToken: Boolean = false,
    val lastCreatedTokenSignature: String? = null,
    val currentNetwork: NetworkType = NetworkType.DEVNET,
    val isBuying: Boolean = false,
    val isSelling: Boolean = false,
    val isAirdropping: Boolean = false,
    val isSigning: Boolean = false,
    val showAllTokens: Boolean = false,
    val showBurnDialog: Boolean = false,
    val burnTarget: TokenItem? = null,
    val showBurnEffect: Boolean = false,
    val lastBurnedSymbol: String = ""
)

data class TokenCreationParams(
    val name: String,
    val symbol: String,
    val description: String,
    val totalSupply: Long,        // e.g. 1_000_000
    val creatorSharePct: Int,     // e.g. 5 (means 5%)
    val imageBitmap: Bitmap?,     // generated icon or gallery pick
    val swapFeePct: Int = 0,      // 0-10% fee on buys/sells
    val burnFees: Boolean = false  // if true, fees are accumulated for later burn
)

@HiltViewModel
class MainViewModel @Inject constructor(
    private val walletAdapter: MobileWalletAdapter,
    private val persistenceUseCase: PersistenceUseCase
): ViewModel() {

    companion object {
        private const val TAG = "MainViewModel"
    }

    private val rpcUri = BuildConfig.RPC_URI.toUri()
    private val currentNetwork = NetworkType.fromRpcUri(BuildConfig.RPC_URI)

    private fun MainViewState.updateViewState() {
        _state.update { this }
    }

    private val _state = MutableStateFlow(MainViewState(currentNetwork = currentNetwork))

    // Dummy vault address for simulated token purchases (devnet only)
    // "11111111111111111111111111111112" = 31 zero bytes + 0x01
    // Using raw bytes to avoid multimult:0.2.0 Base58 decoder bugs on near-all-ones strings
    private val vaultAddress = SolanaPublicKey(ByteArray(32).also { it[31] = 1 })

    val viewState: StateFlow<MainViewState>
        get() = _state

    init {
        initTokens()
    }

    /**
     * If transact() fails with an authorization error (stale auth token / network mismatch),
     * clear the token so the next attempt does a fresh authorize instead of reauthorize.
     */
    private suspend fun <T> withAuthRetry(
        action: suspend () -> TransactionResult<T>
    ): TransactionResult<T> {
        val result = action()
        if (result is TransactionResult.Failure &&
            result.e.message?.contains("authorization") == true
        ) {
            Log.w(TAG, "withAuthRetry: auth failed, clearing token and retrying", result.e)
            walletAdapter.authToken = null
            return action()
        }
        return result
    }

    fun isTokenAvailable(token: TokenItem): Boolean {
        return token.availableOn == NetworkType.ANY || token.availableOn == currentNetwork
    }

    fun toggleShowAllTokens() {
        _state.update { it.copy(showAllTokens = !it.showAllTokens) }
    }

    fun getFilteredTokens(): List<TokenItem> {
        val state = _state.value
        return if (state.showAllTokens) {
            state.tokens
        } else {
            state.tokens.filter { isTokenAvailable(it) }
        }
    }

    private fun initTokens() {
        val hardcodedTokens = listOf(
            TokenItem("USD Coin", "USDC", 0.0062, 0.0, 0xFF4CAF50, availableOn = NetworkType.MAINNET),
            TokenItem("Bonk", "BONK", 0.000000019, 0.0, 0xFFFF9800, availableOn = NetworkType.MAINNET),
            TokenItem("Jito", "JTO", 0.017, 0.0, 0xFF9C27B0, availableOn = NetworkType.MAINNET),
            TokenItem("dogwifhat", "WIF", 0.0048, 0.0, 0xFFE91E63, availableOn = NetworkType.MAINNET),
            TokenItem("Jupiter", "JUP", 0.0039, 0.0, 0xFF2196F3, availableOn = NetworkType.MAINNET)
        )

        val userTokens = persistenceUseCase.loadUserTokens().map { pt ->
            TokenItem(
                name = pt.name,
                symbol = pt.symbol,
                priceInSol = pt.priceInSol,
                userBalance = pt.userBalance,
                color = pt.color,
                availableOn = try { NetworkType.valueOf(pt.availableOn) } catch (_: Exception) { NetworkType.ANY },
                mintAddress = pt.mintAddress,
                iconBitmap = TokenIconGenerator.generateIcon(pt.name, pt.symbol),
                swapFeePct = pt.swapFeePct,
                burnFees = pt.burnFees,
                accumulatedFees = pt.accumulatedFees
            )
        }

        _state.update { it.copy(tokens = hardcodedTokens + userTokens) }
    }

    fun openBuyDialog(token: TokenItem) {
        _state.update { it.copy(showBuyDialog = true, selectedToken = token) }
    }

    fun closeBuyDialog() {
        _state.update { it.copy(showBuyDialog = false, selectedToken = null) }
    }

    fun openSellDialog(token: TokenItem) {
        _state.update { it.copy(showSellDialog = true, selectedToken = token) }
    }

    fun closeSellDialog() {
        _state.update { it.copy(showSellDialog = false, selectedToken = null) }
    }

    fun openCreateTokenDialog() {
        _state.update { it.copy(showCreateTokenDialog = true) }
    }

    fun closeCreateTokenDialog() {
        _state.update { it.copy(showCreateTokenDialog = false) }
    }

    fun openBurnDialog(token: TokenItem) {
        _state.update { it.copy(showBurnDialog = true, burnTarget = token) }
    }

    fun closeBurnDialog() {
        _state.update { it.copy(showBurnDialog = false, burnTarget = null) }
    }

    fun executeBurn() {
        val token = _state.value.burnTarget ?: return
        val burnAmount = token.accumulatedFees
        if (burnAmount <= 0) return

        _state.update { state ->
            val updatedTokens = state.tokens.map { t ->
                if (t.symbol == token.symbol && t.mintAddress != null) {
                    t.copy(accumulatedFees = 0.0)
                } else t
            }
            state.copy(
                tokens = updatedTokens,
                showBurnDialog = false,
                burnTarget = null,
                showBurnEffect = true,
                lastBurnedSymbol = token.symbol
            )
        }
        persistUserTokens()

        // Auto-dismiss fire effect after animation duration
        viewModelScope.launch {
            kotlinx.coroutines.delay(2500L)
            _state.update { it.copy(showBurnEffect = false) }
            notify(
                "Burned ${NumberFormatter.formatLargeNumber(burnAmount)} ${token.symbol} tokens",
                NotificationType.SUCCESS
            )
        }
    }

    fun dismissBurnEffect() {
        _state.update { it.copy(showBurnEffect = false) }
    }

    fun toggleBurnFees(token: TokenItem) {
        _state.update { state ->
            val updatedTokens = state.tokens.map { t ->
                if (t.symbol == token.symbol && t.mintAddress != null) {
                    t.copy(burnFees = !t.burnFees)
                } else t
            }
            val newBurn = !token.burnFees
            state.copy(
                tokens = updatedTokens,
                snackbarMessage = "Fee burn ${if (newBurn) "enabled" else "disabled"} for ${token.symbol}",
                notificationType = NotificationType.INFO
            )
        }
        persistUserTokens()
    }

    /**
     * Submit a signed transaction via RPC with retry, then wait for confirmation
     * before returning the signature. Returns null and shows snackbar on failure.
     */
    private suspend fun submitAndConfirm(signedTxBytes: ByteArray, label: String): String? {
        val maxRetries = 3
        var lastError: Exception? = null
        var submitted = false
        for (attempt in 1..maxRetries) {
            try {
                withContext(Dispatchers.IO) {
                    SendTransactionsUseCase(rpcUri, listOf(signedTxBytes))
                }
                submitted = true
                break
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "$label: RPC submit attempt $attempt/$maxRetries failed: ${e.javaClass.simpleName}: ${e.message}")
                if (attempt < maxRetries) {
                    kotlinx.coroutines.delay(1000L * attempt)
                }
            }
        }
        if (!submitted) {
            Log.e(TAG, "$label: all RPC submit attempts failed", lastError)
            _state.update { it.copy(snackbarMessage = "$label failed: ${lastError?.message}") }
            return null
        }

        // Extract signature from signed TX bytes (byte 0 = sig count, bytes 1-64 = first signature)
        val sigBytes = signedTxBytes.copyOfRange(1, 65)
        val sig = Base58.encodeToString(sigBytes)
        Log.d(TAG, "$label: submitted! sig=$sig")

        // Wait for confirmation so balance refresh shows updated value
        try {
            withContext(Dispatchers.IO) {
                ConfirmTransactionUseCase(rpcUri, sig)
            }
        } catch (e: Exception) {
            Log.w(TAG, "$label: confirmation wait failed (tx may still succeed): ${e.message}")
        }

        return sig
    }

    fun buyToken(sender: ActivityResultSender, solAmount: Double) {
        val token = _state.value.selectedToken ?: return
        val userAddr = _state.value.userAddress
        if (userAddr.isEmpty()) {
            _state.update { it.copy(snackbarMessage = "Please connect wallet first") }
            return
        }
        closeBuyDialog()

        viewModelScope.launch {
            _state.update { it.copy(isBuying = true) }
            try {
                val lamports = (solAmount * 1_000_000_000).toLong()
                val wallet = SolanaPublicKey(Base58.decode(userAddr))

                // Build transaction BEFORE opening wallet so Phantom only signs
                val transferTx = TransferSolUseCase(rpcUri, wallet, vaultAddress, lamports)
                val txBytes = transferTx.serialize()

                val result = withAuthRetry {
                    walletAdapter.transact(sender) {
                        signTransactions(arrayOf(txBytes))
                    }
                }

                when (result) {
                    is TransactionResult.Success -> {
                        val signedTxBytes = result.successPayload?.signedPayloads?.first()
                        if (signedTxBytes == null) {
                            _state.update { it.copy(snackbarMessage = "No signed payload returned") }
                            return@launch
                        }

                        // Submit signed transaction via RPC with retry
                        val sig = submitAndConfirm(signedTxBytes, "Buy")
                            ?: return@launch

                        val grossTokens = solAmount / token.priceInSol
                        val feePct = token.swapFeePct
                        val feeTokens = if (feePct > 0) grossTokens * feePct / 100.0 else 0.0
                        val tokensReceived = grossTokens - feeTokens
                        _state.update { state ->
                            val updatedTokens = state.tokens.map { t ->
                                if (t.symbol == token.symbol) {
                                    t.copy(
                                        userBalance = t.userBalance + tokensReceived,
                                        accumulatedFees = if (t.burnFees) t.accumulatedFees + feeTokens else t.accumulatedFees
                                    )
                                }
                                else t
                            }
                            val feeMsg = if (feePct > 0) " ($feePct% fee: ${String.format("%.2f", feeTokens)})" else ""
                            state.copy(
                                snackbarMessage = "Bought ${String.format("%.2f", tokensReceived)} ${token.symbol} for $solAmount SOL$feeMsg",
                                lastSwapTxSignature = sig,
                                tokens = updatedTokens
                            )
                        }

                        persistUserTokens()
                        getBalance(wallet)
                    }
                    is TransactionResult.NoWalletFound -> {
                        _state.update { it.copy(snackbarMessage = "No wallet found") }
                    }
                    is TransactionResult.Failure -> {
                        _state.update { it.copy(snackbarMessage = "Buy failed: ${result.e.message}") }
                    }
                }
            } catch (e: Exception) {
                _state.update { it.copy(snackbarMessage = "Buy failed: ${e.message}") }
            } finally {
                _state.update { it.copy(isBuying = false) }
            }
        }
    }

    fun sellToken(sender: ActivityResultSender, tokenAmount: Double) {
        val token = _state.value.selectedToken ?: return
        val userAddr = _state.value.userAddress
        if (userAddr.isEmpty()) {
            _state.update { it.copy(snackbarMessage = "Please connect wallet first") }
            return
        }
        closeSellDialog()

        viewModelScope.launch {
            _state.update { it.copy(isSelling = true) }
            try {
                val solAmount = tokenAmount * token.priceInSol
                val lamports = (solAmount * 1_000_000_000).toLong()

                if (lamports <= 0) {
                    _state.update { it.copy(snackbarMessage = "Amount too small to sell") }
                    return@launch
                }

                val wallet = SolanaPublicKey(Base58.decode(userAddr))

                // Build transaction BEFORE opening wallet so Phantom only signs
                val transferTx = TransferSolUseCase(rpcUri, wallet, vaultAddress, lamports)
                val txBytes = transferTx.serialize()

                val result = withAuthRetry {
                    walletAdapter.transact(sender) {
                        signTransactions(arrayOf(txBytes))
                    }
                }

                when (result) {
                    is TransactionResult.Success -> {
                        val signedTxBytes = result.successPayload?.signedPayloads?.first()
                        if (signedTxBytes == null) {
                            _state.update { it.copy(snackbarMessage = "No signed payload returned") }
                            return@launch
                        }

                        // Submit signed transaction via RPC with retry
                        val sig = submitAndConfirm(signedTxBytes, "Sell")
                            ?: return@launch

                        val feePct = token.swapFeePct
                        val feeTokens = if (feePct > 0) tokenAmount * feePct / 100.0 else 0.0
                        val netSolReceived = solAmount * (1.0 - feePct / 100.0)

                        _state.update { state ->
                            val updatedTokens = state.tokens.map { t ->
                                if (t.symbol == token.symbol) t.copy(
                                    userBalance = (t.userBalance - tokenAmount).coerceAtLeast(0.0),
                                    accumulatedFees = if (t.burnFees) t.accumulatedFees + feeTokens else t.accumulatedFees
                                )
                                else t
                            }
                            val feeMsg = if (feePct > 0) " ($feePct% fee)" else ""
                            state.copy(
                                snackbarMessage = "Sold ${String.format("%.2f", tokenAmount)} ${token.symbol} for ${String.format("%.4f", netSolReceived)} SOL$feeMsg",
                                lastSwapTxSignature = sig,
                                tokens = updatedTokens
                            )
                        }

                        persistUserTokens()
                        getBalance(wallet)
                    }
                    is TransactionResult.NoWalletFound -> {
                        _state.update { it.copy(snackbarMessage = "No wallet found") }
                    }
                    is TransactionResult.Failure -> {
                        _state.update { it.copy(snackbarMessage = "Sell failed: ${result.e.message}") }
                    }
                }
            } catch (e: Exception) {
                _state.update { it.copy(snackbarMessage = "Sell failed: ${e.message}") }
            } finally {
                _state.update { it.copy(isSelling = false) }
            }
        }
    }

    fun createToken(sender: ActivityResultSender, params: TokenCreationParams) {
        val tokenName = params.name
        val upperSymbol = params.symbol.uppercase()
        val userAddr = _state.value.userAddress
        if (userAddr.isEmpty()) {
            _state.update { it.copy(snackbarMessage = "Please connect wallet first") }
            return
        }

        // Check for duplicate symbol
        val existingSymbols = _state.value.tokens.map { it.symbol.uppercase() }
        if (upperSymbol in existingSymbols) {
            _state.update { it.copy(snackbarMessage = "Token with symbol $upperSymbol already exists") }
            return
        }

        _state.update { it.copy(isCreatingToken = true, showCreateTokenDialog = false) }

        viewModelScope.launch {
            try {
                val wallet = SolanaPublicKey(Base58.decode(userAddr))
                val creatorBalance = params.totalSupply * params.creatorSharePct / 100.0

                // === TX1: Create SPL token (parameterized supply/share) ===
                // Build transaction BEFORE opening wallet so Phantom only signs
                Log.d(TAG, "createToken: TX1 — building transaction for symbol=$upperSymbol, supply=${params.totalSupply}, creator=${params.creatorSharePct}%")
                val createTx = CreateTokenUseCase(
                    rpcUri, wallet, upperSymbol,
                    totalSupply = params.totalSupply,
                    creatorSharePct = params.creatorSharePct
                )
                val createTxBytes = createTx.serialize()
                Log.d(TAG, "createToken: TX1 built, ${createTxBytes.size} bytes, opening wallet for signing")

                val result = withAuthRetry {
                    walletAdapter.transact(sender) {
                        signTransactions(arrayOf(createTxBytes))
                    }
                }

                when (result) {
                    is TransactionResult.Success -> {
                        val signedTxBytes = result.successPayload?.signedPayloads?.first()
                        if (signedTxBytes == null) {
                            _state.update { it.copy(snackbarMessage = "No signed payload returned", isCreatingToken = false) }
                            return@launch
                        }

                        Log.d(TAG, "createToken: TX1 signed ${signedTxBytes.size} bytes, submitting via RPC")

                        val sig = submitAndConfirm(signedTxBytes, "Create token")
                        if (sig == null) {
                            _state.update { it.copy(isCreatingToken = false) }
                            return@launch
                        }

                        val icon = params.imageBitmap ?: TokenIconGenerator.generateIcon(tokenName, upperSymbol)
                        val addresses = CreateTokenUseCase.deriveAddresses(wallet, upperSymbol)

                        val newToken = TokenItem(
                            name = tokenName,
                            symbol = upperSymbol,
                            priceInSol = 0.000001,
                            userBalance = creatorBalance,
                            color = 0xFF7C4DFF,
                            availableOn = currentNetwork,
                            mintAddress = addresses.mintAddress.base58(),
                            iconBitmap = icon,
                            swapFeePct = params.swapFeePct,
                            burnFees = params.burnFees,
                            accumulatedFees = 0.0
                        )

                        _state.update { state ->
                            state.copy(
                                tokens = state.tokens + newToken,
                                lastCreatedTokenSignature = sig
                            )
                        }
                        persistUserTokens()

                        // === TX2: Metaplex metadata (if API keys configured) ===
                        var metadataAttached = false
                        try {
                            val pinataKey = BuildConfig.PINATA_API_KEY
                            val anthropicKey = BuildConfig.ANTHROPIC_API_KEY

                            if (pinataKey.isNotBlank()) {
                                Log.d(TAG, "createToken: TX2 — preparing Metaplex metadata")

                                // Generate AI description if user left it empty
                                val description = if (params.description.isBlank() && anthropicKey.isNotBlank()) {
                                    Log.d(TAG, "createToken: generating AI description")
                                    AiDescriptionUseCase(tokenName, upperSymbol)
                                } else if (params.description.isBlank()) {
                                    "$tokenName ($upperSymbol) - A Solana token"
                                } else {
                                    params.description
                                }

                                // Upload to IPFS
                                Log.d(TAG, "createToken: uploading to IPFS")
                                val metadataUri = IpfsUploadUseCase(
                                    name = tokenName,
                                    symbol = upperSymbol,
                                    description = description,
                                    imageBitmap = icon
                                )

                                if (metadataUri.isNotBlank()) {
                                    Log.d(TAG, "createToken: TX2 — building Metaplex instruction with uri=$metadataUri")
                                    // Build TX2 BEFORE opening wallet so Phantom only signs
                                    val metaTx = MetaplexMetadataUseCase(
                                        rpcUri, wallet, addresses.mintAddress,
                                        tokenName, upperSymbol, metadataUri
                                    )
                                    val metaTxBytes = metaTx.serialize()

                                    val tx2Result = withAuthRetry {
                                        walletAdapter.transact(sender) {
                                            signTransactions(arrayOf(metaTxBytes))
                                        }
                                    }

                                    when (tx2Result) {
                                        is TransactionResult.Success -> {
                                            val signedTx2 = tx2Result.successPayload?.signedPayloads?.first()
                                            if (signedTx2 != null) {
                                                val metaSig = submitAndConfirm(signedTx2, "Attach metadata")
                                                metadataAttached = metaSig != null
                                                if (metadataAttached) {
                                                    Log.d(TAG, "createToken: TX2 metadata attached! sig=$metaSig")
                                                }
                                            }
                                        }
                                        is TransactionResult.Failure -> {
                                            Log.w(TAG, "createToken: TX2 wallet signing failed: ${tx2Result.e.message}")
                                        }
                                        is TransactionResult.NoWalletFound -> {
                                            Log.w(TAG, "createToken: TX2 no wallet found")
                                        }
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            Log.w(TAG, "createToken: TX2 metadata failed (token still created): ${e.message}")
                        }

                        val metaMsg = if (metadataAttached) " with on-chain metadata" else ""
                        notify("Created $upperSymbol$metaMsg! Tx: ${sig.take(16)}...", NotificationType.SUCCESS)

                        if (!metadataAttached && BuildConfig.PINATA_API_KEY.isBlank()) {
                            // Delayed info notification about missing metadata
                            Log.i(TAG, "createToken: no API keys configured, metadata skipped")
                        }

                        _state.update { it.copy(isCreatingToken = false) }
                        getBalance(wallet)
                    }
                    is TransactionResult.NoWalletFound -> {
                        _state.update { it.copy(snackbarMessage = "No wallet found", isCreatingToken = false) }
                    }
                    is TransactionResult.Failure -> {
                        Log.e(TAG, "createToken: TransactionResult.Failure", result.e)
                        _state.update { it.copy(snackbarMessage = "Token creation failed: ${result.e.message}", isCreatingToken = false) }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "createToken: exception: ${e.javaClass.simpleName}: ${e.message}")
                e.cause?.let { Log.e(TAG, "createToken: caused by: ${it.javaClass.simpleName}: ${it.message}") }
                Log.e(TAG, "createToken: stacktrace", e)
                _state.update { it.copy(snackbarMessage = "Token creation failed: ${e.message}", isCreatingToken = false) }
            }
        }
    }

    fun loadConnection() {
        val persistedConn = persistenceUseCase.getWalletConnection()

        if (persistedConn is Connected) {
            _state.value.copy(
                isLoading = true,
                canTransact = true,
                userAddress = persistedConn.publicKey.base58(),
                userLabel = persistedConn.accountLabel,
            ).updateViewState()

            getBalance(persistedConn.publicKey)

            _state.value.copy(
                isLoading = false,
                snackbarMessage = "Successfully auto-connected to: \n" + persistedConn.publicKey.base58() + "."
            ).updateViewState()

            walletAdapter.authToken = persistedConn.authToken
        }
    }

    fun connect(sender: ActivityResultSender) {
        viewModelScope.launch {
            when (val result = walletAdapter.connect(sender)) {
                is TransactionResult.Success -> {
                    val currentConn = Connected(
                        SolanaPublicKey(result.authResult.publicKey),
                        result.authResult.accountLabel ?: "",
                        result.authResult.authToken
                    )

                    persistenceUseCase.persistConnection(
                        currentConn.publicKey,
                        currentConn.accountLabel,
                        currentConn.authToken
                    )

                    _state.value.copy(
                        isLoading = true,
                        userAddress = currentConn.publicKey.base58(),
                        userLabel = currentConn.accountLabel
                    ).updateViewState()

                    getBalance(currentConn.publicKey)

                    _state.value.copy(
                        isLoading = false,
                        canTransact = true,
                        snackbarMessage = "Successfully connected to: \n" + currentConn.publicKey.base58() + "."
                    ).updateViewState()
                }

                is TransactionResult.NoWalletFound -> {
                    _state.value.copy(
                        walletFound = false,
                        snackbarMessage = "No wallet found."
                    ).updateViewState()

                }

                is TransactionResult.Failure -> {
                    Log.e(TAG, "connect: failed", result.e)
                    _state.value.copy(
                        isLoading = false,
                        canTransact = false,
                        userAddress = "",
                        userLabel = "",
                        snackbarMessage = "Failed connecting to wallet: " + result.e.message
                    ).updateViewState()
                }
            }
        }
    }

    fun signMessage(sender: ActivityResultSender, message: String) {
        viewModelScope.launch {
            _state.update { it.copy(isSigning = true) }
            try {
                val result = walletAdapter.transact(sender) {
                    signMessagesDetached(arrayOf(message.toByteArray()), arrayOf((it.accounts.first().publicKey)))
                }

                _state.value = when (result) {
                    is TransactionResult.Success -> {
                        val signatureBytes = result.successPayload?.messages?.first()?.signatures?.first()
                        _state.value.copy(
                            snackbarMessage = signatureBytes?.let {
                                "Message signed: ${Base58.encodeToString(it)}"
                            } ?: "Incorrect payload returned"
                        )
                    }
                    is TransactionResult.NoWalletFound -> {
                        _state.value.copy(snackbarMessage = "No wallet found")
                    }
                    is TransactionResult.Failure -> {
                        _state.value.copy(snackbarMessage = "Message signing failed: ${result.e.message}")
                    }
                }.also { it.updateViewState() }
            } finally {
                _state.update { it.copy(isSigning = false) }
            }
        }
    }

    fun signTransaction(sender: ActivityResultSender ) {
        viewModelScope.launch {
            val userAddr = _state.value.userAddress
            val account = if (userAddr.isNotEmpty()) SolanaPublicKey(Base58.decode(userAddr)) else null

            // Pre-build transaction if wallet address is known
            val memoTxBytes = account?.let {
                MemoTransactionUseCase(rpcUri, it, "Hello Solana!").serialize()
            }

            val result = if (memoTxBytes != null) {
                walletAdapter.transact(sender) {
                    signTransactions(arrayOf(memoTxBytes))
                }
            } else {
                // Fallback: build inside session (first connect)
                walletAdapter.transact(sender) { authResult ->
                    val acc = SolanaPublicKey(authResult.accounts.first().publicKey)
                    val memoTx = MemoTransactionUseCase(rpcUri, acc, "Hello Solana!")
                    signTransactions(arrayOf(memoTx.serialize()))
                }
            }

            _state.value = when (result) {
                is TransactionResult.Success -> {
                    val signedTxBytes = result.successPayload?.signedPayloads?.first()
                    signedTxBytes?.let {
                        println("Memo publish signature: " + Base58.encodeToString(signedTxBytes))
                    }
                    _state.value.copy(
                        snackbarMessage = (signedTxBytes?.let {
                            "Transaction signed: ${Base58.encodeToString(it)}"
                        } ?: "Incorrect payload returned"),
                    )
                }
                is TransactionResult.NoWalletFound -> {
                    _state.value.copy(snackbarMessage = "No wallet found")
                }
                is TransactionResult.Failure -> {
                    _state.value.copy(snackbarMessage = "Transaction failed to submit: ${result.e.message}")
                }
            }.also { it.updateViewState() }
        }
    }

    fun publishMemo(sender: ActivityResultSender, memoText: String) {
        viewModelScope.launch {
            val userAddr = _state.value.userAddress
            val account = if (userAddr.isNotEmpty()) SolanaPublicKey(Base58.decode(userAddr)) else null

            // Pre-build transaction if wallet address is known
            val memoTxBytes = account?.let {
                MemoTransactionUseCase(rpcUri, it, memoText).serialize()
            }

            val result = if (memoTxBytes != null) {
                walletAdapter.transact(sender) {
                    signAndSendTransactions(arrayOf(memoTxBytes))
                }
            } else {
                // Fallback: build inside session (first connect)
                walletAdapter.transact(sender) { authResult ->
                    val acc = SolanaPublicKey(authResult.accounts.first().publicKey)
                    val memoTx = MemoTransactionUseCase(rpcUri, acc, memoText)
                    signAndSendTransactions(arrayOf(memoTx.serialize()))
                }
            }

            _state.value = when (result) {
                is TransactionResult.Success -> {
                    val signatureBytes = result.successPayload?.signatures?.first()
                    signatureBytes?.let {
                        println("Memo publish signature: " + Base58.encodeToString(signatureBytes))
                        _state.value.copy(
                            snackbarMessage = "Transaction submitted: ${Base58.encodeToString(it)}",
                            memoTxSignature = Base58.encodeToString(it)
                        )
                    } ?: _state.value.copy(
                        snackbarMessage = "Incorrect payload returned"
                    )
                }
                is TransactionResult.NoWalletFound -> {
                    _state.value.copy(snackbarMessage = "No wallet found")
                }
                is TransactionResult.Failure -> {
                    _state.value.copy(snackbarMessage = "Transaction failed to submit: ${result.e.message}")
                }
            }.also { it.updateViewState() }
        }
    }

    fun getBalance(account: SolanaPublicKey) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                Log.d(TAG, "getBalance: fetching for ${account.base58()}")
                val result =
                    AccountBalanceUseCase(rpcUri, account)
                Log.d(TAG, "getBalance: result=$result lamports")

                _state.value.copy(
                    solBalance = result/1000000000.0
                ).updateViewState()
            } catch (e: Exception) {
                Log.e(TAG, "getBalance failed", e)
                _state.value.copy(
                    snackbarMessage = "Failed fetching account balance: ${e.message}"
                ).updateViewState()
            }
        }
    }

    fun requestAirdrop(account : SolanaPublicKey) {
        viewModelScope.launch(Dispatchers.IO) {
            _state.update { it.copy(isAirdropping = true) }
            try {
                val signature = RequestAirdropUseCase(rpcUri, account, 10000)

                if (ConfirmTransactionUseCase(rpcUri, signature)) {
                    _state.value.copy(
                        snackbarMessage = "Airdrop request succeeded!"
                    ).updateViewState()
                }

                getBalance(account)
            } catch (e: RequestAirdropUseCase.AirdropFailedException) {
                _state.value.copy(
                    snackbarMessage = "Airdrop request failed: " + e.message
                ).updateViewState()
            } catch (e: ConfirmTransactionUseCase.SignatureStatusException) {
                _state.value.copy(
                    snackbarMessage = "Signature status exception: " + e.message
                ).updateViewState()
            } finally {
                _state.update { it.copy(isAirdropping = false) }
            }
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            val conn = persistenceUseCase.getWalletConnection()
            if (conn is Connected) {
                persistenceUseCase.clearConnection()
                walletAdapter.authToken = null

                _state.update {
                    it.copy(
                        isLoading = false,
                        canTransact = false,
                        solBalance = 0.0,
                        userAddress = "",
                        userLabel = "",
                        memoTxSignature = null,
                        lastSwapTxSignature = null,
                        lastCreatedTokenSignature = null,
                        snackbarMessage = "Disconnected from wallet."
                    )
                }
            }
        }
    }

    private fun persistUserTokens() {
        val userTokens = _state.value.tokens
            .filter { it.mintAddress != null }
            .map { t ->
                PersistedToken(
                    name = t.name,
                    symbol = t.symbol,
                    priceInSol = t.priceInSol,
                    userBalance = t.userBalance,
                    color = t.color,
                    availableOn = t.availableOn.name,
                    mintAddress = t.mintAddress,
                    swapFeePct = t.swapFeePct,
                    burnFees = t.burnFees,
                    accumulatedFees = t.accumulatedFees
                )
            }
        persistenceUseCase.saveUserTokens(userTokens)
    }

    private fun notify(message: String, type: NotificationType = NotificationType.INFO) {
        _state.update { it.copy(snackbarMessage = message, notificationType = type) }
    }

    fun clearSnackBar() {
        _state.value.copy(
            snackbarMessage = null
        ).updateViewState()
    }
}
