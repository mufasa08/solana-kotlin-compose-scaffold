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
import java.nio.ByteBuffer
import java.nio.ByteOrder

object CreateTokenUseCase {

    // ByteArray(32) = all zeros = System Program "11111111111111111111111111111111"
    // Using raw bytes because multimult:0.2.0 Base58 decoder crashes on all-ones strings
    private val SYSTEM_PROGRAM = SolanaPublicKey(ByteArray(32))
    private val TOKEN_PROGRAM by lazy { SolanaPublicKey(Base58.decode("TokenkegQfeZyiNwAJbNbGKPFXCWuBvf9Ss623VQ5DA")) }
    private val RENT_SYSVAR by lazy { SolanaPublicKey(Base58.decode("SysvarRent111111111111111111111111111111111")) }

    private const val MINT_ACCOUNT_SIZE = 82L
    private const val TOKEN_ACCOUNT_SIZE = 165L
    private const val TOKEN_DECIMALS: Byte = 6
    private const val LP_SOL_LAMPORTS = 500_000_000L          // 0.5 SOL

    data class TokenAddresses(
        val mintAddress: SolanaPublicKey,
        val creatorTokenAccount: SolanaPublicKey,
        val lpTokenAccount: SolanaPublicKey,
        val vaultAddress: SolanaPublicKey
    )

    fun deriveAddresses(wallet: SolanaPublicKey, symbol: String): TokenAddresses {
        val mintSeed = "m:$symbol"
        val creatorSeed = "c:$symbol"
        val lpSeed = "l:$symbol"
        val vaultSeed = "v:$symbol"

        return TokenAddresses(
            mintAddress = SolanaAddressUtils.createWithSeed(wallet, mintSeed, TOKEN_PROGRAM),
            creatorTokenAccount = SolanaAddressUtils.createWithSeed(wallet, creatorSeed, TOKEN_PROGRAM),
            lpTokenAccount = SolanaAddressUtils.createWithSeed(wallet, lpSeed, TOKEN_PROGRAM),
            vaultAddress = SolanaAddressUtils.createWithSeed(wallet, vaultSeed, SYSTEM_PROGRAM)
        )
    }

