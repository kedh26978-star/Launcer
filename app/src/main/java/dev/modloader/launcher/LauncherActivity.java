package dev.modloader.launcher;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.widget.ScrollView;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.Callable;

public class LauncherActivity extends Activity {
    private static final String TAG = "ModLoaderLauncher";
    private static final String MC_PACKAGE = "com.mojang.minecraftpe";

    private final StringBuilder out = new StringBuilder();

    private void say(String s) {
        Log.i(TAG, s);
        out.append(s).append('\n');
    }

    private void probe(String label, Callable<Object> c) {
        try {
            say("[OK] " + label + " -> " + c.call());
        } catch (Throwable t) {
            say("[GAGAL] " + label + " -> " + t);
        }
    }

    private Context openGame() {
        try {
            return createPackageContext(MC_PACKAGE,
                    Context.CONTEXT_INCLUDE_CODE | Context.CONTEXT_IGNORE_SECURITY);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    private static Object findLib(ClassLoader cl, String name) throws Exception {
        Method m = Class.forName("dalvik.system.BaseDexClassLoader")
                .getDeclaredMethod("findLibrary", String.class);
        m.setAccessible(true);
        return m.invoke(cl, name);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            diag();
        } catch (Throwable t) {
            say("ERROR: " + t);
        }
        TextView tv = new TextView(this);
        tv.setPadding(32, 48, 32, 32);
        tv.setTextIsSelectable(true);
        tv.setText(out.toString());
        ScrollView sv = new ScrollView(this);
        sv.addView(tv);
        setContentView(sv);
    }

    private void diag() throws Exception {
        say("Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
        say("ABI: " + Arrays.toString(Build.SUPPORTED_ABIS));
        say("Mod bawaan APK: " + NativeBridge.loadMods(getApplicationInfo().nativeLibraryDir));

        Context game = openGame();
        if (game == null) {
            say("Minecraft tidak terinstal.");
            return;
        }
        final Context g = game;

        ApplicationInfo ai = g.getApplicationInfo();
        PackageInfo pi = getPackageManager().getPackageInfo(MC_PACKAGE, PackageManager.GET_ACTIVITIES);
        say("\n-- Info Minecraft --");
        say("versionName: " + pi.versionName);
        say("Application class: " + ai.className);
        say("sourceDir: " + ai.sourceDir);
        say("splitSourceDirs: " + Arrays.toString(ai.splitSourceDirs));
        say("nativeLibraryDir: " + ai.nativeLibraryDir);
        say("targetSdk: " + ai.targetSdkVersion);

        Intent li = getPackageManager().getLaunchIntentForPackage(MC_PACKAGE);
        ComponentName cn = li == null ? null : li.getComponent();
        say("Launch activity: " + cn);

        say("\n-- Daftar Activity --");
        if (pi.activities != null) {
            for (ActivityInfo a : pi.activities) {
                say("  " + a.name + " | proses=" + a.processName);
            }
        }

        say("\n-- Classloader game --");
        final ClassLoader gl = g.getClassLoader();
        say(String.valueOf(gl));
        final String mainName = cn != null ? cn.getClassName()
                : "com.mojang.minecraftpe.MainActivity";
        probe("load " + mainName + " (tanpa init)", () -> {
            Class<?> c = Class.forName(mainName, false, gl);
            return c + " super=" + c.getSuperclass();
        });
        probe("findLibrary(minecraftpe)", () -> findLib(gl, "minecraftpe"));
        probe("findLibrary(pairipcore)", () -> findLib(gl, "pairipcore"));

        say("\n-- Uji refleksi (hanya baca) --");
        final Object[] holder = new Object[2];
        probe("ActivityThread.currentActivityThread()", () -> {
            Method m = Class.forName("android.app.ActivityThread")
                    .getDeclaredMethod("currentActivityThread");
            m.setAccessible(true);
            holder[0] = m.invoke(null);
            return holder[0] != null;
        });
        probe("ActivityThread.mPackages", () -> {
            Field f = Class.forName("android.app.ActivityThread").getDeclaredField("mPackages");
            f.setAccessible(true);
            Map<?, ?> map = (Map<?, ?>) f.get(holder[0]);
            holder[1] = map;
            return map.size() + " entri: " + map.keySet();
        });
        probe("LoadedApk.mClassLoader (paket kita)", () -> {
            Map<?, ?> map = (Map<?, ?>) holder[1];
            Object la = ((WeakReference<?>) map.get(getPackageName())).get();
            Field f = la.getClass().getDeclaredField("mClassLoader");
            f.setAccessible(true);
            return f.get(la);
        });
    }
}
