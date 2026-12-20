# AGENTS.md — Ivy Wallet Personal (Offline Fork)

Quick-start guide for AI coding agents working in this repository.

## Project Overview

- **App:** Ivy Wallet Personal (`com.ivy.wallet.offline`, debug suffix `.debug`) — an offline-first personal finance Android app forked from Ivy Wallet.
- **Repo:** `https://github.com/NaveenKumarYeluri/ivy-wallet-personal`
- **Default branch:** `main`
- **Default currency:** `INR`
- **Recent focus:** Consistent theming, encrypted vault backups (`.ivybkp`), scheduled auto-backups (separate ZIP and Encrypted Vault schedules), Quick Log templates with category icon suggestions, category search in transaction creation, accurate rolling Reports, App Lock refinements (Android 9 device credentials + screen-off-only toggle), and performance on large multi-year datasets.

## Tech Stack & Versions

Defined in [`gradle/libs.versions.toml`](gradle/libs.versions.toml):

- **Kotlin:** `2.5.0` | **AGP:** `9.5.3` | **JDK (CI):** `21` (`jvmTarget = 17`)
- **SDK:** `minSdk = 28` (Android 9), `compileSdk = 37.1`, `targetSdk = 36`
- **UI:** Jetpack Compose `1.13.1`, Material 3 `1.5.0`, Glance `1.2.0`
- **DI / Async:** Hilt `2.61`, Coroutines `1.11.0`, Arrow `2.3.0`
- **Storage / Jobs:** Room `2.8.5`, WorkManager `2.12.0`, Kotlinx Serialization `1.13.0`
- **Linter / Tests:** Detekt `2.0.0-alpha.8`, MockK `1.14.13`, Kotest `6.2.7`
- **Build version:** `versionName` is date-based (`yyyy.MM.dd`) in `app/build.gradle.kts`; `versionCode` is in `libs.versions.toml`.

## Build, CI & Device Testing

- **Primary build mechanism:** GitHub Actions workflow [`.github/workflows/apk.yml`](.github/workflows/apk.yml) runs on every push to `main`, PR, and manual dispatch on `ubuntu-26.04` with Temurin JDK 21:
  - `./gradlew assembleRelease --stacktrace` → artifact `IvyWallet-Personal-Optimized.apk`
  - `./gradlew assembleDebug --stacktrace` → artifact `IvyWallet-Offline-Debug.apk`
- **Local environment note:** Some developer machines do **not** have a local JDK/Gradle installed. Check `java -version` before running `./gradlew`; if unavailable, push or open a PR and inspect CI via `gh run list` / `gh run view <id> --log-failed`.
- **Signing:** When `SIGNING_STORE_PASSWORD` is unset, `release` falls back to the repo's `debug.jks` (`IVY7834!DEbug`). Do not commit real release signing secrets.
- **Release safety:** Never uninstall or wipe `com.ivy.wallet.offline` data on a connected test device without explicit user approval.
- **Do not commit** generated APK binaries at the repo root.

## Module Layout

Declared in [`settings.gradle.kts`](settings.gradle.kts):

- `:app` — `RootActivity`, `RootViewModel`, Hilt bindings (`AppBindingsModule`), WorkManager auto-backup (`AutoBackupWorker`, `WorkManagerAutoBackupScheduler`), manifest, `proguard-rules.pro`.
- `:feature:*` — One module per screen/feature (`home`, `accounts`, `reports`, `settings`, `import-data`, `transactions`, `edit-transaction`, `budgets`, `categories`, `loans`, `planned-payments`, `balance`, `piechart`, `search`, `exchange-rates`, `onboarding`, `main`, etc.).
- `:shared:base` — `SharedPrefs` keys, utilities, base types.
- `:shared:data:core` — Room database, DAOs/entities (`TransactionEntity`, etc.), `BackupDataUseCase`, `AutoBackupExecutor`, `CryptoVault`, `ZipUtils`.
- `:shared:data:model` — Core domain/data models.
- `:shared:domain` — Use cases (e.g., `ExportCsvUseCase`), repositories.
- `:shared:ui:core`, `:shared:ui:navigation` — Shared Compose UI, theme, navigation routes.
- `:temp:legacy-code`, `:temp:old-design` — Legacy Compose components and modals (still actively used! e.g. `ChooseCategoryModal`, `IncomeExpenseCards`, `SavingsGoalModal`, `BufferBattery`, `TrnDateDividers`, `AccountDataAct`).
- `:widget:*` — Home-screen Glance widgets (`balance`, `add-transaction`, `shared-base`).

See also [`docs/guidelines/Architecture.md`](docs/guidelines/Architecture.md) and [`docs/guidelines/Screen-Architecture.md`](docs/guidelines/Screen-Architecture.md) for upstream conventions.

## Key Files & Subsystems

