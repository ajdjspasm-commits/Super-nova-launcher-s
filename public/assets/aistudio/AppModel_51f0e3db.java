package com.fluentlite.launcher;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Build;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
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

    public static final String CAT_RECENT = "recent";
    public static final String CAT_SOCIAL = "social";
    public static final String CAT_TOOLS = "tools";
    public static final String CAT_ENTERTAINMENT = "entertainment";
    public static final String CAT_PHOTOGRAPHY = "photography";
    public static final String CAT_GAMES = "games";
    public static final String CAT_OTHER = "other";

    private static final String[] KW_GAMES = {
            "game", "pubg", "freefire", "minecraft", "roblox", "fifa", "pes", "efootball", "clash", "brawl",
            "candy", "callofduty", "cod", "asphalt", "racing", "chess", "ludo", "subway", "temple", "genshin",
            "fortnite", "gta", "soccer", "football", "puzzle", "arcade", "play.games", "gaming", "arena", "kombat"
    };
    private static final String[] KW_PHOTO = {
            "camera", "photo", "gallery", "picsart", "snapseed", "lightroom", "canva", "capcut", "inshot",
            "kinemaster", "editor", "filter", "beauty", "selfie", "image", "vsco", "collage", "remini", "prisma",
            "lens", "pic", "media.provider", "dcim", "كاميرا", "صور", "تعديل"
    };
    private static final String[] KW_SOCIAL = {
            "whatsapp", "telegram", "facebook", "fb.", "katana", "orca", "instagram", "messenger", "twitter",
            "snapchat", "tiktok", "musically", "viber", "signal", "discord", "linkedin", "reddit", "imo", "wechat",
            "line", "threads", "dialer", "phone", "contacts", "mms", "sms", "messaging", "mail", "gmail", "outlook",
            "tango", "skype", "zoom", "meet", "teams", "botim", "واتس", "تلي", "فيس", "انست"
    };
    private static final String[] KW_ENTERTAINMENT = {
            "youtube", "netflix", "spotify", "soundcloud", "music", "video", "player", "vlc", "mxplayer", "twitch",
            "prime", "disney", "shahid", "anghami", "radio", "podcast", "movie", "cinema", "news", "book", "reader",
            "kindle", "deezer", "tidal", "tv", "watch", "iptv", "tubi", "vanced", "revanced", "يوتيوب", "موسيقى", "افلام"
    };
    private static final String[] KW_TOOLS = {
            "calc", "clock", "alarm", "calendar", "files", "filemanager", "explorer", "settings", "note", "keep",
            "task", "todo", "translate", "browser", "chrome", "firefox", "edge", "brave", "opera", "maps", "weather",
            "compass", "flash", "torch", "qr", "scan", "pdf", "docs", "word", "excel", "office", "drive", "zip", "rar",
            "vpn", "backup", "clean", "tool", "util", "bank", "pay", "wallet", "cash", "instapay", "vodafone", "orange",
            "etisalat", "security", "recorder", "keyboard", "gboard", "launcher", "store", "vending", "market", "حاسب", "ساعة"
    };

    public static String classify(AppModel a) {
        if (a.isGameFlag) return CAT_GAMES;
        if (Build.VERSION.SDK_INT >= 26) {
            switch (a.categoryHint) {
                case ApplicationInfo.CATEGORY_GAME: return CAT_GAMES;
                case ApplicationInfo.CATEGORY_SOCIAL: return CAT_SOCIAL;
                case ApplicationInfo.CATEGORY_IMAGE: return CAT_PHOTOGRAPHY;
                case ApplicationInfo.CATEGORY_VIDEO:
                case ApplicationInfo.CATEGORY_AUDIO:
                case ApplicationInfo.CATEGORY_NEWS: return CAT_ENTERTAINMENT;
                case ApplicationInfo.CATEGORY_PRODUCTIVITY:
                case ApplicationInfo.CATEGORY_MAPS:
                case ApplicationInfo.CATEGORY_ACCESSIBILITY: return CAT_TOOLS;
                default: break;
            }
        }
        String key = (a.pkg + " " + a.label).toLowerCase(Locale.ROOT);
        if (matches(key, KW_GAMES)) return CAT_GAMES;
        if (matches(key, KW_PHOTO)) return CAT_PHOTOGRAPHY;
        if (matches(key, KW_SOCIAL)) return CAT_SOCIAL;
        if (matches(key, KW_ENTERTAINMENT)) return CAT_ENTERTAINMENT;
        if (matches(key, KW_TOOLS)) return CAT_TOOLS;
        return CAT_OTHER;
    }

    private static boolean matches(String hay, String[] needles) {
        for (String n : needles) if (hay.contains(n)) return true;
        return false;
    }

    public static Map<String, List<AppModel>> buildCategories(List<AppModel> apps) {
        Map<String, List<AppModel>> map = new LinkedHashMap<>();
        String[] order = {CAT_RECENT, CAT_SOCIAL, CAT_TOOLS, CAT_ENTERTAINMENT, CAT_PHOTOGRAPHY, CAT_GAMES, CAT_OTHER};
        for (String k : order) map.put(k, new ArrayList<>());

        List<AppModel> byInstall = new ArrayList<>(apps);
        Collections.sort(byInstall, (x, y) -> Long.compare(y.installTime, x.installTime));
        long cutoff = System.currentTimeMillis() - (14L * 24L * 3600L * 1000L);
        for (AppModel a : byInstall) {
            if (a.installTime >= cutoff || map.get(CAT_RECENT).size() < 8) {
                map.get(CAT_RECENT).add(a);
                if (map.get(CAT_RECENT).size() >= 12) break;
            }
        }

        for (AppModel a : apps) {
            String cat = classify(a);
            List<AppModel> bucket = map.get(cat);
            if (bucket != null) bucket.add(a);
        }

        // Remove empty buckets (keep the core 6 only if non-empty, or show empty-free cleanly)
        List<String> empty = new ArrayList<>();
        for (Map.Entry<String, List<AppModel>> e : map.entrySet()) {
            if (e.getValue().isEmpty()) empty.add(e.getKey());
        }
        for (String k : empty) map.remove(k);
        return map;
    }

    public static int categoryTitleRes(String key) {
        switch (key) {
            case CAT_RECENT: return R.string.cat_recent;
            case CAT_SOCIAL: return R.string.cat_social;
            case CAT_TOOLS: return R.string.cat_tools;
            case CAT_ENTERTAINMENT: return R.string.cat_entertainment;
            case CAT_PHOTOGRAPHY: return R.string.cat_photography;
            case CAT_GAMES: return R.string.cat_games;
            default: return R.string.cat_other;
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
