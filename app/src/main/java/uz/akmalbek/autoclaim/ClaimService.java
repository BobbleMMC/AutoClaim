package uz.akmalbek.autoclaim;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Rect;
import android.hardware.HardwareBuffer;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Opens each selected game, replays taps/swipes, then claims rewards, achievements & mail. */
public class ClaimService extends AccessibilityService {
    static ClaimService instance;
    static Runnable onStateChanged;

    static boolean isRunning() {
        return instance != null && instance.panel != null;
    }

    private static final long STEP_MS = 2500;
    private static final long SMART_POLL_MS = 3000;
    private static final long MAX_SESSION_MS = 15 * 60 * 1000L;
    private static final int MAX_TAPS_PER_GAME = 25;
    private static final int MAX_TAPS_PER_SPOT = 2;
    private static final int MAX_ACHIEVEMENT_OPENS = 2;
    private static final int MAX_MAIL_OPENS = 1;
    private static final int MAX_DISMISS_TAPS = 3;
    private static final int MAX_RED_DOT_TAPS = 2;
    private static final int MAX_EXTERNAL_BACKS = 3;

    private static final Set<String> ESCAPE_PACKAGES = new HashSet<>(Arrays.asList(
            "com.android.vending",
            "com.android.chrome",
            "org.mozilla.firefox",
            "com.sec.android.app.sbrowser",
            "com.opera.browser",
            "com.microsoft.emmx"
    ));

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private TextRecognizer recognizer;
    private View panel;
    private WindowManager.LayoutParams panelParams;
    private TextView statusText;
    private View catcher;
    private MarkerOverlayView markerOverlay;
    private DryRunView dryRunOverlay;
    private BroadcastReceiver screenOffReceiver;

    // Run state. "run" changes on every start/stop so that late callbacks are ignored.
    private int run;
    private boolean dryRun;
    private long sessionDeadline;
    private List<String> queue = new ArrayList<>();
    private int index;
    private int taps;
    private int totalTaps;
    private int achievementOpens;
    private int mailOpens;
    private int dismissTaps;
    private int redDotTaps;
    private int externalBacks;
    private long scanUntil;
    private String lastWindowPkg = "";
    private final List<Point> tapped = new ArrayList<>();
    private final List<Point> openedSpecialSpots = new ArrayList<>();
    private Prefs prefs;
    private Matcher matcher;

    @Override
    protected void onServiceConnected() {
        instance = this;
        prefs = new Prefs(this);
        recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        if (onStateChanged != null) onStateChanged.run();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        CharSequence pkg = event.getPackageName();
        if (pkg == null) return;
        String name = pkg.toString();
        if (!name.equals(getPackageName()) && !"com.android.systemui".equals(name)) {
            lastWindowPkg = name;
        }
    }

    @Override
    public void onInterrupt() {
        stop();
    }

    @Override
    public void onDestroy() {
        stop();
        if (recognizer != null) recognizer.close();
        instance = null;
        if (onStateChanged != null) onStateChanged.run();
        super.onDestroy();
    }

    // ---------------------------------------------------------------- running

    void start(List<String> games) {
        start(games, false);
    }

    void start(List<String> games, boolean dryRunMode) {
        stop();
        dryRun = dryRunMode;
        queue = new ArrayList<>(games);
        if (!dryRun && prefs.shuffleQueue() && queue.size() > 1) {
            Collections.shuffle(queue, random);
            prefs.log("Navbat tasodifiy aralashtirildi");
        }
        index = 0;
        totalTaps = 0;
        sessionDeadline = System.currentTimeMillis() + MAX_SESSION_MS;

        String blockedCsv = prefs.strictPurchaseShield()
                ? Prefs.DEFAULT_BLOCKED + "," + prefs.blocked()
                : prefs.blocked();
        String achCsv = prefs.claimAchievements() ? prefs.achievementKeywords() : "";
        String mailCsv = prefs.claimMail() ? prefs.mailKeywords() : "";
        String dismissCsv = prefs.autoDismiss() ? prefs.dismissKeywords() : "";
        matcher = new Matcher(prefs.keywords(), achCsv, mailCsv, dismissCsv, blockedCsv);

        registerScreenOff();
        prefs.log((dryRun ? "[SINOV] " : "") + "Sessiya boshlandi (" + queue.size() + " o'yin)");
        showStatusPanel();
        openCurrent();
    }

    void stop() {
        run++;
        handler.removeCallbacksAndMessages(null);
        unregisterScreenOff();
        removeCatcher();
        removeMarkerOverlay();
        removeDryRunOverlay();
        removePanel();
        statusText = null;
    }