    suspend operator fun invoke(
        rpcUri: Uri,
        wallet: SolanaPublicKey,
        symbol: String,
        totalSupply: Long = 1_000_000L,
        creatorSharePct: Int = 5
    ): Transaction = withContext(Dispatchers.IO) {
        val addresses = deriveAddresses(wallet, symbol)

        // Compute token amounts with decimals (10^6 base units per token)
        val totalSupplyBaseUnits = totalSupply * 1_000_000L
        val creatorAmount = totalSupply * creatorSharePct / 100 * 1_000_000L
        val lpAmount = totalSupplyBaseUnits - creatorAmount

        // Get rent exemption amounts
        val mintRent = GetRentExemptionUseCase(rpcUri, MINT_ACCOUNT_SIZE)
        val tokenAccountRent = GetRentExemptionUseCase(rpcUri, TOKEN_ACCOUNT_SIZE)

        val instructions = mutableListOf<TransactionInstruction>()

        // 1. CreateAccountWithSeed — Mint account (82 bytes)
        instructions.add(
            createAccountWithSeedInstruction(
                payer = wallet,
                newAccount = addresses.mintAddress,
                base = wallet,
                seed = "m:$symbol",
                lamports = mintRent,
                space = MINT_ACCOUNT_SIZE,
                owner = TOKEN_PROGRAM
            )
        )

        // 2. InitializeMint — 6 decimals, authority=wallet
        instructions.add(
            initializeMintInstruction(
                mint = addresses.mintAddress,
                decimals = TOKEN_DECIMALS,
                mintAuthority = wallet,
                freezeAuthority = null
            )
        )

        // 3. CreateAccountWithSeed — Creator token account (165 bytes)
        instructions.add(
            createAccountWithSeedInstruction(
                payer = wallet,
                newAccount = addresses.creatorTokenAccount,
                base = wallet,
                seed = "c:$symbol",
                lamports = tokenAccountRent,
                space = TOKEN_ACCOUNT_SIZE,
                owner = TOKEN_PROGRAM
            )
        )

        // 4. InitializeAccount — Link creator token account to mint+wallet
        instructions.add(
            initializeAccountInstruction(
                account = addresses.creatorTokenAccount,
                mint = addresses.mintAddress,
                owner = wallet,
                ownerIsSigner = true,
                ownerIsWritable = true
            )
        )

        // 5. MintTo — total supply to creator account
        instructions.add(
            mintToInstruction(
                mint = addresses.mintAddress,
                destination = addresses.creatorTokenAccount,
                authority = wallet,
                amount = totalSupplyBaseUnits
            )
        )

        // 6. CreateAccountWithSeed — LP vault token account (165 bytes)
        instructions.add(
            createAccountWithSeedInstruction(
                payer = wallet,
                newAccount = addresses.lpTokenAccount,
                base = wallet,
                seed = "l:$symbol",
                lamports = tokenAccountRent,
                space = TOKEN_ACCOUNT_SIZE,
                owner = TOKEN_PROGRAM
            )
        )

        // 7. InitializeAccount — Link LP account to mint, owner=vault
        instructions.add(
            initializeAccountInstruction(
                account = addresses.lpTokenAccount,
                mint = addresses.mintAddress,
                owner = addresses.vaultAddress,
                ownerIsWritable = true // vault receives SOL in instruction 9
            )
        )

        // 8. Token Transfer — LP tokens from creator -> LP vault
        instructions.add(
            tokenTransferInstruction(
                source = addresses.creatorTokenAccount,
                destination = addresses.lpTokenAccount,
                authority = wallet,
                amount = lpAmount
            )
        )

        // 9. SOL Transfer — 0.5 SOL to vault address
        instructions.add(
            solTransferInstruction(
                from = wallet,
                to = addresses.vaultAddress,
                lamports = LP_SOL_LAMPORTS
            )
        )

        // Build transaction
        val blockhash = RecentBlockhashUseCase(rpcUri)
        val messageBuilder = Message.Builder()
            .setRecentBlockhash(blockhash)

        instructions.forEach { messageBuilder.addInstruction(it) }

        return@withContext Transaction(messageBuilder.build())
    }

    private fun pubkeyBytes(key: SolanaPublicKey): ByteArray {
        return SolanaAddressUtils.safeGetBytes(key)
    }

    private fun createAccountWithSeedInstruction(
        payer: SolanaPublicKey,
        newAccount: SolanaPublicKey,
        base: SolanaPublicKey,
        seed: String,
        lamports: Long,
        space: Long,
        owner: SolanaPublicKey
    ): TransactionInstruction {
        val seedBytes = seed.toByteArray(Charsets.UTF_8)
        // System Program instruction 3: CreateAccountWithSeed
        // [instruction_index(u32 LE), base(32), seed_len(u64 LE), seed(N), lamports(u64 LE), space(u64 LE), owner(32)]
        val dataSize = 4 + 32 + 8 + seedBytes.size + 8 + 8 + 32
        val data = ByteBuffer.allocate(dataSize)
            .order(ByteOrder.LITTLE_ENDIAN)
            .putInt(3) // CreateAccountWithSeed instruction index
            .put(pubkeyBytes(base))
            .putLong(seedBytes.size.toLong())
            .put(seedBytes)
            .putLong(lamports)
            .putLong(space)
            .put(pubkeyBytes(owner))
            .array()

        return TransactionInstruction(
            SYSTEM_PROGRAM,
            listOf(
                AccountMeta(payer, true, true),
                AccountMeta(newAccount, false, true),
                AccountMeta(base, true, true)
            ),
            data
        )
    }

