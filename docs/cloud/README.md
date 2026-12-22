# Cloud database (Firebase Realtime Database)

## What it does

The app still saves everything in Room on the phone. `cloud/CloudSync` then copies changes to
Firebase and brings changes from other phones back into Room. The screens did not change.

```
Student phone: Room  <-->  CloudSync  <-->  Firebase  <-->  CloudSync  <-->  Room :Admin phone
```

* A change is sent about one second after it is saved.
* Changes from other phones arrive within about 10 seconds, while the app is open.
* With no internet, the app keeps working and sends the changes later.
* Without `cloud.properties` the cloud is off and the app works on one phone only, as before.

| Shared | Stays on the phone |
|---|---|
| Reports, AI triage results, report history, alerts | The users table (email, name, matric number) |
| | Photos: another phone will not show them |
| | The sample reports and alerts from `DemoData` |

## Set it up

### A. Create the Firebase project (one person, once)

1. Open https://console.firebase.google.com and create a project. Google Analytics is not needed.
2. Open **Realtime Database**, choose **Create Database**, location **Singapore**, **locked mode**.
   (Not "Firestore". That is a different product.)
3. In the **Rules** tab, delete everything, paste `docs/cloud/database.rules.json`, and **Publish**.
4. Open **Authentication**, then **Sign-in method**, and enable **Anonymous** (for cloud DB sync). To enable cloud-backed user registration and Google Sign-In, also enable **Email/Password** and **Google**.
5. For Google Sign-In on Android, run `.\gradlew.bat :app:signingReport` to get your debug keystore **SHA-1**, then add it under **Project settings → Your apps → Android app** (`com.example.budibytes`). Copy the **Web client ID** from the Google provider settings into `googleWebClientId` (in `cloud.properties`) or `GOOGLE_WEB_CLIENT_ID` (in `local.properties`).
6. Open **Project settings**, **Your apps**, choose the web icon `</>`, and register any name. Copy
   `apiKey` and `databaseURL` from the code it shows. Ignore the rest.

### B. Add the settings (every developer)

```
mkdir -p app/src/main/assets
cp docs/cloud/cloud.properties.example app/src/main/assets/cloud.properties
```

Open `app/src/main/assets/cloud.properties`, replace the values, and run the app. Send
`cloud.properties` and `team-debug.keystore` (placed in the repository root) to teammates privately:
when `team-debug.keystore` is present, Gradle signs debug builds with that shared certificate so
Google Sign-In works on every teammate's PC without adding individual laptop SHA-1s in Firebase
Console. Both files are git-ignored, so **the APK built by GitHub Actions falls back to the standard
debug keystore and has the cloud switched off**. Build the APK in Android Studio to get one with the
cloud on.

### C. Check that it works

1. Phone 1: sign in as `student@um.edu.my` and submit a report.
2. Firebase console, Realtime Database, Data tab: the report is under `rainguard/reports`.
3. Phone 2: sign in as admin. The report appears within about 10 seconds. Verify it.
4. Phone 1: the status changes to Verified.

If nothing happens, open Logcat in Android Studio and search for `RainGuardCloud`.

| Message | Meaning |
|---|---|
| `Cloud is off` | `cloud.properties` is missing or still has the example values |
| `Cloud sign-in answered 400` | Anonymous sign-in is not enabled, or the API key is wrong |
| `Cloud database answered 401` | The rules were not published |
| `Cloud database answered 404` | The database URL is wrong |

## When two phones change the same report

Each field is compared with its value at the last sync, and only changed fields are sent. If both
phones changed the same field of a report, the later change wins. "Still There" and "Cleared" votes
are added together.

## Limits to state in the report

* Without `cloud.properties` (or when offline / when Email/Password is disabled in Firebase Console),
  user registration and login automatically fall back to a local salted PBKDF2-HMAC-SHA256 account
  store on the device. Database sync rules still use anonymous auth and cannot yet verify admin
  claims server-side.
* Google Sign-In requires each developer's debug keystore SHA-1 to be registered in Firebase Console;
  otherwise Play Services returns `DEVELOPER_ERROR` (code `10`) and the app directs users to email &
  password sign-in.
* Anyone with the app and its settings can read all shared reports, including the reporter's
  internal id and the description. Use test data only, not real students' reports.
* Photos are not uploaded.
* Alerts reach other phones only while the app is open. There is no push service.
* It has not been tested with 100 users.
