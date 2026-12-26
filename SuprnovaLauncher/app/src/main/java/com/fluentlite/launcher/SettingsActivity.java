package com.fluentlite.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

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
                    top = sb.top; bottom = sb.bottom;
                }
                v.setPadding(0, top, 0, bottom);
                return insets;
            });
        } catch (Throwable ignored) {}
    }

    private void buildUi() {
        container.removeAllViews();

        // Appearance
        addSection(getString(R.string.section_appearance));
        LinearLayout appCard = makeCard();
        addRow(appCard, getString(R.string.pref_theme), themeLabel(Prefs.getTheme(this)), v -> pickTheme());
        addDivider(appCard);
        addRow(appCard, getString(R.string.pref_icon_shape), getString(AppModel.shapeLabelRes(Prefs.getIconShape(this))), v -> pickShape());
        addDivider(appCard);
        addCornerRadiusSlider(appCard);
        container.addView(appCard);

        // Layout
        addSection(getString(R.string.section_layout));
        LinearLayout layCard = makeCard();
        String dStyle = "list".equals(Prefs.getDrawerStyle(this)) ? getString(R.string.drawer_list) : getString(R.string.drawer_grid);
        addRow(layCard, getString(R.string.pref_drawer_style), dStyle, v -> {
            Prefs.setDrawerStyle(this, "list".equals(Prefs.getDrawerStyle(this)) ? "grid" : "list");
            buildUi();
        });
        addDivider(layCard);
        addRow(layCard, getString(R.string.pref_home_cols), String.valueOf(Prefs.getHomeCols(this)), v -> pickCols());
        addDivider(layCard);
        addSwitch(layCard, getString(R.string.pref_home_labels), Prefs.showHomeLabels(this), c -> Prefs.setHomeLabels(this, c));
        addDivider(layCard);
        addSwitch(layCard, getString(R.string.pref_search_bar), Prefs.showSearchBar(this), c -> Prefs.setShowSearchBar(this, c));
        addDivider(layCard);
        addRow(layCard, getString(R.string.pref_reset_search_pos), "", v -> {
            Prefs.resetSearchPillPos(this);
            Toast.makeText(this, R.string.search_pos_reset, Toast.LENGTH_SHORT).show();
        });
        container.addView(layCard);

        // Performance
        addSection(getString(R.string.section_performance));
        LinearLayout perfCard = makeCard();
        addSwitch(perfCard, getString(R.string.pref_feed_enabled), Prefs.isFeedEnabled(this), c -> Prefs.setFeedEnabled(this, c));
        addDivider(perfCard);
        addSwitch(perfCard, getString(R.string.pref_reduced_anim), Prefs.isReducedAnim(this), c -> Prefs.setReducedAnim(this, c));
        container.addView(perfCard);

        // Backup & System
        addSection(getString(R.string.section_backup));
        LinearLayout sysCard = makeCard();
        addRow(sysCard, getString(R.string.pref_default_launcher), "", v -> {
            try { startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)); } catch (Throwable ignored) {}
        });
        addDivider(sysCard);
        addRow(sysCard, getString(R.string.pref_clear_cache), "", v -> {
            AppCache.invalidate(this);
            Toast.makeText(this, R.string.cache_cleared, Toast.LENGTH_SHORT).show();
        });
        addDivider(sysCard);
        addRow(sysCard, getString(R.string.pref_export_backup), "", v -> {
            String json = Prefs.exportJson(this);
            try {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("FluentLite", json));
                Toast.makeText(this, R.string.backup_saved, Toast.LENGTH_SHORT).show();
            } catch (Throwable t) {
                Toast.makeText(this, R.string.backup_failed, Toast.LENGTH_SHORT).show();
            }
        });
        addDivider(sysCard);
        addRow(sysCard, getString(R.string.pref_import_backup), "", v -> promptImport());
        container.addView(sysCard);

        // About & Copyright
        TextView about = new TextView(this);
        about.setText(getString(R.string.pref_about, "2.5") + "\n" + getString(R.string.pref_about_desc) + "\n" + getString(R.string.pref_developer_copyright));
        about.setTextSize(12);
        about.setTextColor(getColor(R.color.text_secondary));
        about.setPadding(dp(8), dp(18), dp(8), dp(8));
        about.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        container.addView(about);
    }

    private void addCornerRadiusSlider(LinearLayout card) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(dp(16), dp(12), dp(16), dp(12));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        TextView title = new TextView(this);
        title.setText(R.string.pref_corner_radius);
        title.setTextSize(15);
        title.setTextColor(getColor(R.color.text_primary));
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView pct = new TextView(this);
        pct.setText(Prefs.getCornerRadius(this) + "%");
        pct.setTextSize(14);
        pct.setTextColor(getColor(R.color.fluent_blue));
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

    private void addSection(String title) {
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextSize(13);
        tv.setTextColor(getColor(R.color.fluent_blue));
        tv.getPaint().setFakeBoldText(true);
        tv.setPadding(dp(8), dp(16), dp(8), dp(6));
        container.addView(tv);
    }

    private LinearLayout makeCard() {
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setBackgroundResource(R.drawable.bg_card);
        return ll;
    }

    private void addRow(LinearLayout card, String title, String value, View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(14));
        row.setOnClickListener(onClick);
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextSize(15);
        tv.setTextColor(getColor(R.color.text_primary));
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(tv);
        if (!value.isEmpty()) {
            TextView vv = new TextView(this);
            vv.setText(value);
            vv.setTextSize(13);
            vv.setTextColor(getColor(R.color.text_secondary));
            row.addView(vv);
        }
        card.addView(row);
    }

    private interface BoolCb { void onChanged(boolean v); }

    private void addSwitch(LinearLayout card, String title, boolean checked, BoolCb cb) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(16), dp(10), dp(16), dp(10));
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextSize(15);
        tv.setTextColor(getColor(R.color.text_primary));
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
        lp.setMargins(dp(16), 0, dp(16), 0);
        d.setLayoutParams(lp);
        d.setBackgroundColor(getColor(R.color.divider));
        card.addView(d);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
