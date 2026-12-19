package dev.modloader.launcher;

public final class NativeBridge {
    private NativeBridge() {}

    static {
        System.loadLibrary("modloader");
    }

    public static native int loadMods(String dir);

    public static native void unloadMods();

    public static native void installCrashHandler(String path);
}
