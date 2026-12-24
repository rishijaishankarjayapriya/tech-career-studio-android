// Tech Career Studio full static audit — zero deps. Run: node tests/audit.mjs
import {readFileSync, existsSync, statSync, readdirSync} from 'node:fs';
import {dirname, join} from 'node:path';
import {fileURLToPath} from 'node:url';
const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const html = readFileSync(join(root, 'www/index.html'), 'utf8');
let pass = 0, fail = 0;
const lines = [];
const check = (name, ok, note = '') => { ok ? pass++ : fail++; lines.push(`${ok ? 'PASS' : 'FAIL'}  ${name}${note ? ' — ' + note : ''}`); };
const has = (a,b) => (b===undefined?html:a).toLowerCase().includes((b??a).toLowerCase());

// JS syntax of every inline script
const scripts = [...html.matchAll(/<script(?![^>]*src)[^>]*>([\s\S]*?)<\/script>/g)].map(m => m[1]);
scripts.forEach((s, i) => { try { new Function(s); check(`script ${i + 1} syntax`, true); } catch (e) { check(`script ${i + 1} syntax`, false, e.message); } });

// structure
check('title present', /<title>[^<]+<\/title>/.test(html));
check('viewport present', /name="viewport"/.test(html));
check('lang attribute', /lang="en"/.test(html));
const ids = [...html.matchAll(/ id="([^"]+)"/g)].map(m => m[1]);
check('no duplicate ids', new Set(ids).size === ids.length, `${ids.length} ids`);
check('aria labels present', (html.match(/aria-label/g) || []).length >= 4, `${(html.match(/aria-label/g) || []).length}`);
check('localStorage persistence', /localStorage/.test(html));
check('privacy link in app', /privacy\.html/.test(html));
check('privacy page exists', existsSync(join(root, 'www/privacy.html')));
check('SW unregister guard (native shell)', /getRegistrations/.test(html));
check('sw.js not packaged', !existsSync(join(root, 'www/sw.js')));

