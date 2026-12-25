package com.furkan.sadeceses;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;

/** Opens the Power screen with the "Picture off" row selected, then closes itself. */
public final class MainActivity extends Activity {
    static final String TAG = "AudioOnly";
    static final String SETTINGS = "com.android.tv.settings";
    private static final String POWER = SETTINGS + ".partnercustomizer.power.PowerActivity";
    static final String KEY = "power_picture_off";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (openPower(this)) {
            OneTapService.requestTap();
        }
        finish();
    }

    static boolean openPower(Context context) {
        // CLEAR_TASK: a Power screen left open would ignore the requested row.
        Intent power = new Intent()
                .setClassName(SETTINGS, POWER)
                .putExtra(KEY, KEY)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        try {
            context.startActivity(power);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            Log.e(TAG, "Power screen could not be opened", e);
            Toast.makeText(context, "Power screen could not be opened", Toast.LENGTH_LONG).show();
            return false;
        }
    }

    static boolean isPictureOff(Context context) {
        return Settings.Global.getInt(context.getContentResolver(), KEY, 1) == 0;
    }
}
