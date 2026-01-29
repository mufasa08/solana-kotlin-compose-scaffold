package com.example.solanakotlincomposescaffold.viewmodel

import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanakotlincomposescaffold.BuildConfig
import com.example.solanakotlincomposescaffold.usecase.AccountBalanceUseCase
import com.example.solanakotlincomposescaffold.usecase.ConfirmTransactionUseCase
import com.example.solanakotlincomposescaffold.usecase.Connected
import com.example.solanakotlincomposescaffold.usecase.MemoTransactionUseCase
import com.example.solanakotlincomposescaffold.usecase.PersistenceUseCase
import com.example.solanakotlincomposescaffold.usecase.RequestAirdropUseCase
import com.example.solanakotlincomposescaffold.usecase.TransferSolUseCase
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
import javax.inject.Inject

data class TokenItem(
    val name: String,
    val symbol: String,
    val priceInSol: Double,
    val userBalance: Double = 0.0,
    val color: Long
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
    val lastSwapTxSignature: String? = null
)

@HiltViewModel
class MainViewModel @Inject constructor(
    private val walletAdapter: MobileWalletAdapter,
    private val persistenceUseCase: PersistenceUseCase
): ViewModel() {

    private val rpcUri = BuildConfig.RPC_URI.toUri()

    private fun MainViewState.updateViewState() {
        _state.update { this }
    }

    private val _state = MutableStateFlow(MainViewState())

    // Dummy vault address for simulated token purchases (devnet only)
    private val vaultAddress = SolanaPublicKey.from("11111111111111111111111111111112")

    val viewState: StateFlow<MainViewState>
        get() = _state

    init {
        initTokens()
    }

    private fun initTokens() {
        val tokens = listOf(
            TokenItem("USD Coin", "USDC", 0.0062, 0.0, 0xFF4CAF50),
            TokenItem("Bonk", "BONK", 0.000000019, 0.0, 0xFFFF9800),
            TokenItem("Jito", "JTO", 0.017, 0.0, 0xFF9C27B0),
            TokenItem("dogwifhat", "WIF", 0.0048, 0.0, 0xFFE91E63),
            TokenItem("Jupiter", "JUP", 0.0039, 0.0, 0xFF2196F3)
        )
        _state.update { it.copy(tokens = tokens) }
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

    fun buyToken(sender: ActivityResultSender, solAmount: Double) {
        val token = _state.value.selectedToken ?: return
        closeBuyDialog()

        viewModelScope.launch {
            val lamports = (solAmount * 1_000_000_000).toLong()

            val result = walletAdapter.transact(sender) { authResult ->
                val account = SolanaPublicKey(authResult.accounts.first().publicKey)
                val transferTx = TransferSolUseCase(rpcUri, account, vaultAddress, lamports)
                signAndSendTransactions(arrayOf(transferTx.serialize()))
            }

            when (result) {
                is TransactionResult.Success -> {
                    val signatureBytes = result.successPayload?.signatures?.first()
                    signatureBytes?.let {
                        val sig = Base58.encodeToString(it)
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

                        // Refresh balance
                        val userAddr = _state.value.userAddress
                        if (userAddr.isNotEmpty()) {
                            getBalance(SolanaPublicKey(Base58.decode(userAddr)))
                        }
                    } ?: _state.update {
                        it.copy(snackbarMessage = "Incorrect payload returned")
                    }
                }
                is TransactionResult.NoWalletFound -> {
                    _state.update { it.copy(snackbarMessage = "No wallet found") }
                }
                is TransactionResult.Failure -> {
                    _state.update { it.copy(snackbarMessage = "Buy failed: ${result.e.message}") }
                }
            }
        }
    }

    fun sellToken(sender: ActivityResultSender, tokenAmount: Double) {
        val token = _state.value.selectedToken ?: return
        closeSellDialog()

        viewModelScope.launch {
            val solAmount = tokenAmount * token.priceInSol
            val lamports = (solAmount * 1_000_000_000).toLong()

            if (lamports <= 0) {
                _state.update { it.copy(snackbarMessage = "Amount too small to sell") }
                return@launch
            }

            val result = walletAdapter.transact(sender) { authResult ->
                val account = SolanaPublicKey(authResult.accounts.first().publicKey)
                val transferTx = TransferSolUseCase(rpcUri, account, vaultAddress, lamports)
                signAndSendTransactions(arrayOf(transferTx.serialize()))
            }

            when (result) {
                is TransactionResult.Success -> {
                    val signatureBytes = result.successPayload?.signatures?.first()
                    signatureBytes?.let {
                        val sig = Base58.encodeToString(it)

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

                        val userAddr = _state.value.userAddress
                        if (userAddr.isNotEmpty()) {
                            getBalance(SolanaPublicKey(Base58.decode(userAddr)))
                        }
                    } ?: _state.update {
                        it.copy(snackbarMessage = "Incorrect payload returned")
                    }
                }
                is TransactionResult.NoWalletFound -> {
                    _state.update { it.copy(snackbarMessage = "No wallet found") }
                }
                is TransactionResult.Failure -> {
                    _state.update { it.copy(snackbarMessage = "Sell failed: ${result.e.message}") }
                }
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
                // TODO: Move all Snackbar message strings into resources
                snackbarMessage = "✅ | Successfully auto-connected to: \n" + persistedConn.publicKey.base58() + "."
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
                        snackbarMessage = "✅ | Successfully connected to: \n" + currentConn.publicKey.base58() + "."
                    ).updateViewState()
                }

                is TransactionResult.NoWalletFound -> {
                    _state.value.copy(
                        walletFound = false,
                        snackbarMessage = "❌ | No wallet found."
                    ).updateViewState()

                }

                is TransactionResult.Failure -> {
                    _state.value.copy(
                        isLoading = false,
                        canTransact = false,
                        userAddress = "",
                        userLabel = "",
                        snackbarMessage = "❌ | Failed connecting to wallet: " + result.e.message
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
                            "✅ | Message signed: ${Base58.encodeToString(it)}"
                        } ?: "❌ | Incorrect payload returned"
                    )
                }
                is TransactionResult.NoWalletFound -> {
                    _state.value.copy(snackbarMessage = "❌ | No wallet found")
                }
                is TransactionResult.Failure -> {
                    _state.value.copy(snackbarMessage = "❌ | Message signing failed: ${result.e.message}")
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
                            "✅ | Transaction signed: ${Base58.encodeToString(it)}"
                        } ?: "❌ | Incorrect payload returned"),
                    )
                }
                is TransactionResult.NoWalletFound -> {
                    _state.value.copy(snackbarMessage = "❌ | No wallet found")
                }
                is TransactionResult.Failure -> {
                    _state.value.copy(snackbarMessage = "❌ | Transaction failed to submit: ${result.e.message}")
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
                            snackbarMessage = "✅ | Transaction submitted: ${Base58.encodeToString(it)}",
                            memoTxSignature = Base58.encodeToString(it)
                        )
                    } ?: _state.value.copy(
                        snackbarMessage = "❌ | Incorrect payload returned"
                    )
                }
                is TransactionResult.NoWalletFound -> {
                    _state.value.copy(snackbarMessage = "❌ | No wallet found")
                }
                is TransactionResult.Failure -> {
                    _state.value.copy(snackbarMessage = "❌ | Transaction failed to submit: ${result.e.message}")
                }
            }.also { it.updateViewState() }
        }
    }

    fun getBalance(account: SolanaPublicKey) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val result =
                    AccountBalanceUseCase(rpcUri, account)

                _state.value.copy(
                    solBalance = result/1000000000.0
                ).updateViewState()
            } catch (e: Exception) {
                _state.value.copy(
                    snackbarMessage = "❌ | Failed fetching account balance."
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
                        snackbarMessage = "✅ | Airdrop request succeeded!"
                    ).updateViewState()
                }

                getBalance(account)
            } catch (e: RequestAirdropUseCase.AirdropFailedException) {
                _state.value.copy(
                    snackbarMessage = "❌ | Airdrop request failed: " + e.message
                ).updateViewState()
            } catch (e: ConfirmTransactionUseCase.SignatureStatusException) {
                _state.value.copy(
                    snackbarMessage = "❌ | Signature status exception: " + e.message
                ).updateViewState()
            }
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            val conn = persistenceUseCase.getWalletConnection()
            if (conn is Connected) {
                persistenceUseCase.clearConnection()

                MainViewState().copy(
                    snackbarMessage = "✅ | Disconnected from wallet."
                ).updateViewState()
            }
        }
    }

    fun clearSnackBar() {
        _state.value.copy(
            snackbarMessage = null
        ).updateViewState()
    }
}