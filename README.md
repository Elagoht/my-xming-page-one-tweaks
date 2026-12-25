# My Tweaks on Xming Page One

What I changed on my Formovie Xming Page One projector (Android TV 11): remapped remote buttons, music with the light off, a light screensaver, one screen for focus and keystone, fewer unneeded apps, and measurements of the results. No root, and every change has an undo step.

> Tested on my own projector only. Button codes, menu names and services are specific to this model.

## What is inside

| Part | What it does |
|---|---|
| [Audio Only](#audio-only) | Remote buttons, light off with music playing, screensaver |
| [Screen Align](#screen-align) | Focus and four-corner keystone with a test pattern |
| [App cleanup](docs/app-cleanup.md) | What can be removed and what to leave alone |
| [Measurements](docs/measurements.md) | Memory, volume button latency, temperature |
| [Projector services](docs/projector-services.md) | How the focus and keystone services behave |
| [Scripts](#scripts) | Backup, removal, restore, measurement |

## Audio Only

| Button | Press | Hold (0.5 s) |
|---|---|---|
| Netflix | Light off / on, music keeps playing | same |
| YouTube | YouTube | Spotify |

- **Light off** uses the projector's own option: Settings > System > Power & Energy > Power > Picture off. The app opens that menu and selects the row. The home screen icon does the same.
- **Screensaver:** dark sand, a clock and the date.
- **Privacy:** no internet permission. Only these two buttons are intercepted, and nothing is recorded.

## Screen Align

Shows circles, squares, fine lines and small text while you adjust the picture. Round circles mean the proportions are right; separate lines mean the focus is right.

| Button | Focus | Corner |
|---|---|---|
| Left / right | 2 steps | 1 pixel, 5 when held |
| Up / down | 10 steps | 1 pixel, 5 when held |
| OK | Save, go to the next item | Save, go to the next item |
| Back | Undo the unsaved change, or exit | same |
| Hold OK | Return to the state found on opening | same |

- An unsaved corner change is undone after 15 seconds without input, and also when you leave the app.
- Saving the focus also restores it after a restart. The lens first moves to its end stop, so the picture blurs for a moment.
- Keystone needs the projector's 4-point mode. In 8-point mode the app only adjusts focus.
- Don't run it together with another app that restores the focus at startup.

## Install

1. Download the APKs from this repository's **Releases** page, or [build them](#build).
2. On the projector, enable developer options and network debugging.
3. Connect and install:

```sh
export XMING_DEV=PROJECTOR_IP:5555
adb connect $XMING_DEV
adb -s $XMING_DEV install -r audio-only.apk
adb -s $XMING_DEV install -r screen-align.apk
```

Screen Align is ready. Audio Only needs two settings. Note the current values first:

```sh
adb -s $XMING_DEV shell settings get secure enabled_accessibility_services
adb -s $XMING_DEV shell settings get secure screensaver_components
```

Turn on the remote buttons. This replaces the list: if the first value was not `null`, append it after a `:`.

```sh
adb -s $XMING_DEV shell settings put secure enabled_accessibility_services com.furkan.sadeceses/com.furkan.sadeceses.OneTapService
adb -s $XMING_DEV shell settings put secure accessibility_enabled 1
```

Select the screensaver:

```sh
adb -s $XMING_DEV shell settings put secure screensaver_components com.furkan.sadeceses/.SandDream
```

Turn network debugging off when you are done.

### Uninstall

Write back the two values you noted (`settings delete secure <name>` if it was `null`), then:

```sh
adb -s $XMING_DEV uninstall com.furkan.sadeceses
adb -s $XMING_DEV uninstall com.furkan.screenalign
```

Uninstalling does not change the current focus or keystone.

## Build

Needs JDK 17 and an Android SDK with `platforms;android-30` and `build-tools;34.0.0`. There is no Gradle and there are no dependencies.

```sh
export ANDROID_HOME=/path/to/android/sdk
./build.sh audio-only
./build.sh screen-align
```

APKs are written to `build/`. The first build creates your own key in `signing/`. Back it up and never share it. An APK signed with a different key cannot update an installed one.

Pushing a tag such as `v1.0.0` builds both apps on GitHub and publishes a release. It needs the repository secrets `SIGNING_KEY_B64` (the base64 of `key.jks`) and `SIGNING_PASS`.

## Scripts

They need `adb` in your `PATH` and `XMING_DEV` set as above.

| Script | What it does |
|---|---|
| `scripts/backup.sh` | Saves package lists, settings and the APKs of installed apps. App sign-ins are not included |
| `scripts/remove-apps.sh backup/<date> <package>...` | Removes or disables apps one at a time and writes down the undo command |
| `scripts/restore.sh backup/<date>` | Previews how to return packages to the backup; `--apply` runs it. `--apply` has not been tested on a real projector |
| `scripts/volume-test.sh <label> [seconds]`, `scripts/volume-report.py <label>` | Measure volume button latency |
| `scripts/watch-audio-only.sh` | Watches playback and temperature while the light is off |

`backup/` and `audit/` can contain serial numbers and account data, so Git ignores them.

## Disclaimer

Not affiliated with Formovie, Xming, Netflix, YouTube, Google or Spotify. Use at your own risk.

Code and images are under the [MIT license](LICENSE). The sand image is generated by `tools/Sand.java`.
