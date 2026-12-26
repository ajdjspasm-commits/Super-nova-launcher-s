package com.fluentlite.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.CornerPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.util.LruCache;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class AppCache {
    private static final int ICON_PX = 128;
    private static final String INDEX_KEY = "apps_index_v2";
    private static final String SIG_FILE = ".sig";

    private static LruCache<String, Bitmap> mem;
    private static File iconDir;
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static volatile String activeSig = "";
    private static volatile int generation = 0;

    private AppCache() {}

    public static synchronized void init(Context ctx) {
        Context app = ctx.getApplicationContext();
        if (mem == null) {
            int maxKb = (int) Math.min(24 * 1024, (Runtime.getRuntime().maxMemory() / 1024L) / 8L);
            if (maxKb < 4096) maxKb = 4096;
            mem = new LruCache<String, Bitmap>(maxKb) {
                @Override
                protected int sizeOf(String key, Bitmap bmp) {
                    return Math.max(1, bmp.getByteCount() / 1024);
                }
            };
        }
        if (iconDir == null) {
            iconDir = new File(app.getCacheDir(), "icons");
            if (!iconDir.exists()) iconDir.mkdirs();
        }
        ensureSignature(app);
    }

    public static int getGeneration() {
        return generation;
    }

    private static String computeSig(Context ctx) {
        return Prefs.getIconShape(ctx) + "_" + Prefs.getCornerRadius(ctx);
    }

    private static synchronized void ensureSignature(Context ctx) {
        String wanted = computeSig(ctx);
        if (wanted.equals(activeSig)) return;
        File sigFile = new File(iconDir, SIG_FILE);
        String diskSig = "";
        try {
            if (sigFile.exists()) {
                try (java.io.FileInputStream fis = new java.io.FileInputStream(sigFile)) {
                    byte[] b = new byte[(int) Math.min(sigFile.length(), 128)];
                    int n = fis.read(b);
                    if (n > 0) diskSig = new String(b, 0, n, "UTF-8").trim();
                }
            }
        } catch (Throwable ignored) {}
        if (!wanted.equals(diskSig)) {
            wipeDiskAndMem();
            try (FileOutputStream fos = new FileOutputStream(sigFile)) {
                fos.write(wanted.getBytes("UTF-8"));
            } catch (Throwable ignored) {}
        }
        activeSig = wanted;
    }

    public static synchronized void invalidate(Context ctx) {
        init(ctx);
        wipeDiskAndMem();
        String wanted = computeSig(ctx);
        activeSig = wanted;
        try (FileOutputStream fos = new FileOutputStream(new File(iconDir, SIG_FILE))) {
            fos.write(wanted.getBytes("UTF-8"));
        } catch (Throwable ignored) {}
        generation++;
    }

    private static void wipeDiskAndMem() {
        if (mem != null) mem.evictAll();
        if (iconDir != null && iconDir.exists()) {
            File[] files = iconDir.listFiles();
            if (files != null) for (File f : files) {
                try { if (!SIG_FILE.equals(f.getName())) f.delete(); } catch (Throwable ignored) {}
            }
        }
    }

    private static String fileNameFor(String id) {
        return Integer.toHexString(id.hashCode()) + "_" + Math.abs(id.length()) + ".png";
    }

    /** 0ms cached icon lookup: LruCache -> cacheDir PNG (no PM call on UI thread). */
    public static Bitmap getCachedIconFast(Context ctx, String id) {
        init(ctx);
        ensureSignature(ctx);
        Bitmap b = mem.get(id);
        if (b != null && !b.isRecycled()) return b;
        File f = new File(iconDir, fileNameFor(id));
        if (f.exists()) {
            try {
                b = BitmapFactory.decodeFile(f.getAbsolutePath());
                if (b != null) {
                    mem.put(id, b);
                    return b;
                }
            } catch (Throwable ignored) {}
        }
        return null;
    }

    /** Load & process icon in background, save PNG to cacheDir, cache in LruCache. */
    public static void loadIconAsync(Context ctx, AppModel app, IconCallback cb) {
        Bitmap fast = getCachedIconFast(ctx, app.id);
        if (fast != null) {
            cb.onIcon(app.id, fast);
            return;
        }
        final Context appCtx = ctx.getApplicationContext();
        final String sig = activeSig;
        final int gen = generation;
        IO.execute(() -> {
            try {
                Bitmap b = getCachedIconFast(appCtx, app.id);
                if (b == null) {
                    b = renderAndCache(appCtx, app, sig);
                }
                if (b != null && gen == generation) cb.onIcon(app.id, b);
            } catch (Throwable ignored) {}
        });
    }

    public interface IconCallback {
        void onIcon(String id, Bitmap bmp);
    }

    private static Bitmap renderAndCache(Context ctx, AppModel app, String sig) {
        try {
            PackageManager pm = ctx.getPackageManager();
            Drawable d = null;
            try {
                d = pm.getActivityIcon(new ComponentName(app.pkg, app.cls));
            } catch (Throwable t) {
                try { d = pm.getApplicationIcon(app.pkg); } catch (Throwable ignored) {}
            }
            if (d == null) d = pm.getDefaultActivityIcon();
            String shape = Prefs.getIconShape(ctx);
            int radiusPct = Prefs.getCornerRadius(ctx);
            Bitmap out = maskIcon(d, shape, radiusPct);
            if (out != null && sig.equals(activeSig)) {
                mem.put(app.id, out);
                File f = new File(iconDir, fileNameFor(app.id));
                try (FileOutputStream fos = new FileOutputStream(f)) {
                    out.compress(Bitmap.CompressFormat.PNG, 92, fos);
                } catch (Throwable ignored) {}
            }
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    /** Pre-warm disk & memory cache for all apps in background after shape/radius change. */
    public static void warmCacheAsync(Context ctx, List<AppModel> apps, Runnable onDone) {
        final Context appCtx = ctx.getApplicationContext();
        final String sig = computeSig(appCtx);
        IO.execute(() -> {
            for (AppModel a : apps) {
                if (!sig.equals(activeSig)) return;
                if (getCachedIconFast(appCtx, a.id) == null) {
                    renderAndCache(appCtx, a, sig);
                }
            }
            if (onDone != null) onDone.run();
        });
    }

    /** Render any drawable into the selected template (system/squircle/circle/rounded/teardrop/hexagon) + corner radius (0–50%). */
    public static Bitmap maskIcon(Drawable d, String shape, int radiusPct) {
        Bitmap src = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888);
        Canvas sc = new Canvas(src);

        if ("system".equals(shape)) {
            d.setBounds(0, 0, ICON_PX, ICON_PX);
            d.draw(sc);
            return src;
        }

        if (Build.VERSION.SDK_INT >= 26 && d instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable aid = (AdaptiveIconDrawable) d;
            int pad = (int) (ICON_PX * 0.25f);
            Drawable bg = aid.getBackground();
            Drawable fg = aid.getForeground();
            if (bg != null) { bg.setBounds(-pad, -pad, ICON_PX + pad, ICON_PX + pad); bg.draw(sc); }
            else sc.drawColor(Color.WHITE);
            if (fg != null) { fg.setBounds(-pad, -pad, ICON_PX + pad, ICON_PX + pad); fg.draw(sc); }
        } else {
            sc.drawColor(Color.WHITE);
            int inset = (int) (ICON_PX * 0.10f);
            d.setBounds(inset, inset, ICON_PX - inset, ICON_PX - inset);
            d.draw(sc);
        }

        Bitmap out = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));

        float s = ICON_PX;
        float t = Math.max(0f, Math.min(50f, radiusPct)) / 100f; // 0.0 .. 0.5
        float r = s * t;
        RectF rect = new RectF(0, 0, s, s);
        Path path = new Path();

        switch (shape) {
            case "circle":
                path.addCircle(s / 2f, s / 2f, s / 2f, Path.Direction.CW);
                break;
            case "rounded":
                path.addRoundRect(rect, r, r, Path.Direction.CW);
                break;
            case "teardrop": {
                float round = s * Math.max(0.28f, t);
                float sharp = s * Math.min(0.14f, t * 0.35f);
                path.addRoundRect(rect, new float[]{
                        round, round, round, round,
                        sharp, sharp, round, round
                }, Path.Direction.CW);
                break;
            }
            case "hexagon": {
                float cx = s / 2f, cy = s / 2f, rad = s * 0.485f;
                for (int i = 0; i < 6; i++) {
                    double ang = Math.toRadians(60 * i - 90);
                    float x = cx + (float) (rad * Math.cos(ang));
                    float y = cy + (float) (rad * Math.sin(ang));
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                path.close();
                if (radiusPct > 0) p.setPathEffect(new CornerPathEffect(s * t * 0.55f));
                break;
            }
            case "squircle":
            default: {
                float sq = s * Math.max(0.18f, t * 1.15f);
                sq = Math.min(sq, s * 0.48f);
                path.addRoundRect(rect, sq, sq, Path.Direction.CW);
                break;
            }
        }
        c.drawPath(path, p);
        src.recycle();
        return out;
    }

    /** Instant 0ms load of cached app list + labels from SharedPreferences. */
    public static List<AppModel> loadAppsFromPrefs(Context ctx) {
        List<AppModel> list = new ArrayList<>();
        SharedPreferences lp = Prefs.labels(ctx);
        String raw = Prefs.sp(ctx).getString(INDEX_KEY, "");
        if (raw.isEmpty()) return list;
        String[] rows = raw.split("\n");
        for (String row : rows) {
            if (row.isEmpty()) continue;
            String[] p = row.split("\\|", 6);
            if (p.length < 2) continue;
            String pkg = p[0], cls = p[1];
            String id = pkg + "/" + cls;
            String label = lp.getString(id, pkg);
            long inst = p.length > 2 ? parseLong(p[2]) : 0L;
            int cat = p.length > 3 ? (int) parseLong(p[3]) : -1;
            boolean game = p.length > 4 && "1".equals(p[4]);
            list.add(new AppModel(pkg, cls, label, inst, cat, game));
        }
        sortApps(list);
        return list;
    }

    /** Refresh installed apps from PackageManager, persist labels + index in SharedPreferences. */
    public static List<AppModel> refreshAppsFromPm(Context ctx) {
        List<AppModel> list = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        PackageManager pm = ctx.getPackageManager();
        Intent intent = new Intent(Intent.ACTION_MAIN, null);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        String self = ctx.getPackageName();

        List<ResolveInfo> ris = null;
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                ris = pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0));
            } else {
                ris = pm.queryIntentActivities(intent, 0);
            }
        } catch (Throwable ignored) {}
        if (ris == null) ris = new ArrayList<>();

        SharedPreferences.Editor le = Prefs.labels(ctx).edit();
        StringBuilder idx = new StringBuilder();

        for (ResolveInfo ri : ris) {
            try {
                if (ri == null || ri.activityInfo == null) continue;
                String pkg = ri.activityInfo.packageName;
                String cls = ri.activityInfo.name;
                if (pkg == null || cls == null || pkg.equals(self)) continue;
                String id = pkg + "/" + cls;
                if (!seen.add(id)) continue;

                CharSequence cs = ri.loadLabel(pm);
                String label = cs != null ? cs.toString().replace('\n', ' ').trim() : pkg;
                if (label.isEmpty()) label = pkg;

                long inst = 0L;
                int cat = -1;
                boolean game = false;
                try {
                    PackageInfo pi = pm.getPackageInfo(pkg, 0);
                    inst = Math.max(pi.firstInstallTime, pi.lastUpdateTime);
                    ApplicationInfo ai = ri.activityInfo.applicationInfo;
                    if (ai != null) {
                        game = (ai.flags & ApplicationInfo.FLAG_IS_GAME) != 0;
                        if (Build.VERSION.SDK_INT >= 26) cat = ai.category;
                    }
                } catch (Throwable ignored) {}

                le.putString(id, label);
                idx.append(pkg).append('|').append(cls).append('|').append(inst).append('|').append(cat).append('|').append(game ? '1' : '0').append('\n');
                list.add(new AppModel(pkg, cls, label, inst, cat, game));
            } catch (Throwable ignored) {}
        }

        le.apply();
        Prefs.sp(ctx).edit().putString(INDEX_KEY, idx.toString()).apply();
        sortApps(list);
        return list;
    }

    private static void sortApps(List<AppModel> list) {
        Collections.sort(list, Comparator.comparing(a -> a.label.toLowerCase(Locale.ROOT)));
    }

    private static long parseLong(String s) {
        try { return Long.parseLong(s); } catch (Throwable t) { return 0L; }
    }
}
