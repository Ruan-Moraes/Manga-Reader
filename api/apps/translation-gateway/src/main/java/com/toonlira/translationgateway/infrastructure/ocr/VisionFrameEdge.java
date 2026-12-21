package com.toonlira.translationgateway.infrastructure.ocr;

import com.google.cloud.vision.v1.Paragraph;
import com.toonlira.translationgateway.domain.OcrGeometry;
import com.toonlira.translationgateway.domain.OcrManifest;
import com.toonlira.translationgateway.domain.OcrParagraph;
import java.awt.image.BufferedImage;
import java.util.ArrayList;

/** A fork in a frame above a thin vertical rule can be read as the first letter of a label. */
final class VisionFrameEdge {
    private VisionFrameEdge() { }

    static OcrParagraph correct(OcrParagraph original, Paragraph raw, VisionResponseMapper.Context context, BufferedImage page) {
        if (page == null || page.getWidth() != context.widthPx() || page.getHeight() != context.heightPx()
            || raw.getWordsCount() == 0 || original.isGuess() || original.region().sourceText().strip().lines().count() != 1)
            return original;
        var symbols = raw.getWords(0).getSymbolsList();
        if (symbols.size() < 4) return original;
        var first = symbols.getFirst();
        // Unknown confidence is not evidence. Require a doubtful initial and a reliable remainder.
        if (!(first.getConfidence() > 0 && first.getConfidence() < .7f)
            || first.getText().length() != 1 || !Character.isLetter(first.getText().charAt(0))
            || first.getProperty().hasDetectedBreak()) return original;
        var word = original.words().getFirst();
        var suffix = symbols.subList(1, symbols.size());
        if (!word.text().startsWith(first.getText()) || !word.text().stripTrailing().chars().allMatch(Character::isLetter)
            || suffix.stream().anyMatch(s -> !(s.getConfidence() > 0 && s.getConfidence() <= 1))
            || suffix.stream().mapToDouble(s -> s.getConfidence()).average().orElse(0) < .85) return original;
        var firstBox = VisionResponseMapper.polygon(first.getBoundingBox(), context);
        if (!OcrGeometry.valid(firstBox)) return original;
        var box = first.getBoundingBox();
        if (box.getVertices(2).getY() != box.getVertices(3).getY()
            || box.getVertices(2).getX() != box.getVertices(1).getX()
            || box.getVertices(0).getY() != box.getVertices(1).getY()
            || box.getVertices(0).getX() != box.getVertices(3).getX()) return original;
        int left = box.getVertices(0).getX(), top = box.getVertices(0).getY();
        int right = box.getVertices(2).getX(), bottom = box.getVertices(2).getY();
        if (!frame(page, left, top, right, bottom)) return original;
        var letters = OcrGeometry.envelope(suffix.stream()
            .map(s -> VisionResponseMapper.polygon(s.getBoundingBox(), context)).toList());
        if (letters.isEmpty() || Math.abs(letters.getFirst().x() * page.getWidth() - right) > 1) return original;
        var words = new ArrayList<>(original.words());
        words.set(0, new OcrParagraph.Word(word.text().substring(1), letters, word.confidence()));
        var bounds = OcrGeometry.envelope(words.stream().map(OcrParagraph.Word::polygon).toList());
        if (bounds.isEmpty() || bounds.getFirst().x() != letters.getFirst().x()) return original;
        var region = original.region();
        return new OcrParagraph(new OcrManifest.Region(region.id(), region.readingOrder(),
            region.sourceText().substring(1), bounds), words);
    }

    private static boolean frame(BufferedImage page, int left, int top, int right, int bottom) {
        int w = right - left, h = bottom - top;
        if (w < 10 || h < 16 || h > 128 || w > h || left < w / 2 || right + w > page.getWidth()
            || bottom + 1 >= page.getHeight()) return false;
        // The lower rule continues past both sides of the supposed glyph.
        for (int x = left - w / 2; x < right + w; x++) {
            if (!black(page, x, bottom) || !black(page, x, bottom + 1)) return false;
        }
        // Both arms continue out of the top of the symbol. A standalone letter has no such continuation.
        if (top < 1 || !ink(page, left - w / 2, left + w / 4, top - 1)
            || !ink(page, right - w / 4, right + w / 2, top - 1)) return false;
        // The upright is separated from the upper outline by paper. A continuous
        // forked glyph (for example a capital Y) must keep its first letter.
        boolean gap = false;
        for (int y = top + 1; y < top + h / 2; y++) {
            if (!ink(page, left, right, y)) gap = true;
        }
        if (!gap) return false;
        int previous = -1;
        for (int y = top + h / 2; y < bottom; y++) {
            int start = right, end = left;
            // A neighbouring diagonal can approach the foot from the left.
            int inset = y >= bottom - h / 5 ? w / 3 : 0;
            for (int x = left + inset; x < right; x++) {
                if (!black(page, x, y)) continue;
                start = Math.min(start, x);
                end = x;
            }
            if (start > end || end - start + 1 > w / 4 || start < left + 2 || end >= right - 2
                || previous >= 0 && Math.abs(start - previous) > 1) return false;
            previous = start;
        }
        return true;
    }

    private static boolean ink(BufferedImage page, int start, int end, int y) {
        for (int x = start; x < end; x++) if (black(page, x, y)) return true;
        return false;
    }

    private static boolean black(BufferedImage page, int x, int y) {
        int rgb = page.getRGB(x, y);
        return rgb >>> 24 == 255 && (rgb & 255) < 150 && (rgb >> 8 & 255) < 150 && (rgb >> 16 & 255) < 150;
    }
}
