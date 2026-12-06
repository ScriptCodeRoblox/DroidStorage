# DroidStorage

[![Android CI](https://github.com/ScriptCodeRoblox/DroidStorage/actions/workflows/android-ci.yml/badge.svg)](https://github.com/ScriptCodeRoblox/DroidStorage/actions/workflows/android-ci.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-00E5FF.svg)](LICENSE)
[![Android API](https://img.shields.io/badge/Android-10%20to%2016%20(API%2029--36)-2979FF.svg)](https://developer.android.com/about/versions)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1.21-7F52FF.svg)](https://kotlinlang.org)
[![Offline Only](https://img.shields.io/badge/Network-Offline%20Only-1DE9B6.svg)](SECURITY.md)

**DroidStorage** is a modern, open-source, 100% offline Android storage analyzer and safe file management utility built natively with **Kotlin**, **Jetpack Compose**, and **Material Design 3**.

Designed with a sleek dark-charcoal, cyan, and electric-blue telemetry interface, DroidStorage helps Android users understand where their space is going, locate large files, uncover verified byte-for-byte duplicate files using streaming **SHA-256** hashing, browse accessible directories, and review conservative cleanup recommendations — all while strictly respecting **Android Scoped Storage** and requiring explicit user confirmation before any deletion.

---

## Features

### 1. Storage Dashboard
- Real-time total, used, and available device capacity read via public `StatFs` APIs (zero permissions required).
- Multi-volume detection via `StorageManager` (internal shared storage + mounted removable SD cards).
- Animated radial segmented storage ring chart and horizontal stacked category bar chart.
- Honest breakdown distinguishing **indexed accessible storage** from **OS, apps, and Android-protected directories** — no fabricated numbers.
- Six tappable storage category cards (**Images**, **Videos**, **Audio**, **Documents**, **Archives**, **Other Files**) that drill straight into the Analyzer.
- Quick insights summarizing reclaimable duplicate space and reviewable cleanup categories.
- Start, refresh, and cancel scans with live phase progress, file counts, last scan timestamp, and duration.

### 2. Large Files Analyzer
- Scans accessible MediaStore collections and user-granted Storage Access Framework (SAF) folders asynchronously.
- Quick minimum-size threshold chips (`All Sizes`, `1 MB+`, `10 MB+`, `25 MB+`, `50 MB+`, `100 MB+`, `500 MB+`).
- Category filter pills and real-time search across file name, folder path, format badge, and category.
- Multi-criteria sorting (**Size**, **Name**, **Modified Date**, **Format**) ascending or descending.
- Open compatible files via external Android viewer apps (`Intent.ACTION_VIEW` with scoped read grant).
- Single-item and multi-select batch deletion gated behind an explicit confirmation dialog.

### 3. Duplicate File Detection (SHA-256)
- Memory-bounded streaming SHA-256 hasher (`64 KiB` chunks — handles multi-gigabyte videos without `OutOfMemoryError`).
- Two selectable verification modes:
  - **Two-Stage SHA-256 (Recommended)**: Groups by exact byte size (skipping unique files with zero disk I/O), computes head+tail sample hashes (treating small files as direct full hashes to avoid double reads), and confirms colliding candidates with full streaming SHA-256.
  - **Full SHA-256 Only**: Computes full streaming SHA-256 immediately for all same-size candidates.
- Cross-source deduplication prevents overlapping MediaStore and SAF entries for the same file from ever being flagged as a duplicate of itself.
- Expandable duplicate groups showing short SHA-256 digests, per-file size, copy count, folder path, modified time, and reclaimable space.
- **Smart Select** helpers (`Keep Oldest`, `Keep Newest`, `Keep First`) guaranteed to leave at least one copy unselected per group.
- Escalated **HIGH-risk warning** if a user manually selects *every* copy in a duplicate group.

### 4. Safe Cleanup Recommendations
- Integrated into **Analyzer → Safe Cleanup** for one-stop review.
- Identifies legitimate, conservative cleanup opportunities:
  - Verified duplicate copies (redundant copies only; never recommends deleting the last copy).
  - Temporary and incomplete downloads (`.tmp`, `.bak`, `.part`, `.crdownload`, `Thumbs.db`, `.DS_Store`).
  - Visible 0-byte empty files (automatically excludes hidden marker files such as `.nomedia`).
  - Standalone Android installer packages (`.apk`, `.apks`, `.xapk`).
  - Diagnostic `.log` files.
  - Large compressed archives (`.zip`, `.rar`, `.7z`, `.tar.gz`, `.iso`).
  - Oversized personal media/files (marked high-awareness for backup review).
- Every recommendation includes a color-coded risk badge (`Low Risk`, `Review Carefully`, `Personal Content`) and plain-language guidance. **Nothing is ever deleted automatically.**

### 5. Accessible File Explorer
- Browse persistent user-granted **SAF folders** (`ACTION_OPEN_DOCUMENT_TREE`) using fast direct `DocumentsContract` cursor queries with breadcrumb navigation and Android system back support.
- Browse virtual **Indexed Collections** grouped by storage category.
- Filter by search query, sort with folders grouped ahead of files, multi-select files for confirmed deletion, and grant/revoke folder access anytime.
- **Metadata Inspector Dialog**: Displays formatted size, exact byte count, category, format/MIME type, full modified timestamp, source (`MediaStore` / `SAF Folder`), location path, and an on-demand **Compute SHA-256 Checksum** action.

### 6. Settings & Local Preferences
- Persisted locally with **AndroidX DataStore Preferences**:
  - Default large file threshold (`5 MB` – `250 MB`).
  - Minimum duplicate file size (`All >0 B` – `10 MB`).
  - Duplicate hashing mode (`Two-Stage` vs `Strict Full`).
  - Show/hide dotfiles (hidden files starting with `.`).
  - Binary IEC units (`KiB` / `MiB` / `GiB`) vs decimal SI units (`KB` / `MB` / `GB`).
- Live API-level runtime permission inspector, Android App Settings shortcut, SAF folder grant list, and privacy/about overview.

---

## Screenshots

> **Note:** Pre-rendered device screenshots are intentionally not fabricated in this repository. Once you install the CI-built debug APK (from **GitHub Actions → Android CI → Artifacts → `droidstorage-debug-apk`**) on an Android 10–16 device or emulator, capture screenshots and place them in `docs/screenshots/`:

| Screen | Expected Asset | Highlights |
| --- | --- | --- |
| **Dashboard** | `docs/screenshots/dashboard.png` | Segmented radial gauge, capacity badges, stacked bar, 6 category tiles, scan controls |
| **Analyzer** | `docs/screenshots/analyzer.png` | Large Files threshold/category filters, sort bar, Safe Cleanup risk cards |
| **Duplicates** | `docs/screenshots/duplicates.png` | SHA-256 group cards, Smart Select bar, reclaimable space telemetry |
| **Explorer** | `docs/screenshots/explorer.png` | SAF directory browser, breadcrumbs, metadata dialog with live SHA-256 |
| **Settings** | `docs/screenshots/settings.png` | Scan thresholds, hashing strategy, API permission status, privacy summary |

---

## Technical Architecture

DroidStorage follows a clean, layered architecture with lightweight manual dependency injection (`AppContainer` in `DroidStorageApp.kt`) to keep startup fast, the APK compact, and core logic 100% JVM unit-testable without reflection or annotation processors.

```mermaid
flowchart TB
    UI["Presentation Layer (Jetpack Compose + Material 3)\nDashboard · Analyzer · Duplicates · Explorer · Settings"]
    VM["MainViewModel\nStateFlow / SharedFlow · Confirmation Gates"]
    UC["Domain Use Cases\nAnalyzeLargeFiles · FindDuplicates · BuildCleanupRecommendations"]
    REPO["StorageRepositoryImpl\nSnapshot Cache · Deletion Reconciliation · DataStore Prefs"]
    SCAN["Scanner Layer\nStorageScanCoordinator · StreamContentHasher (SHA-256)"]
    SRC["Android Storage Layer\nDeviceStorageStatsProvider · MediaStoreDataSource\nSafStorageDataSource · FileOperationsManager"]

    UI --> VM
    VM --> UC
    VM --> REPO
    REPO --> SCAN
    SCAN --> UC
    SCAN --> SRC
    REPO --> SRC
```

### Project Structure

```text
DroidStorage/
├── .github/
│   ├── workflows/
│   │   ├── android-ci.yml         # Automated wrapper validation, unit tests, lint & debug APK
│   │   └── release.yml            # Tagged release APK build + SHA-256 checksums
│   ├── ISSUE_TEMPLATE/
│   └── PULL_REQUEST_TEMPLATE.md
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/droidstorage/app/
│       │   │   ├── DroidStorageApp.kt
│       │   │   ├── MainActivity.kt
│       │   │   ├── data/          # PreferencesRepository, StorageRepositoryImpl
│       │   │   ├── domain/        # models, repository interface, use cases
│       │   │   ├── navigation/    # DroidStorageRoute enum (5 tabs)
│       │   │   ├── permissions/   # StoragePermissionState, StoragePermissionHelper
│       │   │   ├── presentation/  # MainViewModel, theme/, components/, screens/
│       │   │   ├── scanner/       # ContentHasher, StreamContentHasher, StorageScanCoordinator
│       │   │   ├── storage/       # StatFs, MediaStore, SAF, FileOperationsManager
│       │   │   └── util/          # ByteFormatter, FileCategoryClassifier, DateTimeFormatter, PathUtils
│       │   └── res/               # Vector adaptive + monochrome icons, splash theme, XML rules
│       └── test/java/com/droidstorage/app/
│           ├── TestFixtures.kt
│           ├── ByteFormatterTest.kt
│           ├── FileCategoryClassifierTest.kt
│           ├── PathUtilsAndDateFormatterTest.kt
│           ├── StreamContentHasherTest.kt
│           ├── FindDuplicatesUseCaseTest.kt
│           ├── AnalyzeLargeFilesUseCaseTest.kt
│           ├── BuildCleanupRecommendationsUseCaseTest.kt
│           ├── StorageScanCoordinatorTest.kt
│           ├── StoragePermissionHelperTest.kt
│           └── MainViewModelTest.kt
├── gradle/
│   ├── libs.versions.toml         # Version catalog
│   └── wrapper/                   # Official Gradle 8.11.1 wrapper + SHA-256 distribution pin
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── README.md
├── CONTRIBUTING.md
├── CHANGELOG.md
├── SECURITY.md
└── LICENSE
```

### Technology Stack
- **Language**: Kotlin `2.1.21`
- **UI Toolkit**: Jetpack Compose (BOM `2025.04.01`), Material Design 3, Navigation Compose `2.8.9`
- **Concurrency**: Kotlin Coroutines `1.10.1` (`StateFlow`, `SharedFlow`, cooperative cancellation)
- **Persistence**: AndroidX DataStore Preferences `1.1.4`
- **Storage APIs**: `MediaStore`, `DocumentsContract` / `DocumentFile` (SAF), `StatFs`, `StorageManager`
- **Build System**: Gradle `8.11.1` + Android Gradle Plugin `8.9.1` (JDK 17)
- **Testing**: JUnit `4.13.2`, `kotlinx-coroutines-test` `1.10.1`

---

## Requirements

- **For Users**: Android device running **Android 10 (API 29)** or higher, up through **Android 16 (API 36)**.
- **For Developers**:
  - **JDK 17** (Eclipse Temurin recommended)
  - **Android SDK Platform 36** & **Build Tools 36.0.0**
  - **Android Studio Meerkat (2024.3.1 Patch 1)** or newer (optional for CLI builds)

---

## Installation

### Option A: Download from GitHub Actions / Releases
1. Open the repository's **Actions** tab and select the latest passing **Android CI** run (or check **Releases** for tagged versions).
2. Download the `droidstorage-debug-apk` artifact and unzip it.
3. Transfer the APK to your Android device and install it (or install via ADB: `adb install -r app-debug.apk`).

### Option B: Build from Source
See **Build Instructions** below.

---

## Build Instructions

```bash
# 1. Clone the repository
git clone https://github.com/ScriptCodeRoblox/DroidStorage.git
cd DroidStorage

# 2. Run all JVM unit tests
./gradlew testDebugUnitTest

# 3. Run Android Lint checks
./gradlew lintDebug

# 4. Assemble the Debug APK
./gradlew assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk

# 5. (Optional) Install directly onto a connected device/emulator via ADB
./gradlew installDebug

# 6. (Optional) Assemble an unsigned Release APK (R8 minified + resource shrunk)
./gradlew assembleRelease
# Output: app/build/outputs/apk/release/app-release-unsigned.apk
```

---

## Permissions Explained

DroidStorage declares **only** the minimum standard read permissions needed for its Android API target range. **No `INTERNET` permission** and **no `MANAGE_EXTERNAL_STORAGE` permission** are declared.

| Permission / Grant | Android Versions | Purpose |
| --- | --- | --- |
| `READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`) | Android 10–12 (API 29–32) | Read shared media and public file metadata via MediaStore. |
| `READ_MEDIA_IMAGES` | Android 13–16 (API 33–36) | Index shared images, photos, and screenshots for category charts, large file inspection, and duplicate detection. |
| `READ_MEDIA_VIDEO` | Android 13–16 (API 33–36) | Index shared videos (usually the largest storage consumer) and find duplicate recordings. |
| `READ_MEDIA_AUDIO` | Android 13–16 (API 33–36) | Index shared music tracks, voice recordings, and podcasts. |
| `READ_MEDIA_VISUAL_USER_SELECTED` | Android 14–16 (API 34–36) | Gracefully supports Android's "Select photos and videos" limited-access option. |
| **Storage Access Framework** (`ACTION_OPEN_DOCUMENT_TREE`) | Android 10–16 (API 29–36) | User-chosen persistent folder access for browsing & scanning Documents, Downloads, Archives, APKs, or external SD cards. Can be revoked anytime inside Settings or Explorer. |

### Deletion Safety Flow
1. User manually selects file(s) and taps **Delete**.
2. DroidStorage displays an in-app **Delete Confirmation Dialog** showing affected filenames, paths, total bytes freed, risk level badge, and irreversible notice.
3. Upon explicit confirmation:
   - **SAF documents** are removed via `DocumentsContract.deleteDocument`.
   - **MediaStore items on Android 11–16 (API 30+)** invoke Android's native `MediaStore.createDeleteRequest` system approval dialog.
   - **MediaStore items on Android 10 (API 29)** handle `RecoverableSecurityException` via the OS approval prompt.

---

## Android Compatibility

| Android Version | API Level | MediaStore Permissions | SAF Explorer | MediaStore Delete Flow | Status |
| --- | --- | --- | --- | --- | --- |
| Android 10 | 29 | `READ_EXTERNAL_STORAGE` | Supported | `RecoverableSecurityException` | Supported |
| Android 11 | 30 | `READ_EXTERNAL_STORAGE` | Supported | `MediaStore.createDeleteRequest` | Supported |
| Android 12 / 12L | 31–32 | `READ_EXTERNAL_STORAGE` | Supported | `MediaStore.createDeleteRequest` | Supported |
| Android 13 | 33 | Granular `READ_MEDIA_*` | Supported | `MediaStore.createDeleteRequest` | Supported |
| Android 14 | 34 | Granular + Selected Visuals | Supported | `MediaStore.createDeleteRequest` | Supported |
| Android 15 | 35 | Granular + Selected Visuals | Supported | `MediaStore.createDeleteRequest` | Supported |
| Android 16 | 36 | Granular + Selected Visuals | Supported | `MediaStore.createDeleteRequest` | Supported (`targetSdk = 36`) |

---

## Privacy & Security

- **100% Local Processing**: Every file scan, categorization, and SHA-256 computation happens strictly on your device.
- **Zero Network Access**: `INTERNET` is not declared in `AndroidManifest.xml`.
- **Zero Telemetry**: No analytics SDKs, no ad networks, no crash uploads, no tracking identifiers.
- **No Cloud Backups**: `android:allowBackup="false"` prevents local settings from being copied off-device.
- **Read full policy**: See [SECURITY.md](SECURITY.md).

---

## Known Limitations

- **Protected System & App Directories**: Under Android Scoped Storage (without root), third-party apps cannot read `/data/data`, `Android/data`, `Android/obb`, or OS partitions. Those bytes are transparently grouped under **System / Apps / Unindexed** on the Dashboard.
- **Non-Media Files on Android 13+**: Android restricts `MediaStore` read permissions on API 33+ to Images, Video, and Audio. To analyze PDFs, ZIP archives, APKs, or logs inside `Documents` or `Downloads`, use **Add Folder (SAF)** to grant explicit access to those folders.
- **Android SAF System Restrictions**: Android's document picker prevents granting the root of internal storage or the `Download` root folder directly on some Android 11+ builds; subfolders and custom directories work as expected.
- **No Visual Similarity Matching Yet**: Duplicate detection currently matches exact byte-for-byte identical files (SHA-256). Re-encoded or resized versions of the same photo have different hashes and are not grouped.
- **No Trash / Recycle Bin Inside App**: Once deleted and confirmed via Android, files cannot be undone from within DroidStorage.

---

## Roadmap

- [ ] Optional move-to-trash (`MediaStore.createTrashRequest`) toggle for Android 11+ MediaStore files.
- [ ] Perceptual image similarity mode (dHash / pHash) to catch resized or re-compressed duplicate photos.
- [ ] Folder size treemap / sunburst visualization for granted SAF directory trees.
- [ ] Exportable local JSON/CSV storage report (saved via `ACTION_CREATE_DOCUMENT`).
- [ ] Scheduled low-battery-aware background scan notifications via WorkManager (opt-in).
- [ ] Jetpack Compose UI instrumentation tests on emulator matrix in CI.
- [ ] Multi-language localization support.

---

## Contributing

Contributions are welcome! Please read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request, and check the issue templates for bug reports and feature requests.

---

## License

DroidStorage is released under the **MIT License**. See [LICENSE](LICENSE) for full details.
