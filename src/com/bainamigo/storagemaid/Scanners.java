package com.bainamigo.storagemaid;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.media.MediaScannerConnection;
import android.os.Build;
import android.os.StatFs;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * The "engine": every scan and every clean-up lives here, with no UI code.
 * Each screen just calls one of these methods on a background thread.
 */
public final class Scanners {
    private Scanners() {}

    public interface Progress { void update(String message); }

    public static class Result {
        public final List<ScanItem> items = new ArrayList<>();
        public String note = "";
    }

    private interface Visitor {
        boolean enter(File dir);
        void file(File f);
    }

    private static void say(Progress p, String m) {
        if (p != null) p.update(m);
    }

    private static void walk(File dir, int depth, Visitor v) {
        if (depth > 20) return;
        File[] kids = dir.listFiles();
        if (kids == null) return;
        for (File k : kids) {
            if (Thread.currentThread().isInterrupted()) return;
            if (k.isDirectory()) {
                if (v.enter(k)) walk(k, depth + 1, v);
            } else {
                v.file(k);
            }
        }
    }

    /** Skip the Android/ folder (private app data, mostly unreadable) and hidden folders. */
    private static boolean userFolder(File d) {
        File parent = d.getParentFile();
        if (parent != null && parent.equals(Util.root()) && d.getName().equals("Android")) return false;
        return !d.getName().startsWith(".");
    }

    private static final Comparator<ScanItem> BY_SIZE = new Comparator<ScanItem>() {
        @Override public int compare(ScanItem a, ScanItem b) {
            return Long.compare(b.size, a.size);
        }
    };

    // ------------------------------------------------------------------
    // 1. Leftovers of uninstalled apps
    // ------------------------------------------------------------------
    public static Result leftovers(Context c, Progress p) {
        Result r = new Result();
        PackageManager pm = c.getPackageManager();
        File root = Util.root();
        for (String sub : new String[]{"Android/data", "Android/obb", "Android/media"}) {
            say(p, "Checking " + sub + " ...");
            File[] kids = new File(root, sub).listFiles();
            if (kids == null) continue;
            for (File k : kids) {
                if (!k.isDirectory()) continue;
                String name = k.getName();
                if (!name.contains(".") || Util.isInstalled(pm, name)) continue;
                ScanItem it = new ScanItem(name, sub, k);
                it.size = Util.size(k);
                it.checked = true;
                r.items.add(it);
            }
        }
        Collections.sort(r.items, BY_SIZE);
        if (Build.VERSION.SDK_INT >= 30) {
            r.note = "Android 11+ blocks normal apps from Android/data and Android/obb, so this list can be incomplete.";
        }
        return r;
    }

    // ------------------------------------------------------------------
    // 2. Caches and junk files
    // ------------------------------------------------------------------
    private static void addDir(Result r, String title, String where, File d) {
        if (d == null || !d.isDirectory()) return;
        long s = Util.size(d);
        if (s <= 0) return;
        ScanItem it = new ScanItem(title, where, d);
        it.size = s;
        it.checked = true;
        it.keepRoot = true;
        r.items.add(it);
    }

    public static Result caches(Context c, Progress p) {
        final Result r = new Result();
        final File root = Util.root();
        say(p, "Looking for caches ...");
        addDir(r, "This app's cache", "internal storage", c.getCacheDir());
        addDir(r, "This app's external cache", "Android/data", c.getExternalCacheDir());
        File[] pk = new File(root, "Android/data").listFiles();
        if (pk != null) {
            for (File k : pk) {
                addDir(r, k.getName() + " (cache)", "Android/data", new File(k, "cache"));
            }
        }
        addDir(r, "Gallery thumbnails", "DCIM/.thumbnails", new File(root, "DCIM/.thumbnails"));
        addDir(r, "Picture thumbnails", "Pictures/.thumbnails", new File(root, "Pictures/.thumbnails"));

        say(p, "Looking for junk files ...");
        final int[] count = {0};
        walk(root, 0, new Visitor() {
            @Override public boolean enter(File d) {
                return !d.getName().equals("Android") || !d.getParentFile().equals(root);
            }
            @Override public void file(File f) {
                if (count[0] >= 500) return;
                String n = f.getName().toLowerCase(Locale.ROOT);
                boolean safe = n.endsWith(".tmp") || n.endsWith(".temp") || n.startsWith(".thumbdata");
                boolean maybe = n.endsWith(".log") || n.endsWith(".bak");
                if (!safe && !maybe) return;
                ScanItem it = new ScanItem(f.getName(), f.getParent(), f);
                it.size = f.length();
                it.checked = safe;   // logs and backups are NOT ticked by default
                r.items.add(it);
                count[0]++;
            }
        });
        Collections.sort(r.items, BY_SIZE);
        return r;
    }

    // ------------------------------------------------------------------
    // 3. Duplicate files
    // ------------------------------------------------------------------
    private static String sha256(File f) {
        try (InputStream in = new FileInputStream(f)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest()) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }

