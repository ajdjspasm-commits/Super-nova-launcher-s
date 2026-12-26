package com.fluentlite.launcher;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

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

    private List<AppModel> allApps = new ArrayList<>();
    private final List<AppModel> drawerFiltered = new ArrayList<>();
    private final List<AppModel> homeApps = new ArrayList<>();
    private AppModel settingsTileItem;
    private Bitmap settingsIconBmp;
    private boolean showHidden = false;
    private int drawerTab = 0; // 0 = All Apps, 1 = Categories
    private int lastCacheGen = -1;
    private String appliedTheme = "system";

    private View rootContainer, homeLayer, clockContainer, drawerSheet, pageAllApps, pageCategories, homeSearchPill, emptyHomeHint;
    private TextView clockText, dateText, tabAllApps, tabCategories, drawerEmpty, btnToggleHidden;
    private GridView homeGrid, drawerGrid;
    private LinearLayout dockRow, categoriesContainer;
    private EditText drawerSearch;

    private AppAdapter homeAdapter;
    private AppAdapter drawerAdapter;

    private int touchSlop;
    private int longPressTimeout;

    private float dSwipeX, dSwipeY;
    private boolean dSwipeHoriz = false, dSwipeDown = false, dSwipeCancelSent = false, dIgnoreHome = false;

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
        pageAllApps = findViewById(R.id.pageAllApps);
        pageCategories = findViewById(R.id.pageCategories);
        homeSearchPill = findViewById(R.id.homeSearchPill);
        emptyHomeHint = findViewById(R.id.emptyHomeHint);
        clockText = findViewById(R.id.clockText);
        if (Build.VERSION.SDK_INT >= 28) {
            clockText.setTypeface(Typeface.create(Typeface.SANS_SERIF, 800, false));
        } else {
            clockText.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        }
        dateText = findViewById(R.id.dateText);
        tabAllApps = findViewById(R.id.tabAllApps);
        tabCategories = findViewById(R.id.tabCategories);
        drawerEmpty = findViewById(R.id.drawerEmpty);
        btnToggleHidden = findViewById(R.id.btnToggleHidden);
        homeGrid = findViewById(R.id.homeGrid);
        drawerGrid = findViewById(R.id.drawerGrid);
        dockRow = findViewById(R.id.dockRow);
        categoriesContainer = findViewById(R.id.categoriesContainer);
        drawerSearch = findViewById(R.id.drawerSearch);
    }

    private void applyInsets() {
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                Window w = getWindow();
                if (w != null) w.setDecorFitsSystemWindows(false);
            }
            rootContainer.setOnApplyWindowInsetsListener((v, insets) -> {
                int top = insets.getSystemWindowInsetTop();
                int bottom = insets.getSystemWindowInsetBottom();
                if (Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets sb = insets.getInsets(WindowInsets.Type.systemBars());
                    top = sb.top;
                    bottom = sb.bottom;
                }
                v.setPadding(0, top, 0, bottom);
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
        findViewById(R.id.drawerHandle).setOnClickListener(v -> closeDrawer());

        // Wire clock tap to open the offline Glance Feed dialog (RAM, Battery, Storage, Sticky Notes)
        if (clockContainer != null) {
            clockContainer.setOnClickListener(v -> {
                if (Prefs.isFeedEnabled(this)) {
                    showGlanceFeedDialog();
                }
            });
        }

        // Fixed Search Pill: ONLY drags after a LONG PRESS. Simple touch/swipe will NOT move it.
        // Quick tap opens supr search dialog.
        homeSearchPill.setOnTouchListener(new View.OnTouchListener() {
            private float sx, sy, startTx, startTy;
            private boolean dragArmed = false;
            private boolean cancelledByMove = false;

            private final Runnable armDragRunnable = new Runnable() {
                @Override
                public void run() {
                    dragArmed = true;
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
                        float dx = ev.getRawX() - sx;
                        float dy = ev.getRawY() - sy;
                        if (!dragArmed) {
                            // If finger moves before long-press fires, cancel arming so pill stays locked
                            if (Math.abs(dx) > touchSlop || Math.abs(dy) > touchSlop) {
                                ui.removeCallbacks(armDragRunnable);
                                cancelledByMove = true;
                            }
                            return true;
                        }
                        // Drag mode active (after long-press): clamp within homeLayer bounds
                        float nextTx = startTx + dx;
                        float nextTy = startTy + dy;
                        float[] clamped = clampSearchTranslation(v, nextTx, nextTy);
                        v.setTranslationX(clamped[0]);
                        v.setTranslationY(clamped[1]);
                        return true;
                    }

                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        ui.removeCallbacks(armDragRunnable);
                        if (dragArmed) {
                            dragArmed = false;
                            v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(120).start();
                            Prefs.sp(MainActivity.this).edit()
                                    .putFloat("search_tx", v.getTranslationX())
                                    .putFloat("search_ty", v.getTranslationY())
                                    .apply();
                        } else if (ev.getActionMasked() == MotionEvent.ACTION_UP && !cancelledByMove) {
                            showSearchDialog();
                        }
                        return true;
                }
                return false;
            }
        });

        tabAllApps.setOnClickListener(v -> switchDrawerTab(0));
        tabCategories.setOnClickListener(v -> switchDrawerTab(1));

        btnToggleHidden.setOnClickListener(v -> {
            showHidden = !showHidden;
            btnToggleHidden.setText(showHidden ? R.string.all_apps : R.string.hidden_apps);
            filterDrawer();
        });

        drawerSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { filterDrawer(); }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    /** Clamp search pill translation so it can never be dragged outside the visible home layer. */
    private float[] clampSearchTranslation(View pill, float tx, float ty) {
        if (homeLayer == null || homeLayer.getWidth() == 0 || homeLayer.getHeight() == 0) {
            return new float[]{tx, ty};
        }
        float left = pill.getLeft();
        float top = pill.getTop();
        float minTx = -left + dp(8);
        float maxTx = (homeLayer.getWidth() - pill.getRight()) - dp(8);
        float minTy = -top + dp(8);
        float maxTy = (homeLayer.getHeight() - pill.getBottom()) - dp(8);
        if (minTx > maxTx) { minTx = 0; maxTx = 0; }
        if (minTy > maxTy) { minTy = 0; maxTy = 0; }
        float cx = Math.max(minTx, Math.min(maxTx, tx));
        float cy = Math.max(minTy, Math.min(maxTy, ty));
        return new float[]{cx, cy};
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

    private boolean isRtl() {
        Configuration cfg = getResources().getConfiguration();
        return cfg.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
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
            homeAdapter.notifyDataSetChanged();
            drawerAdapter.notifyDataSetChanged();
            rebuildDock();
            rebuildCategories();
            AppCache.warmCacheAsync(this, allApps, () -> ui.post(() -> {
                homeAdapter.notifyDataSetChanged();
                drawerAdapter.notifyDataSetChanged();
                rebuildDock();
                rebuildCategories();
            }));
        }
    }

    private void applyPreferences() {
        boolean amoled = "amoled".equals(Prefs.getTheme(this));
        if (amoled) {
            // Keep frosted transparency + 30dp rounded top corners even in AMOLED mode
            GradientDrawable amoledSheet = new GradientDrawable();
            amoledSheet.setColor(0x99000000);
            float r = dp(30);
            amoledSheet.setCornerRadii(new float[]{r, r, r, r, 0f, 0f, 0f, 0f});
            amoledSheet.setStroke(dp(1), 0x33FFFFFF);
            drawerSheet.setBackground(amoledSheet);
        } else {
            drawerSheet.setBackgroundResource(R.drawable.bg_sheet_top);
        }

        homeGrid.setNumColumns(Prefs.getHomeCols(this));
        homeSearchPill.setVisibility(Prefs.showSearchBar(this) ? View.VISIBLE : View.GONE);

        boolean listMode = "list".equals(Prefs.getDrawerStyle(this));
        drawerGrid.setNumColumns(listMode ? 1 : 4);
        drawerAdapter.notifyDataSetChanged();
        homeAdapter.notifyDataSetChanged();
        rebuildUiLists();
    }

    private void updateClock() {
        try {
            Date now = new Date();
            clockText.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(now));
            dateText.setText(new SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(now));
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
        String q = drawerSearch.getText() != null ? drawerSearch.getText().toString().trim().toLowerCase(Locale.ROOT) : "";
        Set<String> hidden = Prefs.getSet(this, "hidden_apps");
        drawerFiltered.clear();
        for (AppModel a : allApps) {
            boolean isH = hidden.contains(a.id);
            if (showHidden != isH) continue;
            if (q.isEmpty() || a.label.toLowerCase(Locale.ROOT).contains(q) || a.pkg.toLowerCase(Locale.ROOT).contains(q)) {
                drawerFiltered.add(a);
            }
        }
        drawerEmpty.setVisibility(drawerFiltered.isEmpty() ? View.VISIBLE : View.GONE);
        drawerAdapter.notifyDataSetChanged();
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

    /** Build 2-column 24dp frosted glass category folders automatically offline. */
    private void rebuildCategories() {
        categoriesContainer.removeAllViews();
        Set<String> hidden = Prefs.getSet(this, "hidden_apps");
        List<AppModel> visible = new ArrayList<>();
        for (AppModel a : allApps) if (!hidden.contains(a.id)) visible.add(a);

        Map<String, List<AppModel>> cats = AppModel.buildCategories(visible);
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
                View card = inf.inflate(R.layout.item_category_folder, row, false);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                clp.setMargins(dp(5), 0, dp(5), 0);
                card.setLayoutParams(clp);

                String title = getString(AppModel.categoryTitleRes(e.getKey()));
                List<AppModel> list = e.getValue();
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
                    } else {
                        mv.setImageDrawable(null);
                        mv.setVisibility(View.INVISIBLE);
                    }
                }
                card.setOnClickListener(v -> showFolderDialog(title, list));
                row.addView(card);
            }
            categoriesContainer.addView(row);
        }
    }

    private void showFolderDialog(String title, List<AppModel> apps) {
        if (isFinishing() || isDestroyed()) return;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.bg_glass_folder);
        box.setPadding(dp(16), dp(16), dp(16), dp(16));

        TextView head = new TextView(this);
        head.setText(title + "  (" + apps.size() + ")");
        head.setTextSize(17);
        head.setTextColor(getColor(R.color.text_primary));
        head.getPaint().setFakeBoldText(true);
        head.setPadding(dp(4), 0, dp(4), dp(10));
        box.addView(head);

        GridView gv = new GridView(this);
        gv.setNumColumns(4);
        gv.setVerticalSpacing(dp(6));
        gv.setHorizontalSpacing(dp(4));
        gv.setAdapter(new AppAdapter(apps, false));
        int rows = Math.min(4, (apps.size() + 3) / 4);
        box.addView(gv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(rows * 88 + 16)));

        AlertDialog d = new AlertDialog.Builder(this).setView(box).create();
        if (d.getWindow() != null) d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        d.show();
    }

    private void openDrawer(int tab) {
        drawerSheet.animate().cancel();
        if (homeLayer != null) homeLayer.animate().cancel();
        drawerSheet.setVisibility(View.VISIBLE);
        if (!Prefs.isReducedAnim(this)) {
            DecelerateInterpolator interp = new DecelerateInterpolator(2.2f);
            drawerSheet.setTranslationY(dp(120));
            drawerSheet.setAlpha(0.15f);
            drawerSheet.animate()
                    .translationY(0f)
                    .alpha(1f)
                    .setDuration(90)
                    .setInterpolator(interp)
                    .start();
            if (homeLayer != null) {
                homeLayer.animate()
                        .translationY(-dp(44))
                        .scaleX(0.95f)
                        .scaleY(0.95f)
                        .alpha(0.68f)
                        .setDuration(90)
                        .setInterpolator(interp)
                        .start();
            }
        } else {
            drawerSheet.setTranslationY(0f);
            drawerSheet.setAlpha(1f);
            if (homeLayer != null) {
                homeLayer.setTranslationY(0f);
                homeLayer.setScaleX(1f);
                homeLayer.setScaleY(1f);
                homeLayer.setAlpha(1f);
            }
        }
        switchDrawerTab(tab);
    }

    private void closeDrawer() {
        hideKeyboard();
        drawerSheet.animate().cancel();
        if (homeLayer != null) homeLayer.animate().cancel();
        if (!Prefs.isReducedAnim(this)) {
            drawerSheet.animate()
                    .translationY(dp(110))
                    .alpha(0f)
                    .setDuration(75)
                    .setInterpolator(new AccelerateInterpolator(1.6f))
                    .withEndAction(() -> {
                        drawerSheet.setVisibility(View.GONE);
                        drawerSheet.setTranslationY(0f);
                        drawerSheet.setAlpha(1f);
                    })
                    .start();
            if (homeLayer != null) {
                homeLayer.animate()
                        .translationY(0f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .alpha(1f)
                        .setDuration(75)
                        .setInterpolator(new DecelerateInterpolator(1.8f))
                        .start();
            }
        } else {
            drawerSheet.setVisibility(View.GONE);
            drawerSheet.setTranslationY(0f);
            drawerSheet.setAlpha(1f);
            if (homeLayer != null) {
                homeLayer.setTranslationY(0f);
                homeLayer.setScaleX(1f);
                homeLayer.setScaleY(1f);
                homeLayer.setAlpha(1f);
            }
        }
    }

    private void switchDrawerTab(int tab) {
        drawerTab = tab;
        if (tab == 0) {
            pageAllApps.setVisibility(View.VISIBLE);
            pageCategories.setVisibility(View.GONE);
            tabAllApps.setBackgroundResource(R.drawable.bg_chip);
            tabAllApps.setTextColor(getColor(R.color.text_primary));
            tabCategories.setBackground(null);
            tabCategories.setTextColor(getColor(R.color.text_secondary));
        } else {
            pageAllApps.setVisibility(View.GONE);
            pageCategories.setVisibility(View.VISIBLE);
            tabCategories.setBackgroundResource(R.drawable.bg_chip);
            tabCategories.setTextColor(getColor(R.color.text_primary));
            tabAllApps.setBackground(null);
            tabAllApps.setTextColor(getColor(R.color.text_secondary));
            rebuildCategories();
        }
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

    private void launchApp(AppModel a) {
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
        if (isFinishing() || isDestroyed()) return;
        if (isSettingsItem(a)) {
            try { startActivity(new Intent(this, SettingsActivity.class)); } catch (Throwable ignored) {}
            return;
        }
        boolean pinned = Prefs.getSet(this, "pinned_apps").contains(a.id);
        boolean docked = Prefs.getSet(this, "dock_apps").contains(a.id);
        boolean hidden = Prefs.getSet(this, "hidden_apps").contains(a.id);

        String[] items = {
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
                        case 0: Prefs.toggleInSet(this, "pinned_apps", a.id, 30); rebuildUiLists(); break;
                        case 1: Prefs.toggleInSet(this, "dock_apps", a.id, 5); rebuildDock(); break;
                        case 2: Prefs.toggleInSet(this, "hidden_apps", a.id, 0); rebuildUiLists(); break;
                        case 3:
                            try {
                                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.pkg));
                                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                startActivity(i);
                            } catch (Throwable ignored) {}
                            break;
                        case 4:
                            try {
                                Intent i = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + a.pkg));
                                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                startActivity(i);
                            } catch (Throwable ignored) {}
                            break;
                    }
                }).show();
    }

    private void showSearchDialog() {
        if (isFinishing() || isDestroyed()) return;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.bg_glass_folder);
        box.setPadding(dp(16), dp(16), dp(16), dp(16));

        EditText input = new EditText(this);
        input.setHint(R.string.search_hint);
        input.setSingleLine(true);
        input.setTextColor(getColor(R.color.text_primary));
        input.setHintTextColor(getColor(R.color.text_secondary));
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
                    mv.setTextColor(getColor(R.color.fluent_blue));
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
        box.setBackgroundResource(R.drawable.bg_glass_folder);
        box.setPadding(dp(16), dp(16), dp(16), dp(16));

        TextView t1 = new TextView(this);
        t1.setText(R.string.card_device_title);
        t1.setTextSize(17);
        t1.setTextColor(getColor(R.color.text_primary));
        t1.getPaint().setFakeBoldText(true);
        box.addView(t1);

        TextView stats = new TextView(this);
        stats.setText(buildHealthSummary());
        stats.setTextColor(getColor(R.color.text_secondary));
        stats.setTextSize(13);
        stats.setPadding(0, dp(6), 0, dp(12));
        box.addView(stats);

        TextView notesTitle = new TextView(this);
        notesTitle.setText(R.string.card_notes_title);
        notesTitle.setTextSize(15);
        notesTitle.setTextColor(getColor(R.color.text_primary));
        notesTitle.getPaint().setFakeBoldText(true);
        notesTitle.setPadding(0, 0, 0, dp(6));
        box.addView(notesTitle);

        LinearLayout noteRow = new LinearLayout(this);
        EditText noteInput = new EditText(this);
        noteInput.setHint(R.string.add_note_hint);
        noteInput.setTextColor(getColor(R.color.text_primary));
        noteInput.setHintTextColor(getColor(R.color.text_secondary));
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
                e.setTextColor(getColor(R.color.text_secondary));
                e.setTextSize(12);
                e.setPadding(dp(4), dp(8), dp(4), dp(4));
                notesList.addView(e);
            }
            for (int i = 0; i < notes.size(); i++) {
                final int idx = i;
                TextView nv = new TextView(this);
                nv.setText("• " + notes.get(i));
                nv.setTextColor(getColor(R.color.text_primary));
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

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(drawerSearch.getWindowToken(), 0);
        } catch (Throwable ignored) {}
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
    protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        bg.shutdownNow();
        try { unregisterReceiver(pkgReceiver); } catch (Throwable ignored) {}
        try { unregisterReceiver(timeReceiver); } catch (Throwable ignored) {}
        super.onDestroy();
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
        if (v == null || v.getVisibility() != View.VISIBLE) return false;
        int[] loc = new int[2];
        v.getLocationOnScreen(loc);
        float x = ev.getRawX(), y = ev.getRawY();
        return x >= loc[0] && x <= loc[0] + v.getWidth() && y >= loc[1] && y <= loc[1] + v.getHeight();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        boolean drawerOpen = drawerSheet != null && drawerSheet.getVisibility() == View.VISIBLE;
        if (drawerOpen) {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    dSwipeX = ev.getRawX();
                    dSwipeY = ev.getRawY();
                    dSwipeHoriz = false;
                    dSwipeDown = false;
                    dSwipeCancelSent = false;
                    break;
                case MotionEvent.ACTION_MOVE:
                    float dx = ev.getRawX() - dSwipeX;
                    float dy = ev.getRawY() - dSwipeY;
                    if (!dSwipeHoriz && !dSwipeDown) {
                        View pager = findViewById(R.id.drawerPager);
                        boolean inHeader = !isTouchInsideView(ev, pager);
                        if (Math.abs(dx) > touchSlop * 2 && Math.abs(dx) > Math.abs(dy) * 1.5f) {
                            dSwipeHoriz = true;
                        } else if (dy > touchSlop && dy > Math.abs(dx) * 1.25f && (inHeader || isDrawerScrolledToTop())) {
                            dSwipeDown = true;
                        }
                    }
                    if (dSwipeDown && dy > 0f) {
                        if (!dSwipeCancelSent) {
                            dSwipeCancelSent = true;
                            MotionEvent c = MotionEvent.obtain(ev);
                            c.setAction(MotionEvent.ACTION_CANCEL);
                            super.dispatchTouchEvent(c);
                            c.recycle();
                        }
                        float dragY = dy * 0.9f;
                        drawerSheet.setTranslationY(dragY);
                        float p = Math.min(1f, dragY / dp(180));
                        drawerSheet.setAlpha(1f - (p * 0.45f));
                        if (homeLayer != null && !Prefs.isReducedAnim(this)) {
                            homeLayer.setTranslationY(-dp(44) * (1f - p));
                            float sc = 0.95f + (0.05f * p);
                            homeLayer.setScaleX(sc);
                            homeLayer.setScaleY(sc);
                            homeLayer.setAlpha(0.68f + (0.32f * p));
                        }
                        return true;
                    }
                    break;
                case MotionEvent.ACTION_UP:
                    float dx2 = ev.getRawX() - dSwipeX;
                    float dy2 = ev.getRawY() - dSwipeY;
                    if (dSwipeHoriz && Math.abs(dx2) > dp(44)) {
                        boolean rtl = isRtl();
                        if ((!rtl && dx2 < 0) || (rtl && dx2 > 0)) switchDrawerTab(1);
                        else switchDrawerTab(0);
                        dSwipeHoriz = false; dSwipeDown = false; dSwipeCancelSent = false;
                        MotionEvent c = MotionEvent.obtain(ev); c.setAction(MotionEvent.ACTION_CANCEL);
                        super.dispatchTouchEvent(c); c.recycle();
                        return true;
                    }
                    if (dSwipeDown) {
                        dSwipeHoriz = false; dSwipeDown = false; dSwipeCancelSent = false;
                        if (dy2 > dp(36)) {
                            closeDrawer();
                        } else {
                            // Snap cleanly back open if gesture was short
                            drawerSheet.animate().translationY(0f).alpha(1f).setDuration(70).start();
                            if (homeLayer != null && !Prefs.isReducedAnim(this)) {
                                homeLayer.animate().translationY(-dp(44)).scaleX(0.95f).scaleY(0.95f).alpha(0.68f).setDuration(70).start();
                            }
                        }
                        MotionEvent c = MotionEvent.obtain(ev); c.setAction(MotionEvent.ACTION_CANCEL);
                        super.dispatchTouchEvent(c); c.recycle();
                        return true;
                    }
                    dSwipeHoriz = false; dSwipeDown = false; dSwipeCancelSent = false;
                    break;
                case MotionEvent.ACTION_CANCEL:
                    if (dSwipeDown) {
                        drawerSheet.animate().translationY(0f).alpha(1f).setDuration(70).start();
                        if (homeLayer != null && !Prefs.isReducedAnim(this)) {
                            homeLayer.animate().translationY(-dp(44)).scaleX(0.95f).scaleY(0.95f).alpha(0.68f).setDuration(70).start();
                        }
                    }
                    dSwipeHoriz = false; dSwipeDown = false; dSwipeCancelSent = false;
                    break;
            }
        } else {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    dSwipeX = ev.getRawX();
                    dSwipeY = ev.getRawY();
                    dIgnoreHome = isTouchInsideView(ev, homeSearchPill);
                    break;
                case MotionEvent.ACTION_UP:
                    if (!dIgnoreHome) {
                        float dx = ev.getRawX() - dSwipeX;
                        float dy = ev.getRawY() - dSwipeY;
                        if (Math.abs(dy) > Math.abs(dx) * 1.25f && Math.abs(dy) > dp(36)) {
                            if (dy < 0) {
                                openDrawer(drawerTab);
                                MotionEvent c = MotionEvent.obtain(ev); c.setAction(MotionEvent.ACTION_CANCEL);
                                super.dispatchTouchEvent(c); c.recycle();
                                return true;
                            } else {
                                expandNotificationsSafe();
                                return true;
                            }
                        }
                    }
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
            if (isHome) label.setTextColor(getColor(R.color.text_on_wallpaper));
            else label.setTextColor(getColor(R.color.text_primary));

            v.setOnClickListener(view -> launchApp(a));
            v.setOnLongClickListener(view -> { showAppMenu(a); return true; });
            return v;
        }
    }
}
