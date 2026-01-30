package com.example.solanakotlincomposescaffold.usecase

import com.funkatronics.encoders.Base58
import com.solana.publickey.SolanaPublicKey
import java.math.BigInteger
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
     * Finds a program-derived address (PDA) by iterating nonces from 255 down to 0.
     * A valid PDA must NOT be on the ed25519 curve.
     */
    fun findProgramAddress(
        seeds: List<ByteArray>,
        programId: SolanaPublicKey
    ): Pair<SolanaPublicKey, Int> {
        val programIdBytes = safeGetBytes(programId)
        val suffix = "ProgramDerivedAddress".toByteArray(Charsets.UTF_8)

        for (nonce in 255 downTo 0) {
            val digest = MessageDigest.getInstance("SHA-256")
            seeds.forEach { digest.update(it) }
            digest.update(byteArrayOf(nonce.toByte()))
            digest.update(programIdBytes)
            digest.update(suffix)
            val hash = digest.digest()

            if (!isOnCurve(hash)) {
                return Pair(SolanaPublicKey(hash), nonce)
            }
        }
        throw IllegalStateException("Could not find valid PDA")
    }

    /**
     * Checks if a 32-byte value is a valid ed25519 public key (on the curve).
     * PDAs must NOT be on the curve.
     *
     * Decodes y-coordinate (little-endian), computes x^2 = (y^2 - 1) / (d*y^2 + 1) mod p,
     * then checks if x^2 has a square root via Euler's criterion.
     */
    fun isOnCurve(bytes: ByteArray): Boolean {
        if (bytes.size != 32) return false

        val p = BigInteger.TWO.pow(255) - BigInteger.valueOf(19)

        // Decode y from little-endian bytes (clear top bit which is sign of x)
        val yCopy = bytes.copyOf()
        yCopy[31] = (yCopy[31].toInt() and 0x7F).toByte()
        // Convert from little-endian to BigInteger
        val yLE = ByteArray(yCopy.size) { yCopy[yCopy.size - 1 - it] }
        val y = BigInteger(1, yLE)

        if (y >= p) return false

        // ed25519 curve: -x^2 + y^2 = 1 + d*x^2*y^2
        // => x^2 = (y^2 - 1) / (d*y^2 + 1)   mod p
        val d = BigInteger("-121665").multiply(BigInteger("121666").modInverse(p)).mod(p)
        val y2 = y.multiply(y).mod(p)
        val numerator = y2.subtract(BigInteger.ONE).mod(p)
        val denominator = d.multiply(y2).add(BigInteger.ONE).mod(p)

        val x2 = numerator.multiply(denominator.modInverse(p)).mod(p)

        if (x2 == BigInteger.ZERO) return true

        // Euler's criterion: x2^((p-1)/2) mod p == 1 means x2 is a quadratic residue
        val exp = p.subtract(BigInteger.ONE).divide(BigInteger.TWO)
        val result = x2.modPow(exp, p)
        return result == BigInteger.ONE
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
