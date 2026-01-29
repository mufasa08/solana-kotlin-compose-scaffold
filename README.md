# Solana Kotlin Compose Scaffold

An Android dApp for building on Solana Mobile using Jetpack Compose. Features wallet connection, token creation with configurable tokenomics, simulated token trading, on-chain Metaplex metadata, and a Supernova-themed UI.

## Features

- **Token Forge** -- Create SPL tokens with customizable supply (100K--100M), creator/LP split (1--50%), swap fees (0--10%), and optional fee burning
- **Token Trading** -- Simulated buy/sell flow with SOL transfers, fee deduction, and balance tracking
- **Metaplex Metadata** -- Two-transaction flow: TX1 creates SPL token, TX2 attaches on-chain CreateMetadataAccountV3
- **IPFS Upload** -- Token icon + metadata JSON uploaded to Pinata IPFS for Metaplex URI
- **AI Description** -- Auto-generate token descriptions via Anthropic API (claude-3-haiku)
- **Wallet Integration** -- Connect, sign, airdrop, and send transactions via Mobile Wallet Adapter
- **Supernova UI** -- Dark theme with gradient accents, bottom navigation (Forge/Pulse/Terminal), glass cards, and animated bottom sheets

## Architecture

Single-module app using MVVM with Hilt DI.

```
app/src/main/java/com/example/solanakotlincomposescaffold/
├── MainActivity.kt                  # Compose entry point
├── SolanaKotlinComposeScaffoldApp.kt # Hilt application class
├── di/                              # Hilt modules
├── networking/                      # Ktor HTTP driver for Solana RPC
├── ui/
│   ├── components/                  # Reusable UI (GlassCard, GradientButton, sheets, toast)
│   ├── navigation/                  # AppNavigation with bottom bar
│   ├── screens/                     # ForgeScreen, PulseScreen, TerminalScreen
│   └── theme/                       # Supernova palette, typography, Material 3 theme
├── usecase/                         # Business logic
│   ├── AiDescriptionUseCase.kt      # Anthropic API for token descriptions
│   ├── CreateTokenUseCase.kt        # SPL token creation (parameterized supply/split)
│   ├── IpfsUploadUseCase.kt         # Pinata IPFS upload for metadata
│   ├── MetaplexMetadataUseCase.kt   # CreateMetadataAccountV3 transaction builder
│   ├── SolanaAddressUtils.kt        # PDA derivation, ed25519 curve check
│   ├── PersistenceUseCase.kt        # SharedPreferences for wallet + token state
│   └── ...                          # Balance, blockhash, airdrop, memo, transfer
├── util/
│   └── TokenIconGenerator.kt        # Deterministic icon generation from name/symbol
└── viewmodel/
    └── MainViewModel.kt             # StateFlow state, two-TX token creation, fee logic
```

## Key Dependencies

- **Solana Mobile**: `mobile-wallet-adapter-clientlib-ktx:2.0.0`, `web3-solana:0.2.2`, `rpc-core:0.2.3`
- **Crypto**: `multimult:0.2.0` (Base58 encoding)
- **Networking**: Ktor Client 2.3.4 (Android engine)
- **Serialization**: kotlinx-serialization-json 1.6.0-RC
- **DI**: Dagger Hilt 2.48 (kapt)
- **UI**: Jetpack Compose with Material 3, Compose BOM 2023.03.00

## Build & Run

Requires Java 21 (bundled with Android Studio).

```sh
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"

# Build debug APK
./gradlew assembleDebug

# Install on connected device/emulator
./gradlew installDebug

# Run tests
./gradlew test
```

## Configuration

Set API keys in `app/build.gradle.kts` `defaultConfig` block:

| Field | Purpose | Required |
|-------|---------|----------|
| `RPC_URI` | Solana RPC endpoint (default: devnet) | Yes |
| `PINATA_API_KEY` | Pinata IPFS upload | Optional |
| `PINATA_SECRET_KEY` | Pinata IPFS upload | Optional |
| `ANTHROPIC_API_KEY` | AI description generation | Optional |

Token creation works without API keys -- IPFS/metadata/AI features degrade gracefully.

## Prerequisites

- Android Studio with Java 21 JBR
- Android device or emulator (API 24+)
- MWA-compatible wallet app (Phantom, Solflare, Ultimate, or fakewallet)

See the [Solana Mobile setup guide](https://docs.solanamobile.com/getting-started/development-setup) for environment setup.

## Troubleshooting

- **Compatible wallet not found** -- Install an MWA wallet (Phantom, Solflare, or fakewallet)
- **RPC resolution failure** -- Check emulator internet connectivity; restart emulator if DNS fails
- **Token creation fails** -- Ensure wallet has sufficient SOL (~0.5 SOL + rent + fees)
