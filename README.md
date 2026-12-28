# Lumino

An Android app that changes the LEDs of the REDMAGIC Astra 2 tablet, with profiles tied to what you are doing. It also unlocks red, pink and orange: the firmware includes them, but Light Strip in Settings does not offer them.

It needs neither root nor an unlocked bootloader. It has no ads and does not collect data: it does not even ask for access to the internet.

![The page of a profile, with its color, its effect and a preview of the lights](docs/images/profiles.png)

![The automation page, with a profile for each app](docs/images/automation.png)

## Features

- **Profiles** with a color, an effect and the zones to light. Each one can also cover games, audio, charging and cooling.
- **Preview** in the app and, for five seconds, on the LEDs.
- **Automatic switching:** a profile is applied when an app opens, and the previous one returns when it is left.
- **Quick Settings tile** to switch profile from anywhere.
- **Original lights** saved before the first change and restored on request.
- **English and Italian.**

## Requirements

- REDMAGIC Astra 2 (device `PQ85P01`) running Android 16. On any other device the app writes nothing.
- [Shizuku](https://shizuku.rikka.app/) or a computer with ADB, only to grant the initial permission.

## Installation

1. Download the APK from [Releases](https://github.com/motzarello/Lumino/releases) and open it on the tablet. To receive updates, add `https://github.com/motzarello/Lumino` to [Obtainium](https://obtainium.imranr.dev/).
2. Install and start Shizuku.
3. Open Lumino and follow the introduction: the third step asks for the permission.

Without Shizuku, run this from a computer instead:

```
adb shell pm grant io.github.motzarello.lumino android.permission.WRITE_SECURE_SETTINGS
```

The permission survives a reboot. Shizuku is not needed afterwards.

Automatic switching needs two more steps, listed in the **Automation** page: usage access, and three settings of the tablet that keep Lumino running in the background.

**Before uninstalling**, choose **Settings > Restore original lights**. Otherwise the LEDs keep the last profile, and the saved copy is deleted with the app.

## Limitations

These come from the tablet, and an app cannot change them.

- **Few LEDs:** the logo appears to have five and the trail three. Single letters or segments cannot be controlled: a profile chooses one color and one effect from those in the firmware.
- **Colors on the trail:** the trail has a light blue base, which is the most likely reason why some colors do not match their name there. Red is dark, orange looks olive, and pink turns to violet. Azure, green, cyan and blue are the most faithful.
- **Same choice for both zones:** the logo and the trail can be lit separately, but not with two different colors or effects.
- **Precedence:** the system decides which situation controls the LEDs. Games, audio, charging and cooling override Light Play, unless the profile covers them.
- **Charging:** the system keeps the color of the profile but chooses the effect.

The preview in the app comes as close as possible to the real lights, but does not reproduce their colors exactly.

## Documentation

- [Build, signing and releases](docs/BUILD.md)
- [How the tablet's LEDs work](docs/LIGHT-STRIP.md)
- [Development plan](docs/PLAN.md)

## License

[GNU General Public License 3.0](LICENSE). The font, the icons and the libraries keep their own licenses, listed in the app under **Settings > Licenses**.

This is an unofficial project, not affiliated with REDMAGIC, nubia or ZTE.
