## Summary
Briefly describe what this pull request changes and why.

## Checklist
- [ ] Code follows existing package structure (`data`, `domain`, `presentation`, `navigation`, `permissions`, `storage`, `scanner`, `util`).
- [ ] Respects Android Scoped Storage (no root, no hidden APIs, no unnecessary permissions, no `INTERNET` permission).
- [ ] Any destructive operation requires explicit user confirmation with clear risk messaging.
- [ ] Unit tests added or updated (`./gradlew testDebugUnitTest`).
- [ ] Android Lint checked (`./gradlew lintDebug`).
- [ ] Debug APK builds cleanly (`./gradlew assembleDebug`).
