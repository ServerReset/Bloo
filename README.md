<p align="center">
  <img src="docs/img/icon-round.png" width="112" alt="Bloo icon">
</p>

<h1 align="center">Bloo</h1>

<p align="center">
  An unofficial app for Hyundai, Genesis and Kia cars, for Android phones, tablets and Wear OS watches.<br>
  Open source. No server of ours in between: the app talks to your car brand's own service directly.
</p>

<p align="center">
  <a href="#install-it-from-google-play"><b>&#9654; Install from Google Play</b></a> ·
  <a href="https://serverreset.github.io/Bloo/">Website</a> ·
  <a href="https://serverreset.github.io/Bloo/privacy.html">Privacy policy</a>
</p>

---

## Install it from Google Play

**This is the version to use.** It installs like any other app, updates itself through the Play Store, and gets builds that
have been tested for longer. Bloo is in a closed test on Play for now, so it takes three steps instead of one. Do them on your
phone, signed in with the Google account you use for the Play Store.

**1. Join the testers group.**
Open **[groups.google.com/g/bloo-testing](https://groups.google.com/g/bloo-testing)** and tap **Join group**. That is what lets
your account see the app.

**2. Become a tester.**
Open **[play.google.com/apps/testing/com.bloo.bluelink](https://play.google.com/apps/testing/com.bloo.bluelink)** and tap
**Become a tester**. If it says the page isn't available, wait a minute after joining the group and try again.

**3. Install.**
Open **[Bloo on Google Play](https://play.google.com/store/apps/details?id=com.bloo.bluelink)** and tap **Install**.

That's it. Play keeps Bloo up to date from now on. For a watch, open the Play Store on the phone, go to **Apps on your
devices**, and install Bloo on the watch from there.

If Play says the app isn't available for your account, the account on the phone is not the one that joined the group: check
which account the Play Store is using (tap your picture at the top right), and join the group with that one.

---

<details>
<summary><b>Only if you can't use Google Play: the APK on GitHub</b></summary>

<br>

Most people should not use this. The GitHub build is for phones without the Play Store or a Google account. It gets a new
build with almost every change, before anything is tested for long, so features can change or disappear again, and a build
can have bugs, slowdowns or crashes. You also can't switch between the GitHub and Play versions without uninstalling, which
deletes the app's data (export your settings first: **Settings → Backup & sync → Export**).

The core of the app (signing in, status, locking, climate, charging, widgets) works without Google services. Drive sync, the
on-device AI, the watch connection and AutoLock's location check use them when the phone has them.

1. On your phone, download **[Bloo.apk](https://github.com/ServerReset/Bloo/releases/latest/download/Bloo.apk)** from the
   [latest release](https://github.com/ServerReset/Bloo/releases/latest).
2. Open the downloaded file, from the download notification or the **Files** app → **Downloads**.
3. Android warns you the app isn't from the Play Store:
   - **"Blocked by Play Protect" or "unsafe app":** tap **More details**, then **Install anyway**.
   - **"For your security…":** tap **Settings**, turn on **Allow from this source**, go back and tap **Install**.
4. Confirm with your fingerprint, face, PIN or pattern.

After that the app checks for new builds and installs them itself. With [Shizuku](https://shizuku.rikka.app/) running, it can
update without asking each time.

**Watch, GitHub version:** download [Bloo-watch.apk](https://github.com/ServerReset/Bloo/releases/latest/download/Bloo-watch.apk),
or let the phone install it: on the watch, turn on **Developer options → Wireless debugging** (tap **Settings → System → About →
Build number** seven times first), then on the phone open **Settings → Backup & sync → Set up watch** and enter the pairing code
and ports the watch shows.

</details>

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
- **Languages:** English, Español, Français, Português, हिन्दी, العربية and 中文 — following your system language by default, or pick your own (and left-to-right or right-to-left layout) in the app.

---

## Privacy and security

- Your password, PINs and sign-in tokens are encrypted on the phone with a hardware-backed Android Keystore key.
- The app can lock behind your phone's own fingerprint, face, PIN or pattern.
- What leaves the phone: requests to your car brand's servers, map tiles for the location map, weather lookups for the car's location, and the update check — plus, only if you turn them on, Drive sync and the optional 3D model's one-time download. The app collects no data and has no server of its own.

The full [privacy policy](https://serverreset.github.io/Bloo/privacy.html) is on the website ([plain version](https://serverreset.github.io/Bloo/privacy-plain.html)) and in the app.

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
