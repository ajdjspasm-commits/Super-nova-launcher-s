package com.fluentlite.launcher;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Set;

public class SettingsActivity extends Activity {
    private LinearLayout container;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Prefs.applyNightMode(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        container = findViewById(R.id.settingsContainer);

        if ("amoled".equals(Prefs.getTheme(this))) {
            findViewById(R.id.settingsRoot).setBackgroundColor(Color.BLACK);
        }

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        applyInsets();
        buildUi();
    }

    private void applyInsets() {
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                Window w = getWindow();
                if (w != null) w.setDecorFitsSystemWindows(false);
            }
            View root = findViewById(R.id.settingsRoot);
            root.setOnApplyWindowInsetsListener((v, insets) -> {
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

    private void buildUi() {
        container.removeAllViews();

        // 1. Live Preview Card at the top of Settings
        container.addView(buildLivePreviewCard());

        // 2. 2-Column Bento Grid Cards (dark rounded surfaces + sky-blue icons)
        LinearLayout row1 = makeBentoRow();
        row1.addView(makeBentoCardWithSwitch(
                R.drawable.ic_home_grid,
                getString(R.string.bento_home_title),
                getString(R.string.bento_home_sub),
                getString(R.string.pref_lock_layout),
                Prefs.isLayoutLocked(this),
                locked -> Prefs.setLayoutLocked(this, locked),
                v -> showHomeSheet()
        ));
        row1.addView(makeSpacer());
        row1.addView(makeBentoCard(
                R.drawable.ic_palette,
                getString(R.string.bento_theme_title),
                getString(R.string.bento_theme_sub),
                v -> showThemeSheet()
        ));
        container.addView(row1);

        LinearLayout row2 = makeBentoRow();
        row2.addView(makeBentoCard(
                R.drawable.ic_drawer_grid,
                getString(R.string.bento_drawer_title),
                getString(R.string.bento_drawer_sub),
                v -> showDrawerSheet()
        ));
        row2.addView(makeSpacer());
        row2.addView(makeBentoCard(
                R.drawable.ic_bolt,
                getString(R.string.bento_perf_title),
                getString(R.string.bento_perf_sub),
                v -> showPerfSheet()
        ));
        container.addView(row2);

        LinearLayout row3 = makeBentoRow();
        row3.addView(makeBentoCard(
                R.drawable.ic_backup,
                getString(R.string.bento_backup_title),
                getString(R.string.bento_backup_sub),
                v -> showBackupSheet()
        ));
        row3.addView(makeSpacer());
        row3.addView(makeBentoCard(
                R.drawable.ic_info,
                getString(R.string.bento_about_title),
                getString(R.string.bento_about_sub),
                v -> showAboutDialog()
        ));
        container.addView(row3);

        // Copyright footer
        TextView about = new TextView(this);
        about.setText(getString(R.string.pref_about, "2.5") + "\n" + getString(R.string.pref_developer_copyright));
        about.setTextSize(11);
        about.setTextColor(getColor(R.color.bento_text_secondary));
        about.setPadding(dp(8), dp(14), dp(8), dp(8));
        about.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        container.addView(about);
    }

    private View buildLivePreviewCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_bento_card);
        card.setPadding(dp(16), dp(14), dp(16), dp(16));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(4);
        clp.bottomMargin = dp(12);
        card.setLayoutParams(clp);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText(R.string.live_preview_title);
        title.setTextSize(15);
        title.setTextColor(getColor(R.color.bento_text_primary));
        title.getPaint().setFakeBoldText(true);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView badge = new TextView(this);
        badge.setText(getString(AppModel.shapeLabelRes(Prefs.getIconShape(this))) + " · " + Prefs.getCornerRadius(this) + "%");
        badge.setTextSize(11);
        badge.setTextColor(getColor(R.color.sky_accent));
        badge.setBackgroundResource(R.drawable.bg_bento_icon);
        badge.setPadding(dp(8), dp(3), dp(8), dp(3));

        head.addView(title);
        head.addView(badge);
        card.addView(head);

        TextView sub = new TextView(this);
        sub.setText(R.string.live_preview_sub);
        sub.setTextSize(12);
        sub.setTextColor(getColor(R.color.bento_text_secondary));
        sub.setPadding(0, dp(2), 0, dp(12));
        card.addView(sub);

        // Mini wallpaper preview stage with 4 masked sample icons
        LinearLayout stage = new LinearLayout(this);
        stage.setOrientation(LinearLayout.HORIZONTAL);
        stage.setGravity(Gravity.CENTER);
        stage.setPadding(dp(10), dp(14), dp(10), dp(14));
        GradientDrawable stageBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF0E2235, 0xFF1A435C, 0xFF0B1926}
        );
        stageBg.setCornerRadius(dp(16));
        stage.setBackground(stageBg);

        int[] colors = {0xFF0EA5E9, 0xFF10B981, 0xFFF59E0B, 0xFFEF4444};
        String shape = Prefs.getIconShape(this);
        int radius = Prefs.getCornerRadius(this);
        for (int i = 0; i < 4; i++) {
            ImageView iv = new ImageView(this);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(46), dp(46));
            ilp.setMargins(dp(10), 0, dp(10), 0);
            iv.setLayoutParams(ilp);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            if (i == 0) {
                iv.setImageBitmap(AppCache.maskIcon(getDrawable(R.drawable.ic_settings_tile), shape, radius));
            } else {
                GradientDrawable sampleBg = new GradientDrawable();
                sampleBg.setColor(colors[i]);
                iv.setImageBitmap(AppCache.maskIcon(sampleBg, shape, radius));
            }
            stage.addView(iv);
        }
        card.addView(stage);
        card.setOnClickListener(v -> showThemeSheet());
        return card;
    }

    private LinearLayout makeBentoRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = dp(12);
        row.setLayoutParams(rlp);
        return row;
    }

    private View makeSpacer() {
        View s = new View(this);
        s.setLayoutParams(new LinearLayout.LayoutParams(dp(12), 1));
        return s;
    }

    private LinearLayout makeBentoCard(int iconRes, String title, String subtitle, View.OnClickListener onClick) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_bento_card);
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        card.setMinimumHeight(dp(124));
        card.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        card.setOnClickListener(onClick);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setBackgroundResource(R.drawable.bg_bento_icon);
        icon.setPadding(dp(8), dp(8), dp(8), dp(8));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(38), dp(38));
        icon.setLayoutParams(ilp);
        card.addView(icon);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextSize(15);
        tvTitle.setTextColor(getColor(R.color.bento_text_primary));
        tvTitle.getPaint().setFakeBoldText(true);
        tvTitle.setPadding(0, dp(12), 0, dp(4));
        card.addView(tvTitle);

        TextView tvSub = new TextView(this);
        tvSub.setText(subtitle);
        tvSub.setTextSize(12);
        tvSub.setTextColor(getColor(R.color.bento_text_secondary));
        tvSub.setMaxLines(2);
        card.addView(tvSub);

        return card;
    }

    private LinearLayout makeBentoCardWithSwitch(
            int iconRes,
            String title,
            String subtitle,
            String switchLabel,
            boolean checked,
            BoolCb cb,
            View.OnClickListener onClick
    ) {
        LinearLayout card = makeBentoCard(iconRes, title, subtitle, onClick);
        LinearLayout swRow = new LinearLayout(this);
        swRow.setOrientation(LinearLayout.HORIZONTAL);
        swRow.setGravity(Gravity.CENTER_VERTICAL);
        swRow.setPadding(0, dp(10), 0, 0);

        TextView lbl = new TextView(this);
        lbl.setText(switchLabel);
        lbl.setTextSize(11);
        lbl.setTextColor(getColor(R.color.sky_accent));
        lbl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        lbl.setMaxLines(1);

        Switch sw = new Switch(this);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener((b, c) -> cb.onChanged(c));

        swRow.addView(lbl);
        swRow.addView(sw);
        card.addView(swRow);
        return card;
    }

    private LinearLayout makeDialogBox(String title) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.bg_bento_card);
        box.setPadding(dp(18), dp(18), dp(18), dp(14));
        TextView head = new TextView(this);
        head.setText(title);
        head.setTextSize(17);
        head.setTextColor(getColor(R.color.bento_text_primary));
        head.getPaint().setFakeBoldText(true);
        head.setPadding(0, 0, 0, dp(12));
        box.addView(head);
        return box;
    }

    private void showStyledDialog(View content) {
        ScrollView sv = new ScrollView(this);
        sv.addView(content);
        AlertDialog d = new AlertDialog.Builder(this).setView(sv).create();
        if (d.getWindow() != null) d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        d.show();
    }

    private void showHomeSheet() {
        LinearLayout box = makeDialogBox(getString(R.string.bento_home_title));
        addSwitch(box, getString(R.string.pref_lock_layout), Prefs.isLayoutLocked(this), c -> {
            Prefs.setLayoutLocked(this, c);
            buildUi();
        });
        addDivider(box);
        addRow(box, getString(R.string.pref_home_cols), String.valueOf(Prefs.getHomeCols(this)), v -> pickCols());
        addDivider(box);
        addSwitch(box, getString(R.string.pref_home_labels), Prefs.showHomeLabels(this), c -> Prefs.setHomeLabels(this, c));
        addDivider(box);
        addSwitch(box, getString(R.string.pref_search_bar), Prefs.showSearchBar(this), c -> Prefs.setShowSearchBar(this, c));
        addDivider(box);
        addRow(box, getString(R.string.pref_reset_search_pos), "", v -> {
            Prefs.resetSearchPillPos(this);
            Toast.makeText(this, R.string.search_pos_reset, Toast.LENGTH_SHORT).show();
        });
        showStyledDialog(box);
    }

    private void showThemeSheet() {
        LinearLayout box = makeDialogBox(getString(R.string.bento_theme_title));
        addRow(box, getString(R.string.pref_theme), themeLabel(Prefs.getTheme(this)), v -> pickTheme());
        addDivider(box);
        addRow(box, getString(R.string.pref_icon_shape), getString(AppModel.shapeLabelRes(Prefs.getIconShape(this))), v -> pickShape());
        addDivider(box);
        addCornerRadiusSlider(box);
        showStyledDialog(box);
    }

    private void showDrawerSheet() {
        LinearLayout box = makeDialogBox(getString(R.string.bento_drawer_title));
        String dStyle = "list".equals(Prefs.getDrawerStyle(this)) ? getString(R.string.drawer_list) : getString(R.string.drawer_grid);
        addRow(box, getString(R.string.pref_drawer_style), dStyle, v -> {
            Prefs.setDrawerStyle(this, "list".equals(Prefs.getDrawerStyle(this)) ? "grid" : "list");
            Toast.makeText(this, "list".equals(Prefs.getDrawerStyle(this)) ? R.string.drawer_list : R.string.drawer_grid, Toast.LENGTH_SHORT).show();
        });
        addDivider(box);
        addRow(box, getString(R.string.hidden_apps), "", v -> showHiddenAppsDialog());
        addDivider(box);
        addRow(box, getString(R.string.pref_clear_cache), "", v -> {
            AppCache.invalidate(this);
            Toast.makeText(this, R.string.cache_cleared, Toast.LENGTH_SHORT).show();
        });
        showStyledDialog(box);
    }

    private void showHiddenAppsDialog() {
        Set<String> hidden = Prefs.getSet(this, "hidden_apps");
        if (hidden.isEmpty()) {
            Toast.makeText(this, R.string.no_hidden_apps, Toast.LENGTH_SHORT).show();
            return;
        }
        String[] ids = hidden.toArray(new String[0]);
        String[] labels = new String[ids.length];
        for (int i = 0; i < ids.length; i++) {
            String custom = Prefs.getCustomLabel(this, ids[i]);
            labels[i] = custom != null ? custom : Prefs.labels(this).getString(ids[i], ids[i]);
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.hidden_apps)
                .setItems(labels, (d, which) -> {
                    Prefs.toggleInSet(this, "hidden_apps", ids[which], 0);
                    Toast.makeText(this, R.string.action_unhide_app, Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void showPerfSheet() {
        LinearLayout box = makeDialogBox(getString(R.string.bento_perf_title));
        addSwitch(box, getString(R.string.pref_reduced_anim), Prefs.isReducedAnim(this), c -> Prefs.setReducedAnim(this, c));
        addDivider(box);
        addSwitch(box, getString(R.string.pref_feed_enabled), Prefs.isFeedEnabled(this), c -> Prefs.setFeedEnabled(this, c));
        addDivider(box);
        try {
            ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            if (am != null) {
                am.getMemoryInfo(mi);
                long total = mi.totalMem / (1024 * 1024);
                long used = (mi.totalMem - mi.availMem) / (1024 * 1024);
                TextView mem = new TextView(this);
                mem.setText(getString(R.string.ram_label, (int) used, (int) total));
                mem.setTextSize(13);
                mem.setTextColor(getColor(R.color.sky_accent));
                mem.setPadding(dp(4), dp(12), dp(4), dp(4));
                box.addView(mem);
            }
        } catch (Throwable ignored) {}
        showStyledDialog(box);
    }

    private void showBackupSheet() {
        LinearLayout box = makeDialogBox(getString(R.string.bento_backup_title));
        addRow(box, getString(R.string.pref_default_launcher), "", v -> {
            try { startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)); } catch (Throwable ignored) {}
        });
        addDivider(box);
        addRow(box, getString(R.string.pref_export_backup), "", v -> {
            String json = Prefs.exportJson(this);
            try {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("SuprnovaLite", json));
                Toast.makeText(this, R.string.backup_saved, Toast.LENGTH_SHORT).show();
            } catch (Throwable t) {
                Toast.makeText(this, R.string.backup_failed, Toast.LENGTH_SHORT).show();
            }
        });
        addDivider(box);
        addRow(box, getString(R.string.pref_import_backup), "", v -> promptImport());
        showStyledDialog(box);
    }

    private void showAboutDialog() {
        LinearLayout box = makeDialogBox(getString(R.string.pref_about, "2.5"));
        TextView desc = new TextView(this);
        desc.setText(getString(R.string.pref_about_desc) + "\n\n" + getString(R.string.pref_developer_copyright));
        desc.setTextSize(13);
        desc.setTextColor(getColor(R.color.bento_text_secondary));
        box.addView(desc);
        showStyledDialog(box);
    }

    private void addCornerRadiusSlider(LinearLayout card) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(dp(4), dp(12), dp(4), dp(6));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        TextView title = new TextView(this);
        title.setText(R.string.pref_corner_radius);
        title.setTextSize(15);
        title.setTextColor(getColor(R.color.bento_text_primary));
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView pct = new TextView(this);
        pct.setText(Prefs.getCornerRadius(this) + "%");
        pct.setTextSize(14);
        pct.setTextColor(getColor(R.color.sky_accent));
        pct.getPaint().setFakeBoldText(true);
        header.addView(title);
        header.addView(pct);
        wrap.addView(header);

        SeekBar sb = new SeekBar(this);
        sb.setMax(50);
        sb.setProgress(Prefs.getCornerRadius(this));
        sb.setPadding(dp(4), dp(8), dp(4), dp(2));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                pct.setText(progress + "%");
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                Prefs.setCornerRadius(SettingsActivity.this, seekBar.getProgress());
                AppCache.invalidate(SettingsActivity.this);
                AppCache.warmCacheAsync(SettingsActivity.this, AppCache.loadAppsFromPrefs(SettingsActivity.this), null);
                buildUi();
            }
        });
        wrap.addView(sb);
        card.addView(wrap);
    }

    private void pickShape() {
        List<String> shapes = AppModel.allShapes();
        String[] labels = new String[shapes.size()];
        int cur = 0;
        String active = Prefs.getIconShape(this);
        for (int i = 0; i < shapes.size(); i++) {
            labels[i] = getString(AppModel.shapeLabelRes(shapes.get(i)));
            if (shapes.get(i).equals(active)) cur = i;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.pref_icon_shape)
                .setSingleChoiceItems(labels, cur, (d, which) -> {
                    Prefs.setIconShape(this, shapes.get(which));
                    AppCache.invalidate(this);
                    AppCache.warmCacheAsync(this, AppCache.loadAppsFromPrefs(this), null);
                    d.dismiss();
                    buildUi();
                }).show();
    }

    private void pickTheme() {
        String[] vals = {"system", "light", "dark", "amoled"};
        String[] labels = {
                getString(R.string.theme_system),
                getString(R.string.theme_light),
                getString(R.string.theme_dark),
                getString(R.string.theme_amoled)
        };
        int cur = 0;
        for (int i = 0; i < vals.length; i++) if (vals[i].equals(Prefs.getTheme(this))) cur = i;
        new AlertDialog.Builder(this)
                .setTitle(R.string.pref_theme)
                .setSingleChoiceItems(labels, cur, (d, which) -> {
                    Prefs.setTheme(this, vals[which]);
                    d.dismiss();
                    recreate();
                }).show();
    }

    private String themeLabel(String t) {
        switch (t) {
            case "light": return getString(R.string.theme_light);
            case "dark": return getString(R.string.theme_dark);
            case "amoled": return getString(R.string.theme_amoled);
            default: return getString(R.string.theme_system);
        }
    }

    private void pickCols() {
        String[] opts = {"3", "4", "5", "6"};
        int cur = Math.max(0, Math.min(3, Prefs.getHomeCols(this) - 3));
        new AlertDialog.Builder(this)
                .setTitle(R.string.pref_home_cols)
                .setSingleChoiceItems(opts, cur, (d, which) -> {
                    Prefs.setHomeCols(this, 3 + which);
                    d.dismiss();
                    buildUi();
                }).show();
    }

    private void promptImport() {
        EditText et = new EditText(this);
        et.setHint("{...}");
        new AlertDialog.Builder(this)
                .setTitle(R.string.pref_import_backup)
                .setView(et)
                .setPositiveButton(R.string.add_button, (d, w) -> {
                    boolean ok = Prefs.importJson(this, et.getText().toString());
                    if (ok) AppCache.invalidate(this);
                    Toast.makeText(this, ok ? R.string.backup_restored : R.string.backup_failed, Toast.LENGTH_SHORT).show();
                    if (ok) recreate();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void addRow(LinearLayout card, String title, String value, View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(4), dp(13), dp(4), dp(13));
        row.setOnClickListener(onClick);
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextSize(15);
        tv.setTextColor(getColor(R.color.bento_text_primary));
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(tv);
        if (!value.isEmpty()) {
            TextView vv = new TextView(this);
            vv.setText(value);
            vv.setTextSize(13);
            vv.setTextColor(getColor(R.color.sky_accent));
            row.addView(vv);
        }
        card.addView(row);
    }

    private interface BoolCb { void onChanged(boolean v); }

    private void addSwitch(LinearLayout card, String title, boolean checked, BoolCb cb) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(4), dp(9), dp(4), dp(9));
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextSize(15);
        tv.setTextColor(getColor(R.color.bento_text_primary));
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch sw = new Switch(this);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener((b, c) -> cb.onChanged(c));
        row.addView(tv);
        row.addView(sw);
        card.addView(row);
    }

    private void addDivider(LinearLayout card) {
        View d = new View(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1);
        lp.setMargins(dp(4), 0, dp(4), 0);
        d.setLayoutParams(lp);
        d.setBackgroundColor(getColor(R.color.divider));
        card.addView(d);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
