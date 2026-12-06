# Contributing to DroidStorage

Thank you for considering contributing to **DroidStorage**! We welcome bug reports, documentation updates, tests, accessibility improvements, and focused feature pull requests.

## Core Engineering Principles

Every contribution must respect these invariants:

1. **Offline & Private by Design** — Do not add `INTERNET`, analytics, ad SDKs, crash telemetry uploads, or cloud sync libraries.
2. **Scoped Storage First** — Use public Android APIs (`MediaStore`, `Storage Access Framework`, `StatFs`, `StorageManager`). No root, no hidden/private APIs, no permission bypasses, and no `MANAGE_EXTERNAL_STORAGE`.
3. **Never Delete Silently** — Every file deletion must pass through an explicit in-app confirmation dialog explaining the affected paths, byte totals, and risks (plus Android's native `MediaStore.createDeleteRequest` / `RecoverableSecurityException` approval for MediaStore items).
4. **Honest Storage Reporting** — Never fabricate inaccessible system or per-app data numbers; clearly label unindexed OS/app bytes.
5. **Fast & Lightweight** — Stream large files in bounded buffers (`O(1)` memory), keep disk I/O off the main thread, and check coroutine cancellation regularly.

## Architecture Overview

```text
app/src/main/java/com/droidstorage/app/
├── data/          # DataStore preferences and repository implementations
├── domain/        # Pure Kotlin models, repository interfaces, and use cases
├── navigation/    # Bottom navigation routes and metadata
├── permissions/   # API 29–36 runtime permission resolver and explanations
├── presentation/  # ViewModel, Material 3 theme, reusable components, 5 screens
├── scanner/       # Streaming SHA-256 content hasher and multi-phase scan coordinator
├── storage/       # Android StatFs, MediaStore, SAF DocumentsContract, and FileOperationsManager
└── util/          # Formatting, MIME/extension classification, date/path helpers
```

Keep `domain/`, `scanner/` interfaces, `util/`, and `MainViewModel` free of direct `android.net.Uri` or framework-coupled calls so JVM unit tests stay fast and reliable.

## Local Setup & Verification

1. Fork and clone the repository:
   ```bash
   git clone https://github.com/ScriptCodeRoblox/DroidStorage.git
   cd DroidStorage
   ```
2. Ensure **JDK 17** and **Android SDK Platform 36** (`build-tools;36.0.0`) are installed (or open directly in Android Studio Meerkat / 2024.3.1 Patch 1 or newer).
3. Create a feature branch from `main`:
   ```bash
   git checkout -b feat/your-change
   ```
4. Run unit tests, Android Lint, and a debug build before opening a pull request:
   ```bash
   ./gradlew testDebugUnitTest
   ./gradlew lintDebug
   ./gradlew assembleDebug
   ```

## Style Guidelines

- Follow official Kotlin coding conventions (`kotlin.code.style=official`).
- Format sizes via `ByteFormatter` so binary/SI unit preference is respected globally.
- Pass explicit `Locale` to any `String.format(...)` call to avoid Android Lint `DefaultLocale` warnings.
- Include unit tests for any new business logic, parser, classifier, scanner phase, or ViewModel state transition.

## Pull Request Process

1. Fill out the pull request checklist.
2. Keep pull requests focused on a single bug fix or feature.
3. Wait for the **Android CI** GitHub Actions workflow (`validate-and-build`) to pass.
4. Respond clearly to review feedback.

## License

By submitting a contribution, you agree that your work will be licensed under the project's [MIT License](LICENSE).