    private fun initializeMintInstruction(
        mint: SolanaPublicKey,
        decimals: Byte,
        mintAuthority: SolanaPublicKey,
        freezeAuthority: SolanaPublicKey?
    ): TransactionInstruction {
        // SPL Token instruction 0: InitializeMint
        // [0(u8), decimals(u8), mintAuthority(32), option(u8), freezeAuthority(32)]
        val data = ByteBuffer.allocate(1 + 1 + 32 + 1 + 32)
            .order(ByteOrder.LITTLE_ENDIAN)
            .put(0.toByte()) // InitializeMint
            .put(decimals)
            .put(pubkeyBytes(mintAuthority))
            .put(if (freezeAuthority != null) 1.toByte() else 0.toByte())
            .put(
                if (freezeAuthority != null) pubkeyBytes(freezeAuthority)
                else ByteArray(32)
            )
            .array()

        return TransactionInstruction(
            TOKEN_PROGRAM,
            listOf(
                AccountMeta(mint, false, true),
                AccountMeta(RENT_SYSVAR, false, false)
            ),
            data
        )
    }

    private fun initializeAccountInstruction(
        account: SolanaPublicKey,
        mint: SolanaPublicKey,
        owner: SolanaPublicKey,
        ownerIsSigner: Boolean = false,
        ownerIsWritable: Boolean = false
    ): TransactionInstruction {
        // SPL Token instruction 1: InitializeAccount
        // [1(u8)]
        // Note: All flags are set to the MAXIMUM needed across all instructions
        // to work around web3-solana Message.Builder not OR-merging account flags.
        val data = byteArrayOf(1)

        return TransactionInstruction(
            TOKEN_PROGRAM,
            listOf(
                AccountMeta(account, false, true),
                AccountMeta(mint, false, true),
                AccountMeta(owner, ownerIsSigner, ownerIsWritable),
                AccountMeta(RENT_SYSVAR, false, false)
            ),
            data
        )
    }

    private fun mintToInstruction(
        mint: SolanaPublicKey,
        destination: SolanaPublicKey,
        authority: SolanaPublicKey,
        amount: Long
    ): TransactionInstruction {
        // SPL Token instruction 7: MintTo
        // [7(u8), amount(u64 LE)]
        val data = ByteBuffer.allocate(9)
            .order(ByteOrder.LITTLE_ENDIAN)
            .put(7.toByte())
            .putLong(amount)
            .array()

        return TransactionInstruction(
            TOKEN_PROGRAM,
            listOf(
                AccountMeta(mint, false, true),
                AccountMeta(destination, false, true),
                AccountMeta(authority, true, true)
            ),
            data
        )
    }

    private fun tokenTransferInstruction(
        source: SolanaPublicKey,
        destination: SolanaPublicKey,
        authority: SolanaPublicKey,
        amount: Long
    ): TransactionInstruction {
        // SPL Token instruction 3: Transfer
        // [3(u8), amount(u64 LE)]
        val data = ByteBuffer.allocate(9)
            .order(ByteOrder.LITTLE_ENDIAN)
            .put(3.toByte())
            .putLong(amount)
            .array()

        return TransactionInstruction(
            TOKEN_PROGRAM,
            listOf(
                AccountMeta(source, false, true),
                AccountMeta(destination, false, true),
                AccountMeta(authority, true, true)
            ),
            data
        )
    }

    private fun solTransferInstruction(
        from: SolanaPublicKey,
        to: SolanaPublicKey,
        lamports: Long
    ): TransactionInstruction {
        // System Program instruction 2: Transfer
        val data = ByteBuffer.allocate(12)
            .order(ByteOrder.LITTLE_ENDIAN)
            .putInt(2)
            .putLong(lamports)
            .array()

        return TransactionInstruction(
            SYSTEM_PROGRAM,
            listOf(
                AccountMeta(from, true, true),
                AccountMeta(to, false, true)
            ),
            data
        )
    }
}
