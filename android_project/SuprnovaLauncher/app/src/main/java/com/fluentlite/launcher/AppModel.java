package com.fluentlite.launcher;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Build;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class AppModel {
    public final String id;          // pkg/cls
    public final String pkg;
    public final String cls;
    public final String label;
    public final long installTime;
    public final int categoryHint;   // ApplicationInfo.category on API 26+, else -1
    public final boolean isGameFlag;

    public AppModel(String pkg, String cls, String label, long installTime, int categoryHint, boolean isGameFlag) {
        this.pkg = pkg;
        this.cls = cls;
        this.id = pkg + "/" + cls;
        this.label = label == null ? pkg : label;
        this.installTime = installTime;
        this.categoryHint = categoryHint;
        this.isGameFlag = isGameFlag;
    }

    public static final String CAT_SOCIAL = "social";
    public static final String CAT_GAMES = "games";
    public static final String CAT_TOOLS = "tools";
    public static final String CAT_MEDIA = "media";
    public static final String CAT_PRODUCTIVITY = "productivity";
    public static final String CAT_SYSTEM = "system";

    private static final String[] KW_GAMES = {
            "game", "pubg", "freefire", "minecraft", "roblox", "fifa", "pes", "efootball", "clash", "brawl",
            "candy", "callofduty", "cod", "asphalt", "racing", "chess", "ludo", "subway", "temple", "genshin",
            "fortnite", "gta", "soccer", "football", "puzzle", "arcade", "play.games", "gaming", "arena", "kombat"
    };
    private static final String[] KW_SOCIAL = {
            "whatsapp", "telegram", "facebook", "fb.", "katana", "orca", "instagram", "messenger", "twitter",
            "snapchat", "tiktok", "musically", "viber", "signal", "discord", "linkedin", "reddit", "imo", "wechat",
            "line", "threads", "dialer", "phone", "contacts", "mms", "sms", "messaging", "tango", "skype",
            "zoom", "meet", "teams", "botim", "واتس", "تلي", "فيس", "انست", "رسائل", "هاتف"
    };
    private static final String[] KW_MEDIA = {
            "youtube", "netflix", "spotify", "soundcloud", "music", "video", "player", "vlc", "mxplayer", "twitch",
            "prime", "disney", "shahid", "anghami", "radio", "podcast", "movie", "cinema", "deezer", "tidal",
            "tv", "watch", "iptv", "tubi", "vanced", "revanced", "camera", "photo", "gallery", "picsart",
            "snapseed", "lightroom", "capcut", "inshot", "kinemaster", "editor", "selfie", "image", "dcim",
            "يوتيوب", "موسيقى", "افلام", "كاميرا", "صور"
    };
    private static final String[] KW_PRODUCTIVITY = {
            "note", "keep", "task", "todo", "calendar", "mail", "gmail", "outlook", "docs", "word", "excel",
            "office", "drive", "pdf", "scan", "translate", "notion", "trello", "slack", "canva", "book",
            "reader", "kindle", "bank", "pay", "wallet", "cash", "instapay", "vodafone", "orange", "etisalat",
            "ملاحظات", "بريد", "تقويم", "ملفات"
    };
    private static final String[] KW_SYSTEM = {
            "settings", "store", "vending", "market", "updater", "systemui", "security", "launcher",
            "permission", "sim", "stk", "device", "theme", "backup", "digitalwellbeing", "gms", "android.settings",
            "الإعدادات", "إعدادات", "متجر", "النظام"
    };

    public static List<String> categoryKeys() {
        return Arrays.asList(CAT_SOCIAL, CAT_GAMES, CAT_TOOLS, CAT_MEDIA, CAT_PRODUCTIVITY, CAT_SYSTEM);
    }

    public static String classify(AppModel a) {
        if (a.isGameFlag) return CAT_GAMES;
        if (Build.VERSION.SDK_INT >= 26) {
            switch (a.categoryHint) {
                case ApplicationInfo.CATEGORY_GAME: return CAT_GAMES;
                case ApplicationInfo.CATEGORY_SOCIAL: return CAT_SOCIAL;
                case ApplicationInfo.CATEGORY_IMAGE:
                case ApplicationInfo.CATEGORY_VIDEO:
                case ApplicationInfo.CATEGORY_AUDIO: return CAT_MEDIA;
                case ApplicationInfo.CATEGORY_PRODUCTIVITY:
                case ApplicationInfo.CATEGORY_NEWS: return CAT_PRODUCTIVITY;
                case ApplicationInfo.CATEGORY_MAPS:
                case ApplicationInfo.CATEGORY_ACCESSIBILITY: return CAT_TOOLS;
                default: break;
            }
        }
        String key = (a.pkg + " " + a.label).toLowerCase(Locale.ROOT);
        if (matches(key, KW_GAMES)) return CAT_GAMES;
        if (matches(key, KW_SOCIAL)) return CAT_SOCIAL;
        if (matches(key, KW_MEDIA)) return CAT_MEDIA;
        if (matches(key, KW_PRODUCTIVITY)) return CAT_PRODUCTIVITY;
        if (matches(key, KW_SYSTEM)) return CAT_SYSTEM;
        return CAT_TOOLS;
    }

    private static boolean matches(String hay, String[] needles) {
        for (String n : needles) if (hay.contains(n)) return true;
        return false;
    }

    public static Map<String, List<AppModel>> buildCategories(Context ctx, List<AppModel> apps) {
        Map<String, List<AppModel>> map = new LinkedHashMap<>();
        List<String> keys = categoryKeys();
        for (String k : keys) map.put(k, new ArrayList<>());

        for (AppModel a : apps) {
            String overrideCat = ctx != null ? Prefs.getAppCategoryOverride(ctx, a.id) : null;
            String cat = (overrideCat != null && map.containsKey(overrideCat)) ? overrideCat : classify(a);
            List<AppModel> bucket = map.get(cat);
            if (bucket != null) bucket.add(a);
        }

        // Remove empty buckets for a crisp Bento folder layout
        List<String> empty = new ArrayList<>();
        for (Map.Entry<String, List<AppModel>> e : map.entrySet()) {
            if (e.getValue().isEmpty()) empty.add(e.getKey());
        }
        for (String k : empty) map.remove(k);
        return map;
    }

    public static String getCategoryTitle(Context ctx, String key) {
        if (ctx != null) {
            String custom = Prefs.getCustomCategoryName(ctx, key);
            if (custom != null && !custom.isEmpty()) return custom;
        }
        return ctx != null ? ctx.getString(categoryTitleRes(key)) : key;
    }

    public static int categoryTitleRes(String key) {
        switch (key) {
            case CAT_SOCIAL: return R.string.cat_social;
            case CAT_GAMES: return R.string.cat_games;
            case CAT_MEDIA: return R.string.cat_media;
            case CAT_PRODUCTIVITY: return R.string.cat_productivity;
            case CAT_SYSTEM: return R.string.cat_system;
            case CAT_TOOLS:
            default: return R.string.cat_tools;
        }
    }

    public static List<String> allShapes() {
        return Arrays.asList("system", "squircle", "circle", "rounded", "teardrop", "hexagon");
    }

    public static int shapeLabelRes(String shape) {
        switch (shape) {
            case "system": return R.string.shape_system;
            case "squircle": return R.string.shape_squircle;
            case "circle": return R.string.shape_circle;
            case "rounded": return R.string.shape_rounded;
            case "teardrop": return R.string.shape_teardrop;
            case "hexagon": return R.string.shape_hexagon;
            default: return R.string.shape_squircle;
        }
    }
}
