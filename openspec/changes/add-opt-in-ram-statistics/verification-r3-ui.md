# R3 UI bug fix
R2 (a50caf45d8eca8b3c03c4ed9901881452bedb3c2) was installed and restarted by the owner on OP13 Android 17.
An explicit 75 s RAM session admitted 451 callbacks; all three summary screens displayed real event observations (13 wakelock, 3 alarm, 9 service positions).
Both observed NWL threads retained zero write_bytes; system_server increased 44 KiB, UI process 244 KiB, sda 7.49 MiB. These counters do not prove zero storage activity by the entire application.
At 30.13 h of the same uptime, both NWL threads still had zero write_bytes; aggregate sda–sdf logical writes were 36.97 GB.
The UI incorrectly derived hook failure from absent event rows and the toolbar refresh handler was a discarded lambda. R3 separates registered method evidence from RAM session event evidence, refreshes both explicitly, and labels combined snapshot/rule rows correctly. No new hook callbacks, write paths or periodic polling.
R3 device validation pending. Verify enabled and disabled states, initial empty snapshot, post-stop events, partial installation, toolbar refresh, and runtime mismatch after APK update. Do not install or restart without owner agreement.
