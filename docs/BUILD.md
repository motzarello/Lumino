# Build Lumino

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

## Release

1. Set `versionName` and increase `versionCode` in `app/build.gradle.kts`, and write `docs/releases/<version>.md`.
2. Merge into `main`, then push a tag such as `v0.1.0`.
3. The **Release** workflow runs the tests, builds the APK, checks who signed it and prepares a draft release.
4. Try the APK of the draft on the tablet, then publish it.

The workflow stops if the tag is not the version of the app, if the notes are missing, or if the APK is not signed with the key of the releases. It needs two repository secrets, in **Settings > Secrets and variables > Actions**:

| Secret | Value |
|---|---|
| `SIGNING_KEY` | The `lumino.p12` file, encoded in Base64 |
| `SIGNING_PASSWORD` | Its password |

This PowerShell command copies the first one to the clipboard:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$HOME\.lumino\lumino.p12")) | Set-Clipboard
```

## Languages

English is the base language, in `app/src/main/res/values`. Italian is the first translation, in `values-it`. The app follows the language of the tablet, and another one can be chosen from its settings.

To add a language, copy the `strings*.xml` files to a new `values-*` folder and translate them. The app and the system settings list it by themselves, and a test fails if a text is missing. Do not translate the texts marked as `translatable="false"`.

Texts are professional, not colloquial. In Italian, actions use the imperative: "Salva", "Elimina", "Modifica".

## Testing

Unplug the charger and turn off cooling before you start: their scenes take precedence over a profile that does not cover them. The [plan](PLAN.md#phase-2-tests) has the full test list.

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
