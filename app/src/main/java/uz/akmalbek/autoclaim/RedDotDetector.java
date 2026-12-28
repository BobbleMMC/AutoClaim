package uz.akmalbek.autoclaim;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Finds compact bright-red notification badge dots in a downsampled ARGB pixel buffer. Pure Java. */
final class RedDotDetector {
    static final class Dot {
        final int cx;
        final int cy;

        Dot(int cx, int cy) {
            this.cx = cx;
            this.cy = cy;
        }
    }

    private static final int MAX_DOTS = 5;

    private RedDotDetector() { }

    static List<Dot> find(int[] pixels, int width, int height) {
        List<Dot> out = new ArrayList<>();
        if (pixels == null || width <= 0 || height <= 0 || pixels.length < width * height) {
            return out;
        }

        int topSkip = Math.max(1, (int) (height * 0.06f));
        int bottomLimit = Math.min(height, (int) (height * 0.94f));
        boolean[] visited = new boolean[width * height];
        ArrayDeque<Integer> queue = new ArrayDeque<>();

        for (int y = topSkip; y < bottomLimit; y++) {
            for (int x = 0; x < width; x++) {
                int idx = y * width + x;
                if (visited[idx] || !isRed(pixels[idx])) continue;

                visited[idx] = true;
                queue.clear();
                queue.add(idx);

                int count = 0;
                int minX = x, maxX = x, minY = y, maxY = y;
                long sumX = 0, sumY = 0;

                while (!queue.isEmpty()) {
                    int cur = queue.poll();
                    int cx = cur % width;
                    int cy = cur / width;
                    count++;
                    sumX += cx;
                    sumY += cy;
                    if (cx < minX) minX = cx;
                    if (cx > maxX) maxX = cx;
                    if (cy < minY) minY = cy;
                    if (cy > maxY) maxY = cy;

                    if (count <= 300) {
                        enqueue(pixels, visited, queue, width, topSkip, bottomLimit, cx - 1, cy);
                        enqueue(pixels, visited, queue, width, topSkip, bottomLimit, cx + 1, cy);
                        enqueue(pixels, visited, queue, width, topSkip, bottomLimit, cx, cy - 1);
                        enqueue(pixels, visited, queue, width, topSkip, bottomLimit, cx, cy + 1);
                    }
                }

                int bw = maxX - minX + 1;
                int bh = maxY - minY + 1;
                float ratio = Math.max(bw, bh) / (float) Math.max(1, Math.min(bw, bh));
                if (count >= 8 && count <= 250
                        && bw >= 3 && bw <= 28
                        && bh >= 3 && bh <= 28
                        && ratio <= 2.2f) {
                    out.add(new Dot((int) (sumX / count), (int) (sumY / count)));
                    if (out.size() >= MAX_DOTS) return out;
                }
            }
        }
        return out;
    }

    private static void enqueue(int[] pixels, boolean[] visited, ArrayDeque<Integer> queue,
                                int width, int topSkip, int bottomLimit, int x, int y) {
        if (x < 0 || x >= width || y < topSkip || y >= bottomLimit) return;
        int idx = y * width + x;
        if (!visited[idx] && isRed(pixels[idx])) {
            visited[idx] = true;
            queue.add(idx);
        }
    }

    private static boolean isRed(int argb) {
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        return r >= 200 && g <= 75 && b <= 75 && (r - Math.max(g, b)) >= 130;
    }
}
