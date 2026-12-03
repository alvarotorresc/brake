# Brake

An Android app that blocks chosen apps until you unlock them with an NFC key.

I built Brake as a commitment device for my own Pixel. You pick the apps that waste your time, lock them by tapping an NFC tag, and they stay blocked until you tap it again. It is not on the Play Store and I do not plan to publish it. The source is here in case it is useful to you.

## Features

- Block any app that has a launcher icon, grouped into profiles. Each profile has its own apps, schedule, blocked sections and websites.
- Lock and unlock with an NFC key, or from the app, the quick settings tile or the home screen widget.
- Timed locks from 1 minute to 24 hours. A timed lock cannot be ended from the app button. Tapping the key ends it early after a confirmation.
- Weekly schedules per profile, including windows that cross midnight.
- Strict mode: for a chosen time (up to 30 days) emergency codes do not unlock. Only the key does.
- Optional 5-minute pause, once per local day, per profile. Not available in strict mode.
- Block Instagram Reels, YouTube Shorts and chosen websites through an accessibility service. Websites are read from the address bar of Chrome, Brave and Firefox.
- Optional Do Not Disturb while locked.
- Stats: lock history and time locked, filterable by how the lock was started (key or app).
- Sounds and haptics. Sounds only play when the ringer is on normal.
- English and Spanish, with a language picker in the app.

## How it works

Brake picks an enforcer at runtime, in this order:

1. Device Owner. The system suspends the apps with `setPackagesSuspended`. While locked, app installs are disabled, and Clear storage and Force stop are disabled for Brake. An optional Harden switch also blocks uninstalling, safe boot, debugging features and factory reset from Settings.
2. Own connection. Brake pairs with Android's Wireless debugging itself (libadb-android) and runs `pm suspend` / `pm unsuspend` over an ADB connection to localhost. While locked it also disables the Play Store with `pm disable-user`.
3. Shizuku. A shell-uid user service runs the same `pm` commands. This is the fallback when the first two are not available.
4. If none is usable, the app shows setup instructions and changes nothing.

The two shell-uid modes are bypassable: anyone with adb access, or with access to Wireless debugging or Shizuku, can run `pm unsuspend` and undo a lock. They have no Harden and no Clear storage or Force stop protection. Brake is a commitment device, not a security boundary. Only Device Owner mode resists a determined user, and Harden is what closes the adb route.

Lock states are `UNLOCKED`, `LOCKED_NFC` (only the key or an emergency code unlocks) and `LOCKED_APP` (the key, the app button or an emergency code unlocks). A lock from the app never downgrades an NFC lock. While locked, the app list and profiles cannot be edited.

In own connection mode Brake reconnects before every lock or unlock. It needs Wi-Fi, because it has to find the changing connect port with mDNS. If it cannot connect, the lock state is left untouched and the app says so.

## The key and emergency codes

The key is any NFC tag. Brake writes an NDEF record with MIME type `application/vnd.com.alvarotc.brake` holding a random 32-byte secret. Only a salted SHA-256 hash of the secret is stored on the phone. Tags are never made read-only.

Pairing the first key generates 3 single-use emergency codes (`XXXX-XXXX-XXXX`). They stay on screen until you confirm you saved them, then the plaintext is dropped. Regenerating codes needs the key and invalidates the old ones. If you lose the key, an emergency code unlocks and lets you pair a new key. The old key stops working.

## Requirements

- Android 13 or newer (`minSdk` 33). Developed and tested on a Pixel with Android 15 and later.
- A phone with NFC to use the key. Locking from the app works without it.
- JDK 21 and the Android SDK to build. Gradle does not run on newer JDKs such as 25.

## Build

```sh
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
JAVA_HOME=/path/to/jdk-21 ./gradlew assembleDebug
```

The APK is `app/build/outputs/apk/debug/app-debug.apk`, signed with your local debug keystore. Keep that keystore: updating a Device Owner app needs the same signing key.

## Install and setup

The manifest is `testOnly`, so install with `-t`:

```sh
adb install -t app/build/outputs/apk/debug/app-debug.apk
```

### Own connection (recommended)

1. Grant the secure-settings permission once from a computer. It survives reboots and `adb install -r`, and is lost on uninstall:

   ```sh
   adb shell pm grant com.alvarotc.brake android.permission.WRITE_SECURE_SETTINGS
   ```

   With it, Brake turns Wireless debugging on by itself and keeps the authorization from expiring during a long lock. Without it you have to keep Wireless debugging on yourself, and Android may drop the authorization after about 7 days.
2. Open Brake and follow the setup screen (or Settings > Connection). In Developer options > Wireless debugging, choose Pair device with pairing code, then type the 6-digit code into the Brake notification.
3. Allow Wireless debugging on each Wi-Fi network once, when Android asks.

If the app cannot connect and you need your apps back, run `adb shell pm unsuspend <package>` for each blocked app and `adb shell pm enable com.android.vending` from a computer.

### Shizuku

Install Shizuku, start it through Wireless debugging, open Brake and tap Grant Shizuku permission. After a reboot Shizuku is not running, so Brake shows that it is locked but cannot change anything until you start Shizuku again.

### Device Owner

Device Owner can only be set when the device has no accounts.

1. Remove all accounts (including Google), the Private space, any work profile and any secondary user.
2. With USB debugging on, run:

   ```sh
   adb shell dpm set-device-owner com.alvarotc.brake/.AdminReceiver
   ```

3. Re-add your accounts and open Brake.

Because the app is `testOnly`, you can remove a Device Owner from a computer while Harden is off:

```sh
adb shell dpm remove-active-admin com.alvarotc.brake/.AdminReceiver
```

Turning Harden on disables debugging features, which removes that escape hatch. After that the only ways out are the key, an emergency code (to unlock, then turn Harden off), or a factory reset from recovery. Leave Harden off until you have tested everything else.

## Privacy

Brake has no server, no analytics and no crash reporting. The `INTERNET` permission is there for the loopback connection to the phone's own Wireless debugging, and Wi-Fi and multicast permissions are for finding its port. Nothing is sent off the device. The pairing key stays in app-private storage and is not logged. The accessibility service only checks the screen for blocked sections and browser address bars, and does not store or send anything it reads.

## Project layout

- `app/src/main/java/com/alvarotc/brake/core/`: pure Kotlin state machine (`LockController`), profiles, schedules, hashing, emergency codes and enforcer selection. Unit tested.
- `adb/`, `ShizukuEnforcer.kt`, `DpmEnforcer.kt`: the three enforcers.
- `guard/`: accessibility service for sections and websites.
- `ui/`: Jetpack Compose screens. `MainActivity` and `MainViewModel` handle NFC dispatch.
- `AdminReceiver`, `BootReceiver`, `TimedLockReceiver`: device admin, boot and alarm handling.

## Tests

```sh
JAVA_HOME=/path/to/jdk-21 ./gradlew testDebugUnitTest
```

## Third-party licences

The full list is in `app/src/main/assets/licenses/index.txt` and in the app under Settings > About. Three dependencies carry copyleft terms: sun-security-android (GPL-2.0), spake2-android (LGPL-3.0) and libadb-android (Apache-2.0 or GPL-3.0-or-later). Distributing a built APK means complying with their terms. The source in this repository is MIT.

## License

MIT, see [LICENSE](LICENSE). Made by [Alvaro Torres](https://alvarotc.com) ([GitHub](https://github.com/alvarotorresc)).
