package com.example.solanakotlincomposescaffold.viewmodel

import android.graphics.Bitmap
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanakotlincomposescaffold.BuildConfig
import com.example.solanakotlincomposescaffold.usecase.AccountBalanceUseCase
import com.example.solanakotlincomposescaffold.usecase.ConfirmTransactionUseCase
import com.example.solanakotlincomposescaffold.usecase.Connected
import com.example.solanakotlincomposescaffold.usecase.CreateTokenUseCase
import com.example.solanakotlincomposescaffold.usecase.MemoTransactionUseCase
import com.example.solanakotlincomposescaffold.usecase.PersistedToken
import com.example.solanakotlincomposescaffold.usecase.PersistenceUseCase
import com.example.solanakotlincomposescaffold.usecase.RequestAirdropUseCase
import com.example.solanakotlincomposescaffold.usecase.SendTransactionsUseCase
import com.example.solanakotlincomposescaffold.usecase.TransferSolUseCase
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

data class TokenItem(
    val name: String,
    val symbol: String,
    val priceInSol: Double,
    val userBalance: Double = 0.0,
    val color: Long,
    val availableOn: NetworkType = NetworkType.ANY,
    val mintAddress: String? = null,
    val iconBitmap: Bitmap? = null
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
    val tokens: List<TokenItem> = emptyList(),
    val showBuyDialog: Boolean = false,
    val showSellDialog: Boolean = false,
    val selectedToken: TokenItem? = null,
    val lastSwapTxSignature: String? = null,
    val showCreateTokenDialog: Boolean = false,
    val isCreatingToken: Boolean = false,
    val lastCreatedTokenSignature: String? = null,
    val currentNetwork: NetworkType = NetworkType.DEVNET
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
                iconBitmap = TokenIconGenerator.generateIcon(pt.name, pt.symbol)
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
            try {
                val lamports = (solAmount * 1_000_000_000).toLong()
                val wallet = SolanaPublicKey(Base58.decode(userAddr))

                // Pre-build transaction outside wallet session
                val transferTx = withContext(Dispatchers.IO) {
                    TransferSolUseCase(rpcUri, wallet, vaultAddress, lamports)
                }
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

                        val tokensReceived = solAmount / token.priceInSol
                        _state.update { state ->
                            val updatedTokens = state.tokens.map { t ->
                                if (t.symbol == token.symbol) t.copy(userBalance = t.userBalance + tokensReceived)
                                else t
                            }
                            state.copy(
                                snackbarMessage = "Bought ${String.format("%.2f", tokensReceived)} ${token.symbol} for $solAmount SOL",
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
            try {
                val solAmount = tokenAmount * token.priceInSol
                val lamports = (solAmount * 1_000_000_000).toLong()

                if (lamports <= 0) {
                    _state.update { it.copy(snackbarMessage = "Amount too small to sell") }
                    return@launch
                }

                val wallet = SolanaPublicKey(Base58.decode(userAddr))

                // Pre-build transaction outside wallet session
                val transferTx = withContext(Dispatchers.IO) {
                    TransferSolUseCase(rpcUri, wallet, vaultAddress, lamports)
                }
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

                        _state.update { state ->
                            val updatedTokens = state.tokens.map { t ->
                                if (t.symbol == token.symbol) t.copy(
                                    userBalance = (t.userBalance - tokenAmount).coerceAtLeast(0.0)
                                )
                                else t
                            }
                            state.copy(
                                snackbarMessage = "Sold ${String.format("%.2f", tokenAmount)} ${token.symbol} for ${String.format("%.4f", solAmount)} SOL",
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
            }
        }
    }

    fun createToken(sender: ActivityResultSender, tokenName: String, tokenSymbol: String) {
        val upperSymbol = tokenSymbol.uppercase()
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

                // Pre-build the transaction BEFORE opening wallet session
                Log.d(TAG, "createToken: building TX for symbol=$upperSymbol wallet=${wallet.base58()}")
                val createTx = withContext(Dispatchers.IO) {
                    CreateTokenUseCase(rpcUri, wallet, upperSymbol)
                }
                Log.d(TAG, "createToken: TX built, serializing")
                val txBytes = createTx.serialize()
                Log.d(TAG, "createToken: TX serialized, ${txBytes.size} bytes")

                // Sign only (don't ask Phantom to send — we submit via RPC ourselves)
                val result = withAuthRetry {
                    walletAdapter.transact(sender) {
                        signTransactions(arrayOf(txBytes))
                    }
                }

                when (result) {
                    is TransactionResult.Success -> {
                        val signedTxBytes = result.successPayload?.signedPayloads?.first()
                        if (signedTxBytes == null) {
                            _state.update { it.copy(snackbarMessage = "No signed payload returned", isCreatingToken = false) }
                            return@launch
                        }

                        Log.d(TAG, "createToken: signed TX ${signedTxBytes.size} bytes, submitting via RPC")

                        val sig = submitAndConfirm(signedTxBytes, "Create token")
                        if (sig == null) {
                            _state.update { it.copy(isCreatingToken = false) }
                            return@launch
                        }

                        val icon = TokenIconGenerator.generateIcon(tokenName, upperSymbol)
                        val addresses = CreateTokenUseCase.deriveAddresses(wallet, upperSymbol)

                        val newToken = TokenItem(
                            name = tokenName,
                            symbol = upperSymbol,
                            priceInSol = 0.000001,
                            userBalance = 50_000.0,
                            color = 0xFF7C4DFF,
                            availableOn = currentNetwork,
                            mintAddress = addresses.mintAddress.base58(),
                            iconBitmap = icon
                        )

                        _state.update { state ->
                            state.copy(
                                tokens = state.tokens + newToken,
                                snackbarMessage = "Created $upperSymbol! Tx: ${sig.take(16)}...",
                                lastCreatedTokenSignature = sig,
                                isCreatingToken = false
                            )
                        }

                        persistUserTokens()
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
        }
    }

    fun signTransaction(sender: ActivityResultSender ) {
        viewModelScope.launch {
            val result = walletAdapter.transact(sender) { authResult ->
                val account = SolanaPublicKey(authResult.accounts.first().publicKey)
                val memoTx = MemoTransactionUseCase(rpcUri, account, "Hello Solana!");
                signTransactions(arrayOf(
                    memoTx.serialize(),
                ));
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
            val result = walletAdapter.transact(sender) { authResult ->
                val account = SolanaPublicKey(authResult.accounts.first().publicKey)
                val memoTx = MemoTransactionUseCase(rpcUri, account, memoText);
                signAndSendTransactions(arrayOf(memoTx.serialize()));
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
                    mintAddress = t.mintAddress
                )
            }
        persistenceUseCase.saveUserTokens(userTokens)
    }

    fun clearSnackBar() {
        _state.value.copy(
            snackbarMessage = null
        ).updateViewState()
    }
}
