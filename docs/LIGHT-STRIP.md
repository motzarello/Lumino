# How the tablet's LEDs work

Notes on the REDMAGIC Astra 2 (model `NP06J`, device `PQ85P01`), firmware `REDMAGICOS11.5.15MR_NP06J_EU`, Android 16. A system update may change any of this.

Each finding states where it comes from:

- **Tested:** observed on the tablet.
- **Read:** taken from the system code, not yet confirmed by a test.

## Path of a color

1. Light Strip in Settings (package `cn.nubia.colorfullight`) saves the configuration in `Settings.Global`. *Read*
2. The system service `ColorfulLightService` watches those keys and picks the scene to show. *Read*
3. The `aw22xxx` driver receives a code and loads a ready-made effect file from the firmware, such as `aw_cfg2_1.bin`. *Tested*

Writing the configuration and the `COLOR` switch from an app changes the LEDs right away, and the change survives a reboot. *Tested*

Only a code travels along this path, never an RGB value. If the matching file is missing, the LEDs stay off. *Tested*

## Custom colors

The limit applies to the path available without root, not necessarily to the driver or the chip.

**Without root**

- The `shell` user, which ADB and Shizuku run as, cannot read `/sys/class/leds`: SELinux blocks it. *Tested*
- Android's lights service rejects outside requests for system lights. For these LEDs, the "color" field also carries the effect code instead of an RGB value. *Read*
- Direct access to the `android.hardware.light` component from `shell` has not been tested.

**With root**

- In the `aw22xxx` drivers published for other REDMAGIC models, the `reg` file writes directly to the chip registers and `rgb` accepts a color value. Free color control is therefore plausible here too.
- The Astra 2 driver is different: its `rgb` receives zone, effect and color (*Tested*). Whether `reg` exists is unknown, because the source has not been examined.

## Code format

`01_02002001` = zones `01` and `02`, effect `002`, color `001`.

| Part | Values |
|---|---|
| Zone | `01` logo, `02` cooling trail, `01_02` both |
| Effect | `002` steady, `003` breathe, `004` flash, `006` flow, `007` wave, `008` echo, `009` jump, `00a` strobe, `00c` mecha |
| Color | see the table below |

A configuration applies the same effect and the same color to every zone it lists.

| Color | In Light Strip | Result with steady light |
|---|---|---|
| `001` red | no | On, the best of the hidden colors |
| `002` pink | no | On, dim and with halos. Violet on the trail |
| `003` orange | no | On, close to salmon. Olive on the trail |
| `004` azure | yes | On, close to white on the logo |
| `005` green | yes | On |
| `006` cyan | yes | On |
| `007` blue | yes | On |
| `008` purple | yes | On |
| `009`, `00b` | no | Off: the effect file is missing |
| `101` multicolor | no | On, split into areas |
| `102`-`108` multicolor | no | On, a different color for each LED |
| `201` random | yes | Cycles through colors `004` to `008`. The system sends them one at a time, about ten seconds each |

Red, pink and orange also work with the 8 other effects: the driver loads the effect file for both zones. With color `009`, used as a control, it does not. *Tested* through the driver log.

The multicolor codes were tried one by one with the same 8 effects. The driver loads the files of both zones for 58 combinations out of 64. The other six are flow (`006`) with `103`-`108`: the firmware has the file of the logo, but not the one of the trail. *Tested* through the driver log. How each LED is colored during these effects has not been filmed: the preview in Lumino uses the colors of the steady light.

The trail has a light blue physical base, visible even when the LEDs are off. This is the most likely reason why red, pink and orange look worse, but it is not confirmed.

The effects were filmed one by one with color `007`, at 30 frames per second, and compared with the driver log:

- The logo behaves as five LEDs in a row, and the trail as three near the start of the line. The liquid carries their light to the coil, which lights up almost evenly.
- The bubbles in the liquid show the color of the LED. The liquid around them removes most of the red.
- The two zones repeat on their own, often with different lengths.

