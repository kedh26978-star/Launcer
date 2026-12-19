package dev.modloader.launcher;

import android.app.Activity;
import android.app.Application;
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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public class LauncherActivity extends Activity {
    private static final String TAG = "ModLoaderLauncher";
    private static final String MC_PACKAGE = "com.mojang.minecraftpe";
    private static final String MC_MAIN = "com.mojang.minecraftpe.MainActivity";

    private final StringBuilder out = new StringBuilder();
    private TextView tv;
    private Button btn;
    private File expLog;
    private File nativeLog;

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

    private static String readOrEmpty(File f) {
        try {
            if (f.exists()) return new String(Files.readAllBytes(f.toPath()));
        } catch (Exception ignored) {
        }
        return "";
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
        nativeLog = new File(getFilesDir(), "native_crash.txt");
        String prev = readOrEmpty(expLog);
        String prevNative = readOrEmpty(nativeLog);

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

        if (!prevNative.isEmpty()) {
            out.append("=== CRASH NATIVE TERAKHIR ===\n").append(prevNative)
                    .append("=============================\n\n");
        }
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
        say("tema id=0x" + Integer.toHexString(mi.theme));
        btn.setEnabled(true);
        btn.setOnClickListener(v -> experiment());
    }

    private void experiment() {
        btn.setEnabled(false);
        expLog.delete();
        nativeLog.delete();
        NativeBridge.installCrashHandler(nativeLog.getAbsolutePath());
        exp("== EKSPERIMEN 1b-5 ==");
        exp("penangkap crash native dipasang");
        try {
            Context game = openGame();
            ApplicationInfo ai = game.getApplicationInfo();
            final int gameTheme = getPackageManager().getActivityInfo(
                    new ComponentName(MC_PACKAGE, MC_MAIN), 0).theme;
            exp("tema game = 0x" + Integer.toHexString(gameTheme));

            final Thread.UncaughtExceptionHandler old =
                    Thread.getDefaultUncaughtExceptionHandler();
            Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
                exp("CRASH Java (thread " + t.getName() + "):\n" + Log.getStackTraceString(e));
                if (old != null) old.uncaughtException(t, e);
            });
            exp("handler crash Java dipasang");

            getApplication().registerActivityLifecycleCallbacks(
                    new Application.ActivityLifecycleCallbacks() {
                        @Override
                        public void onActivityPreCreated(Activity a, Bundle b) {
                            if (a.getClass().getName().equals(MC_MAIN)) {
                                exp("PreCreated: pasang tema game");
                                a.setTheme(gameTheme);
                            }
                        }

                        @Override
                        public void onActivityCreated(Activity a, Bundle b) {
                            exp("Created: " + a.getClass().getName());
                        }

                        @Override
                        public void onActivityStarted(Activity a) {
                            exp("Started: " + a.getClass().getName());
                        }

                        @Override
                        public void onActivityResumed(Activity a) {
                            exp("Resumed: " + a.getClass().getName());
                        }

                        @Override
                        public void onActivityPaused(Activity a) {
                            exp("Paused: " + a.getClass().getName());
                        }

                        @Override
                        public void onActivityStopped(Activity a) {
                            exp("Stopped: " + a.getClass().getName());
                        }

                        @Override
                        public void onActivitySaveInstanceState(Activity a, Bundle b) {
                        }

                        @Override
                        public void onActivityDestroyed(Activity a) {
                            exp("Destroyed: " + a.getClass().getName());
                        }
                    });
            exp("lifecycle callback dipasang");

            Object la = loadedApk();
            Field f = la.getClass().getDeclaredField("mClassLoader");
            f.setAccessible(true);
            ClassLoader cur = (ClassLoader) f.get(la);

            StringBuilder dex = new StringBuilder(ai.sourceDir);
            if (ai.splitSourceDirs != null) {
                for (String s : ai.splitSourceDirs) dex.append(':').append(s);
            }
            String libPath = ai.nativeLibraryDir + ":/system/lib64:/product/lib64";
            ClassLoader gameLoader =
                    new dalvik.system.PathClassLoader(dex.toString(), libPath, cur);
            f.set(la, gameLoader);
            exp("classloader proses diganti (PathClassLoader game)");

            try {
                Field sr = la.getClass().getDeclaredField("mSplitResDirs");
                sr.setAccessible(true);
                String[] oldDirs = (String[]) sr.get(la);
                List<String> all = new ArrayList<>();
                if (oldDirs != null) all.addAll(Arrays.asList(oldDirs));
                all.add(ai.sourceDir);
                if (ai.splitSourceDirs != null) all.addAll(Arrays.asList(ai.splitSourceDirs));
                sr.set(la, all.toArray(new String[0]));
                exp("mSplitResDirs diperluas: " + all.size() + " path");
            } catch (Throwable t) {
                exp("mSplitResDirs gagal: " + t);
            }

            Method add = AssetManager.class.getDeclaredMethod("addAssetPath", String.class);
            add.setAccessible(true);
            AssetManager am = getAssets();
            add.invoke(am, ai.sourceDir);
            if (ai.splitSourceDirs != null) {
                for (String s : ai.splitSourceDirs) add.invoke(am, s);
            }
            exp("addAssetPath selesai");

            exp("muat kelas " + MC_MAIN + " (tanpa init) ...");
            Class<?> mc = Class.forName(MC_MAIN, false, gameLoader);
            for (Class<?> k = mc; k != null; k = k.getSuperclass()) {
                exp("  kelas: " + k.getName());
            }
            exp("init kelas MainActivity (static initializer) ...");
            Class.forName(MC_MAIN, true, gameLoader);
            exp("  init selesai");

            exp("startActivity " + MC_MAIN + " ...");
            Intent i = new Intent();
            i.setClassName(getPackageName(), MC_MAIN);
            startActivity(i);
            exp("startActivity dipanggil (tanpa error langsung)");
        } catch (Throwable t) {
            exp("GAGAL: " + Log.getStackTraceString(t));
        }
        say("\n" + readOrEmpty(expLog));
    }
}
