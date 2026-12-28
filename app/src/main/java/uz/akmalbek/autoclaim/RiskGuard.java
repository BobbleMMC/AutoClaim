package uz.akmalbek.autoclaim;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Known strict anti-cheat games and anti-ban checklist items. Pure Java. */
final class RiskGuard {
    static final class RiskInfo {
        final boolean highRisk;
        final String label;
        final String reason;

        RiskInfo(boolean highRisk, String label, String reason) {
            this.highRisk = highRisk;
            this.label = label;
            this.reason = reason;
        }
    }

    static final class ChecklistItem {
        final String id;
        final String title;
        final String description;
        final boolean autoSynced;

        ChecklistItem(String id, String title, String description, boolean autoSynced) {
            this.id = id;
            this.title = title;
            this.description = description;
            this.autoSynced = autoSynced;
        }
    }

    private static final String[][] RULES = {
            {"com.supercell.", "Supercell (Clash / Brawl Stars)", "Qattiq server-side anti-cheat va Accessibility nazorati."},
            {"com.mihoyo.", "HoYoverse (Genshin / Honkai)", "Avtomatik kliklarni aniqlasa akkauntni bloklashi mumkin."},
            {"com.hoyoverse.", "HoYoverse (Genshin / Honkai / ZZZ)", "Avtomatik kliklarni aniqlasa akkauntni bloklashi mumkin."},
            {"com.riotgames.", "Riot Games (Wild Rift / TFT)", "Vanguard / anti-cheat tizimi avtomatlashtirishni taqiqlaydi."},
            {"com.tencent.ig", "PUBG Mobile", "Global anti-cheat avtomatik bosishlarga doimiy ban beradi."},
            {"com.pubg.", "PUBG Mobile", "Anti-cheat avtomatik bosishlarga doimiy ban beradi."},
            {"com.rekoo.pubgm", "PUBG Mobile", "Anti-cheat avtomatik bosishlarga doimiy ban beradi."},
            {"com.vng.pubgmobile", "PUBG Mobile", "Anti-cheat avtomatik bosishlarga doimiy ban beradi."},
            {"com.activision.callofduty.", "Call of Duty: Mobile", "Kuchli anti-cheat tizimi uchinchi tomon bosishlarini bloklaydi."},
            {"com.dts.freefire", "Garena Free Fire", "Anti-cheat tizimi avtomatlashtirish uchun ban beradi."},
            {"com.mobile.legends", "Mobile Legends: Bang Bang", "Moonton anti-cheat tizimi avtomatik kliklarni taqiqlaydi."},
            {"com.roblox.client", "Roblox", "Anti-cheat va avto-kliker nazorati mavjud."},
            {"com.nianticlabs.", "Niantic (Pokémon GO)", "Juda qattiq anti-cheat va Accessibility tekshiruvi."},
            {"com.ea.gp.fifamobile", "EA Sports FC Mobile", "Onlayn o'yin qoidalari avtomatlashtirishni taqiqlaydi."},
            {"jp.konami.pesam", "eFootball", "Onlayn o'yin qoidalari avtomatlashtirishni taqiqlaydi."},
            {"com.epicgames.fortnite", "Fortnite", "Qattiq anti-cheat tizimi."},
            {"com.netease.", "NetEase Online Game", "Ko'pchilik NetEase o'yinlarida qattiq anti-cheat mavjud."},
            {"com.garena.", "Garena Online Game", "Onlayn anti-cheat tizimi avtomatlashtirishni bloklaydi."},
            {"com.krafton.", "Krafton Online Game", "Onlayn anti-cheat tizimi avtomatlashtirishni bloklaydi."}
    };

    private RiskGuard() { }

    static RiskInfo assess(String pkg) {
        if (pkg == null || pkg.trim().isEmpty()) {
            return new RiskInfo(false, "", "");
        }
        String lower = pkg.toLowerCase(Locale.ROOT);
        for (String[] rule : RULES) {
            if (lower.startsWith(rule[0]) || lower.equals(rule[0])) {
                return new RiskInfo(true, rule[1], rule[2]);
            }
        }
        return new RiskInfo(false, "", "");
    }

    static boolean isHighRisk(String pkg) {
        return assess(pkg).highRisk;
    }

    static List<ChecklistItem> checklistItems() {
        return Arrays.asList(
                new ChecklistItem("jitter",
                        "Insoniy tasodifiylik (Jitter) yoqilgan",
                        "Koordinata (±10px) va kutish vaqtlari tasodifiy o'zgaradi.", true),
                new ChecklistItem("daily_once",
                        "Kuniga 1 marta cheklovi yoqilgan",
                        "Bir o'yin kuniga faqat 1 marta ochiladi — shubhali faollik kamayadi.", true),
                new ChecklistItem("gacha_shield",
                        "Xarid / Gacha / Do'kon qalqoni faol",
                        "Shop, summon, pull, buy va narx yonidagi tugmalar qat'iy bloklanadi.", true),
                new ChecklistItem("play_auth",
                        "Google Play xarid paroli / barmoq izi yoqilgan",
                        "Play Store → Sozlamalar → Autentifikatsiya orqali har xaridga parol qo'ying.", false),
                new ChecklistItem("dry_run",
                        "Yangi o'yin avval Dry Run (Sinov) da tekshirilgan",
                        "Haqiqiy bosishdan oldin qaysi tugmalar tanilishini ko'rib chiqing.", false),
                new ChecklistItem("risky_reviewed",
                        "Yuqori xavfli (anti-cheat) o'yinlar tekshirilgan",
                        "Asosiy akkauntingiz muhim bo'lgan anti-cheat o'yinlarni ro'yxatdan chiqaring.", false),
                new ChecklistItem("foreground_only",
                        "Faqat ekran ochiq paytda nazorat ostida ishlatish",
                        "Ilovani kechasi qarovsiz qoldirmang va keraksiz uzoq sessiya qo'ymang.", false)
        );
    }
}
