package com.furkan.screenalign;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;
import android.os.SystemClock;

import fengmi.hardware.BinderCursor;

import java.io.IOException;

/** Connection to one of the vendor services exposed by com.fengmi.platform. */
final class ProjectorService {
    interface Writer {
        void write(Parcel in);
    }

    interface Reader<T> {
        T read(Parcel out) throws IOException;
    }

    private static final Uri SERVICES = Uri.parse("content://com.fengmi.binder.service/binder");
    private final IBinder binder;
    private final String descriptor;

    private ProjectorService(IBinder binder, String descriptor) {
        this.binder = binder;
        this.descriptor = descriptor;
    }

    static ProjectorService connect(Context context, String name, long timeoutMs) throws IOException {
        long end = SystemClock.elapsedRealtime() + timeoutMs;
        do {
            try (Cursor cursor = context.getContentResolver().query(SERVICES, null, null, new String[] {name}, null)) {
                if (cursor != null) {
                    Bundle extras = cursor.getExtras();
                    extras.setClassLoader(ProjectorService.class.getClassLoader());
                    BinderCursor.BinderParcelable found = extras.getParcelable("binder");
                    if (found != null && found.binder != null) {
                        return new ProjectorService(found.binder, "fengmi.hardware.I" + name);
                    }
                }
            } catch (RuntimeException e) {
                // The service may still be starting after boot; try again until the timeout.
            }
            SystemClock.sleep(500);
        } while (SystemClock.elapsedRealtime() < end);
        throw new IOException(name + " not available");
    }

    <T> T call(int code, Writer writer, Reader<T> reader) throws IOException {
        Parcel in = Parcel.obtain();
        Parcel out = Parcel.obtain();
        try {
            in.writeInterfaceToken(descriptor);
            writer.write(in);
            if (!binder.transact(code, in, out, 0)) {
                throw new IOException("Call " + code + " not supported");
            }
            out.readException();
            return reader.read(out);
        } catch (RemoteException | RuntimeException e) {
            throw new IOException("Call " + code + " failed: " + e.getMessage(), e);
        } finally {
            in.recycle();
            out.recycle();
        }
    }
}
