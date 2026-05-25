package com.example.newsenda.nativebridge;

import android.util.Log;

public final class NativeLibraryLoader {
    private static final String TAG = "NativeLibraryLoader";
    private static volatile boolean attempted;
    private static volatile boolean loaded;

    private NativeLibraryLoader() {
    }

    public static boolean loadLsl() {
        if (attempted) {
            return loaded;
        }
        attempted = true;
        try {
            System.loadLibrary("lsl");
            loaded = true;
        } catch (UnsatisfiedLinkError error) {
            Log.w(TAG, "liblsl is not bundled yet; using no-op LSL bridge.", error);
            loaded = false;
        }
        return loaded;
    }
}
