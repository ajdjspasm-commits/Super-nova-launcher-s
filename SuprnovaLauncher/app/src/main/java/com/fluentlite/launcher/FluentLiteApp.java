package com.fluentlite.launcher;

import android.app.Application;
import android.util.Log;

public class FluentLiteApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try {
                Log.e("FluentLite", "Uncaught in " + (t != null ? t.getName() : "?"), e);
            } catch (Throwable ignored) {}
            if (prev != null && t != null) {
                try { prev.uncaughtException(t, e); } catch (Throwable ignored) {}
            }
        });
        try {
            Prefs.init(this);
            AppCache.init(this);
        } catch (Throwable ignored) {}
    }
}
