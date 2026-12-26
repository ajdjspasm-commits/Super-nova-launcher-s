package com.fluentlite.launcher;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.os.SystemClock;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.StyleSpan;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService bg = Executors.newSingleThreadExecutor();

    private static final String SETTINGS_TILE_PKG = "__suprnova__";
    private static final String SETTINGS_TILE_CLS = "settings";
    private static final int REQUEST_PICK_ICON = 4041;
    private static final long DRAWER_ANIM_MS = 250L;
    private static final long PAGER_ANIM_MS = 220L;
    private static final int DRAWER_OFFSCREEN_PAGE_LIMIT = 1;
    private static final float PAGER_SWIPE_THRESHOLD_RATIO = 0.30f;

    // Smooth physics spring-like deceleration curve (no jarring bounce, crisp 250ms feel)
    private static final Interpolator SPRING_INTERP = new PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f);

    private List<AppModel> allApps = new ArrayList<>();
    private final List<AppModel> drawerFiltered = new ArrayList<>();
    private final List<AppModel> homeApps = new ArrayList<>();
    private AppModel settingsTileItem;
    private AppModel pendingIconEditApp;
    private Bitmap settingsIconBmp;
    private int drawerTab = 0; // 0 = All Apps, 1 = Smart Categories
    private int lastCacheGen = -1;
    private String appliedTheme = "dark";
    private boolean categoriesDirty = true;
    private int pagerAnimGen = 0;

    private View rootContainer, homeLayer, clockContainer, drawerSheet, drawerPager, pageAllApps, pageCategories, homeSearchPill, emptyHomeHint;
    private View dotAllApps, dotCategories, drawerPageIndicator;
    private TextView clockText, clockAmPm, dateText, drawerEmpty, alphaBubble;
    private GridView homeGrid, drawerGrid;
    private LinearLayout dockRow, categoriesContainer, alphaScroller;
    private final List<String> alphaLetters = new ArrayList<>();
    private final List<Integer> alphaPositions = new ArrayList<>();
    private String lastAlphaLetter = "";
    private boolean isScrubbingAlpha = false;

    private AppAdapter homeAdapter;
    private AppAdapter drawerAdapter;

    private int touchSlop;
    private int minFlingVelX;
    private int longPressTimeout;

    private VelocityTracker velocityTracker;
    private float dSwipeX, dSwipeY;
    private boolean dSwipeHoriz = false, dSwipeDown = false, dSwipeVertScroll = false, dAlphaTouchActive = false, dSwipeCancelSent = false, dIgnoreHome = false;
    private boolean isSearchPillTouch = false, isDraggingSearchPill = false;
    private long lastSearchDragEndMs = 0L;

    private final BroadcastReceiver pkgReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshAppsAsync();
        }
    };

    private final BroadcastReceiver timeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateClock();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        appliedTheme = Prefs.getTheme(this);
        Prefs.applyNightMode(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        ViewConfiguration vc = ViewConfiguration.get(this);
        touchSlop = vc.getScaledTouchSlop();
        minFlingVelX = Math.max(dp(220), vc.getScaledMinimumFlingVelocity() * 3);
        longPressTimeout = ViewConfiguration.getLongPressTimeout();

        bindViews();
        applyInsets();
        setupAdapters();
        setupListeners();
        updateClock();

        // 0ms instant load from SharedPreferences + cacheDir/LruCache
        allApps = AppCache.loadAppsFromPrefs(this);
        lastCacheGen = AppCache.getGeneration();
        rebuildUiLists();

        registerReceiversSafe();
        refreshAppsAsync();
        restoreSearchPillPos();
        promptDefaultLauncherIfFirstRun();
    }

    private void bindViews() {
        rootContainer = findViewById(R.id.rootContainer);
        homeLayer = findViewById(R.id.homeLayer);
        clockContainer = findViewById(R.id.clockContainer);
        drawerSheet = findViewById(R.id.drawerSheet);
        drawerPager = findViewById(R.id.drawerPager);
        pageAllApps = findViewById(R.id.pageAllApps);
        pageCategories = findViewById(R.id.pageCategories);
        dotAllApps = findViewById(R.id.dotAllApps);
        dotCategories = findViewById(R.id.dotCategories);
        drawerPageIndicator = findViewById(R.id.drawerPageIndicator);
        alphaScroller = findViewById(R.id.alphaScroller);
        alphaBubble = findViewById(R.id.alphaBubble);
        homeSearchPill = findViewById(R.id.homeSearchPill);
        emptyHomeHint = findViewById(R.id.emptyHomeHint);
        clockText = findViewById(R.id.clockText);
        clockAmPm = findViewById(R.id.clockAmPm);
        // Elegant natural weight (no overly heavy black weight)
        if (Build.VERSION.SDK_INT >= 28) {
            clockText.setTypeface(Typeface.create(Typeface.SANS_SERIF, 500, false));
        } else {
            clockText.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        }
        dateText = findViewById(R.id.dateText);
        drawerEmpty = findViewById(R.id.drawerEmpty);
        TextView homeSearchLabel = findViewById(R.id.homeSearchLabel);
        if (homeSearchLabel != null) {
            SpannableString styled = new SpannableString("supr search");
            styled.setSpan(new StyleSpan(Typeface.BOLD), 0, 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            styled.setSpan(new StyleSpan(Typeface.NORMAL), 5, styled.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            homeSearchLabel.setText(styled);
        }
        homeGrid = findViewById(R.id.homeGrid);
        drawerGrid = findViewById(R.id.drawerGrid);
        dockRow = findViewById(R.id.dockRow);
        categoriesContainer = findViewById(R.id.categoriesContainer);

        drawerPager.post(() -> positionPagerImmediate(drawerTab));
    }

    @SuppressWarnings("deprecation")
    private void applyInsets() {
        try {
            Window w = getWindow();
            if (w != null) {
                w.setStatusBarColor(Color.TRANSPARENT);
                w.setNavigationBarColor(Color.TRANSPARENT);
                if (Build.VERSION.SDK_INT >= 29) {
                    w.setNavigationBarContrastEnforced(false);
                    w.setStatusBarContrastEnforced(false);
                }
                if (Build.VERSION.SDK_INT >= 30) {
                    w.setDecorFitsSystemWindows(false);
                } else {
                    w.getDecorView().setSystemUiVisibility(
                            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    );
                }
            }
            // Keep root completely Edge-to-Edge; apply safe insets to inner layers so bars stay transparent
            rootContainer.setOnApplyWindowInsetsListener((v, insets) -> {
                int top = insets.getSystemWindowInsetTop();
                int bottom = insets.getSystemWindowInsetBottom();
                if (Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets sb = insets.getInsets(WindowInsets.Type.systemBars());
                    top = sb.top;
                    bottom = sb.bottom;
                }
                homeLayer.setPadding(dp(16), top, dp(16), bottom);
                pageAllApps.setPadding(0, top + dp(8), 0, 0);
                pageCategories.setPadding(dp(12), top + dp(12), dp(12), bottom + dp(20));
                if (drawerPageIndicator != null) {
                    ViewGroup.MarginLayoutParams ml = (ViewGroup.MarginLayoutParams) drawerPageIndicator.getLayoutParams();
                    ml.bottomMargin = bottom + dp(10);
                    drawerPageIndicator.setLayoutParams(ml);
                }
                return insets;
            });
        } catch (Throwable ignored) {}
    }

    private void setupAdapters() {
        homeAdapter = new AppAdapter(homeApps, true);
        homeGrid.setAdapter(homeAdapter);

        drawerAdapter = new AppAdapter(drawerFiltered, false);
        drawerGrid.setAdapter(drawerAdapter);
    }

    private void setupListeners() {
        findViewById(R.id.btnDrawer).setOnClickListener(v -> openDrawer(0));

        // Clock tap opens default Clock / Alarm app automatically
        if (clockContainer != null) {
            clockContainer.setOnClickListener(v -> openDefaultClockApp());
        }

        // Fixed Search Pill: ONLY drags after LONG PRESS (and only when Home layout is unlocked)
        // Quick tap opens supr search dialog.
        homeSearchPill.setOnTouchListener(new View.OnTouchListener() {
            private float sx, sy, startTx, startTy;
            private boolean dragArmed = false;
            private boolean cancelledByMove = false;

            private final Runnable armDragRunnable = new Runnable() {
                @Override
                public void run() {
                    if (Prefs.isLayoutLocked(MainActivity.this)) {
                        cancelledByMove = true;
                        Toast.makeText(MainActivity.this, R.string.layout_locked_toast, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    dragArmed = true;
                    isDraggingSearchPill = true;
                    homeSearchPill.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    homeSearchPill.animate()
                            .scaleX(1.04f)
                            .scaleY(1.04f)
                            .alpha(0.92f)
                            .setDuration(100)
                            .start();
                    if (homeSearchPill.getParent() != null) {
                        homeSearchPill.getParent().requestDisallowInterceptTouchEvent(true);
                    }
                }
            };

            @Override
            public boolean onTouch(View v, MotionEvent ev) {
                switch (ev.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        isSearchPillTouch = true;
                        isDraggingSearchPill = false;
                        dIgnoreHome = true;
                        if (v.getParent() != null) {
                            v.getParent().requestDisallowInterceptTouchEvent(true);
                        }
                        v.setTranslationZ(dp(12));
                        sx = ev.getRawX();
                        sy = ev.getRawY();
                        startTx = v.getTranslationX();
                        startTy = v.getTranslationY();
                        dragArmed = false;
                        cancelledByMove = false;
                        ui.removeCallbacks(armDragRunnable);
                        ui.postDelayed(armDragRunnable, longPressTimeout);
                        return true;

                    case MotionEvent.ACTION_MOVE: {
                        dIgnoreHome = true;
                        float dx = ev.getRawX() - sx;
                        float dy = ev.getRawY() - sy;
                        if (!dragArmed) {
                            if (Math.abs(dx) > touchSlop || Math.abs(dy) > touchSlop) {
                                ui.removeCallbacks(armDragRunnable);
                                cancelledByMove = true;
                            }
                            return true;
                        }
                        float[] clamped = clampSearchTranslation(v, startTx + dx, startTy + dy);
                        v.setTranslationX(clamped[0]);
                        v.setTranslationY(clamped[1]);
                        return true;
                    }

                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        ui.removeCallbacks(armDragRunnable);
                        boolean wasDragged = dragArmed || isDraggingSearchPill;
                        if (wasDragged) {
                            lastSearchDragEndMs = SystemClock.uptimeMillis();
                            dragArmed = false;
                            v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(120).start();
                            Prefs.sp(MainActivity.this).edit()
                                    .putFloat("search_tx", v.getTranslationX())
                                    .putFloat("search_ty", v.getTranslationY())
                                    .apply();
                        } else if (cancelledByMove) {
                            lastSearchDragEndMs = SystemClock.uptimeMillis();
                        } else if (ev.getActionMasked() == MotionEvent.ACTION_UP) {
                            showSearchDialog();
                        }
                        isSearchPillTouch = false;
                        isDraggingSearchPill = false;
                        v.setTranslationZ(0f);
                        return true;
                }
                return false;
            }
        });

        // Clicking subtle bottom indicator dots also switches page smoothly
        if (dotAllApps != null) dotAllApps.setOnClickListener(v -> switchDrawerTab(0, true));
        if (dotCategories != null) dotCategories.setOnClickListener(v -> switchDrawerTab(1, true));

        // Fast Alphabet Scroller touch scrubbing
        if (alphaScroller != null) {
            alphaScroller.setOnTouchListener((v, ev) -> {
                if (alphaLetters.isEmpty()) return false;
                switch (ev.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                    case MotionEvent.ACTION_MOVE: {
                        isScrubbingAlpha = true;
                        if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(true);
                        int h = Math.max(1, v.getHeight() - v.getPaddingTop() - v.getPaddingBottom());
                        float relY = Math.max(0f, Math.min(h - 1, ev.getY() - v.getPaddingTop()));
                        int idx = Math.min(alphaLetters.size() - 1, Math.max(0, (int) ((relY / h) * alphaLetters.size())));
                        String letter = alphaLetters.get(idx);
                        if (!letter.equals(lastAlphaLetter)) {
                            lastAlphaLetter = letter;
                            drawerGrid.setSelection(alphaPositions.get(idx));
                            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                        }
                        if (alphaBubble != null) {
                            alphaBubble.animate().cancel();
                            alphaBubble.setText(letter);
                            alphaBubble.setAlpha(1f);
                            alphaBubble.setVisibility(View.VISIBLE);
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        isScrubbingAlpha = false;
                        dAlphaTouchActive = false;
                        lastAlphaLetter = "";
                        if (alphaBubble != null) {
                            alphaBubble.animate()
                                    .alpha(0f)
                                    .setDuration(160)
                                    .withEndAction(() -> alphaBubble.setVisibility(View.GONE))
                                    .start();
                        }
                        return true;
                }
                return false;
            });
        }
    }

    private void openDefaultClockApp() {
        try {
            Intent i = new Intent(AlarmClock.ACTION_SHOW_ALARMS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            return;
        } catch (Throwable ignored) {}
        try {
            Intent i = new Intent(AlarmClock.ACTION_SET_ALARM);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            return;
        } catch (Throwable ignored) {}
        if (Prefs.isFeedEnabled(this)) {
            showGlanceFeedDialog();
        }
    }

    private float[] clampSearchTranslation(View pill, float tx, float ty) {
        if (homeLayer == null || homeLayer.getWidth() == 0 || homeLayer.getHeight() == 0) {
            return new float[]{tx, ty};
        }
        float minTx = -pill.getLeft() + dp(8);
        float maxTx = (homeLayer.getWidth() - pill.getRight()) - dp(8);
        float minTy = -pill.getTop() + dp(8);
        float maxTy = (homeLayer.getHeight() - pill.getBottom()) - dp(8);
        if (minTx > maxTx) { minTx = 0; maxTx = 0; }
        if (minTy > maxTy) { minTy = 0; maxTy = 0; }
        return new float[]{
                Math.max(minTx, Math.min(maxTx, tx)),
                Math.max(minTy, Math.min(maxTy, ty))
        };
    }

    private void restoreSearchPillPos() {
        try {
            float savedTx = Prefs.sp(this).getFloat("search_tx", 0f);
            float savedTy = Prefs.sp(this).getFloat("search_ty", 0f);
            homeSearchPill.post(() -> {
                float[] clamped = clampSearchTranslation(homeSearchPill, savedTx, savedTy);
                homeSearchPill.setTranslationX(clamped[0]);
                homeSearchPill.setTranslationY(clamped[1]);
            });
        } catch (Throwable ignored) {}
    }

    private void promptDefaultLauncherIfFirstRun() {
        try {
            if (Prefs.sp(this).getBoolean("asked_default_home", false)) return;
            Prefs.sp(this).edit().putBoolean("asked_default_home", true).apply();
            if (isFinishing() || isDestroyed()) return;
            new AlertDialog.Builder(this)
                    .setTitle(R.string.set_default_title)
                    .setMessage(R.string.set_default_msg)
                    .setPositiveButton(R.string.set_default_ok, (d, w) -> {
                        try { startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)); } catch (Throwable ignored) {}
                    })
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
        } catch (Throwable ignored) {}
    }

    @Override
    protected void onResume() {
        super.onResume();
        String currentTheme = Prefs.getTheme(this);
        if (!currentTheme.equals(appliedTheme)) {
            appliedTheme = currentTheme;
            recreate();
            return;
        }
        updateClock();
        applyPreferences();
        restoreSearchPillPos();
        int gen = AppCache.getGeneration();
        if (gen != lastCacheGen) {
            lastCacheGen = gen;
            settingsIconBmp = null;
            allApps = AppCache.loadAppsFromPrefs(this);
            rebuildUiLists();
            AppCache.warmCacheAsync(this, allApps, () -> ui.post(() -> {
                homeAdapter.notifyDataSetChanged();
                drawerAdapter.notifyDataSetChanged();
                rebuildDock();
                rebuildCategories();
            }));
        }
    }

    private void applyPreferences() {
        // Always keep App Drawer completely transparent so ONLY the phone wallpaper is visible behind icons
        drawerSheet.setBackgroundColor(Color.TRANSPARENT);
        homeGrid.setNumColumns(Prefs.getHomeCols(this));
        homeSearchPill.setVisibility(Prefs.showSearchBar(this) ? View.VISIBLE : View.GONE);

        boolean listMode = "list".equals(Prefs.getDrawerStyle(this));
        drawerGrid.setNumColumns(listMode ? 1 : 4);
        drawerAdapter.notifyDataSetChanged();
        homeAdapter.notifyDataSetChanged();
        rebuildUiLists();
    }

    /** 12-Hour Clock format with clear AM/PM (English) or ص/م (Arabic). */
    private void updateClock() {
        try {
            Date now = new Date();
            Locale loc = Locale.getDefault();
            clockText.setText(new SimpleDateFormat("h:mm", loc).format(now));
            String ampm = new SimpleDateFormat("a", loc).format(now);
            if (clockAmPm != null) clockAmPm.setText(ampm);
            dateText.setText(new SimpleDateFormat("EEE, d MMM", loc).format(now));
        } catch (Throwable ignored) {}
    }

    private void refreshAppsAsync() {
        bg.execute(() -> {
            List<AppModel> fresh = AppCache.refreshAppsFromPm(this);
            ui.post(() -> {
                allApps = fresh;
                rebuildUiLists();
                AppCache.warmCacheAsync(this, allApps, () -> ui.post(() -> {
                    homeAdapter.notifyDataSetChanged();
                    drawerAdapter.notifyDataSetChanged();
                    rebuildDock();
                    rebuildCategories();
                }));
            });
        });
    }

    private void rebuildUiLists() {
        if (settingsTileItem == null) {
            settingsTileItem = new AppModel(
                    SETTINGS_TILE_PKG,
                    SETTINGS_TILE_CLS,
                    getString(R.string.settings_icon_label),
                    0L,
                    -1,
                    false
            );
        }
        Set<String> pinned = Prefs.getSet(this, "pinned_apps");
        homeApps.clear();
        homeApps.add(settingsTileItem);
        for (AppModel a : allApps) {
            if (pinned.contains(a.id)) homeApps.add(a);
        }
        emptyHomeHint.setVisibility(homeApps.size() <= 1 ? View.VISIBLE : View.GONE);
        homeAdapter.notifyDataSetChanged();
        rebuildDock();
        filterDrawer();
        rebuildCategories();
    }

    private void filterDrawer() {
        Set<String> hidden = Prefs.getSet(this, "hidden_apps");
        drawerFiltered.clear();
        for (AppModel a : allApps) {
            if (!hidden.contains(a.id)) drawerFiltered.add(a);
        }
        drawerEmpty.setVisibility(drawerFiltered.isEmpty() ? View.VISIBLE : View.GONE);
        drawerAdapter.notifyDataSetChanged();
        rebuildAlphabetIndex();
    }

    private void rebuildAlphabetIndex() {
        if (alphaScroller == null) return;
        alphaScroller.removeAllViews();
        alphaLetters.clear();
        alphaPositions.clear();

        for (int i = 0; i < drawerFiltered.size(); i++) {
            String lbl = drawerFiltered.get(i).label.trim();
            if (lbl.isEmpty()) continue;
            char ch = Character.toUpperCase(lbl.charAt(0));
            String key = Character.isLetter(ch) ? String.valueOf(ch) : "#";
            if (!alphaLetters.contains(key)) {
                alphaLetters.add(key);
                alphaPositions.add(i);
            }
        }
        if (alphaLetters.size() <= 1) {
            alphaScroller.setVisibility(View.GONE);
            return;
        }
        alphaScroller.setVisibility(View.VISIBLE);
        int maxShown = Math.min(alphaLetters.size(), 28);
        for (int i = 0; i < maxShown; i++) {
            TextView tv = new TextView(this);
            tv.setText(alphaLetters.get(i));
            tv.setTextSize(10);
            tv.setTextColor(0xCCFFFFFF);
            tv.setGravity(android.view.Gravity.CENTER);
            tv.setPadding(dp(2), dp(1), dp(2), dp(1));
            tv.setShadowLayer(4f, 0f, 1f, 0xAA000000);
            alphaScroller.addView(tv);
        }
    }

    private void rebuildDock() {
        dockRow.removeAllViews();
        Set<String> dockIds = Prefs.getSet(this, "dock_apps");
        List<AppModel> dockApps = new ArrayList<>();
        for (AppModel a : allApps) {
            if (dockIds.contains(a.id)) dockApps.add(a);
        }
        if (dockApps.isEmpty()) {
            for (int i = 0; i < Math.min(4, allApps.size()); i++) dockApps.add(allApps.get(i));
        }
        int sz = dp(48);
        for (AppModel a : dockApps) {
            ImageView iv = new ImageView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, sz, 1f);
            lp.setMargins(dp(4), 0, dp(4), 0);
            iv.setLayoutParams(lp);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            bindIcon(iv, a);
            iv.setOnClickListener(v -> launchApp(a));
            iv.setOnLongClickListener(v -> { showAppMenu(a); return true; });
            dockRow.addView(iv);
        }
    }

    /** Build 2-column Bento glass category folders automatically (with rename & app move support). */
    private void rebuildCategories() {
        categoriesContainer.removeAllViews();
        Set<String> hidden = Prefs.getSet(this, "hidden_apps");
        List<AppModel> visible = new ArrayList<>();
        for (AppModel a : allApps) if (!hidden.contains(a.id)) visible.add(a);

        Map<String, List<AppModel>> cats = AppModel.buildCategories(this, visible);
        List<Map.Entry<String, List<AppModel>>> entries = new ArrayList<>(cats.entrySet());
        LayoutInflater inf = LayoutInflater.from(this);

        for (int i = 0; i < entries.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = dp(12);
            row.setLayoutParams(rlp);

            for (int j = 0; j < 2; j++) {
                if (i + j >= entries.size()) {
                    View spacer = new View(this);
                    spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
                    row.addView(spacer);
                    break;
                }
                Map.Entry<String, List<AppModel>> e = entries.get(i + j);
                final String catKey = e.getKey();
                final String title = AppModel.getCategoryTitle(this, catKey);
                final List<AppModel> list = e.getValue();

                View card = inf.inflate(R.layout.item_category_folder, row, false);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                clp.setMargins(dp(5), 0, dp(5), 0);
                card.setLayoutParams(clp);

                ((TextView) card.findViewById(R.id.folderTitle)).setText(title);
                ((TextView) card.findViewById(R.id.folderCount)).setText(String.valueOf(list.size()));

                int[] miniIds = {R.id.mini0, R.id.mini1, R.id.mini2, R.id.mini3};
                for (int k = 0; k < 4; k++) {
                    ImageView mv = card.findViewById(miniIds[k]);
                    if (k < list.size()) {
                        final AppModel mApp = list.get(k);
                        mv.setVisibility(View.VISIBLE);
                        bindIcon(mv, mApp);
                        mv.setOnClickListener(v -> launchApp(mApp));
                        mv.setOnLongClickListener(v -> { showAppMenu(mApp); return true; });
                    } else {
                        mv.setImageDrawable(null);
                        mv.setVisibility(View.INVISIBLE);
                    }
                }
                card.setOnClickListener(v -> showFolderDialog(catKey, title, list));
                card.setOnLongClickListener(v -> { showRenameCategoryDialog(catKey, title); return true; });
                row.addView(card);
            }
            categoriesContainer.addView(row);
        }
        categoriesDirty = false;
    }

    /** OffscreenPageLimit = 1: keeps Categories pre-inflated and laid out before any horizontal swipe. */
    private void ensureCategoriesPreloaded() {
        if (DRAWER_OFFSCREEN_PAGE_LIMIT >= 1 && (categoriesDirty || categoriesContainer.getChildCount() == 0)) {
            rebuildCategories();
        }
    }

    private void showFolderDialog(String catKey, String title, List<AppModel> apps) {
        if (isFinishing() || isDestroyed()) return;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.bg_bento_card);
        box.setPadding(dp(16), dp(16), dp(16), dp(16));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        TextView head = new TextView(this);
        head.setText(title + "  (" + apps.size() + ")");
        head.setTextSize(17);
        head.setTextColor(getColor(R.color.bento_text_primary));
        head.getPaint().setFakeBoldText(true);
        head.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView renameBtn = new TextView(this);
        renameBtn.setText(R.string.cat_rename);
        renameBtn.setTextSize(12);
        renameBtn.setTextColor(getColor(R.color.sky_accent));
        renameBtn.setPadding(dp(8), dp(4), dp(4), dp(4));

        header.addView(head);
        header.addView(renameBtn);
        header.setPadding(dp(4), 0, dp(4), dp(10));
        box.addView(header);

        GridView gv = new GridView(this);
        gv.setNumColumns(4);
        gv.setVerticalSpacing(dp(6));
        gv.setHorizontalSpacing(dp(4));
        gv.setAdapter(new AppAdapter(apps, false));
        int rows = Math.max(1, Math.min(4, (apps.size() + 3) / 4));
        box.addView(gv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(rows * 92 + 12)));

        AlertDialog d = new AlertDialog.Builder(this).setView(box).create();
        if (d.getWindow() != null) d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        renameBtn.setOnClickListener(v -> {
            d.dismiss();
            showRenameCategoryDialog(catKey, title);
        });
        d.show();
    }

    private void showRenameCategoryDialog(String catKey, String currentTitle) {
        if (isFinishing() || isDestroyed()) return;
        EditText input = new EditText(this);
        input.setHint(R.string.cat_rename_hint);
        input.setText(currentTitle);
        input.setSingleLine(true);

        new AlertDialog.Builder(this)
                .setTitle(R.string.cat_rename)
                .setView(input)
                .setPositiveButton(R.string.save_button, (d, w) -> {
                    String next = input.getText().toString().trim();
                    Prefs.setCustomCategoryName(this, catKey, next.isEmpty() ? null : next);
                    rebuildCategories();
                    Toast.makeText(this, R.string.cat_renamed, Toast.LENGTH_SHORT).show();
                })
                .setNeutralButton(R.string.cat_reset_name, (d, w) -> {
                    Prefs.setCustomCategoryName(this, catKey, null);
                    rebuildCategories();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void setDrawerHardwareLayer(boolean enabled) {
        int mode = enabled ? View.LAYER_TYPE_HARDWARE : View.LAYER_TYPE_NONE;
        if (drawerSheet != null && drawerSheet.getLayerType() != mode) {
            drawerSheet.setLayerType(mode, null);
        }
        if (homeLayer != null && homeLayer.getLayerType() != mode) {
            homeLayer.setLayerType(mode, null);
        }
    }

    private void setPagerHardwareLayer(boolean enabled) {
        int mode = enabled ? View.LAYER_TYPE_HARDWARE : View.LAYER_TYPE_NONE;
        if (pageAllApps != null && pageAllApps.getLayerType() != mode) {
            pageAllApps.setLayerType(mode, null);
        }
        if (pageCategories != null && pageCategories.getLayerType() != mode) {
            pageCategories.setLayerType(mode, null);
        }
    }

    /** Opens clean transparent App Drawer (250ms physics spring) & fades out ALL Home elements completely. */
    private void openDrawer(int tab) {
        drawerSheet.animate().cancel();
        homeLayer.animate().cancel();
        ensureCategoriesPreloaded();
        drawerSheet.setVisibility(View.VISIBLE);
        pageCategories.setVisibility(View.VISIBLE);
        positionPagerImmediate(tab);
        updateIndicator(tab);
        drawerTab = tab;

        if (!Prefs.isReducedAnim(this)) {
            setDrawerHardwareLayer(true);
            float h = Math.max(dp(260), rootContainer.getHeight() * 0.45f);
            drawerSheet.setTranslationY(h);
            drawerSheet.setAlpha(1f);
            drawerSheet.animate()
                    .translationY(0f)
                    .setDuration(DRAWER_ANIM_MS)
                    .setInterpolator(SPRING_INTERP)
                    .withEndAction(() -> setDrawerHardwareLayer(false))
                    .start();
            // Fade out ALL home elements completely so ONLY wallpaper shows behind drawer icons
            homeLayer.animate()
                    .alpha(0f)
                    .scaleX(0.96f)
                    .scaleY(0.96f)
                    .setDuration(190)
                    .setInterpolator(SPRING_INTERP)
                    .withEndAction(() -> homeLayer.setVisibility(View.INVISIBLE))
                    .start();
        } else {
            drawerSheet.setTranslationY(0f);
            drawerSheet.setAlpha(1f);
            homeLayer.setAlpha(0f);
            homeLayer.setScaleX(1f);
            homeLayer.setScaleY(1f);
            homeLayer.setVisibility(View.INVISIBLE);
        }
    }

    /** Closes App Drawer smoothly (250ms physics spring) and fades Home elements smoothly back in. */
    private void closeDrawer() {
        drawerSheet.animate().cancel();
        homeLayer.animate().cancel();
        homeLayer.setVisibility(View.VISIBLE);

        if (!Prefs.isReducedAnim(this)) {
            setDrawerHardwareLayer(true);
            float h = Math.max(dp(420), rootContainer.getHeight());
            drawerSheet.animate()
                    .translationY(h)
                    .setDuration(DRAWER_ANIM_MS)
                    .setInterpolator(SPRING_INTERP)
                    .withEndAction(() -> {
                        drawerSheet.setVisibility(View.GONE);
                        drawerSheet.setTranslationY(0f);
                        drawerSheet.setAlpha(1f);
                        setDrawerHardwareLayer(false);
                    })
                    .start();
            homeLayer.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(DRAWER_ANIM_MS)
                    .setInterpolator(SPRING_INTERP)
                    .start();
        } else {
            drawerSheet.setVisibility(View.GONE);
            drawerSheet.setTranslationY(0f);
            drawerSheet.setAlpha(1f);
            homeLayer.setAlpha(1f);
            homeLayer.setScaleX(1f);
            homeLayer.setScaleY(1f);
        }
    }

    private void positionPagerImmediate(int tab) {
        int w = drawerPager.getWidth();
        if (w <= 0) return;
        pageAllApps.animate().cancel();
        pageCategories.animate().cancel();
        if (tab == 0) {
            pageAllApps.setTranslationX(0f);
            pageCategories.setTranslationX(-w);
        } else {
            pageAllApps.setTranslationX(w);
            pageCategories.setTranslationX(0f);
        }
    }

    private void switchDrawerTab(int tab, boolean haptic) {
        int prev = drawerTab;
        drawerTab = tab;
        if (tab == 1) ensureCategoriesPreloaded();
        updateIndicator(tab);

        if (haptic && prev != tab && drawerPager != null) {
            drawerPager.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        }

        int w = drawerPager.getWidth();
        if (w <= 0) {
            setPagerHardwareLayer(false);
            return;
        }
        pageAllApps.animate().cancel();
        pageCategories.animate().cancel();
        float targetAll = (tab == 0) ? 0f : w;
        float targetCat = (tab == 0) ? -w : 0f;

        final int gen = ++pagerAnimGen;
        if (!Prefs.isReducedAnim(this)) {
            setPagerHardwareLayer(true);
            pageAllApps.animate()
                    .translationX(targetAll)
                    .setDuration(PAGER_ANIM_MS)
                    .setInterpolator(SPRING_INTERP)
                    .start();
            pageCategories.animate()
                    .translationX(targetCat)
                    .setDuration(PAGER_ANIM_MS)
                    .setInterpolator(SPRING_INTERP)
                    .withEndAction(() -> {
                        if (gen == pagerAnimGen) setPagerHardwareLayer(false);
                    })
                    .start();
        } else {
            pageAllApps.setTranslationX(targetAll);
            pageCategories.setTranslationX(targetCat);
            setPagerHardwareLayer(false);
        }
    }

    private void updateIndicator(int tab) {
        if (dotAllApps == null || dotCategories == null) return;
        ViewGroup.LayoutParams lp0 = dotAllApps.getLayoutParams();
        ViewGroup.LayoutParams lp1 = dotCategories.getLayoutParams();
        if (tab == 0) {
            dotAllApps.setBackgroundResource(R.drawable.bg_indicator_active);
            dotCategories.setBackgroundResource(R.drawable.bg_indicator_idle);
            lp0.width = dp(16);
            lp1.width = dp(5);
        } else {
            dotAllApps.setBackgroundResource(R.drawable.bg_indicator_idle);
            dotCategories.setBackgroundResource(R.drawable.bg_indicator_active);
            lp0.width = dp(5);
            lp1.width = dp(16);
        }
        dotAllApps.setLayoutParams(lp0);
        dotCategories.setLayoutParams(lp1);
    }

    private boolean isSettingsItem(AppModel a) {
        return a != null && SETTINGS_TILE_PKG.equals(a.pkg) && SETTINGS_TILE_CLS.equals(a.cls);
    }

    private void bindIcon(ImageView iv, AppModel a) {
        iv.setTag(a.id);
        if (isSettingsItem(a)) {
            if (settingsIconBmp == null || settingsIconBmp.isRecycled()) {
                try {
                    Drawable d = getDrawable(R.drawable.ic_settings_tile);
                    if (d != null) {
                        settingsIconBmp = AppCache.maskIcon(
                                d,
                                Prefs.getIconShape(this),
                                Prefs.getCornerRadius(this)
                        );
                    }
                } catch (Throwable ignored) {}
            }
            if (settingsIconBmp != null) {
                iv.setImageBitmap(settingsIconBmp);
            } else {
                iv.setImageResource(R.drawable.ic_settings_tile);
            }
            return;
        }
        Bitmap fast = AppCache.getCachedIconFast(this, a.id);
        if (fast != null) {
            iv.setImageBitmap(fast);
        } else {
            iv.setImageResource(R.drawable.ic_apps);
            AppCache.loadIconAsync(this, a, (id, bmp) -> ui.post(() -> {
                if (id.equals(iv.getTag())) iv.setImageBitmap(bmp);
            }));
        }
    }

    private boolean isSearchInteractionLocked() {
        return isSearchPillTouch
                || isDraggingSearchPill
                || (SystemClock.uptimeMillis() - lastSearchDragEndMs < 300L);
    }

    private void launchApp(AppModel a) {
        if (isSearchInteractionLocked()) return;
        if (isSettingsItem(a)) {
            try { startActivity(new Intent(this, SettingsActivity.class)); } catch (Throwable ignored) {}
            closeDrawer();
            return;
        }
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_LAUNCHER);
            i.setComponent(new ComponentName(a.pkg, a.cls));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            startActivity(i);
            Prefs.bumpLaunch(this, a.id);
            closeDrawer();
        } catch (Throwable t) {
            try {
                Intent fallback = getPackageManager().getLaunchIntentForPackage(a.pkg);
                if (fallback != null) {
                    fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(fallback);
                    closeDrawer();
                }
            } catch (Throwable ignored) {}
        }
    }

    private void showAppMenu(AppModel a) {
        if (isSearchInteractionLocked()) return;
        if (isFinishing() || isDestroyed()) return;
        if (isSettingsItem(a)) {
            try { startActivity(new Intent(this, SettingsActivity.class)); } catch (Throwable ignored) {}
            return;
        }
        boolean locked = Prefs.isLayoutLocked(this);
        boolean pinned = Prefs.getSet(this, "pinned_apps").contains(a.id);
        boolean docked = Prefs.getSet(this, "dock_apps").contains(a.id);
        boolean hidden = Prefs.getSet(this, "hidden_apps").contains(a.id);

        String[] items = {
                getString(R.string.action_edit),
                getString(R.string.action_move_category),
                getString(pinned ? R.string.action_unpin_home : R.string.action_pin_home),
                getString(docked ? R.string.action_unpin_dock : R.string.action_pin_dock),
                getString(hidden ? R.string.action_unhide_app : R.string.action_hide_app),
                getString(R.string.action_app_info),
                getString(R.string.action_uninstall)
        };
        new AlertDialog.Builder(this)
                .setTitle(a.label)
                .setItems(items, (d, which) -> {
                    switch (which) {
                        case 0:
                            showEditAppDialog(a);
                            break;
                        case 1:
                            showMoveCategoryDialog(a);
                            break;
                        case 2:
                            if (locked) { Toast.makeText(this, R.string.layout_locked_toast, Toast.LENGTH_SHORT).show(); return; }
                            Prefs.toggleInSet(this, "pinned_apps", a.id, 30);
                            rebuildUiLists();
                            break;
                        case 3:
                            if (locked) { Toast.makeText(this, R.string.layout_locked_toast, Toast.LENGTH_SHORT).show(); return; }
                            Prefs.toggleInSet(this, "dock_apps", a.id, 5);
                            rebuildDock();
                            break;
                        case 4:
                            Prefs.toggleInSet(this, "hidden_apps", a.id, 0);
                            rebuildUiLists();
                            break;
                        case 5:
                            try {
                                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.pkg));
                                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                startActivity(i);
                            } catch (Throwable ignored) {}
                            break;
                        case 6:
                            try {
                                Intent i = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + a.pkg));
                                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                startActivity(i);
                            } catch (Throwable ignored) {}
                            break;
                    }
                }).show();
    }

    /** Per-app custom edit dialog: change displayed name or pick custom icon from Gallery. */
    private void showEditAppDialog(AppModel a) {
        if (isFinishing() || isDestroyed()) return;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.bg_bento_card);
        box.setPadding(dp(18), dp(18), dp(18), dp(16));

        TextView title = new TextView(this);
        title.setText(R.string.edit_app_title);
        title.setTextSize(17);
        title.setTextColor(getColor(R.color.bento_text_primary));
        title.getPaint().setFakeBoldText(true);
        title.setPadding(0, 0, 0, dp(10));
        box.addView(title);

        EditText nameInput = new EditText(this);
        nameInput.setHint(R.string.edit_app_name_hint);
        nameInput.setText(a.label);
        nameInput.setSingleLine(true);
        nameInput.setTextColor(getColor(R.color.bento_text_primary));
        nameInput.setHintTextColor(getColor(R.color.bento_text_secondary));
        box.addView(nameInput);

        Button pickIconBtn = new Button(this);
        pickIconBtn.setText(R.string.edit_pick_icon);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(10);
        pickIconBtn.setLayoutParams(blp);
        box.addView(pickIconBtn);

        AlertDialog d = new AlertDialog.Builder(this)
                .setView(box)
                .setPositiveButton(R.string.save_button, (dlg, w) -> {
                    String nextLabel = nameInput.getText().toString().trim();
                    Prefs.setCustomLabel(this, a.id, nextLabel.isEmpty() ? null : nextLabel);
                    allApps = AppCache.loadAppsFromPrefs(this);
                    rebuildUiLists();
                    Toast.makeText(this, R.string.edit_saved, Toast.LENGTH_SHORT).show();
                })
                .setNeutralButton(R.string.edit_reset_defaults, (dlg, w) -> {
                    Prefs.setCustomLabel(this, a.id, null);
                    AppCache.clearCustomIcon(this, a.id);
                    allApps = AppCache.loadAppsFromPrefs(this);
                    rebuildUiLists();
                    Toast.makeText(this, R.string.edit_saved, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        if (d.getWindow() != null) d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

        pickIconBtn.setOnClickListener(v -> {
            pendingIconEditApp = a;
            try {
                Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                pick.addCategory(Intent.CATEGORY_OPENABLE);
                pick.setType("image/*");
                startActivityForResult(pick, REQUEST_PICK_ICON);
            } catch (Throwable ignored) {
                try {
                    Intent fallback = new Intent(Intent.ACTION_GET_CONTENT);
                    fallback.setType("image/*");
                    startActivityForResult(fallback, REQUEST_PICK_ICON);
                } catch (Throwable ignored2) {}
            }
        });
        d.show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_PICK_ICON && resultCode == RESULT_OK && data != null && data.getData() != null && pendingIconEditApp != null) {
            Uri uri = data.getData();
            AppModel target = pendingIconEditApp;
            pendingIconEditApp = null;
            bg.execute(() -> {
                boolean ok = AppCache.saveCustomIcon(this, target.id, uri);
                ui.post(() -> {
                    if (ok) {
                        rebuildUiLists();
                        Toast.makeText(this, R.string.edit_saved, Toast.LENGTH_SHORT).show();
                    }
                });
            });
        }
    }

    private void showMoveCategoryDialog(AppModel a) {
        List<String> keys = AppModel.categoryKeys();
        String[] titles = new String[keys.size()];
        for (int i = 0; i < keys.size(); i++) {
            titles[i] = AppModel.getCategoryTitle(this, keys.get(i));
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.action_move_category)
                .setItems(titles, (d, which) -> {
                    String chosenKey = keys.get(which);
                    Prefs.setAppCategoryOverride(this, a.id, chosenKey);
                    rebuildCategories();
                    Toast.makeText(this, getString(R.string.app_moved_cat, titles[which]), Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void showSearchDialog() {
        if (isFinishing() || isDestroyed()) return;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.bg_bento_card);
        box.setPadding(dp(16), dp(16), dp(16), dp(16));

        EditText input = new EditText(this);
        input.setHint(R.string.search_hint);
        input.setSingleLine(true);
        input.setTextColor(getColor(R.color.bento_text_primary));
        input.setHintTextColor(getColor(R.color.bento_text_secondary));
        input.setBackgroundResource(R.drawable.bg_search_pill);
        input.setPadding(dp(14), dp(10), dp(14), dp(10));
        box.addView(input);

        LinearLayout results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this);
        sv.addView(results);
        box.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(280)));

        AlertDialog d = new AlertDialog.Builder(this).setView(box).create();
        d.setCancelable(true);
        if (d.getWindow() != null) d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void afterTextChanged(Editable s) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                results.removeAllViews();
                String q = s.toString().trim();
                if (q.isEmpty()) return;
                Double math = evalSimpleMath(q);
                if (math != null && !math.isNaN() && !math.isInfinite()) {
                    TextView mv = new TextView(MainActivity.this);
                    mv.setText("= " + (math == Math.floor(math) ? String.valueOf(math.longValue()) : String.format(Locale.US, "%.4f", math)));
                    mv.setTextSize(18);
                    mv.setTextColor(getColor(R.color.sky_accent));
                    mv.setPadding(dp(10), dp(10), dp(10), dp(10));
                    results.addView(mv);
                }
                String ql = q.toLowerCase(Locale.ROOT);
                int shown = 0;
                for (AppModel a : allApps) {
                    if (a.label.toLowerCase(Locale.ROOT).contains(ql)) {
                        View row = LayoutInflater.from(MainActivity.this).inflate(R.layout.item_app_list, results, false);
                        ((TextView) row.findViewById(R.id.appLabel)).setText(a.label);
                        bindIcon(row.findViewById(R.id.appIcon), a);
                        row.setOnClickListener(v -> { d.dismiss(); launchApp(a); });
                        results.addView(row);
                        if (++shown >= 12) break;
                    }
                }
            }
        });
        d.setOnShowListener(dialog -> {
            input.requestFocus();
            ui.post(() -> {
                try {
                    InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                    if (imm != null) imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
                } catch (Throwable ignored) {}
            });
        });
        d.show();
    }

    private void showGlanceFeedDialog() {
        if (isFinishing() || isDestroyed()) return;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.bg_bento_card);
        box.setPadding(dp(16), dp(16), dp(16), dp(16));

        TextView t1 = new TextView(this);
        t1.setText(R.string.card_device_title);
        t1.setTextSize(17);
        t1.setTextColor(getColor(R.color.bento_text_primary));
        t1.getPaint().setFakeBoldText(true);
        box.addView(t1);

        TextView stats = new TextView(this);
        stats.setText(buildHealthSummary());
        stats.setTextColor(getColor(R.color.bento_text_secondary));
        stats.setTextSize(13);
        stats.setPadding(0, dp(6), 0, dp(12));
        box.addView(stats);

        TextView notesTitle = new TextView(this);
        notesTitle.setText(R.string.card_notes_title);
        notesTitle.setTextSize(15);
        notesTitle.setTextColor(getColor(R.color.bento_text_primary));
        notesTitle.getPaint().setFakeBoldText(true);
        notesTitle.setPadding(0, 0, 0, dp(6));
        box.addView(notesTitle);

        LinearLayout noteRow = new LinearLayout(this);
        EditText noteInput = new EditText(this);
        noteInput.setHint(R.string.add_note_hint);
        noteInput.setTextColor(getColor(R.color.bento_text_primary));
        noteInput.setHintTextColor(getColor(R.color.bento_text_secondary));
        noteInput.setSingleLine(true);
        noteInput.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button addNote = new Button(this);
        addNote.setText(R.string.add_button);
        noteRow.addView(noteInput);
        noteRow.addView(addNote);
        box.addView(noteRow);

        LinearLayout notesList = new LinearLayout(this);
        notesList.setOrientation(LinearLayout.VERTICAL);
        box.addView(notesList);

        final Runnable[] renderHolder = new Runnable[1];
        renderHolder[0] = () -> {
            notesList.removeAllViews();
            List<String> notes = Prefs.getList(this, "sticky_notes");
            if (notes.isEmpty()) {
                TextView e = new TextView(this);
                e.setText(R.string.empty_notes);
                e.setTextColor(getColor(R.color.bento_text_secondary));
                e.setTextSize(12);
                e.setPadding(dp(4), dp(8), dp(4), dp(4));
                notesList.addView(e);
            }
            for (int i = 0; i < notes.size(); i++) {
                final int idx = i;
                TextView nv = new TextView(this);
                nv.setText("• " + notes.get(i));
                nv.setTextColor(getColor(R.color.bento_text_primary));
                nv.setPadding(dp(4), dp(6), dp(4), dp(6));
                nv.setOnLongClickListener(v -> {
                    List<String> fresh = Prefs.getList(this, "sticky_notes");
                    if (idx >= 0 && idx < fresh.size()) {
                        fresh.remove(idx);
                        Prefs.saveList(this, "sticky_notes", fresh);
                        renderHolder[0].run();
                    }
                    return true;
                });
                notesList.addView(nv);
            }
        };
        renderHolder[0].run();

        addNote.setOnClickListener(v -> {
            String txt = noteInput.getText().toString().trim();
            if (!txt.isEmpty()) {
                List<String> notes = Prefs.getList(this, "sticky_notes");
                notes.add(0, txt);
                Prefs.saveList(this, "sticky_notes", notes);
                noteInput.setText("");
                renderHolder[0].run();
            }
        });

        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        AlertDialog d = new AlertDialog.Builder(this).setView(sv).create();
        if (d.getWindow() != null) d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        d.show();
    }

    private String buildHealthSummary() {
        StringBuilder sb = new StringBuilder();
        try {
            ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            if (am != null) {
                am.getMemoryInfo(mi);
                long total = mi.totalMem / (1024 * 1024);
                long used = (mi.totalMem - mi.availMem) / (1024 * 1024);
                sb.append(getString(R.string.ram_label, (int) used, (int) total)).append('\n');
            }
        } catch (Throwable ignored) {}
        try {
            Intent bat = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (bat != null) {
                int lvl = bat.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int sc = bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                int pct = sc > 0 ? (lvl * 100 / sc) : lvl;
                int st = bat.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                boolean chg = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL;
                sb.append(getString(R.string.battery_label, pct));
                if (chg) sb.append(' ').append(getString(R.string.charging_suffix));
                sb.append('\n');
            }
        } catch (Throwable ignored) {}
        try {
            StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
            double freeGb = sf.getAvailableBytes() / (1024.0 * 1024.0 * 1024.0);
            double totalGb = sf.getTotalBytes() / (1024.0 * 1024.0 * 1024.0);
            sb.append(getString(R.string.storage_label, freeGb, totalGb));
        } catch (Throwable ignored) {}
        return sb.toString().trim();
    }

    private Double evalSimpleMath(String expr) {
        try {
            String s = expr.replace(" ", "").replace("×", "*").replace("÷", "/");
            if (!s.matches("[0-9.+\\-*/()]+") || s.length() < 3) return null;
            double res = new Object() {
                int pos = -1, ch;
                void next() { ch = (++pos < s.length()) ? s.charAt(pos) : -1; }
                boolean eat(int c) { while (ch == ' ') next(); if (ch == c) { next(); return true; } return false; }
                double parse() { next(); double x = parseExpr(); if (pos < s.length()) throw new RuntimeException(); return x; }
                double parseExpr() {
                    double x = parseTerm();
                    for (;;) { if (eat('+')) x += parseTerm(); else if (eat('-')) x -= parseTerm(); else return x; }
                }
                double parseTerm() {
                    double x = parseFactor();
                    for (;;) { if (eat('*')) x *= parseFactor(); else if (eat('/')) { double d = parseFactor(); if (d == 0) throw new RuntimeException(); x /= d; } else return x; }
                }
                double parseFactor() {
                    if (eat('+')) return parseFactor();
                    if (eat('-')) return -parseFactor();
                    double x; int start = pos;
                    if (eat('(')) { x = parseExpr(); if (!eat(')')) throw new RuntimeException(); }
                    else if ((ch >= '0' && ch <= '9') || ch == '.') { while ((ch >= '0' && ch <= '9') || ch == '.') next(); x = Double.parseDouble(s.substring(start, pos)); }
                    else throw new RuntimeException();
                    return x;
                }
            }.parse();
            if (Double.isNaN(res) || Double.isInfinite(res)) return null;
            return res;
        } catch (Throwable t) {
            return null;
        }
    }

    private void expandNotificationsSafe() {
        try {
            Object sb = getSystemService("statusbar");
            if (sb != null) sb.getClass().getMethod("expandNotificationsPanel").invoke(sb);
        } catch (Throwable ignored) {
            showSearchDialog();
        }
    }

    private void registerReceiversSafe() {
        try {
            IntentFilter pf = new IntentFilter();
            pf.addAction(Intent.ACTION_PACKAGE_ADDED);
            pf.addAction(Intent.ACTION_PACKAGE_REMOVED);
            pf.addAction(Intent.ACTION_PACKAGE_CHANGED);
            pf.addDataScheme("package");
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(pkgReceiver, pf, Context.RECEIVER_EXPORTED);
            else registerReceiver(pkgReceiver, pf);

            IntentFilter tf = new IntentFilter(Intent.ACTION_TIME_TICK);
            tf.addAction(Intent.ACTION_TIME_CHANGED);
            tf.addAction(Intent.ACTION_DATE_CHANGED);
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(timeReceiver, tf, Context.RECEIVER_NOT_EXPORTED);
            else registerReceiver(timeReceiver, tf);
        } catch (Throwable ignored) {}
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        AppCache.trimMemory(level);
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        bg.shutdownNow();
        recycleVelocityTracker();
        try { unregisterReceiver(pkgReceiver); } catch (Throwable ignored) {}
        try { unregisterReceiver(timeReceiver); } catch (Throwable ignored) {}
        super.onDestroy();
    }

    private void addVelocitySample(MotionEvent ev) {
        if (velocityTracker == null) {
            velocityTracker = VelocityTracker.obtain();
        }
        MotionEvent rawEv = MotionEvent.obtain(ev);
        rawEv.setLocation(ev.getRawX(), ev.getRawY());
        velocityTracker.addMovement(rawEv);
        rawEv.recycle();
    }

    private void recycleVelocityTracker() {
        if (velocityTracker != null) {
            velocityTracker.recycle();
            velocityTracker = null;
        }
    }

    private boolean isDrawerScrolledToTop() {
        if (drawerTab == 0) {
            if (drawerGrid.getChildCount() == 0) return true;
            View first = drawerGrid.getChildAt(0);
            return drawerGrid.getFirstVisiblePosition() == 0 && (first == null || first.getTop() >= 0);
        }
        return pageCategories.getScrollY() <= 0;
    }

    private boolean isTouchInsideView(MotionEvent ev, View v) {
        return isTouchInsideView(ev, v, 0);
    }

    private boolean isTouchInsideView(MotionEvent ev, View v, int marginPx) {
        if (v == null || v.getVisibility() != View.VISIBLE) return false;
        int[] loc = new int[2];
        v.getLocationOnScreen(loc);
        float x = ev.getRawX(), y = ev.getRawY();
        return x >= loc[0] - marginPx
                && x <= loc[0] + v.getWidth() + marginPx
                && y >= loc[1] - marginPx
                && y <= loc[1] + v.getHeight() + marginPx;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        boolean drawerOpen = drawerSheet != null && drawerSheet.getVisibility() == View.VISIBLE;
        if (drawerOpen) {
            int action = ev.getActionMasked();
            // Fully isolate Fast Alphabet Scroller touches from drawer horizontal/vertical swipe
            if (action == MotionEvent.ACTION_DOWN && drawerTab == 0 && isTouchInsideView(ev, alphaScroller, dp(10))) {
                dAlphaTouchActive = true;
                dSwipeHoriz = false;
                dSwipeDown = false;
                dSwipeVertScroll = false;
                dSwipeCancelSent = false;
                recycleVelocityTracker();
                return super.dispatchTouchEvent(ev);
            }
            if (dAlphaTouchActive || isScrubbingAlpha) {
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    dAlphaTouchActive = false;
                }
                return super.dispatchTouchEvent(ev);
            }

            switch (action) {
                case MotionEvent.ACTION_DOWN:
                    dSwipeX = ev.getRawX();
                    dSwipeY = ev.getRawY();
                    dSwipeHoriz = false;
                    dSwipeDown = false;
                    dSwipeVertScroll = false;
                    dSwipeCancelSent = false;
                    recycleVelocityTracker();
                    addVelocitySample(ev);
                    break;
                case MotionEvent.ACTION_MOVE: {
                    addVelocitySample(ev);
                    float dx = ev.getRawX() - dSwipeX;
                    float dy = ev.getRawY() - dSwipeY;
                    float adx = Math.abs(dx);
                    float ady = Math.abs(dy);

                    if (!dSwipeHoriz && !dSwipeDown && !dSwipeVertScroll) {
                        // Lock horizontal pager ONLY when horizontal intent clearly beats vertical
                        if (adx > touchSlop && adx > ady * 1.15f) {
                            dSwipeHoriz = true;
                            ensureCategoriesPreloaded();
                            setPagerHardwareLayer(true);
                        } else if (dy > touchSlop && dy > adx * 1.15f && isDrawerScrolledToTop()) {
                            dSwipeDown = true;
                            setDrawerHardwareLayer(true);
                            homeLayer.setVisibility(View.VISIBLE);
                        } else if (ady > touchSlop && ady >= adx) {
                            // Lock vertical list/category scrolling so mid-scroll wobble never triggers page switch
                            dSwipeVertScroll = true;
                        }
                    }

                    // Live 1:1 horizontal swipe right -> Categories, swipe left -> All Apps
                    if (dSwipeHoriz) {
                        if (!dSwipeCancelSent) {
                            dSwipeCancelSent = true;
                            MotionEvent c = MotionEvent.obtain(ev);
                            c.setAction(MotionEvent.ACTION_CANCEL);
                            super.dispatchTouchEvent(c);
                            c.recycle();
                        }
                        int w = drawerPager.getWidth();
                        if (w > 0) {
                            if (drawerTab == 0) {
                                float clampedDx = Math.max(0f, Math.min(w, dx));
                                pageAllApps.setTranslationX(clampedDx);
                                pageCategories.setTranslationX(clampedDx - w);
                            } else {
                                float clampedDx = Math.min(0f, Math.max(-w, dx));
                                pageAllApps.setTranslationX(w + clampedDx);
                                pageCategories.setTranslationX(clampedDx);
                            }
                        }
                        return true;
                    }
                    // Live 1:1 vertical swipe-to-dismiss: ALL icons move together smoothly with finger
                    if (dSwipeDown && dy > 0f) {
                        if (!dSwipeCancelSent) {
                            dSwipeCancelSent = true;
                            MotionEvent c = MotionEvent.obtain(ev);
                            c.setAction(MotionEvent.ACTION_CANCEL);
                            super.dispatchTouchEvent(c);
                            c.recycle();
                        }
                        drawerSheet.setTranslationY(dy);
                        drawerSheet.setAlpha(1f); // Keep icons solid & crisp during 1:1 drag
                        float h = Math.max(dp(260), rootContainer.getHeight() * 0.55f);
                        float p = Math.min(1f, dy / h);
                        homeLayer.setAlpha(p);
                        float sc = 0.96f + (0.04f * p);
                        homeLayer.setScaleX(sc);
                        homeLayer.setScaleY(sc);
                        return true;
                    }
                    break;
                }
                case MotionEvent.ACTION_UP: {
                    addVelocitySample(ev);
                    float vx = 0f;
                    if (velocityTracker != null) {
                        velocityTracker.computeCurrentVelocity(1000);
                        vx = velocityTracker.getXVelocity();
                    }
                    recycleVelocityTracker();

                    float dx2 = ev.getRawX() - dSwipeX;
                    float dy2 = ev.getRawY() - dSwipeY;
                    if (dSwipeHoriz) {
                        dSwipeHoriz = false; dSwipeDown = false; dSwipeVertScroll = false; dSwipeCancelSent = false;
                        int pagerW = Math.max(1, drawerPager.getWidth());
                        float thresholdPx = pagerW * PAGER_SWIPE_THRESHOLD_RATIO;
                        boolean flingRight = vx > minFlingVelX && dx2 > dp(18);
                        boolean flingLeft = vx < -minFlingVelX && dx2 < -dp(18);
                        if (drawerTab == 0 && (dx2 > thresholdPx || flingRight)) {
                            switchDrawerTab(1, true);
                        } else if (drawerTab == 1 && (dx2 < -thresholdPx || flingLeft)) {
                            switchDrawerTab(0, true);
                        } else {
                            switchDrawerTab(drawerTab, false);
                        }
                        MotionEvent c = MotionEvent.obtain(ev); c.setAction(MotionEvent.ACTION_CANCEL);
                        super.dispatchTouchEvent(c); c.recycle();
                        return true;
                    }
                    if (dSwipeDown) {
                        dSwipeHoriz = false; dSwipeDown = false; dSwipeVertScroll = false; dSwipeCancelSent = false;
                        if (dy2 > dp(72)) {
                            closeDrawer();
                        } else {
                            drawerSheet.animate().translationY(0f).alpha(1f)
                                    .setDuration(DRAWER_ANIM_MS).setInterpolator(SPRING_INTERP)
                                    .withEndAction(() -> setDrawerHardwareLayer(false)).start();
                            homeLayer.animate().alpha(0f).scaleX(0.96f).scaleY(0.96f)
                                    .setDuration(180).setInterpolator(SPRING_INTERP)
                                    .withEndAction(() -> homeLayer.setVisibility(View.INVISIBLE)).start();
                        }
                        MotionEvent c = MotionEvent.obtain(ev); c.setAction(MotionEvent.ACTION_CANCEL);
                        super.dispatchTouchEvent(c); c.recycle();
                        return true;
                    }
                    dSwipeHoriz = false; dSwipeDown = false; dSwipeVertScroll = false; dSwipeCancelSent = false;
                    break;
                }
                case MotionEvent.ACTION_CANCEL:
                    recycleVelocityTracker();
                    if (dSwipeDown) {
                        drawerSheet.animate().translationY(0f).alpha(1f)
                                .setDuration(DRAWER_ANIM_MS).setInterpolator(SPRING_INTERP)
                                .withEndAction(() -> setDrawerHardwareLayer(false)).start();
                        homeLayer.animate().alpha(0f).scaleX(0.96f).scaleY(0.96f)
                                .setDuration(180).setInterpolator(SPRING_INTERP)
                                .withEndAction(() -> homeLayer.setVisibility(View.INVISIBLE)).start();
                    }
                    if (dSwipeHoriz) {
                        switchDrawerTab(drawerTab, false);
                    }
                    dSwipeHoriz = false; dSwipeDown = false; dSwipeVertScroll = false; dSwipeCancelSent = false;
                    break;
            }
        } else {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    dSwipeX = ev.getRawX();
                    dSwipeY = ev.getRawY();
                    dIgnoreHome = isSearchInteractionLocked()
                            || isTouchInsideView(ev, homeSearchPill, dp(10));
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (isSearchPillTouch || isDraggingSearchPill) {
                        dIgnoreHome = true;
                    }
                    break;
                case MotionEvent.ACTION_UP:
                    boolean blockHomeSwipe = dIgnoreHome || isSearchInteractionLocked();
                    dIgnoreHome = false;
                    if (!blockHomeSwipe) {
                        float dx = ev.getRawX() - dSwipeX;
                        float dy = ev.getRawY() - dSwipeY;
                        if (Math.abs(dy) > Math.abs(dx) * 1.2f && Math.abs(dy) > dp(32)) {
                            if (dy < 0) {
                                openDrawer(drawerTab);
                                MotionEvent c = MotionEvent.obtain(ev); c.setAction(MotionEvent.ACTION_CANCEL);
                                super.dispatchTouchEvent(c); c.recycle();
                                return true;
                            } else {
                                expandNotificationsSafe();
                                MotionEvent c = MotionEvent.obtain(ev); c.setAction(MotionEvent.ACTION_CANCEL);
                                super.dispatchTouchEvent(c); c.recycle();
                                return true;
                            }
                        }
                    }
                    break;
                case MotionEvent.ACTION_CANCEL:
                    dIgnoreHome = false;
                    break;
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (drawerSheet.getVisibility() == View.VISIBLE) {
            closeDrawer();
            return;
        }
        // Launcher stays on Home
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private class AppAdapter extends BaseAdapter {
        private final List<AppModel> items;
        private final boolean isHome;

        AppAdapter(List<AppModel> items, boolean isHome) {
            this.items = items;
            this.isHome = isHome;
        }

        @Override public int getCount() { return items.size(); }
        @Override public AppModel getItem(int position) { return items.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            boolean listMode = !isHome && "list".equals(Prefs.getDrawerStyle(MainActivity.this));
            int layout = listMode ? R.layout.item_app_list : R.layout.item_app_grid;
            View v = convertView;
            if (v == null || !Integer.valueOf(layout).equals(v.getTag())) {
                v = LayoutInflater.from(MainActivity.this).inflate(layout, parent, false);
                v.setTag(layout);
            }
            AppModel a = items.get(position);
            ImageView icon = v.findViewById(R.id.appIcon);
            TextView label = v.findViewById(R.id.appLabel);

            bindIcon(icon, a);
            boolean showLbl = !isHome || Prefs.showHomeLabels(MainActivity.this);
            label.setVisibility(showLbl ? View.VISIBLE : View.GONE);
            label.setSingleLine(true);
            label.setMaxLines(1);
            label.setEllipsize(TextUtils.TruncateAt.END);
            label.setText(a.label);
            // Always crisp white text over wallpaper for both Home and transparent Drawer
            label.setTextColor(getColor(R.color.text_on_wallpaper));

            v.setOnClickListener(view -> launchApp(a));
            v.setOnLongClickListener(view -> { showAppMenu(a); return true; });
            return v;
        }
    }
}
