package uz.akmalbek.autoclaim;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/** All settings, per-game profiles, safety flags, streaks, logs, and JSON backup, stored locally. */
final class Prefs {
    static final String DEFAULT_KEYWORDS =
            "claim, claim all, collect, collect all, receive, free, daily reward, daily bonus, olish, yig'ish";
    static final String DEFAULT_ACHIEVEMENT_KEYWORDS =
            "achievement, achievements, mission, missions, quest, quests, milestone, milestones, trophy, trophies, task, tasks, yutuq, yutuqlar, topshiriq, vazifa";
    static final String DEFAULT_MAIL_KEYWORDS =
            "mail, inbox, message, messages, pochta, xabar, xabarlar";
    static final String DEFAULT_DISMISS_KEYWORDS =
            "close, skip, later, maybe later, no thanks, dismiss, got it, continue, yopish, keyinroq";
    static final String DEFAULT_BLOCKED =
            "buy, purchase, watch, ad, ads, video, subscribe, subscription, trial, vip, pay, checkout, top up, recharge, shop, store, offer, bundle, pass, gacha, summon, pull, spin, bet, sotib, xarid, to'lov, obuna";
    private static final int MAX_LOGS = 150;

    static final class TapPoint {
        final float x;
        final float y;
        final int delayMs;
        final boolean landscape;
        final float x2;
        final float y2;

        TapPoint(float x, float y, int delayMs, boolean landscape) {
            this(x, y, delayMs, landscape, -1f, -1f);
        }

        TapPoint(float x, float y, int delayMs, boolean landscape, float x2, float y2) {
            this.x = x;
            this.y = y;
            this.delayMs = delayMs;
            this.landscape = landscape;
            this.x2 = x2;
            this.y2 = y2;
        }

        boolean isSwipe() {
            return x2 >= 0f && y2 >= 0f;
        }
    }

    static final String PROFILE_ALL = "all";
    static final String PROFILE_MORNING = "morning";
    static final String PROFILE_EVENING = "evening";
    static final String PROFILE_SAFE = "safe";
    static final String GROUP_BOTH = "both";
    static final String GROUP_MORNING = "morning";
    static final String GROUP_EVENING = "evening";

    private final SharedPreferences sp;

    Prefs(Context c) {
        sp = c.getSharedPreferences("autoclaim", Context.MODE_PRIVATE);
    }

    List<String> games() {
        return split(sp.getString("games", ""), "\n");
    }

    void setGames(List<String> packages) {
        sp.edit().putString("games", String.join("\n", packages)).apply();
    }

    String keywords() { return sp.getString("keywords", DEFAULT_KEYWORDS); }

    String achievementKeywords() {
        return sp.getString("achievement_keywords", DEFAULT_ACHIEVEMENT_KEYWORDS);
    }

    void setAchievementKeywords(String csv) {
        sp.edit().putString("achievement_keywords", csv).apply();
    }

    String mailKeywords() {
        return sp.getString("mail_keywords", DEFAULT_MAIL_KEYWORDS);
    }

    void setMailKeywords(String csv) {
        sp.edit().putString("mail_keywords", csv).apply();
    }

    String dismissKeywords() {
        return sp.getString("dismiss_keywords", DEFAULT_DISMISS_KEYWORDS);
    }

    void setDismissKeywords(String csv) {
        sp.edit().putString("dismiss_keywords", csv).apply();
    }

    String blocked() { return sp.getString("blocked", DEFAULT_BLOCKED); }

    void setWords(String keywords, String blocked) {
        sp.edit().putString("keywords", keywords).putString("blocked", blocked).apply();
    }

    int loadSeconds() { return sp.getInt("load", 20); }

    int scanSeconds() { return sp.getInt("scan", 30); }

    void setTimes(int load, int scan) {
        sp.edit().putInt("load", load).putInt("scan", scan).apply();
    }

    int rawLoadSeconds(String pkg) { return sp.getInt("load_" + pkg, 0); }

