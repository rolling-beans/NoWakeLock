## 1. Design and review
- [x] 1.1 Review and approve proposal.
- [x] 1.2 Trace all event/storage paths and UI joins.
## 2. Implementation
- [x] 2.1 Implement bounded volatile runtime capture and generation fence.
- [x] 2.2 Implement authenticated provider controls and confirmed UI state.
- [x] 2.3 Implement volatile UI mirror, durable rules unaffected.
- [x] 2.4 Audit all boot/reset/export/backup paths; no persistent fallback for statistics.
- [x] 2.5 Update branch version/changelog and tests.
## 3. Validation
- [x] 3.1 Standalone Java policy tests + static source guards (PASS); full Gradle/Android tests pending.
- [x] 3.2 First candidate compiled and assembled in CI run 52535712232; boundary/UI fixes require rebuild.
- [x] 3.3 First candidate artifact SHA verified in CI; final rebuilt artifact verification pending (no phone install).
