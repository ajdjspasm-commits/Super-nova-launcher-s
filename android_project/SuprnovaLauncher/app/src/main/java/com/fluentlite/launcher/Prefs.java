package com.fluentlite.launcher;

import android.app.Activity;
import android.app.UiModeManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class Prefs {
    public static final String PREF_NAME = "fluentlite_prefs";
    public static final String LABELS_PREF = "fluentlite_labels";

    private static SharedPreferences sp;
    private static SharedPreferences labels;

    private Prefs() {}

    public static void init(Context ctx) {
        if (sp == null) sp = ctx.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        if (labels == null) labels = ctx.getApplicationContext().getSharedPreferences(LABELS_PREF, Context.MODE_PRIVATE);
    }

    public static SharedPreferences sp(Context ctx) {
        init(ctx);
        return sp;
    }

    public static SharedPreferences labels(Context ctx) {
        init(ctx);
        return labels;
    }

    public static String getTheme(Context c) { return sp(c).getString("theme", "dark"); }
    public static void setTheme(Context c, String v) { sp(c).edit().putString("theme", v).apply(); }

    /** Apply Light / Dark / AMOLED / System theme cleanly across Android 7-16 without AndroidX. */
    @SuppressWarnings("deprecation")
    public static void applyNightMode(Activity activity) {
        try {
            String t = getTheme(activity);
            if (Build.VERSION.SDK_INT >= 31) {
                UiModeManager um = (UiModeManager) activity.getSystemService(Context.UI_MODE_SERVICE);
                if (um != null) {
                    if ("light".equals(t)) um.setApplicationNightMode(UiModeManager.MODE_NIGHT_NO);
                    else if ("dark".equals(t) || "amoled".equals(t)) um.setApplicationNightMode(UiModeManager.MODE_NIGHT_YES);
                    else um.setApplicationNightMode(UiModeManager.MODE_NIGHT_AUTO);
                    return;
                }
            }
            Configuration cfg = new Configuration(activity.getResources().getConfiguration());
            int mask = cfg.uiMode & ~Configuration.UI_MODE_NIGHT_MASK;
            if ("light".equals(t)) cfg.uiMode = mask | Configuration.UI_MODE_NIGHT_NO;
            else if ("dark".equals(t) || "amoled".equals(t)) cfg.uiMode = mask | Configuration.UI_MODE_NIGHT_YES;
            activity.getResources().updateConfiguration(cfg, activity.getResources().getDisplayMetrics());
        } catch (Throwable ignored) {}
    }

    public static void resetSearchPillPos(Context c) {
        sp(c).edit().remove("search_tx").remove("search_ty").apply();
    }

    public static boolean isLayoutLocked(Context c) { return sp(c).getBoolean("lock_layout", false); }
    public static void setLayoutLocked(Context c, boolean v) { sp(c).edit().putBoolean("lock_layout", v).apply(); }

    public static String getIconShape(Context c) { return sp(c).getString("icon_shape", "squircle"); }
    public static void setIconShape(Context c, String v) { sp(c).edit().putString("icon_shape", v).apply(); }

    // 0% to 50%
    public static int getCornerRadius(Context c) { return clamp(sp(c).getInt("icon_corner_radius", 24), 0, 50); }
    public static void setCornerRadius(Context c, int v) { sp(c).edit().putInt("icon_corner_radius", clamp(v, 0, 50)).apply(); }

    public static String getDrawerStyle(Context c) { return sp(c).getString("drawer_style", "grid"); }
    public static void setDrawerStyle(Context c, String v) { sp(c).edit().putString("drawer_style", v).apply(); }

    public static int getHomeCols(Context c) { return clamp(sp(c).getInt("home_cols", 4), 3, 6); }
    public static void setHomeCols(Context c, int v) { sp(c).edit().putInt("home_cols", clamp(v, 3, 6)).apply(); }

    public static boolean showHomeLabels(Context c) { return sp(c).getBoolean("home_labels", true); }
    public static void setHomeLabels(Context c, boolean v) { sp(c).edit().putBoolean("home_labels", v).apply(); }

    public static boolean showSearchBar(Context c) { return sp(c).getBoolean("show_search_bar", true); }
    public static void setShowSearchBar(Context c, boolean v) { sp(c).edit().putBoolean("show_search_bar", v).apply(); }

    public static boolean isFeedEnabled(Context c) { return sp(c).getBoolean("feed_enabled", true); }
    public static void setFeedEnabled(Context c, boolean v) { sp(c).edit().putBoolean("feed_enabled", v).apply(); }

    public static boolean isReducedAnim(Context c) { return sp(c).getBoolean("reduced_anim", false); }
    public static void setReducedAnim(Context c, boolean v) { sp(c).edit().putBoolean("reduced_anim", v).apply(); }

    // Per-app custom label overrides
    public static String getCustomLabel(Context c, String appId) {
        return getMapValue(c, "custom_labels", appId);
    }

    public static void setCustomLabel(Context c, String appId, String label) {
        setMapValue(c, "custom_labels", appId, label);
    }

    // Custom category titles (user rename)
    public static String getCustomCategoryName(Context c, String catKey) {
        return getMapValue(c, "custom_cat_names", catKey);
    }

    public static void setCustomCategoryName(Context c, String catKey, String name) {
        setMapValue(c, "custom_cat_names", catKey, name);
    }

    // Move app between categories
    public static String getAppCategoryOverride(Context c, String appId) {
        return getMapValue(c, "app_cat_overrides", appId);
    }

    public static void setAppCategoryOverride(Context c, String appId, String catKey) {
        setMapValue(c, "app_cat_overrides", appId, catKey);
    }

    private static String getMapValue(Context c, String prefKey, String entryKey) {
        try {
            JSONObject o = new JSONObject(sp(c).getString(prefKey, "{}"));
            String v = o.optString(entryKey, "");
            return v.isEmpty() ? null : v;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void setMapValue(Context c, String prefKey, String entryKey, String value) {
        try {
            JSONObject o = new JSONObject(sp(c).getString(prefKey, "{}"));
            if (value == null || value.trim().isEmpty()) {
                o.remove(entryKey);
            } else {
                o.put(entryKey, value.trim());
            }
            sp(c).edit().putString(prefKey, o.toString()).apply();
        } catch (Throwable ignored) {}
    }

    public static Set<String> getSet(Context c, String key) {
        return new LinkedHashSet<>(sp(c).getStringSet(key, new LinkedHashSet<>()));
    }

    public static void toggleInSet(Context c, String key, String item, int max) {
        Set<String> s = getSet(c, key);
        if (s.contains(item)) s.remove(item);
        else if (max <= 0 || s.size() < max) s.add(item);
        sp(c).edit().putStringSet(key, s).apply();
    }

    public static void bumpLaunch(Context c, String id) {
        String key = "freq_" + id;
        int n = sp(c).getInt(key, 0);
        sp(c).edit().putInt(key, n + 1).apply();
    }

    public static int getLaunchCount(Context c, String id) {
        return sp(c).getInt("freq_" + id, 0);
    }

    public static List<String> getList(Context c, String key) {
        List<String> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp(c).getString(key, "[]"));
            for (int i = 0; i < a.length(); i++) out.add(a.getString(i));
        } catch (Throwable ignored) {}
        return out;
    }

    public static void saveList(Context c, String key, List<String> list) {
        JSONArray a = new JSONArray();
        for (String s : list) a.put(s);
        sp(c).edit().putString(key, a.toString()).apply();
    }

    public static String exportJson(Context c) {
        try {
            JSONObject o = new JSONObject();
            o.put("theme", getTheme(c));
            o.put("icon_shape", getIconShape(c));
            o.put("icon_corner_radius", getCornerRadius(c));
            o.put("drawer_style", getDrawerStyle(c));
            o.put("home_cols", getHomeCols(c));
            o.put("home_labels", showHomeLabels(c));
            o.put("show_search_bar", showSearchBar(c));
            o.put("lock_layout", isLayoutLocked(c));
            o.put("feed_enabled", isFeedEnabled(c));
            o.put("reduced_anim", isReducedAnim(c));
            o.put("pinned", new JSONArray(getSet(c, "pinned_apps")));
            o.put("dock", new JSONArray(getSet(c, "dock_apps")));
            o.put("hidden", new JSONArray(getSet(c, "hidden_apps")));
            o.put("custom_labels", new JSONObject(sp(c).getString("custom_labels", "{}")));
            o.put("custom_cat_names", new JSONObject(sp(c).getString("custom_cat_names", "{}")));
            o.put("app_cat_overrides", new JSONObject(sp(c).getString("app_cat_overrides", "{}")));
            o.put("notes", new JSONArray(getList(c, "sticky_notes")));
            o.put("tasks", new JSONArray(getList(c, "quick_tasks")));
            return o.toString(2);
        } catch (Throwable t) {
            return "{}";
        }
    }

    public static boolean importJson(Context c, String json) {
        try {
            JSONObject o = new JSONObject(json);
            SharedPreferences.Editor e = sp(c).edit();
            if (o.has("theme")) e.putString("theme", o.getString("theme"));
            if (o.has("icon_shape")) e.putString("icon_shape", o.getString("icon_shape"));
            if (o.has("icon_corner_radius")) e.putInt("icon_corner_radius", clamp(o.getInt("icon_corner_radius"), 0, 50));
            if (o.has("drawer_style")) e.putString("drawer_style", o.getString("drawer_style"));
            if (o.has("home_cols")) e.putInt("home_cols", clamp(o.getInt("home_cols"), 3, 6));
            if (o.has("home_labels")) e.putBoolean("home_labels", o.getBoolean("home_labels"));
            if (o.has("show_search_bar")) e.putBoolean("show_search_bar", o.getBoolean("show_search_bar"));
            if (o.has("lock_layout")) e.putBoolean("lock_layout", o.getBoolean("lock_layout"));
            if (o.has("feed_enabled")) e.putBoolean("feed_enabled", o.getBoolean("feed_enabled"));
            if (o.has("reduced_anim")) e.putBoolean("reduced_anim", o.getBoolean("reduced_anim"));
            if (o.has("pinned")) e.putStringSet("pinned_apps", toSet(o.getJSONArray("pinned")));
            if (o.has("dock")) e.putStringSet("dock_apps", toSet(o.getJSONArray("dock")));
            if (o.has("hidden")) e.putStringSet("hidden_apps", toSet(o.getJSONArray("hidden")));
            if (o.has("custom_labels")) e.putString("custom_labels", o.getJSONObject("custom_labels").toString());
            if (o.has("custom_cat_names")) e.putString("custom_cat_names", o.getJSONObject("custom_cat_names").toString());
            if (o.has("app_cat_overrides")) e.putString("app_cat_overrides", o.getJSONObject("app_cat_overrides").toString());
            if (o.has("notes")) e.putString("sticky_notes", o.getJSONArray("notes").toString());
            if (o.has("tasks")) e.putString("quick_tasks", o.getJSONArray("tasks").toString());
            e.apply();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static Set<String> toSet(JSONArray a) {
        Set<String> s = new LinkedHashSet<>();
        if (a != null) for (int i = 0; i < a.length(); i++) {
            String v = a.optString(i, null);
            if (v != null && !v.isEmpty()) s.add(v);
        }
        return s;
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
