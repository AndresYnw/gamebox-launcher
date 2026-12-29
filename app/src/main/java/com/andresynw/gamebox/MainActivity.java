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
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Pantalla de inicio para TV: filas de tarjetas grandes, solo con control remoto. */
public class MainActivity extends Activity {
    private static final int DARK = Color.rgb(10, 14, 20);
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
    private TextView title, kind;
    private ImageView heroArt;
    private LinearLayout hero;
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

        hero = new LinearLayout(this);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setPadding(dp(48), dp(12), dp(48), dp(12));
        LinearLayout words = column();
        kind = text("", 15, ACCENT);
        words.addView(kind);
        title = text("", 52, Color.WHITE);
        title.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        title.setSingleLine(true);
        words.addView(title);
        words.addView(text("OK: abrir  ·  Mantén OK o pulsa Menú: favorito", 15, Color.rgb(195, 204, 214)));
        hero.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        heroArt = new ImageView(this);
        heroArt.setScaleType(ImageView.ScaleType.FIT_CENTER);
        hero.addView(heroArt, new LinearLayout.LayoutParams(dp(360), dp(180)));
        root.addView(hero, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220)));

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

        hero.setVisibility(showAll ? View.GONE : View.VISIBLE);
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
        pill.setOnFocusChangeListener((view, focused) -> view.setBackground(focused ? box(true, DARK) : null));
        return pill;
    }

    /** Color de cada app para la tarjeta y el área destacada. */
    private static int tint(String pkg) {
        if (pkg.startsWith("com.netflix")) return Color.rgb(120, 22, 30);
        if (pkg.contains("youtube")) return Color.rgb(150, 34, 34);
        if (pkg.equals("com.android.vending")) return Color.rgb(24, 100, 96);
        if (pkg.contains("chrome")) return Color.rgb(40, 76, 140);
        return Color.rgb(44, 58, 78);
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

    private View card(String row, final App app) {
        final LinearLayout card = column();
        card.setGravity(Gravity.CENTER);
        card.setFocusable(true);
        card.setClickable(true);
        final boolean big = !row.equals("Todas las apps");
        final int color = tint(app.pkg);
        card.setBackground(box(false, color));
        card.setPadding(dp(8), dp(8), dp(8), dp(8));

        if (app.art != null) {
            ImageView image = new ImageView(this);
            image.setImageDrawable(app.art);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            card.addView(image, new LinearLayout.LayoutParams(dp(app.banner ? (big ? 250 : 176) : (big ? 84 : 56)), 0, 1));
        }
        TextView label = text(app.label, app.art == null ? 22 : 14, Color.WHITE);
        label.setSingleLine(true);
        label.setGravity(Gravity.CENTER);
        card.addView(label);

        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(big ? 280 : 196), dp(big ? 158 : 112));
        size.rightMargin = dp(20);
        card.setLayoutParams(size);

        final String key = row + "/" + app.pkg;
        if (key.equals(focusedKey)) restore = card;
        card.setOnFocusChangeListener((view, focused) -> {
            view.setBackground(box(focused, color));
            float scale = focused ? 1.08f : 1f;
            view.animate().scaleX(scale).scaleY(scale).setDuration(120);
            if (focused) {
                focusedKey = key;
                showHero(app, color);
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
        Set<String> favorites = favorites();
        boolean added = favorites.add(app.pkg);
        if (!added) favorites.remove(app.pkg);
        prefs.edit().putStringSet("favorites", favorites).apply();
        Toast.makeText(this, added ? "Añadido a favoritos" : "Quitado de favoritos", Toast.LENGTH_SHORT).show();
        // Redibujar después de que termine el evento de la tecla.
        rows.post(this::draw);
        return true;
    }

    private void showHero(App app, int color) {
        title.setText(app.label);
        kind.setText(Arrays.asList(STREAMING).contains(app.pkg) ? "STREAMING" : "APLICACIÓN");
        heroArt.setImageDrawable(app.art);
        hero.setBackground(new GradientDrawable(GradientDrawable.Orientation.RIGHT_LEFT, new int[] {color, DARK}));
    }

    /** Tarjeta con degradado; la seleccionada lleva un borde translúcido. */
    private GradientDrawable box(boolean focused, int color) {
        GradientDrawable box = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[] {color, Color.rgb(20, 26, 35)});
        box.setCornerRadius(dp(10));
        if (focused) box.setStroke(dp(4), Color.argb(230, 143, 227, 192));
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
