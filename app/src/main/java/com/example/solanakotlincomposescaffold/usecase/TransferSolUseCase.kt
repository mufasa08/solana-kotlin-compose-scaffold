package com.example.solanakotlincomposescaffold.usecase

import android.net.Uri
import com.solana.publickey.SolanaPublicKey
import com.solana.transaction.AccountMeta
import com.solana.transaction.Message
import com.solana.transaction.Transaction
import com.solana.transaction.TransactionInstruction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder

object TransferSolUseCase {
    // ByteArray(32) = all zeros = System Program "11111111111111111111111111111111"
    // Using raw bytes because multimult:0.2.0 Base58 decoder crashes on all-ones strings
    private val systemProgramId = SolanaPublicKey(ByteArray(32))

    suspend operator fun invoke(
        rpcUri: Uri,
        from: SolanaPublicKey,
        to: SolanaPublicKey,
        lamports: Long
    ): Transaction = withContext(Dispatchers.IO) {
        // System Program Transfer instruction:
        // - 4 bytes LE: instruction index (2 = Transfer)
        // - 8 bytes LE: lamports amount
        val data = ByteBuffer.allocate(12)
            .order(ByteOrder.LITTLE_ENDIAN)
            .putInt(2)
            .putLong(lamports)
            .array()

        val transferInstruction = TransactionInstruction(
            systemProgramId,
            listOf(
                AccountMeta(from, true, true),
                AccountMeta(to, false, true)
            ),
            data
        )

        val blockhash = RecentBlockhashUseCase(rpcUri)
        val message = Message.Builder()
            .addInstruction(transferInstruction)
            .setRecentBlockhash(blockhash)
            .build()

        return@withContext Transaction(message)
    }
}
