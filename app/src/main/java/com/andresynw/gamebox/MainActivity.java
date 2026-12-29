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
    private static final int DARK = Color.rgb(18, 19, 22);
    private static final int ACCENT = Color.rgb(143, 227, 192);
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
    private View streamingFirst;
    private boolean showAll;
    private String focusedKey;
    private View restore;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("home", MODE_PRIVATE);

        LinearLayout root = column();
        root.setBackgroundColor(DARK);
        root.setClipChildren(false);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(48), dp(14), dp(48), dp(6));
        top.addView(pill("Inicio", view -> show(false)));
        top.addView(pill("Apps", view -> show(true)));
        top.addView(pill("Ajustes", view -> openSettings()));
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        TextClock clock = new TextClock(this);
        clock.setTextColor(Color.WHITE);
        clock.setTextSize(22);
        top.addView(clock);
        root.addView(top);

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
        if (showAll) show(false);
    }

    /** El botón Inicio del control vuelve a la pantalla principal. */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        show(false);
    }

    private void show(boolean all) {
        showAll = all;
        focusedKey = null;
        draw();
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Set<String> installed = new HashSet<>();
        String[] categories = {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER};
        for (String category : categories) {
            Intent query = new Intent(Intent.ACTION_MAIN).addCategory(category);
            for (ResolveInfo info : pm.queryIntentActivities(query, 0)) {
                String pkg = info.activityInfo.packageName;
                // Los ajustes ya están en la barra superior.
                if (pkg.equals(getPackageName()) || HIDDEN.contains(pkg) || pkg.endsWith(".settings")) continue;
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

        if (showAll) {
            drawGrid(all);
            return;
        }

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

        streamingFirst = firstCard(streaming.isEmpty() ? null : "Streaming");
        if (restore == null) restore = streamingFirst != null ? streamingFirst : firstCard("Todas las apps");
        focus(restore);
    }

    /** Todas las apps a la vista, cinco por fila. */
    private void drawGrid(List<App> all) {
        LinearLayout row = null;
        View first = null;
        for (int i = 0; i < all.size(); i++) {
            if (i % 5 == 0) row = addRowTitle(i == 0 ? "Todas las apps (" + all.size() + ")" : null);
            View card = card("Todas las apps", all.get(i));
            row.addView(card);
            if (first == null) first = card;
        }
        focus(restore != null ? restore : first);
    }

    private View firstCard(String row) {
        if (row == null) return null;
        View found = rows.findViewWithTag(row);
        return found == null ? null : ((ViewGroup) found).getChildAt(0);
    }

    private void focus(View view) {
        if (view != null) view.requestFocus();
    }

    private void openSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        } catch (RuntimeException error) {
            Toast.makeText(this, "No se pudo abrir Ajustes", Toast.LENGTH_SHORT).show();
        }
    }

    private TextView pill(String name, View.OnClickListener action) {
        TextView pill = text(name, 17, Color.WHITE);
        pill.setPadding(dp(20), dp(8), dp(20), dp(8));
        pill.setFocusable(true);
        pill.setClickable(true);
        pill.setOnClickListener(action);
        pill.setOnFocusChangeListener((view, focused) -> view.setBackground(focused ? box(true, Color.rgb(48, 51, 58)) : null));
        return pill;
    }

    /** Color de fondo de cada tarjeta. */
    private static int tint(String pkg) {
        if (pkg.startsWith("com.netflix")) return Color.rgb(20, 20, 20);
        if (pkg.contains("youtube")) return Color.rgb(190, 30, 30);
        if (pkg.equals("com.android.vending")) return Color.rgb(240, 240, 240);
        if (pkg.contains("spotify")) return Color.rgb(20, 40, 28);
        return Color.rgb(48, 51, 58);
    }

    private LinearLayout addRowTitle(String name) {
        TextView heading = text(name, 18, Color.WHITE);
        heading.setPadding(dp(48), dp(8), 0, 0);
        if (name != null) rows.addView(heading);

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
        row.setTag(name);
        for (App app : list) row.addView(card(name, app));
    }

    /** Tarjeta estilo TV: imagen grande y nombre debajo. */
    private View card(String row, final App app) {
        boolean big = !row.equals("Todas las apps");
        int width = big ? 232 : 164;
        int height = big ? 130 : 92;
        final LinearLayout card = column();
        card.setFocusable(true);
        card.setClickable(true);
        card.setClipChildren(false);

        final android.widget.FrameLayout tile = new android.widget.FrameLayout(this);
        final int color = tint(app.pkg);
        tile.setBackground(box(false, color));
        ImageView image = new ImageView(this);
        image.setImageDrawable(app.art);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        android.widget.FrameLayout.LayoutParams art = new android.widget.FrameLayout.LayoutParams(
                dp(app.banner ? width - 12 : height / 2 + 8), dp(app.banner ? height - 12 : height / 2 + 8),
                Gravity.CENTER);
        tile.addView(image, art);
        card.addView(tile, new LinearLayout.LayoutParams(dp(width), dp(height)));

        final TextView label = text(app.label, 14, Color.rgb(150, 155, 165));
        label.setSingleLine(true);
        label.setGravity(Gravity.CENTER);
        label.setPadding(0, dp(12), 0, 0);
        card.addView(label, new LinearLayout.LayoutParams(dp(width), ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(width), ViewGroup.LayoutParams.WRAP_CONTENT);
        size.rightMargin = dp(22);
        card.setLayoutParams(size);

        final String key = row + "/" + app.pkg;
        if (key.equals(focusedKey)) restore = card;
        card.setOnFocusChangeListener((view, focused) -> {
            tile.setBackground(box(focused, color));
            label.setTextColor(focused ? Color.WHITE : Color.rgb(150, 155, 165));
            float scale = focused ? 1.1f : 1f;
            tile.animate().scaleX(scale).scaleY(scale).setDuration(100);
            if (focused) focusedKey = key;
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
        Set<String> favorites = favorites();
        boolean added = favorites.add(app.pkg);
        if (!added) favorites.remove(app.pkg);
        prefs.edit().putStringSet("favorites", favorites).apply();
        Toast.makeText(this, added ? "Añadido a favoritos" : "Quitado de favoritos", Toast.LENGTH_SHORT).show();
        // Redibujar después de que termine el evento de la tecla.
        rows.post(this::draw);
        return true;
    }

    private GradientDrawable box(boolean focused, int color) {
        GradientDrawable box = new GradientDrawable();
        box.setColor(color);
        box.setCornerRadius(dp(8));
        if (focused) box.setStroke(dp(3), Color.WHITE);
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
