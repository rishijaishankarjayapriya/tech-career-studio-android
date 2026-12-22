# Tech Career Studio — Play Console answers (honest, v1)

App: Tech Career Studio · Package `com.rishijaishankarjayapriya.techcareerstudio`
Developer: rishuapp.official@gmail.com (ID 8756344299992417375) · Category: Education
Privacy URL: https://rishijaishankarjayapriya.github.io/tech-career-studio-app/privacy.html
(verify live 200 before submit)

## ⚠️ Play Billing policy risk — decide BEFORE production (read first)

The app sells **recorded online courses whose lessons are watched inside the app**
(digital content consumed in-app) and currently takes payment **outside Play Billing**:
FamPay UPI (`9047070597@fam`) with email + UTR verification and manual/admin unlock.

Google Play's Payments policy generally requires Play Billing for in-app purchases of
digital goods/services consumed in the app. Exceptions exist (e.g. physical goods,
services consumed outside the app such as offline institute tuition, and — in some
regions including India — alternative/user-choice billing programmes that require
enrolment and compliance). **A recorded course unlocked and watched in-app, paid by
UPI inside the app flow, is exactly the pattern Play reviewers reject apps for.**
Closed testing is still policy-reviewed, so this can block even the first release.

Honest options, in order of safety:
1. **Play Billing** for the 10 recorded courses (proper, but needs billing code,
   products, licence testing and a payments profile — not in v1).
2. **Companion-app model:** app is free for enrolled students; remove the in-app UPI
   purchase flow/CTA for recorded courses, sell courses outside the app (institute
   office/website), admin grants access. Offline-course fees are a real-world service.
3. Check current **alternative billing eligibility for India** and enrol properly
   before using UPI for digital course sales.
Do not hide the payment flow from reviewers, and do not declare "no in-app purchases"
while the UPI course-buy flow is visible in the build — answer what the build does.
Parent/Rishi decision needed; this doc flags it, it does not resolve it.

## Data safety (declare conservatively, matching the build)

- Data collected: **Yes** — the user sends the institute data for verification, even
  though the account itself is stored on-device in v1:
  - **Personal info:** email address, phone number, name (account sign-up with
    email + password + phone; admission enquiry; certificate name). Purpose:
    account management, app functionality. Required for account/payment/certificate
    features; browsing courses works without it.
  - **Financial info:** purchase/payment reference — UPI **UTR / transaction ID** and
    the registered email submitted for FamPay payment verification, plus course
    purchase record. Purpose: app functionality (unlock after verification), fraud
    prevention. **No card/UPI credentials/PIN are collected** — payment happens in
    the user's own UPI app.
  - **App activity / records:** course progress, attendance, assignments, student ID
    and certificate records are stored **on-device only** in v1 (local storage);
    certificate ID/status is kept by the institute for verification.
- Data shared with third parties: **No** (no ads SDK, no analytics SDK, no data sale).
  WhatsApp/email/UPI/Maps open only at user tap, under those services' policies.
- Encryption in transit: email/WhatsApp/UPI submissions travel over those services'
  encrypted channels; the app itself makes no cleartext requests
  (`usesCleartextTraffic=false`).
- Deletion: local data is deleted by clearing app storage/uninstalling. Payment and
  certificate records: user can email rishuapp.official@gmail.com to request
  correction/deletion (subject to accounting/certificate-verification retention).
  ⚠️ Play requires an account-deletion path (in-app + a web URL) for apps with account
  creation — before production, add an in-app "delete my account/data" action and a
  deletion-request web page, or be ready to explain the local-only account model.
- If a real backend/login, cloud sync or Play Billing is added → update Data Safety
  **before** that release.

## Permissions declaration

- INTERNET — open WhatsApp/email/UPI/Maps links, load recorded-course content
- RECORD_AUDIO — voice input for TCS AI/support chat, only on tap, via the device
  speech-recognition service
- No camera, location, contacts, SMS, call log, or background permissions

## Content rating / target audience

- **Target audience: 18+ only (recommended, safest truthful declaration).**
  Justification: paid recorded courses with UPI payment, admission/fees and
  career/placement content are aimed at adult learners (college students, graduates,
  working professionals); the privacy policy states 18+ (younger students only via a
  parent/guardian or the institute office) and "not directed at children under 13".
  Declaring 13+ would pull the app into Families-policy obligations (ad/content/SDK
  rules for minors) that this payment + account build is not designed for.
  ⚠️ If Rishi in fact enrols 13–17-year-olds directly through the app, 18+ would be
  untruthful — then declare the real teen brackets and do the Families compliance
  work instead. Confirm with Rishi before submitting; do not guess.
- Not designed for children · No violence, gambling, or public user-generated content
  → expect an Everyone/3+-style rating; answer the questionnaire truthfully
  (user interaction: support/TCS AI chat; purchases: see Billing risk above).
- Ads: **No** · Government/financial/health claims: none. No job guarantee is claimed.

## App access (reviewer note — paste into Play Console)

> The app is free to download. Course catalogue, team, gallery and free preview
> lessons work without payment. Sign-up is local: create an account with any email,
> password and phone number inside the app (no server account, no verification email
> needed) to see batches, attendance, assignments, student ID and certificate
> request screens. Recorded courses unlock only after the institute verifies a UPI
> payment (email + UTR) — reviewers do not need to pay; free previews show the player.
> Offline certificate download unlocks only after institute admin approval.
> Admin/demo role can be cycled in-app for evaluation. No ads.

## Store settings

- Countries: India first (expand later) · Contains ads: No · COVID/news: No
- Closed testing first: 12 testers opted in × 14 continuous days before production
  (same requirement as the earlier apps). Recruit 15–20 to be safe.
