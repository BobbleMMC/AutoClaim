package uz.akmalbek.autoclaim;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/** Pure Java helper for per-game daily server reset cycles and countdowns. */
final class ServerReset {
    private ServerReset() { }

    static String gameDayKey(int resetHour) {
        return gameDayKey(System.currentTimeMillis(), resetHour, TimeZone.getDefault());
    }

    static String gameDayKey(long nowMillis, int resetHour, TimeZone tz) {
        Calendar cal = cycleStart(nowMillis, clampHour(resetHour), tz);
        return formatDate(cal, tz);
    }

    static String previousGameDayKey(int resetHour) {
        return previousGameDayKey(System.currentTimeMillis(), resetHour, TimeZone.getDefault());
    }

    static String previousGameDayKey(long nowMillis, int resetHour, TimeZone tz) {
        Calendar cal = cycleStart(nowMillis, clampHour(resetHour), tz);
        cal.add(Calendar.DAY_OF_YEAR, -1);
        return formatDate(cal, tz);
    }

    static long millisUntilNextReset(int resetHour) {
        return millisUntilNextReset(System.currentTimeMillis(), resetHour, TimeZone.getDefault());
    }

    static long millisUntilNextReset(long nowMillis, int resetHour, TimeZone tz) {
        Calendar next = cycleStart(nowMillis, clampHour(resetHour), tz);
        next.add(Calendar.DAY_OF_YEAR, 1);
        return Math.max(0L, next.getTimeInMillis() - nowMillis);
    }

    static String formatCountdown(long millis) {
        long totalMinutes = millis / 60000L;
        if (totalMinutes < 1) return "<1d";
        long hours = totalMinutes / 60L;
        long minutes = totalMinutes % 60L;
        return hours + "s " + minutes + "d";
    }

    private static Calendar cycleStart(long nowMillis, int resetHour, TimeZone tz) {
        Calendar cal = Calendar.getInstance(tz);
        cal.setTimeInMillis(nowMillis);
        if (cal.get(Calendar.HOUR_OF_DAY) < resetHour) {
            cal.add(Calendar.DAY_OF_YEAR, -1);
        }
        cal.set(Calendar.HOUR_OF_DAY, resetHour);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal;
    }

    private static String formatDate(Calendar cal, TimeZone tz) {
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        fmt.setTimeZone(tz);
        return fmt.format(cal.getTime());
    }

    private static int clampHour(int hour) {
        return Math.max(0, Math.min(23, hour));
    }
}
