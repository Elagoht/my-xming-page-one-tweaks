# App cleanup

Tried on one Xming Page One with Android 11. Take a backup with `scripts/backup.sh` first and remove apps **one at a time**.

## Factory apps removed without problems

Without root they are only removed for your user. The factory copy stays on disk, so this frees very little storage.

| Package | What it is |
|---|---|
| `fusion.android.tv.demo` | Shop demo mode |
| `com.android.printspooler` | Printing |
| `com.google.android.syncadapters.calendar` | Calendar sync |
| `com.google.android.feedback` | Google feedback |
| `com.google.android.apps.nbu.smartconnect.tv` | Mobile data saver |
| `com.google.android.marvin.talkback` | Screen reader. Keep it if anyone needs it |
| `com.netflix.ninja`, `com.google.android.youtube.tvmusic`, `com.google.android.play.games` | If you don't use them |
| `com.google.android.apps.tv.dreamx` | Google screensaver. Select another one first |

Remove:

```sh
adb -s $XMING_DEV shell pm uninstall --user 0 <package>
```

Undo:

```sh
adb -s $XMING_DEV shell cmd package install-existing --user 0 <package>
```

Apps you installed yourself are deleted completely. Getting them back takes the APK from the backup or the Play Store, and you have to sign in again.

## Leave alone

| Package | Why |
|---|---|
| `com.fengmi.*`, `com.mediatek.*` | Focus, keystone, light, remote and picture |
| `com.mediatek.wwtv.tvcenter` | HDMI inputs may depend on it |
| `com.google.android.tungsten.setupwraith` | Named after the setup wizard, but Google TV uses it |
| `com.google.android.katniss` | Microphone button and voice search |
| `com.google.android.gms`, `com.android.vending` | Google services and Play Store |
| `com.google.android.videos` | Film rentals |
| `com.android.dreams.basic` | Fallback screensaver |

## Limiting background work

```sh
adb -s $XMING_DEV shell cmd appops set <package> RUN_ANY_IN_BACKGROUND ignore
```

Use `default` instead of `ignore` to undo it. This did not stop YouTube from starting at boot.
