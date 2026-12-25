package com.furkan.sadeceses;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.database.ContentObserver;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

/** Remote button shortcuts. Selects a single Settings row, only for a few seconds after a request. */
public final class OneTapService extends AccessibilityService {
    private static final long TIMEOUT_MS = 6000;
    private static final long POLL_MS = 100;
    private static final long CLOSE_MS = 3000;
    /** Key code sent by the Netflix button (measured on the device). */
    private static final int KEY_NETFLIX = 265;
    /** The YouTube button arrives as Linux KEY_UNKNOWN (measured on the device). */
    private static final int SCAN_YOUTUBE = 240;
    private static final long LONG_PRESS_MS = 500;
    private static final String YOUTUBE = "com.google.android.youtube.tv";
    private static final String SPOTIFY = "com.spotify.tv.android";
    private static OneTapService instance;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private long deadline;
    private String label;
    /** True if this app turned the picture off, so a menu opened by the user is left alone. */
    private boolean tapped;

    /** Closes the menu left underneath, whichever button turned the picture back on. */
    private final ContentObserver pictureObserver = new ContentObserver(handler) {
        @Override
        public void onChange(boolean selfChange) {
            keepAwake(MainActivity.isPictureOff(OneTapService.this));
            if (tapped && !MainActivity.isPictureOff(OneTapService.this)) {
                tapped = false;
                deadline = SystemClock.uptimeMillis() + CLOSE_MS;
                handler.removeCallbacks(closeMenu);
                handler.postDelayed(closeMenu, POLL_MS);
            }
        }
    };

    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            if (tap()) {
                tapped = true;
                Log.i(MainActivity.TAG, "Picture off selected");
            } else if (SystemClock.uptimeMillis() < deadline) {
                handler.postDelayed(this, POLL_MS);
            } else {
                Log.w(MainActivity.TAG, "Row not found: " + label);
            }
        }
    };

    /** Closes the Power menu once the picture is back, which returns to the previous screen. */
    private final Runnable closeMenu = new Runnable() {
        @Override
        public void run() {
            if (!MainActivity.isPictureOff(OneTapService.this) && findRow() != null) {
                performGlobalAction(GLOBAL_ACTION_BACK);
                Log.i(MainActivity.TAG, "Picture on, menu closed");
            } else if (SystemClock.uptimeMillis() < deadline) {
                handler.postDelayed(this, POLL_MS);
            }
        }
    };

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        if (event.getScanCode() == SCAN_YOUTUBE) {
            onYouTubeKey(event);
            return true;
        }
        if (event.getKeyCode() != KEY_NETFLIX) {
            return false;
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            handler.post(toggle);
        }
        return true;
    }

    private boolean youTubeDown;
    private final Runnable openSpotify = new Runnable() {
        @Override
        public void run() {
            youTubeDown = false;
            open(SPOTIFY);
        }
    };

    private void onYouTubeKey(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (event.getRepeatCount() == 0) {
                Log.i(MainActivity.TAG, "YouTube button, code " + event.getKeyCode());
                youTubeDown = true;
                handler.removeCallbacks(openSpotify);
                handler.postDelayed(openSpotify, LONG_PRESS_MS);
            }
        } else if (youTubeDown) {
            youTubeDown = false;
            handler.removeCallbacks(openSpotify);
            if (!event.isCanceled()) {
                open(YOUTUBE);
            }
        }
    }

    private void open(String app) {
        Intent intent = getPackageManager().getLeanbackLaunchIntentForPackage(app);
        if (intent == null) {
            Log.w(MainActivity.TAG, "App not installed: " + app);
            return;
        }
        Log.i(MainActivity.TAG, "Opening " + app);
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    /** One-pixel window that keeps the screensaver from starting while the light is off. */
    private View awake;

    private void keepAwake(boolean on) {
        WindowManager windows = getSystemService(WindowManager.class);
        if (on && awake == null) {
            WindowManager.LayoutParams p = new WindowManager.LayoutParams(1, 1,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                    PixelFormat.TRANSLUCENT);
            View view = new View(this);
            windows.addView(view, p);
            awake = view;
        } else if (!on && awake != null) {
            windows.removeView(awake);
            awake = null;
        }
    }

    private final Runnable toggle = new Runnable() {
        @Override
        public void run() {
            togglePicture();
        }
    };

    private void togglePicture() {
        handler.removeCallbacks(poll);
        handler.removeCallbacks(closeMenu);
        if (MainActivity.isPictureOff(this)) {
            performGlobalAction(GLOBAL_ACTION_BACK);
        } else if (MainActivity.openPower(this)) {
            begin();
        }
    }

    static void requestTap() {
        OneTapService service = instance;
        if (service != null) {
            service.begin();
        }
    }

    private void begin() {
        label = findLabel();
        if (label == null) {
            return;
        }
        deadline = SystemClock.uptimeMillis() + TIMEOUT_MS;
        handler.removeCallbacks(poll);
        handler.postDelayed(poll, POLL_MS);
    }

    /** Reads the label from Settings, so the row is found in any system language. */
    private String findLabel() {
        try {
            Resources r = getPackageManager().getResourcesForApplication(MainActivity.SETTINGS);
            int id = r.getIdentifier("device_power_picture_off", "string", MainActivity.SETTINGS);
            return id == 0 ? null : r.getString(id);
        } catch (PackageManager.NameNotFoundException e) {
            Log.e(MainActivity.TAG, "Settings not found", e);
            return null;
        }
    }

    private boolean tap() {
        AccessibilityNodeInfo row = findRow();
        return row != null && row.performAction(AccessibilityNodeInfo.ACTION_CLICK);
    }

    private AccessibilityNodeInfo findRow() {
        if (label == null) {
            label = findLabel();
        }
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || !MainActivity.SETTINGS.contentEquals(String.valueOf(root.getPackageName())) || label == null) {
            return null;
        }
        for (AccessibilityNodeInfo node : root.findAccessibilityNodeInfosByText(label)) {
            if (!label.contentEquals(String.valueOf(node.getText()))) {
                continue;
            }
            for (AccessibilityNodeInfo n = node; n != null; n = n.getParent()) {
                if (n.isClickable()) {
                    return n;
                }
            }
        }
        return null;
    }

    @Override
    protected void onServiceConnected() {
        instance = this;
        getContentResolver().registerContentObserver(
                Settings.Global.getUriFor(MainActivity.KEY), false, pictureObserver);
    }

    @Override
    public boolean onUnbind(Intent intent) {
        handler.removeCallbacksAndMessages(null);
        keepAwake(false);
        getContentResolver().unregisterContentObserver(pictureObserver);
        instance = null;
        return super.onUnbind(intent);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
        handler.removeCallbacks(poll);
    }
}
