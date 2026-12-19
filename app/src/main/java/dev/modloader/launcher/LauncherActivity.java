package dev.modloader.launcher;

import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;

public class LauncherActivity extends Activity {
    private static final String TAG = "ModLoaderLauncher";
    private static final String MC_PACKAGE = "com.mojang.minecraftpe";

    private final StringBuilder out = new StringBuilder();

    private void say(String s) {
        Log.i(TAG, s);
        out.append(s).append('\n');
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            run();
        } catch (Throwable t) {
            say("ERROR: " + t);
            Log.e(TAG, "Launcher gagal", t);
        }

        TextView tv = new TextView(this);
        tv.setPadding(32, 48, 32, 32);
        tv.setTextIsSelectable(true);
        tv.setText(out.toString());
        ScrollView sv = new ScrollView(this);
        sv.addView(tv);
        setContentView(sv);
    }

    private void run() throws Exception {
        Context game;
        try {
            game = createPackageContext(MC_PACKAGE,
                    Context.CONTEXT_INCLUDE_CODE | Context.CONTEXT_IGNORE_SECURITY);
        } catch (PackageManager.NameNotFoundException e) {
            say("Minecraft (" + MC_PACKAGE + ") tidak terinstal.");
            return;
        }
        String nativeDir = game.getApplicationInfo().nativeLibraryDir;
        say("Minecraft ditemukan.\nnativeLibraryDir:\n" + nativeDir);

        File[] libs = new File(nativeDir).listFiles();
        say("Isi nativeLibraryDir: " + (libs == null ? "tidak terbaca" : libs.length + " file"));
        if (libs != null) for (File f : libs) say("  - " + f.getName());

        File modsDir = new File(getFilesDir(), "mods");
        if (!modsDir.exists() && !modsDir.mkdirs()) say("Gagal membuat " + modsDir);
        say("\nFolder mod: " + modsDir);

        int n = NativeBridge.loadMods(modsDir.getAbsolutePath());
        say("Mod dimuat dari folder mods: " + n);

        String ownNative = getApplicationInfo().nativeLibraryDir;
        int builtin = NativeBridge.loadMods(ownNative);
        say("Mod bawaan APK dimuat: " + builtin);

        File mcLib = new File(nativeDir, "libminecraftpe.so");
        if (!mcLib.exists()) {
            say("\nlibminecraftpe.so TIDAK ada di nativeLibraryDir.\n"
                    + "Kemungkinan lib ada di dalam split APK -> perlu diekstrak.");
            return;
        }
        try {
            File cxx = new File(nativeDir, "libc++_shared.so");
            if (cxx.exists()) System.load(cxx.getAbsolutePath());
            System.load(mcLib.getAbsolutePath());
            say("\nlibminecraftpe.so ter-load OK.");
        } catch (UnsatisfiedLinkError e) {
            say("\nGagal load libminecraftpe.so:\n" + e.getMessage());
        }
    }
}
