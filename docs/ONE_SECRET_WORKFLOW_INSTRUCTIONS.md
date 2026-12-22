# Tech Career Studio one-secret workflow — parent/browser instructions

Prepared 2026-12-22. Local files ready; generic subagent cannot use live
browser, parent must do GitHub + Play steps via browser task. GitHub
connector cannot create repos / write `.github/workflows/*` (403 workflows
permission, verified on the earlier apps) — use GitHub web UI.

## State verified 2026-12-22

- Source snapshot: polled `~/workspace/tech-career-studio-app/` every 60 s;
  no file changed for 4 minutes (newest source mtime index.html
  2026-12-22 19:12:05 IST, sw.js 19:12:12 IST; stable confirmed 19:16:25 IST).
  Source index.html 237,746 bytes, md5 cc4f2cefabcbbc96457bef97dafa7011.
- `python3 build_assets.py && python3 sync_www.py` synced `www/`.
  Packaged `www/index.html` = 238,163 bytes, md5 7da2b3c1c2721e0805a4996c81bbe2a7.
  Only differences vs source: injected Privacy link + service-worker
  unregister guard (verified byte-identical after stripping both).
  Includes 24 courses, 10 recorded courses, email+password login/sign-up,
  FamPay UPI 9047070597@fam with email+UTR verification, certificate grant flow.
- `privacy.html` placed at `~/workspace/tech-career-studio-app/privacy.html`
  (md5 f3082cad7bdeeea107b042404542eebe, same in `www/` and repo root) for
  parent deploy — **not deployed/pushed by this agent**.
- Tests: `node tests/audit.mjs` **83 pass / 0 fail** on packaged www, and again
  83/0 in a text-only simulation (64 text files, PNG/JPG materialized from
  `android/assets-src/*.b64`, all md5s match). Source `test.mjs`: 97 pass /
  **1 fail** — stale expectation `Course innum unlock aagala` no longer in
  index.html after the payment edit (test file untouched; source owner to fix).
- Workflow YAML parses; only secret referenced: `ANDROID_KEYSTORE_PASSWORD`.
  OpenSSL encrypt/decrypt round-trip simulated: identical.
  keytool not run locally; keytool commands identical to the proven earlier runs
  (alias changed only).
- Store assets PIL-generated (no rsvg): crown icon approximating icon.svg,
  burgundy/gold feature graphic, 4 labelled preview-mockup screenshots.
  Launcher mipmaps + splash regenerated royal burgundy #3d1226.
- Secret scan clean; no keystore/jks/AAB in repo folder. Permissions trimmed to
  INTERNET + RECORD_AUDIO only (no camera/location in this app).
- 107 files total, 64 text files; binaries (PNG, JPG, gradle-wrapper.jar) need
  not be pushed — workflow regenerates/materializes them from base64 sources.

## Workflow behaviour

- Only secret: `ANDROID_KEYSTORE_PASSWORD`. Alias fixed: `tcsapp-upload`.
  Key password = same secret. Rishi must choose a **NEW** password (different
  from the other apps'), 16+ chars letters+numbers+symbols, save it himself,
  **never change/delete after first successful run**. Never share it in chat.
- First run from `main` (workflow_dispatch): audit + cap sync, generates
  RSA-4096 keystore (validity 10000, dname CN=Rishi Jaishankar Jayapriya,
  O=Tech Career Studio, L=Salem, ST=Tamil Nadu, C=IN), encrypts
  AES-256-CBC+PBKDF2 200k, commits ONLY
  `android/keystore/tcsapp-upload.keystore.enc` "[skip ci]", builds AAB.
- Later runs decrypt `.enc`, verify alias, same key. Tag run before `.enc`
  exists fails with clear instruction. Secret missing/<12 chars fails fast.
- Artifact `tcs-app-release-aab` (30 days). Tag `v*` also attaches AAB to
  GitHub Release (public download for parent to grant to Play upload task).
- versionCode 1 / versionName 1.0.0, SDK 36/min 24, Capacitor 8.7.1,
  package com.rishijaishankarjayapriya.techcareerstudio.

## Exact next browser steps (parent)

1. **Deploy privacy first:** publish `~/workspace/tech-career-studio-app/privacy.html`
   with the live site and verify
   https://rishijaishankarjayapriya.github.io/tech-career-studio-app/privacy.html
   returns 200. Do not submit to Play before this.
2. GitHub web UI (signed in rishijaishankarjayapriya): create PUBLIC repo
   `tech-career-studio-app` (suggested name). ⚠️ Check first whether that name
   is already the live Pages repo for the site above — if so, do **not**
   overwrite it; use a fresh name (e.g. `tech-career-studio-android`) for the
   Play project. Create empty (no README/gitignore/license init), then
   upload/push the 64 text files from `~/workspace/tcs-app-play/`
   (exclude `*.png`, `*.jpg`, `gradle-wrapper.jar`, node_modules).
   `www/index.html` is 238 KB text and base64 asset files are up to ~132 KB —
   if web upload rejects a file for size, use a git-push route instead of
   splitting files.
   `.github/workflows/android-release.yml` must be created via web UI
   (Add file → Create new file → path `.github/workflows/android-release.yml`,
   paste local file byte-for-byte, commit to main).
3. Repo → Settings → Secrets and variables → Actions → New repository secret:
   Name `ANDROID_KEYSTORE_PASSWORD`; **Rishi personally enters a NEW strong
   value via takeover (never in chat)**. Show him the page, prefill name only.
   Remind: save pannu, change/delete pannadha.
4. Actions → "Android release AAB (Tech Career Studio)" → Run workflow →
   branch main. Wait; verify: audit 83-pass step green, encrypted-keystore
   commit appears, artifact `tcs-app-release-aab` exists. On failure read
   logs, fix root cause, rerun — do not change the secret.
5. Tag release for downloadable AAB: create tag `v1.0.0` on main (Releases →
   Draft new release → tag v1.0.0 → publish); workflow attaches
   app-release.aab. Parent downloads, sha256-verifies, grants file to Play
   browser task (artifact zip alone is not grantable).
6. Play Console (rishuapp.official@gmail.com, developer 8756344299992417375):
   **Create app** — name `Tech Career Studio`, default language English (India),
   App, Free; package `com.rishijaishankarjayapriya.techcareerstudio` is set by
   the first AAB upload (permanent — confirm before uploading).
   Complete setup from `docs/PLAY_CONSOLE_ANSWERS.md` +
   `docs/PLAY_STORE_LISTING.md` (read originals first). **Before submitting,
   decide the Play Billing risk** (recorded courses sold via UPI in-app) and
   confirm the 18+ target-audience declaration with Rishi — both flagged in
   PLAY_CONSOLE_ANSWERS.md. Store listing with store-assets
   icon/feature/4 screenshots (label AI-created/edited; screenshots are
   preview mockups — replace with real captures before production),
   category Education, contact rishuapp.official@gmail.com, privacy URL above.
   Closed testing track (Alpha), upload AAB, add tester list (reuse/extend the
   existing tester emails; need 12 opted in × 14 continuous days), send for
   review. No production until the tester clock completes.
7. Tell Rishi clearly only when AAB actually uploaded + review status;
   remind: secret save pannu, change/delete pannadha.
