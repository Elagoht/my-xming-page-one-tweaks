package com.furkan.screenalign;

import android.content.Context;
import android.graphics.Point;

import java.io.IOException;

/**
 * Four-corner keystone. Each corner is stored as its inward distance from its own screen corner,
 * in pixels: x from the left or right edge, y from the top or bottom edge.
 */
final class Keystone {
    static final int TOP_LEFT = 0;
    static final int TOP_RIGHT = 1;
    static final int BOTTOM_LEFT = 2;
    static final int BOTTOM_RIGHT = 3;
    static final int CORNERS = 4;

    private static final int WIDTH = 1920;
    private static final int HEIGHT = 1080;
    private static final int MAX_X = 480;
    private static final int MAX_Y = 300;
    private static final int SET_POINTS = 1;
    private static final int GET_POINTS = 2;
    private static final int IS_RESET = 4;
    /** The service always transfers eight points; in four-point mode only the first four are meaningful. */
    private static final int WIRE_POINTS = 8;

    private final ProjectorService service;

    Keystone(Context context) throws IOException {
        service = ProjectorService.connect(context, "KeystoneService", 5000);
    }

    /** Reads the corners and refuses anything that does not look like a valid four-point state. */
    Point[] read() throws IOException {
        Point[] wire = service.call(GET_POINTS, in -> { }, out -> out.createTypedArray(Point.CREATOR));
        if (wire == null || wire.length != WIRE_POINTS) {
            throw new IOException("Unexpected keystone data");
        }
        boolean allZero = true;
        boolean tailValid = true;
        boolean tailZero = true;
        Point[] corners = new Point[CORNERS];
        for (int i = 0; i < WIRE_POINTS; i++) {
            Point p = wire[i];
            boolean valid = p != null && p.x >= 0 && p.x <= WIDTH && p.y >= 0 && p.y <= HEIGHT;
            if (i < CORNERS) {
                if (!valid) {
                    throw new IOException("Keystone values out of range");
                }
                corners[i] = new Point(p);
                allZero &= p.x == 0 && p.y == 0;
            } else {
                tailValid &= valid;
                tailZero &= p != null && p.x == 0 && p.y == 0;
            }
        }
        if (tailValid && !tailZero) {
            throw new IOException("8-point mode is active. Switch to 4-point mode in the projector's keystone menu");
        }
        // A failed read is also reported as zeros, so only trust zeros when the service confirms a reset state.
        if (allZero && service.call(IS_RESET, in -> { }, out -> out.readInt()) == 0) {
            throw new IOException("Keystone could not be read");
        }
        return corners;
    }

    /** Writes the corners and verifies them, because the service reports success even when it fails. */
    void write(Point[] corners) throws IOException {
        Point[] wire = new Point[WIRE_POINTS];
        for (int i = 0; i < WIRE_POINTS; i++) {
            wire[i] = i < CORNERS ? toScreen(i, corners[i]) : new Point();
        }
        service.call(SET_POINTS, in -> in.writeTypedArray(wire, 0), out -> out.readInt());
        if (!same(corners, read())) {
            throw new IOException("Outside the projector's keystone limits");
        }
    }

    /** The service reads corners as inward distances but expects absolute screen positions when writing. */
    private static Point toScreen(int corner, Point inward) {
        return new Point(isLeft(corner) ? inward.x : WIDTH - inward.x, isTop(corner) ? inward.y : HEIGHT - inward.y);
    }

    private static boolean isLeft(int corner) {
        return corner == TOP_LEFT || corner == BOTTOM_LEFT;
    }

    private static boolean isTop(int corner) {
        return corner == TOP_LEFT || corner == TOP_RIGHT;
    }

    /** Moves one corner in screen directions and keeps it within a conservative range. */
    static Point[] moved(Point[] corners, int corner, int right, int down) {
        Point[] next = copy(corners);
        Point p = next[corner];
        p.x = clamp(p.x + (isLeft(corner) ? right : -right), Math.max(MAX_X, p.x));
        p.y = clamp(p.y + (isTop(corner) ? down : -down), Math.max(MAX_Y, p.y));
        return next;
    }

    private static int clamp(int value, int max) {
        return Math.max(0, Math.min(max, value));
    }

    static Point[] copy(Point[] corners) {
        Point[] copy = new Point[corners.length];
        for (int i = 0; i < corners.length; i++) {
            copy[i] = new Point(corners[i]);
        }
        return copy;
    }

    static boolean same(Point[] a, Point[] b) {
        return java.util.Arrays.equals(a, b);
    }
}
