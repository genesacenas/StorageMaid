package com.bainamigo.storagemaid;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Environment;

import java.io.File;
import java.util.Locale;

/** Small helpers shared by every screen. */
public final class Util {
    public static final String PREFS = "storagemaid";

    private Util() {}

    public static File root() {
        return Environment.getExternalStorageDirectory();
    }

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean hasAccess(Context c) {
        if (Build.VERSION.SDK_INT >= 30) {
            return Environment.isExternalStorageManager();
        }
        return c.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean isInstalled(PackageManager pm, String pkg) {
        try {
            pm.getPackageInfo(pkg, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    public static String fmt(long bytes) {
        if (bytes < 1024) return bytes + " B";
        String[] units = {"KB", "MB", "GB", "TB"};
        double v = bytes;
        int i = -1;
        do {
            v /= 1024;
            i++;
        } while (v >= 1024 && i < units.length - 1);
        return String.format(Locale.US, "%.1f %s", v, units[i]);
    }

    public static long size(File f) {
        return size(f, 0);
    }

    private static long size(File f, int depth) {
        if (f == null || !f.exists()) return 0;
        if (f.isFile()) return f.length();
        if (depth > 30) return 0;
        File[] kids = f.listFiles();
        if (kids == null) return 0;
        long total = 0;
        for (File k : kids) total += size(k, depth + 1);
        return total;
    }

    /** Deletes a file or folder. Returns the number of bytes actually freed. */
    public static long delete(File f, boolean keepRoot) {
        if (f == null || !f.exists() || f.equals(root())) return 0;
        long before = size(f);
        deleteRec(f, keepRoot, 0);
        long after = f.exists() ? size(f) : 0;
        return Math.max(0, before - after);
    }

    private static void deleteRec(File f, boolean keepRoot, int depth) {
        if (f.isDirectory() && depth < 30) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) deleteRec(k, false, depth + 1);
            if (!keepRoot) f.delete();
        } else if (!keepRoot) {
            f.delete();
        }
    }
}
