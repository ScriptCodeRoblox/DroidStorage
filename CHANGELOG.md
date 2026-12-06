# Changelog

All notable changes to **DroidStorage** are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.0] - 2026-12-06

### Added
- **Initial complete Android project scaffold**: Gradle 8.11.1 wrapper with SHA-256 verification, version catalog (`gradle/libs.versions.toml`), Android Gradle Plugin 8.9.1, Kotlin 2.1.21, Jetpack Compose BOM 2025.04.01, Material 3, Android 10–16 (`minSdk = 29`, `targetSdk = 36`, `compileSdk = 36`).
- **Storage Dashboard**: Total, used, and free capacity via `StatFs`; multi-volume detection via `StorageManager`; animated radial segmented ring chart; horizontal stacked category bar chart; honest unindexed/system storage delta; 6 tappable category tiles; quick insights for duplicates and cleanup; scan/refresh/cancel controls; last scan timestamp and duration.
- **Large Files Analyzer**: Threshold presets (`All`, `1 MB+` through `500 MB+`), category filters, full-text search across name/path/format, multi-criteria sorting (Size, Name, Modified Date, Format — asc/desc), batch multi-select, file opening via `ACTION_VIEW`, and user-confirmed deletion.
- **Duplicate File Detection**: Memory-bounded streaming SHA-256 engine with two verification modes (`Two-Stage Head+Tail + Full SHA-256` and `Strict Full SHA-256`), cross-source deduplication preventing MediaStore/SAF self-duplicates, expandable grouped results with short SHA-256 digests, Smart Select helpers (`Keep Oldest`, `Keep Newest`, `Keep First`) that always preserve at least one copy, and escalated HIGH-risk warnings if a user manually selects every copy in a group.
- **File Explorer**: Browse user-granted Storage Access Framework (SAF) folder trees recursively via fast `DocumentsContract` cursor queries with breadcrumb trail and system back handling, plus virtual indexed MediaStore category collections, search, sorting, multi-select deletion, and a metadata inspector dialog with on-demand SHA-256 checksum calculation.
- **Safe Cleanup Recommendations**: Conservative, manual-only recommendations covering verified duplicate copies, temporary/incomplete files (`.tmp`, `.bak`, `.part`, `.crdownload`), visible 0-byte files (excluding hidden `.nomedia` markers), leftover APK installers, diagnostic `.log` files, large compressed archives, and oversized personal media — each paired with plain-language risk levels and explanations.
- **Scoped Storage & Runtime Permissions**: Adaptive permission handling across Android 10–12 (`READ_EXTERNAL_STORAGE`), Android 13 (`READ_MEDIA_IMAGES/VIDEO/AUDIO`), and Android 14–16 (`READ_MEDIA_VISUAL_USER_SELECTED`), plus SAF `ACTION_OPEN_DOCUMENT_TREE` persistable folder grants and native OS deletion dialogs (`MediaStore.createDeleteRequest` on API 30+, `RecoverableSecurityException` on API 29).
- **Settings & Local Persistence**: DataStore Preferences for default large file threshold, minimum duplicate file size, hashing strategy, hidden dotfiles toggle, binary IEC units (`MiB`/`GiB`) toggle, permission status inspector, and SAF folder grant management.
- **Futuristic Dark Theme & Adaptive Icon**: Charcoal backgrounds, cyan (`#00E5FF`) and electric blue (`#2979FF`) accents, subtle gradients, tabular numeric typography, splash screen theme, and vector adaptive + monochrome launcher icons.
- **Unit Test Suite**: Comprehensive JUnit 4 + `kotlinx-coroutines-test` tests covering formatting, classification, streaming hashing, duplicate detection (including 10,000-file performance benchmark), large file analysis, cleanup recommendations, multi-phase scan coordination, API 29–36 permission matrix, and ViewModel deletion confirmation safety gates.
- **CI/CD & Documentation**: GitHub Actions workflows for automated validation, testing, lint, debug APK artifacts, and tagged release builds; `README.md`, `CONTRIBUTING.md`, `LICENSE` (MIT), `SECURITY.md`, issue/PR templates.
