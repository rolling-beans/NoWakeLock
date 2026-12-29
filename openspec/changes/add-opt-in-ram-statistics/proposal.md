# Change: Opt-in volatile statistics (RAM R2)

## Why
The statistics path writes to a persistent Room database even when no statistics have been requested by the user. Background storage wear is disproportionate to the rules-only use case.

## What Changes
- Default statistics capture OFF on runtime initialization, on both supported backends.
- Explicit start/stop in module status UI; acknowledged runtime state. No periodic polling.
- Record only into bounded in-memory storage; preserve stopped session until a new session or process restart.
- Migrate the UI's statistics mirror to bounded volatile storage as well; existing durable rules remain authoritative.
- Do not silently fall back to persistent statistics. Do not delete pre-existing databases.
- Test/debug APK from an isolated fork CI run, no release, device installation, or framework changes.

## Impact
- statistics-recording, module-health, UI repositories, XpRecord/XProvider, Room database lifecycle.
- API102 and legacy rule decisions remain independent of recording.
- Existing upstream change update-runtime-config-and-statistics is the baseline; preserve its queue and clear-generation guarantees.
