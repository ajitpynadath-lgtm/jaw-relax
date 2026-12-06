# Jaw Relax (Android)

Teeth-grinding reminder app: step-by-step jaw check with pictures, exercises with timers,
daily habits, week chart. Phone notifications every 1–3 hours inside a time window you
choose, plus a 10 PM sleep routine. Tapping a notification opens the guided check.
Works offline. Reminders come back after the phone restarts.

## Get the APK — GitHub (no software needed)

1. Create a new repository on github.com (private is fine).
2. Upload everything in this folder, including the hidden `.github` folder
   (on github.com: "Add file" → "Upload files", drag the whole folder contents).
3. Open the **Actions** tab. The "Build APK" run starts on its own (about 3–5 minutes).
4. When it shows a green tick, open the run and download **JawRelax-apk** under Artifacts.
   Unzip it to get `JawRelax.apk`.

## Or build in Android Studio

Open this folder → let Gradle sync → Build → Build App Bundle(s) / APK(s) → Build APK(s).

## Install on the phone

Open `JawRelax.apk` → allow "Install unknown apps" for your browser/files app if asked →
Install → open the app → **Allow** notifications.

On Samsung, Xiaomi, Oppo, etc., set Settings → Apps → Jaw Relax → Battery → **Unrestricted**,
otherwise the phone may silence reminders while the app is closed.
