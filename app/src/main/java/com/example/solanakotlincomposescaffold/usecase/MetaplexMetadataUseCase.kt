package com.example.solanakotlincomposescaffold.usecase

import android.net.Uri
import com.funkatronics.encoders.Base58
import com.solana.publickey.SolanaPublicKey
import com.solana.transaction.AccountMeta
import com.solana.transaction.Message
import com.solana.transaction.Transaction
import com.solana.transaction.TransactionInstruction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

object MetaplexMetadataUseCase {

    private val METAPLEX_PROGRAM = SolanaPublicKey(
        Base58.decode("metaqbxxUerdq28cj1RbAWkYQm3ybzjb6a8bt518x1s")
    )
    private val SYSTEM_PROGRAM = SolanaPublicKey(ByteArray(32))

    /**
     * Derives the metadata PDA for a given mint address.
     * Seeds: ["metadata", METAPLEX_PROGRAM_ID, MINT_ADDRESS]
     */
    fun deriveMetadataPda(mintAddress: SolanaPublicKey): Pair<SolanaPublicKey, Int> {
        val seeds = listOf(
            "metadata".toByteArray(Charsets.UTF_8),
            SolanaAddressUtils.safeGetBytes(METAPLEX_PROGRAM),
            SolanaAddressUtils.safeGetBytes(mintAddress)
        )
        return SolanaAddressUtils.findProgramAddress(seeds, METAPLEX_PROGRAM)
    }

    /**
     * Builds a transaction with CreateMetadataAccountV3 instruction.
     */
    suspend operator fun invoke(
        rpcUri: Uri,
        wallet: SolanaPublicKey,
        mintAddress: SolanaPublicKey,
        tokenName: String,
        tokenSymbol: String,
        metadataUri: String
    ): Transaction = withContext(Dispatchers.IO) {
        val (metadataPda, _) = deriveMetadataPda(mintAddress)

        val instructionData = buildCreateMetadataV3Data(
            name = tokenName,
            symbol = tokenSymbol,
            uri = metadataUri
        )

        val instruction = TransactionInstruction(
            METAPLEX_PROGRAM,
            listOf(
                AccountMeta(metadataPda, false, true),     // metadata account (writable)
                AccountMeta(mintAddress, false, false),     // mint
                AccountMeta(wallet, true, false),           // mint authority (signer)
                AccountMeta(wallet, true, true),            // payer (signer, writable)
                AccountMeta(wallet, true, false),           // update authority (signer)
                AccountMeta(SYSTEM_PROGRAM, false, false)   // system program
            ),
            instructionData
        )

        val blockhash = RecentBlockhashUseCase(rpcUri)
        val message = Message.Builder()
            .setRecentBlockhash(blockhash)
            .addInstruction(instruction)
            .build()

        Transaction(message)
    }

    /**
     * Builds Borsh-encoded data for CreateMetadataAccountV3 instruction.
     *
     * Layout:
     * - u8 discriminator = 33
     * - DataV2:
     *   - string name (4-byte len + UTF-8)
     *   - string symbol (4-byte len + UTF-8)
     *   - string uri (4-byte len + UTF-8)
     *   - u16 seller_fee_basis_points = 0
     *   - Option<Vec<Creator>> = None (0x00)
     *   - Option<Collection> = None (0x00)
     *   - Option<Uses> = None (0x00)
     * - bool is_mutable = true (0x01)
     * - Option<CollectionDetails> = None (0x00)
     */
    private fun buildCreateMetadataV3Data(
        name: String,
        symbol: String,
        uri: String
    ): ByteArray {
        val output = ByteArrayOutputStream()

        // Discriminator: CreateMetadataAccountV3 = 33
        output.write(33)

        // DataV2 struct
        writeBorshString(output, name)
        writeBorshString(output, symbol)
        writeBorshString(output, uri)

        // seller_fee_basis_points: u16 = 0
        output.write(byteArrayOf(0, 0))

        // creators: Option<Vec<Creator>> = None
        output.write(0)

        // collection: Option<Collection> = None
        output.write(0)

        // uses: Option<Uses> = None
        output.write(0)

        // is_mutable: bool = true
        output.write(1)

        // collection_details: Option<CollectionDetails> = None
        output.write(0)

        return output.toByteArray()
    }

    /**
     * Writes a Borsh-encoded string: 4-byte little-endian length + UTF-8 bytes.
     */
    private fun writeBorshString(output: ByteArrayOutputStream, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        val lenBuf = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(bytes.size).array()
        output.write(lenBuf)
        output.write(bytes)
    }
}