// institute features
const courses = (html.match(/\["(?:Python|Java|C |C\+\+|JavaScript|React|Node|Full|Web|Android|Flutter|Data|Machine|Deep|Generative|Prompt|Statistics|SQL|Power|Advanced|UI|DSA|Aptitude|Git)/g) || []).length;
check('24 courses', courses === 24, `${courses} found`);
check('10 recorded courses', (html.match(/demand:/g) || []).length === 10, `${(html.match(/demand:/g) || []).length} found`);
for (const m of ['Online Recorded Courses', 'Mark today attendance', 'Assignments', 'Student ID card',
                 'Admission / Enquiry', 'Our team', 'Virelion AI', 'Verify certificate', 'Request certificate',
                 'Internships', 'Jobs & placement', 'Fees are discussed personally', 'no fake job guarantee'])
  check(`feature: ${m}`, has(m));
check('team names', ['Mahitaa R', 'Pavish Kumar S', 'Ishwarya R', 'Monisha R', 'Gobika K'].every(n => html.includes(n)));
check('CEO name', html.includes('Rishi Jaishankar Jayapriya'));

// login / signup (email + password + phone)
check('login present', has('login'));
check('signup present', has('signup') || has('sign up') || has('create account'));

// payment: FamPay UPI + email/UTR verification, no instant unlock
check('FamPay UPI id', html.includes('9047070597@fam'));
check('UTR verification flow', has('UTR') && html.includes('submitCoursePayment'));
check('payment pending state', has('Pending Verification'));
check('buy does not instant-unlock', !html.includes('function buyCourse(id){S.owned[id]=true'));
check('no razorpay', !/razorpay/i.test(html));
check('no fake payment-success claim', !/payment successful|money received/i.test(html));

// certificate rules
check('certificate download guarded by grant', html.includes('if(!certGranted())return toast'));
check('certificate admin grant flow', html.includes('grantCert') && html.includes('requestCert'));
check('recorded-course certificate path', html.includes('certForCourse'));

check('azfix7 build', html.includes('azfix7'));
check('Virelion branding', html.includes('Virelion Technologies') && !html.includes('Tech Career Studio'));
check('student Google login', has('Continue with Google'));
check('version 1.2.6 code 10', readFileSync(join(root,'android/app/build.gradle'),'utf8').includes('versionCode 10') && readFileSync(join(root,'android/app/build.gradle'),'utf8').includes('versionName "1.2.6"'));
// Google login chain: button -> clear+unfiltered -> AuthorizationClient -> button retry.
// [16] reauth arrives typed USER_CANCELED, so reauth/NoCredential must be checked before cancel.
const plugin = readFileSync(join(root,'android/app/src/main/java/com/rishijaishankarjayapriya/techcareerstudio/GoogleAuthPlugin.java'),'utf8');
check('login stage A/D button flow', (plugin.match(/GetSignInWithGoogleOption/g)||[]).length >= 2 && plugin.includes('attemptButton(attempt, "D", null)'));
check('login stage B clear + unfiltered picker', plugin.includes('clearCredentialStateAsync') && plugin.includes('setFilterByAuthorizedAccounts(false)'));
check('login stage C AuthorizationClient fallback', plugin.includes('Identity.getAuthorizationClient') && plugin.includes('hasResolution()') && plugin.includes('handleOnActivityResult'));
check('login [16] not misread as cancel', plugin.includes('if (isReauth(e) || isNoCredential(e)) return false;'));
check('login diagnostic code visible', plugin.includes('screenshot this code') && plugin.includes('diagText()'));
check('login nonce preserved to Google', plugin.includes('.setNonce(attempt.nonceHash)'));
check('login auth token discarded (not sent to JS)', !plugin.includes('getAccessToken') && !plugin.includes('getServerAuthCode'));
check('play-services-auth dep', readFileSync(join(root,'android/app/build.gradle'),'utf8').includes('com.google.android.gms:play-services-auth'));

// www assets
const assetsDir = join(root, 'www/assets');
const jpgs = existsSync(assetsDir) ? readdirSync(assetsDir).filter(f => f.endsWith('.jpg')) : [];
check('www/assets team photos (6 jpg)', jpgs.length === 6, jpgs.join(','));
check('icon.svg packaged', existsSync(join(root, 'www/icon.svg')));

// manifest + icons
const man = JSON.parse(readFileSync(join(root, 'www/manifest.webmanifest'), 'utf8'));
check('manifest name/short_name', !!man.name && !!man.short_name);
check('manifest standalone', man.display === 'standalone');
for (const ic of man.icons) check(`manifest icon ${ic.src}`, existsSync(join(root, 'www', ic.src)));

// android scaffold
const manifest = readFileSync(join(root, 'android/app/src/main/AndroidManifest.xml'), 'utf8');
check('permission INTERNET', manifest.includes('android.permission.INTERNET'));
check('permission RECORD_AUDIO (voice input)', manifest.includes('android.permission.RECORD_AUDIO'));
check('no camera/location/contacts/sms', !/CAMERA|ACCESS_COARSE_LOCATION|ACCESS_FINE_LOCATION|READ_CONTACTS|SEND_SMS/.test(manifest));
check('allowBackup false', /allowBackup="false"/.test(manifest));
check('cleartext off', /usesCleartextTraffic="false"/.test(manifest));
const gradle = readFileSync(join(root, 'android/app/build.gradle'), 'utf8');
check('applicationId', gradle.includes('com.rishijaishankarjayapriya.techcareerstudio'));
check('signing fail-fast', /Release signing not configured/.test(gradle));
check('no billing dep (no fake IAP)', !/billingclient/.test(gradle));
const vars = readFileSync(join(root, 'android/variables.gradle'), 'utf8');
check('targetSdk 36', /targetSdkVersion = 36/.test(vars));
check('minSdk 24', /minSdkVersion = 24/.test(vars));
const cap = JSON.parse(readFileSync(join(root, 'capacitor.config.json'), 'utf8'));
check('capacitor appId/appName', cap.appId === 'com.rishijaishankarjayapriya.techcareerstudio' && cap.appName === 'Virelion Technologies');
const pkg = JSON.parse(readFileSync(join(root, 'package.json'), 'utf8'));
check('capacitor 8.7.1', pkg.dependencies['@capacitor/core'] === '8.7.1' && pkg.devDependencies['@capacitor/cli'] === '8.7.1');
check('MainActivity package', readFileSync(join(root, 'android/app/src/main/java/com/rishijaishankarjayapriya/techcareerstudio/MainActivity.java'), 'utf8')
  .includes('package com.rishijaishankarjayapriya.techcareerstudio;'));
const strings = readFileSync(join(root, 'android/app/src/main/res/values/strings.xml'), 'utf8');
check('strings app_name', strings.includes('>Virelion Technologies<'));

// workflow: one secret, tcsapp alias, burgundy splash, audit wired
const wf = readFileSync(join(root, '.github/workflows/android-release.yml'), 'utf8');
check('workflow alias tcsapp-upload', wf.includes('KEY_ALIAS: tcsapp-upload'));
check('workflow artifact', wf.includes('name: tcs-app-release-aab'));
check('workflow runs audit', wf.includes('node tests/audit.mjs'));
check('workflow splash burgundy', wf.includes('(61, 18, 38, 255)'));
const secretRefs = [...new Set([...wf.matchAll(/secrets\.([A-Z_]+)/g)].map(m => m[1]))];
check('only one secret referenced', secretRefs.length === 1 && secretRefs[0] === 'ANDROID_KEYSTORE_PASSWORD', secretRefs.join(','));
check('no legacy app id in workflow/gradle/cap', !new RegExp('kadai' + 'mate', 'i').test(wf + gradle + JSON.stringify(cap)));

// store assets sizes (PNG IHDR) + base64 mirrors
const pngSize = p => { const b = readFileSync(p); return [b.readUInt32BE(16), b.readUInt32BE(20)]; };
const eq = (p, w, h) => { const [a, b] = pngSize(join(root, p)); return a === w && b === h; };
check('icon 512x512', eq('store-assets/icon-512.png', 512, 512));
check('maskable 512x512', eq('store-assets/icon-maskable-512.png', 512, 512));
check('feature 1024x500', eq('store-assets/feature-graphic-1024x500.png', 1024, 500));
for (let i = 1; i <= 4; i++) check(`screenshot ${i} 1080x1920`, eq(`store-assets/screenshot-${i}-1080x1920.png`, 1080, 1920));
for (const n of ['icon-512.png', 'icon-maskable-512.png', 'feature-graphic-1024x500.png',
                 'screenshot-1-1080x1920.png', 'screenshot-2-1080x1920.png',
                 'screenshot-3-1080x1920.png', 'screenshot-4-1080x1920.png'])
  check(`base64 mirror ${n}`, existsSync(join(root, 'android/assets-src', n + '.b64')));
check('app size sane (<2MB html)', statSync(join(root, 'www/index.html')).size < 2_000_000,
      `${statSync(join(root, 'www/index.html')).size} bytes`);

console.log(lines.join('\n'));
console.log(`\n${pass} pass, ${fail} fail`);
process.exit(fail ? 1 : 0);
