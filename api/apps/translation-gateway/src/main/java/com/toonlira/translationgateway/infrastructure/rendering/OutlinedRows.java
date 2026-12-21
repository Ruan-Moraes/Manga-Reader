package com.toonlira.translationgateway.infrastructure.rendering;

import com.toonlira.translationgateway.infrastructure.rendering.RasterPolygon.Bounds;
import java.awt.Color;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Two short lines of black type with a common light keyline, possibly followed by an unchanged URL. */
final class OutlinedRows {
    private static final Pattern ADDRESS = Pattern.compile("https?://[^\\s]+$");
    private static final int RING = 2;
    private final Bounds box;
    private final int width;
    private final int height;
    private final int[] pixels;
    private final boolean[] letters;
    private final int paper;
    private final List<Bounds> lines = new ArrayList<>();

    private OutlinedRows(BufferedImage image, Bounds box) {
        this.box = box;
        width = box.right() - box.left();
        height = box.bottom() - box.top();
        pixels = image.getRGB(box.left(), box.top(), width, height, null, 0, width);
        letters = new boolean[pixels.length];
        paper = keyline();
    }

    // The translated name must appear as a whole term in the overlapping subtitle.
    // Only a very large mark with a repeated saturated fill qualifies.
    static boolean logo(BufferedImage image, CleanBoxPainter.CleanRegion title, CleanBoxPainter.CleanRegion subtitle) {
        var b = title.polygon().bounds();
        var s = subtitle.polygon().bounds();
        if (b.top() >= image.getHeight() / 4 || b.right() - b.left() < image.getWidth() / 3
            || b.bottom() - b.top() < 2 * (s.bottom() - s.top()) || s.top() <= b.top() || s.top() >= b.bottom()
            || s.bottom() <= b.bottom() || s.right() <= b.left() || s.left() >= b.right()) return false;
        var name = title.region().translatedText().strip().replaceAll("[^\\p{L}\\p{N}]+$", "");
        if (name.length() < 4 || name.length() > 48 || !Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(name)
            + "(?![\\p{L}\\p{N}])").matcher(subtitle.region().translatedText()).find()) return false;
        int samples = 0, best = 0;
        var colours = new int[4096];
        for (int y = b.top(); y < b.bottom(); y += 4) {
            CleanBoxPainter.checkInterrupted();
            for (int x = b.left(); x < b.right(); x += 4) {
                int rgb = image.getRGB(x, y);
                samples++;
                int red = rgb >> 16 & 255, green = rgb >> 8 & 255, blue = rgb & 255;
                if (rgb >>> 24 != 255 || brightest(rgb) - Math.min(red, Math.min(green, blue)) < 100) continue;
                best = Math.max(best, ++colours[(red >> 4) * 256 + (green >> 4) * 16 + (blue >> 4)]);
            }
        }
        return best * 5 >= samples;
    }

    static String credits(String source, String translation) {
        var url = ADDRESS.matcher(source.strip());
        if (!url.find() || url.start() == 0) return null;
        var text = translation.strip();
        int end = text.length() - url.group().length();
        if (end <= 0 || !text.endsWith(url.group()) || !Character.isWhitespace(text.charAt(end - 1))) return null;
        return text.substring(0, end).strip();
    }

    static OutlinedRows detect(BufferedImage image, RasterPolygon polygon, boolean address) {
        var b = polygon.bounds();
        int w = b.right() - b.left(), h = b.bottom() - b.top();
        if (h < 32 || w < 3 * h || w > 768 || h > 192 || !polygon.contains(b.left(), b.top())
            || !polygon.contains(b.left(), b.bottom() - 1) || !polygon.contains(b.right() - 1, b.top())
            || !polygon.contains(b.right() - 1, b.bottom() - 1)) return null;
        var rows = new OutlinedRows(image, b);
        if (rows.paper == 0) return null;
        rows.trace();
        rows.findLines();
        if (rows.lines.size() != (address ? 3 : 2)) return null;
        for (var line : rows.lines) {
            if (line.bottom() - line.top() < h / 6 || line.right() - line.left() < w / 5) return null;
        }
        return rows;
    }

    // Sample the pale outlines next to black ink, not the dominant page background.
    private int keyline() {
        int[] counts = new int[32 * 32 * 32];
        int best = 0, colour = 0;
        for (int i = 0; i < pixels.length; i++) {
            if (i % width == 0) CleanBoxPainter.checkInterrupted();
            int rgb = pixels[i];
            if (rgb >>> 24 != 255) return 0;
            int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
            if (Math.min(r, Math.min(g, b)) < 224 || !nearBlack(i)) continue;
            int n = ++counts[(r & 31) * 1024 + (g & 31) * 32 + (b & 31)];
            if (n > best) { best = n; colour = rgb; }
        }
        return best >= pixels.length / 12 ? colour : 0;
    }

    private boolean nearBlack(int i) {
        for (int y = Math.max(0, i / width - 3); y <= Math.min(height - 1, i / width + 3); y++)
            for (int x = Math.max(0, i % width - 3); x <= Math.min(width - 1, i % width + 3); x++)
                if (brightest(pixels[y * width + x]) < 8) return true;
        return false;
    }

    private static int brightest(int rgb) {
        return Math.max(rgb >> 16 & 255, Math.max(rgb >> 8 & 255, rgb & 255));
    }

    private void trace() {
        var seen = new boolean[pixels.length];
        var ring = new int[pixels.length];
        int[] queue = new int[pixels.length];
        for (int i = 0; i < pixels.length; i++) {
            if (i % width == 0) CleanBoxPainter.checkInterrupted();
            if (seen[i] || brightest(pixels[i]) >= 150) continue;
            queue[0] = i;
            seen[i] = true;
            int count = 1, total = 0, pale = 0;
            boolean touches = false;
            for (int k = 0; k < count; k++) {
                int x = queue[k] % width, y = queue[k] / width;
                if (x == 0 || y == 0 || x == width - 1 || y == height - 1) touches = true;
                for (int dy = -RING; dy <= RING; dy++) for (int dx = -RING; dx <= RING; dx++) {
                    if (x + dx < 0 || x + dx >= width || y + dy < 0 || y + dy >= height) continue;
                    int next = queue[k] + dy * width + dx;
                    if (brightest(pixels[next]) < 150) {
                        if (!seen[next] && Math.abs(dx) <= 1 && Math.abs(dy) <= 1) {
                            seen[next] = true;
                            queue[count++] = next;
                        }
                    } else if (ring[next] != i + 1) {
                        ring[next] = i + 1;
                        total++;
                        if (CleanBoxPainter.distance(pixels[next], paper) <= 2) pale++;
                    }
                }
            }
            // Thin contours on the illustration lack the consistent pale ring around a printed stroke.
            if (!touches && total > 0 && pale * 5 >= total * 3)
                for (int k = 0; k < count; k++) letters[queue[k]] = true;
        }
    }

    private void findLines() {
        int first = -1, left = width, right = -1;
        for (int y = 0; y <= height; y++) {
            boolean ink = false;
            if (y < height) for (int x = 0; x < width; x++) {
                if (!letters[y * width + x]) continue;
                left = Math.min(left, x);
                right = Math.max(right, x);
                ink = true;
            }
            if (ink && first < 0) first = y;
            if (!ink && first >= 0) {
                if (y - first >= height / 8)
                    lines.add(new Bounds(box.left() + left, box.top() + first, box.left() + right + 1, box.top() + y));
                first = -1;
                left = width;
                right = -1;
            }
        }
    }

    boolean hasAddress() { return lines.size() == 3; }

    Bounds room(int index) {
        var line = lines.get(index);
        int right = line.right();
        // A short line can grow onto blank paper, stopping at the first coloured or dark stroke.
        for (int x = right; x < Math.min(box.right(), line.right() + height); x++) {
            boolean clear = true;
            for (int y = line.top(); y < line.bottom(); y++) {
                if (CleanBoxPainter.luminance(pixels[(y - box.top()) * width + x - box.left()]) < 225) clear = false;
            }
            if (!clear) break;
            right++;
        }
        return new Bounds(line.left(), line.top(), right, line.bottom());
    }

    private boolean protectedPixel(int i) {
        int rgb = pixels[i];
        int low = Math.min(rgb >> 16 & 255, Math.min(rgb >> 8 & 255, rgb & 255));
        if (low >= 224) return false;
        if (brightest(rgb) - low > 20) return true;
        return !letters[i] && !(brightest(rgb) >= 150 && fringe(i));
    }

    // Fit each word between surviving lines of artwork. Test the actual ink, not
    // the entire rectangle, so strokes can pass through the gaps between letters.
    int position(Shape word, Bounds band, int start, int last, int dy) {
        var b = word.getBounds();
        if (start + b.width > band.right()) return -1;
        var mask = new BufferedImage(b.width, b.height, BufferedImage.TYPE_BYTE_GRAY);
        var g = mask.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fill(AffineTransform.getTranslateInstance(-b.x, -b.y).createTransformedShape(word));
        } finally { g.dispose(); }
        for (int x = start; x <= Math.min(last, band.right() - b.width); x++) {
            boolean clear = true;
            for (int row = 0; clear && row < b.height; row++) {
                int offset = (b.y + row + dy - box.top()) * width + x - box.left();
                for (int col = 0; col < b.width; col++) {
                    if (mask.getRaster().getSample(col, row, 0) != 0 && protectedPixel(offset + col)) {
                        clear = false;
                        break;
                    }
                }
            }
            if (clear) return x;
        }
        return -1;
    }

    // The outline may cross a gap between old glyphs. Preserve the original drawing there.
    void protect(BufferedImage image) {
        for (int i = 0; i < pixels.length; i++) {
            if (i % width == 0) CleanBoxPainter.checkInterrupted();
            if (protectedPixel(i)) image.setRGB(box.left() + i % width, box.top() + i / width, pixels[i]);
        }
    }

    private boolean fringe(int i) {
        for (int y = Math.max(0, i / width - 1); y <= Math.min(height - 1, i / width + 1); y++)
            for (int x = Math.max(0, i % width - 1); x <= Math.min(width - 1, i % width + 1); x++)
                if (letters[y * width + x]) return true;
        return false;
    }

    void erase(BufferedImage image) {
        for (int n = 0; n < 2; n++) {
            var line = lines.get(n);
            for (int y = line.top(); y < line.bottom(); y++) {
                CleanBoxPainter.checkInterrupted();
                for (int x = line.left(); x < line.right(); x++) {
                    int i = (y - box.top()) * width + x - box.left();
                    if (!letters[i]) continue;
                    for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                        int j = i + dy * width + dx;
                        if (letters[j] || brightest(pixels[j]) >= 150) image.setRGB(x + dx, y + dy, paper);
                    }
                }
            }
        }
    }
}
