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
5. Restrict the Android API key to package `com.ahmadcare` and your signing SHA-1.
6. Enable Firebase AI Logic (Gemini) for the daily summary.

### Tests
- Unit tests: `./gradlew testDebugUnitTest`
- Security rules (Firestore emulator):
  `firebase emulators:exec --only firestore --project demo-care "npm --prefix firestore-tests test"`
- Cloud Functions build: `cd functions && npm ci && npm run build`

All of these run in GitHub Actions on every pull request.
