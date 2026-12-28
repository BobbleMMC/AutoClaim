package uz.akmalbek.autoclaim;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MatcherTest {
    private final Matcher matcher = new Matcher(
            Prefs.DEFAULT_KEYWORDS,
            Prefs.DEFAULT_ACHIEVEMENT_KEYWORDS,
            Prefs.DEFAULT_MAIL_KEYWORDS,
            Prefs.DEFAULT_DISMISS_KEYWORDS,
            Prefs.DEFAULT_BLOCKED);

    @Test
    public void matchesKeywordAndWordBoundaries() {
        List<Matcher.Item> screen = Arrays.asList(
                new Matcher.Item("Claim", 100, 100, 300, 160),
                new Matcher.Item("Reclaim", 100, 300, 300, 360),
                new Matcher.Item("Yig‘ish", 100, 500, 300, 560),
                new Matcher.Item("Yig’ish", 100, 700, 300, 760)
        );
        List<Matcher.Item> targets = matcher.targets(screen);
        assertEquals(3, targets.size());
        assertEquals("Claim", targets.get(0).text);
        assertEquals("Yig‘ish", targets.get(1).text);
        assertEquals("Yig’ish", targets.get(2).text);
    }

    @Test
    public void separatesClaimAndAchievementKindsAndBlocksGacha() {
        List<Matcher.Item> screen = Arrays.asList(
                new Matcher.Item("Achievements", 100, 100, 320, 160),
                new Matcher.Item("Claim", 100, 220, 260, 280),
                new Matcher.Item("Summon Free", 100, 500, 300, 560)
        );
        List<Matcher.Item> claims = matcher.targets(screen, Matcher.Kind.CLAIM);
        List<Matcher.Item> achs = matcher.targets(screen, Matcher.Kind.ACHIEVEMENT);
        assertEquals(1, claims.size());
        assertEquals("Claim", claims.get(0).text);
        assertEquals(1, achs.size());
        assertEquals("Achievements", achs.get(0).text);
    }

    @Test
    public void rejectsAchievementNextToPrice() {
        List<Matcher.Item> screen = Arrays.asList(
                new Matcher.Item("Missions", 100, 100, 260, 150),
                new Matcher.Item("$4.99", 290, 100, 400, 150)
        );
        assertTrue(matcher.targets(screen, Matcher.Kind.ACHIEVEMENT).isEmpty());
        List<Matcher.Result> diag = matcher.diagnose(screen);
        assertEquals(1, diag.size());
        assertEquals(Matcher.Kind.ACHIEVEMENT, diag.get(0).kind);
        assertEquals("danger_nearby", diag.get(0).reason);
    }

    @Test
    public void rejectsPricesAndBlockedWords() {
        List<Matcher.Item> screen = Arrays.asList(
                new Matcher.Item("Claim $0.99", 100, 100, 300, 150),
                new Matcher.Item("Claim 4,99", 100, 200, 300, 250),
                new Matcher.Item("Claim 15000 so'm", 100, 300, 300, 350),
                new Matcher.Item("Claim 5 USD", 100, 400, 300, 450),
                new Matcher.Item("Claim 100 RUB", 100, 500, 300, 550),
                new Matcher.Item("Watch Ad Free", 100, 600, 300, 650)
        );
        assertTrue(matcher.targets(screen).isEmpty());

        List<Matcher.Result> diag = matcher.diagnose(screen);
        assertEquals(6, diag.size());
        for (int i = 0; i < 5; i++) {
            assertFalse(diag.get(i).accepted);
            assertEquals("price", diag.get(i).reason);
        }
        assertFalse(diag.get(5).accepted);
        assertEquals("blocked", diag.get(5).reason);
    }

    @Test
    public void rejectsVerticalAndHorizontalDangerNearby() {
        List<Matcher.Item> vertical = Arrays.asList(
                new Matcher.Item("Claim", 100, 100, 260, 150),
                new Matcher.Item("$1.99", 120, 170, 240, 210)
        );
        List<Matcher.Result> vDiag = matcher.diagnose(vertical);
        assertEquals(1, vDiag.size());
        assertFalse(vDiag.get(0).accepted);
        assertEquals("danger_nearby", vDiag.get(0).reason);

        List<Matcher.Item> horizontal = Arrays.asList(
                new Matcher.Item("0.99", 100, 100, 190, 150),
                new Matcher.Item("Claim", 230, 100, 370, 150)
        );
        List<Matcher.Result> hDiag = matcher.diagnose(horizontal);
        assertEquals(1, hDiag.size());
        assertFalse(hDiag.get(0).accepted);
        assertEquals("danger_nearby", hDiag.get(0).reason);
    }

    @Test
    public void acceptsWhenDangerIsFarAwayAndDiagnosesTooLong() {
        List<Matcher.Item> screen = Arrays.asList(
                new Matcher.Item("Claim", 100, 100, 260, 150),
                new Matcher.Item("$9.99", 700, 900, 850, 950),
                new Matcher.Item("Claim your daily bonus right now from the shop", 100, 400, 600, 450)
        );
        List<Matcher.Result> diag = matcher.diagnose(screen);
        assertEquals(2, diag.size());
        assertTrue(diag.get(0).accepted);
        assertEquals("ok", diag.get(0).reason);
        assertFalse(diag.get(1).accepted);
        assertEquals("too_long", diag.get(1).reason);
    }

    @Test
    public void classifiesMailAndDismissSafely() {
        Matcher custom = new Matcher(
                Prefs.DEFAULT_KEYWORDS,
                Prefs.DEFAULT_ACHIEVEMENT_KEYWORDS,
                Prefs.DEFAULT_MAIL_KEYWORDS,
                Prefs.DEFAULT_DISMISS_KEYWORDS + ", confirm, ok",
                Prefs.DEFAULT_BLOCKED);
        List<Matcher.Item> screen = Arrays.asList(
                new Matcher.Item("Inbox", 100, 100, 260, 160),
                new Matcher.Item("No Thanks", 100, 300, 300, 360),
                new Matcher.Item("Confirm $4.99", 100, 500, 320, 560),
                new Matcher.Item("OK Buy", 100, 700, 260, 760)
        );
        assertEquals(1, custom.targets(screen, Matcher.Kind.MAIL).size());
        assertEquals(1, custom.targets(screen, Matcher.Kind.DISMISS).size());
        assertEquals("No Thanks", custom.targets(screen, Matcher.Kind.DISMISS).get(0).text);
    }

    @Test
    public void handlesEmptyScreen() {
        assertTrue(matcher.targets(Collections.emptyList()).isEmpty());
    }
}
