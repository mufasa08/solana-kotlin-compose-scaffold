package com.example.solanakotlincomposescaffold.usecase

import android.content.SharedPreferences
import com.solana.publickey.SolanaPublicKey
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject

sealed class WalletConnection

object NotConnected : WalletConnection()

data class Connected(
    val publicKey: SolanaPublicKey,
    val accountLabel: String,
    val authToken: String
): WalletConnection()

data class PersistedToken(
    val name: String,
    val symbol: String,
    val priceInSol: Double,
    val userBalance: Double,
    val color: Long,
    val availableOn: String,
    val mintAddress: String?,
    val swapFeePct: Int = 0,
    val burnFees: Boolean = false,
    val accumulatedFees: Double = 0.0
)

class PersistenceUseCase @Inject constructor(
    private val sharedPreferences: SharedPreferences
) {

    private var connection: WalletConnection = NotConnected

    fun getWalletConnection(): WalletConnection {
        return when(connection) {
            is Connected -> connection
            is NotConnected -> {
                val key = sharedPreferences.getString(PUBKEY_KEY, "")
                val accountLabel = sharedPreferences.getString(ACCOUNT_LABEL, "") ?: ""
                val token = sharedPreferences.getString(AUTH_TOKEN_KEY, "")

                val newConn = if (key.isNullOrEmpty() || token.isNullOrEmpty()) {
                    NotConnected
                } else {
                    Connected(SolanaPublicKey.from(key), accountLabel, token)
                }

                return newConn
            }
        }
    }

    fun persistConnection(pubKey: SolanaPublicKey, accountLabel: String, token: String) {
        sharedPreferences.edit().apply {
            putString(PUBKEY_KEY, pubKey.base58())
            putString(ACCOUNT_LABEL, accountLabel)
            putString(AUTH_TOKEN_KEY, token)
        }.apply()

        connection = Connected(pubKey, accountLabel, token)
    }

    fun clearConnection() {
        sharedPreferences.edit().apply {
            putString(PUBKEY_KEY, "")
            putString(ACCOUNT_LABEL, "")
            putString(AUTH_TOKEN_KEY, "")
        }.apply()

        connection = NotConnected
    }

    fun saveUserTokens(tokens: List<PersistedToken>) {
        val jsonArray = JSONArray()
        for (token in tokens) {
            val obj = JSONObject()
            obj.put("name", token.name)
            obj.put("symbol", token.symbol)
            obj.put("priceInSol", token.priceInSol)
            obj.put("userBalance", token.userBalance)
            obj.put("color", token.color)
            obj.put("availableOn", token.availableOn)
            obj.put("mintAddress", token.mintAddress ?: "")
            obj.put("swapFeePct", token.swapFeePct)
            obj.put("burnFees", token.burnFees)
            obj.put("accumulatedFees", token.accumulatedFees)
            jsonArray.put(obj)
        }
        sharedPreferences.edit()
            .putString(USER_TOKENS_KEY, jsonArray.toString())
            .apply()
    }

    fun loadUserTokens(): List<PersistedToken> {
        val json = sharedPreferences.getString(USER_TOKENS_KEY, null) ?: return emptyList()
        return try {
            val jsonArray = JSONArray(json)
            (0 until jsonArray.length()).map { i ->
                val obj = jsonArray.getJSONObject(i)
                PersistedToken(
                    name = obj.getString("name"),
                    symbol = obj.getString("symbol"),
                    priceInSol = obj.getDouble("priceInSol"),
                    userBalance = obj.getDouble("userBalance"),
                    color = obj.getLong("color"),
                    availableOn = obj.getString("availableOn"),
                    mintAddress = obj.getString("mintAddress").ifEmpty { null },
                    swapFeePct = obj.optInt("swapFeePct", 0),
                    burnFees = obj.optBoolean("burnFees", false),
                    accumulatedFees = obj.optDouble("accumulatedFees", 0.0)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        const val PUBKEY_KEY = "stored_pubkey"
        const val ACCOUNT_LABEL = "stored_account_label"
        const val AUTH_TOKEN_KEY = "stored_auth_token"
        const val USER_TOKENS_KEY = "user_created_tokens"
    }
}