# Auto Claim v2.7

Tanlangan o'yinlarni ochib, kunlik mukofot, yutuq (achievement) va pochta (mail) sovg'alarini xavfsiz bosadigan ilova (Android 11+, targetSdk 35).

## APK yig'ish

**GitHub orqali (kompyutersiz ham bo'ladi):**
1. Yangi repo oching va loyiha fayllarini (`.github` papkasi bilan) yuklang.
2. **Actions → Build APK** tugashini kuting (`testDebugUnitTest`, `lintDebug`, `assembleDebug`).
3. Pastdagi **Artifacts → AutoClaim-apk** ni yuklab, ichidagi APK'ni o'rnating.

**Android Studio orqali:** papkani oching → Build → Build APK(s).

## Imzolangan Release APK va Play Protect Choralari (v2.7)
Debug APK har safar tasodifiy kalit bilan imzolanadi, shu sababli Google Play Protect uni shubhali deb belgilashi mumkin. Doimiy kalit bilan imzolangan `app-release.apk` yig'ish uchun:

1. Kompyuterda bitta keystore yarating:
   ```powershell
   keytool -genkey -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias autoclaim
   ```
2. Base64 ko'rinishiga o'tkazing:
   ```powershell
   [Convert]::ToBase64String([IO.File]::ReadAllBytes("release.jks")) | Set-Clipboard
   ```
3. GitHub repoda **Settings → Secrets and variables → Actions** ga 4 ta secret qo'shing:
   - `KEYSTORE_BASE64` (buferdan joylang)
   - `KEYSTORE_PASSWORD`
   - `KEY_ALIAS` (`autoclaim`)
   - `KEY_PASSWORD`
4. Keyingi build'da `AutoClaim-release-apk` (`app-release.apk`) ham avtomatik yig'iladi.
5. USB orqali o'rnatish (`adb install app-release.apk`) Android 13+ cheklangan sozlamalar blokini chetlab o'tadi.
6. Ilovaning `🛡️ Xavfsizlik` bo'limida **Play Protect va Android ruxsatlari** yordamchisi (`Ilova sozlamalarini ochish`) mavjud.

## Yangi imkoniyatlar
- **Qizil nuqta (Badge) aniqlagich (beta), 4 xonali PIN kod, Dry Run skrinshot galereyasi, 7-kunlik statistika.**
- **Server Reset Countdown, Profillar (`Barchasi / Ertalab / Kechki / Xavfsiz`), Quick Settings Tile.**
- **Auto-Dismiss, Pochta (`Mail/Inbox`), Kunlik Eslatma, Shuffle Queue, Ekran o'chsa Avto-Stop, Vibratsiya, Swipe.**
- **Bandan himoya Dashboard & Checklist:** 7 bandli checklist, yuqori xavfli o'yinlarga ban ogohlantirishi, insoniy jitter va kuniga 1 marta cheklovi.

## Cheklovlar
- OCR faqat lotin yozuvini o'qiydi (ruscha/kirill emas). O'yin tilini English qiling.
- Google Play'da xaridlar uchun parol/barmoq izi so'rashni yoqib qo'ying.
- Ko'p onlayn o'yin qoidalari avtomatlashtirishni taqiqlaydi: yuqori xavfli o'yinlarda asosiy akkaunt bilan ishlatish tavsiya etilmaydi.