    public static Result duplicates(Context c, Progress p) {
        Result r = new Result();
        final Map<Long, List<File>> bySize = new HashMap<>();
        final int[] seen = {0};
        final Progress prog = p;
        say(p, "Listing files ...");
        walk(Util.root(), 0, new Visitor() {
            @Override public boolean enter(File d) { return userFolder(d); }
            @Override public void file(File f) {
                long len = f.length();
                if (len < 10 * 1024 || seen[0] > 300000) return;
                seen[0]++;
                List<File> l = bySize.get(len);
                if (l == null) {
                    l = new ArrayList<>();
                    bySize.put(len, l);
                }
                l.add(f);
                if (seen[0] % 500 == 0) say(prog, "Listed " + seen[0] + " files ...");
            }
        });

        int done = 0;
        for (Map.Entry<Long, List<File>> e : bySize.entrySet()) {
            List<File> same = e.getValue();
            if (same.size() < 2) continue;
            Map<String, List<File>> byHash = new HashMap<>();
            for (File f : same) {
                if (Thread.currentThread().isInterrupted()) return r;
                say(p, "Comparing: " + f.getName());
                String h = sha256(f);
                if (h == null) continue;
                List<File> l = byHash.get(h);
                if (l == null) {
                    l = new ArrayList<>();
                    byHash.put(h, l);
                }
                l.add(f);
            }
            for (List<File> group : byHash.values()) {
                if (group.size() < 2) continue;
                Collections.sort(group, new Comparator<File>() {
                    @Override public int compare(File a, File b) {
                        return Long.compare(a.lastModified(), b.lastModified());
                    }
                });
                File keep = group.get(0);   // the oldest copy is kept
                for (int i = 1; i < group.size(); i++) {
                    File d = group.get(i);
                    ScanItem it = new ScanItem(d.getName(), d.getPath() + "\nSame as: " + keep.getPath(), d);
                    it.size = d.length();
                    it.checked = true;
                    r.items.add(it);
                }
            }
            done++;
        }
        Collections.sort(r.items, BY_SIZE);
        r.note = "The oldest copy of each file is kept; only the newer copies are ticked.";
        return r;
    }

    // ------------------------------------------------------------------
    // 4. Storage analyzer
    // ------------------------------------------------------------------
    private static String category(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        int i = n.lastIndexOf('.');
        String e = i < 0 ? "" : n.substring(i + 1);
        switch (e) {
            case "jpg": case "jpeg": case "png": case "gif": case "webp": case "heic": case "bmp":
                return "Images";
            case "mp4": case "mkv": case "avi": case "mov": case "3gp": case "webm":
                return "Videos";
            case "mp3": case "m4a": case "wav": case "flac": case "ogg": case "aac": case "opus":
                return "Audio";
            case "pdf": case "doc": case "docx": case "xls": case "xlsx": case "ppt": case "pptx":
            case "txt": case "epub": case "odt":
                return "Documents";
            case "zip": case "rar": case "7z": case "tar": case "gz":
                return "Archives";
            case "apk": case "xapk": case "apks":
                return "APK files";
            default:
                return "Other";
        }
    }

    public static Result analyze(Context c, Progress p) {
        Result r = new Result();
        final Map<String, long[]> cats = new HashMap<>();   // name -> {count, bytes}
        final PriorityQueue<File> top = new PriorityQueue<>(60, new Comparator<File>() {
            @Override public int compare(File a, File b) {
                return Long.compare(a.length(), b.length());
            }
        });
        final int[] n = {0};
        final Progress prog = p;
        say(p, "Measuring storage ...");
        walk(Util.root(), 0, new Visitor() {
            @Override public boolean enter(File d) {
                File parent = d.getParentFile();
                return !(parent != null && parent.equals(Util.root()) && d.getName().equals("Android"));
            }
            @Override public void file(File f) {
                String cat = category(f.getName());
                long[] v = cats.get(cat);
                if (v == null) {
                    v = new long[2];
                    cats.put(cat, v);
                }
                v[0]++;
                v[1] += f.length();
                top.add(f);
                if (top.size() > 50) top.poll();
                if (++n[0] % 500 == 0) say(prog, "Measured " + n[0] + " files ...");
            }
        });

        List<ScanItem> catRows = new ArrayList<>();
        for (Map.Entry<String, long[]> e : cats.entrySet()) {
            ScanItem it = new ScanItem(e.getKey(), e.getValue()[0] + " files", null);
            it.size = e.getValue()[1];
            it.selectable = false;
            catRows.add(it);
        }
        Collections.sort(catRows, BY_SIZE);
        r.items.addAll(catRows);

        List<File> big = new ArrayList<>(top);
        Collections.sort(big, new Comparator<File>() {
            @Override public int compare(File a, File b) {
                return Long.compare(b.length(), a.length());
            }
        });
        for (File f : big) {
            ScanItem it = new ScanItem(f.getName(), f.getPath(), f);
            it.size = f.length();
            r.items.add(it);
        }
        StatFs sf = new StatFs(Util.root().getPath());
        long total = sf.getTotalBytes();
        long free = sf.getAvailableBytes();
        r.note = "Used " + Util.fmt(total - free) + " of " + Util.fmt(total) + " (" + Util.fmt(free)
                + " free). Categories first, then the 50 biggest files. The Android folder is not counted.";
        return r;
    }

