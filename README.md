# SleepNFC

Personal Android app that blocks chosen apps using Device Owner APIs (or, with less protection, Shizuku). Locking and unlocking is done with an NFC tag/card or from the app. This is a validation build for one device (Pixel 9a, Android 15+). It is never published.

## How it works

- The app is Device Owner and blocks with `setPackagesSuspended` (the system suspends the apps; no watcher service).
- Lock states: `UNLOCKED`, `LOCKED_NFC` (only the card or an emergency code unlocks), `LOCKED_APP` (card, app button or emergency code unlocks). An app lock request never downgrades an NFC lock.
- While locked: the app list cannot be edited, installing apps is disabled (`DISALLOW_INSTALL_APPS`), and Clear storage / Force stop of SleepNFC is disabled (`setUserControlDisabledPackages`, always on once owner).
- 3 single-use emergency codes (`XXXX-XXXX-XXXX`), shown once. Regenerating needs the card and invalidates the old ones. Lost card: an emergency code unlocks and allows pairing a new card; the old card stops working.
- The card holds an NDEF record (MIME `application/vnd.com.alvarotc.sleepnfc`) with a random 32-byte secret. Only a salted SHA-256 hash is stored. Tags are never made read-only.
- "Harden" switch (off by default, only changeable while unlocked): uninstall block, no safe boot, no debugging features (disables ADB), no factory reset from Settings.
- Every app with a launcher icon is offered, including preinstalled ones such as YouTube or Chrome. Excluded: SleepNFC itself, Settings, the dialer and the default home app.
- Locking from the app works without a paired card (unlock by app works too). Locking by NFC, regenerating codes, replacing the card and removing device owner need the card.

## Build

```sh
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
JAVA_HOME=/path/to/jdk-21 ./gradlew testDebugUnitTest assembleDebug
```

Gradle does not run on Java 25: use JDK 21. The APK is `app/build/outputs/apk/debug/app-debug.apk`, signed with the local debug keystore (`~/.android/debug.keystore`). Keep that keystore: updating a device-owner app requires the same signing key.

## Install

The manifest is `testOnly`, so install with `-t`:

```sh
adb install -t app/build/outputs/apk/debug/app-debug.apk
```

## Provision as Device Owner (Pixel 9a, Android 15+)

Device Owner can only be set when no accounts exist on the device.

1. Remove ALL accounts (Settings > Passwords & accounts, including Google).
2. Remove the Private space, any work profile and any secondary user (Settings > System > Multiple users).
3. With USB debugging enabled and the phone connected:

   ```sh
   adb shell dpm set-device-owner com.alvarotc.sleepnfc/.AdminReceiver
   ```

4. Re-add your accounts.
5. Open SleepNFC. If it is not owner it shows this command instead of the normal UI.

## Shizuku mode (no device owner)

If the device owner cannot be set (accounts stay on the phone), SleepNFC can enforce through Shizuku instead. The app picks the enforcer at runtime: device owner first, else Shizuku (installed, running, permission granted), else it shows setup instructions.

In Shizuku mode a shell-uid user service runs `pm suspend --user 0 <pkg>` / `pm unsuspend`. Packages that fail are listed in the UI. Differences from device owner mode:

- Install block substitute: while locked the Play Store (`com.android.vending`) is disabled (`pm disable-user`), and re-enabled on unlock. Android 17 refuses to suspend it. If it is not installed it is skipped.
- No hardening, no Clear storage / Force stop protection, no uninstall block. "Remove device owner" is replaced by a normal uninstall.
- **Bypassable via adb** (`adb shell pm unsuspend ...`, or anyone who can use Shizuku/wireless debugging). It is a commitment device, not a lock.
- After a reboot Shizuku is not running. Suspension persists at system level, but the app shows "Locked, but Shizuku is not available" and changes nothing until you start Shizuku again (Wireless debugging, then start in the Shizuku app).

Setup: install Shizuku from the Play Store, start it via Wireless debugging (Developer options), open SleepNFC and tap "Grant Shizuku permission".

### Shizuku mode test checklist

1. Install Shizuku, start it via Wireless debugging, open SleepNFC and grant the permission. The normal UI appears.
2. Pick apps. Lock from the app: the apps are paused and the Play Store is disabled. No "could not change" warning.
3. Unlock from the app: everything works again.
4. Lock, reboot. Apps are still paused. Open SleepNFC: banner says Shizuku is not available and the state is still locked.
5. Start Shizuku again, reopen SleepNFC, unlock: the apps work again.
6. Optionally pair a card and repeat with NFC lock/unlock.

## Escape hatch (testOnly)

While "Harden" is OFF (ADB still works), a testOnly device owner can be removed from a computer:

```sh
adb shell dpm remove-active-admin com.alvarotc.sleepnfc/.AdminReceiver
```

Turning "Harden" ON disables debugging features, which removes this escape hatch. The only way out then is the card, an emergency code (to unlock, then turn Harden off), or a factory reset from recovery.

Normal removal: unlocked, tap "Remove device owner" and the card, then uninstall.

## On-device test checklist

Do these in order. Do not enable hardening before the end.

1. Set device owner (command above). Open the app: the normal UI appears, not the provisioning screen.
2. Test the escape hatch once: run `dpm remove-active-admin ...`, confirm the app shows the provisioning screen, then set the owner again.
3. Select 1-2 apps (optionally try an app lock before pairing: it should work without a card) to block. Pair the card: tap "Pair card", hold a tag to the phone. Write down the 3 emergency codes shown once.
4. Lock from the app: the selected apps are suspended (greyed out, cannot open). Unlock from the app: they work again. Check that no "could not suspend" warning appears.
5. Lock by tapping the card (also try with the app closed). Confirm the app's Unlock button is disabled and the apps stay blocked. Lock request from app while NFC-locked must not downgrade it. Tap a wrong tag: error, no state change. Tap the card: unlocked.
6. Lock (either way) and use an emergency code: it unlocks. The same code must not work a second time. Check the remaining count.
7. Lock, reboot the phone: apps are still blocked and the app shows the locked state. Unlock.
8. Lock, then try: Settings > Apps > SleepNFC > Clear storage / Force stop (should be disabled); install an app from the Play Store (should be refused); edit the app list in SleepNFC (should be refused). Unlock afterwards.
9. Try "New codes" (needs the card) and confirm the old codes no longer work. Try "Replace card" with the current card and pair another tag; the old tag must stop working.
10. Only now enable "Harden" (read the ADB warning). Verify uninstall is blocked and the app still locks/unlocks. Turn it off again if you want ADB back.

## Layout

- `app/src/main/java/com/alvarotc/sleepnfc/core/`: pure Kotlin state machine (`LockController`), hashing and emergency codes, `Enforcer` / `StateStore` interfaces. Unit tested.
- `DpmEnforcer`: Device Owner enforcement. `DataStoreStateStore`: persistence. `NfcCodec`: NDEF read/write.
- `MainActivity`, `MainViewModel`, `ui/MainScreen.kt`: Compose UI and NFC dispatch.
- `AdminReceiver`, `BootReceiver`: device admin receiver; re-applies state on boot.
