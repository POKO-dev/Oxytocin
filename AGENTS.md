# Agent instructions — Oxytocin

Start here:
1. Read `docs/CODEX_HANDOFF_3.1.1.md` (ground rules plus the 3 remaining workstreams) and `CHANGELOG.md`.
2. Do the workstreams in order: Lyrics, then Settings, then Setup. Compile and run unit tests after each one.
3. Line numbers in the handoff are approximate. Search by function or file name.
4. Keep the resting UI and existing animations unchanged. Real HDR and Enhanced Textures must be respected everywhere.
5. Do not tag or release. The user tests APKs first. Use the side-by-side test package recipe from the handoff, and restore `build.gradle.kts` and `strings.xml` afterwards.
6. Do not commit APKs or build outputs.

## Git workflow (important)
- Do all three workstreams (Lyrics, Settings, Setup) in one go, in that order.
- Work locally only. Do NOT commit or push while implementing.
- After each workstream, run only the compile check and unit tests. Do NOT build an APK per workstream.
- Build ONE side-by-side test APK at the very end, after all three are done and compiling. Then stop and wait for the user to test on the device.
- Only after the user says it passed: commit with a clear message, update `CHANGELOG.md`, and push to `main`.
- Never tag, and never commit APKs or build output.
