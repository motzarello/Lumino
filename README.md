# Lumino

An Android app that changes the LEDs of the REDMAGIC Astra 2 tablet, with profiles tied to what you are doing. It also unlocks red, pink and orange: the firmware includes them, but Light Strip in Settings does not offer them.

**Status:** in development (0.2.0). Profiles can be created, edited and applied on the tablet. Automatic switching works, but its [tests](docs/PLAN.md#phase-3-tests) are not finished.

- [Development plan](docs/PLAN.md)
- [How the tablet's LEDs work](docs/LIGHT-STRIP.md)

## What version 0.2.0 does

- Creates profiles with a color, an effect and the zones to light, and applies them by hand.
- Each profile can also cover games, audio, charging and cooling.
- Shows a profile on the LEDs for five seconds, then puts back what was there.
- Saves the original lights before the first change and restores them on request.
- Says when something else, such as Light Strip, changed the lights.
- Has a Quick Settings tile that shows the profile in use and opens a list to switch it. It has to be added from the edit screen of the quick settings.
- Applies a profile when an app opens, and brings back the previous one when it is left. This needs usage access, and three settings of the tablet that keep Lumino running in the background.
- Writes nothing if the device model or the configuration format is not the expected one.

It needs neither root nor an unlocked bootloader.

## Limitations

These come from the tablet, and an app cannot change them.

- **Few LEDs:** the logo appears to have five and the trail three. Single letters or segments cannot be controlled: a profile chooses one color and one effect from those in the firmware.
- **Colors on the trail:** the trail has a light blue base, which is the most likely reason why some colors do not match their name there. Red is dark, orange looks olive, and pink turns to violet. Azure, green, cyan and blue are the most faithful.
- **Same choice for both zones:** the logo and the trail can be lit separately, but not with two different colors or effects.
- **Precedence:** the system decides which situation controls the LEDs. Games, audio, charging and cooling override Light Play, unless the profile covers them.
- **Charging:** the system keeps the color of the profile but chooses the effect.

The preview in the app comes as close as possible to the real lights, but does not reproduce their colors exactly.

## Requirements

- REDMAGIC Astra 2 (device `PQ85P01`) running Android 16.
- [Shizuku](https://shizuku.rikka.app/) or a computer with ADB, only to grant the initial permission.

## Build

**Android Studio:** open the folder and run the `app` configuration.

**Command line:**

```
./gradlew testDebugUnitTest assembleDebug
```

The APK is saved in `app/build/outputs/apk/debug/`. Animations stutter in it: to judge them, build the optimized one with `assembleRelease`. Without the [signing key](#signing), both are signed with the debug key of the computer, so one can replace the other.

`assemblePrototype` builds the same screens with made-up data, as a separate app that cannot change the lights.

**GitHub Actions:** every push to `main` runs the tests and builds the APK. Download it from the run page, under `lumino-debug`.

Each GitHub Actions run signs the APK with a different debug key, so Android refuses to install it over the previous one. Restore the original lights before uninstalling, because the saved copy is deleted with the app. For repeated testing, use Android Studio, which always signs with the same key.

## Signing

Android installs an update only if it is signed with the same key as the installed version. The key of the releases stays outside the repository, in `.lumino` in the user folder. To create it, run this once in PowerShell:

```
./scripts/create-signing-key.ps1
```

It asks for a new password, which is then saved in clear text next to the key, so that Gradle can sign. Keep a copy of `lumino.p12` outside the computer, and the password in a password manager: if they are lost, installed copies can no longer be updated.

From then on `assembleRelease` uses that key. Without it, the build uses the debug key and says so. `LUMINO_SIGNING` can hold the path of another `signing.properties`.

An app signed with the debug key has to be uninstalled before installing one signed with this key, and its profiles are lost. Restore the original lights first.

## First launch

1. Install and start Shizuku.
2. Open Lumino and follow the introduction: the third step asks for the permission.
3. Alternatively, run this from a computer:

   ```
   adb shell pm grant io.github.motzarello.lumino android.permission.WRITE_SECURE_SETTINGS
   ```

The permission survives a reboot. You can stop Shizuku afterwards.

## Languages

English is the base language, in `app/src/main/res/values`. Italian is the first translation, in `values-it`. The app follows the language of the tablet, and another one can be chosen from its settings.

To add a language, copy the `strings*.xml` files to a new `values-*` folder and translate them. The app and the system settings list it by themselves, and a test fails if a text is missing. Do not translate the texts marked as `translatable="false"`.

Texts are professional, not colloquial. In Italian, actions use the imperative: "Salva", "Elimina", "Modifica".

## Testing

Unplug the charger and turn off cooling before you start: their scenes take precedence over a profile that does not cover them. The [plan](docs/PLAN.md#phase-2-tests) has the full test list.

## Structure

| Path | Contents |
|---|---|
| `led/` | Color codes, configuration changes, backup and restore. Independent of Android except for `org.json`, and covered by tests. |
| `profiles/` | Profiles, their storage, and `ProfileManager`, which keeps them in step with the lights. Covered by tests. |
| `automation/` | The service that follows the app in front, and its start after a reboot or an update. |
| `data/` | Access to `Settings.Global`, usage events, backup storage, device check. |
| `shizuku/` | Permission grant through Shizuku. |
| `tile/` | Quick Settings tile and the list it opens. |
| `ui/` | Jetpack Compose screens. |

This is an unofficial project, not affiliated with REDMAGIC, nubia or ZTE.