| Subsystem | Key Files |
|---|---|
| App entry, App Lock, pickers | `app/src/main/java/com/ivy/wallet/RootActivity.kt`, `RootViewModel.kt`, `app/src/main/AndroidManifest.xml` |
| Prefs & feature flags | `shared/base/src/main/java/com/ivy/base/legacy/SharedPrefs.kt` |
| Encrypted Vault & ZIP | `shared/data/core/src/main/java/com/ivy/data/backup/CryptoVault.kt`, `ZipUtils.kt`, `BackupDataUseCase.kt` |
| Auto-Backup (ZIP & Encrypted) | `shared/data/core/src/main/java/com/ivy/data/backup/AutoBackupExecutor.kt`, `app/src/main/java/com/ivy/wallet/backup/AutoBackupWorker.kt`, `WorkManagerAutoBackupScheduler.kt`, `feature/settings/.../AutoBackupModal.kt` |
| ProGuard / R8 | `app/proguard-rules.pro` (keep rules for `ListenableWorker` subclasses) |
| Settings | `feature/settings/src/main/java/com/ivy/settings/SettingsViewModel.kt`, `SettingsScreen.kt` |
| Reports | `feature/reports/src/main/java/com/ivy/reports/ReportViewModel.kt`, `ReportScreen.kt`, `temp/legacy-code/.../IncomeExpenseCards.kt` |
| Home & Quick Log | `feature/home/.../HomeViewModel.kt`, `HomeTab.kt`, `QuickTemplateManager.kt`, `QuickTemplatesRow.kt` |
| Categories & modals | `temp/legacy-code/.../ChooseCategoryModal.kt`, `SavingsGoalModal.kt` |
| CSV export | `shared/domain/src/main/java/com/ivy/domain/usecase/csv/ExportCsvUseCase.kt` |

## Conventions & Known Gotchas

1. **Compose `TextFieldValue` cursor bug:** Never pass a plain `String` to a Compose `TextField` that reconstructs `TextFieldValue(string)` on every change — it resets the cursor to index 0 (feels like right-to-left typing). Keep `TextFieldValue` state and preserve `selection`.
2. **WorkManager + R8:** Release builds run `isMinifyEnabled = true`. Any `ListenableWorker` subclass must have a keep rule in `app/proguard-rules.pro`.
3. **Never wipe all of `cacheDir`:** Use a dedicated subdirectory when creating temp backup/export files.
4. **String resources:** Double-check that every `stringResource(R.string.*)` exists across modules before pushing — missing resources break `:compileReleaseKotlin` in CI.
5. **Security:**
   - Do not add `AUTO_ENCRYPT_BACKUP_PASSWORD` or other secrets to `BackupDataUseCase.getSharedPrefsData()`.
   - Preserve Zip Slip canonical-path checks in `ZipUtils.kt` and formula sanitization (`sanitizeFormula()`) in `ExportCsvUseCase.kt`.
   - Keep `android:allowBackup="false"`, `android:usesCleartextTraffic="false"`, and `RECEIVER_NOT_EXPORTED` for dynamic receivers.
6. **Commit style:** Prefer Conventional Commits with scope, one logical bug/feature per commit (e.g., `fix(reports): ...`, `feat(backup): ...`, `perf: ...`).

## Known Open Audit Items (as of `c94468d`)

### Bugs
- `SavingsGoalModal.kt` (around lines 133–165): `TextFieldValue(string)` cursor-reset bug.
- `ReportViewModel.recomputeDefaultReports()`: does not populate `history`, so `IncomeExpensesCards` shows `"0 transactions"` on auto-generated reports.
- `RootActivity.setupDatePicker()`: legacy `MaterialDatePicker` inherits dark/purple `AppTheme` instead of the active user theme.
- UI polish: bottom navbar `"Accounts"` label wraps on narrower screens; scrolled Settings content overlaps translucent top bar.

### Security
- **HIGH:** `SharedPrefs.AUTO_ENCRYPT_BACKUP_PASSWORD` is stored plaintext in `ivy_wallet_prefs` (move to `EncryptedSharedPreferences` / Android Keystore).
- **MEDIUM:** `CryptoVault.kt` uses PBKDF2 `65,536` iterations (consider bumping vault version with higher iterations while keeping v1 decrypt compatibility).
- **MEDIUM:** Release signing falls back to committed `debug.jks` when `SIGNING_STORE_PASSWORD` is absent (fine for personal CI builds, not for public store releases).
- **LOW:** Auto-backup & vault password fields lack `PasswordVisualTransformation` masking.

### Performance
- **HIGH:** `TransactionEntity.kt` lacks Room `@Index` annotations (`dateTime`, `accountId`, `toAccountId`, `categoryId`, `dueDate`, `isDeleted`); requires Room schema migration.
- **MEDIUM:** `BackupDataUseCase.accommodateExistingAccountsAndCategories()` does repeated full-JSON string `.replace(...)`.
- **MEDIUM:** `ReportViewModel.recomputeDefaultReports()` calls `exchangeAct` per non-base-currency transaction without rate caching and maps `toLegacy` unconditionally.
- **MEDIUM:** `AccountDataAct.kt` executes per-account SQLite queries sequentially.
