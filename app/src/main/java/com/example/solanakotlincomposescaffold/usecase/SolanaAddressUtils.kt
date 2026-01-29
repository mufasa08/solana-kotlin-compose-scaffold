package com.example.solanakotlincomposescaffold.usecase

import com.funkatronics.encoders.Base58
import com.solana.publickey.SolanaPublicKey
import java.security.MessageDigest

object SolanaAddressUtils {

    /**
     * Derives a public key using `createWithSeed` logic:
     * SHA256(base + seed + programId)
     */
    fun createWithSeed(
        base: SolanaPublicKey,
        seed: String,
        programId: SolanaPublicKey
    ): SolanaPublicKey {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(safeGetBytes(base))
        digest.update(seed.toByteArray(Charsets.UTF_8))
        digest.update(safeGetBytes(programId))
        val hash = digest.digest()
        return SolanaPublicKey(hash)
    }

    /**
     * Gets the raw 32-byte representation of a SolanaPublicKey without
     * relying on the buggy Base58 encode/decode roundtrip in multimult:0.2.0.
     *
     * The library's Base58 encoder AND decoder both crash with
     * ArrayIndexOutOfBoundsException on all-zero byte arrays (System Program address).
     * This uses reflection to read the internal byte array directly.
     */
    fun safeGetBytes(key: SolanaPublicKey): ByteArray {
        // Try reflection to get the raw bytes without Base58 roundtrip
        return try {
            val field = SolanaPublicKey::class.java.declaredFields.firstOrNull {
                it.type == ByteArray::class.java
            }
            if (field != null) {
                field.isAccessible = true
                field.get(key) as ByteArray
            } else {
                // Fallback: Base58 roundtrip with exception handling
                safeDecodeBase58(key.base58())
            }
        } catch (_: ArrayIndexOutOfBoundsException) {
            // multimult:0.2.0 bug: encoder crashes on all-zeros
            ByteArray(32)
        } catch (_: Exception) {
            // Any other reflection failure: try Base58 with fallback
            try {
                safeDecodeBase58(key.base58())
            } catch (_: ArrayIndexOutOfBoundsException) {
                ByteArray(32)
            }
        }
    }

    /**
     * Workaround for multimult:0.2.0 Base58 decoder bug:
     * Base58.decode crashes with ArrayIndexOutOfBoundsException on all-'1' strings
     * (which encode all-zero byte arrays, e.g. the System Program address).
     */
    fun safeDecodeBase58(base58: String): ByteArray {
        if (base58.all { it == '1' }) return ByteArray(base58.length)
        return Base58.decode(base58)
    }
}
