# Lumino

An Android app that changes the LEDs of the REDMAGIC Astra 2 tablet, with profiles tied to what you are doing. It also unlocks red, pink and orange: the firmware includes them, but Light Strip in Settings does not offer them.

**Status:** prototype (0.1.0). All required phase 1 tests passed on the tablet, see the [results](docs/PLAN.md#phase-1-results).

- [Development plan](docs/PLAN.md)
- [How the tablet's LEDs work](docs/LIGHT-STRIP.md)

## What version 0.1.0 does

- Applies three manual profiles: red, blue and off.
- Saves the original color before the first change and restores it on request.
- Writes nothing if the device model or the configuration format is not the expected one.

It needs neither root nor an unlocked bootloader.

## Requirements

- REDMAGIC Astra 2 (device `PQ85P01`) running Android 16.
- [Shizuku](https://shizuku.rikka.app/) or a computer with ADB, only to grant the initial permission.

## Build

**Android Studio:** open the folder and run the `app` configuration.

**Command line:**

```
./gradlew testDebugUnitTest assembleDebug
```

The APK is saved in `app/build/outputs/apk/debug/`.

**GitHub Actions:** every push to `main` runs the tests and builds the APK. Download it from the run page, under `lumino-debug`.

Each GitHub Actions run signs the APK with a different debug key, so Android refuses to install it over the previous one. Restore the original color before uninstalling, because the saved copy is deleted with the app. For repeated testing, use Android Studio, which always signs with the same key.

## First launch

1. Install and start Shizuku.
2. Open Lumino and tap **Allow with Shizuku**.
3. Alternatively, run this from a computer:

   ```
   adb shell pm grant io.github.motzarello.lumino android.permission.WRITE_SECURE_SETTINGS
   ```

The permission survives a reboot. You can stop Shizuku afterwards.

## Testing the prototype

Unplug the charger and turn off cooling before you start: their scenes take precedence over the profile. The [plan](docs/PLAN.md#phase-1-tests) has the full test list.

## Structure

| Path | Contents |
|---|---|
| `led/` | Color codes, configuration changes, backup and restore. Independent of Android except for `org.json`, and covered by tests. |
| `profiles/` | Profiles and their storage. Not used by the app yet. |
| `data/` | Access to `Settings.Global`, backup storage, device check. |
| `shizuku/` | Permission grant through Shizuku. |
| `ui/` | Jetpack Compose screen. |

This is an unofficial project, not affiliated with REDMAGIC, nubia or ZTE.
