package com.furkan.screenalign;

import android.app.Activity;
import android.graphics.Point;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;

import java.io.IOException;
import java.util.Arrays;

/**
 * One screen for focus and four-corner keystone. OK keeps the current change and selects the next item,
 * Back undoes an unconfirmed change or exits, holding OK returns to the state found on opening.
 */
public final class AlignActivity extends Activity {
    static final String TAG = "ScreenAlign";
    private static final int FOCUS = 0;
    private static final int[] CORNER_ORDER = {
            Keystone.TOP_LEFT, Keystone.TOP_RIGHT, Keystone.BOTTOM_RIGHT, Keystone.BOTTOM_LEFT};
    private static final String[] TITLES = {
            "Focus", "Top left corner", "Top right corner", "Bottom right corner", "Bottom left corner"};
    private static final int REVERT_SECONDS = 15;

    private interface Job {
        void run() throws IOException;
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    private HandlerThread thread;
    private Handler worker;
    private PatternView pattern;
    private Lens lens;
    private Keystone keystone;
    private String message = "Connecting…";
    private int item = FOCUS;
    private int secondsLeft;
    private boolean longPress;
    /** Main-thread flag: one hardware job at a time, extra key repeats are dropped. */
    private boolean busy;

    private Lens.State focusNow;
    private int focusKept;
    private int focusOpened;
    private Point[] cornersNow;
    private Point[] cornersKept;
    private Point[] cornersOpened;

    private final Runnable countdown = new Runnable() {
        @Override
        public void run() {
            if (!cornersChanged()) {
                return;
            }
            if (--secondsLeft <= 0) {
                if (busy) {
                    secondsLeft = 1;
                    main.postDelayed(this, 300);
                    return;
                }
                revert("Not confirmed, change undone");
                return;
            }
            render();
            main.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        pattern = new PatternView(this);
        pattern.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        setContentView(pattern);
        thread = new HandlerThread("projector");
        thread.start();
        worker = new Handler(thread.getLooper());
        render();
    }

    /** Reads fresh values every time, because they may have changed in the projector's own menu. */
    @Override
    protected void onStart() {
        super.onStart();
        item = FOCUS;
        submit("Connecting…", () -> {
            StringBuilder problems = new StringBuilder();
            Lens newLens = null;
            Lens.State newFocus = null;
            Keystone newKeystone = null;
            Point[] newCorners = null;
            try {
                newLens = new Lens(this, 5000);
                newFocus = newLens.state();
            } catch (IOException e) {
                Log.e(TAG, "Focus", e);
                newLens = null;
                problems.append("Focus: ").append(e.getMessage());
            }
            try {
                newKeystone = new Keystone(this);
                newCorners = newKeystone.read();
                Log.i(TAG, "Opened with " + Arrays.toString(newCorners));
            } catch (IOException e) {
                Log.e(TAG, "Keystone", e);
                newKeystone = null;
                problems.append(problems.length() > 0 ? " · " : "").append(e.getMessage());
            }
            Lens l = newLens;
            Lens.State f = newFocus;
            Keystone k = newKeystone;
            Point[] corners = newCorners;
            main.post(() -> {
                lens = l;
                focusNow = f;
                if (f != null) {
                    focusKept = f.step;
                    focusOpened = f.step;
                }
                keystone = k;
                if (corners != null) {
                    cornersNow = corners;
                    cornersKept = Keystone.copy(corners);
                    cornersOpened = Keystone.copy(corners);
                }
                message = problems.toString();
                render();
            });
        });
    }

    @Override
    protected void onStop() {
        main.removeCallbacks(countdown);
        // Runs after any job in progress and compares with the real state, not with what the screen last showed.
        Keystone k = keystone;
        Point[] kept = cornersKept == null ? null : Keystone.copy(cornersKept);
        if (k != null && kept != null) {
            worker.post(() -> {
                try {
                    if (!Keystone.same(kept, k.read())) {
                        k.write(kept);
                        Log.i(TAG, "Unconfirmed keystone undone on exit");
                    }
                } catch (IOException e) {
                    Log.e(TAG, "Undo on exit", e);
                }
            });
        }
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        thread.quitSafely();
        super.onDestroy();
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent event) {
        boolean held = event.getRepeatCount() > 0;
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                move(-1, 0, held);
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                move(1, 0, held);
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
                move(0, -1, held);
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                move(0, 1, held);
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                if (!held) {
                    longPress = false;
                    event.startTracking();
                }
                return true;
            default:
                return super.onKeyDown(code, event);
        }
    }

    @Override
    public boolean onKeyLongPress(int code, KeyEvent event) {
        if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) {
            longPress = true;
            undoAll();
            return true;
        }
        return super.onKeyLongPress(code, event);
    }

