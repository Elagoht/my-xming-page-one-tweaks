package com.furkan.sadeceses;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.Typeface;
import android.service.dreams.DreamService;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Lightweight screensaver: one still image, a dim clock and the date. No animation, no network. */
public final class SandDream extends DreamService {
    private TextView date;
    private final BroadcastReceiver tick = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            showDate();
        }
    };

    private void showDate() {
        date.setText(new SimpleDateFormat("EEEE, d MMMM yyyy", Locale.ENGLISH).format(new Date()));
    }

    @Override
    public void onDetachedFromWindow() {
        unregisterReceiver(tick);
        super.onDetachedFromWindow();
    }

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);

        FrameLayout root = new FrameLayout(this);
        ImageView image = new ImageView(this);
        image.setImageResource(R.drawable.sand);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(image, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        TextClock clock = new TextClock(this);
        clock.setFormat12Hour("HH:mm");
        clock.setFormat24Hour("HH:mm");
        clock.setTextSize(44);
        clock.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        clock.setTextColor(Color.argb(150, 255, 255, 255));
        FrameLayout.LayoutParams place = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.END);
        int margin = Math.round(48 * getResources().getDisplayMetrics().density);
        place.setMargins(margin, margin, margin, margin);

        date = new TextView(this);
        date.setTextSize(16);
        date.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        date.setTextColor(Color.argb(150, 255, 255, 255));

        LinearLayout corner = new LinearLayout(this);
        corner.setOrientation(LinearLayout.VERTICAL);
        corner.setGravity(Gravity.END);
        corner.addView(clock, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        corner.addView(date, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        root.addView(corner, place);
        setContentView(root);

        showDate();
        IntentFilter changes = new IntentFilter(Intent.ACTION_TIME_TICK);
        changes.addAction(Intent.ACTION_TIME_CHANGED);
        changes.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(tick, changes);
    }
}
