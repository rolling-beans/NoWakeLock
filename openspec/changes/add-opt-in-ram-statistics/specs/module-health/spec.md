## ADDED Requirements
### Requirement: Acknowledged capture controls
The application SHALL expose explicit start/stop and current runtime capture status through its module status interface. Only the authenticated module application SHALL modify capture state.
#### Scenario: Runtime unavailable
- **WHEN** capture status cannot be verified or the backend does not support capture control
- **THEN** the UI reports that state and does not claim capture is enabled
#### Scenario: Successful command
- **WHEN** an authorized user command is acknowledged by the runtime
- **THEN** the UI displays the returned capture state without polling in the background
