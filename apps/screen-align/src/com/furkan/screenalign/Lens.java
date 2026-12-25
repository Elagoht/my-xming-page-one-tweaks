package com.furkan.screenalign;

import android.content.Context;
import android.os.SystemClock;

import java.io.IOException;

/** Focus motor. All moves are blocking; call from a worker thread. */
final class Lens {
    static final class State {
        final int step;
        final boolean atEnd;

        State(int step, boolean atEnd) {
            this.step = step;
            this.atEnd = atEnd;
        }
    }

    private static final int MIN = -100;
    private static final int MAX = 600;
    private static final int CONFIGURE = 2;
    private static final int START = 3;
    private static final int GET_STATE = 10;
    private static final int DOWN = 0;
    private static final int UP = 1;
    private static final long BUSY_WAIT_MS = 200;
    private static final int BUSY_TRIES = 25;
    /** Shared by the screen and the boot service, so that they never drive the motor together. */
    private static final Object MOTOR = new Object();

    private final ProjectorService service;

    Lens(Context context, long timeoutMs) throws IOException {
        service = ProjectorService.connect(context, "MotorService", timeoutMs);
    }

    State state() throws IOException {
        return service.call(GET_STATE, in -> { }, out -> {
            if (out.readInt() == 0) {
                throw new IOException("Lens position could not be read");
            }
            int step = out.readInt();
            return new State(step, out.readInt() == 1);
        });
    }

    State moveTo(int target) throws IOException {
        synchronized (MOTOR) {
            int goal = Math.max(MIN, Math.min(MAX, target));
            State now = state();
            if (goal < now.step && now.atEnd) {
                // Step off the end sensor before moving down again.
                drive(UP, 0, 2);
                now = state();
            }
            int distance = goal - now.step;
            if (distance > 0) {
                drive(UP, 1, distance);
            } else if (distance < 0) {
                drive(DOWN, 0, -distance);
            }
            return state();
        }
    }

    /** Finds the end sensor, then moves to the saved step. Step counts are only comparable after this. */
    State restore(int target) throws IOException {
        synchronized (MOTOR) {
            for (int i = 0; i < 60 && !state().atEnd; i++) {
                if (!tryDrive(DOWN, 1, 30)) {
                    // The motor is backing off the end sensor by itself; look at the state again.
                    SystemClock.sleep(BUSY_WAIT_MS);
                }
            }
            if (!state().atEnd) {
                throw new IOException("Lens end sensor not found");
            }
            for (int offset = 0; offset < 4; offset++) {
                State now = moveTo(target + offset);
                if (!now.atEnd) {
                    return now;
                }
            }
            throw new IOException("Saved focus could not be reached");
        }
    }

    /** The motor refuses commands while it is still moving, so wait for it instead of giving up. */
    private void drive(int direction, int option, int steps) throws IOException {
        for (int i = 0; i < BUSY_TRIES; i++) {
            if (tryDrive(direction, option, steps)) {
                return;
            }
            SystemClock.sleep(BUSY_WAIT_MS);
        }
        throw new IOException("Lens motor stayed busy");
    }

    private boolean tryDrive(int direction, int option, int steps) throws IOException {
        boolean ready = service.call(CONFIGURE, in -> {
            in.writeInt(direction);
            in.writeInt(option);
            in.writeInt(steps);
        }, out -> out.readInt() != 0);
        if (!ready) {
            return false;
        }
        service.call(START, in -> { }, out -> out.readInt());
        SystemClock.sleep(steps * 3L + 120);
        State last = state();
        for (int i = 0; i < 30; i++) {
            SystemClock.sleep(100);
            State now = state();
            if (now.step == last.step && now.atEnd == last.atEnd) {
                return true;
            }
            last = now;
        }
        return true;
    }
}
