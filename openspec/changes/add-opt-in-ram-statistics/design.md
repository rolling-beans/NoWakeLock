## Context
Base: 0cdd0e3b7280e1ea8e3fbd88b020943f5e041d42 (3.0.11).
R1 proved only host-level policy and SQL behavior; full application build and UI control were outstanding.

## Decisions
- Separate runtime capture from rule activation. Do not persist the capture enable flag.
- Use the existing provider transport; validate user-0 caller UID for mutating capture commands and reject unsupported runtime/backend combinations. UI confirms returned state rather than optimistic success.
- Reuse the bounded background event worker and generation fence. Start is a fresh generation; stop rejects new admissions and invalidates queued work. Do not wait, allocate, perform database I/O or call a provider in decisions when capture is off.
- In-memory Room for the system statistics store and a separately bounded UI statistics mirror. Keep durable AppDatabase for rules and settings; do not write event aggregates/history to it, including charging/boot reset paths. Synchronize rule views without copying historical statistics.
- Bound queue and session, SQL page count, per-response serialization size, and app-side mirror. On exhaustion or transaction failure stop capture, expose reason, retain whatever valid snapshot is available. No persistent fallback.
- No new periodic timer, service or wake lock. UI state refresh on entry/user action.
- Fresh sessions intentionally discard the old volatile snapshot. Old on-disk files untouched and not queried for live statistics.
- Build in isolated CI with read-only repository permission. Debug APK signature may differ from official; no install or release.

## Validation
Host tests: off-state admissions, repeated toggles, generation races, unsupported caller/backend, overflow, clear, UI statistics mirror path, rule behavior unchanged, stale snapshot behavior, bounded serialized transport.
Android build: compile Kotlin, run relevant unit tests and assemble debug APK. Device tests are a separate future authorization.
