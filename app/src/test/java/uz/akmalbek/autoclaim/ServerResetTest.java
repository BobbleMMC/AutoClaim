package uz.akmalbek.autoclaim;

import org.junit.Test;

import java.util.Calendar;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;

public class ServerResetTest {
    private static final TimeZone UTC = TimeZone.getTimeZone("UTC");

    private static long utcMillis(int year, int monthZeroBased, int day, int hour, int minute) {
        Calendar cal = Calendar.getInstance(UTC);
        cal.set(year, monthZeroBased, day, hour, minute, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    @Test
    public void gameDayKeyRespectsResetHour() {
        long beforeReset = utcMillis(2026, Calendar.DECEMBER, 28, 3, 15);
        long atReset = utcMillis(2026, Calendar.DECEMBER, 28, 5, 0);

        assertEquals("2026-12-27", ServerReset.gameDayKey(beforeReset, 5, UTC));
        assertEquals("2026-12-26", ServerReset.previousGameDayKey(beforeReset, 5, UTC));
        assertEquals("2026-12-28", ServerReset.gameDayKey(atReset, 5, UTC));
        assertEquals("2026-12-27", ServerReset.previousGameDayKey(atReset, 5, UTC));
    }

    @Test
    public void millisUntilNextResetAndFormatCountdown() {
        long now = utcMillis(2026, Calendar.DECEMBER, 28, 3, 0);
        long ms = ServerReset.millisUntilNextReset(now, 5, UTC);
        assertEquals(2 * 60 * 60 * 1000L, ms);
        assertEquals("2s 0d", ServerReset.formatCountdown(ms));
        assertEquals("0s 30d", ServerReset.formatCountdown(30 * 60 * 1000L));
        assertEquals("<1d", ServerReset.formatCountdown(20 * 1000L));
    }
}
