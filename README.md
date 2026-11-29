<div align="center">
<img width="1200" height="475" alt="GHBanner" src="https://ai.google.dev/static/site-assets/images/share-ais-513315318.png" />
</div>

# Run and deploy your AI Studio app

This contains everything you need to run your app locally.

View your app in AI Studio: https://ai.studio/apps/46ae12f1-5ef9-417f-a724-470b127c91a8

## Run Locally

**Prerequisites:**  [Android Studio](https://developer.android.com/studio)


1. Open Android Studio
2. Select **Open** and choose the directory containing this project
3. Allow Android Studio to fix any incompatibilities as it imports the project.
4. Create a file named `.env` in the project directory and set `GEMINI_API_KEY` in that file to your Gemini API key (see `.env.example` for an example)
5. Remove this line from the app's `build.gradle.kts` file: `signingConfig = signingConfigs.getByName("debugConfig")`
6. Run the app on an emulator or physical device
7. If you have already published your app in AI Studio, please [request upload key reset](https://support.google.com/googleplay/android-developer/answer/9842756#zippy=%2Crequest-an-upload-key-reset) in Google Play Console.

---

## Care Monitor: development notes

### Firebase setup
1. Put `app/google-services.json` in place (not committed), or set `FIREBASE_API_KEY`, `FIREBASE_PROJECT_ID`, `FIREBASE_APP_ID` in `.env`.
2. Authentication: enable **Email/Password**, **Google** and **Anonymous**.
3. Deploy rules, indexes, storage rules and functions (Blaze plan for functions):
   ```bash
   firebase deploy --only firestore:rules,firestore:indexes,storage
   (cd functions && npm ci) && firebase deploy --only functions
   gsutil lifecycle set storage-lifecycle.json gs://<your-bucket>
   ```
4. App Check: register the app with Play Integrity, add debug tokens for test devices, then enforce.
5. Google sign-in: debug APKs (local and CI) are signed with the committed `debug.keystore`,
   so their fingerprint never changes. Add it in Firebase > Project settings > Your apps >
   `com.ahmadcare` > Add fingerprint, then download `google-services.json` again:
   ```
   SHA1:   BB:4A:87:EB:BD:BD:04:C9:01:CD:98:1C:3D:4E:05:92:A2:B0:5E:A1
   SHA256: C0:98:F4:1F:EB:AF:A6:C5:B2:BD:32:3A:86:37:80:6A:59:EB:A6:A7:2E:39:4C:C9:BB:0A:95:FA:A9:A0:47:B3
   ```
   Every CI run also prints the fingerprint in its summary. The debug key is public on purpose;
   Play releases use a separate upload key. Restrict the Android API key to `com.ahmadcare`
   and these fingerprints.
6. Enable Firebase AI Logic (Gemini) for the daily summary.

### Tests
- Unit tests: `./gradlew testDebugUnitTest`
- Security rules (Firestore emulator):
  `firebase emulators:exec --only firestore --project demo-care "npm --prefix firestore-tests test"`
- Cloud Functions build: `cd functions && npm ci && npm run build`

All of these run in GitHub Actions on every pull request.
