## ADDED Requirements
### Requirement: Explicit volatile statistics session
Statistics collection SHALL be disabled at runtime initialization and SHALL occur only in bounded volatile storage after an explicit acknowledged user command. Rule enforcement SHALL remain independent.
#### Scenario: Default rules-only operation
- **WHEN** the runtime initializes without a capture command
- **THEN** no statistics events are admitted or written to persistent storage
#### Scenario: Start and stop
- **WHEN** the user starts a session and later stops it
- **THEN** a fresh generation is collected in RAM until stopped
- **AND** the stopped RAM snapshot remains readable until a new session or runtime restart
#### Scenario: Storage exhausted or unsupported
- **WHEN** an in-memory limit or runtime compatibility constraint is encountered
- **THEN** capture fails closed and reports the reason without persistent fallback
#### Scenario: UI statistics synchronization
- **WHEN** the UI reads the session or performs a statistics reset
- **THEN** live statistics and its mirror remain volatile and rules remain persistent
