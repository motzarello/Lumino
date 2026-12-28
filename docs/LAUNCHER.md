# REDMAGIC launcher comes back after a reboot

Not related to the LEDs or to Lumino. Found while testing on the REDMAGIC Astra 2, firmware `REDMAGICOS11.5.15MR_NP06J_EU`, with Smart Launcher as the default launcher and gesture navigation.

## Problem

After a reboot, the Home gesture may open the REDMAGIC launcher, even though another launcher is still the default. Leaving an app with Back after going through recent apps does the same.

## Cause

The REDMAGIC launcher (`com.zte.mifavor.launcher`) also handles gestures and recent apps, whichever launcher is the default. It looks up the default launcher when it starts and again when the choice changes.

The system log of 28 December 2026 shows this sequence:

| Time | Event |
|---|---|
| 11:02:35 | At boot, the lookup returns no default launcher (`defaultHome: null`) |
| 11:02:39 | After unlocking, the system correctly opens Smart Launcher |
| 11:03:00 | The Home gesture opens the REDMAGIC launcher |
| 11:03:11-14 | The user selects the REDMAGIC launcher and then Smart Launcher again. The lookup now returns Smart Launcher |
| 11:03:23 onwards | The Home gesture opens Smart Launcher |

The lookup runs too early, before the tablet is unlocked and Smart Launcher is available. In two more reboots on 29 December 2026 it came back empty about 7 and 8 seconds before the unlock was complete, and it was not repeated.

## Workaround

After each reboot, in the default apps settings, select the REDMAGIC launcher as the Home app and then the preferred one again.

## Fix

Once the tablet is unlocked, restart only the REDMAGIC launcher, as the `shell` user:

```
adb shell am force-stop com.zte.mifavor.launcher
```

The system starts it again within a second, and this time the lookup finds the default launcher. The default launcher itself does not change. The fix lasts until the next reboot.

Tested on 29 December 2026:

| Test | Result |
|---|---|
| Home gesture after a reboot, before the fix | Opens the REDMAGIC launcher, 2 times out of 2 |
| Set the default launcher again with `cmd role add-role-holder` or `cmd package set-home-activity` | No effect |
| Home gesture after the fix | Opens Smart Launcher, 2 times out of 2, and 3 out of 3 after another reboot |
| Back from an app opened after recent apps, with the fix | Goes to recent apps, then to Smart Launcher |

To read the result of the lookup, see `homeIntent` in `adb shell dumpsys activity service com.zte.mifavor.launcher/com.android.quickstep.TouchInteractionService`.

## Idea for a separate project

Run the fix automatically after each reboot.

- **What runs the command:** a regular app cannot stop another one. Shizuku can, but it stops at every reboot, and so does wireless debugging, which it needs to start again.
- **What starts it:** REDMAGIC OS did not deliver the boot message to Shizuku (`autolaunch policy`). The test app of Lumino did not receive it either, even with every setting allowed.
- **To try first:** a service that the system itself starts after the unlock, such as an accessibility service. The installed version of Shizuku appears to include one for this purpose. Not tested.
- **Without Shizuku:** a small Home app, available before the unlock, that opens the preferred launcher. The first lookup would find it. Not tested.
