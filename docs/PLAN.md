# Development plan

## Goal

Change the color and effect of the LEDs to match the current activity, without a computer and without root, including the colors that Light Strip does not offer.

**Out of scope**

- Custom RGB colors: without root, the only path found accepts codes tied to effects already in the firmware. They may be possible with root, see [Custom colors](LIGHT-STRIP.md#custom-colors).
- Different colors for logo and trail at the same time: the system service applies one color to every zone in a configuration.
- Other REDMAGIC models: the same codes stand for different colors.

## Technical decisions

| Decision | Reason |
|---|---|
| Write to `Settings.Global` instead of calling the LED service | The setting survives a reboot and does not need Shizuku running. The service preview is temporary. |
| Use Shizuku only to grant `WRITE_SECURE_SETTINGS` | Shizuku started over ADB must be restarted after every reboot. The granted permission persists. |
| Build codes only from known values, never from free text | A malformed code can crash the system. |
| Refuse to write if the device or configuration version does not match | A system update may change the format. |
| Name Lumino, `applicationId` `io.github.motzarello.lumino` | The `applicationId` must not change after the first release: Android would treat it as a different app. |
| Kotlin, Jetpack Compose, Material 3 | Native Android stack, suited to a single-screen app. |

## Main constraint: scene priority

Profiles rely on the `COLOR` scene, the only one that is always active while the screen is on. It also has the **lowest priority**: charging, cooling, audio, notifications and games all override it.

An emulation profile, for example, would not show if the system recognizes the emulator as a game. The planned solution is for each profile to also write its code to the scenes the user selects (phase 2).

## Phases

### Phase 1: prototype

Included in this repository. It checks that writing the setting is enough to change the LEDs.

- [x] Configuration changes, backup and restore, with tests
- [x] Permission grant through Shizuku or ADB
- [x] Three manual profiles
- [x] First successful build
- [x] Tests on the tablet

**Move to phase 2 when** all the required tests below pass.

#### Phase 1 tests

Before starting: cable unplugged, cooling off, no game or audio running, battery above 20%.

| # | Test | Expected result | Required |
|---|---|---|---|
| 1 | Open Lumino | It reads the configuration without errors | yes |
| 2 | Grant the permission through Shizuku | The profiles appear | yes, ADB also counts |
| 3 | Apply Red | The LEDs change right away | yes |
| 4 | Turn the screen off and on | Red comes back | yes |
| 5 | Reboot the tablet with Red active | Red comes back without Shizuku | yes |
| 6 | Open Light Strip with Red active | It does not crash | yes |
| 7 | Leave Light Strip without changing anything | Red stays | no |
| 8 | Apply Off | The LEDs turn off | yes |
| 9 | Restore | The original color comes back | yes |
| 10 | Plug in the charger | The charging color appears | no |

**If test 1 fails** (the system denies reading): read and write through the Shizuku service. Shizuku would then have to stay running.

**If test 3 fails** (the setting changes but the LEDs do not): send the configuration to the service with `notifySceneConfig` through Shizuku.

#### Phase 1 results

Run on 28 December 2026, firmware `REDMAGICOS11.5.15MR_NP06J_EU`. All required tests passed, so neither fallback above is needed.

| # | Result |
|---|---|
| 1-5 | Passed. Permission granted through Shizuku. After the reboot, red came back without starting Shizuku or opening Lumino |
| 6 | Passed: Light Strip does not crash |
| 7 | Partial: red stays on the first Light Strip screen, but opening **Lighting mode** replaces it with the Random color |
| 8 | Passed |
| 9 | Passed: all five settings read over ADB match the copy taken before installing Lumino |
| 10 | Passed |

**Still to check:** whether the Lighting mode screen saves Random or only shows it.

### Phase 2: real profiles

- Create and edit profiles: name, color, effect, zone.
- Choose which system scenes a profile applies to, including the game scene and its two keys.
- Extend the backup to every scene that is changed.
- Quick Settings tile to switch profiles.
- Test the hidden colors with the other effects, and the multicolor codes `102`-`108`.

**Done when** a profile stays visible during games, audio, charging and cooling, if the user chose so.

### Phase 3: automatic switching

- Link apps to profiles, with a default profile for all other apps.
- Foreground service that runs only while the screen is on.
- Manual choice takes precedence: it pauses automation until the user turns it back on.
- Instructions to exclude Lumino from REDMAGIC OS battery optimization.

**Detecting the foreground app**

| Method | Pros | Cons |
|---|---|---|
| Usage access (`UsageStatsManager`) | Does not read screen content | Needs periodic checks |
| Accessibility service | Notified of app changes right away | Much broader permission, which must be justified to users |

Proposed choice: usage access, checked every 2 seconds. Battery use must be measured. The accessibility service remains the fallback if delay or battery use is unacceptable.

**Done when** the right profile appears within 3 seconds of an app change and the service stays alive through a full day of use.

### Phase 4: distribution

- Sign with a stable key, stored in GitHub secrets.
- Publish the APK to Releases on every tag, compatible with Obtainium.
- License, screenshots and release notes.

**Done when** Obtainium installs an update over the previous version and keeps the permission and profiles.

Switching by time, charging or headphones will be considered after phase 4.

## Risks

| Risk | Mitigation |
|---|---|
| Invalid code saved in the settings, crashing at every boot | Codes only from known values, format check before writing, read back afterwards |
| An update changes the format | Version check: the app does not write and says so |
| Light Strip overwrites the profile | Confirmed by test 7 when the Lighting mode screen is opened. Apply the profile again; in phase 3 the service can do it |
| Light Strip crashes on a color it does not list | Did not happen with red (test 6). Restoring from Lumino puts the original code back |
| REDMAGIC OS kills the background service | Foreground service and battery optimization exemption |
| The manufacturer blocks `pm grant` for this permission | Test 2, with both Shizuku and ADB |
| Uninstalling with a profile active | The backup is lost, so restore first. Choosing a color in Light Strip also fixes it |

## Open decisions

1. **Activities and colors:** which ones to tell apart. Needed for phase 2.
2. **License:** to be chosen before the repository goes public.
