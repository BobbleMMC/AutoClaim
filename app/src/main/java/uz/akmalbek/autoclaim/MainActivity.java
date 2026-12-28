package uz.akmalbek.autoclaim;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int TAB_HOME = 0;
    private static final int TAB_SAFETY = 1;
    private static final int TAB_SETTINGS = 2;
    private static final int TAB_LOGS = 3;

    private Prefs prefs;
    private LinearLayout shell;
    private LinearLayout tabBar;
    private LinearLayout content;
    private int currentTab = TAB_HOME;
    private boolean unlocked;
    private boolean pinDialogShowing;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = new Prefs(this);

        shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(Color.rgb(18, 20, 26));

        int pad = dp(12);
        shell.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets sys = insets.getInsets(WindowInsets.Type.systemBars());
            v.setPadding(pad + sys.left, pad + sys.top, pad + sys.right, pad + sys.bottom);
            return insets;
        });

        TextView header = new TextView(this);
        header.setText("Auto Claim  v2.7");
        header.setTextColor(Color.WHITE);
        header.setTextSize(20);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        header.setPadding(dp(4), dp(4), dp(4), dp(10));
        shell.addView(header);

        tabBar = new LinearLayout(this);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tbLp.bottomMargin = dp(10);
        tabBar.setLayoutParams(tbLp);
        shell.addView(tabBar);

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);
        shell.addView(scroll);

        setContentView(shell);
    }

    @Override
    protected void onResume() {
        super.onResume();
        ClaimService.onStateChanged = () -> runOnUiThread(this::render);
        if (prefs.hasPin() && !unlocked) {
            content.removeAllViews();
            showPinGate();
        } else {
            render();
        }
    }

    private void showPinGate() {
        if (pinDialogShowing) return;
        pinDialogShowing = true;
        EditText pinInput = new EditText(this);
        pinInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        pinInput.setHint("4 xonali PIN");

        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("🔒 Auto Claim — PIN kod")
                .setView(pinInput)
                .setCancelable(false)
                .setPositiveButton("Kirish", null)
                .setNegativeButton("Chiqish", (d, w) -> finish())
                .create();
        dlg.setOnShowListener(di -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (prefs.verifyPin(pinInput.getText().toString().trim())) {
                unlocked = true;
                pinDialogShowing = false;
                dlg.dismiss();
                render();
            } else {
                pinInput.setText("");
                toast("Noto'g'ri PIN kod");
            }
        }));
        dlg.show();
    }

    @Override
    protected void onPause() {
        ClaimService.onStateChanged = null;
        super.onPause();
    }

    private void render() {
        renderTabs();
        content.removeAllViews();
        switch (currentTab) {
            case TAB_HOME:
                renderHome();
                break;
            case TAB_SAFETY:
                renderSafety();
                break;
            case TAB_SETTINGS:
                renderSettings();
                break;
            case TAB_LOGS:
                renderLogs();
                break;
        }
    }

    private void renderTabs() {
        tabBar.removeAllViews();
        String[] titles = {"🏠 Bosh", "🛡️ Xavfsizlik", "⚙️ Sozlama", "📋 Jurnal"};
        for (int i = 0; i < titles.length; i++) {
            final int idx = i;
            Button b = new Button(this);
            b.setText(titles[i]);
            b.setAllCaps(false);
            b.setTextSize(12);
            b.setTextColor(idx == currentTab ? Color.WHITE : Color.rgb(170, 178, 195));
            b.setBackground(pill(idx == currentTab ? Color.rgb(46, 110, 220) : Color.rgb(32, 36, 46), 10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(40), 1f);
            if (i > 0) lp.leftMargin = dp(6);
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> {
                currentTab = idx;
                render();
            });
            tabBar.addView(b);
        }
    }

    // ---------------------------------------------------------------- Tab 0: Home Dashboard

    private void renderHome() {
        boolean ready = ClaimService.instance != null;
        LinearLayout statusCard = card(ready ? Color.rgb(22, 52, 38) : Color.rgb(64, 28, 30));
        statusCard.setOrientation(LinearLayout.HORIZONTAL);
        statusCard.setGravity(Gravity.CENTER_VERTICAL);
        TextView st = new TextView(this);
        st.setText(ready ? "✅ Accessibility xizmati faol" : "❌ Accessibility ruxsati kerak");
        st.setTextColor(Color.WHITE);
        st.setTextSize(15);
        st.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        statusCard.addView(st);
        if (!ready) {
            Button allow = accentButton("Ruxsat", Color.rgb(231, 76, 60),
                    v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
            statusCard.addView(allow);
        }
        content.addView(statusCard);

        // 3-column summary stats strip
        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        stLp.bottomMargin = dp(10);
        stats.setLayoutParams(stLp);
        stats.addView(statBox("O'yinlar", String.valueOf(prefs.games().size()), 0));
        stats.addView(statBox("Bugungi bosish", String.valueOf(prefs.todayTapCount()), dp(8)));
        stats.addView(statBox("Himoya", prefs.checklistDoneCount() + "/7", dp(8)));
        content.addView(stats);

        // Quick mode toggles card
        LinearLayout togglesCard = card(Color.rgb(28, 31, 40));
        CheckBox achBox = new CheckBox(this);
        achBox.setText("🏆 Yutuqlarni (Achievements) ham terish");
        achBox.setTextColor(Color.WHITE);
        achBox.setChecked(prefs.claimAchievements());
        achBox.setOnCheckedChangeListener((b, checked) -> prefs.setClaimAchievements(checked));
        togglesCard.addView(achBox);

        CheckBox smartBox = new CheckBox(this);
        smartBox.setText("⚡ Aqlli kutish (Smart Load)");
        smartBox.setTextColor(Color.WHITE);
        smartBox.setChecked(prefs.smartLoad());
        smartBox.setOnCheckedChangeListener((b, checked) -> prefs.setSmartLoad(checked));
        togglesCard.addView(smartBox);

        CheckBox mailBox = new CheckBox(this);
        mailBox.setText("✉️ Pochta (Mail / Inbox) ni ham tekshirish");
        mailBox.setTextColor(Color.WHITE);
        mailBox.setChecked(prefs.claimMail());
        mailBox.setOnCheckedChangeListener((b, checked) -> prefs.setClaimMail(checked));
        togglesCard.addView(mailBox);

        CheckBox dismissBox = new CheckBox(this);
        dismissBox.setText("✕ Popup / reklama oynalarini avtomatik yopish");
        dismissBox.setTextColor(Color.WHITE);
        dismissBox.setChecked(prefs.autoDismiss());
        dismissBox.setOnCheckedChangeListener((b, checked) -> prefs.setAutoDismiss(checked));
        togglesCard.addView(dismissBox);

        CheckBox redDotBox = new CheckBox(this);
        redDotBox.setText("🔴 Qizil nuqta (Badge) aniqlagich (beta)");
        redDotBox.setTextColor(Color.WHITE);
        redDotBox.setChecked(prefs.redDotDetector());
        redDotBox.setOnCheckedChangeListener((b, checked) -> prefs.setRedDotDetector(checked));
        togglesCard.addView(redDotBox);
        content.addView(togglesCard);

        // Profile selector strip
        LinearLayout profiles = new LinearLayout(this);
        profiles.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams prLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        prLp.bottomMargin = dp(10);
        profiles.setLayoutParams(prLp);
        String[][] pDefs = {
                {Prefs.PROFILE_ALL, "Barchasi"},
                {Prefs.PROFILE_MORNING, "🌅 Ertalab"},
                {Prefs.PROFILE_EVENING, "🌙 Kechki"},
                {Prefs.PROFILE_SAFE, "🛡️ Xavfsiz"}
        };
        String curProf = prefs.activeProfile();
        for (int i = 0; i < pDefs.length; i++) {
            final String pKey = pDefs[i][0];
            boolean sel = pKey.equals(curProf);
            Button pb = new Button(this);
            pb.setText(pDefs[i][1]);
            pb.setAllCaps(false);
            pb.setTextSize(11);
            pb.setTextColor(sel ? Color.WHITE : Color.rgb(170, 178, 195));
            pb.setBackground(pill(sel ? Color.rgb(46, 110, 220) : Color.rgb(32, 36, 46), 8));
            LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(0, dp(36), 1f);
            if (i > 0) pLp.leftMargin = dp(5);
            pb.setLayoutParams(pLp);
            pb.setOnClickListener(v -> {
                prefs.setActiveProfile(pKey);
                render();
            });
            profiles.addView(pb);
        }
        content.addView(profiles);

        // Primary action row
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        actLp.bottomMargin = dp(10);
        actions.setLayoutParams(actLp);

        Button startBtn = accentButton("▶ BOSHLASH", Color.rgb(39, 174, 96), v -> startSession(false));
        startBtn.setLayoutParams(new LinearLayout.LayoutParams(0, dp(48), 1f));
        Button dryBtn = accentButton("🔍 SINOV (Dry Run)", Color.rgb(41, 128, 185), v -> startSession(true));
        LinearLayout.LayoutParams dryLp = new LinearLayout.LayoutParams(0, dp(48), 1f);
        dryLp.leftMargin = dp(8);
        dryBtn.setLayoutParams(dryLp);
        actions.addView(startBtn);
        actions.addView(dryBtn);
        content.addView(actions);

        Button pickBtn = accentButton("+ O'yinlarni tanlash", Color.rgb(52, 58, 74), v -> chooseGames());
        LinearLayout.LayoutParams pickLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(44));
        pickLp.bottomMargin = dp(12);
        pickBtn.setLayoutParams(pickLp);
        content.addView(pickBtn);

        TextView listTitle = new TextView(this);
        listTitle.setText("Tanlangan o'yinlar (bosib sozlang, ↑/↓ bilan tartiblang):");
        listTitle.setTextColor(Color.rgb(190, 198, 212));
        listTitle.setTextSize(13);
        listTitle.setPadding(dp(2), 0, 0, dp(6));
        content.addView(listTitle);

        List<String> games = prefs.games();
        if (games.isEmpty()) {
            LinearLayout empty = card(Color.rgb(28, 31, 40));
            TextView tv = new TextView(this);
            tv.setText("Hozircha o'yin tanlanmagan. Yuqoridagi tugma orqali o'yin qo'shing.");
            tv.setTextColor(Color.rgb(160, 168, 182));
            empty.addView(tv);
            content.addView(empty);
            return;
        }
        for (int i = 0; i < games.size(); i++) {
            content.addView(gameCard(games, i));
        }
    }

    private LinearLayout statBox(String label, String value, int leftMargin) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setBackground(pill(Color.rgb(28, 31, 40), 12));
        box.setPadding(dp(8), dp(10), dp(8), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = leftMargin;
        box.setLayoutParams(lp);

        TextView v = new TextView(this);
        v.setText(value);
        v.setTextColor(Color.WHITE);
        v.setTextSize(18);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(v);

        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(Color.rgb(160, 168, 182));
        l.setTextSize(11);
        box.addView(l);
        return box;
    }

    private View gameCard(List<String> games, int idx) {
        String pkg = games.get(idx);
        RiskGuard.RiskInfo risk = RiskGuard.assess(pkg);
        LinearLayout card = card(risk.highRisk ? Color.rgb(46, 30, 34) : Color.rgb(28, 31, 40));
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);

        ImageView icon = new ImageView(this);
        int iconSize = dp(36);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
        iconLp.rightMargin = dp(10);
        icon.setLayoutParams(iconLp);
        Drawable d = appIcon(pkg);
        if (d != null) icon.setImageDrawable(d);
        card.addView(icon);

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        info.setOnClickListener(v -> gameMenu(pkg));

        TextView title = new TextView(this);
        title.setText(appName(pkg));
        title.setTextColor(Color.WHITE);
        title.setTextSize(15);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        info.addView(title);

        StringBuilder sub = new StringBuilder();
        sub.append(prefs.points(pkg).size()).append(" nuqta");
        int cl = prefs.rawLoadSeconds(pkg);
        int cs = prefs.rawScanSeconds(pkg);
        if (cl > 0 || cs > 0) {
            sub.append(" • ").append(cl > 0 ? cl + "s" : "-").append("/").append(cs > 0 ? cs + "s" : "-");
        }
        int rh = prefs.resetHour(pkg);
        if (rh > 0) {
            sub.append(String.format(Locale.ROOT, " • Reset %02d:00", rh));
        }
        String grp = prefs.gameGroup(pkg);
        if (Prefs.GROUP_MORNING.equals(grp)) sub.append(" • 🌅");
        else if (Prefs.GROUP_EVENING.equals(grp)) sub.append(" • 🌙");
        if (prefs.isClaimedToday(pkg)) {
            String left = ServerReset.formatCountdown(ServerReset.millisUntilNextReset(rh));
            sub.append(" • ✓ Olindi (⏳ ").append(left).append(")");
        }
        int stCount = prefs.streak(pkg);
        if (stCount > 0) {
            sub.append(" • 🔥 ").append(stCount).append(" kun");
        }
        TextView subtitle = new TextView(this);
        subtitle.setText(sub.toString());
        subtitle.setTextColor(Color.rgb(170, 178, 195));
        subtitle.setTextSize(12);
        info.addView(subtitle);

        if (risk.highRisk) {
            TextView badge = new TextView(this);
            badge.setText("⚠️ Yuqori ban xavfi: " + risk.label);
            badge.setTextColor(Color.rgb(255, 180, 90));
            badge.setTextSize(11);
            info.addView(badge);
        }
        card.addView(info);

        Button up = smallButton("↑", idx > 0, v -> moveGame(games, idx, idx - 1));
        Button down = smallButton("↓", idx < games.size() - 1, v -> moveGame(games, idx, idx + 1));
        card.addView(up);
        card.addView(down);
        return card;
    }

    // ---------------------------------------------------------------- Tab 1: Anti-Ban Safety Center

    private void renderSafety() {
        int score = prefs.checklistDoneCount();
        LinearLayout banner = card(score >= 6 ? Color.rgb(22, 52, 38) : Color.rgb(58, 44, 24));
        TextView sc = new TextView(this);
        sc.setText("🛡️ Himoya darajasi: " + score + " / 7");
        sc.setTextColor(Color.WHITE);
        sc.setTextSize(17);
        sc.setTypeface(Typeface.DEFAULT_BOLD);
        banner.addView(sc);
        TextView hint = new TextView(this);
        hint.setText("Bandan saqlanish uchun barcha himoya choralarini faollashtiring va checklistni tekshiring.");
        hint.setTextColor(Color.rgb(210, 216, 226));
        hint.setTextSize(12);
        banner.addView(hint);
        content.addView(banner);

        // Active protection switches
        LinearLayout swCard = card(Color.rgb(28, 31, 40));
        TextView swTitle = new TextView(this);
        swTitle.setText("Faol himoya mexanizmlari");
        swTitle.setTextColor(Color.WHITE);
        swTitle.setTextSize(15);
        swTitle.setTypeface(Typeface.DEFAULT_BOLD);
        swTitle.setPadding(0, 0, 0, dp(6));
        swCard.addView(swTitle);

        swCard.addView(safetySwitch("Insoniy tasodifiylik (Jitter)",
                "Koordinata (±10px) va kutish vaqtlarini randomizatsiya qilish",
                prefs.humanJitter(), (btn, checked) -> {
                    prefs.setHumanJitter(checked);
                    render();
                }));
        swCard.addView(safetySwitch("Kuniga 1 marta cheklovi",
                "Bugun mukofoti olingan o'yinni qayta ochmaslik",
                prefs.oncePerDay(), (btn, checked) -> {
                    prefs.setOncePerDay(checked);
                    render();
                }));
        swCard.addView(safetySwitch("Xarid / Gacha / Do'kon qalqoni",
                "Shop, summon, pull, buy va narx tugmalarini qat'iy bloklash",
                prefs.strictPurchaseShield(), (btn, checked) -> {
                    prefs.setStrictPurchaseShield(checked);
                    render();
                }));
        swCard.addView(safetySwitch("🔀 Tasodifiy navbat (Shuffle Queue)",
                "O'yinlarni har kuni har xil ketma-ketlikda ochish",
                prefs.shuffleQueue(), (btn, checked) -> prefs.setShuffleQueue(checked)));
        swCard.addView(safetySwitch("📳 Sessiya tugaganda vibratsiya",
                "Barcha o'yinlar tugaganda qisqa tebranish signali berish",
                prefs.vibrateOnFinish(), (btn, checked) -> prefs.setVibrateOnFinish(checked)));

        Button pinBtn = accentButton(
                prefs.hasPin() ? "🔒 Ilova PIN kodi (Yoqilgan)" : "🔒 Ilova PIN kodi o'rnatish",
                Color.rgb(52, 73, 94), v -> managePin());
        LinearLayout.LayoutParams pinLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(42));
        pinLp.topMargin = dp(6);
        pinBtn.setLayoutParams(pinLp);
        swCard.addView(pinBtn);
        content.addView(swCard);

        // Play Protect & Android Permissions helper card
        LinearLayout ppCard = card(Color.rgb(28, 31, 40));
        TextView ppTitle = new TextView(this);
        ppTitle.setText("🛡️ Play Protect va Android ruxsatlari");
        ppTitle.setTextColor(Color.WHITE);
        ppTitle.setTextSize(15);
        ppTitle.setTypeface(Typeface.DEFAULT_BOLD);
        ppCard.addView(ppTitle);

        TextView ppDesc = new TextView(this);
        ppDesc.setText("Ilovada INTERNET ruxsati olib tashlangan (ma'lumot telefondan chiqmaydi). "
                + "Android 13+ da cheklangan sozlamalarga ruxsat berish va 3 oylik avtomatik "
                + "ruxsat o'chishini oldini olish uchun ilova sozlamalarini oching.");
        ppDesc.setTextColor(Color.rgb(175, 185, 200));
        ppDesc.setTextSize(12);
        ppDesc.setPadding(0, dp(4), 0, dp(8));
        ppCard.addView(ppDesc);

        Button appSettingsBtn = accentButton("⚙️ Ilova sozlamalarini ochish",
                Color.rgb(46, 110, 220), v -> openAppSettings());
        appSettingsBtn.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(42)));
        ppCard.addView(appSettingsBtn);

        Button ppGuideBtn = accentButton("📖 Play Protect va o'rnatish yo'riqnomasi",
                Color.rgb(52, 73, 94), v -> showPlayProtectGuide());
        LinearLayout.LayoutParams pgLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(42));
        pgLp.topMargin = dp(6);
        ppGuideBtn.setLayoutParams(pgLp);
        ppCard.addView(ppGuideBtn);
        content.addView(ppCard);

        // 7-item interactive Anti-Ban Checklist
        LinearLayout clCard = card(Color.rgb(28, 31, 40));
        TextView clTitle = new TextView(this);
        clTitle.setText("Bandan himoya Checklist (7 band)");
        clTitle.setTextColor(Color.WHITE);
        clTitle.setTextSize(15);
        clTitle.setTypeface(Typeface.DEFAULT_BOLD);
        clTitle.setPadding(0, 0, 0, dp(6));
        clCard.addView(clTitle);

        for (RiskGuard.ChecklistItem item : RiskGuard.checklistItems()) {
            CheckBox cb = new CheckBox(this);
            cb.setText(item.title + (item.autoSynced ? " (avto)" : ""));
            cb.setTextColor(Color.WHITE);
            cb.setChecked(prefs.isChecklistDone(item.id));
            cb.setEnabled(!item.autoSynced);
            cb.setOnCheckedChangeListener((b, isChecked) -> {
                prefs.setChecklistDone(item.id, isChecked);
                render();
            });
            clCard.addView(cb);

            TextView desc = new TextView(this);
            desc.setText(item.description);
            desc.setTextColor(Color.rgb(160, 168, 182));
            desc.setTextSize(11);
            desc.setPadding(dp(32), 0, 0, dp(8));
            clCard.addView(desc);
        }
        content.addView(clCard);

        // High-risk games currently selected
        List<String> risky = selectedHighRiskGames();
        if (!risky.isEmpty()) {
            LinearLayout rCard = card(Color.rgb(58, 28, 32));
            TextView rTitle = new TextView(this);
            rTitle.setText("⚠️ Ro'yxatdagi yuqori xavfli o'yinlar (" + risky.size() + ")");
            rTitle.setTextColor(Color.rgb(255, 190, 110));
            rTitle.setTextSize(14);
            rTitle.setTypeface(Typeface.DEFAULT_BOLD);
            rCard.addView(rTitle);

            for (String pkg : risky) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, dp(6), 0, dp(2));
                TextView name = new TextView(this);
                name.setText(appName(pkg) + " (" + RiskGuard.assess(pkg).label + ")");
                name.setTextColor(Color.WHITE);
                name.setTextSize(12);
                name.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(name);

                Button remove = accentButton("Olib tashlash", Color.rgb(192, 57, 43), v -> {
                    List<String> updated = new ArrayList<>(prefs.games());
                    updated.remove(pkg);
                    prefs.setGames(updated);
                    render();
                    toast("O'yin ro'yxatdan olib tashlandi");
                });
                row.addView(remove);
                rCard.addView(row);
            }
            content.addView(rCard);
        }
    }

    private View safetySwitch(String title, String desc, boolean checked,
                              android.widget.CompoundButton.OnCheckedChangeListener listener) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(0, dp(4), 0, dp(6));

        Switch sw = new Switch(this);
        sw.setText(title);
        sw.setTextColor(Color.WHITE);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener(listener);
        wrap.addView(sw);

        TextView d = new TextView(this);
        d.setText(desc);
        d.setTextColor(Color.rgb(160, 168, 182));
        d.setTextSize(11);
        wrap.addView(d);
        return wrap;
    }

    // ---------------------------------------------------------------- Tab 2: Settings & Backup

    private void renderSettings() {
        LinearLayout form = card(Color.rgb(28, 31, 40));
        EditText keywords = field(form, "Kunlik mukofot so'zlari (vergul bilan)", prefs.keywords(), false);
        EditText achKeywords = field(form, "Yutuq / Topshiriq so'zlari (vergul bilan)", prefs.achievementKeywords(), false);
        EditText mailKeywords = field(form, "Pochta (Mail/Inbox) so'zlari (vergul bilan)", prefs.mailKeywords(), false);
        EditText dismissKeywords = field(form, "Popup yopish so'zlari (vergul bilan)", prefs.dismissKeywords(), false);
        EditText blocked = field(form, "Taqiqlangan so'zlar", prefs.blocked(), false);
        EditText load = field(form, "O'yin yuklanishini kutish (soniya)",
                String.valueOf(prefs.loadSeconds()), true);
        EditText scan = field(form, "Tugma qidirish vaqti (soniya)",
                String.valueOf(prefs.scanSeconds()), true);

        Button save = accentButton("Saqlash", Color.rgb(39, 174, 96), v -> {
            prefs.setWords(keywords.getText().toString(), blocked.getText().toString());
            prefs.setAchievementKeywords(achKeywords.getText().toString());
            prefs.setMailKeywords(mailKeywords.getText().toString());
            prefs.setDismissKeywords(dismissKeywords.getText().toString());
            prefs.setTimes(number(load, 20, 5, 300), number(scan, 30, 5, 300));
            toast("Sozlamalar saqlandi");
        });
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(44));
        sLp.topMargin = dp(8);
        save.setLayoutParams(sLp);
        form.addView(save);
        content.addView(form);

        LinearLayout reminderCard = card(Color.rgb(28, 31, 40));
        TextView rt = new TextView(this);
        rt.setText("🔔 Kunlik Eslatma");
        rt.setTextColor(Color.WHITE);
        rt.setTextSize(15);
        rt.setTypeface(Typeface.DEFAULT_BOLD);
        reminderCard.addView(rt);

        Switch remSw = new Switch(this);
        remSw.setText("Har kuni belgilangan vaqtda eslatish");
        remSw.setTextColor(Color.WHITE);
        remSw.setChecked(prefs.reminderEnabled());
        remSw.setOnCheckedChangeListener((b, checked) -> {
            if (checked && Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
            prefs.setReminderEnabled(checked);
            ReminderReceiver.schedule(this, checked, prefs.reminderHour(), prefs.reminderMinute());
        });
        reminderCard.addView(remSw);

        String timeLabel = String.format(Locale.ROOT, "Vaqtni tanlash (%02d:%02d)",
                prefs.reminderHour(), prefs.reminderMinute());
        Button timeBtn = accentButton(timeLabel, Color.rgb(52, 73, 94), v ->
                new TimePickerDialog(this, (tp, h, m) -> {
                    prefs.setReminderTime(h, m);
                    if (prefs.reminderEnabled()) {
                        ReminderReceiver.schedule(this, true, h, m);
                    }
                    render();
                }, prefs.reminderHour(), prefs.reminderMinute(), true).show());
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(42));
        tLp.topMargin = dp(6);
        timeBtn.setLayoutParams(tLp);
        reminderCard.addView(timeBtn);
        content.addView(reminderCard);

        LinearLayout backup = card(Color.rgb(28, 31, 40));
        TextView bt = new TextView(this);
        bt.setText("💾 Backup (JSON)");
        bt.setTextColor(Color.WHITE);
        bt.setTextSize(15);
        bt.setTypeface(Typeface.DEFAULT_BOLD);
        bt.setPadding(0, 0, 0, dp(8));
        backup.addView(bt);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button exp = accentButton("Eksport (nusxalash)", Color.rgb(46, 110, 220), v -> {
            String json = prefs.exportJson();
            ClipboardManager cm = getSystemService(ClipboardManager.class);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("AutoClaimBackup", json));
            toast("Sozlamalar buferga nusxalandi");
        });
        exp.setLayoutParams(new LinearLayout.LayoutParams(0, dp(42), 1f));
        Button imp = accentButton("Import (JSON)", Color.rgb(142, 68, 173), v -> showImportDialog());
        LinearLayout.LayoutParams impLp = new LinearLayout.LayoutParams(0, dp(42), 1f);
        impLp.leftMargin = dp(8);
        imp.setLayoutParams(impLp);
        row.addView(exp);
        row.addView(imp);
        backup.addView(row);
        content.addView(backup);
    }

    // ---------------------------------------------------------------- Tab 3: Logs, Chart & Snapshots

    private void renderLogs() {
        // 7-day tap history bar chart
        LinearLayout chartCard = card(Color.rgb(28, 31, 40));
        TextView ct = new TextView(this);
        ct.setText("📊 7-kunlik statistika  •  Eng uzun streak: 🔥 " + prefs.bestStreak() + " kun");
        ct.setTextColor(Color.WHITE);
        ct.setTextSize(13);
        ct.setTypeface(Typeface.DEFAULT_BOLD);
        ct.setPadding(0, 0, 0, dp(8));
        chartCard.addView(ct);

        int[] counts = prefs.last7DaysTaps();
        String[] labels = prefs.last7DaysLabels();
        int max = 1;
        for (int c : counts) max = Math.max(max, c);

        LinearLayout barsRow = new LinearLayout(this);
        barsRow.setOrientation(LinearLayout.HORIZONTAL);
        barsRow.setGravity(Gravity.BOTTOM);
        for (int i = 0; i < 7; i++) {
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, dp(86), 1f));

            TextView val = new TextView(this);
            val.setText(counts[i] > 0 ? String.valueOf(counts[i]) : "");
            val.setTextColor(Color.rgb(190, 200, 215));
            val.setTextSize(10);
            col.addView(val);

            View bar = new View(this);
            int barH = Math.max(dp(4), Math.round((counts[i] / (float) max) * dp(48)));
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(dp(18), barH);
            bLp.topMargin = dp(2);
            bLp.bottomMargin = dp(4);
            bar.setLayoutParams(bLp);
            bar.setBackground(pill(counts[i] > 0 ? Color.rgb(46, 204, 113) : Color.rgb(52, 58, 72), 4));
            col.addView(bar);

            TextView lbl = new TextView(this);
            lbl.setText(labels[i]);
            lbl.setTextColor(Color.rgb(150, 160, 175));
            lbl.setTextSize(10);
            col.addView(lbl);

            barsRow.addView(col);
        }
        chartCard.addView(barsRow);
        content.addView(chartCard);

        // Dry-Run snapshots card
        File[] snaps = snapshotFiles();
        LinearLayout snapCard = card(Color.rgb(28, 31, 40));
        CheckBox snapCb = new CheckBox(this);
        snapCb.setText("Dry Run skrinshotlarini saqlash (oxirgi 5 ta)");
        snapCb.setTextColor(Color.WHITE);
        snapCb.setChecked(prefs.saveDryRunSnapshots());
        snapCb.setOnCheckedChangeListener((b, c) -> prefs.setSaveDryRunSnapshots(c));
        snapCard.addView(snapCb);

        Button viewSnaps = accentButton("📸 Sinov skrinshotlari (" + snaps.length + ")",
                Color.rgb(41, 128, 185), v -> showSnapshotsDialog());
        LinearLayout.LayoutParams vsLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(40));
        vsLp.topMargin = dp(6);
        viewSnaps.setLayoutParams(vsLp);
        snapCard.addView(viewSnaps);
        content.addView(snapCard);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bLp.bottomMargin = dp(8);
        bar.setLayoutParams(bLp);

        Button copy = accentButton("Nusxalash", Color.rgb(46, 110, 220), v -> {
            ClipboardManager cm = getSystemService(ClipboardManager.class);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("AutoClaimLogs", String.join("\n", prefs.logs())));
            }
            toast("Jurnal nusxalandi");
        });
        copy.setLayoutParams(new LinearLayout.LayoutParams(0, dp(40), 1f));

        Button clear = accentButton("Tozalash", Color.rgb(192, 57, 43), v -> {
            prefs.clearLogs();
            render();
            toast("Jurnal tozalandi");
        });
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, dp(40), 1f);
        cLp.leftMargin = dp(8);
        clear.setLayoutParams(cLp);
        bar.addView(copy);
        bar.addView(clear);
        content.addView(bar);

        LinearLayout logCard = card(Color.rgb(22, 24, 30));
        List<String> lines = prefs.logs();
        TextView tv = new TextView(this);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setTextSize(12);
        tv.setTextColor(Color.rgb(210, 220, 230));
        tv.setText(lines.isEmpty() ? "Jurnal bo'sh." : String.join("\n", lines));
        logCard.addView(tv);
        content.addView(logCard);
    }

    // ---------------------------------------------------------------- Actions & Dialogs

    private void startSession(boolean dryRun) {
        List<String> games = prefs.activeGames();
        if (games.isEmpty()) {
            toast("Bu profilda o'yin yo'q");
            return;
        }
        if (ClaimService.instance == null) {
            toast("Avval ruxsat bering");
            return;
        }
        if (dryRun) {
            ClaimService.instance.start(games, true);
            return;
        }
        List<String> risky = new ArrayList<>();
        for (String pkg : games) {
            if (RiskGuard.isHighRisk(pkg)) risky.add(pkg);
        }
        if (risky.isEmpty()) {
            ClaimService.instance.start(games, false);
            return;
        }
        StringBuilder sb = new StringBuilder("Quyidagi o'yinlarda qattiq anti-cheat mavjud va ban xavfi bor:\n\n");
        for (String pkg : risky) {
            sb.append("• ").append(appName(pkg)).append(" (").append(RiskGuard.assess(pkg).label).append(")\n");
        }
        sb.append("\nDavom etishdan oldin Dry Run (Sinov) bilan tekshirish tavsiya etiladi.");
        new AlertDialog.Builder(this)
                .setTitle("⚠️ Ban Xavfi Ogohlantirishi")
                .setMessage(sb.toString())
                .setPositiveButton("Baribir boshlash", (d, w) -> ClaimService.instance.start(games, false))
                .setNegativeButton("Bekor", null)
                .show();
    }

    private void chooseGames() {
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = getPackageManager().queryIntentActivities(launcher, 0);
        apps.sort((a, b) -> a.loadLabel(getPackageManager()).toString()
                .compareToIgnoreCase(b.loadLabel(getPackageManager()).toString()));

        List<String> packages = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (ResolveInfo app : apps) {
            String pkg = app.activityInfo.packageName;
            if (pkg.equals(getPackageName()) || packages.contains(pkg)) continue;
            packages.add(pkg);
            String label = app.loadLabel(getPackageManager()).toString();
            if (RiskGuard.isHighRisk(pkg)) label = "⚠️ " + label;
            names.add(label);
        }

        List<String> selected = prefs.games();
        boolean[] checked = new boolean[packages.size()];
        for (int i = 0; i < checked.length; i++) checked[i] = selected.contains(packages.get(i));

        new AlertDialog.Builder(this)
                .setTitle("O'yinlar")
                .setMultiChoiceItems(names.toArray(new String[0]), checked, (dialog, which, isChecked) -> {
                    checked[which] = isChecked;
                    if (isChecked) {
                        String pkg = packages.get(which);
                        RiskGuard.RiskInfo risk = RiskGuard.assess(pkg);
                        if (risk.highRisk) {
                            new AlertDialog.Builder(this)
                                    .setTitle("⚠️ BAN XAVFI — " + appName(pkg))
                                    .setMessage(risk.label + "\n\n" + risk.reason
                                            + "\n\nUshbu o'yinga avtomatlashtirish ruxsati berish akkaunt bloklanishiga olib kelishi mumkin.")
                                    .setPositiveButton("Baribir qo'shish", null)
                                    .setNegativeButton("Bekor qilish", (wd, ww) -> {
                                        checked[which] = false;
                                        ((AlertDialog) dialog).getListView().setItemChecked(which, false);
                                    })
                                    .setCancelable(false)
                                    .show();
                        }
                    }
                })
                .setPositiveButton("Saqlash", (dialog, which) -> {
                    List<String> result = new ArrayList<>();
                    for (String existing : selected) {
                        int idx = packages.indexOf(existing);
                        if (idx >= 0 && checked[idx]) result.add(existing);
                    }
                    for (int i = 0; i < checked.length; i++) {
                        if (checked[i] && !result.contains(packages.get(i))) {
                            result.add(packages.get(i));
                        }
                    }
                    prefs.setGames(result);
                    render();
                })
                .setNegativeButton("Bekor", null)
                .show();
    }

    private void gameMenu(String pkg) {
        new AlertDialog.Builder(this)
                .setTitle(appName(pkg))
                .setItems(new String[]{
                        "Nuqtalarni yozib olish",
                        "Nuqtalarni ko'rish / o'chirish",
                        "Shu o'yin vaqtlarini sozlash",
                        "Server reset soati va guruh",
                        "Bugungi holatni tiklash (qayta ochish)",
                        "Faqat shu o'yinni sinash (Real)",
                        "Faqat shu o'yinni sinash (Dry Run)"
                }, (dialog, which) -> {
                    if (which == 1) {
                        managePoints(pkg);
                    } else if (which == 2) {
                        editGameTimings(pkg);
                    } else if (which == 3) {
                        editResetAndGroup(pkg);
                    } else if (which == 4) {
                        prefs.clearClaimedToday(pkg);
                        render();
                        toast("Bugungi belgi olib tashlandi");
                    } else if (ClaimService.instance == null) {
                        toast("Avval ruxsat bering");
                    } else if (which == 0) {
                        ClaimService.instance.record(pkg);
                    } else if (which == 5) {
                        ClaimService.instance.start(Collections.singletonList(pkg), false);
                    } else {
                        ClaimService.instance.start(Collections.singletonList(pkg), true);
                    }
                })
                .show();
    }

    private void editResetAndGroup(String pkg) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), 0);

        EditText hourInput = field(box, "Server reset soati (0-23, masalan 5)",
                String.valueOf(prefs.resetHour(pkg)), true);

        TextView gt = new TextView(this);
        gt.setText("Profil guruhi");
        gt.setTextColor(Color.rgb(190, 198, 212));
        gt.setTextSize(12);
        gt.setPadding(0, dp(8), 0, dp(4));
        box.addView(gt);

        android.widget.RadioGroup rg = new android.widget.RadioGroup(this);
        String[] gVals = {Prefs.GROUP_BOTH, Prefs.GROUP_MORNING, Prefs.GROUP_EVENING};
        String[] gNames = {"Har doim (Ertalab va Kechki)", "Faqat 🌅 Ertalab", "Faqat 🌙 Kechki"};
        String curG = prefs.gameGroup(pkg);
        for (int i = 0; i < gVals.length; i++) {
            android.widget.RadioButton rb = new android.widget.RadioButton(this);
            rb.setId(1000 + i);
            rb.setText(gNames[i]);
            rb.setChecked(gVals[i].equals(curG));
            rg.addView(rb);
        }
        box.addView(rg);

        new AlertDialog.Builder(this)
                .setTitle(appName(pkg) + " — Reset & Guruh")
                .setView(box)
                .setPositiveButton("Saqlash", (d, w) -> {
                    prefs.setResetHour(pkg, number(hourInput, 0, 0, 23));
                    int checkedId = rg.getCheckedRadioButtonId();
                    int idx = checkedId - 1000;
                    if (idx >= 0 && idx < gVals.length) {
                        prefs.setGameGroup(pkg, gVals[idx]);
                    }
                    render();
                })
                .setNegativeButton("Bekor", null)
                .show();
    }

    private void managePoints(String pkg) {
        List<Prefs.TapPoint> pts = prefs.points(pkg);
        if (pts.isEmpty()) {
            toast("Saqlangan nuqtalar yo'q");
            return;
        }
        String[] labels = new String[pts.size()];
        for (int i = 0; i < pts.size(); i++) {
            Prefs.TapPoint p = pts.get(i);
            String kind = p.isSwipe() ? "Surish" : "Bosish";
            labels[i] = String.format(Locale.ROOT, "#%d [%s] (%d%%, %d%%, %.1fs, %s)  — o'chirish",
                    i + 1, kind, Math.round(p.x * 100), Math.round(p.y * 100),
                    p.delayMs / 1000f, p.landscape ? "L" : "P");
        }
        new AlertDialog.Builder(this)
                .setTitle(appName(pkg) + " nuqtalari")
                .setItems(labels, (d, which) -> {
                    List<Prefs.TapPoint> updated = new ArrayList<>(pts);
                    updated.remove(which);
                    prefs.setPoints(pkg, updated);
                    render();
                    toast("Nuqta o'chirildi");
                })
                .setPositiveButton("Yopish", null)
                .setNegativeButton("Hammasini o'chirish", (d, w) -> {
                    prefs.setPoints(pkg, new ArrayList<>());
                    render();
                })
                .show();
    }

    private void editGameTimings(String pkg) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), 0);
        EditText load = field(box, "Yuklanish kutish (soniya, 0 = umumiy)",
                String.valueOf(prefs.rawLoadSeconds(pkg)), true);
        EditText scan = field(box, "Tugma qidirish (soniya, 0 = umumiy)",
                String.valueOf(prefs.rawScanSeconds(pkg)), true);

        new AlertDialog.Builder(this)
                .setTitle(appName(pkg) + " vaqtlari")
                .setView(box)
                .setPositiveButton("Saqlash", (d, w) -> {
                    prefs.setGameLoadSeconds(pkg, number(load, 0, 0, 300));
                    prefs.setGameScanSeconds(pkg, number(scan, 0, 0, 300));
                    render();
                })
                .setNegativeButton("Bekor", null)
                .show();
    }

    private void openAppSettings() {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", getPackageName(), null));
        startActivity(intent);
    }

    private void showPlayProtectGuide() {
        String guide = "1. Imzolangan Release APK:\n"
                + "GitHub Secrets orqali doimiy keystore bilan imzolangan Release APK "
                + "(AutoClaim-release-apk) Debug APK'ga qaraganda Play Protect tomonidan ancha ishonchli qabul qilinadi.\n\n"
                + "2. Kompyuterdan o'rnatish (adb):\n"
                + "\"adb install app-release.apk\" bilan o'rnatilsa Android 13+ cheklangan sozlamalar bloki tushmaydi.\n\n"
                + "3. \"Noma'lum ilova\" ogohlantirishi chiqsa:\n"
                + "Ilova INTERNET ruxsatisiz va ochiq kodli — \"Batafsil → Baribir o'rnatish\" yoki \"Ilovani skanerlash\" ni tanlang.\n\n"
                + "4. Ruxsatlar o'chib ketmasligi uchun:\n"
                + "\"Ilova sozlamalarini ochish\" → \"Foydalanilmaganda ruxsatlarni olib tashlash\" ni o'chirib qo'ying.";
        new AlertDialog.Builder(this)
                .setTitle("Play Protect va O'rnatish")
                .setMessage(guide)
                .setPositiveButton("Tushunarli", null)
                .show();
    }

    private void managePin() {
        if (!prefs.hasPin()) {
            promptNewPin();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Ilova PIN kodi")
                .setItems(new String[]{"PIN ni o'zgartirish", "PIN ni o'chirish"}, (d, which) -> {
                    if (which == 0) {
                        promptNewPin();
                    } else {
                        prefs.clearPin();
                        unlocked = true;
                        render();
                        toast("PIN kod o'chirildi");
                    }
                })
                .show();
    }

    private void promptNewPin() {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setHint("Kamida 4 ta raqam");
        new AlertDialog.Builder(this)
                .setTitle("Yangi PIN kod")
                .setView(input)
                .setPositiveButton("Saqlash", (d, w) -> {
                    String pin = input.getText().toString().trim();
                    if (pin.length() < 4) {
                        toast("PIN kamida 4 ta raqam bo'lishi kerak");
                        return;
                    }
                    prefs.setPin(pin);
                    unlocked = true;
                    render();
                    toast("PIN kod o'rnatildi");
                })
                .setNegativeButton("Bekor", null)
                .show();
    }

    private File[] snapshotFiles() {
        File dir = new File(getFilesDir(), "snapshots");
        File[] files = dir.listFiles((d, name) -> name.endsWith(".jpg"));
        if (files == null) return new File[0];
        Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
        return files;
    }

    private void showSnapshotsDialog() {
        File[] files = snapshotFiles();
        if (files.length == 0) {
            toast("Saqlangan sinov skrinshotlari yo'q");
            return;
        }
        int[] idx = {0};
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(dp(12), dp(8), dp(12), dp(8));

        TextView info = new TextView(this);
        info.setGravity(Gravity.CENTER);
        info.setPadding(0, 0, 0, dp(6));
        wrap.addView(info);

        ImageView iv = new ImageView(this);
        iv.setAdjustViewBounds(true);
        iv.setMaxHeight(dp(420));
        wrap.addView(iv);

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setPadding(0, dp(8), 0, 0);
        Button prev = new Button(this);
        prev.setText("◀ Oldingi");
        prev.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Button next = new Button(this);
        next.setText("Keyingi ▶");
        next.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        nav.addView(prev);
        nav.addView(next);
        wrap.addView(nav);

        Runnable showCurrent = () -> {
            File f = files[idx[0]];
            info.setText((idx[0] + 1) + " / " + files.length + " • " + f.getName());
            Bitmap bmp = BitmapFactory.decodeFile(f.getAbsolutePath());
            iv.setImageBitmap(bmp);
            prev.setEnabled(idx[0] > 0);
            next.setEnabled(idx[0] < files.length - 1);
        };
        prev.setOnClickListener(v -> {
            if (idx[0] > 0) {
                idx[0]--;
                showCurrent.run();
            }
        });
        next.setOnClickListener(v -> {
            if (idx[0] < files.length - 1) {
                idx[0]++;
                showCurrent.run();
            }
        });
        showCurrent.run();

        new AlertDialog.Builder(this)
                .setTitle("Sinov skrinshotlari")
                .setView(wrap)
                .setPositiveButton("Yopish", null)
                .setNegativeButton("Hammasini o'chirish", (d, w) -> {
                    for (File f : files) {
                        //noinspection ResultOfMethodCallIgnored
                        f.delete();
                    }
                    render();
                    toast("Skrinshotlar o'chirildi");
                })
                .show();
    }

    private void showImportDialog() {
        EditText input = new EditText(this);
        input.setHint("JSON matnini shu yerga qo'ying");
        input.setMinLines(4);
        new AlertDialog.Builder(this)
                .setTitle("JSON Import")
                .setView(input)
                .setPositiveButton("Tiklash", (dd, ww) -> {
                    try {
                        prefs.importJson(input.getText().toString().trim());
                        render();
                        toast("Sozlamalar tiklandi");
                    } catch (JSONException e) {
                        toast("Xato JSON formati");
                    }
                })
                .setNegativeButton("Bekor", null)
                .show();
    }

    private void moveGame(List<String> games, int from, int to) {
        List<String> updated = new ArrayList<>(games);
        Collections.swap(updated, from, to);
        prefs.setGames(updated);
        render();
    }

    private List<String> selectedHighRiskGames() {
        List<String> out = new ArrayList<>();
        for (String pkg : prefs.games()) {
            if (RiskGuard.isHighRisk(pkg)) out.add(pkg);
        }
        return out;
    }

    // ---------------------------------------------------------------- UI helpers

    private LinearLayout card(int bgColor) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(pill(bgColor, 12));
        int p = dp(12);
        l.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        l.setLayoutParams(lp);
        return l;
    }

    private GradientDrawable pill(int color, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(color);
        gd.setCornerRadius(dp(radiusDp));
        return gd;
    }

    private Button accentButton(String text, int color, View.OnClickListener onClick) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackground(pill(color, 10));
        b.setPadding(dp(12), dp(6), dp(12), dp(6));
        b.setOnClickListener(onClick);
        return b;
    }

    private Button smallButton(String text, boolean enabled, View.OnClickListener onClick) {
        Button b = new Button(this);
        b.setText(text);
        b.setEnabled(enabled);
        b.setTextColor(enabled ? Color.WHITE : Color.rgb(90, 96, 110));
        b.setBackground(pill(Color.rgb(42, 46, 58), 8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(40), dp(36));
        lp.leftMargin = dp(4);
        b.setLayoutParams(lp);
        b.setOnClickListener(onClick);
        return b;
    }

    private EditText field(LinearLayout box, String title, String value, boolean numeric) {
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(Color.rgb(190, 198, 212));
        t.setTextSize(12);
        t.setPadding(0, dp(6), 0, dp(2));
        box.addView(t);
        EditText e = new EditText(this);
        if (numeric) e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setText(value);
        e.setTextColor(Color.WHITE);
        box.addView(e);
        return e;
    }

    private static int number(EditText e, int fallback, int min, int max) {
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(e.getText().toString().trim())));
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private String appName(String pkg) {
        try {
            return getPackageManager()
                    .getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    private Drawable appIcon(String pkg) {
        try {
            return getPackageManager().getApplicationIcon(pkg);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
