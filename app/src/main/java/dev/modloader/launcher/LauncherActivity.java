package dev.modloader.launcher;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.AssetManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileWriter;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.Map;

public class LauncherActivity extends Activity {
    private static final String TAG = "ModLoaderLauncher";
    private static final String MC_PACKAGE = "com.mojang.minecraftpe";
    private static final String MC_MAIN = "com.mojang.minecraftpe.MainActivity";

    private final StringBuilder out = new StringBuilder();
    private TextView tv;
    private Button btn;
    private File expLog;

    private void say(String s) {
        Log.i(TAG, s);
        out.append(s).append('\n');
        if (tv != null) tv.setText(out.toString());
    }

    private void exp(String s) {
        Log.i(TAG, s);
        try (FileWriter w = new FileWriter(expLog, true)) {
            w.write(s + "\n");
        } catch (Exception ignored) {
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

    private Object loadedApk() throws Exception {
        Method m = Class.forName("android.app.ActivityThread")
                .getDeclaredMethod("currentActivityThread");
        m.setAccessible(true);
        Object at = m.invoke(null);
        Field f = at.getClass().getDeclaredField("mPackages");
        f.setAccessible(true);
        Map<?, ?> map = (Map<?, ?>) f.get(at);
        return ((WeakReference<?>) map.get(getPackageName())).get();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        expLog = new File(getFilesDir(), "exp_log.txt");
        String prev = "";
        try {
            if (expLog.exists()) prev = new String(Files.readAllBytes(expLog.toPath()));
        } catch (Exception ignored) {
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        btn = new Button(this);
        btn.setText("Eksperimen: jalankan game");
        btn.setEnabled(false);
        root.addView(btn);
        tv = new TextView(this);
        tv.setPadding(32, 32, 32, 32);
        tv.setTextIsSelectable(true);
        ScrollView sv = new ScrollView(this);
        sv.addView(tv);
        root.addView(sv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        if (!prev.isEmpty()) {
            out.append("=== LOG EKSPERIMEN TERAKHIR ===\n").append(prev)
                    .append("===============================\n\n");
        }
        try {
            diag();
        } catch (Throwable t) {
            say("ERROR: " + t);
        }
        tv.setText(out.toString());
    }

    private void diag() throws Exception {
        say("Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
        say("Mod bawaan APK: " + NativeBridge.loadMods(getApplicationInfo().nativeLibraryDir));

        Context game = openGame();
        if (game == null) {
            say("Minecraft tidak terinstal.");
            return;
        }
        ActivityInfo mi = getPackageManager().getActivityInfo(
                new ComponentName(MC_PACKAGE, MC_MAIN), PackageManager.GET_META_DATA);
        say("\n-- MainActivity asli --");
        say("configChanges=0x" + Integer.toHexString(mi.configChanges)
                + " orientasi=" + mi.screenOrientation
                + " launchMode=" + mi.launchMode
                + " flags=0x" + Integer.toHexString(mi.flags));
        try {
            say("theme=" + game.getResources().getResourceName(mi.theme));
        } catch (Throwable t) {
            say("theme=" + mi.theme);
        }
        if (mi.metaData != null) {
            for (String k : mi.metaData.keySet()) {
                say("meta " + k + " = " + mi.metaData.get(k));
            }
        }
        btn.setEnabled(true);
        btn.setOnClickListener(v -> experiment());
    }

    private void experiment() {
        btn.setEnabled(false);
        expLog.delete();
        exp("== EKSPERIMEN 1b-2 ==");
        try {
            Context game = openGame();
            ApplicationInfo ai = game.getApplicationInfo();

            final Thread.UncaughtExceptionHandler old =
                    Thread.getDefaultUncaughtExceptionHandler();
            Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
                exp("CRASH Java (thread " + t.getName() + "):\n" + Log.getStackTraceString(e));
                if (old != null) old.uncaughtException(t, e);
            });
            exp("handler crash dipasang");

            Object la = loadedApk();
            Field f = la.getClass().getDeclaredField("mClassLoader");
            f.setAccessible(true);
            ClassLoader cur = (ClassLoader) f.get(la);
            f.set(la, new GameClassLoader(cur, game.getClassLoader()));
            exp("classloader proses diganti");

            Method add = AssetManager.class.getDeclaredMethod("addAssetPath", String.class);
            add.setAccessible(true);
            AssetManager am = getAssets();
            exp("asset base: " + add.invoke(am, ai.sourceDir));
            if (ai.splitSourceDirs != null) {
                for (String s : ai.splitSourceDirs) {
                    exp("asset split: " + add.invoke(am, s));
                }
            }

            exp("startActivity " + MC_MAIN + " ...");
            Intent i = new Intent();
            i.setClassName(getPackageName(), MC_MAIN);
            startActivity(i);
            exp("startActivity dipanggil (tanpa error langsung)");
        } catch (Throwable t) {
            exp("GAGAL: " + Log.getStackTraceString(t));
        }
        try {
            say("\n" + new String(Files.readAllBytes(expLog.toPath())));
        } catch (Exception ignored) {
        }
    }
}
