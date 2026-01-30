package com.example.solanakotlincomposescaffold.usecase

import android.util.Log
import com.example.solanakotlincomposescaffold.BuildConfig
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object AiDescriptionUseCase {

    private const val TAG = "AiDescriptionUseCase"
    private const val ANTHROPIC_API_URL = "https://api.anthropic.com/v1/messages"

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class AnthropicRequest(
        val model: String,
        val max_tokens: Int,
        val system: String,
        val messages: List<AnthropicMessage>
    )

    @Serializable
    private data class AnthropicMessage(
        val role: String,
        val content: String
    )

    @Serializable
    private data class AnthropicResponse(
        val content: List<ContentBlock> = emptyList()
    )

    @Serializable
    private data class ContentBlock(
        val type: String = "",
        val text: String = ""
    )

    /**
     * Calls Anthropic API to generate a token description.
     * Returns generated description, or a fallback string on failure.
     */
    suspend operator fun invoke(
        tokenName: String,
        tokenSymbol: String
    ): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.ANTHROPIC_API_KEY

        if (apiKey.isBlank()) {
            Log.w(TAG, "Anthropic API key not configured, using fallback description")
            return@withContext "$tokenName ($tokenSymbol) - A Solana token"
        }

        try {
            val request = AnthropicRequest(
                model = "claude-3-haiku-20240307",
                max_tokens = 150,
                system = "Generate a brief, engaging token description (1-2 sentences, under 200 chars) for a Solana token. Return only the description text, no quotes or extra formatting.",
                messages = listOf(
                    AnthropicMessage(
                        role = "user",
                        content = "Token name: $tokenName, Symbol: $tokenSymbol"
                    )
                )
            )
            val requestBody = json.encodeToString(AnthropicRequest.serializer(), request)

            val client = HttpClient(Android)
            try {
                val response = client.post(ANTHROPIC_API_URL) {
                    header("x-api-key", apiKey)
                    header("anthropic-version", "2023-06-01")
                    header("content-type", "application/json")
                    setBody(requestBody)
                }
                val responseText = response.bodyAsText()
                Log.d(TAG, "Anthropic response: $responseText")

                val parsed = json.decodeFromString(AnthropicResponse.serializer(), responseText)
                val text = parsed.content.firstOrNull { it.type == "text" }?.text
                if (!text.isNullOrBlank()) {
                    return@withContext text.trim()
                }
            } finally {
                client.close()
            }

            return@withContext "$tokenName ($tokenSymbol) - A Solana token"
        } catch (e: Exception) {
            Log.e(TAG, "AI description generation failed: ${e.message}", e)
            return@withContext "$tokenName ($tokenSymbol) - A Solana token"
        }
    }
}