    // ------------------------------------------------------------------
    // 5. Installed apps
    // ------------------------------------------------------------------
    public static Result apps(Context c, Progress p) {
        Result r = new Result();
        PackageManager pm = c.getPackageManager();
        say(p, "Reading installed apps ...");
        for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
            if ((ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue;
            if (ai.packageName.equals(c.getPackageName())) continue;
            long s = new File(ai.sourceDir).length();
            if (ai.splitSourceDirs != null) {
                for (String sp : ai.splitSourceDirs) s += new File(sp).length();
            }
            File ext = new File(Util.root(), "Android/data/" + ai.packageName);
            s += Util.size(ext);
            String label = String.valueOf(pm.getApplicationLabel(ai));
            ScanItem it = new ScanItem(label, ai.packageName, null);
            it.pkg = ai.packageName;
            it.size = s;
            r.items.add(it);
        }
        Collections.sort(r.items, BY_SIZE);
        r.note = "Sizes are the APK plus any readable external data. Long-press an app for its settings page.";
        return r;
    }

    // ------------------------------------------------------------------
    // 6. Image compression
    // ------------------------------------------------------------------
    public static Result compressCandidates(Context c, Progress p) {
        final Result r = new Result();
        final Progress prog = p;
        say(p, "Looking for large photos ...");
        walk(Util.root(), 0, new Visitor() {
            @Override public boolean enter(File d) { return userFolder(d); }
            @Override public void file(File f) {
                if (r.items.size() >= 1000) return;
                String n = f.getName().toLowerCase(Locale.ROOT);
                if (!(n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png"))) return;
                if (f.length() < 1024 * 1024) return;
                ScanItem it = new ScanItem(f.getName(), f.getPath(), f);
                it.size = f.length();
                it.checked = true;
                r.items.add(it);
                say(prog, "Found " + r.items.size() + " large photos ...");
            }
        });
        Collections.sort(r.items, BY_SIZE);
        r.note = "Photos of 1 MB or more. JPEGs are re-saved at quality 80; anything wider than 2560 px is scaled down. "
                + "The original is replaced only if the new file is smaller. Video compression is not included yet.";
        return r;
    }

    public static long compressImages(Context c, List<ScanItem> sel, Progress p) {
        long freed = 0;
        int i = 0;
        for (ScanItem it : sel) {
            i++;
            say(p, "Compressing " + i + "/" + sel.size() + ": " + it.file.getName());
            try {
                freed += compressOne(c, it.file);
            } catch (Throwable t) {
                // skip this file, carry on with the rest
            }
        }
        return freed;
    }

    private static long compressOne(Context c, File f) throws IOException {
        boolean png = f.getName().toLowerCase(Locale.ROOT).endsWith(".png");
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        if (o.outWidth <= 0) return 0;
        int sample = 1;
        while (Math.max(o.outWidth, o.outHeight) / sample > 2560) sample *= 2;

        o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        Bitmap bmp = BitmapFactory.decodeFile(f.getPath(), o);
        if (bmp == null) return 0;

        if (!png) {
            int rot = 0;
            try {
                ExifInterface ex = new ExifInterface(f.getPath());
                int ori = ex.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                if (ori == ExifInterface.ORIENTATION_ROTATE_90) rot = 90;
                else if (ori == ExifInterface.ORIENTATION_ROTATE_180) rot = 180;
                else if (ori == ExifInterface.ORIENTATION_ROTATE_270) rot = 270;
            } catch (IOException ignored) {
            }
            if (rot != 0) {
                Matrix m = new Matrix();
                m.postRotate(rot);
                Bitmap rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
                bmp.recycle();
                bmp = rotated;
            }
        }

        File tmp = new File(f.getParentFile(), "." + f.getName() + ".smtmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            bmp.compress(png ? Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG, png ? 100 : 80, out);
        } catch (IOException e) {
            tmp.delete();
            throw e;
        } finally {
            bmp.recycle();
        }

        long before = f.length();
        long after = tmp.length();
        if (after <= 0 || after >= before) {
            tmp.delete();
            return 0;
        }
        long modified = f.lastModified();
        if (!tmp.renameTo(f)) {      // atomic replace: the original is never deleted first
            tmp.delete();
            return 0;
        }
        f.setLastModified(modified);
        MediaScannerConnection.scanFile(c, new String[]{f.getPath()}, null, null);
        return before - after;
    }

    // ------------------------------------------------------------------
    // 7. Scheduled clean-up (called by CleanJobService and "Run now")
    // ------------------------------------------------------------------
    /** Returns bytes freed, or -1 if storage access has not been granted. */
    public static long cleanNow(Context c) {
        if (!Util.hasAccess(c)) return -1;
        Result r = caches(c, null);
        long freed = 0;
        for (ScanItem it : r.items) {
            if (it.checked) freed += Util.delete(it.file, it.keepRoot);
        }
        Util.prefs(c).edit()
                .putLong("last_run", System.currentTimeMillis())
                .putLong("last_freed", freed)
                .apply();
        return freed;
    }
}
