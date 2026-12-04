<p align="center">
  <img src="docs/img/icon.png" width="96" alt="Bloo icon">
</p>

<h1 align="center">Bloo</h1>

<p align="center">
  An unofficial app for Hyundai, Genesis and Kia cars, for Android phones, tablets and Wear OS watches.<br>
  Open source. No server of ours in between: the app talks to your car brand's own service directly.
</p>

<p align="center">
  <a href="https://serverreset.github.io/Bloo/">Website</a> ·
  <a href="https://serverreset.github.io/Bloo/privacy.html">Privacy policy</a> ·
  <a href="https://github.com/ServerReset/Bloo/releases/latest">Latest release</a> ·
  <a href="https://play.google.com/store/apps/details?id=com.bloo.bluelink">Google Play</a>
</p>

---

## Get it

There are two versions. They are the same app, but you can't switch between them without uninstalling, so pick one.

| | Google Play | GitHub |
|---|---|---|
| **Needs** | A Google account and the Play Store | Nothing from Google |
| **Updates** | Through the Play Store, less often | A new build with almost every change, installed from the app |
| **Stability** | Fewer builds, each tested for longer | The newest code: features arrive sooner, but some get changed or taken out again, and a build can have bugs, slowdowns or crashes |
| **Good for** | Most people | People who want the latest and don't mind the odd broken build |

### Google Play

Play is in closed testing for now:

1. Join the testers group with the Google account on your phone: [groups.google.com/g/bloo-testing](https://groups.google.com/g/bloo-testing).
2. Open the [Play listing](https://play.google.com/store/apps/details?id=com.bloo.bluelink), tap **Become a tester**, then **Install**.

### GitHub

Download [Bloo.apk](https://github.com/ServerReset/Bloo/releases/latest/download/Bloo.apk) from the latest release and install it ([steps below](#installing-the-apk)). For a watch, there's also [Bloo-watch.apk](https://github.com/ServerReset/Bloo/releases/latest/download/Bloo-watch.apk).

The GitHub version doesn't need a Google account, the Play Store or a Google sign-in. The core of the app (signing in, status, locking, climate, charging, widgets) works without Google services. A few extras use them when the phone has them: Drive sync, the on-device AI, the watch connection, and AutoLock's location check.

To move from one version to the other, export your settings first (**Settings → Backup & sync → Export**), because uninstalling deletes the app's data.

---

## What it does

- **Status:** charge or fuel, range, locks, tyres and trips, from your car's own service.
- **Controls:** lock and unlock, climate, charging, location and the weather where the car is.
- **Climate presets:** start the cabin with a saved preset, or let the app pick for the weather.
- **AutoLock:** locks the car when you walk away from it. Off until you set it up.
- **Several cars:** sign in to more than one account and swipe between cars.
- **Widgets:** a home-screen widget and a slim strip of controls.
- **Watch:** an app, a Tile and a watch-face complication.
- **Sync:** settings and photos can follow you between devices through a file in your own Google Drive (optional).
- **Big screens:** layouts for foldables and tablets.
- **Accessibility:** works with reduced motion and screen readers, and has keyboard shortcuts (Ctrl + / lists them).

---

## Privacy and security

- Your password, PINs and sign-in tokens are encrypted on the phone with a hardware-backed Android Keystore key.
- The app can lock behind your phone's own fingerprint, face, PIN or pattern.
- The only things that leave the phone are requests to your car brand's servers and the update check. The app collects no data.

The full [privacy policy](https://serverreset.github.io/Bloo/privacy.html) is on the website ([plain version](https://serverreset.github.io/Bloo/privacy-plain.html)) and in the app.

---

## Installing the APK

1. On your phone, open the [latest release](https://github.com/ServerReset/Bloo/releases/latest) and download **Bloo.apk** under **Assets**.
2. Open the downloaded file, from the download notification or the **Files** app → **Downloads**.
3. Android will warn you the app isn't from the Play Store:
   - **"Blocked by Play Protect" or "unsafe app":** tap **More details**, then **Install anyway**.
   - **"For your security…":** tap **Settings**, turn on **Allow from this source** for your browser or Files app, go back and tap **Install**.
4. Confirm with your fingerprint, face, PIN or pattern.

After that, the app checks for new builds and installs them itself. With [Shizuku](https://shizuku.rikka.app/) running, it can update without asking each time.

### The watch app

- **From Play:** install Bloo on the watch from the Play Store (on the phone it's under **Apps on your devices**).
- **From GitHub:** the phone installs it for you:
  1. On the watch, go to **Settings → System → About** and tap **Build number** seven times.
  2. Turn on **Developer options → Wireless debugging**, with the watch on the same Wi-Fi as the phone.
  3. On the phone, open **Settings → Backup & sync → Set up watch** and enter the pairing code and ports the watch shows.

Then open Bloo on the watch. **Settings → Backup & sync → Sign watch in** lets it work without the phone nearby.

---

## Building it

```bash
./gradlew assembleDebug
```

You need JDK 17 and a recent Android Studio.

- `app`: the phone app (screens, background work, AutoLock)
- `shared`: API clients, models and storage
- `uicommon`: shared Compose components
- `wear`: the Wear OS app
- `docs/`: the website. The app's privacy policy is copied from it at build time.

User-facing text follows [docs/COPY.md](docs/COPY.md).

---

## Disclaimer

Bloo is not affiliated with Hyundai, Genesis or Kia. Remote commands operate a real car, so use them with care.
