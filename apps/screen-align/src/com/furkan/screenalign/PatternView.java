package com.furkan.screenalign;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

/** Test pattern drawn in physical pixels: squares and circle for shape, fine lines and text for focus. */
final class PatternView extends View {
    private static final int CELL = 120;
    private static final int ACCENT = Color.rgb(255, 180, 84);
    private final Paint paint = new Paint();
    private int corner = -1;
    private String title = "";
    private String detail = "";
    private String help = "";

    PatternView(Context context) {
        super(context);
    }

    void show(int selectedCorner, String newTitle, String newDetail, String newHelp) {
        corner = selectedCorner;
        title = newTitle;
        detail = newDetail;
        help = newHelp;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        c.drawColor(Color.BLACK);
        paint.setAntiAlias(false);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(70, 70, 70));
        for (int x = w / 2 % CELL; x < w; x += CELL) {
            c.drawRect(x, 0, x + 1, h, paint);
        }
        for (int y = h / 2 % CELL; y < h; y += CELL) {
            c.drawRect(0, y, w, y + 1, paint);
        }
        paint.setColor(Color.WHITE);
        c.drawRect(0, 0, w, 3, paint);
        c.drawRect(0, h - 3, w, h, paint);
        c.drawRect(0, 0, 3, h, paint);
        c.drawRect(w - 3, 0, w, h, paint);

        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3);
        c.drawCircle(w / 2f, h / 2f, 420, paint);
        c.drawCircle(w / 2f, h / 2f, 240, paint);
        for (int i = 0; i < 4; i++) {
            c.drawCircle(i % 2 == 0 ? 180 : w - 180, i < 2 ? 180 : h - 180, 120, paint);
        }

        target(c, w / 2, h / 2 - 60);
        for (int i = 0; i < 4; i++) {
            target(c, i % 2 == 0 ? 180 : w - 180, i < 2 ? 180 : h - 180);
        }
        if (corner >= 0) {
            boolean left = corner % 2 == 0;
            boolean top = corner < 2;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(ACCENT);
            c.drawRect(left ? 0 : w - 260, top ? 0 : h - 16, left ? 260 : w, top ? 16 : h, paint);
            c.drawRect(left ? 0 : w - 16, top ? 0 : h - 260, left ? 16 : w, top ? 260 : h, paint);
        }
        panel(c, w / 2f, h / 2f + 40);
    }

    /** One- and two-pixel line pairs plus small text: they merge into grey when out of focus. */
    private void target(Canvas c, int cx, int cy) {
        paint.setStyle(Paint.Style.FILL);
        paint.setAntiAlias(false);
        paint.setColor(Color.BLACK);
        c.drawRect(cx - 82, cy - 46, cx + 82, cy + 46, paint);
        paint.setColor(Color.WHITE);
        for (int i = 0; i < 36; i += 2) {
            c.drawRect(cx - 78 + i, cy - 40, cx - 77 + i, cy - 4, paint);
            c.drawRect(cx - 38, cy - 40 + i, cx - 2, cy - 39 + i, paint);
        }
        for (int i = 0; i < 36; i += 4) {
            c.drawRect(cx + 2 + i, cy - 40, cx + 4 + i, cy - 4, paint);
            c.drawRect(cx + 42, cy - 40 + i, cx + 78, cy - 38 + i, paint);
        }
        paint.setAntiAlias(true);
        paint.setTypeface(Typeface.DEFAULT);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(20);
        c.drawText("Sharp text 0123", cx, cy + 18, paint);
        paint.setTextSize(13);
        c.drawText("Smaller text 456789", cx, cy + 38, paint);
    }

    private void panel(Canvas c, float cx, float top) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.BLACK);
        c.drawRect(cx - 400, top, cx + 400, top + 196, paint);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setColor(ACCENT);
        paint.setTextSize(44);
        c.drawText(title, cx, top + 50, paint);
        paint.setTypeface(Typeface.DEFAULT);
        paint.setColor(Color.WHITE);
        paint.setTextSize(30);
        c.drawText(detail, cx, top + 96, paint);
        paint.setColor(Color.rgb(190, 190, 190));
        paint.setTextSize(24);
        String[] lines = help.split("\n");
        for (int i = 0; i < lines.length; i++) {
            c.drawText(lines[i], cx, top + 140 + i * 34, paint);
        }
    }
}
