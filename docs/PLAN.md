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

Later checks showed that the Lighting mode screen saves its own colors for every scene as soon as it opens. Random was the color in use before Lumino. See [Code format](LIGHT-STRIP.md#code-format).

### Phase 2: real profiles

Status: complete. It covers profiles created by the user, the system scenes they apply to, and a Quick Settings tile. Nothing runs in the background yet.

#### Profiles

| Field | Contents |
|---|---|
| `id` | Generated once, never shown |
| `name` | Free text, up to 40 characters. Only stored and displayed, never part of a code |
| `look` | Off, or zone + effect + color |
| `scenes` | System scenes the profile also covers. `COLOR` is always included |

- No profiles are created at first launch, except the one made in the last step of the introduction. The first versions started with Red, Blue and Off.
- The editor offers every effect with every color, except flow with the multicolor codes from `103` on: the firmware has no file for the trail. The list is a table in the code.
- Profiles and the active profile's `id` are saved in one JSON document with its own version number, in DataStore. If the document cannot be read, Lumino reports it and does not replace it.
- Editing the active profile applies it again, unless its lights were changed outside Lumino. Deleting it restores the original lights first.
- The lights change before the profile is saved: an edit the tablet refuses is not kept.
- **Test on tablet** shows a look for five seconds in every scene except games, then puts back exactly what was there. What it replaces is saved on disk, so it comes back at the next start if the app is closed halfway.

#### Scenes

The configuration read from the tablet has 8 scenes. `CALLS` and `GAME_HIGH` are not among them, so Lumino leaves them alone.

| Scenes | In the editor |
|---|---|
| `COLOR` | Always on, not shown as a choice |
| `GAME`, `SOUND`, `CHARGE`, `COOL` | Optional, off by default |
| `MISS`, `ALARM`, `TALKING` | Not offered: they are alerts, and a profile would hide them |

- A covered scene gets the profile's code and is enabled. With an Off profile it is disabled.
- `COLOR` also needs `led_light_dazzling_enable`, and `GAME` also needs `lighting_config_game`, which the system reads at boot.
- `GAME` also has its own switch, `nubia_db_game_keys`. It holds one bit for each function of the games, and the lights use only bit `16`. Lumino changes that bit and leaves the others as they are. If the value is not a number, it refuses profiles that cover `GAME` and says why.
- DroidDeck counts as a game, so a profile meant for it must cover `GAME`.
- While charging, the system keeps the color but chooses the effect. The editor says so next to `CHARGE`.

#### Backup

The backup holds one entry for each scene: its code, its enabled state and its separate keys. It contains exactly the scenes Lumino is overriding at that moment.

Applying a profile decides the value of each scene:

| Scene | New value |
|---|---|
| Covered by the profile | The profile's value. The original is saved first, unless it already is |
| Not covered, but in the backup | The original, then the scene leaves the backup |
| Neither | Untouched |

So moving from a profile that covers `GAME` to one that does not gives games their original color back.

Order of operations:

1. Read the configuration once and compute every new value.
2. Save the backup and the values about to be written.
3. Write all scenes in a single JSON update and read it back.
4. Write the separate keys.
5. If any step fails or throws, put everything back. Once the previous values are confirmed, the backup also returns to what it was.

If the backup cannot be saved or read, nothing is written.

**Restore** puts back every scene in the backup, whoever changed it last, and leaves no active profile.

The phase 1 backup is not converted: restore before updating from the phase 1 version.

#### Overwrites

Opening Lighting mode in Light Strip writes its own colors back to every scene, so it can undo a whole profile at once. Lumino cannot tell this apart from a color chosen there on purpose, so it **never reapplies by itself** in this phase.

Lumino compares the values it last wrote with the current ones when the app or the tile becomes visible, and while they stay visible.

| State | Meaning | Shown |
|---|---|---|
| None | No active profile | Profiles only |
| Active | Every covered scene holds the values Lumino wrote | The profile is marked as active |
| Replaced | At least one covered scene differs | "Lights modified outside Lumino", with **Reapply** and **Keep**, in the list and on the page of that profile |

When only Light Play was turned off, the notice says so and offers **Turn on** instead: the profile is still in place, but not shown.

**Keep** leaves the changed scenes as they are, restores the others and leaves no active profile. If `GAME` was changed, `lighting_config_game` is set to the same code, so that the old one does not come back at boot.

An interrupted write also ends up as Replaced, so it needs no separate handling.

#### Tile

A tap opens a short list of profiles plus Restore, in a sheet above the current app. The sheet closes when the lights change, or stays open to say why they did not. The tile shows the active profile's name, or that it was replaced. Without the permission, or on an unsupported device, it opens the app. A long press always opens the app.

The tile works only while the quick settings are open: nothing runs in the background.

#### Code structure

| Path | Change |
|---|---|
| `led/` | `SceneConfig` handles any scene. `LedRepository` works on several scenes and also reports the state |
| `profiles/` | New: profile model, storage, and `ProfileManager`, the only one that changes both profiles and lights |
| `tile/` | New: Quick Settings tile |
| `ui/` | One package per screen: introduction, profiles, automation, settings |

The app and the tile share a single `ProfileManager`, created in the `Application` class. It runs one change at a time. The project stays a single Gradle module, without a dependency injection library.

#### Checks before writing code

Run on 28 December 2026 over Wi-Fi ADB, because with the cable connected `CHARGE` hides `COLOR`. The original values were put back at the end.

| # | Question | Result |
|---|---|---|
| A | Does a code written to `SOUND`, `CHARGE` and `COOL` show up right away? | Yes, all three. Changing the code while the scene is active was tried only with `SOUND` |
| B | Does a code written to `GAME` and `lighting_config_game` show up in a game, and after a reboot? | Yes, both, with DroidDeck |
| C | Does disabling a scene turn the LEDs off when `COLOR` is off too? | Yes with `SOUND`. Not tried with the others |
| D | Does Light Strip leave the other scenes alone when it is opened? | **No**: opening Lighting mode puts every scene back to Light Strip's own colors |
| E | Which hidden colors light up with the 8 effects other than steady? | All three, with all 8 effects, according to the driver log |
| F | Do `102`-`108` light up with steady? | The effect files load, according to the driver log. Appearance still to be seen |
| G | How does `nubia_db_game_keys` change when the game scene is switched in Light Strip? | `0` when off, `16` when on |

#### Steps

1. ~~Checks A-G~~ Done, details in [How the tablet's LEDs work](LIGHT-STRIP.md).
2. ~~Several scenes, their backup and state, with tests~~ Done. Not reachable from the app until step 4.
3. ~~Profile storage, with tests~~ Done.
4. ~~Profile list and editor~~ Done, connected to the real lights.
5. ~~Quick Settings tile~~ Done.
6. ~~Tests on the tablet~~ Done.

#### Phase 2 tests

| # | Test | Expected result |
|---|---|---|
| 1 | Create a profile covering `SOUND`, then play music | The profile's color stays |
| 2 | Same with a game, the charger and cooling | The profile's color stays. While charging, the effect may differ |
| 3 | Switch to a profile that covers only `COLOR` | The other scenes show their original colors again |
| 4 | Open Lighting mode in Light Strip, then Lumino | Lumino shows "Lights modified outside Lumino" |
| 5 | Choose **Reapply**, then repeat test 4 with **Keep** | The profile comes back; then the Light Strip color stays |
| 6 | Reboot with a profile covering `GAME`, then start a game | The profile's color shows in the game |
| 7 | Restore | Every changed setting matches the copy taken before the test |
| 8 | Switch profiles from the tile with the app closed | The LEDs change right away |

#### Phase 2 results

Run on 28 December 2026 with the phase 2 version, reading the settings over ADB after every step and, where noted, watching the LEDs. The original values were put back at the end.

| # | Result |
|---|---|
| 1, 2 | Passed, watching the LEDs with a steady red profile: red with music, in a game, while charging and with cooling. While charging the system makes it pulse |
| 3 | Passed: the scenes no longer covered get their original code back |
| 4, 5 | Passed with Light Strip, and with a color written over ADB while Lumino was open |
| 6 | Passed: still red after a reboot, on the home screen and in a game, without opening Lumino |
| 7 | Passed, also from the tile and after a reboot |
| 8 | Passed, watching the LEDs. The values also change with the app killed |

Also passed: editing the active profile, deleting it, trying a look, leaving the app during a trial, and killing it during a trial. The tile follows a change made outside while the quick settings are open, and opens the app without the permission.

Light Strip remembers the last color shown on its page, and brings it back without a tap:

- Opening Lighting mode from its list saves the old color again. Lumino reports it as a change made outside.
- Going back to a page left open only lights the old color, as a preview. Leaving it brings the profile back, so Lumino reports nothing. In one test the old color was seen to stay. It did not happen again in six more attempts, watching the LEDs: at most they flash in the old color, then the profile comes back, as in the log.

That test also showed that the notice was missing from the page of a profile when the list is not next to it. It is there now.

**Done when** all these tests pass and a profile stays visible during games, audio, charging and cooling, if the user chose so.

### Phase 3: automatic switching

Opening an app shows the profile linked to it. Leaving it brings back the profile chosen by hand.

#### Behavior

- Each app can have one profile. One profile can serve several apps.
- The **main profile** is the last one applied by hand, or none. It shows in every app without a link, so there is no separate default to set up. With no main profile, those apps get the original lights.

| Situation | What happens |
|---|---|
| A linked app comes to the front | Its profile is applied |
| Any other app, or the home screen | The main profile comes back |
| Quick settings, notifications, keyboard, permission dialogs, Lumino itself | Nothing changes |
| Two apps side by side | The one opened last counts. Moving between the two is not reported by the system |
| The screen turns off | Checks stop, and start again when it turns on |
| The new profile is already in use | Nothing is written |
| A profile is being tried on the tablet | Automation waits for the end of the trial |

**Choice made by hand.** In an app without a link it changes the main profile. In a linked app it lasts until that app is left: the link and the main profile stay as they were.

**Lights changed outside Lumino.** Automation never writes over them. It stops, says so, and starts again after **Reapply** or **Keep**. The same goes for Light Play turned off: Lumino does not turn it back on by itself.

**Restore** also turns automation off, or the next app would change the lights again.

**Games.** A profile shows in a game only if it covers `GAME`. When an app is linked to a profile that does not, and the system declares that app a game, Lumino says so and offers to add Games to the profile. The system may also treat as games apps that do not declare it, like DroidDeck, so the same hint is in the help text.

#### Detecting the app in front

| Method | Pros | Cons |
|---|---|---|
| Usage access (`UsageStatsManager`) | Does not read screen content | Needs periodic checks |
| Accessibility service | Notified of app changes right away | Much broader permission, which must be justified to users |

Chosen: usage access, reading only the new "activity resumed" events every 2 seconds while the screen is on. The accessibility service remains the fallback if delay or battery use is unacceptable.

- The permission, `PACKAGE_USAGE_STATS`, has the same `development` protection as `WRITE_SECURE_SETTINGS`. The Shizuku step, or one more ADB command, can therefore grant both. Checked on the tablet with ADB (test A).
- Otherwise the user grants it in the system settings. Since Android 15 this can require **Allow restricted settings** for apps installed from an APK.
- The tablet already records these events: each one has the package and the time.
- The global key `game_app_foreground` exists, but it only covers games, so it is not used.

#### Service

- A foreground service of type `specialUse`: none of the other types describes this work. It runs only with automation on and at least one link.
- It starts from the app and after an update of Lumino. After a reboot the system may withhold it, as explained below. The restriction of Android 15 on services started at boot does not cover this type.
- Its notification is silent and shows the app and the profile in use, with **Turn off**. Without the permission for notifications the service works anyway.
- **Game Space closes it when a game starts**, together with the other apps in the background, unless **Background running** is set to **Allowed** for Lumino. The page is in the system settings: Lumino, Battery usage, Battery optimization. The standard Android exemption from battery optimization is not enough.
- **The system also withholds the start** after an update of Lumino, unless **Auto-start** and **Secondary launch**, on the same page, are Allowed.
- **After a reboot it withholds it even with all three settings Allowed.** The service then starts when Lumino or its tile is opened, and Lumino says that automation is waiting. Before settling for this, try a persisted job.
- All three settings are needed: without them automation would fail exactly when a game opens, or after an update. The automation page asks for them as a required step, with a button that opens the app's page in the settings.
- Lumino has no known way to read these settings. If the service finds that it was closed without a request, the automation page says so and shows the step again.

#### Data

- The document of the profiles goes to version 2, with the links (package and profile), the main profile, the profile in use, and whether automation is on. Version 1 is converted: its active profile becomes the main one.
- Deleting a profile also deletes its links, and the confirmation says how many.
- An app that is no longer installed stays in the list, marked, until its link is removed.
- The backup of the original lights does not change: moving between profiles never touches the originals.
- Only the last app seen is kept, in memory. Nothing is logged, and Lumino has no internet permission.

#### Screens

Everything except the tile is also in the prototype, with made-up data.

- **Automation:** a main switch with its state, the setup until it is complete, the linked apps with their profiles, and a last row for the home screen and every other app, which shows the main profile. The button next to the bar adds an app. On a wide screen the profile of the selected app is at the right, with its lights; otherwise it opens in a sheet.
- **New link:** a sheet with the installed apps, games first, and a search. Then the profile, with its lights. Only apps with a launcher icon are listed, which needs no permission to see every package.
- **Setup:** usage access and background activity. For the second, a dialog gives the names of the three settings and opens them. The user confirms, because Lumino cannot check.
- **Games:** when the profile of a game does not cover `GAME`, a notice offers to add it.
- **Interruption:** a notice, when the system closed the service, brings back to the settings.
- **Profile page:** the apps linked to that profile, below When.
- **Tile:** it also shows when the profile comes from a link, and its list has the main switch.

#### Code structure

| Path | Change |
|---|---|
| `automation/` | New: links, the rule that decides the profile (no Android code, so tests cover it), the service, the start at boot |
| `profiles/` | `ProfileManager` tells a choice made by hand from one made by a link, and stays the only one that changes lights |
| `data/` | Reading the app in front, list of installed apps |
| `shizuku/` | Grants the second permission too |
| `ui/automation/` | The screens above, in place of the placeholder |

#### Steps

Each step ends with the app working and its tests passing.

1. Tests A to D on the tablet, with a small trial build.
2. Links, main profile and the rule that decides, with the conversion of the saved document.
3. Service, notification, permission and start at boot.
4. Automation screens, profile page and tile, in the prototype first.
5. Full tests, then a day of normal use.

#### Checks before writing the feature

| Test | Question | If the answer is no |
|---|---|---|
| A | Does `pm grant` give usage access, and does it survive a reboot? | The user grants it in the system settings |
| B | Do events arrive for games, Game Space, split screen and small windows? | List the cases that are not covered, or go to the accessibility service |
| C | How late does the profile appear, checking every 2 seconds? | Check every second |
| D | Does the service survive one hour with the screen off, and the REDMAGIC cleaning of recent apps? | Instructions for battery optimization, then test again |

**Results on December 28, 2026**, with a small trial app that only notes which app is in front:

| Test | Result |
|---|---|
| A | Granted with ADB and effective at once, without restarting the service. It survives a reboot and an update. Still to check: Shizuku |
| B | Events arrive for apps, for DroidDeck and ArmSX2, for the home screen and for an app opened side by side. None when moving between two apps side by side, or for the quick settings. Small windows are still to check |
| C | Always noticed within about 2 seconds, about 1 on average. Each check takes less than 10 ms of processor time |
| D | Survives being removed from recent apps. A game launched from scratch closes it, unless Background running is Allowed: closed in 3 launches out of 3 without it, never in 2 with it. It also survived 46 minutes in a row with the screen off, and a forced deep sleep |

The cleanup is started by Game Space (`cn.nubia.gameassist`) for the apps in its game list. The code of the system spares the apps with background running allowed, or set to automatic and locked in the recent apps. Only the first case was tried.

Starting by itself, with Background running already Allowed:

| Auto-start | Secondary launch | After a reboot | After an update |
|---|---|---|---|
| Automatic | Automatic | Withheld | Not tried |
| Allowed | Automatic | Not tried | Withheld |
| Allowed | Allowed | Withheld | Starts |

At boot, the message was withheld one millisecond before the first log line about the rules for each app. They may not have been loaded yet, but this is a guess from a single reboot.

#### Phase 3 tests

| Test | Expected result |
|---|---|
| 1 | A linked app opens: its profile within 3 seconds |
| 2 | Home, then an app without a link: the main profile comes back |
| 3 | From one linked app to another, quickly: only the last profile stays |
| 4 | Quick settings and keyboard over a linked app: nothing changes |
| 5 | Another profile from the tile in a linked app: it stays until the app is left |
| 6 | A color chosen in Light Strip: automation stops and Lumino says so |
| 7 | A linked game, with a profile that covers Games: its color stays in the game |
| 8 | Screen off and on: automation goes on by itself. After a reboot: it starts by itself, or at the latest when Lumino or its tile is opened |
| 9 | Lumino updated, or closed by the system: it starts again, with the right lights |
| 10 | Restore: original lights, automation off, and they stay |
| 11 | A profile with links is deleted: no link is left without a profile |
| 12 | One day of use: the service is still there, and Lumino is below 1% in the battery statistics |

**First results on December 28, 2026**, reading the codes written in the settings:

| Test | Result |
|---|---|
| 1, 2, 3 | Passed. Each change took between 1.4 and 2 seconds |
| 4 | Passed with the quick settings. Keyboard still to check |
| 5 | Passed |
| 6 | Passed with lights already changed in Light Strip: nothing was written until **Reapply** |
| 7 | Failed at first: a profile that covers Games was refused while a game was open, because the key of the games changes to `17`. Fixed, then passed twice, and leaving the game put every value of the lights back |
| 9 | Without the settings for background activity, a game started from scratch closed Lumino, which said so and started again when opened. After an update it did not start by itself. With those settings it stayed alive while the game was opened several times, once from scratch, but that time the system skipped its cleanup because another one had just run. To be repeated |
| 10 | Passed. **Turn off** in the notification also brings back the main profile |
| 8, 11, 12 | Still to do |

**Done when** all these tests pass.

### Phase 4: distribution

Anyone with the tablet can download a signed APK from GitHub and receive the next versions through Obtainium.

#### Decisions

| Topic | Proposal | Reason |
|---|---|---|
| License | GNU General Public License 3.0 | Same as Tirada. Modified versions that are distributed must stay open |
| First version | `0.1.0`, `versionCode` 1 | It is the first release: earlier numbers were never distributed. Version 1.0.0 comes after a period of normal use |
| Where the APK is signed | On GitHub, when a version tag is pushed | The build can be traced to the public code, and the password does not have to stay on the computer |
| Who publishes | The workflow prepares a draft release, a person publishes it | Nothing goes out before the APK has been tried on the tablet |
| History | Rewrite it before the repository goes public | The first commits contain a personal name in the old package name |

#### Order of work

1. **History.** Replace the old package name in every commit, on a copy, and compare the final files with the current ones: they must be identical. Commit hashes change. Rewriting is not enough on GitHub, because old commits stay reachable by hash. As the repository is private and has no users, delete it and create it again from the clean copy, after making a full backup.
2. **License.** Add `LICENSE`, and a page in Settings with the licenses of the font, the icons and the libraries, as those licenses require.
3. **Signing on GitHub.** Three secrets in an environment named `release`, available only to version tags: the key file, encoded as text, its password and its alias. The owner enters them. No other workflow can read them.
4. **Release workflow.** It starts when a tag such as `v0.1.0` is pushed, and it:
   - runs the tests;
   - stops if the tag differs from `versionName`;
   - builds the optimized APK and stops unless it is signed with the expected certificate, whose fingerprint is written in the workflow;
   - creates a draft release with `lumino-0.1.0.apk` and its SHA-256 checksum.

   Third-party actions are fixed to a commit, because this workflow can read the key.
5. **Presentation.** Four screenshots with sample profiles: a profile, the automation page, the settings and the quick settings list. The README opens with what the app does and how to install it. Building and signing move to `docs/BUILD.md`.
6. **Release notes.** What the app does, the supported tablet, the limitations, how to restore the lights before uninstalling, and the fingerprint of the certificate.
7. **Going public.** Search the whole history again for names, addresses, serial numbers and keys, then make the repository public and publish the release.

#### Tests

| # | Test | Expected result |
|---|---|---|
| 1 | Install the APK of the draft on a tablet without Lumino | The introduction starts and there are no profiles |
| 2 | Compare the certificate with the one of the local builds | Same fingerprint |
| 3 | Push a tag that differs from `versionName` | The workflow stops and creates nothing |
| 4 | Run the workflow without the secrets | It stops: it never publishes an APK signed with the debug key |
| 5 | Add the repository to Obtainium and install | It finds the APK by itself |
| 6 | Publish a second version and update from Obtainium | Profiles, links, permission and saved lights are kept |
| 7 | Reboot, screen off, a game started from scratch, one day of use | Automatic switching resumes as documented |

Test 7 completes the [tests of phase 3](#phase-3-tests). It does not block the release, but anything that does not work goes in the notes.

#### Developer verification

From 2027 Google plans to extend developer verification to every country. On certified tablets, apps from developers who are not registered will need ADB or a longer procedure to be installed. This also applies to APKs from GitHub.

There is a free account for hobbyists, limited to a small number of devices, and a full one that requires an identity check. The choice belongs to the owner and does not block the first release, but the README has to explain the procedure once it applies.

**Done when** Obtainium installs an update over the previous version and keeps the permission and profiles.

Switching by time, charging or headphones will be considered after phase 4.

## Risks

| Risk | Mitigation |
|---|---|
| Invalid code saved in the settings, crashing at every boot | Codes only from known values, format check before writing, read back afterwards |
| An update changes the format | Version check: the app does not write and says so |
| Light Strip overwrites the profile | Confirmed by test 7 when the Lighting mode screen is opened. From phase 2 Lumino reports it and lets the user apply the profile again or keep the change |
| Light Strip crashes on a color it does not list | Did not happen with red (test 6). Restoring from Lumino puts the original code back |
| REDMAGIC OS kills the background service | Confirmed when a game starts. Setting Background running to Allowed prevents it. Starting after an update needs the other two settings too, and after a reboot they are not enough |
| The manufacturer blocks `pm grant` for this permission | Test 2, with both Shizuku and ADB |
| Uninstalling with a profile active | The backup is lost, so restore first. Choosing a color in Light Strip also fixes it |

## Open decisions

1. **Activities and colors:** which ones to tell apart. It decides which checks come first; the design does not depend on it.
2. **Alerts:** whether profiles may also cover notifications, alarms and internet calls. Proposed: no.
3. **Release:** the license, the history and the developer account, in [phase 4](#phase-4-distribution).
4. **Choice by hand in a linked app:** proposed: it lasts until the app is left. The first idea was to pause automation until the user turns it back on, which is easy to forget.
5. **Apps without a link:** proposed: they show the main profile, the last one chosen by hand.
6. **Delay:** proposed: 2 seconds between checks. One second is quicker but doubles the work.
