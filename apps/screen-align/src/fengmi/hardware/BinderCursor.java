package fengmi.hardware;

import android.os.IBinder;
import android.os.Parcel;
import android.os.Parcelable;

/** The projector's service sends its binder in a parcelable with exactly this class name. */
public final class BinderCursor {
    private BinderCursor() {
    }

    public static final class BinderParcelable implements Parcelable {
        public final IBinder binder;

        BinderParcelable(IBinder binder) {
            this.binder = binder;
        }

        @Override
        public int describeContents() {
            return 0;
        }

        @Override
        public void writeToParcel(Parcel out, int flags) {
            out.writeStrongBinder(binder);
        }

        public static final Creator<BinderParcelable> CREATOR = new Creator<BinderParcelable>() {
            @Override
            public BinderParcelable createFromParcel(Parcel in) {
                return new BinderParcelable(in.readStrongBinder());
            }

            @Override
            public BinderParcelable[] newArray(int size) {
                return new BinderParcelable[size];
            }
        };
    }
}
