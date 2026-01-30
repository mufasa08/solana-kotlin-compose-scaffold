package com.example.solanakotlincomposescaffold.usecase

import android.graphics.Bitmap
import android.util.Log
import com.example.solanakotlincomposescaffold.BuildConfig
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.content.ByteArrayContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.util.UUID

object IpfsUploadUseCase {

    private const val TAG = "IpfsUploadUseCase"
    private const val PINATA_PIN_FILE_URL = "https://api.pinata.cloud/pinning/pinFileToIPFS"
    private const val PINATA_PIN_JSON_URL = "https://api.pinata.cloud/pinning/pinJSONToIPFS"

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class PinataResponse(val IpfsHash: String = "")

    @Serializable
    private data class TokenMetadataJson(
        val name: String,
        val symbol: String,
        val description: String,
        val image: String
    )

    @Serializable
    private data class PinataJsonBody(
        val pinataContent: TokenMetadataJson
    )

    /**
     * Uploads token image and metadata JSON to Pinata IPFS.
     * Returns "ipfs://METADATA_CID" URI, or empty string on failure.
     */
    suspend operator fun invoke(
        name: String,
        symbol: String,
        description: String,
        imageBitmap: Bitmap
    ): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.PINATA_API_KEY
        val secretKey = BuildConfig.PINATA_SECRET_KEY

        if (apiKey.isBlank() || secretKey.isBlank()) {
            Log.w(TAG, "Pinata API keys not configured, skipping IPFS upload")
            return@withContext ""
        }

        try {
            // Step 1: Convert bitmap to PNG bytes
            val imageBytes = ByteArrayOutputStream().use { stream ->
                imageBitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                stream.toByteArray()
            }

            // Step 2: Upload image to Pinata using multipart
            val imageCid = uploadFile(apiKey, secretKey, imageBytes, "${symbol}_icon.png")
            if (imageCid.isBlank()) {
                Log.w(TAG, "Image upload failed, skipping metadata upload")
                return@withContext ""
            }
            val imageUri = "ipfs://$imageCid"
            Log.d(TAG, "Image uploaded: $imageUri")

            // Step 3: Upload metadata JSON to Pinata
            val metadataCid = uploadMetadataJson(
                apiKey, secretKey, name, symbol, description, imageUri
            )
            if (metadataCid.isBlank()) {
                Log.w(TAG, "Metadata JSON upload failed")
                return@withContext ""
            }
            val metadataUri = "ipfs://$metadataCid"
            Log.d(TAG, "Metadata uploaded: $metadataUri")

            return@withContext metadataUri
        } catch (e: Exception) {
            Log.e(TAG, "IPFS upload failed: ${e.message}", e)
            return@withContext ""
        }
    }

    private suspend fun uploadFile(
        apiKey: String,
        secretKey: String,
        fileBytes: ByteArray,
        fileName: String
    ): String {
        // Build multipart form data manually
        val boundary = "----KtorBoundary${UUID.randomUUID()}"
        val lineEnd = "\r\n"

        // We'll build the multipart body as bytes to handle binary content
        val preamble = ("--$boundary${lineEnd}" +
                "Content-Disposition: form-data; name=\"file\"; filename=\"$fileName\"${lineEnd}" +
                "Content-Type: application/octet-stream${lineEnd}" +
                "${lineEnd}").toByteArray()
        val postamble = ("${lineEnd}--$boundary--${lineEnd}").toByteArray()

        val fullBody = preamble + fileBytes + postamble

        val client = HttpClient(Android)
        try {
            val response = client.post(PINATA_PIN_FILE_URL) {
                header("pinata_api_key", apiKey)
                header("pinata_secret_api_key", secretKey)
                header("Content-Type", "multipart/form-data; boundary=$boundary")
                setBody(ByteArrayContent(fullBody, ContentType.MultiPart.FormData))
            }
            val responseText = response.bodyAsText()
            Log.d(TAG, "Pinata file upload response: $responseText")
            val parsed = json.decodeFromString(PinataResponse.serializer(), responseText)
            return parsed.IpfsHash
        } finally {
            client.close()
        }
    }

    private suspend fun uploadMetadataJson(
        apiKey: String,
        secretKey: String,
        name: String,
        symbol: String,
        description: String,
        imageUri: String
    ): String {
        val metadata = TokenMetadataJson(
            name = name,
            symbol = symbol,
            description = description,
            image = imageUri
        )
        val body = PinataJsonBody(pinataContent = metadata)
        val bodyJson = json.encodeToString(PinataJsonBody.serializer(), body)

        val client = HttpClient(Android)
        try {
            val response = client.post(PINATA_PIN_JSON_URL) {
                header("pinata_api_key", apiKey)
                header("pinata_secret_api_key", secretKey)
                header("Content-Type", "application/json")
                setBody(bodyJson)
            }
            val responseText = response.bodyAsText()
            Log.d(TAG, "Pinata JSON upload response: $responseText")
            val parsed = json.decodeFromString(PinataResponse.serializer(), responseText)
            return parsed.IpfsHash
        } finally {
            client.close()
        }
    }
}
