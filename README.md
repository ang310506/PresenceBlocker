# Presence Blocker

Personal app limiter. No sign-in, no internet permission, everything stays on the phone.

## Get the APK (no Android Studio needed)
1. Create a free GitHub account, make a new private repo, upload this whole folder (keep the `.github` folder).
2. Open the repo's **Actions** tab, run **Build APK** (it also runs on every push).
3. When it finishes, download the **PresenceBlocker-apk** artifact, unzip it, and install `app-debug.apk`.

Or open the folder in Android Studio and press Run.

## First-time setup on the phone
1. Install the APK (allow "install unknown apps" for your browser/file manager).
2. Open Presence Blocker, tap **Grant usage access**, enable it for the app.
3. Tap **Enable blocking service** and turn it on under Accessibility.
   On Android 13+ if the switch is greyed out: Settings > Apps > Presence Blocker > ⋮ > **Allow restricted settings**, then retry.
4. Tap any app in the list and set a daily limit in minutes.

## How it works
- Usage Access gives today's foreground time per app (live, including the app you're in now).
- The accessibility service only learns which app is on screen. It reads no content.
- Past the limit, a full-screen cover appears over that app. Limits reset at midnight.
