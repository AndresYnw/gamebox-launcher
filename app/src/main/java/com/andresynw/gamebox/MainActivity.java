package com.andresynw.gamebox;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Pantalla de inicio para TV: filas de tarjetas grandes, solo con control remoto. */
public class MainActivity extends Activity {
    private static final String[] STREAMING = {
        "com.netflix.mediaclient", "com.netflix.ninja", "com.google.android.youtube.tv",
        "com.amazon.amazonvideo.livingroom", "com.disney.disneyplus", "com.wbd.stream",
        "com.android.vending"
    };
    private static final Set<String> HIDDEN = new HashSet<>();
    static { Collections.addAll(HIDDEN, "com.nj.boxui", "com.vrt.test"); }

    private static final class App {
        String pkg, label;
        Intent launch;
        Drawable art;
        boolean banner;
    }

    private final Map<String, App> apps = new HashMap<>();
    private SharedPreferences prefs;
    private LinearLayout rows;
    private TextView title;
    private String focusedKey;
    private View restore;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("home", MODE_PRIVATE);

        LinearLayout root = column();
        GradientDrawable background = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {Color.rgb(20, 36, 52), Color.rgb(10, 14, 20)});
        root.setBackground(background);
        root.setPadding(0, dp(24), 0, 0);

        LinearLayout top = new LinearLayout(this);
        top.setPadding(dp(48), 0, dp(48), 0);
        top.addView(text("GameBox", 18, Color.rgb(143, 227, 192)),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextClock clock = new TextClock(this);
        clock.setTextColor(Color.WHITE);
        clock.setTextSize(22);
        top.addView(clock);
        root.addView(top);

        title = text("", 40, Color.WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(dp(48), dp(20), dp(48), 0);
        title.setSingleLine(true);
        root.addView(title);
        TextView hint = text("OK: abrir  ·  Mantén OK o pulsa Menú: favorito", 15, Color.rgb(195, 204, 214));
        hint.setPadding(dp(48), 0, dp(48), dp(12));
        root.addView(hint);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        rows = column();
        rows.setPadding(0, 0, 0, dp(200));
        rows.setClipChildren(false);
        scroll.addView(rows);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadApps();
        draw();
    }

    /** Atrás no cierra la pantalla de inicio. */
    @Override
    public void onBackPressed() {
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Set<String> installed = new HashSet<>();
        String[] categories = {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER};
        for (String category : categories) {
            Intent query = new Intent(Intent.ACTION_MAIN).addCategory(category);
            for (ResolveInfo info : pm.queryIntentActivities(query, 0)) {
                String pkg = info.activityInfo.packageName;
                if (pkg.equals(getPackageName()) || HIDDEN.contains(pkg)) continue;
                installed.add(pkg);
                if (apps.containsKey(pkg)) continue;
                App app = new App();
                app.pkg = pkg;
                app.label = String.valueOf(info.loadLabel(pm));
                app.launch = new Intent(query)
                        .setClassName(pkg, info.activityInfo.name)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                app.art = info.activityInfo.loadBanner(pm);
                app.banner = app.art != null;
                if (app.art == null) app.art = info.loadIcon(pm);
                apps.put(pkg, app);
            }
        }
        apps.keySet().retainAll(installed);
    }

    private void draw() {
        rows.removeAllViews();
        restore = null;
        Set<String> favorites = favorites();

        List<App> all = new ArrayList<>(apps.values());
        Collections.sort(all, (a, b) -> a.label.compareToIgnoreCase(b.label));

        List<App> streaming = new ArrayList<>();
        for (String pkg : STREAMING) {
            if (apps.containsKey(pkg)) streaming.add(apps.get(pkg));
        }
        List<App> favorite = new ArrayList<>();
        for (App app : all) {
            if (favorites.contains(app.pkg)) favorite.add(app);
        }

        addRow("Streaming", streaming);
        addRow("Favoritos", favorite);
        addRow("Todas las apps", all);

        LinearLayout system = addRowTitle("Sistema");
        App settings = new App();
        settings.pkg = "settings";
        settings.label = "Ajustes";
        settings.launch = new Intent(Settings.ACTION_SETTINGS);
        system.addView(card("Sistema", settings));

        if (restore == null && rows.getChildCount() > 1) {
            restore = ((ViewGroup) ((ViewGroup) rows.getChildAt(1)).getChildAt(0)).getChildAt(0);
        }
        if (restore != null) restore.requestFocus();
    }

    private LinearLayout addRowTitle(String name) {
        TextView heading = text(name, 18, Color.WHITE);
        heading.setPadding(dp(48), dp(8), 0, 0);
        rows.addView(heading);

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setClipChildren(false);
        LinearLayout row = new LinearLayout(this);
        row.setClipChildren(false);
        row.setPadding(dp(48), dp(14), dp(48), dp(14));
        scroll.addView(row);
        rows.addView(scroll);
        return row;
    }

    private void addRow(String name, List<App> list) {
        if (list.isEmpty()) return;
        LinearLayout row = addRowTitle(name);
        for (App app : list) row.addView(card(name, app));
    }

    private View card(String row, final App app) {
        final LinearLayout card = column();
        card.setGravity(Gravity.CENTER);
        card.setFocusable(true);
        card.setClickable(true);
        card.setBackground(box(false));
        card.setPadding(dp(8), dp(8), dp(8), dp(8));

        if (app.art != null) {
            ImageView image = new ImageView(this);
            image.setImageDrawable(app.art);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            card.addView(image, new LinearLayout.LayoutParams(dp(app.banner ? 196 : 64), 0, 1));
        }
        TextView label = text(app.label, app.art == null ? 22 : 14, Color.WHITE);
        label.setSingleLine(true);
        label.setGravity(Gravity.CENTER);
        card.addView(label);

        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(212), dp(124));
        size.rightMargin = dp(20);
        card.setLayoutParams(size);

        final String key = row + "/" + app.pkg;
        if (key.equals(focusedKey)) restore = card;
        card.setOnFocusChangeListener((view, focused) -> {
            view.setBackground(box(focused));
            float scale = focused ? 1.08f : 1f;
            view.animate().scaleX(scale).scaleY(scale).setDuration(120);
            if (focused) {
                focusedKey = key;
                title.setText(app.label);
            }
        });
        card.setOnClickListener(view -> open(app));
        card.setOnLongClickListener(view -> toggleFavorite(app));
        card.setOnKeyListener((view, code, event) -> {
            if (code != KeyEvent.KEYCODE_MENU || event.getAction() != KeyEvent.ACTION_UP) return false;
            return toggleFavorite(app);
        });
        return card;
    }

    private void open(App app) {
        try {
            startActivity(app.launch);
        } catch (RuntimeException error) {
            Toast.makeText(this, "No se pudo abrir " + app.label, Toast.LENGTH_SHORT).show();
        }
    }

    private Set<String> favorites() {
        return new HashSet<>(prefs.getStringSet("favorites", new HashSet<>()));
    }

    private boolean toggleFavorite(App app) {
        if (app.pkg.equals("settings")) return false;
        Set<String> favorites = favorites();
        boolean added = favorites.add(app.pkg);
        if (!added) favorites.remove(app.pkg);
        prefs.edit().putStringSet("favorites", favorites).apply();
        Toast.makeText(this, added ? "Añadido a favoritos" : "Quitado de favoritos", Toast.LENGTH_SHORT).show();
        // Redibujar después de que termine el evento de la tecla.
        rows.post(this::draw);
        return true;
    }

    private GradientDrawable box(boolean focused) {
        GradientDrawable box = new GradientDrawable();
        box.setColor(focused ? Color.argb(80, 143, 227, 192) : Color.argb(28, 255, 255, 255));
        box.setCornerRadius(dp(10));
        if (focused) box.setStroke(dp(3), Color.rgb(143, 227, 192));
        return box;
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
