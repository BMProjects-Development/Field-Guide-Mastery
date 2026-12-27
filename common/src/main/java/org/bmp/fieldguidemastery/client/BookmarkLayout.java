package org.bmp.fieldguidemastery.client;

import java.util.List;

public final class BookmarkLayout {
    public record Rect(int x, int y, int width, int height) {
        boolean intersects(Rect other) {
            return x < other.x + other.width && x + width > other.x && y < other.y + other.height && y + height > other.y;
        }
    }

    /** Screen dimensions are already in scaled GUI units. Never cover the two printed pages. */
    public static Rect find(int width, int height, int offset, List<Rect> occupied) {
        if (width < 24 || height < 24) return null;
        int left = (width - 300) / 2, top = (height - 200) / 2;
        Rect pages = new Rect(left + 15, top + 16, 270, 168);
        int start = Math.clamp(height / 2 + offset, 0, height - 24);
        for (int x : new int[]{Math.min(width - 24, left + 297), Math.max(0, left - 21)}) {
            for (int d = 0; d < height; d++) {
                for (int y : new int[]{start + d, start - d}) {
                    if (y < 0 || y + 24 > height || x < 0 || x + 24 > width) continue;
                    Rect candidate = new Rect(x, y, 24, 24);
                    if (!candidate.intersects(pages) && occupied.stream().noneMatch(candidate::intersects)) return candidate;
                }
            }
        }
        return null;
    }
    private BookmarkLayout() {}
}
