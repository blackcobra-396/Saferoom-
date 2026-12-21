# Security standard — Reda's applications

Applied to SafeRoom and to be applied to every other application:

- Release builds are shrunk, optimized and obfuscated with R8
  (unreadable names, dead code removed, no debug logging).
- No API key, password, token or secret in the code or the repository.
  Signing keys are never committed (see .gitignore).
- Encrypted traffic only: cleartext HTTP is disabled
  (usesCleartextTraffic=false + network security config). SafeRoom
  sends no data off the phone; the scan only probes the local Wi-Fi
  the user is connected to.
- Non-debuggable release, basic integrity / anti-tamper check at
  startup (refuses debuggable or debugger-attached builds), APK
  signature verification at build time (apksigner verify).
- No backup / no cloud or device-transfer extraction of app data.
  Only non-sensitive preference (language) is stored, in private mode.
- Minimal permissions: only what the features need.
- Proprietary licence: all rights reserved, no open-source licence.

## Honest limits
No protection is absolute. Obfuscation slows down copying and reverse
engineering, it does not make it impossible. A public GitHub repository
shows the source code to everyone, including other AI agents: for real
protection against copying, the repository should be private. The
published APK can always be decompiled to some extent by a determined
person; Play Store distribution adds Play Integrity and app signing
protections later.