    int loadSeconds(String pkg) {
        int custom = rawLoadSeconds(pkg);
        return custom > 0 ? custom : loadSeconds();
    }

    void setGameLoadSeconds(String pkg, int sec) {
        SharedPreferences.Editor e = sp.edit();
        if (sec <= 0) e.remove("load_" + pkg);
        else e.putInt("load_" + pkg, sec);
        e.apply();
    }

    int rawScanSeconds(String pkg) { return sp.getInt("scan_" + pkg, 0); }

    int scanSeconds(String pkg) {
        int custom = rawScanSeconds(pkg);
        return custom > 0 ? custom : scanSeconds();
    }

    void setGameScanSeconds(String pkg, int sec) {
        SharedPreferences.Editor e = sp.edit();
        if (sec <= 0) e.remove("scan_" + pkg);
        else e.putInt("scan_" + pkg, sec);
        e.apply();
    }

    boolean smartLoad() { return sp.getBoolean("smart_load", true); }

    void setSmartLoad(boolean enabled) {
        sp.edit().putBoolean("smart_load", enabled).apply();
    }

    boolean claimAchievements() { return sp.getBoolean("claim_achievements", true); }

    void setClaimAchievements(boolean enabled) {
        sp.edit().putBoolean("claim_achievements", enabled).apply();
    }

    boolean claimMail() { return sp.getBoolean("claim_mail", true); }

    void setClaimMail(boolean enabled) {
        sp.edit().putBoolean("claim_mail", enabled).apply();
    }

    boolean autoDismiss() { return sp.getBoolean("auto_dismiss", true); }

    void setAutoDismiss(boolean enabled) {
        sp.edit().putBoolean("auto_dismiss", enabled).apply();
    }

    boolean humanJitter() { return sp.getBoolean("human_jitter", true); }

    void setHumanJitter(boolean enabled) {
        sp.edit().putBoolean("human_jitter", enabled).apply();
    }

    boolean oncePerDay() { return sp.getBoolean("once_per_day", true); }

    void setOncePerDay(boolean enabled) {
        sp.edit().putBoolean("once_per_day", enabled).apply();
    }

    boolean strictPurchaseShield() { return sp.getBoolean("strict_purchase_shield", true); }

    void setStrictPurchaseShield(boolean enabled) {
        sp.edit().putBoolean("strict_purchase_shield", enabled).apply();
    }

    boolean shuffleQueue() { return sp.getBoolean("shuffle_queue", true); }

    void setShuffleQueue(boolean enabled) {
        sp.edit().putBoolean("shuffle_queue", enabled).apply();
    }

    boolean vibrateOnFinish() { return sp.getBoolean("vibrate_on_finish", true); }

    void setVibrateOnFinish(boolean enabled) {
        sp.edit().putBoolean("vibrate_on_finish", enabled).apply();
    }

    boolean redDotDetector() { return sp.getBoolean("red_dot_detector", false); }

    void setRedDotDetector(boolean enabled) {
        sp.edit().putBoolean("red_dot_detector", enabled).apply();
    }

    boolean saveDryRunSnapshots() { return sp.getBoolean("save_dry_run_snapshots", true); }

    void setSaveDryRunSnapshots(boolean enabled) {
        sp.edit().putBoolean("save_dry_run_snapshots", enabled).apply();
    }

    boolean hasPin() {
        return !sp.getString("pin_hash", "").isEmpty();
    }

    void setPin(String pin) {
        sp.edit().putString("pin_hash", sha256(pin)).apply();
    }

    boolean verifyPin(String pin) {
        String stored = sp.getString("pin_hash", "");
        return !stored.isEmpty() && stored.equals(sha256(pin));
    }

    void clearPin() {
        sp.edit().remove("pin_hash").apply();
    }

    private static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest((input == null ? "" : input).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) sb.append(String.format(Locale.ROOT, "%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            return "";
        }
    }

    boolean reminderEnabled() { return sp.getBoolean("reminder_enabled", false); }

