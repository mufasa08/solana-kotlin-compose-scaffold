package com.example.solanakotlincomposescaffold.usecase

import android.net.Uri
import com.example.solanakotlincomposescaffold.networking.KtorHttpDriver
import com.solana.networking.Rpc20Driver
import com.solana.rpccore.JsonRpc20Request
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import java.util.UUID

object GetRentExemptionUseCase {

    suspend operator fun invoke(rpcUri: Uri, dataLength: Long): Long =
        withContext(Dispatchers.IO) {
            val rpc = Rpc20Driver(rpcUri.toString(), KtorHttpDriver())
            val requestId = UUID.randomUUID().toString()
            val request = JsonRpc20Request(
                method = "getMinimumBalanceForRentExemption",
                params = buildJsonArray {
                    add(dataLength)
                },
                requestId
            )
            val response = rpc.makeRequest(request, Long.serializer())

            response.error?.let { error ->
                throw RentExemptionException("Failed to get rent exemption: ${error.code}, ${error.message}")
            }

            response.result ?: throw RentExemptionException("Failed to get rent exemption: null result")
        }

    class RentExemptionException(message: String? = null, cause: Throwable? = null) :
        RuntimeException(message, cause)
}
