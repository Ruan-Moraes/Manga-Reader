package com.toonlira.translationgateway.infrastructure.ocr;

import com.google.cloud.vision.v1.BoundingPoly;
import com.google.cloud.vision.v1.Paragraph;
import com.toonlira.translationgateway.domain.OcrGeometry;
import com.toonlira.translationgateway.domain.OcrManifest;
import com.toonlira.translationgateway.domain.OcrParagraph;
import com.toonlira.translationgateway.domain.layout.LayoutGeometry;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A single horizontal line can span a gutter even inside one provider token. */
final class VisionLineGaps {
    private VisionLineGaps() {}

    static List<OcrParagraph> separate(OcrParagraph original, Paragraph raw, VisionResponseMapper.Context context) {
        var region = original.region();
        if (region.sourceText().strip().lines().count() != 1 || original.isGuess()) return List.of(original);
        var words = original.words();
        for (int i = 0; i < words.size(); i++) {
            var token = raw.getWords(i);
            int offset = 0;
            for (int j = 0; j < token.getSymbolsCount(); j++) {
                var symbol = token.getSymbols(j);
                if (j >= 2 && j + 2 <= token.getSymbolsCount()
                    && separated(token.getSymbols(j - 1).getBoundingBox(), symbol.getBoundingBox())) {
                    var word = words.get(i);
                    StringBuilder letters = new StringBuilder();
                    for (var s : token.getSymbolsList()) letters.append(s.getText());
                    // Break annotations must stay on the correct side. Only split contiguous text.
                    if (!word.text().stripTrailing().contentEquals(letters)) return List.of(original);
                    var left = new ArrayList<>(words.subList(0, i));
                    var right = new ArrayList<>(words.subList(i + 1, words.size()));
                    var symbols = token.getSymbolsList();
                    var prefix = OcrGeometry.envelope(symbols.subList(0, j).stream()
                        .map(s -> VisionResponseMapper.polygon(s.getBoundingBox(), context)).toList());
                    var suffix = OcrGeometry.envelope(symbols.subList(j, symbols.size()).stream()
                        .map(s -> VisionResponseMapper.polygon(s.getBoundingBox(), context)).toList());
                    left.add(new OcrParagraph.Word(word.text().substring(0, offset), prefix, word.confidence()));
                    right.addFirst(new OcrParagraph.Word(word.text().substring(offset), suffix, word.confidence()));
                    var first = part(left, region, 0);
                    var second = part(right, region, 1);
                    if (first == null || second == null || first.isGuess() || second.isGuess()
                        || LayoutGeometry.bounds(first.region().polygon()).right() >= LayoutGeometry.bounds(second.region().polygon()).left())
                        return List.of(original);
                    return List.of(first, second);
                }
                offset += symbol.getText().length();
            }
        }
        return List.of(original);
    }

    private static boolean separated(BoundingPoly a, BoundingPoly b) {
        if (a.getVerticesCount() != 4 || b.getVerticesCount() != 4) return false;
        int right = Math.max(a.getVertices(1).getX(), a.getVertices(2).getX());
        int left = Math.min(b.getVertices(0).getX(), b.getVertices(3).getX());
        if (left <= right) return false;
        double top = Math.min(a.getVertices(0).getY(), b.getVertices(0).getY());
        double bottom = Math.max(a.getVertices(2).getY(), b.getVertices(2).getY());
        double overlap = Math.min(a.getVertices(2).getY(), b.getVertices(2).getY())
            - (double) Math.max(a.getVertices(0).getY(), b.getVertices(0).getY());
        return overlap > 0 && overlap >= .5 * (bottom - top) && left - (double) right > 1.25 * (bottom - top);
    }

    private static OcrParagraph part(List<OcrParagraph.Word> words, OcrManifest.Region original, int index) {
        var polygon = OcrGeometry.envelope(words.stream().map(OcrParagraph.Word::polygon).toList());
        var text = new StringBuilder();
        for (var word : words) text.append(word.text());
        if (text.toString().isBlank() || !OcrGeometry.valid(polygon)) return null;
        var id = UUID.nameUUIDFromBytes((original.id() + ":gutter:" + index).getBytes(StandardCharsets.UTF_8));
        return new OcrParagraph(new OcrManifest.Region(id, original.readingOrder() + index, text.toString(), polygon), words);
    }
}
