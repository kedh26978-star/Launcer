package dev.modloader.launcher;

import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileWriter;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public class LauncherActivity extends Activity {
    private static final String TAG = "ModLoaderLauncher";
    private static final String MC_PACKAGE = "com.mojang.minecraftpe";

    private final StringBuilder out = new StringBuilder();
    private TextView tv;
    private Button btn;
    private File logFile;
    private String nativeDir;

    private void say(String s) {
        Log.i(TAG, s);
        out.append(s).append('\n');
        if (tv != null) tv.setText(out.toString());
        try (FileWriter w = new FileWriter(logFile, true)) {
            w.write(s + "\n");
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        logFile = new File(getFilesDir(), "last_log.txt");
        String prev = "";
        try {
            if (logFile.exists()) prev = new String(Files.readAllBytes(logFile.toPath()));
        } catch (Exception ignored) {
        }
        logFile.delete();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        btn = new Button(this);
        btn.setText("Muat library game (bisa crash)");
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

        if (prev.contains("== Muat") && !prev.contains("SELESAI")) {
            out.append("=== SESI SEBELUMNYA BERHENTI DI SINI (crash) ===\n")
                    .append(prev).append("================================\n\n");
        }

        try {
            run();
        } catch (Throwable t) {
            say("ERROR: " + t);
        }
        tv.setText(out.toString());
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
        nativeDir = game.getApplicationInfo().nativeLibraryDir;
        say("Minecraft ditemukan.\n" + nativeDir);

        File modsDir = new File(getFilesDir(), "mods");
        if (!modsDir.exists() && !modsDir.mkdirs()) say("Gagal membuat " + modsDir);
        int n = NativeBridge.loadMods(modsDir.getAbsolutePath());
        say("Mod dari folder mods: " + n);
        int builtin = NativeBridge.loadMods(getApplicationInfo().nativeLibraryDir);
        say("Mod bawaan APK: " + builtin);

        if (new File(nativeDir, "libminecraftpe.so").exists()) {
            say("\nTekan tombol di atas untuk mencoba memuat library game.");
            btn.setEnabled(true);
            btn.setOnClickListener(v -> loadGame());
        } else {
            say("\nlibminecraftpe.so tidak ada.");
        }
    }

    private void loadGame() {
        btn.setEnabled(false);
        say("\n== Muat library game ==");
        try {
            File dir = new File(nativeDir);
            File[] files = dir.listFiles();
            List<File> pending = new ArrayList<>();
            if (files != null) {
                for (File f : files) {
                    String nm = f.getName();
                    if (nm.endsWith(".so")
                            && !nm.equals("libminecraftpe.so")
                            && !nm.equals("libpairipcore.so")) {
                        pending.add(f);
                    }
                }
            }
            Collections.sort(pending);

            Map<String, String> err = new HashMap<>();
            boolean progress = true;
            while (!pending.isEmpty() && progress) {
                progress = false;
                for (Iterator<File> it = pending.iterator(); it.hasNext(); ) {
                    File f = it.next();
                    say("Memuat " + f.getName() + " ...");
                    try {
                        System.load(f.getAbsolutePath());
                        say("  OK");
                        it.remove();
                        progress = true;
                    } catch (UnsatisfiedLinkError e) {
                        err.put(f.getName(), String.valueOf(e.getMessage()));
                        say("  ditunda: " + e.getMessage());
                    }
                }
            }
            for (File f : pending) {
                say("GAGAL " + f.getName() + ": " + err.get(f.getName()));
            }

            File pip = new File(dir, "libpairipcore.so");
            if (pip.exists()) {
                say("Memuat libpairipcore.so ...");
                System.load(pip.getAbsolutePath());
                say("  OK");
            }
            say("Memuat libminecraftpe.so ...");
            System.load(new File(dir, "libminecraftpe.so").getAbsolutePath());
            say("  OK: libminecraftpe.so ter-load");
        } catch (Throwable t) {
            say("GAGAL: " + t);
        }
        say("SELESAI");
    }
}
