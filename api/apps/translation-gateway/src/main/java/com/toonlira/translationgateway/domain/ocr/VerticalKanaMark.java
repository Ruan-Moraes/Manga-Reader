package com.toonlira.translationgateway.domain.ocr;

import com.toonlira.translationgateway.domain.layout.LayoutBox;

/** Recover a missed chōonpu only below one upright kana in a dedicated balloon text box. */
final class VerticalKanaMark {
    private VerticalKanaMark() { }

    static String recover(String source, double[] glyph, LayoutBox box, OcrAssembly.Raster page) {
        var kana = source.strip();
        if (kana.length() != 1 || !Character.isLetter(kana.charAt(0))) return source;
        var script = Character.UnicodeScript.of(kana.charAt(0));
        if (script != Character.UnicodeScript.HIRAGANA && script != Character.UnicodeScript.KATAKANA) return source;
        int w = page.width(), h = page.height();
        int size = (int) Math.round((glyph[3] - glyph[1]) * h);
        double width = (glyph[2] - glyph[0]) * w;
        if (size < 12 || size > 160 || width < size * .7 || width > size * 1.4
            || glyph[0] < box.left() || glyph[2] > box.right() || glyph[1] < box.top()) return source;
        int left = (int) Math.ceil(box.left() * w), right = (int) (box.right() * w);
        int bottom = (int) (box.bottom() * h), start = (int) Math.ceil(glyph[3] * h);
        if (bottom - start < size || bottom - start > 3 * size || right - left > 4 * size) return source;
        double center = (glyph[0] + glyph[2]) * w / 2;
        int first = -1, last = -1, previousLeft = -1, previousRight = -1;
        // Allow a small OCR fringe. Require white space on both ends and no other ink
        // anywhere in the lower part of the detector box (including an exclamation dot).
        for (int y = start + size / 10; y < bottom; y++) {
            int from = right, to = left - 1;
            boolean dark = false;
            for (int x = left; x < right; x++) {
                int pixel = page.rgb().applyAsInt(x, y);
                int red = pixel >> 16 & 255, green = pixel >> 8 & 255, blue = pixel & 255;
                if (Math.min(red, Math.min(green, blue)) >= 190) continue;
                int brightest = Math.max(red, Math.max(green, blue));
                if (brightest > 210 || (from < right && x != to + 1)) return source;
                if (brightest < 100) dark = true;
                from = Math.min(from, x);
                to = x;
            }
            if (from == right) continue;
            if (!dark) return source;
            if (first < 0) first = y;
            else if (y != last + 1 || from > previousRight || to < previousLeft) return source;
            previousLeft = from;
            previousRight = to;
            if (from == left || to == right - 1 || to - from + 1 > size / 4
                || Math.abs((from + to + 1) / 2.0 - center) > size * .15) return source;
            last = y;
        }
        int length = last - first + 1;
        if (first - start < size * .2 || first - start > size * .65 || bottom - last < size * .2
            || length < size * .75 || length > size * 1.3) return source;
        int end = source.stripTrailing().length();
        return source.substring(0, end) + "ー" + source.substring(end);
    }
}