    private void registerScreenOff() {
        unregisterScreenOff();
        screenOffReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                    prefs.log("Xavfsizlik: ekran o'chdi, sessiya to'xtatildi");
                    stop();
                }
            }
        };
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(screenOffReceiver, new IntentFilter(Intent.ACTION_SCREEN_OFF),
                    Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(screenOffReceiver, new IntentFilter(Intent.ACTION_SCREEN_OFF));
        }
    }

    private void unregisterScreenOff() {
        if (screenOffReceiver != null) {
            try {
                unregisterReceiver(screenOffReceiver);
            } catch (IllegalArgumentException ignored) {
            }
            screenOffReceiver = null;
        }
    }

    private boolean checkSafetyGuards() {
        if (System.currentTimeMillis() > sessionDeadline) {
            prefs.log("Xavfsizlik: 15 daqiqalik sessiya chegarasi tugadi");
            stop();
            toast("Sessiya vaqt chegarasi (15 daq) tugadi");
            return false;
        }
        BatteryManager bm = getSystemService(BatteryManager.class);
        if (bm != null) {
            int cap = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            if (cap > 0 && cap < 15) {
                prefs.log("Xavfsizlik: batareya " + cap + "% (<15%), to'xtatildi");
                stop();
                toast("Batareya kam (" + cap + "%), to'xtatildi");
                return false;
            }
        }
        return true;
    }

    private void openCurrent() {
        removeDryRunOverlay();
        if (!checkSafetyGuards()) return;

        if (index >= queue.size()) {
            int total = totalTaps;
            prefs.log((dryRun ? "[SINOV] " : "") + "Tugadi. Jami bosishlar: " + total);
            stop();
            performGlobalAction(GLOBAL_ACTION_HOME);
            vibrateFinish();
            toast(dryRun ? "Sinov tugadi" : "Tayyor. Bosishlar soni: " + total);
            return;
        }
        String pkg = queue.get(index);
        if (!dryRun && prefs.oncePerDay() && prefs.isClaimedToday(pkg)) {
            prefs.log("Bugun allaqachon olingan, o'tkazildi: " + shortName(pkg));
            index++;
            later(400, this::openCurrent);
            return;
        }

        updateStatus(pkg, "Yuklanmoqda");
        if (!launch(pkg)) {
            prefs.log("Ochib bo'lmadi: " + pkg);
            index++;
            later(STEP_MS, this::openCurrent);
            return;
        }
        taps = 0;
        achievementOpens = 0;
        mailOpens = 0;
        dismissTaps = 0;
        redDotTaps = 0;
        externalBacks = 0;
        tapped.clear();
        openedSpecialSpots.clear();
        prefs.log("Ochildi: " + shortName(pkg));

        int loadSec = prefs.loadSeconds(pkg);
        if (prefs.smartLoad() && loadSec > 6) {
            long deadline = System.currentTimeMillis() + loadSec * 1000L;
            later(6000L, () -> waitLoad(pkg, deadline));
        } else {
            later(loadSec * 1000L, () -> replay(pkg, prefs.points(pkg), 0));
        }
    }

    private void vibrateFinish() {
        if (!prefs.vibrateOnFinish()) return;
        try {
            Vibrator v = getSystemService(Vibrator.class);
            if (v != null && v.hasVibrator()) {
                v.vibrate(VibrationEffect.createOneShot(180, VibrationEffect.DEFAULT_AMPLITUDE));
            }
        } catch (Exception ignored) {
        }
    }

    private void waitLoad(String pkg, long deadline) {
        if (System.currentTimeMillis() >= deadline) {
            replay(pkg, prefs.points(pkg), 0);
            return;
        }
        if (!pkg.equals(foreground())) {
            later(SMART_POLL_MS, () -> waitLoad(pkg, deadline));
            return;
        }
        List<Matcher.Item> nodes = new ArrayList<>();
        collect(getRootInActiveWindow(), nodes, 0);
        if (!matcher.targets(nodes).isEmpty()) {
            prefs.log("Aqlli kutish: tugma erta topildi (" + shortName(pkg) + ")");
            replay(pkg, prefs.points(pkg), 0);
            return;
        }
        final int id = run;
        takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback() {
            @Override
            public void onSuccess(ScreenshotResult result) {
                HardwareBuffer buffer = result.getHardwareBuffer();
                Bitmap hardware = Bitmap.wrapHardwareBuffer(buffer, result.getColorSpace());
                Bitmap bitmap = hardware == null ? null : hardware.copy(Bitmap.Config.ARGB_8888, false);
                if (hardware != null) hardware.recycle();
                buffer.close();
                if (id != run || bitmap == null) {
                    if (bitmap != null) bitmap.recycle();
                    if (id == run) later(SMART_POLL_MS, () -> waitLoad(pkg, deadline));
                    return;
                }
                recognizer.process(InputImage.fromBitmap(bitmap, 0))
                        .addOnSuccessListener(text -> {
                            bitmap.recycle();
                            if (id != run) return;
                            if (!matcher.targets(toItems(text)).isEmpty()) {
                                prefs.log("Aqlli kutish (OCR): erta tayyor (" + shortName(pkg) + ")");
                                replay(pkg, prefs.points(pkg), 0);
                            } else {
                                later(SMART_POLL_MS, () -> waitLoad(pkg, deadline));
                            }
                        })
                        .addOnFailureListener(e -> {
                            bitmap.recycle();
                            if (id == run) later(SMART_POLL_MS, () -> waitLoad(pkg, deadline));
                        });
            }

            @Override
            public void onFailure(int errorCode) {
                if (id == run) later(SMART_POLL_MS, () -> waitLoad(pkg, deadline));
            }
        });
    }

    private void finishCurrentGame(String pkg) {
        if (!dryRun && taps > 0) {
            prefs.markClaimedToday(pkg);
            prefs.addTodayTaps(taps);
        }
        index++;
        performGlobalAction(GLOBAL_ACTION_HOME);
        later(stepDelay(STEP_MS), this::openCurrent);
    }

    private void replay(String pkg, List<Prefs.TapPoint> points, int i) {
        if (i >= points.size()) {
            scanUntil = System.currentTimeMillis() + prefs.scanSeconds(pkg) * 1000L;
            scan(pkg);
            return;
        }
        updateStatus(pkg, "Nuqta " + (i + 1) + "/" + points.size());
        Prefs.TapPoint pt = points.get(i);
        if (pkg.equals(foreground())) {
            Point size = screenSize();
            float tx = pt.x * size.x;
            float ty = pt.y * size.y;
            if (pt.isSwipe()) {
                float tx2 = pt.x2 * size.x;
                float ty2 = pt.y2 * size.y;
                if (dryRun) {
                    prefs.log("[SINOV] Surish #" + (i + 1));
                } else {
                    swipe(tx, ty, tx2, ty2);
                    prefs.log("Surish #" + (i + 1));
                }
            } else {
                if (dryRun) {
                    prefs.log("[SINOV] Nuqta #" + (i + 1) + " (" + Math.round(tx) + ", " + Math.round(ty) + ")");
                } else {
                    tap(tx, ty);
                    prefs.log("Nuqta #" + (i + 1) + " bosildi (" + Math.round(tx) + ", " + Math.round(ty) + ")");
                }
            }
        }
        later(stepDelay(pt.delayMs), () -> replay(pkg, points, i + 1));
    }

    private void scan(String pkg) {
        if (!checkSafetyGuards()) return;
        if (System.currentTimeMillis() > scanUntil || taps >= MAX_TAPS_PER_GAME) {
            finishCurrentGame(pkg);
            return;
        }
        String front = foreground();
        if (!pkg.equals(front)) {
            if (ESCAPE_PACKAGES.contains(front) && externalBacks < MAX_EXTERNAL_BACKS) {
                externalBacks++;
                prefs.log("Tashqi ilovadan qaytish: " + front);
                performGlobalAction(GLOBAL_ACTION_BACK);
            }
            later(stepDelay(STEP_MS), () -> scan(pkg));
            return;
        }
        externalBacks = 0;
        updateStatus(pkg, dryRun ? "SINOV" : "OCR");

        List<Matcher.Item> nodes = new ArrayList<>();
        collect(getRootInActiveWindow(), nodes, 0);
        List<Matcher.Result> nodeResults = matcher.diagnose(nodes);
        if (dryRun && !nodeResults.isEmpty()) {
            logDiagnostics(nodeResults);
            showDryRunResults(nodeResults, Collections.emptyList());
        }
        if (!dryRun) {
            long wait = actOnResults(nodeResults);
            if (wait > 0) {
                later(stepDelay(wait), () -> scan(pkg));
                return;
            }
        }
        ocr(pkg);
    }

    private void ocr(String pkg) {
        final int id = run;
        takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback() {
            @Override
            public void onSuccess(ScreenshotResult result) {
                HardwareBuffer buffer = result.getHardwareBuffer();
                Bitmap hardware = Bitmap.wrapHardwareBuffer(buffer, result.getColorSpace());
                Bitmap bitmap = hardware == null ? null : hardware.copy(Bitmap.Config.ARGB_8888, false);
                if (hardware != null) hardware.recycle();
                buffer.close();
                if (id != run) {
                    if (bitmap != null) bitmap.recycle();
                    return;
                }
                if (bitmap == null) {
                    later(stepDelay(STEP_MS), () -> scan(pkg));
                    return;
                }
                recognizer.process(InputImage.fromBitmap(bitmap, 0))
                        .addOnSuccessListener(text -> {
                            try {
                                if (id != run) return;
                                long nextWait = STEP_MS;
                                if (pkg.equals(foreground())) {
                                    List<Matcher.Result> results = matcher.diagnose(toItems(text));
                                    List<Point> dots = prefs.redDotDetector()
                                            ? detectRedDots(bitmap)
                                            : Collections.emptyList();
                                    if (!results.isEmpty()) logDiagnostics(results);
                                    if (dryRun) {
                                        for (Point d : dots) {
                                            prefs.log("[SINOV BADGE] Qizil nuqta (" + d.x + ", " + d.y + ")");
                                        }
                                        showDryRunResults(results, dots);
                                        if (prefs.saveDryRunSnapshots() && (!results.isEmpty() || !dots.isEmpty())) {
                                            saveAnnotatedSnapshot(bitmap, results, dots);
                                        }
                                    } else {
                                        long actedWait = actOnResults(results);
                                        if (actedWait > 0) {
                                            nextWait = actedWait;
                                        } else if (prefs.redDotDetector() && tryTapRedDot(dots)) {
                                            nextWait = STEP_MS;
                                        }
                                    }
                                }
                                later(stepDelay(nextWait), () -> scan(pkg));
                            } finally {
                                bitmap.recycle();
                            }
                        })
                        .addOnFailureListener(e -> {
                            bitmap.recycle();
                            if (id == run) later(stepDelay(STEP_MS), () -> scan(pkg));
                        });
            }

            @Override
            public void onFailure(int errorCode) {
                if (id == run) later(stepDelay(STEP_MS), () -> scan(pkg));
            }
        });
    }

    /** Acts on results in priority order: CLAIM -> ACHIEVEMENT -> MAIL -> DISMISS. Returns >0 if acted. */
    private long actOnResults(List<Matcher.Result> results) {
        if (tapFirst(acceptedByKind(results, Matcher.Kind.CLAIM))) return STEP_MS;
        if (prefs.claimAchievements() && achievementOpens < MAX_ACHIEVEMENT_OPENS) {
            Matcher.Item ach = nextSpecialSpot(acceptedByKind(results, Matcher.Kind.ACHIEVEMENT));
            if (ach != null) {
                achievementOpens++;
                taps++;
                totalTaps++;
                tap(ach.x(), ach.y());
                prefs.log("🏆 Yutuqlar bo'limi ochildi: \"" + ach.text + "\"");
                return 3200;
            }
        }
        if (prefs.claimMail() && mailOpens < MAX_MAIL_OPENS) {
            Matcher.Item mail = nextSpecialSpot(acceptedByKind(results, Matcher.Kind.MAIL));
            if (mail != null) {
                mailOpens++;
                taps++;
                totalTaps++;
                tap(mail.x(), mail.y());
                prefs.log("✉️ Pochta ochildi: \"" + mail.text + "\"");
                return 3200;
            }
        }
        if (prefs.autoDismiss() && dismissTaps < MAX_DISMISS_TAPS) {
            Matcher.Item dis = nextSpecialSpot(acceptedByKind(results, Matcher.Kind.DISMISS));
            if (dis != null) {
                dismissTaps++;
                taps++;
                totalTaps++;
                tap(dis.x(), dis.y());
                prefs.log("✕ Popup yopildi: \"" + dis.text + "\"");
                return 2000;
            }
        }
        return 0;
    }

    private Matcher.Item nextSpecialSpot(List<Matcher.Item> targets) {
        for (Matcher.Item item : targets) {
            boolean seen = false;
            for (Point p : openedSpecialSpots) {
                if (Math.abs(p.x - item.x()) < 50 && Math.abs(p.y - item.y()) < 50) {
                    seen = true;
                    break;
                }
            }
            if (!seen) {
                openedSpecialSpots.add(new Point(item.x(), item.y()));
                return item;
            }
        }
        return null;
    }

    private static List<Matcher.Item> acceptedByKind(List<Matcher.Result> results, Matcher.Kind kind) {
        List<Matcher.Item> out = new ArrayList<>();
        for (Matcher.Result r : results) {
            if (r.accepted && r.kind == kind) out.add(r.item);
        }
        return out;
    }

    private void logDiagnostics(List<Matcher.Result> results) {
        for (Matcher.Result r : results) {
            if (!r.accepted) {
                prefs.log("O'tkazildi [" + r.reason + "]: \"" + r.item.text + "\"");
            } else if (dryRun) {
                String tag = "[SINOV " + r.kind.name() + "] ";
                prefs.log(tag + "Topildi: \"" + r.item.text + "\"");
            }
        }
    }

    private static List<Matcher.Item> toItems(Text text) {
        List<Matcher.Item> out = new ArrayList<>();
        for (Text.TextBlock block : text.getTextBlocks()) {
            for (Text.Line line : block.getLines()) {
                Rect r = line.getBoundingBox();
                if (r != null) out.add(new Matcher.Item(line.getText(), r.left, r.top, r.right, r.bottom));
            }
        }
        return out;
    }

    private void collect(AccessibilityNodeInfo node, List<Matcher.Item> out, int depth) {
        if (node == null || depth > 40) return;
        CharSequence text = node.getText() != null ? node.getText() : node.getContentDescription();
        if (text != null && node.isVisibleToUser()) {
            Rect r = new Rect();
            node.getBoundsInScreen(r);
            out.add(new Matcher.Item(text.toString(), r.left, r.top, r.right, r.bottom));
        }
        for (int i = 0; i < node.getChildCount(); i++) collect(node.getChild(i), out, depth + 1);
    }

    /** Taps the first target that has not already been tried twice. */
    private boolean tapFirst(List<Matcher.Item> targets) {
        for (Matcher.Item item : targets) {
            int tries = 0;
            for (Point p : tapped) {
                if (Math.abs(p.x - item.x()) < 40 && Math.abs(p.y - item.y()) < 40) tries++;
            }
            if (tries >= MAX_TAPS_PER_SPOT) continue;
            tapped.add(new Point(item.x(), item.y()));
            taps++;
            totalTaps++;
            tap(item.x(), item.y());
            prefs.log("Bosildi: \"" + item.text + "\" (" + item.x() + ", " + item.y() + ")");
            return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- recording

    /** Lets the user save taps and swipes for icon buttons and scrolling. */
    void record(String pkg) {
        stop();
        if (!launch(pkg)) {
            toast("O'yinni ochib bo'lmadi");
            return;
        }
        List<Prefs.TapPoint> points = new ArrayList<>();
        long[] lastTapTime = {0L};

        markerOverlay = new MarkerOverlayView(this, points);
        WindowManager.LayoutParams mp = params(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                Gravity.TOP | Gravity.START);
        mp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        windows().addView(markerOverlay, mp);

        LinearLayout row = new LinearLayout(this);
        row.setBackgroundColor(Color.argb(190, 20, 20, 28));
        row.setPadding(8, 8, 8, 8);
        row.addView(button("+ Nuqta", v -> capture(points, lastTapTime, false)));
        row.addView(button("+ Surish", v -> capture(points, lastTapTime, true)));
        row.addView(button("- Oxirgisi", v -> {
            if (!points.isEmpty()) {
                points.remove(points.size() - 1);
                markerOverlay.invalidate();
                toast("Qoldi: " + points.size());
            }
        }));
        row.addView(button("Saqlash", v -> {
            prefs.setPoints(pkg, points);
            stop();
            toast(points.size() + " ta nuqta saqlandi");
        }));
        row.addView(button("Bekor", v -> stop()));
        showPanel(row);
    }

    private void capture(List<Prefs.TapPoint> points, long[] lastTapTime, boolean swipeMode) {
        if (catcher != null) return;
        catcher = new View(this);
        catcher.setBackgroundColor(swipeMode ? Color.argb(60, 46, 204, 113) : Color.argb(60, 0, 150, 255));
        float[] down = {0f, 0f};
        catcher.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                down[0] = event.getRawX();
                down[1] = event.getRawY();
            } else if (event.getAction() == MotionEvent.ACTION_UP) {
                float x2 = event.getRawX();
                float y2 = event.getRawY();
                Point size = screenSize();
                long now = System.currentTimeMillis();
                int delayMs = lastTapTime[0] == 0L
                        ? 2500
                        : (int) Math.max(1500L, Math.min(12000L, now - lastTapTime[0]));
                lastTapTime[0] = now;
                removeCatcher();

                if (swipeMode) {
                    points.add(new Prefs.TapPoint(
                            down[0] / size.x, down[1] / size.y,
                            delayMs, isLandscape(),
                            x2 / size.x, y2 / size.y));
                    later(300, () -> rawSwipe(down[0], down[1], x2, y2, 320));
                    toast("Surish " + points.size());
                } else {
                    points.add(new Prefs.TapPoint(x2 / size.x, y2 / size.y, delayMs, isLandscape()));
                    later(300, () -> rawTap(x2, y2, 80));
                    toast("Nuqta " + points.size());
                }
                if (markerOverlay != null) markerOverlay.invalidate();
            }
            return true;
        });
        windows().addView(catcher, params(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                Gravity.TOP | Gravity.START));
    }

    // ---------------------------------------------------------------- overlays & helpers

    private void showStatusPanel() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Color.argb(200, 20, 24, 34));
        int pad = (int) (8 * getResources().getDisplayMetrics().density);
        bar.setPadding(pad * 2, pad, pad, pad);

        statusText = new TextView(this);
        statusText.setTextColor(Color.WHITE);
        statusText.setTextSize(13);
        statusText.setPadding(0, 0, pad * 2, 0);
        bar.addView(statusText);

        Button stopBtn = button("■ STOP", v -> {
            prefs.log("Foydalanuvchi to'xtatdi");
            stop();
            toast("To'xtatildi");
        });
        bar.addView(stopBtn);

        statusText.setOnTouchListener(new View.OnTouchListener() {
            private int startX, startY;
            private float touchX, touchY;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (panel == null || panelParams == null) return false;
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = panelParams.x;
                        startY = panelParams.y;
                        touchX = e.getRawX();
                        touchY = e.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        panelParams.x = startX + (int) (e.getRawX() - touchX);
                        panelParams.y = startY + (int) (e.getRawY() - touchY);
                        try {
                            windows().updateViewLayout(panel, panelParams);
                        } catch (IllegalArgumentException ignored) {
                        }
                        return true;
                }
                return false;
            }
        });

        showPanel(bar);
    }

    private void updateStatus(String pkg, String phase) {
        if (statusText == null) return;
        String label = (index + 1) + "/" + queue.size() + " • " + shortName(pkg) + " • " + phase;
        statusText.setText(label);
    }

    private List<Point> detectRedDots(Bitmap bitmap) {
        int sw = Math.max(1, bitmap.getWidth() / 4);
        int sh = Math.max(1, bitmap.getHeight() / 4);
        Bitmap scaled = Bitmap.createScaledBitmap(bitmap, sw, sh, false);
        int[] pixels = new int[sw * sh];
        scaled.getPixels(pixels, 0, sw, 0, 0, sw, sh);
        if (scaled != bitmap) scaled.recycle();
        List<RedDotDetector.Dot> found = RedDotDetector.find(pixels, sw, sh);
        List<Point> out = new ArrayList<>();
        for (RedDotDetector.Dot d : found) {
            out.add(new Point(d.cx * 4, d.cy * 4));
        }
        return out;
    }

    private boolean tryTapRedDot(List<Point> dots) {
        if (redDotTaps >= MAX_RED_DOT_TAPS) return false;
        for (Point dot : dots) {
            boolean seen = false;
            for (Point p : openedSpecialSpots) {
                if (Math.abs(p.x - dot.x) < 50 && Math.abs(p.y - dot.y) < 50) {
                    seen = true;
                    break;
                }
            }
            if (!seen) {
                openedSpecialSpots.add(new Point(dot.x, dot.y));
                redDotTaps++;
                taps++;
                totalTaps++;
                tap(dot.x, dot.y);
                prefs.log("🔴 Qizil nuqta bosildi (" + dot.x + ", " + dot.y + ")");
                return true;
            }
        }
        return false;
    }

    private void saveAnnotatedSnapshot(Bitmap src, List<Matcher.Result> results, List<Point> dots) {
        try {
            File dir = new File(getFilesDir(), "snapshots");
            if (!dir.exists() && !dir.mkdirs()) return;

            int targetW = Math.min(720, src.getWidth());
            float scale = targetW / (float) Math.max(1, src.getWidth());
            int targetH = Math.max(1, Math.round(src.getHeight() * scale));
            Bitmap copy = Bitmap.createScaledBitmap(src, targetW, targetH, true);
            Bitmap mutable = copy.copy(Bitmap.Config.ARGB_8888, true);
            if (copy != src) copy.recycle();

            Canvas canvas = new Canvas(mutable);
            Paint boxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            boxPaint.setStyle(Paint.Style.STROKE);
            boxPaint.setStrokeWidth(4f);
            Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            textPaint.setTextSize(22f);
            textPaint.setFakeBoldText(true);

            for (Matcher.Result r : results) {
                int color = resultColor(r);
                boxPaint.setColor(color);
                textPaint.setColor(color);
                canvas.drawRect(r.item.left * scale, r.item.top * scale,
                        r.item.right * scale, r.item.bottom * scale, boxPaint);
                canvas.drawText(resultTag(r), r.item.left * scale,
                        Math.max(24f, r.item.top * scale - 6f), textPaint);
            }
            boxPaint.setColor(Color.MAGENTA);
            textPaint.setColor(Color.MAGENTA);
            for (Point d : dots) {
                canvas.drawCircle(d.x * scale, d.y * scale, 18f, boxPaint);
                canvas.drawText("BADGE", d.x * scale + 20f, d.y * scale, textPaint);
            }

            File out = new File(dir, "snap_" + System.currentTimeMillis() + ".jpg");
            try (FileOutputStream fos = new FileOutputStream(out)) {
                mutable.compress(Bitmap.CompressFormat.JPEG, 75, fos);
            }
            mutable.recycle();

            File[] files = dir.listFiles();
            if (files != null && files.length > 5) {
                Arrays.sort(files, Comparator.comparingLong(File::lastModified));
                for (int i = 0; i < files.length - 5; i++) {
                    //noinspection ResultOfMethodCallIgnored
                    files[i].delete();
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void showDryRunResults(List<Matcher.Result> results, List<Point> dots) {
        if (dryRunOverlay == null) {
            dryRunOverlay = new DryRunView(this);
            WindowManager.LayoutParams dp = params(
                    WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                    Gravity.TOP | Gravity.START);
            dp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            windows().addView(dryRunOverlay, dp);
        }
        dryRunOverlay.setResults(results, dots);
    }

    private boolean launch(String pkg) {
        Intent intent = getPackageManager().getLaunchIntentForPackage(pkg);
        if (intent == null) return false;
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        startActivity(intent);
        return true;
    }

    private String foreground() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root != null && root.getPackageName() != null) {
            return root.getPackageName().toString();
        }
        return lastWindowPkg;
    }

    private String shortName(String pkg) {
        try {
            return getPackageManager()
                    .getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            return pkg;
        }
    }

    private void tap(float x, float y) {
        float tx = x;
        float ty = y;
        long duration = 80;
        if (prefs != null && prefs.humanJitter()) {
            Point size = screenSize();
            tx = Math.max(0f, Math.min(size.x - 1f, x + (random.nextInt(21) - 10)));
            ty = Math.max(0f, Math.min(size.y - 1f, y + (random.nextInt(21) - 10)));
            duration = 65 + random.nextInt(76);
        }
        rawTap(tx, ty, duration);
    }

    private void rawTap(float x, float y, long durationMs) {
        Path path = new Path();
        path.moveTo(Math.max(0, x), Math.max(0, y));
        dispatchGesture(new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, durationMs))
                .build(), null, null);
    }

    private void swipe(float x1, float y1, float x2, float y2) {
        float sx1 = x1, sy1 = y1, sx2 = x2, sy2 = y2;
        if (prefs != null && prefs.humanJitter()) {
            Point size = screenSize();
            sx1 = Math.max(0f, Math.min(size.x - 1f, x1 + (random.nextInt(17) - 8)));
            sy1 = Math.max(0f, Math.min(size.y - 1f, y1 + (random.nextInt(17) - 8)));
            sx2 = Math.max(0f, Math.min(size.x - 1f, x2 + (random.nextInt(17) - 8)));
            sy2 = Math.max(0f, Math.min(size.y - 1f, y2 + (random.nextInt(17) - 8)));
        }
        rawSwipe(sx1, sy1, sx2, sy2, 320);
    }

    private void rawSwipe(float x1, float y1, float x2, float y2, long durationMs) {
        Path path = new Path();
        path.moveTo(Math.max(0, x1), Math.max(0, y1));
        path.lineTo(Math.max(0, x2), Math.max(0, y2));
        dispatchGesture(new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, durationMs))
                .build(), null, null);
    }

    private long stepDelay(long baseMs) {
        if (prefs != null && prefs.humanJitter()) {
            long jitter = random.nextInt(1201) - 300; // [-300..+900]ms
            return Math.max(1200L, baseMs + jitter);
        }
        return baseMs;
    }

    private Point screenSize() {
        Rect bounds = windows().getMaximumWindowMetrics().getBounds();
        return new Point(bounds.width(), bounds.height());
    }

    private boolean isLandscape() {
        Point size = screenSize();
        return size.x > size.y;
    }

    private void later(long ms, Runnable action) {
        handler.postDelayed(action, ms);
    }

    private WindowManager windows() {
        return getSystemService(WindowManager.class);
    }

    private Button button(String label, View.OnClickListener onClick) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(onClick);
        return b;
    }

    private WindowManager.LayoutParams params(int width, int height, int gravity) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(width, height,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.TRANSLUCENT);
        p.gravity = gravity;
        p.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        return p;
    }

    private void showPanel(View view) {
        removePanel();
        panel = view;
        panelParams = params(WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        windows().addView(panel, panelParams);
    }

    private void removePanel() {
        safeRemove(panel);
        panel = null;
        panelParams = null;
    }

    private void removeCatcher() {
        safeRemove(catcher);
        catcher = null;
    }

    private void removeMarkerOverlay() {
        safeRemove(markerOverlay);
        markerOverlay = null;
    }

    private void removeDryRunOverlay() {
        safeRemove(dryRunOverlay);
        dryRunOverlay = null;
    }

    private void safeRemove(View view) {
        if (view != null) {
            try {
                windows().removeView(view);
            } catch (IllegalArgumentException | IllegalStateException ignored) {
            }
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    // ---------------------------------------------------------------- custom overlay views

    private static int resultColor(Matcher.Result r) {
        if (!r.accepted) return Color.rgb(231, 76, 60);
        if (r.kind == Matcher.Kind.ACHIEVEMENT) return Color.rgb(52, 152, 219);
        if (r.kind == Matcher.Kind.MAIL) return Color.rgb(243, 156, 18);
        if (r.kind == Matcher.Kind.DISMISS) return Color.rgb(189, 195, 199);
        return Color.rgb(46, 204, 113);
    }

    private static String resultTag(Matcher.Result r) {
        if (!r.accepted) return r.reason;
        if (r.kind == Matcher.Kind.ACHIEVEMENT) return "🏆 YUTUQ";
        if (r.kind == Matcher.Kind.MAIL) return "✉️ POCHTA";
        if (r.kind == Matcher.Kind.DISMISS) return "✕ YOPISH";
        return "OK";
    }

    private static final class DryRunView extends View {
        private final Paint boxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private List<Matcher.Result> results = new ArrayList<>();
        private List<Point> dots = new ArrayList<>();

        DryRunView(Context context) {
            super(context);
            boxPaint.setStyle(Paint.Style.STROKE);
            boxPaint.setStrokeWidth(6f);
            textPaint.setTextSize(30f);
            textPaint.setFakeBoldText(true);
        }

        void setResults(List<Matcher.Result> newResults, List<Point> newDots) {
            results = new ArrayList<>(newResults);
            dots = new ArrayList<>(newDots);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            for (Matcher.Result r : results) {
                int color = resultColor(r);
                String tag = resultTag(r);
                boxPaint.setColor(color);
                textPaint.setColor(color);
                canvas.drawRect(r.item.left, r.item.top, r.item.right, r.item.bottom, boxPaint);
                canvas.drawText(tag, r.item.left, Math.max(32f, r.item.top - 8f), textPaint);
            }
            boxPaint.setColor(Color.MAGENTA);
            textPaint.setColor(Color.MAGENTA);
            for (Point d : dots) {
                canvas.drawCircle(d.x, d.y, 32f, boxPaint);
                canvas.drawText("🔴 BADGE", d.x + 36f, d.y + 10f, textPaint);
            }
        }
    }

    private final class MarkerOverlayView extends View {
        private final List<Prefs.TapPoint> points;
        private final Paint circlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint swipePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        MarkerOverlayView(Context context, List<Prefs.TapPoint> points) {
            super(context);
            this.points = points;
            circlePaint.setColor(Color.argb(210, 0, 150, 255));
            swipePaint.setColor(Color.argb(210, 46, 204, 113));
            swipePaint.setStrokeWidth(8f);
            textPaint.setColor(Color.WHITE);
            textPaint.setTextSize(32f);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setFakeBoldText(true);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            Point size = screenSize();
            for (int i = 0; i < points.size(); i++) {
                Prefs.TapPoint p = points.get(i);
                float cx = p.x * size.x;
                float cy = p.y * size.y;
                if (p.isSwipe()) {
                    float ex = p.x2 * size.x;
                    float ey = p.y2 * size.y;
                    canvas.drawLine(cx, cy, ex, ey, swipePaint);
                    canvas.drawCircle(ex, ey, 16f, swipePaint);
                }
                canvas.drawCircle(cx, cy, 28f, p.isSwipe() ? swipePaint : circlePaint);
                canvas.drawText(String.valueOf(i + 1), cx, cy + 11f, textPaint);
            }
        }
    }
}
