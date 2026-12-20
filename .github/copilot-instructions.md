# GitHub Copilot Instructions

Follow [`AGENTS.md`](../AGENTS.md) as the canonical quick-start guide for this repository.

Key points:
- Offline-first Android finance app (`com.ivy.wallet.offline`), Kotlin 2.5.0, Jetpack Compose 1.13.1, Hilt 2.61, Room 2.8.5, WorkManager 2.12.0, `minSdk = 28`.
- Release & Debug APKs are built by GitHub Actions (`.github/workflows/apk.yml`) with R8 enabled on Release.
- Keep `ListenableWorker` ProGuard keep rules in `app/proguard-rules.pro`.
- Never export `SharedPrefs.AUTO_ENCRYPT_BACKUP_PASSWORD` in `BackupDataUseCase.getSharedPrefsData()`.
- Preserve Zip Slip checks in `ZipUtils.kt` and CSV formula sanitization in `ExportCsvUseCase.kt`.
- Avoid reconstructing `TextFieldValue(string)` on each `onValueChange` (resets cursor to index 0).
- Use Conventional Commits with scope (e.g., `fix(reports): ...`, `feat(backup): ...`).
