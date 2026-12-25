# Play Console declarations — MomoStack 1.3.1

Answers to fill into the Play Console, with the reason for each. Nothing here has been submitted.
Version this describes: 1.3.1, versionCode 33, minSdk 26, targetSdk 36.

## 1. Data safety

**Does your app collect or share any of the required user data types?** No.

Every answer below follows from that one, but Play asks the section questions separately, so here they are.

| Question | Answer | Why |
| --- | --- | --- |
| Data collected | None | Links, notes, screenshots, OCR text and settings are written to a Room/SQLite database in the app's private storage. There is no account, no server and no sync. |
| Data shared with third parties | None | The app fetches a page's title and preview image from the page's own site, so that site sees a normal HTTPS request. That is the app talking to the site the user saved, not the developer collecting or sharing data. |
| Is data encrypted in transit? | Yes, not applicable to collection | All enrichment requests use HTTPS. One legacy extractor path is written as `http://www.facebook.com` / `http://www.instagram.com` and is immediately redirected to HTTPS by the site; worth tightening to `https://` in a later build. |
| Can users request data deletion? | Yes | Uninstalling removes everything. Export produces a local file the user owns. There is no server-side copy to delete. |
| Data collected by third-party SDKs | None | No Firebase, no Crashlytics, no analytics, no ads SDK, no attribution SDK. Verified against `app/build.gradle.kts` and `gradle/libs.versions.toml`. ML Kit text recognition is the bundled on-device model, which does not transmit images. |

**Committed to a Data safety policy URL:** https://bilal140202.github.io/momostack/privacy/

**One thing to state honestly in the listing:** the app makes network requests to fetch link metadata, and it loads preview images from the saved site's CDN (YouTube, Instagram, GitHub, Hugging Face, X via fxtwitter). The privacy policy already says this; keep it that way.

## 2. Content rating (IARC questionnaire)

| Section | Answer |
| --- | --- |
| Category | Utility, Productivity, or Communication (not a game) |
| Violence, blood, sexual content, nudity, profanity, drugs, alcohol, tobacco, gambling | No to all |
| User-generated content: can users share or publish content to others? | No. Users save links and notes privately on their own device; nothing is published or shared through the app. |
| Does the app allow users to interact or communicate with other users? | No |
| Does the app share the user's current location? | No |
| Does the app allow purchases? | No |
| Contains ads? | No |
| Is the app designed for children? | No. The target audience is general, 13+ or 18+ depending on the store question; it is not in the Designed for Families programme. |

Expected outcome: Everyone / PEGI 3 / IARC 3+.

## 3. Permissions declaration

The APK requests these:

| Permission | Why | Play policy note |
| --- | --- | --- |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Fetch link titles and preview images, render offline PDFs | Normal |
| `POST_NOTIFICATIONS` | Progress notification while the screenshot watcher runs, and a banner if it is not granted | Normal on Android 13+ |
| `READ_MEDIA_IMAGES` (plus `READ_EXTERNAL_STORAGE` on API 32 and below) | Read the Screenshots folder through MediaStore, only after the user turns on automatic screenshot capture | **Sensitive.** See below. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC` | Keep the screenshot watcher alive while it scans | Normal, but the service type must match the declared use |
| `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED` | WorkManager scheduling for background enrichment | Normal |

### The photo and video permissions declaration

Play allows `READ_MEDIA_IMAGES` only where broad access to photos is core to the app. MomoStack asks for it for one feature: an opt-in watcher that notices new screenshots in the Screenshots folder, runs on-device OCR over them, and makes their text searchable. The app is a gallery and scanner of the user's own screenshots, which is the case Play's policy names.

Justification text to submit with the declaration:

> MomoStack is a local screenshot and link vault. Its core function is to make the text inside the user's screenshots searchable on the device. When the user turns on automatic capture, the app reads images from the device's Screenshots folder through MediaStore, runs on-device text recognition, and stores the result in the app's private database. No image or text leaves the device, and there is no server. Access is requested at runtime only after the user opts in, and the feature is off by default.

**Risk to know about:** this is the same permission Play pushed back on in 1.1.2, which is why the watcher was removed then and restored in 1.3.0. If the declaration is rejected, the fallback that keeps the app compliant is to drop `READ_MEDIA_IMAGES` and keep screenshot intake to the share sheet only, which needs no media permission.

## 4. Other console items

| Item | State |
| --- | --- |
| Privacy policy URL | https://bilal140202.github.io/momostack/privacy/ (live) |
| Target API level | 36, meets the current requirement |
| App access | No login. Tick "all functionality is available without special access". |
| Ads | No ads |
| News app | No |
| COVID-19 apps | No |
| Government app | No |
| Financial features | None |
| Health | None |
| Category | Productivity, or Tools |
| Contact email | The address on the Play developer account |
| Content: app bundle | `momostack-v1.3.1.aab`, signed with the key whose SHA-256 is `f626934a9843828b4106167174672844529a5ee3c7472982ca6038bb6a13103f` |
| App signing | Upload this AAB with Play App Signing, or register the existing key. Do not let Play generate a new key if in-place updates from GitHub installs should ever work. |
