# CLAUDE.md

## Project Overview

Solana Kotlin Compose Scaffold — an Android starter app for building Solana Mobile dApps using Jetpack Compose. Demonstrates wallet connection, transaction signing, airdrop requests, and balance management via the Mobile Wallet Adapter protocol.

## Build & Run

```sh
# Requires JAVA_HOME pointing to Java 21 (Android Studio JBR)
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"

# Build debug APK
./gradlew assembleDebug

# Run tests
./gradlew test

# Run Android instrumented tests
./gradlew connectedDebugAndroidTest
```

## Toolchain

| Tool              | Version |
|-------------------|---------|
| Gradle            | 8.5     |
| AGP               | 8.2.2   |
| Kotlin            | 1.9.22  |
| Compose Compiler  | 1.5.8   |
| Compile/Target SDK| 34      |
| Min SDK           | 24      |
| Java target       | 11      |

Java 21 (bundled with Android Studio) requires `--add-opens` JVM args in `gradle.properties` for kapt compatibility.

## Architecture

Single-module app (`app/`) using MVVM with Hilt DI.

```
app/src/main/java/com/example/solanakotlincomposescaffold/
├── MainActivity.kt                  # Compose UI entry point
├── SolanaKotlinComposeScaffoldApp.kt # Hilt application class
├── di/                              # Hilt modules (ViewModelComponent scope)
├── networking/                      # Ktor HTTP driver for Solana RPC
├── ui/theme/                        # Material 3 theming (Color, Theme, Type)
├── usecase/                         # Business logic (RPC calls, persistence)
│   ├── AccountBalanceUseCase.kt
│   ├── ConfirmTransactionUseCase.kt
│   ├── LatestBlockhashUseCase.kt
│   ├── MemoTransactionUseCase.kt
│   ├── PersistenceUseCase.kt        # SharedPreferences for wallet state
│   ├── RequestAirdropUseCase.kt
│   └── SendTransactionsUseCase.kt
└── viewmodel/
    └── MainViewModel.kt             # StateFlow-based state management
```

## Key Dependencies

- **Solana Mobile**: `mobile-wallet-adapter-clientlib-ktx:2.0.0`, `web3-solana:0.2.2`, `rpc-core:0.2.3`
- **Crypto**: `multimult:0.2.0` (Base58 encoding)
- **Networking**: Ktor Client 2.3.4 (Android engine)
- **Serialization**: kotlinx-serialization-json 1.6.0-RC
- **DI**: Dagger Hilt 2.48 (uses kapt, not KSP)
- **UI**: Jetpack Compose with Material 3, Compose BOM 2023.03.00

## Configuration

- RPC endpoint is set via `BuildConfig.RPC_URI` (default: `https://api.devnet.solana.com`)
- Defined in `app/build.gradle.kts` under `buildConfigField`
- Wallet connection state persisted in SharedPreferences via `PersistenceUseCase`

## Conventions

- Use cases are functional classes injected via Hilt into the ViewModel
- All RPC interactions go through the `HttpDriver` in `networking/`
- UI state exposed as `StateFlow` from `MainViewModel`
- Coroutines dispatched on `Dispatchers.IO` for network calls
- Annotation processing uses kapt (not KSP) — requires `--add-opens` JVM args on Java 17+
