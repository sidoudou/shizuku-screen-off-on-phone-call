package com.olegsvs.screenoffonphonecall.stub;

import android.os.Binder;
import android.os.IBinder;
import android.os.IInterface;
import android.os.Parcel;
import android.os.RemoteException;

/**
 * Hidden API stub for IPowerManager
 * Based on AOSP source code
 */
public interface IPowerManager extends IInterface {

    void goToSleep(long time, int reason, int flags) throws RemoteException;

    void wakeUp(long time, int reason, String details, String opPackageName) throws RemoteException;

    boolean isInteractive() throws RemoteException;

    abstract class Stub extends Binder implements IPowerManager {
        private static final String DESCRIPTOR = "android.os.IPowerManager";

        static final int TRANSACTION_goToSleep = 8;
        static final int TRANSACTION_wakeUp = 12;
        static final int TRANSACTION_isInteractive = 14;

        public Stub() {
            attachInterface(this, DESCRIPTOR);
        }

        public static IPowerManager asInterface(IBinder obj) {
            if (obj == null) {
                return null;
            }
            IInterface iin = obj.queryLocalInterface(DESCRIPTOR);
            if (iin instanceof IPowerManager) {
                return (IPowerManager) iin;
            }
            return new Proxy(obj);
        }

        @Override
        public IBinder asBinder() {
            return this;
        }

        private static class Proxy implements IPowerManager {
            private final IBinder mRemote;

            Proxy(IBinder remote) {
                mRemote = remote;
            }

            @Override
            public IBinder asBinder() {
                return mRemote;
            }

            @Override
            public void goToSleep(long time, int reason, int flags) throws RemoteException {
                Parcel data = Parcel.obtain();
                Parcel reply = Parcel.obtain();
                try {
                    data.writeInterfaceToken(DESCRIPTOR);
                    data.writeLong(time);
                    data.writeInt(reason);
                    data.writeInt(flags);
                    mRemote.transact(TRANSACTION_goToSleep, data, reply, 0);
                    reply.readException();
                } finally {
                    reply.recycle();
                    data.recycle();
                }
            }

            @Override
            public void wakeUp(long time, int reason, String details, String opPackageName) throws RemoteException {
                Parcel data = Parcel.obtain();
                Parcel reply = Parcel.obtain();
                try {
                    data.writeInterfaceToken(DESCRIPTOR);
                    data.writeLong(time);
                    data.writeInt(reason);
                    data.writeString(details);
                    data.writeString(opPackageName);
                    mRemote.transact(TRANSACTION_wakeUp, data, reply, 0);
                    reply.readException();
                } finally {
                    reply.recycle();
                    data.recycle();
                }
            }

            @Override
            public boolean isInteractive() throws RemoteException {
                Parcel data = Parcel.obtain();
                Parcel reply = Parcel.obtain();
                try {
                    data.writeInterfaceToken(DESCRIPTOR);
                    mRemote.transact(TRANSACTION_isInteractive, data, reply, 0);
                    reply.readException();
                    return reply.readInt() != 0;
                } finally {
                    reply.recycle();
                    data.recycle();
                }
            }
        }
    }
}
