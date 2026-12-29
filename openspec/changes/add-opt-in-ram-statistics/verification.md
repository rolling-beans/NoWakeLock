# RAM R2 verification — 2026-12-29

- Built commit: a50caf45d8eca8b3c03c4ed9901881452bedb3c2
- Candidate: NoWakeLock-3.0.11-ram-r2.apk, versionCode 90, hookBuildId ram-r2-a50caf45d8ec
- CI run: https://github.com/rolling-beans/NoWakeLock/actions/runs/52536639315
- Artifact: https://github.com/rolling-beans/NoWakeLock/actions/runs/52536639315/artifacts/18151151863
- APK SHA-256: 1ea6baa7e6c559e3a09029c4e339d7f9b0f181ed4c45202654ad37679280318f
- Debug signer SHA-256: eaaa39886605bd96f4df1a393b2ca3d158f2b66edbe8da13d5c823ff74d18561
- Artifact SHA-256: 4dc8a09fe67834473c3ceaae15ba9c4ac95047cc9345770149045aa219a1854d

PASS: Java 17 host policy regression (concurrent cap, generation fence, stop boundary, storage failure, fresh session), static source guard checks, resource XML parse, git diff --check, Gradle assembleDebug, APK signature verification. Separate host SQLite example: 4096 synthetic events, in-memory database file name empty, temp_store=MEMORY and max_page_count=16384 (4KiB pages), SQLITE_FULL on overflow.

Not tested: full Gradle unit-test suite, strict OpenSpec CLI validation, Android Room runtime PRAGMAs, real hook decisions/UID ownership, device UFS I/O, suspend residency. Same-process API102 RAM capture only. Legacy/separate-provider remain rules-only; debug/exception logging and ordinary app/framework settings writes are not a zero-I/O guarantee. Early stop, overload, and live paging can yield incomplete observations. Hot reload disabled. No device change, install, reboot, official release or signature bypass. Official package data must be preserved; deployment needs separate consent and migration plan.
