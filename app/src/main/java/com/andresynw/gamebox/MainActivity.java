package com.andresynw.gamebox;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Spirited Home: tres apps sobre el fondo, sección Aplicaciones y personalización. */
public class MainActivity extends Activity {
    private static final String WALL = "https://w.wallhaven.cc/full/85/wallhaven-852xq2.png";
    private static final int WARM = Color.rgb(255, 184, 100);

    private static final class App {
        String pkg, label;
        Intent launch;
        Drawable art;
    }

    private final List<App> apps = new ArrayList<>();
    private SharedPreferences prefs;
    private ImageView wall;
    private ObjectAnimator motion;
    private LinearLayout body;
    private boolean grid, downloading;
    private int pickSlot = -1, lastSlot;
    private int screenW;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("home", MODE_PRIVATE);
        screenW = getResources().getDisplayMetrics().widthPixels;

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(12, 15, 24));
        wall = new ImageView(this);
        wall.setScaleType(ImageView.ScaleType.CENTER_CROP);
        // Recorta las franjas negras de la imagen original.
        wall.setScaleX(1.06f);
        wall.setScaleY(1.06f);
        root.addView(wall);

        View shade = new View(this);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {Color.argb(170, 0, 0, 0), 0, 0, 0, Color.argb(150, 0, 0, 0)}));
        root.addView(shade);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(screenW / 24, screenW / 48, screenW / 24, screenW / 48);
        page.setClipChildren(false);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(tab("Inicio", v -> show(false)));
        top.addView(tab("Aplicaciones", v -> show(true)));
        top.addView(tab("Personalizar", v -> settings()));
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        TextClock clock = new TextClock(this);
        clock.setTextColor(Color.WHITE);
        clock.setTextSize(24);
        clock.setShadowLayer(8, 0, 2, Color.BLACK);
        top.addView(clock);
        page.addView(top);

        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setClipChildren(false);
        page.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(page);
        setContentView(root);
        loadWall();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadApps();
        draw();
        animateWall();
    }

    /** Se detiene al salir para no gastar recursos dentro de otras apps. */
    @Override
    protected void onPause() {
        super.onPause();
        if (motion != null) motion.cancel();
    }

    /** Acercamiento y paneo muy lento: parece vivo y lo hace la GPU. */
    private void animateWall() {
        if (motion != null) motion.cancel();
        wall.setScaleX(1.06f);
        wall.setScaleY(1.06f);
        wall.setTranslationX(0);
        if (!prefs.getBoolean("anim", true)) return;
        motion = ObjectAnimator.ofPropertyValuesHolder(wall,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1.06f, 1.16f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1.06f, 1.16f),
                PropertyValuesHolder.ofFloat(View.TRANSLATION_X, 0, screenW / 40f));
        motion.setDuration(25000);
        motion.setRepeatCount(ValueAnimator.INFINITE);
        motion.setRepeatMode(ValueAnimator.REVERSE);
        motion.start();
    }

    @Override
    public void onBackPressed() {
        if (grid) show(false);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        show(false);
    }

    private void show(boolean all) {
        grid = all;
        pickSlot = -1;
        draw();
    }

    /** El fondo se descarga una sola vez y queda guardado en el equipo. */
    private void loadWall() {
        wall.setImageDrawable(null);
        if (!prefs.getBoolean("wall", true)) return;
        final File file = new File(getFilesDir(), "fondo-852xq2.jpg");
        if (file.exists()) {
            wall.setImageBitmap(BitmapFactory.decodeFile(file.getPath()));
            return;
        }
        if (downloading) return;
        downloading = true;
        new Thread(() -> {
            File raw = new File(getCacheDir(), "fondo.tmp");
            try {
                HttpURLConnection link = (HttpURLConnection) new URL(WALL).openConnection();
                link.setRequestProperty("User-Agent", "Mozilla/5.0");
                link.setConnectTimeout(15000);
                link.setReadTimeout(30000);
                try (InputStream in = link.getInputStream(); FileOutputStream out = new FileOutputStream(raw)) {
                    byte[] buffer = new byte[16384];
                    for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
                }
                BitmapFactory.Options small = new BitmapFactory.Options();
                small.inSampleSize = 2;
                Bitmap image = BitmapFactory.decodeFile(raw.getPath(), small);
                try (FileOutputStream out = new FileOutputStream(file)) {
                    image.compress(Bitmap.CompressFormat.JPEG, 92, out);
                }
                runOnUiThread(() -> wall.setImageBitmap(image));
            } catch (Exception error) {
                file.delete();
                runOnUiThread(() -> toast("No se pudo descargar el fondo"));
            } finally {
                raw.delete();
                downloading = false;
            }
        }).start();
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        apps.clear();
        List<String> seen = new ArrayList<>();
        for (String category : new String[] {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            Intent query = new Intent(Intent.ACTION_MAIN).addCategory(category);
            for (ResolveInfo info : pm.queryIntentActivities(query, 0)) {
                String pkg = info.activityInfo.packageName;
                if (seen.contains(pkg) || pkg.equals(getPackageName()) || pkg.endsWith(".settings")
                        || pkg.equals("com.nj.boxui") || pkg.equals("com.vrt.test")) continue;
                seen.add(pkg);
                App app = new App();
                app.pkg = pkg;
                app.label = String.valueOf(info.loadLabel(pm));
                app.launch = new Intent(query).setClassName(pkg, info.activityInfo.name)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                // Icono en vez de carátula: no trae rectángulo de fondo.
                app.art = info.loadIcon(pm);
                apps.add(app);
            }
        }
        Collections.sort(apps, (a, b) -> a.label.compareToIgnoreCase(b.label));
    }

    private static final int MAX = 8;

    /** Favoritas instaladas, en orden. */
    private List<String> favorites() {
        String saved = prefs.getString("favs", prefs.getString("slot0", "") + ","
                + prefs.getString("slot1", "") + "," + prefs.getString("slot2", ""));
        List<String> list = new ArrayList<>();
        for (String pkg : saved.split(",")) if (find(pkg) != null && !list.contains(pkg)) list.add(pkg);
        return list;
    }

    private void save(List<String> list) {
        prefs.edit().putString("favs", android.text.TextUtils.join(",", list)).apply();
    }

    private App find(String pkg) {
        for (App app : apps) if (app.pkg.equals(pkg)) return app;
        return null;
    }

    private void draw() {
        body.removeAllViews();
        float size = prefs.getFloat("size", 1f);
        if (!grid) {
            body.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER);
            row.setClipChildren(false);
            List<String> favs = favorites();
            int total = Math.min(favs.size() + 1, MAX);
            for (int i = 0; i < total; i++) {
                final int n = i;
                App app = i < favs.size() ? find(favs.get(i)) : null;
                View card = card(app, (int) (screenW * 0.08f * size), (int) (screenW * 0.075f * size));
                card.setOnClickListener(v -> {
                    lastSlot = n;
                    if (app == null) pick(MAX); else open(app);
                });
                if (app != null) card.setOnLongClickListener(v -> slotMenu(n));
                row.addView(card);
            }
            body.addView(row);
            row.getChildAt(Math.min(lastSlot, total - 1)).requestFocus();
            return;
        }
        body.setGravity(Gravity.TOP);
        TextView hint = text(pickSlot >= 0 ? "Elige una app para Inicio"
                : "OK: abrir  ·  Mantén OK: añadir a Inicio", 16);
        hint.setPadding(0, screenW / 60, 0, screenW / 80);
        body.addView(hint);
        ScrollView scroll = new ScrollView(this);
        GridLayout table = new GridLayout(this);
        table.setColumnCount(5);
        table.setPadding(screenW / 80, screenW / 80, screenW / 80, screenW / 20);
        for (App app : apps) {
            View card = card(app, (int) (screenW * 0.13f * size), (int) (screenW * 0.085f * size));
            card.setOnClickListener(v -> {
                if (pickSlot < 0) open(app); else assign(pickSlot, app);
            });
            card.setOnLongClickListener(v -> {
                assign(MAX, app);
                return true;
            });
            table.addView(card);
        }
        scroll.addView(table);
        body.addView(scroll);
        if (table.getChildCount() > 0) table.getChildAt(0).requestFocus();
    }

    /** Tarjeta de cristal; la seleccionada crece y se ilumina en tono cálido. */
    private View card(App app, int width, int height) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setFocusable(true);
        card.setClickable(true);
        card.setBackground(glass(false));
        card.setPadding(4, 4, 4, 4);
        if (app != null) {
            ImageView image = new ImageView(this);
            image.setImageDrawable(app.art);
            card.addView(image, new LinearLayout.LayoutParams(height * 6 / 10, height * 6 / 10));
        }
        TextView label = text(app == null ? "+" : app.label, app == null ? 26 : 11);
        label.setSingleLine(true);
        label.setGravity(Gravity.CENTER);
        card.addView(label);
        GridLayout.LayoutParams place = new GridLayout.LayoutParams();
        place.width = width;
        place.height = height;
        place.setMargins(screenW / 100, screenW / 100, screenW / 100, screenW / 100);
        if (grid) {
            card.setLayoutParams(place);
        } else {
            LinearLayout.LayoutParams side = new LinearLayout.LayoutParams(width, height);
            side.setMargins(screenW / 200, 0, screenW / 200, 0);
            card.setLayoutParams(side);
        }
        // En Inicio el nombre solo aparece en la app seleccionada.
        if (!grid && app != null) label.setVisibility(View.INVISIBLE);
        card.setOnFocusChangeListener((v, focused) -> {
            if (!grid && app != null) label.setVisibility(focused ? View.VISIBLE : View.INVISIBLE);
            v.setBackground(glass(focused));
            float scale = focused ? 1.08f : 1f;
            v.animate().scaleX(scale).scaleY(scale).setDuration(prefs.getBoolean("anim", true) ? 140 : 0);
        });
        // El botón Menú hace lo mismo que mantener OK.
        card.setOnKeyListener((v, code, event) -> code == KeyEvent.KEYCODE_MENU
                && event.getAction() == KeyEvent.ACTION_UP && v.performLongClick());
        return card;
    }

    private GradientDrawable glass(boolean focused) {
        GradientDrawable box = new GradientDrawable();
        box.setColor(focused ? Color.argb(70, 255, 255, 255) : Color.TRANSPARENT);
        box.setCornerRadius(screenW / 100);
        box.setStroke(focused ? screenW / 400 : 1, focused ? WARM : Color.TRANSPARENT);
        return box;
    }

    private void pick(int n) {
        grid = true;
        pickSlot = n;
        draw();
    }

    /** n es la posición a reemplazar, o MAX para añadir al final. */
    private void assign(int n, App app) {
        List<String> list = favorites();
        if (list.contains(app.pkg)) toast("Ya está en Inicio");
        else if (n < list.size()) list.set(n, app.pkg);
        else if (list.size() < MAX) list.add(app.pkg);
        else toast("Máximo " + MAX + " apps");
        save(list);
        lastSlot = Math.max(list.indexOf(app.pkg), 0);
        show(false);
    }

    private boolean slotMenu(int n) {
        String[] options = {"Cambiar app", "Mover a la izquierda", "Mover a la derecha", "Quitar de Inicio"};
        new AlertDialog.Builder(this).setTitle("Favorita " + (n + 1)).setItems(options, (d, which) -> {
            List<String> list = favorites();
            if (which == 0) {
                pick(n);
                return;
            }
            if (which == 3) {
                list.remove(n);
            } else {
                int other = (n + (which == 1 ? list.size() - 1 : 1)) % list.size();
                Collections.swap(list, n, other);
                lastSlot = other;
            }
            save(list);
            draw();
        }).show();
        return true;
    }

    private void settings() {
        String[] options = {"Tamaño de las tarjetas", "Animaciones: sí / no", "Fondo: sí / no", "Ajustes del sistema"};
        new AlertDialog.Builder(this).setTitle("Personalizar").setItems(options, (d, which) -> {
            if (which == 0) {
                float next = prefs.getFloat("size", 1f) >= 1.15f ? 0.85f : prefs.getFloat("size", 1f) + 0.15f;
                prefs.edit().putFloat("size", next).apply();
                draw();
            } else if (which == 1) {
                prefs.edit().putBoolean("anim", !prefs.getBoolean("anim", true)).apply();
                animateWall();
            } else if (which == 2) {
                prefs.edit().putBoolean("wall", !prefs.getBoolean("wall", true)).apply();
                loadWall();
            } else {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            }
        }).show();
    }

    private void open(App app) {
        try {
            startActivity(app.launch);
        } catch (RuntimeException error) {
            toast("No se pudo abrir " + app.label);
        }
    }

    private TextView tab(String name, View.OnClickListener action) {
        TextView tab = text(name, 18);
        tab.setPadding(screenW / 70, screenW / 160, screenW / 70, screenW / 160);
        tab.setFocusable(true);
        tab.setClickable(true);
        tab.setOnClickListener(action);
        tab.setOnFocusChangeListener((v, focused) -> v.setBackground(focused ? glass(true) : null));
        return tab;
    }

    private TextView text(String value, int size) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(Color.WHITE);
        view.setShadowLayer(8, 0, 2, Color.BLACK);
        return view;
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
