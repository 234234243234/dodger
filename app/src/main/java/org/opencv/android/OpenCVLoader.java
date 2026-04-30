package org.opencv.android;

import android.util.Log;

public class OpenCVLoader {
    private static final String TAG = "OpenCVLoader";

    public static boolean initDebug() {
        try {
            System.loadLibrary("opencv_java4");
            Log.i(TAG, "OpenCV loaded successfully");
            return true;
        } catch (UnsatisfiedLinkError e) {
            Log.e(TAG, "OpenCV not loaded: " + e.getMessage());
            return false;
        }
    }

    public static boolean initDebug(boolean quiet) {
        return initDebug();
    }
}
