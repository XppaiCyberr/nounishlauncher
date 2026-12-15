# Nounish Launcher — Improvement Suggestions & Roadmap

A prioritized technical audit and roadmap for **Nounish Launcher** (`v1.1`, `versionCode 47`), covering security, performance, bug fixes, architecture maintainability, Play Store readiness, and zero-bloat product ideas.

---

## 1. Security & Release Hygiene (High Priority)

### 1.1 Remove Release Keystore & Hardcoded Credentials from Git
- **Issue**: `release.jks` is tracked in Git and signing credentials (`storePassword`, `keyAlias`, `keyPassword`) are committed in plaintext in [app/build.gradle.kts](app/build.gradle.kts#L22-L33). Anyone with repository access can sign counterfeit APKs that Android will treat as legitimate updates for `com.nounish.launcher`.
- **Recommendation**:
  - Add `*.jks` and `*.keystore` to [.gitignore](.gitignore).
  - Read signing configuration from `local.properties` or environment variables locally, and from encrypted GitHub Actions Secrets in [.github/workflows/release.yml](.github/workflows/release.yml).
  - Rotate to a fresh keystore (and enable Google Play App Signing before Play Store distribution).

### 1.2 Remove Hardcoded Alchemy API Keys
- **Issue**: Hardcoded Alchemy Ethereum Mainnet keys are committed directly in source code:
  - [NounsRepository.kt](app/src/main/java/com/nounish/launcher/data/NounsRepository.kt#L345)
  - [NounsRepository.kt](app/src/main/java/com/nounish/launcher/data/NounsRepository.kt#L662)
  - [LilNounsRepository.kt](app/src/main/java/com/nounish/launcher/data/LilNounsRepository.kt#L68)
- **Recommendation**:
  - Rotate both Alchemy keys.
  - Default to keyless public RPC endpoints (or a rate-limited proxy), and add an optional **Custom Ethereum RPC URL** field in Settings so power users can supply their own node/API key.

---

## 2. Performance, Battery & Confirmed Bugs

### 2.1 Decouple Volatile Market/DAO Caches from Preferences DataStore
- **Issue**: Every Binance WebSocket tick calls `settingsStore.updateCachedPrices(updatedCache)` in [MainViewModel.kt](app/src/main/java/com/nounish/launcher/MainViewModel.kt#L787-L789). Because cached Crypto, IDX, Nouns, Lil Nouns, and Digest JSON payloads live inside the same Preferences DataStore as user settings ([SettingsStore.kt](app/src/main/java/com/nounish/launcher/data/SettingsStore.kt#L273-L382)), each tick:
  1. Rewrites the DataStore file to disk (high I/O and battery usage).
  2. Re-parses *all* cached JSON blobs inside `settingsFlow`.
  3. Emits a new `LauncherSettings` instance, re-triggering downstream `combine(settings, ...)` flows—including re-sorting all installed apps in `allApps` ([MainViewModel.kt](app/src/main/java/com/nounish/launcher/MainViewModel.kt#L84-L89)).
- **Recommendation**:
  - Store volatile market/DAO caches in dedicated in-memory `MutableStateFlow`s backed by separate JSON cache files (persisted on a 30–60s throttle or in `onPause`), leaving `SettingsStore` strictly for user preferences.
  - Guard derived flows with `.map { ... }.distinctUntilChanged()` before expensive operations such as sorting apps.

### 2.2 Isolate 1-Second Clock Recomposition in `HomeScreen`
- **Issue**: [HomeScreen.kt](app/src/main/java/com/nounish/launcher/ui/HomeScreen.kt#L158-L189) updates `currentTime` every 1,000 ms at the top level of the ~2,000-line composable and allocates new `SimpleDateFormat` instances each second, even when `showClockSeconds == false`.
- **Recommendation**:
  - Extract Clock and Auction Countdown into small isolated `@Composable` components so only text nodes recompose.
  - `remember` `SimpleDateFormat` instances keyed on `(pattern, locale)`.
  - Tick aligned to minute boundaries when `showClockSeconds` is `false`.

### 2.3 Logic Bugs to Fix
1. **Disabling Crypto blocks background polling for IDX, Nouns, and Lil Nouns**
   - [MainViewModel.kt](app/src/main/java/com/nounish/launcher/MainViewModel.kt#L839-L855) returns early at `if (!currentSettings.cryptoPriceEnabled) return` before invoking `fetchIdxPrices()`, `fetchNounsAuction()`, `fetchNounsProposals()`, `fetchNounsCandidates()`, `fetchLilProposals()`, and `fetchLilDigest()`.
   - **Fix**: Guard only the Binance crypto & USD/IDR calls behind `cryptoPriceEnabled`.
2. **Swipe-left custom app is ignored**
   - `swipeLeftPackage` is configurable in Settings and persisted in `SettingsStore`, but [MainActivity.kt](app/src/main/java/com/nounish/launcher/MainActivity.kt#L416-L422) never falls back to launching `settings.swipeLeftPackage` when both Governance screens are disabled (unlike `onSwipeRight` directly below it).
3. **`onResume` refresh lifecycle mismatch**
   - [MainActivity.kt](app/src/main/java/com/nounish/launcher/MainActivity.kt#L689-L697) checks `currentScreenState.value == Screen.Home`, treating `Governance`, `LilGovernance`, and `LilDigest` as `!isHome` (Drawer refresh mode) and ignoring governance screen enable flags—inconsistent with the `LaunchedEffect` in [MainActivity.kt](app/src/main/java/com/nounish/launcher/MainActivity.kt#L246-L249).
4. **Daily wallpaper offset race & double sync**
   - [cycleDailyWallpaper()](app/src/main/java/com/nounish/launcher/MainViewModel.kt#L1823-L1837) increments the DataStore offset and then calculates `settings.value.dailyWallpaperOffset + 1`, which can jump by `+2` if DataStore emits before that line executes. Meanwhile, [MainActivity.kt](app/src/main/java/com/nounish/launcher/MainActivity.kt#L210-L214) triggers a second concurrent `syncDailyWallpaper()` when `dailyWallpaperOffset` changes.
   - **Fix**: Capture `val nextOffset = settings.value.dailyWallpaperOffset + 1` before writing (or return the new offset from `SettingsStore`), and deduplicate sync calls in `MainViewModel`.
5. **Binance WebSocket RFC 6455 edge cases**
   - [BinanceWebSocketClient.kt](app/src/main/java/com/nounish/launcher/data/BinanceWebSocketClient.kt#L128-L147) does not echo Ping payload bytes in `sendPong()` (required by RFC 6455 §5.5.3), does not abort if `totalRead < payloadBytes.size` on EOF, and does not handle fragmented frames (`FIN = 0` / continuation opcode `0x0`).
6. **`LauncherApps.Callback` leak**
   - [AppRepository.kt](app/src/main/java/com/nounish/launcher/data/AppRepository.kt#L68) registers `launcherAppsCallback` in `init` without unregistering it when [MainViewModel.onCleared()](app/src/main/java/com/nounish/launcher/MainViewModel.kt#L2149-L2153) is called.

---

## 3. Architecture, Code Hygiene & Play Store Readiness

### 3.1 Modularize Large Files & Reduce Parameter Sprawl
| File | Current Size | Suggested Refactor |
|---|---|---|
| [SettingsScreen.kt](app/src/main/java/com/nounish/launcher/ui/SettingsScreen.kt) | 2,601 lines (~70 callbacks) | Split per category under `ui/settings/` and pass a sealed `SettingsAction` dispatcher. |
| [MainViewModel.kt](app/src/main/java/com/nounish/launcher/MainViewModel.kt) | 2,154 lines | Extract market polling, governance pagination, and wallpaper sync into dedicated coordinators/use-cases. |
| [HomeScreen.kt](app/src/main/java/com/nounish/launcher/ui/HomeScreen.kt) | 1,999 lines (~55 params) | Group into structured UI state + sealed `HomeAction` and extract widgets (Clock, Auction, Market Carousel, Pinned Apps). |
| [SettingsStore.kt](app/src/main/java/com/nounish/launcher/data/SettingsStore.kt) | 1,444 lines | Move market/DAO caches out to a dedicated `FeedCacheStore`; keep user preferences and JSON backup/restore focused. |
| [GovernanceScreen.kt](app/src/main/java/com/nounish/launcher/ui/GovernanceScreen.kt) / [LilGovernanceScreen.kt](app/src/main/java/com/nounish/launcher/ui/LilGovernanceScreen.kt) / [LilDigestScreen.kt](app/src/main/java/com/nounish/launcher/ui/LilDigestScreen.kt) | 2,509 lines combined | Share reusable proposal cards, voting bars, filter chips, and animated `⌐◨-◨` refresh/pagination loaders. |

- Also consolidate duplicated `HttpURLConnection` GET/POST helpers across `NounsRepository`, `LilNounsRepository`, `PriceRepository`, `IdxRepository`, and `DailyWallpaperRepository` into a single lightweight `SimpleHttpClient` utility.

### 3.2 Clean Up Dead Code & Stale Defaults/Docs
- **Unused Accessibility Service**: [LockScreenService.kt](app/src/main/java/com/nounish/launcher/service/LockScreenService.kt), [accessibility_service_config.xml](app/src/main/res/xml/accessibility_service_config.xml), and `accessibility_service_description` in [strings.xml](app/src/main/res/values/strings.xml) are unused since double-tap lock was replaced by hide/show widgets. Removing them eliminates unnecessary Google Play Accessibility Service review friction.
- **Redundant Manifest Package Receiver**: Manifest-declared `PACKAGE_ADDED` / `PACKAGE_REMOVED` / `PACKAGE_REPLACED` broadcasts ([AndroidManifest.xml](app/src/main/AndroidManifest.xml#L39-L48)) are not delivered on API 26+ (`minSdk = 26`). Since `LauncherApps.Callback` in `AppRepository` already receives all app lifecycle updates reliably, remove [PackageChangeReceiver.kt](app/src/main/java/com/nounish/launcher/service/PackageChangeReceiver.kt) and clear `IconCache` directly inside `LauncherApps.Callback`.
- **Neutral Default Corner Text**: Change the default `cornerText` from `"xppaicyber"` in [SettingsStore.kt](app/src/main/java/com/nounish/launcher/data/SettingsStore.kt#L135) to a neutral default (e.g., `"⌐◨-◨"` or empty string) for new installs.
- **Sync Documentation**: Update [README.md](README.md#L162) to reflect double-tap hide/show widgets (replacing "Double-Tap: Screen lock") and document the v1.1 Daily Animated Wallpaper feature.

### 3.3 Upgrade Target SDK, Tooling & CI/CD
- **Target API & Dependencies**: [app/build.gradle.kts](app/build.gradle.kts#L8-L13) currently targets `compileSdk = 34` / `targetSdk = 34`, Kotlin `1.9.24`, AGP `8.3.2`, Compose BOM `2024.04.01`, and `datastore-preferences:1.0.0`.
  - Upgrade to **API 35/36** to meet Google Play target SDK requirements.
  - Upgrade to **Kotlin 2.x** + a recent Compose BOM to gain Compose Strong Skipping Mode with minimal APK impact.
- **CI Test & Lint Gate**:
  - Add a GitHub Actions CI workflow (`.github/workflows/ci.yml`) running `./gradlew test lintDebug` on pushes and PRs.
  - Gate [.github/workflows/release.yml](.github/workflows/release.yml) on passing unit tests, narrow the tag trigger from `['v*', '*']` to `['v*']`, publish SHA-256 checksums, and optionally build `.aab` bundles alongside the `.apk`.

---

## 4. Product & UX Ideas (Zero-Bloat Friendly)

1. **Interactive `HorizontalPager` Spaces**
   - Replace discrete swipe-triggered `AnimatedContent` transitions across `LilDigest <-> Home <-> Governance <-> LilGovernance` with Compose's built-in `HorizontalPager` for smooth, finger-tracking horizontal navigation with zero added dependencies.
2. **Smarter Drawer Search & Inline Converter**
   - Add fuzzy/subsequence app matching in the App Drawer (e.g., `wa` → *WhatsApp*, `gm` → *Gmail*).
   - Extend [MathEvaluator.kt](app/src/main/java/com/nounish/launcher/util/MathEvaluator.kt) with lightweight inline conversions using cached prices (e.g., `0.5 eth`, `100 usd` → IDR/USDT).
   - Add a quick search bar at the top of Settings to locate any of the 50+ toggles instantly.
3. **Configurable Endpoints in Settings**
   - Allow users to set custom Ethereum RPC URLs and a custom Daily Wallpaper manifest JSON URL to preserve resilience and decentralization.
4. **Opt-In Local On-Chain Alerts (`WorkManager`)**
   - Optional, battery-friendly periodic background checks (no backend server, no FCM) that post a quiet local notification when a Nouns/Lil Nouns proposal opens for voting or the active auction has `< 15m` remaining.
5. **Zero-Dependency Wallet Handoff (EIP-681)**
   - Implement the `NounsTransactionBuilder` already designed in [NOUNS_TRANSACTION_PAYLOAD.md](NOUNS_TRANSACTION_PAYLOAD.md) using `ethereum:` deep links so tapping **Bid** or **Settle** hands off directly to installed mobile wallets (MetaMask, Rainbow, etc.) without bundling heavy Web3 SDKs.
