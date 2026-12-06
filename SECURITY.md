# Security Policy

## Privacy & Security Guarantees

DroidStorage is engineered as a **strictly offline, local-only Android utility**:

- **No `INTERNET` permission** — The application manifest intentionally omits `android.permission.INTERNET` and `ACCESS_NETWORK_STATE`. DroidStorage cannot upload files, transmit metadata, or contact external servers.
- **No cloud backup of local settings** — `android:allowBackup="false"` along with explicit exclusion rules in `backup_rules.xml` and `data_extraction_rules.xml`.
- **Least-privilege storage access** — Uses standard scoped MediaStore permissions and user-selected Storage Access Framework (SAF) folder grants. Does not request `MANAGE_EXTERNAL_STORAGE`, root privileges, or hidden platform APIs.
- **Destructive operation safeguards** — Files are never removed automatically. Every deletion requires explicit confirmation in an in-app review dialog displaying affected paths, total bytes, and risk level. MediaStore items on Android 11–16 additionally require native Android OS approval via `MediaStore.createDeleteRequest`.
- **Reproducible Gradle wrapper** — `gradle-wrapper.properties` pins the official SHA-256 distribution digest (`distributionSha256Sum`) and GitHub Actions validates `gradle-wrapper.jar` on every run.

## Supported Versions

| Version | Supported |
| ------- | --------- |
| `1.0.x` | Yes       |

## Reporting a Vulnerability

If you discover a security or data-safety vulnerability (for example, unintended file deletion, path collision leading to false duplicate matching, URI permission leak, or insecure intent handling):

1. **Please do not disclose destructive exploits publicly** before maintainers can inspect and patch the issue.
2. Open a private security advisory on GitHub via the repository's **Security → Advisories → Report a vulnerability** page (`https://github.com/ScriptCodeRoblox/DroidStorage/security/advisories`), or contact the repository owner `@ScriptCodeRoblox` on GitHub if private advisories are unavailable.
3. Include:
   - Affected DroidStorage version and Android API level.
   - Minimal reproduction steps (without attaching sensitive personal files).
   - Impact assessment (data integrity, privacy, or intent security).

We aim to acknowledge reports within **72 hours** and publish fixes with release notes and updated build checksums once verified.
