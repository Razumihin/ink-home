package dev.inkhome;

import android.Manifest;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * The home screen. Top to bottom: the date, three big tiles, three small ones,
 * the installed apps, how far through the year we are, and a black status line
 * with the owner's name on it.
 *
 * Everything is black on white with no animation, so the panel never has to
 * do a full flash just to show the home screen.
 */
public class HomeActivity extends Activity {

    static final int INK = Color.BLACK;
    static final int GRAPHITE = 0xFF4A4A4A;

    private static final int COLUMNS = 3;
    private static final long TAB_REPEAT_MS = 1400;
    private static final int ASK_STORAGE_FOR_PLANNER = 1;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private Fonts fonts;
    private Prefs prefs;

    private GridLayout appGrid;
    private ScrollView scroll;
    private OwnerLine owner;
    private TextView batteryText, uptimeText, yearText, dayText;
    private ImageView wifiIcon;
    private View yearBar;
    private Glyph batteryGlyph;

    private final BroadcastReceiver ticker = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) showBattery(intent);
            showWifi();
            showClockBits();
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Window w = getWindow();
        w.setStatusBarColor(Color.WHITE);
        w.setNavigationBarColor(INK);
        w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);

        fonts = Fonts.get(this);
        prefs = new Prefs(this);
        setContentView(buildUi());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadApps();
        showOwner();
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(Intent.ACTION_TIME_TICK);
        showBattery(registerReceiver(ticker, filter));
        showWifi();
        showClockBits();
    }

    @Override
    protected void onPause() {
        super.onPause();
        unregisterReceiver(ticker);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Home pressed while already here
        if (scroll != null) scroll.scrollTo(0, 0);
    }

    @Override
    public void onBackPressed() {
        // nowhere to go back to
    }

    // ---- layout

    private View buildUi() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(58), dp(56), dp(58), 0);

        page.addView(header());
        page.addView(rule(), ruleParams(dp(3), dp(26), 0));

        page.addView(row(
                primary(Glyph.Kind.NOTEBOOK, "Notes", "notebooks, planner",
                        () -> open(stockTab("OPEN_NOTE"))),
                primary(Glyph.Kind.BOOKS, "Library", "books and PDFs",
                        () -> open(new Intent("com.onyx.action.LIBRARY"))),
                primary(Glyph.Kind.PEN, "Quick note", "one notebook, pen ready",
                        this::openQuickNote)),
                widthMatch(dp(228)));
        page.addView(rule(), ruleParams(dp(1), 0, 0));

        page.addView(row(
                secondary(Glyph.Kind.FOLDER, "Files", new Intent("com.onyx.action.STORAGE")),
                secondary(Glyph.Kind.SLIDERS, "Settings", new Intent("com.onyx.action.SETTING")),
                secondary(Glyph.Kind.GRID, "Boox home",
                        new Intent(HomeRouter.ACTION_MAIN_SCREEN).setComponent(HomeRouter.STOCK_MAIN))),
                widthMatch(dp(84)));
        page.addView(rule(), ruleParams(dp(3), 0, dp(18)));

        appGrid = new GridLayout(this);
        appGrid.setColumnCount(COLUMNS);
        scroll = new ScrollView(this);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(appGrid);
        page.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        page.addView(yearRow(), widthMatch(dp(64)));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        root.addView(page, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(statusLine(), widthMatch(dp(62)));
        return root;
    }

    private View header() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.BOTTOM);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        TextClock weekday = clock("EEEE", "EEEE", 62, fonts.display, INK);
        weekday.setOnClickListener(v -> openPlanner());
        left.addView(weekday);
        left.addView(clock("d MMMM yyyy", "d MMMM yyyy", 25, fonts.serif, GRAPHITE));
        box.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        box.addView(clock("h:mm a", "HH:mm", 34, fonts.serif, INK));
        return box;
    }

    private View primary(Glyph.Kind kind, String title, String sub, final Runnable action) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_VERTICAL);
        cell.addView(icon(new Glyph(kind, 1.35f, INK)), sized(dp(58), dp(58), 0, 0));

        TextView t = text(title, 29, fonts.display, INK);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tp.topMargin = dp(18);
        tp.bottomMargin = dp(5);
        cell.addView(t, tp);
        cell.addView(text(sub, 15, fonts.mono, GRAPHITE));

        cell.setOnClickListener(v -> action.run());
        return cell;
    }

    private View secondary(Glyph.Kind kind, String title, final Intent intent) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.HORIZONTAL);
        cell.setGravity(Gravity.CENTER_VERTICAL);
        cell.addView(icon(new Glyph(kind, 1.7f, INK)), sized(dp(30), dp(30), 0, dp(16)));
        cell.addView(text(title, 20, fonts.monoMedium, INK));
        cell.setOnClickListener(v -> open(intent));
        return cell;
    }

    private LinearLayout row(View... cells) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        for (View cell : cells) {
            r.addView(cell, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        }
        return r;
    }

    private View yearRow() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);

        yearText = text("", 16, fonts.monoBold, INK);
        box.addView(yearText);

        yearBar = new View(this);
        yearBar.setBackground(new YearBar(INK, GRAPHITE, dp(9), dp(1.25f), dp(3)));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, dp(20), 1f);
        bp.leftMargin = dp(20);
        bp.rightMargin = dp(20);
        box.addView(yearBar, bp);

        dayText = text("", 16, fonts.mono, GRAPHITE);
        box.addView(dayText);
        return box;
    }

    /** Owner on the left, device state on the right. Hold it to personalize. */
    private View statusLine() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(INK);
        bar.setPadding(dp(58), 0, dp(58), 0);

        owner = new OwnerLine(this);
        owner.setOnMarkClick(v -> openMarkApp(), v -> {
            startActivity(new Intent(this, PersonalizeActivity.class));
            return true;
        });
        bar.addView(owner, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        uptimeText = text("", 17, fonts.mono, Color.WHITE);
        bar.addView(uptimeText);
        wifiIcon = icon(new Glyph(Glyph.Kind.WIFI, 2f, Color.WHITE));
        bar.addView(wifiIcon, sized(dp(22), dp(22), dp(24), 0));
        batteryGlyph = new Glyph(Glyph.Kind.BATTERY, 1.8f, Color.WHITE);
        bar.addView(icon(batteryGlyph), sized(dp(27), dp(27), dp(22), dp(9)));
        batteryText = text("", 17, fonts.mono, Color.WHITE);
        bar.addView(batteryText);

        bar.setOnLongClickListener(v -> {
            startActivity(new Intent(this, PersonalizeActivity.class));
            return true;
        });
        return bar;
    }

    private void showOwner() {
        owner.show(prefs.name(), prefs.title(), prefs.mark(), "hold here to add your name");
    }

    // ---- apps

    private static final class App {
        final String label;
        final ComponentName component;
        final boolean frozen;

        App(String label, ComponentName component, boolean frozen) {
            this.label = label;
            this.component = component;
            this.frozen = frozen;
        }
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<App> apps = new ArrayList<>();
        // Boox "freezes" apps by disabling them, and a plain query leaves
        // disabled apps out, so ask for those too.
        for (ResolveInfo ri : pm.queryIntentActivities(query, PackageManager.MATCH_DISABLED_COMPONENTS)) {
            String pkg = ri.activityInfo.packageName;
            // skip ourselves and the stock launcher, which has its own tile
            if (pkg.equals(getPackageName()) || pkg.equals(HomeRouter.STOCK_MAIN.getPackageName())) continue;
            ComponentName component = new ComponentName(pkg, ri.activityInfo.name);
            ApplicationInfo ai = ri.activityInfo.applicationInfo;
            // Frozen means the whole app is disabled. A disabled system app was
            // switched off on purpose, so it stays out.
            boolean frozen = !ai.enabled;
            if (frozen && (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue;
            // Apps also hide launcher entries of their own (setup screens, debug
            // tools) by disabling just that activity. Those stay hidden.
            if (!frozen && !activityEnabled(pm, component, ri.activityInfo.enabled)) continue;
            apps.add(new App(String.valueOf(ri.loadLabel(pm)).trim(), component, frozen));
        }
        apps.sort((a, b) -> a.label.compareToIgnoreCase(b.label));

        appGrid.removeAllViews();
        for (final App app : apps) {
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.HORIZONTAL);
            cell.setGravity(Gravity.CENTER_VERTICAL);
            cell.setPadding(0, 0, dp(10), 0);

            String initial = app.label.isEmpty() ? "?" : app.label.substring(0, 1).toUpperCase();
            cell.addView(icon(new Monogram(initial, fonts.monoBold, dp(1.25f))),
                    sized(dp(32), dp(32), 0, dp(14)));
            TextView name = text(app.frozen ? app.label + " · frozen" : app.label, 18, fonts.mono,
                    app.frozen ? GRAPHITE : INK);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            cell.addView(name);

            cell.setOnClickListener(v -> {
                if (app.frozen) {
                    // Only Boox can unfreeze it, and Boox's App info page has no
                    // Enable button. Its App Freeze list does.
                    Toast.makeText(this, app.label + " is frozen. Unfreeze it under App Freeze.",
                            Toast.LENGTH_LONG).show();
                    open(stockTab("OPEN_APPLICATION_MANAGEMENT"));
                    return;
                }
                open(new Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_LAUNCHER)
                        .setComponent(app.component)
                        .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
            });
            cell.setOnLongClickListener(v -> {
                openAppSettings(app.component.getPackageName());
                return true;
            });

            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
            lp.width = 0;
            lp.height = dp(62);
            appGrid.addView(cell, lp);
        }
    }

    private static boolean activityEnabled(PackageManager pm, ComponentName c, boolean byManifest) {
        try {
            switch (pm.getComponentEnabledSetting(c)) {
                case PackageManager.COMPONENT_ENABLED_STATE_ENABLED: return true;
                case PackageManager.COMPONENT_ENABLED_STATE_DEFAULT: return byManifest;
                default: return false;
            }
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    // ---- status

    private void showBattery(Intent sticky) {
        if (sticky == null) return;
        int level = sticky.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = sticky.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        if (level < 0 || scale <= 0) return;
        batteryGlyph.setLevel(level / (float) scale);
        batteryText.setText(Math.round(100f * level / scale) + "%");
    }

    private void showWifi() {
        boolean on = false;
        try {
            ConnectivityManager cm = getSystemService(ConnectivityManager.class);
            NetworkCapabilities caps = cm.getNetworkCapabilities(cm.getActiveNetwork());
            on = caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        } catch (Exception ignored) {
            // can't tell, so don't claim a connection
        }
        wifiIcon.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    private void showClockBits() {
        long minutes = SystemClock.elapsedRealtime() / 60000;
        long d = minutes / 1440, h = minutes / 60 % 24, m = minutes % 60;
        uptimeText.setText(d > 0 ? "up " + d + "d " + h + "h" : h > 0 ? "up " + h + "h " + m + "m" : "up " + m + "m");

        Calendar now = Calendar.getInstance();
        yearText.setText(String.valueOf(now.get(Calendar.YEAR)));
        dayText.setText("day " + now.get(Calendar.DAY_OF_YEAR) + " of "
                + now.getActualMaximum(Calendar.DAY_OF_YEAR));
        yearBar.invalidate();
    }

    // ---- opening things

    private void openAppSettings(String pkg) {
        open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", pkg, null)));
    }

    /** The mark on the status line opens an app of its own, Termux unless changed. */
    private void openMarkApp() {
        Intent launch = getPackageManager().getLaunchIntentForPackage(prefs.markApp());
        if (launch == null) {
            Toast.makeText(this, prefs.markApp() + " isn't installed or is frozen",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        open(launch);
    }

    /**
     * Opens this year's planner notebook in Boox Notes: the notebook whose
     * PDF is called planner.<year>.pdf. Notes keeps each notebook's PDF in
     * .ksync/document/<notebook id>/resource/content/, so the folder name is
     * the id Notes needs. Reading that folder needs the storage permission.
     */
    private void openPlanner() {
        if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE},
                    ASK_STORAGE_FOR_PLANNER);
            return;
        }
        String name = "planner." + Calendar.getInstance().get(Calendar.YEAR);
        String id = findNotebook(name + ".pdf");
        if (id == null) {
            Toast.makeText(this, "No notebook called " + name + " yet", Toast.LENGTH_SHORT).show();
            open(stockTab("OPEN_NOTE"));
            return;
        }
        if (!openNotebook(id, name)) open(stockTab("OPEN_NOTE"));
    }

    /**
     * Quick note goes to one notebook of the owner's, set in Prefs, instead of
     * a new notebook each time. Without one, or if it has been deleted, it
     * falls back to a fresh blank note.
     */
    private void openQuickNote() {
        String id = prefs.quickNoteId();
        boolean gone = checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED
                && !new File(Environment.getExternalStorageDirectory(), ".ksync/document/" + id).isDirectory();
        if (id.isEmpty() || gone || !openNotebook(id, prefs.quickNoteTitle())) openBlankNote();
    }

    /** Opens a Boox Notes notebook by id. False if Notes wouldn't take it. */
    private boolean openNotebook(String id, String title) {
        try {
            // Without a title Notes heads the page "Create notebook".
            JSONObject note = new JSONObject()
                    .put("documentId", id)
                    .put("title", title)
                    .put("activeScene", 3);
            startActivity(new Intent()
                    .setComponent(new ComponentName("com.onyx.android.note",
                            "com.onyx.android.note.note.ui.ScribbleActivity"))
                    .putExtra("OPEN_NOTE_BEAN", note.toString())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static String findNotebook(String pdfName) {
        File[] docs = new File(Environment.getExternalStorageDirectory(), ".ksync/document").listFiles();
        if (docs == null) return null;
        for (File doc : docs) {
            if (new File(doc, "resource/content/" + pdfName).isFile()) return doc.getName();
        }
        return null;
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (code != ASK_STORAGE_FOR_PLANNER) return;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            openPlanner();
        } else {
            Toast.makeText(this, "Ink Home needs storage access to find the planner",
                    Toast.LENGTH_LONG).show();
        }
    }

    /**
     * Boox's own quick-note action reuses whatever template you picked last.
     * To get a blank page we start the note editor ourselves, with the same
     * extras the stock quick-note screen sends but an empty background
     * (type 0, or 100 for the landscape one).
     */
    private void openBlankNote() {
        try {
            DisplayMetrics screen = new DisplayMetrics();
            getWindowManager().getDefaultDisplay().getRealMetrics(screen);
            int blank = screen.widthPixels > screen.heightPixels ? 100 : 0;
            String title = "Quick note "
                    + new SimpleDateFormat("d MMM HH.mm", Locale.getDefault()).format(new Date());
            JSONObject note = new JSONObject()
                    .put("title", title)
                    .put("activeScene", 0)
                    .put("pageRect", new JSONObject().put("left", 0).put("top", 0)
                            .put("right", screen.widthPixels).put("bottom", screen.heightPixels))
                    .put("bkGroundRes", new JSONObject().put("type", blank)
                            .put("resId", String.valueOf(blank)).put("value", String.valueOf(blank))
                            .put("visible", true));
            startActivity(new Intent()
                    .setComponent(new ComponentName("com.onyx.android.note",
                            "com.onyx.android.note.note.ui.ScribbleActivity"))
                    .putExtra("OPEN_NOTE_BEAN", note.toString())
                    .putExtra("CREATE_NOTE_INTENT_ID", UUID.randomUUID().toString().replace("-", ""))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            // editor changed under us; the stock action still works
            open(new Intent("com.onyx.intent.action.QUICK_NOTE"));
        }
    }

    /**
     * Opens the stock screen on one of its tabs. Only Notes needs this; the
     * other tiles have screens of their own.
     *
     * The JSON has to carry every field the stock launcher sends itself. A
     * shorter one crashed it (NPE in onNewIntent) when I tried OPEN_STORAGE.
     */
    private static Intent stockTab(String action) {
        return new Intent(HomeRouter.ACTION_MAIN_SCREEN)
                .setComponent(HomeRouter.STOCK_MAIN)
                .putExtra("json", "{\"action\":\"" + action + "\",\"extras\":{},"
                        + "\"intentFlag\":-1,\"returnAction\":\"NOTHING\",\"tabType\":-1}");
    }

    private void open(final Intent intent) {
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            Toast.makeText(this, "Can't open that here", Toast.LENGTH_SHORT).show();
            return;
        }
        if (intent.hasExtra("json")) {
            // A tab request that arrives while the stock screen is still coming
            // to the front often gets ignored. Asking again once it has settled
            // helps, though it still misses now and then.
            handler.postDelayed(() -> {
                try {
                    startActivity(intent);
                } catch (Exception ignored) {
                    // first start went through, that's enough
                }
            }, TAB_REPEAT_MS);
        }
    }

    // ---- small view helpers

    private TextView text(String s, float sp, Typeface face, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        return t;
    }

    private TextClock clock(String fmt12, String fmt24, float sp, Typeface face, int color) {
        TextClock c = new TextClock(this);
        c.setFormat12Hour(fmt12);
        c.setFormat24Hour(fmt24);
        c.setTextSize(sp);
        c.setTextColor(color);
        c.setTypeface(face);
        c.setIncludeFontPadding(false);
        return c;
    }

    private ImageView icon(Drawable d) {
        ImageView v = new ImageView(this);
        v.setImageDrawable(d);
        v.setScaleType(ImageView.ScaleType.FIT_XY);
        return v;
    }

    private View rule() {
        View v = new View(this);
        v.setBackgroundColor(INK);
        return v;
    }

    private LinearLayout.LayoutParams ruleParams(int height, int top, int bottom) {
        LinearLayout.LayoutParams lp = widthMatch(height);
        lp.topMargin = top;
        lp.bottomMargin = bottom;
        return lp;
    }

    private LinearLayout.LayoutParams widthMatch(int height) {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, height);
    }

    private LinearLayout.LayoutParams sized(int w, int h, int left, int right) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
        lp.leftMargin = left;
        lp.rightMargin = right;
        return lp;
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
