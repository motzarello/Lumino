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

The lookup probably runs too early, before the tablet is unlocked and Smart Launcher is available. This part is an inference; the empty result is in the log.

After the new selection, recent apps also open in a separate screen (`RecentsActivity`) instead of inside the REDMAGIC launcher. This should fix the Back case too, but it has not been tested.

## Workaround

After each reboot, in the default apps settings, select the REDMAGIC launcher as the Home app and then the preferred one again.

## Idea for a separate project

Repeat the selection automatically after each reboot, once the tablet is unlocked.

- A regular app cannot change the default launcher by itself. The `shell` user can, through ADB or Shizuku, with `cmd role`.
- Shizuku started over ADB must itself be restarted after every reboot, which removes much of the benefit. This is the main problem to solve.
- To try first: whether restarting only the REDMAGIC launcher after unlocking is enough to repeat the lookup.

None of this has been tested.