    void setReminderEnabled(boolean enabled) {
        sp.edit().putBoolean("reminder_enabled", enabled).apply();
    }

    int reminderHour() { return sp.getInt("reminder_hour", 9); }

    int reminderMinute() { return sp.getInt("reminder_minute", 0); }

    void setReminderTime(int hour, int minute) {
        sp.edit().putInt("reminder_hour", hour).putInt("reminder_minute", minute).apply();
    }

    private static String todayStr() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date());
    }

    int resetHour(String pkg) {
        return clamp(sp.getInt("reset_hour_" + pkg, 0), 0, 23);
    }

    void setResetHour(String pkg, int hour) {
        int h = clamp(hour, 0, 23);
        SharedPreferences.Editor e = sp.edit();
        if (h == 0) e.remove("reset_hour_" + pkg);
        else e.putInt("reset_hour_" + pkg, h);
        e.apply();
    }

    String activeProfile() {
        return sp.getString("active_profile", PROFILE_ALL);
    }

    void setActiveProfile(String profile) {
        sp.edit().putString("active_profile", profile).apply();
    }

    String gameGroup(String pkg) {
        return sp.getString("group_" + pkg, GROUP_BOTH);
    }

    void setGameGroup(String pkg, String group) {
        SharedPreferences.Editor e = sp.edit();
        if (GROUP_BOTH.equals(group)) e.remove("group_" + pkg);
        else e.putString("group_" + pkg, group);
        e.apply();
    }

    List<String> activeGames() {
        String profile = activeProfile();
        List<String> all = games();
        if (PROFILE_ALL.equals(profile)) return all;
        List<String> filtered = new ArrayList<>();
        for (String pkg : all) {
            if (PROFILE_SAFE.equals(profile)) {
                if (!RiskGuard.isHighRisk(pkg)) filtered.add(pkg);
            } else if (PROFILE_MORNING.equals(profile)) {
                String g = gameGroup(pkg);
                if (GROUP_BOTH.equals(g) || GROUP_MORNING.equals(g)) filtered.add(pkg);
            } else if (PROFILE_EVENING.equals(profile)) {
                String g = gameGroup(pkg);
                if (GROUP_BOTH.equals(g) || GROUP_EVENING.equals(g)) filtered.add(pkg);
            }
        }
        return filtered;
    }

    boolean isClaimedToday(String pkg) {
        String cycle = ServerReset.gameDayKey(resetHour(pkg));
        return cycle.equals(sp.getString("claimed_date_" + pkg, ""));
    }

    void markClaimedToday(String pkg) {
        int rh = resetHour(pkg);
        String today = ServerReset.gameDayKey(rh);
        String prev = sp.getString("claimed_date_" + pkg, "");
        int streak = sp.getInt("streak_" + pkg, 0);
        if (!today.equals(prev)) {
            if (ServerReset.previousGameDayKey(rh).equals(prev)) streak = streak + 1;
            else streak = 1;
        } else if (streak <= 0) {
            streak = 1;
        }
        sp.edit()
                .putString("claimed_date_" + pkg, today)
                .putInt("streak_" + pkg, streak)
                .apply();
    }

    void clearClaimedToday(String pkg) {
        sp.edit().remove("claimed_date_" + pkg).apply();
    }

    int streak(String pkg) {
        return sp.getInt("streak_" + pkg, 0);
    }

    int bestStreak() {
        int best = 0;
        for (String pkg : games()) {
            best = Math.max(best, streak(pkg));
        }
        return best;
    }

    int todayTapCount() {
        if (!todayStr().equals(sp.getString("taps_date", ""))) return 0;
        return sp.getInt("taps_today", 0);
    }

    void addTodayTaps(int delta) {
        String today = todayStr();
        int add = Math.max(0, delta);
        int current = today.equals(sp.getString("taps_date", "")) ? sp.getInt("taps_today", 0) : 0;
        int dayTotal = sp.getInt("taps_day_" + today, 0) + add;
        sp.edit()
                .putString("taps_date", today)
                .putInt("taps_today", current + add)
                .putInt("taps_day_" + today, dayTotal)
                .apply();
    }

    int[] last7DaysTaps() {
        int[] out = new int[7];
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, -6);
        for (int i = 0; i < 7; i++) {
            out[i] = sp.getInt("taps_day_" + fmt.format(cal.getTime()), 0);
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }
        return out;
    }

    String[] last7DaysLabels() {
        String[] out = new String[7];
        SimpleDateFormat fmt = new SimpleDateFormat("dd", Locale.ROOT);
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, -6);
        for (int i = 0; i < 7; i++) {
            out[i] = fmt.format(cal.getTime());
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }
        return out;
    }

    boolean isChecklistDone(String id) {
        if ("jitter".equals(id)) return humanJitter();
        if ("daily_once".equals(id)) return oncePerDay();
        if ("gacha_shield".equals(id)) return strictPurchaseShield();
        return sp.getBoolean("check_" + id, false);
    }

    void setChecklistDone(String id, boolean done) {
        if ("jitter".equals(id)) setHumanJitter(done);
        else if ("daily_once".equals(id)) setOncePerDay(done);
        else if ("gacha_shield".equals(id)) setStrictPurchaseShield(done);
        else sp.edit().putBoolean("check_" + id, done).apply();
    }

    int checklistDoneCount() {
        int count = 0;
        for (RiskGuard.ChecklistItem item : RiskGuard.checklistItems()) {
            if (isChecklistDone(item.id)) count++;
        }
        return count;
    }

    /** Recorded taps/swipes as fractions of the screen: {x, y, delayMs, orientation, x2, y2}. */
    List<TapPoint> points(String pkg) {
        List<TapPoint> out = new ArrayList<>();
        for (String item : split(sp.getString("points_" + pkg, ""), ";")) {
            String[] parts = item.split(",");
            if (parts.length < 2) continue;
            try {
                float x = Float.parseFloat(parts[0].trim());
                float y = Float.parseFloat(parts[1].trim());
                int delayMs = parts.length >= 3 ? Integer.parseInt(parts[2].trim()) : 2500;
                boolean landscape = parts.length >= 4 && "L".equalsIgnoreCase(parts[3].trim());
                float x2 = parts.length >= 6 ? Float.parseFloat(parts[4].trim()) : -1f;
                float y2 = parts.length >= 6 ? Float.parseFloat(parts[5].trim()) : -1f;
                if (x >= 0f && x <= 1f && y >= 0f && y <= 1f) {
                    if (x2 < 0f || x2 > 1f || y2 < 0f || y2 > 1f) {
                        x2 = -1f;
                        y2 = -1f;
                    }
                    out.add(new TapPoint(x, y, clamp(delayMs, 500, 30000), landscape, x2, y2));
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    void setPoints(String pkg, List<TapPoint> points) {
        StringBuilder b = new StringBuilder();
        for (TapPoint p : points) {
            b.append(p.x).append(',')
                    .append(p.y).append(',')
                    .append(p.delayMs).append(',')
                    .append(p.landscape ? 'L' : 'P').append(',')
                    .append(p.x2).append(',')
                    .append(p.y2)
                    .append(';');
        }
        sp.edit().putString("points_" + pkg, b.toString()).apply();
    }

    synchronized void log(String msg) {
        String stamp = new SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(new Date());
        List<String> lines = logs();
        lines.add(stamp + "  " + msg);
        if (lines.size() > MAX_LOGS) {
            lines = new ArrayList<>(lines.subList(lines.size() - MAX_LOGS, lines.size()));
        }
        sp.edit().putString("logs", String.join("\n", lines)).apply();
    }

    synchronized List<String> logs() {
        return split(sp.getString("logs", ""), "\n");
    }

    synchronized void clearLogs() {
        sp.edit().remove("logs").apply();
    }

    String exportJson() {
        JSONObject root = new JSONObject();
        try {
            root.put("version", 6);
            root.put("activeProfile", activeProfile());
            root.put("redDotDetector", redDotDetector());
            root.put("saveDryRunSnapshots", saveDryRunSnapshots());
            root.put("keywords", keywords());
            root.put("achievementKeywords", achievementKeywords());
            root.put("mailKeywords", mailKeywords());
            root.put("dismissKeywords", dismissKeywords());
            root.put("blocked", blocked());
            root.put("loadSeconds", loadSeconds());
            root.put("scanSeconds", scanSeconds());
            root.put("smartLoad", smartLoad());
            root.put("claimAchievements", claimAchievements());
            root.put("claimMail", claimMail());
            root.put("autoDismiss", autoDismiss());
            root.put("humanJitter", humanJitter());
            root.put("oncePerDay", oncePerDay());
            root.put("strictPurchaseShield", strictPurchaseShield());
            root.put("shuffleQueue", shuffleQueue());
            root.put("vibrateOnFinish", vibrateOnFinish());
            root.put("reminderEnabled", reminderEnabled());
            root.put("reminderHour", reminderHour());
            root.put("reminderMinute", reminderMinute());

            JSONArray gamesArr = new JSONArray();
            JSONObject pointsObj = new JSONObject();
            JSONObject timingsObj = new JSONObject();
            for (String pkg : games()) {
                gamesArr.put(pkg);
                List<TapPoint> pts = points(pkg);
                if (!pts.isEmpty()) {
                    JSONArray pArr = new JSONArray();
                    for (TapPoint p : pts) {
                        JSONObject po = new JSONObject();
                        po.put("x", p.x);
                        po.put("y", p.y);
                        po.put("delayMs", p.delayMs);
                        po.put("landscape", p.landscape);
                        if (p.isSwipe()) {
                            po.put("x2", p.x2);
                            po.put("y2", p.y2);
                        }
                        pArr.put(po);
                    }
                    pointsObj.put(pkg, pArr);
                }
                int gl = rawLoadSeconds(pkg);
                int gs = rawScanSeconds(pkg);
                int rh = resetHour(pkg);
                String grp = gameGroup(pkg);
                if (gl > 0 || gs > 0 || rh > 0 || !GROUP_BOTH.equals(grp)) {
                    JSONObject to = new JSONObject();
                    if (gl > 0) to.put("load", gl);
                    if (gs > 0) to.put("scan", gs);
                    if (rh > 0) to.put("resetHour", rh);
                    if (!GROUP_BOTH.equals(grp)) to.put("group", grp);
                    timingsObj.put(pkg, to);
                }
            }
            root.put("games", gamesArr);
            root.put("points", pointsObj);
            root.put("timings", timingsObj);
        } catch (JSONException ignored) {
        }
        return root.toString();
    }

    void importJson(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        String kw = root.optString("keywords", keywords());
        String bl = root.optString("blocked", blocked());
        setWords(kw, bl);
        if (root.has("achievementKeywords")) {
            setAchievementKeywords(root.optString("achievementKeywords", achievementKeywords()));
        }
        if (root.has("mailKeywords")) {
            setMailKeywords(root.optString("mailKeywords", mailKeywords()));
        }
        if (root.has("dismissKeywords")) {
            setDismissKeywords(root.optString("dismissKeywords", dismissKeywords()));
        }
        int load = clamp(root.optInt("loadSeconds", loadSeconds()), 5, 300);
        int scan = clamp(root.optInt("scanSeconds", scanSeconds()), 5, 300);
        setTimes(load, scan);
        if (root.has("smartLoad")) setSmartLoad(root.optBoolean("smartLoad", true));
        if (root.has("claimAchievements")) setClaimAchievements(root.optBoolean("claimAchievements", true));
        if (root.has("claimMail")) setClaimMail(root.optBoolean("claimMail", true));
        if (root.has("autoDismiss")) setAutoDismiss(root.optBoolean("autoDismiss", true));
        if (root.has("humanJitter")) setHumanJitter(root.optBoolean("humanJitter", true));
        if (root.has("oncePerDay")) setOncePerDay(root.optBoolean("oncePerDay", true));
        if (root.has("strictPurchaseShield")) setStrictPurchaseShield(root.optBoolean("strictPurchaseShield", true));
        if (root.has("shuffleQueue")) setShuffleQueue(root.optBoolean("shuffleQueue", true));
        if (root.has("vibrateOnFinish")) setVibrateOnFinish(root.optBoolean("vibrateOnFinish", true));
        if (root.has("redDotDetector")) setRedDotDetector(root.optBoolean("redDotDetector", false));
        if (root.has("saveDryRunSnapshots")) setSaveDryRunSnapshots(root.optBoolean("saveDryRunSnapshots", true));
        if (root.has("reminderEnabled")) setReminderEnabled(root.optBoolean("reminderEnabled", false));
        if (root.has("reminderHour") || root.has("reminderMinute")) {
            setReminderTime(
                    clamp(root.optInt("reminderHour", reminderHour()), 0, 23),
                    clamp(root.optInt("reminderMinute", reminderMinute()), 0, 59));
        }

        if (root.has("activeProfile")) setActiveProfile(root.optString("activeProfile", PROFILE_ALL));
        if (root.has("games")) {
            JSONArray gamesArr = root.getJSONArray("games");
            List<String> games = new ArrayList<>();
            for (int i = 0; i < gamesArr.length(); i++) {
                String pkg = gamesArr.optString(i, "").trim();
                if (!pkg.isEmpty() && !games.contains(pkg)) games.add(pkg);
            }
            setGames(games);
        }

        if (root.has("points")) {
            JSONObject pointsObj = root.getJSONObject("points");
            Iterator<String> keys = pointsObj.keys();
            while (keys.hasNext()) {
                String pkg = keys.next();
                JSONArray pArr = pointsObj.optJSONArray(pkg);
                if (pArr == null) continue;
                List<TapPoint> list = new ArrayList<>();
                for (int i = 0; i < pArr.length(); i++) {
                    JSONObject po = pArr.optJSONObject(i);
                    if (po == null) continue;
                    float x = (float) po.optDouble("x", -1);
                    float y = (float) po.optDouble("y", -1);
                    float x2 = (float) po.optDouble("x2", -1);
                    float y2 = (float) po.optDouble("y2", -1);
                    int delayMs = clamp(po.optInt("delayMs", 2500), 500, 30000);
                    boolean landscape = po.optBoolean("landscape", false);
                    if (x >= 0f && x <= 1f && y >= 0f && y <= 1f) {
                        if (x2 < 0f || x2 > 1f || y2 < 0f || y2 > 1f) {
                            x2 = -1f;
                            y2 = -1f;
                        }
                        list.add(new TapPoint(x, y, delayMs, landscape, x2, y2));
                    }
                }
                setPoints(pkg, list);
            }
        }

        if (root.has("timings")) {
            JSONObject timingsObj = root.getJSONObject("timings");
            Iterator<String> keys = timingsObj.keys();
            while (keys.hasNext()) {
                String pkg = keys.next();
                JSONObject to = timingsObj.optJSONObject(pkg);
                if (to == null) continue;
                setGameLoadSeconds(pkg, to.has("load") ? clamp(to.optInt("load", 0), 0, 300) : 0);
                setGameScanSeconds(pkg, to.has("scan") ? clamp(to.optInt("scan", 0), 0, 300) : 0);
                if (to.has("resetHour")) setResetHour(pkg, to.optInt("resetHour", 0));
                if (to.has("group")) setGameGroup(pkg, to.optString("group", GROUP_BOTH));
            }
        }
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }

    static List<String> split(String value, String separator) {
        List<String> out = new ArrayList<>();
        for (String s : value.split(separator)) {
            if (!s.trim().isEmpty()) out.add(s.trim());
        }
        return out;
    }
}