    @Override
    public boolean onKeyUp(int code, KeyEvent event) {
        if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) {
            if (!longPress && !event.isCanceled()) {
                keepAndNext();
            }
            return true;
        }
        return super.onKeyUp(code, event);
    }

    @Override
    public void onBackPressed() {
        if (busy) {
            return;
        }
        if (cornersChanged() || focusChanged()) {
            revert("Change undone");
        } else {
            finish();
        }
    }

    private boolean focusChanged() {
        return focusNow != null && focusNow.step != focusKept;
    }

    private boolean cornersChanged() {
        return cornersNow != null && !Keystone.same(cornersNow, cornersKept);
    }

    private void move(int right, int down, boolean held) {
        if (busy) {
            return;
        }
        if (item == FOCUS) {
            if (lens != null && focusNow != null) {
                int step = right * 2 - down * 10;
                moveLens(focusNow.step + step, "");
            }
            return;
        }
        if (keystone == null) {
            return;
        }
        int pixels = held ? 5 : 1;
        Point[] next = Keystone.moved(cornersNow, CORNER_ORDER[item - 1], right * pixels, down * pixels);
        if (!Keystone.same(next, cornersNow)) {
            writeCorners(next, "");
        }
    }

    private void moveLens(int target, String done) {
        Lens l = lens;
        submit(null, () -> {
            Lens.State state = l.moveTo(target);
            main.post(() -> {
                focusNow = state;
                message = done;
                render();
            });
        });
    }

    private void writeCorners(Point[] next, String done) {
        Keystone k = keystone;
        Point[] before = Keystone.copy(cornersNow);
        submit(null, () -> {
            try {
                k.write(next);
            } catch (IOException e) {
                k.write(before);
                throw e;
            }
            main.post(() -> {
                cornersNow = next;
                message = done;
                main.removeCallbacks(countdown);
                if (cornersChanged()) {
                    secondsLeft = REVERT_SECONDS;
                    main.postDelayed(countdown, 1000);
                }
                render();
            });
        });
    }

    private void keepAndNext() {
        if (busy) {
            return;
        }
        message = "";
        if (item == FOCUS && focusNow != null) {
            if (focusNow.atEnd) {
                message = "Lens is at its end stop, move up before saving";
                render();
                return;
            }
            focusKept = focusNow.step;
            SavedFocus.set(this, focusKept);
            message = "Focus saved";
        } else if (cornersChanged()) {
            cornersKept = Keystone.copy(cornersNow);
            main.removeCallbacks(countdown);
            Log.i(TAG, "Kept " + Arrays.toString(cornersKept));
            message = "Corner saved";
        }
        item = (item + 1) % TITLES.length;
        render();
    }

    private void revert(String done) {
        main.removeCallbacks(countdown);
        if (cornersChanged()) {
            writeCorners(Keystone.copy(cornersKept), done);
        } else if (focusChanged()) {
            moveLens(focusKept, done);
        }
    }

    private void undoAll() {
        if (busy) {
            return;
        }
        main.removeCallbacks(countdown);
        if (cornersOpened != null) {
            cornersKept = Keystone.copy(cornersOpened);
        }
        if (focusNow != null) {
            focusKept = focusOpened;
            if (SavedFocus.exists(this)) {
                SavedFocus.set(this, focusOpened);
            }
        }
        Lens l = lens;
        Keystone k = keystone;
        Point[] corners = cornersOpened == null ? null : Keystone.copy(cornersOpened);
        int step = focusOpened;
        submit("Restoring…", () -> {
            if (k != null && corners != null) {
                k.write(corners);
            }
            Lens.State state = l == null ? null : l.moveTo(step);
            main.post(() -> {
                cornersNow = corners;
                focusNow = state;
                message = "Back to the state found on opening";
                render();
            });
        });
    }

    private void submit(String progress, Job job) {
        busy = true;
        if (progress != null) {
            message = progress;
            render();
        }
        worker.post(() -> {
            String error = null;
            try {
                job.run();
            } catch (IOException e) {
                Log.e(TAG, "Projector", e);
                error = e.getMessage();
            }
            String shown = error;
            main.post(() -> {
                busy = false;
                if (shown != null) {
                    message = shown;
                    render();
                }
            });
        });
    }

    private void render() {
        StringBuilder detail = new StringBuilder();
        String help;
        int corner = -1;
        if (item == FOCUS) {
            detail.append(focusNow == null ? "Not available" : "Step " + focusNow.step);
            help = "◀ ▶ fine    ▲ ▼ coarse    OK save and next\nBack undo or exit    Hold OK: undo everything";
        } else {
            corner = CORNER_ORDER[item - 1];
            if (keystone == null || cornersNow == null) {
                detail.append("Not available");
            } else {
                detail.append(cornersNow[corner].x).append(" × ").append(cornersNow[corner].y).append(" px");
            }
            help = "Arrows move, hold for bigger steps    OK save and next\nBack undo or exit    Hold OK: undo everything";
        }
        if (cornersChanged()) {
            detail.append("  ·  OK to keep, undo in ").append(secondsLeft).append(" s");
        } else if (!message.isEmpty()) {
            detail.append("  ·  ").append(message);
        }
        pattern.show(corner, (item + 1) + "/" + TITLES.length + "  " + TITLES[item], detail.toString(), help);
    }
}
