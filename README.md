# Tech Career Studio app — Play Store preparation (zero cost)

Everything prepared locally, mirroring the proven one-secret pattern of the earlier apps.
**Nothing uploaded to Play yet** — parent does GitHub + Play web steps
(see `docs/ONE_SECRET_WORKFLOW_INSTRUCTIONS.md`).

| Piece | Where | Status |
|---|---|---|
| Web app packaged copy (+privacy link, SW native guard) | `www/` | ✅ synced from `~/workspace/tech-career-studio-app/` |
| Privacy policy page | `www/privacy.html`, `privacy.html` | ✅ parent deploys to live URL, verify 200 |
| Capacitor Android project (8.7.1, SDK 36, min 24, v1.0.0) | `android/` | ✅ scaffold, royal burgundy splash/launcher |
| Signing fail-fast + CI AAB workflow | `android/app/build.gradle`, `.github/workflows/` | ✅ one secret, Rishi adds `ANDROID_KEYSTORE_PASSWORD` himself |
| Store assets icon/feature/screenshots | `store-assets/` | ✅ previews, real captures before production |
| Listing copy | `docs/PLAY_STORE_LISTING.md` | ✅ |
| Console answers / Data Safety / Billing risk | `docs/PLAY_CONSOLE_ANSWERS.md` | ✅ read the Billing warning first |
| Static audit | `tests/audit.mjs` | ✅ wired into workflow |

Rebuild after source changes:
`python3 build_assets.py && python3 sync_www.py && node tests/audit.mjs`
(`build_assets.py` only when icon/store graphics change.)

Package: `com.rishijaishankarjayapriya.techcareerstudio` · App: Tech Career Studio ·
Free download, no ads. Recorded-course UPI payment = Play Billing policy risk —
see `docs/PLAY_CONSOLE_ANSWERS.md` before production.
