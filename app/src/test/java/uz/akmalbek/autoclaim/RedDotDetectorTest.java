package uz.akmalbek.autoclaim;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class RedDotDetectorTest {
    private static void fillRect(int[] pixels, int w, int x0, int y0, int rw, int rh, int color) {
        for (int y = y0; y < y0 + rh; y++) {
            for (int x = x0; x < x0 + rw; x++) {
                pixels[y * w + x] = color;
            }
        }
    }

    @Test
    public void detectsCompactRedBadgeAndIgnoresBannerAndStatusBar() {
        int w = 200, h = 400;
        int[] pixels = new int[w * h];
        Arrays.fill(pixels, 0xFF1A1A1A);

        int red = 0xFFFF2020;
        // 1. Compact 10x10 badge in middle -> should detect around (104, 154)
        fillRect(pixels, w, 100, 150, 10, 10, red);
        // 2. Huge 80x40 banner -> should ignore
        fillRect(pixels, w, 20, 220, 80, 40, red);
        // 3. Status bar dot in top 6% (y=5) -> should ignore
        fillRect(pixels, w, 50, 5, 8, 8, red);

        List<RedDotDetector.Dot> dots = RedDotDetector.find(pixels, w, h);
        assertEquals(1, dots.size());
        assertTrue(Math.abs(dots.get(0).cx - 104) <= 2);
        assertTrue(Math.abs(dots.get(0).cy - 154) <= 2);
    }

    @Test
    public void returnsEmptyOnBlankCanvas() {
        int[] pixels = new int[100 * 200];
        Arrays.fill(pixels, 0xFF222222);
        assertTrue(RedDotDetector.find(pixels, 100, 200).isEmpty());
    }
}