| Effect | Logo cycle | Trail cycle | What it does |
|---|---|---|---|
| `003` breathe | 3.2 s | 3.2 s | Fades in, stays on, fades out, then about 0.7 s of dark |
| `004` flash | 1.05 s | 1.05 s | Fades in and out, almost without a pause |
| `006` flow | 3.0 s | 2.6 s | One LED after the other, to the end and back |
| `007` wave | 1.6 s | 1.1 s | From the middle outwards, then off at once |
| `008` echo | 1.8 s | 1.2 s | From the middle outwards, then back |
| `009` jump | 1.4 s | 0.8 s | One LED at a time, skipping the next: 1, 3, 5, 2, 4 |
| `00a` strobe | 0.58 s | 0.58 s | Three quick flashes, then a pause |
| `00c` mecha | 4.7 s | 4.7 s | Flow once, then three groups of strobe |

Times are approximate. The preview in Lumino uses them.

Opening Lighting mode in Light Strip puts back the codes of **every** scene, not only `COLOR`, without touching anything. It also replaced purple, one of its own colors, so Light Strip most likely keeps its own copy of the codes and writes it back. The first Light Strip screen changes nothing. *Tested*

Light Strip lists Random and colors `004` to `008` for all 9 effects. It also lists an effect `001`, which has not been examined and which Lumino does not use. *Read*

**Warning:** the service converts the code to a number without handling errors. A malformed code can crash `system_server` and, if it is saved in the settings, the crash may repeat at every boot. *Read*

## `Settings.Global` keys

| Key | Contents |
|---|---|
| `lighting_scene_config_json` | Configuration of all scenes, version 6 |
| `led_light_dazzling_enable` | Switch for Lighting mode (`COLOR`), called Light Play in the quick settings. The other scenes take precedence over it: with cooling on, the LEDs show `COOL`, then `COLOR` again |
| `switch_main_lamp_enable` | Main switch for all lights |
| `lighting_config_game` | Code of the game scene |
| `nubia_db_game_keys` | One bit for each function of the games. The lights look only at bit `16`, and a key that was never set counts as on. *Read* During a game another bit turns on: `17` instead of `16`. Light Strip changes the key first, then `enable` in the JSON. *Tested* |
| `lighting_night_mode_config_json` | Night mode, with `enable`, `startTime` and `endTime`. It was never set on the tablet used for the tests, and what it does to the LEDs has not been examined. *Read* |

At boot, the service takes the game scene code from `lighting_config_game` and ignores the one in the JSON. To change it permanently, update both. *Read*

## Scene priority

When several scenes are active, the service shows the one with the highest priority. *Read*

| Priority | Scene |
|---|---|
| 9 | `TALKING`, internet calls |
| 8 | `CALLS`, phone calls |
| 7 | `ALARM`, alarm clock |
| 6 | `GAME_HIGH`, game highlights |
| 5 | `GAME`, gaming |
| 4 | `SOUND`, audio and video playback |
| 3 | `MISS`, notifications |
| 2 | `CHARGE`, charging |
| 1 | `COOL`, cooling |
| 0 | `COLOR`, Lighting mode |

- The saved configuration contains 8 of these scenes: `CALLS` and `GAME_HIGH` are missing. *Tested*
- `SOUND`, `CHARGE`, `COOL` and `GAME` accept other codes, hidden colors included. `SOUND` was also changed while active, and the LEDs followed right away. *Tested*
- Disabling `SOUND` during playback turns the LEDs off if `COLOR` is off too. *Tested*
- A code written to both `GAME` and `lighting_config_game` survives a reboot. *Tested*
- DroidDeck (`com.droiddeck.launcher`) triggers the `GAME` scene. *Tested*
- During a game, only scenes with priority 5 or higher count.
- While charging, the system keeps the color but forces the effect: breathe while charging, steady at 100%.
- If the light-saving option is on, the LEDs turn off below 20% battery.
