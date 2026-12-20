/*
 * Voice request adapted from RealCTS NativeCircleTrigger and CTSLauncher.
 * Copyright 2025 Andrew Gunnerson (CTSLauncher)
 * Modified for Circle Trigger. SPDX-License-Identifier: GPL-3.0-only
 */
package dev.circle.trigger;

import android.content.Context;
import android.os.*;

final class Trigger {
    private static final String API = "com.android.internal.app.IVoiceInteractionManagerService";

    static String run(Context context) {
        try {
            IBinder manager = (IBinder) Class.forName("android.os.ServiceManager")
                    .getMethod("getService", String.class).invoke(null, "voiceinteraction");
            if (manager == null || !API.equals(manager.getInterfaceDescriptor()))
                return "Voice service unavailable. Check your default assistant.";
            return request(context, manager) ? null : "Request declined. Check that Google is your default assistant.";
        } catch (SecurityException e) {
            return "Android blocked the voice request.";
        } catch (RemoteException | ReflectiveOperationException | RuntimeException e) {
            return "Voice request failed (" + e.getClass().getSimpleName() + ").";
        }
    }

    private static boolean request(Context context, IBinder manager) throws RemoteException {
        Bundle extras = new Bundle();
        extras.putInt("omni.entry_point", 1);
        extras.putLong("invocation_time_ms", SystemClock.elapsedRealtime());
        Parcel input = Parcel.obtain();
        Parcel output = Parcel.obtain();
        try {
            // Private AIDL showSessionFromSession, third method. Android 14 added attribution.
            input.writeInterfaceToken(API);
            input.writeStrongBinder(null);
            input.writeInt(1);
            extras.writeToParcel(input, 0);
            input.writeInt(7);
            if (Build.VERSION.SDK_INT >= 34) input.writeString(context.getAttributionTag());
            if (!manager.transact(IBinder.FIRST_CALL_TRANSACTION + 2, input, output, 0))
                return false;
            output.readException();
            return output.readInt() != 0;
        } finally {
            output.recycle();
            input.recycle();
        }
    }
}
