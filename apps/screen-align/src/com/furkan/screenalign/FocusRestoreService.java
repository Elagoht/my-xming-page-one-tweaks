package com.furkan.screenalign;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import android.os.SystemClock;
import android.util.Log;

import java.io.IOException;

/** Returns the lens to the saved step once after boot, then stops. */
public final class FocusRestoreService extends Service {
    private static final String CHANNEL = "focus";
    private static final long SETTLE_MS = 15000;
    private boolean running;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL, getString(R.string.app_name), NotificationManager.IMPORTANCE_MIN));
        startForeground(1, new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.icon).setContentTitle(getString(R.string.restoring)).build());
        if (!running) {
            running = true;
            new Thread(this::restore, "focus-restore").start();
        }
        return START_NOT_STICKY;
    }

    private void restore() {
        try {
            SystemClock.sleep(SETTLE_MS);
            Lens.State state = new Lens(this, 60000).restore(SavedFocus.get(this));
            Log.i(AlignActivity.TAG, "Focus restored to step " + state.step + ", saved " + SavedFocus.get(this));
        } catch (IOException e) {
            Log.e(AlignActivity.TAG, "Focus not restored", e);
        } finally {
            stopSelf();
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
