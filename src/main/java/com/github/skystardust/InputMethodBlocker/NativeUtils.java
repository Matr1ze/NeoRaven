package com.github.skystardust.InputMethodBlocker;

/** JNI entry points from InputMethodBlocker 1.8.x (MIT). */
public final class NativeUtils {
    private NativeUtils() { }
    public static native void inactiveInputMethod(String windowName);
    public static native void activeInputMethod(String windowName);
}
