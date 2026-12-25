package com.furkan.screenalign;

import android.content.Context;
import android.content.SharedPreferences;

/** Focus step to return to after a restart. Nothing happens at boot until one is saved. */
final class SavedFocus {
    private static final String STEP = "step";

    private SavedFocus() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("focus", Context.MODE_PRIVATE);
    }

    static boolean exists(Context context) {
        return prefs(context).contains(STEP);
    }

    static int get(Context context) {
        return prefs(context).getInt(STEP, 0);
    }

    static void set(Context context, int step) {
        prefs(context).edit().putInt(STEP, step).apply();
    }
}
