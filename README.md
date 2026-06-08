<img src="assets/icon.png" width="192"/>

# Screen Off

Lightweight Android app that turns Off the Screen using the Accessibility Service API.

Written in Kotlin + Jetpack Compose

## How it works

The app uses Android's `GLOBAL_ACTION_LOCK_SCREEN` via an Accessibility Service to lock (turn off) the screen.
It requires the user to grant Accessibility permission in system settings.

## Usage

1. Open the app
2. Grant the Accessibility permission when prompted
3. Use the Quick Settings Tile to open the app and turn off the screen

## Features

- Quick Settings Tile — tap to turn Screen Off
- Battery optimization settings from the setup screen
- Minimal, no ads, no Internet, no unnecessary permissions

## 📸 Screenshots

<p float="left">
  <img src="assets/screenshots/main_screen.png" width="200" alt="Main screen"/>
</p>

## ✅ Certificate Signature Verification

The SHA-256 digest of the certificate used to sign the app remains constant across all versions:

```
027eb1d166bb6544ca87916c8adfc9d57836d16ad440e6431953d193a595069a
```

Verify with:

```shell
apksigner verify --verbose --print-certs app-release.apk | grep "Signer #1 certificate SHA-256 digest"
```

## 📄 License

This project is licensed under the **CC BY-NC-SA 4.0** License — see the [LICENSE](LICENSE.md) file for details.

[![License: CC BY-NC-SA 4.0](https://licensebuttons.net/l/by-nc-sa/4.0/88x31.png)](https://creativecommons.org/licenses/by-nc-sa/4.0/)

---

Made with ❤️ by <a href="https://github.com/ryosoftware">RyO Software</a>

