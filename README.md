# Auto Claim v2.6

Tanlangan o'yinlarni ochib, kunlik mukofot, yutuq (achievement) va pochta (mail) sovg'alarini xavfsiz bosadigan ilova (Android 11+, targetSdk 35).

## APK yig'ish

**GitHub orqali (kompyutersiz ham bo'ladi):**
1. Yangi repo oching va ZIP ichidagi hamma faylni (`.github` papkasi bilan) yuklang.
2. **Actions → Build APK** tugashini kuting (`testDebugUnitTest`, `lintDebug`, `assembleDebug`).
3. Pastdagi **Artifacts → AutoClaim-apk** ni yuklab, ichidagi APK'ni o'rnating.

**Android Studio orqali:** papkani oching → Build → Build APK(s).

## Yangi imkoniyatlar (v2.6)
- **Qizil nuqta (Badge) aniqlagich (beta):** Matnsiz ikonka ustidagi qizil bildirishnoma nuqtalarini (`🔴`) topib bosish (katta qizil bannerlar va status-barni e'tiborsiz qoldiradi).
- **4 xonali ilova PIN kodi:** `🛡️ Xavfsizlik` bo'limida oflayn SHA-256 hashli PIN qulf o'rnatish.
- **Dry Run skrinshot galereyasi:** `SINOV` paytida OCR/Badge topilmalarini oxirgi 5 ta rasm sifatida telefon ichida saqlab ko'rish.
- **7-kunlik statistika va Streak:** `📋 Jurnal` bo'limida oxirgi 7 kunlik bosishlar grafigi va eng uzun streak.
- **Server Reset Countdown, Profillar (`Barchasi / Ertalab / Kechki / Xavfsiz`), Quick Settings Tile.**
- **Auto-Dismiss, Pochta (`Mail/Inbox`), Kunlik Eslatma, Shuffle Queue, Ekran o'chsa Avto-Stop, Vibratsiya, Swipe.**
- **Bandan himoya Dashboard & Checklist:** 7 bandli checklist, yuqori xavfli o'yinlarga ban ogohlantirishi, insoniy jitter va kuniga 1 marta cheklovi.

## Cheklovlar
- OCR faqat lotin yozuvini o'qiydi (ruscha/kirill emas). O'yin tilini English qiling.
- Google Play'da xaridlar uchun parol/barmoq izi so'rashni yoqib qo'ying.
- Ko'p onlayn o'yin qoidalari avtomatlashtirishni taqiqlaydi: yuqori xavfli o'yinlarda asosiy akkaunt bilan ishlatish tavsiya etilmaydi.
