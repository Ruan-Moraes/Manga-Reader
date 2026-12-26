package com.toonlira.translationgateway.infrastructure.rendering;

import static com.toonlira.translationgateway.infrastructure.rendering.RenderPaintingException.Failure.INVALID_INPUT;
import static com.toonlira.translationgateway.infrastructure.rendering.RenderPaintingException.Failure.UNAVAILABLE;

import com.toonlira.translationgateway.domain.rendering.RenderManifest;
import com.toonlira.translationgateway.domain.rendering.RenderPolicy;
import com.toonlira.translationgateway.domain.rendering.RenderRequest;
import com.toonlira.translationgateway.domain.rendering.RenderTextCounts;
import com.toonlira.translationgateway.domain.rendering.UnchangedText;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.LineBreakMeasurer;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.text.AttributedString;
import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Explicit local raster compositor, not a bean or worker entry point. Text is inert and fallback is never truncated. */
public final class PageRasterPainter {
    private static final Map<String, Locale> LOCALES = Map.of("ja", Locale.JAPANESE, "en", Locale.ENGLISH,
        "es", Locale.forLanguageTag("es"), "ko", Locale.KOREAN, "zh-Hans", Locale.SIMPLIFIED_CHINESE,
        "zh-Hant", Locale.TRADITIONAL_CHINESE, "pt-BR", Locale.forLanguageTag("pt-BR"));
    private static final FontRenderContext FONT_CONTEXT = new FontRenderContext(null, true, true);
    private static final int MEDIAN_CAP_MIN_REGIONS = 3;
    private static final double MEDIAN_CAP_FACTOR = 1.35;
    private static final double MEDIAN_FLOOR_FACTOR = .75;
    /** Translation typeset at no less than this share of the source glyph size (CJK sources, see glyphFloor). */
    private static final double GLYPH_FLOOR_FACTOR = .75;
    /** Spaced scripts: sqrt(area / letters) is about 0.9 of the source font size; aim at three quarters of it. */
    private static final double LATIN_FLOOR_FACTOR = .7;
    /** Growth seeds for the floor: the whole start box, then its middle 60% and 35% (see raiseToFloor). */
    private static final double[] SEED_BANDS = {1, .6, .35};
    private static final java.util.Set<String> SQUARE_GLYPH_SOURCES = java.util.Set.of("ja", "zh-Hans", "zh-Hant", "ko");
    /** Below this share of source ink inside the balloon the text sits on artwork: the original is preserved. */
    private static final double MIN_ENCLOSED_INK = .25;
    /** Share of a big lettering's ink that a flat clean must reach for it to be retyped as ordinary text. */
    private static final double ORDINARY_LETTERING_INK = .9;
    private static final int BLACK = 0xff000000, WHITE = 0xffffffff;
    private static final int[] COLOR_CHANNEL_SHIFTS = {16, 8, 0};
    /** Pixels added around an inpainted box so antialiased source strokes are reconstructed too. */
    private static final int INPAINT_MARGIN = 4;
    /** Slant of hand-drawn lettering below which it is drawn upright, and the most it is followed. */
    private static final double MIN_TILT = .05, MAX_TILT = .5;
    private final BundledRenderingFonts fonts;
    private final CleanBoxPainter boxes = new CleanBoxPainter();
    private final Inpainter inpainter;
    private final LineObserver observer;

    /** Optional offline diagnostics for the final drawing only. No source or translation text. */
    interface LineObserver {
        void record(UUID region, Rectangle2D bounds, boolean insertedHyphen);
    }

    public PageRasterPainter(BundledRenderingFonts fonts) { this(fonts, null); }

    /** {@code inpainter} may be null: text over artwork then keeps its original lettering. */
    public PageRasterPainter(BundledRenderingFonts fonts, Inpainter inpainter) {
        this(fonts, inpainter, null);
    }

    PageRasterPainter(BundledRenderingFonts fonts, Inpainter inpainter, LineObserver observer) {
        this.observer = observer;
        if (fonts == null) throw new RenderPaintingException(INVALID_INPUT);
        this.fonts = fonts;
        this.inpainter = inpainter;
    }

    public List<RenderManifest.Placement> paint(BufferedImage image, RenderRequest request) {
        try { return paintVerifiedRaster(image, request); }
        catch (RenderPaintingException error) { throw error; }
        catch (RuntimeException error) { throw new RenderPaintingException(UNAVAILABLE); }
    }

    private List<RenderManifest.Placement> paintVerifiedRaster(BufferedImage image, RenderRequest request) {
        var regions = boxes.prepare(image, request);
        if (regions.isEmpty()) return List.of();
        var placements = new ArrayList<RenderManifest.Placement>(regions.size());
        var backgroundRow = new int[image.getWidth()];
        // Antialiasing is evaluated on one row only. Transfer is explicitly restricted to OCR pixel-center spans.
        var canvas = new BufferedImage(image.getWidth(), 1, BufferedImage.TYPE_INT_ARGB);
        var policy = request.policy();
        var plans = new Plan[regions.size()];
        var preserved = new boolean[regions.size()];
        var kept = new boolean[regions.size()];
        var inpaint = new boolean[regions.size()];
        var lettering = new boolean[regions.size()];
        var letteringPlans = new Plan[regions.size()];
        for (int i = 0; i < plans.length; i++) {
            CleanBoxPainter.checkInterrupted();
            var region = regions.get(i);
            // Hand-drawn shouts are planned apart: their size follows their own drawing, not the page median. Only
            // lettering that ordinary text cannot replace cleanly: big text whose ink sits (almost) whole in a box or on
            // plain paper (a page of instructions, a cover subtitle) stays ordinary text, without the heavy face; when
            // part of it runs over the art or out of its balloon the flat clean would leave pieces behind.
            if (letters(region, request)) {
                Plan ordinary = region.mask().enclosedInk() < ORDINARY_LETTERING_INK ? null
                    : planFor(region, request, policy.maximumFontPx());
                if (ordinary == null) {
                    lettering[i] = inpaint[i] = true;
                    letteringPlans[i] = planLettering(region, request, false);
                    continue;
                }
            }
            // Drawn text that is not speech (sound effects, screens, signs) keeps its drawing.
            if (request.drawnHints().contains(region.region().id())) { preserved[i] = kept[i] = true; continue; }
            inpaint[i] = inpaints(region, request);
            preserved[i] = !inpaint[i] && preserveOriginal(region);
            if (!preserved[i]) plans[i] = plan(region, request, policy.maximumFontPx(), inpaint[i]);
        }
        // Text rebuilt over the art is one lettering: a box that holds most of other text regions is text the OCR joined
        // from several places (labels of drawn screens side by side, across panels), and rebuilding it would erase those
        // regions and the art between them. It keeps its original, decided before any growth: kept as drawn, it is no
        // obstacle to the balloons inside it, which are drawn as usual.
        var swallowed = new boolean[regions.size()];
        for (int i = 0; i < plans.length; i++) {
            boolean rebuilt = lettering[i] ? letteringPlans[i] != null : inpaint[i] && plans[i] != null;
            if (!rebuilt || !swallows(regions, i)) continue;
            swallowed[i] = preserved[i] = true;
            lettering[i] = false;
            letteringPlans[i] = null;
            plans[i] = null;
        }
        var obstacles = new ArrayList<CleanBoxPainter.CleanRegion>(regions.size());
        for (int i = 0; i < regions.size(); i++) if (!swallowed[i]) obstacles.add(regions.get(i));
        int cap = fontCap(plans, policy);
        if (cap < policy.maximumFontPx()) {
            for (int i = 0; i < plans.length; i++) {
                if (plans[i] != null && plans[i].size() > cap) plans[i] = plan(regions.get(i), request, cap, inpaint[i]);
            }
        }
        var fixedSize = new boolean[regions.size()];
        for (int i = 0; i < plans.length; i++) fixedSize[i] = preserved[i] || inpaint[i];
        raiseToFloor(image, regions, obstacles, plans, fixedSize, request, cap);
        // Speech the flat path still cannot fit, even grown into its balloon (lettering on paper broken up by speed
        // lines, so no balloon interior holds it), is rebuilt by the inpainter and retyped in its own box.
        for (int i = 0; i < plans.length; i++) {
            if (plans[i] != null || inpaint[i] || preserved[i] || lettering[i] || inpainter == null
                || !request.captionHints().contains(regions.get(i).region().id())) continue;
            var fallback = plan(regions.get(i), request, cap, true);
            if (fallback != null) { inpaint[i] = true; plans[i] = fallback; }
        }
        // Last resort, as a letterer does in a narrow balloon: words break at their syllables, with a hyphen.
        for (int i = 0; i < plans.length; i++) {
            if (plans[i] != null || preserved[i] || lettering[i]) continue;
            plans[i] = plan(regions.get(i), request, cap, inpaint[i], true);
        }
        // Then type a little smaller than the original lettering (a translation longer than its source), whole
        // words first, syllables only if that is not enough.
        for (int i = 0; i < plans.length; i++) {
            if (plans[i] != null || preserved[i] || lettering[i]) continue;
            plans[i] = plan(regions.get(i), request, cap, inpaint[i], false, true);
            if (plans[i] == null) plans[i] = plan(regions.get(i), request, cap, inpaint[i], true, true);
        }
        // Still nothing: tighter leading in the balloon grown as far as its flat paper goes, at the smaller minimum —
        // a balloon the translation barely fits, which the face's own line height overflows by a few pixels.
        for (int i = 0; i < plans.length; i++) {
            if (plans[i] != null || preserved[i] || lettering[i] || inpaint[i]) continue;
            plans[i] = compact(image, regions, obstacles, i, plans, request, cap);
        }
        for (int i = 0; i < plans.length; i++) {
            if (plans[i] != null && !inpaint[i] && !preserved[i])
                plans[i] = recomposeSmallText(image, regions, obstacles, plans, i, request, cap);
        }
        for (int i = 0; i < plans.length; i++) if (lettering[i]) plans[i] = letteringPlans[i];
        // Reserve both rows before cleanup. A detected frame must never reach rectangular inpainting,
        // even when the translation cannot be split or the background is unsafe.
        var divided = new DividedCaption[plans.length];
        for (int i = 0; i < plans.length; i++) {
            if (plans[i] == null) continue;
            var caption = DividedCaption.detect(image, regions.get(i).polygon());
            if (caption == null) continue;
            divided[i] = caption;
            plans[i] = caption.onPaper(image) && isolated(regions, plans, i)
                ? planDivided(regions.get(i), request, caption, cap) : null;
        }
        // The subtitle may overlap the lower edge of a coloured logo. Its two rows are
        // cleaned independently so the rectangle is never handed to the inpainter.
        var outlined = new OutlinedRows[plans.length];
        for (int i = 0; i < plans.length; i++) {
            if (kept[i] || swallowed[i] || divided[i] != null) continue;
            var region = regions.get(i);
            var text = region.region();
            int logo = -1;
            if (lettering[i] && plans[i] != null) {
                for (int j = 0; j < regions.size(); j++) {
                    if (j != i && preserved[j] && plans[j] == null && OutlinedRows.logo(image, regions.get(j), region)) {
                        logo = j;
                        break;
                    }
                }
            }
            var credits = plans[i] == null && !preserved[i] && !inpaint[i] && region.limit() == null
                ? OutlinedRows.credits(text.sourceText(), text.translatedText()) : null;
            if (logo < 0 && credits == null) continue;
            // Even a failed layout must not send an overlapping rectangle to inpainting.
            plans[i] = null;
            if (!isolated(regions, plans, i, logo)) continue;
            var rows = OutlinedRows.detect(image, region.polygon(), credits != null);
            if (rows == null) continue;
            var candidate = planRows(region, request, credits == null ? text.translatedText().strip() : credits,
                rows.room(0), rows.room(1), region.polygon().bounds(), policy.maximumFontPx(), rows);
            if (candidate == null) continue;
            plans[i] = candidate;
            outlined[i] = rows;
            if (logo >= 0) kept[logo] = true;
        }
        // Halo sets are computed on the untouched raster, so no region erases text another one already drew.
        var halos = new ArrayList<List<Integer>>(plans.length);
        for (int i = 0; i < plans.length; i++) {
            var reserved = new ArrayList<RasterPolygon.Bounds>();
            for (int j = 0; j < plans.length; j++) if (j != i && plans[j] != null) reserved.add(plans[j].clipBox());
            halos.add(plans[i] == null || inpaint[i] || divided[i] != null || outlined[i] != null ? List.of() : CleanBoxPainter.halo(image, regions.get(i), reserved));
        }
        // Speech over artwork: the artwork under it is reconstructed before any text is drawn. If that fails the
        // region keeps its original lettering, exactly as without an inpainter.
        for (int i = 0; i < plans.length; i++) {
            if (!inpaint[i] || plans[i] == null || divided[i] != null || outlined[i] != null) continue;
            CleanBoxPainter.checkInterrupted();
            var bounds = regions.get(i).polygon().bounds();
            // The text's own corners: a slanted lettering's axis-aligned box is mostly art that must stay.
            var vertices = regions.get(i).region().polygon();
            var quad = new double[8];
            for (int v = 0; v < 4; v++) {
                quad[2 * v] = vertices.get(v).x() * image.getWidth();
                quad[2 * v + 1] = vertices.get(v).y() * image.getHeight();
            }
            int[] box = {bounds.left() - INPAINT_MARGIN, bounds.top() - INPAINT_MARGIN,
                bounds.right() + INPAINT_MARGIN, bounds.bottom() + INPAINT_MARGIN};
            var frames = FrameLines.capture(image, box);
            if (!inpainter.inpaint(image, box, quad)) plans[i] = null;
            else frames.restore(image);
        }
        for (int i = 0; i < plans.length; i++) {
            CleanBoxPainter.checkInterrupted();
            var region = regions.get(i);
            var plan = plans[i];
            if (plan == null && divided[i] == null && !preserved[i] && !inpaint[i] && region.limit() != null
                && !unsupportedControl(region.region().translatedText()) && isolated(regions, plans, i)) {
                var caption = SteppedCaption.detect(image, region);
                if (caption != null) {
                    var candidate = compose(region.region().translatedText().strip(), request.pair().target(),
                        caption.room(), policy, cap, caption.room(), false, false, readableMinimum(region), false, Spacing.INK_BOUNDS);
                    if (candidate != null && fitsPolygon(candidate, region.polygon())) {
                        caption.erase(image, region.polygon());
                        draw(image, canvas, region, candidate.clipBox(), candidate.lines(), BLACK, 0, 0);
                        placements.add(new RenderManifest.Placement(region.region().id(), false, candidate.size()));
                        continue;
                    }
                }
            }
            if (plan == null && !preserved[i] && !inpaint[i] && divided[i] == null && region.limit() == null
                && !UnchangedText.unchanged(region.region().sourceText(), region.region().translatedText())
                && isolated(regions, plans, i)) {
                var strokes = OverlappingLettering.detect(image, region.polygon(), StrayLetters.reach(region));
                if (strokes != null) {
                    var room = strokes.room();
                    var candidate = compose(region.region().translatedText().strip(), request.pair().target(),
                        room, policy, cap, room, false, false, readableMinimum(region), false, Spacing.INK_BOUNDS);
                    if (candidate != null) {
                        strokes.erase(image);
                        var original = region.region().sourceText().strip();
                        if ("ja".equals(request.pair().source()) && original.length() >= 2 && original.length() <= 6
                            && original.codePoints().allMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HIRAGANA)) {
                            var area = RepeatedLettering.window(region.polygon().bounds(), strokes.rowHeight());
                            if (clearOfNeighbours(regions, plans, i, -1, area)) RepeatedLettering.erase(image, strokes, area);
                        }
                        draw(image, canvas, region, room, candidate.lines(), BLACK, 0, 0);
                        placements.add(new RenderManifest.Placement(region.region().id(), false, candidate.size()));
                        continue;
                    }
                }
            }
            if (plan == null && preserved[i] && !kept[i] && !swallowed[i] && region.limit() == null
                && !UnchangedText.unchanged(region.region().sourceText(), region.region().translatedText())
                && isolated(regions, plans, i)) {
                var heading = FramedHeading.detect(image, region.polygon());
                if (heading != null) {
                    var room = heading.room();
                    var title = compose(region.region().translatedText().strip(), request.pair().target(),
                        room, policy, cap, room, false, false, readableMinimum(region), false, Spacing.INK_BOUNDS);
                    if (title != null) {
                        heading.erase(image);
                        draw(image, canvas, region, room, title.lines(), BLACK, 0, 0);
                        placements.add(new RenderManifest.Placement(region.region().id(), false, title.size()));
                        continue;
                    }
                }
                var candidate = planLettering(region, request, true);
                if (candidate != null && fitsPolygon(candidate, region.polygon()) && IsolatedLettering.erase(image, region)) {
                    draw(image, canvas, region, candidate.clipBox(), candidate.lines(), BLACK, 0, 0);
                    placements.add(new RenderManifest.Placement(region.region().id(), false, candidate.size()));
                    continue;
                }
            }
            if (!kept[i] && !swallowed[i] && !inpaint[i] && region.limit() == null
                && (plan == null || plan.size() < readableMinimum(region))) {
                var label = freeLabel(image, canvas, regions, plans, i, request, cap);
                if (label != null) { placements.add(label); continue; }
            }
            if (plan == null) {
                // Not drawn (no fit, text over artwork, or nothing to replace): the original stays untouched.
                placements.add(new RenderManifest.Placement(region.region().id(), true, 0, kept[i]));
                continue;
            }
            if (outlined[i] != null) {
                outlined[i].erase(image);
                draw(image, canvas, region, plan.clipBox(), plan.lines(), BLACK, WHITE, 2);
                outlined[i].protect(image);
            } else if (divided[i] != null) {
                divided[i].erase(image);
                draw(image, canvas, region, plan.clipBox(), plan.lines(), BLACK, 0, 0);
            } else if (inpaint[i]) {
                // Over reconstructed artwork: dark lettering with a light outline, readable on any drawing.
                draw(image, canvas, region, plan.clipBox(), plan.lines(), BLACK, WHITE,
                    lettering[i] ? letteringOutline(plan.size()) : outline(plan.size()));
            } else {
                var before = snapshot(image, region, plan);
                boxes.fillMasked(image, region, halos.get(i));
                if (plan.grown()) fillBox(image, plan.clipBox(), region.argb());
                // Letters of the source the mask kept as art (a stroke running out of the box) go with the others.
                StrayLetters.erase(image, region, (x, y) -> before.pixel(image, x, y));
                int current = i;
                StackedRepeat.erase(image, region.polygon(), region.region().sourceText(),
                    (x, y) -> before.pixel(image, x, y), area -> !clearOfNeighbours(regions, plans, current, -1, area));
                OutlinedInitial.erase(image, region.polygon(), region.region().sourceText(), (x, y) -> before.pixel(image, x, y));
                PairedPunctuation.erase(image, region.polygon(), region.region().sourceText(), region.argb(),
                    (x, y) -> before.pixel(image, x, y));
                // Never type over the source lettering: when the flat clean left too much of it where the new text goes
                // (letters the mask took for art), the region is put back as it was and keeps its original.
                if (leftover(before, image, region, plan.clipBox()) > MAX_LEFTOVER_INK) {
                    restore(image, before);
                    placements.add(new RenderManifest.Placement(region.region().id(), true, 0, false));
                    continue;
                }
                draw(image, canvas, region, plan.clipBox(), plan.lines(), contrast(region.argb()), 0, 0);
            }
            placements.add(new RenderManifest.Placement(region.region().id(), false, plan.size()));
        }
        return List.copyOf(placements);
    }

    /**
     * Text this painter erases by inpainting instead of a flat fill: speech/caption over artwork (render hint + mask),
     * or any translated text in a balloon with a screentone background, where a flat fill leaves a patch.
     */
    private boolean inpaints(CleanBoxPainter.CleanRegion region, RenderRequest request) {
        var text = region.region();
        if (inpainter == null || UnchangedText.unchanged(text.sourceText(), text.translatedText())) return false;
        if (region.mask().screentone() && region.mask().enclosedInk() >= MIN_ENCLOSED_INK) return true;
        return request.captionHints().contains(text.id()) && region.mask().enclosedInk() < MIN_ENCLOSED_INK;
    }

    private RenderManifest.Placement freeLabel(BufferedImage image, BufferedImage canvas,
            List<CleanBoxPainter.CleanRegion> regions, Plan[] plans, int i, RenderRequest request, int cap) {
        var region = regions.get(i);
        var text = region.region();
        if (!"ja".equals(request.pair().source()) || UnchangedText.unchanged(text.sourceText(), text.translatedText()))
            return null;
        var mask = FreeLettering.detect(image, region);
        if (mask == null) return null;
        var room = mask.room(regions, i);
        if (room == null) return null;
        for (int j = 0; j < plans.length; j++)
            if (i != j && plans[j] != null && mask.intersects(plans[j].clipBox(), room)) return null;
        var label = compose(text.translatedText().strip(), request.pair().target(), room, request.policy(),
            cap, room, false, mask.outlined(), readableMinimum(region), false, Spacing.INK_BOUNDS);
        if (label == null) return null;
        mask.erase(image);
        draw(image, canvas, region, room, label.lines(), BLACK, WHITE, mask.outlined() ? 2 : 0);
        return new RenderManifest.Placement(text.id(), false, label.size());
    }

    private Plan planDivided(CleanBoxPainter.CleanRegion region, RenderRequest request, DividedCaption caption, int cap) {
        return planRows(region, request, region.region().translatedText().strip(),
            caption.upper(), caption.lower(), caption.box(), cap, null);
    }

    private Plan planRows(CleanBoxPainter.CleanRegion region, RenderRequest request, String text,
                          RasterPolygon.Bounds upper, RasterPolygon.Bounds lower, RasterPolygon.Bounds clip,
                          int cap, OutlinedRows rows) {
        boolean heavy = rows != null;
        var target = request.pair().target();
        // Bound repeated layout passes to short labels.
        if (text.chars().filter(c -> c == ' ').count() > 12) return null;
        int readable = Math.max(request.policy().minimumFontPx(), readableMinimum(region));
        int minimum = readable;
        Plan best = null;
        boolean preferred = false;
        for (int split = 1; split < text.length() - 1; split++) {
            if (text.charAt(split) != ' ' || text.charAt(split - 1) == ' ') continue;
            // Keep a numbered prefix or a quoted title together when both halves remain readable.
            boolean boundary = heavy && ":”»\"".indexOf(text.charAt(split - 1)) >= 0;
            if (preferred && !boundary) continue;
            int floor = boundary && !preferred ? readable : minimum;
            var top = compose(text.substring(0, split), target, upper, request.policy(), cap,
                upper, false, heavy, floor, false, Spacing.INK_BOUNDS);
            if (top == null) continue;
            var bottom = compose(text.substring(split + 1), target, lower, request.policy(), cap,
                lower, false, heavy, floor, false, Spacing.INK_BOUNDS);
            if (bottom == null) continue;
            if (rows != null) {
                top = fitWords(rows, text.substring(0, split), target, upper, top, floor);
                if (top == null) continue;
                bottom = fitWords(rows, text.substring(split + 1), target, lower, bottom, floor);
                if (bottom == null) continue;
            }
            int size = Math.min(top.size(), bottom.size());
            var lines = new ArrayList<>(top.lines());
            lines.addAll(bottom.lines());
            preferred = boundary;
            best = new Plan(size, lines, clip, false);
            minimum = size + 1;
        }
        return best;
    }

    private Plan fitWords(OutlinedRows rows, String text, String target, RasterPolygon.Bounds room, Plan plan, int floor) {
        String[] words = text.split(" +");
        if (plan.lines().size() != 1 || words.length == 0) return null;
        for (int size = plan.size(); size >= floor; size--) {
            CleanBoxPainter.checkInterrupted();
            boolean bold = !rows.hasAddress();
            var font = bold ? fonts.letteringFontFor(target, size) : fonts.fontFor(target, size);
            var line = new TextLayout(attributed(text, font, bold).getIterator(), FONT_CONTEXT).getBounds();
            double baseline = (room.top() + room.bottom() - line.getHeight()) / 2 - line.getMinY();
            int slack = Math.min(6, (int) ((room.bottom() - room.top() - line.getHeight()) / 2));
            for (int step = 0; step <= 2 * slack; step++) {
                int dy = step % 2 == 0 ? step / 2 : -(step + 1) / 2;
                int start = room.left();
                var placed = new ArrayList<GlyphLine>();
                for (String word : words) {
                    if (word.isBlank()) return null;
                    var glyphs = new TextLayout(attributed(word, font, bold).getIterator(), FONT_CONTEXT);
                    Shape shape = glyphs.getOutline(AffineTransform.getTranslateInstance(0, baseline));
                    var b = shape.getBounds();
                    if (b.isEmpty() || b.y + dy < room.top() || b.y + b.height + dy > room.bottom()) break;
                    int last = placed.isEmpty() ? room.right() : start + 3 * size;
                    int x = rows.position(shape, room, start, last, dy);
                    if (x < 0) break;
                    var shifted = AffineTransform.getTranslateInstance(x - b.x, dy).createTransformedShape(shape);
                    placed.add(new GlyphLine(shifted, shifted.getBounds2D(), false));
                    start = x + b.width + Math.max(3, size / 3);
                }
                if (placed.size() == words.length) return new Plan(size, placed, room, false);
            }
        }
        return null;
    }

    private Plan plan(CleanBoxPainter.CleanRegion region, RenderRequest request, int maximumFontPx, boolean inpainted) {
        return plan(region, request, maximumFontPx, inpainted, false);
    }

    /** {@code syllables}: words may break at their syllables (last resort, see {@link #compose}). */
    private Plan plan(CleanBoxPainter.CleanRegion region, RenderRequest request, int maximumFontPx, boolean inpainted, boolean syllables) {
        return plan(region, request, maximumFontPx, inpainted, syllables, false);
    }

    /** {@code smaller}: the minimum may go down to {@link #SOURCE_SIZE_SHARE} of the source lettering (last resort). */
    private Plan plan(CleanBoxPainter.CleanRegion region, RenderRequest request, int maximumFontPx, boolean inpainted,
                      boolean syllables, boolean smaller) {
        if (!inpainted) return planFor(region, request, maximumFontPx, syllables, smaller);
        // The whole box is reconstructed, so text may use the polygon's inscribed box (no balloon mask), leaving
        // room for the outline; it is clipped to the inpainted box.
        var bounds = region.polygon().bounds();
        var clip = new RasterPolygon.Bounds(bounds.left() - INPAINT_MARGIN, bounds.top() - INPAINT_MARGIN,
            bounds.right() + INPAINT_MARGIN, bounds.bottom() + INPAINT_MARGIN);
        var box = region.polygon().interiorBox(request.policy().paddingPx());
        int minimum = minimumFor(region, request.policy(), smaller);
        var plan = compose(region.region().translatedText(), request.pair().target(), box, request.policy(), maximumFontPx, clip, false, false, minimum, syllables);
        if (plan != null) return plan;
        // Everything inside the clip is reconstructed: text that does not fit the OCR box may use all of it.
        int padding = request.policy().paddingPx();
        var whole = new RasterPolygon.Bounds(clip.left() + padding, clip.top() + padding, clip.right() - padding, clip.bottom() - padding);
        return compose(region.region().translatedText(), request.pair().target(), whole, request.policy(), maximumFontPx, clip, false, false, minimum, syllables);
    }

    private static int outline(int fontSize) { return Math.max(2, Math.round(fontSize / 8f)); }

    /** Shouts get a heavier light outline, closer to hand-drawn lettering. */
    private static int letteringOutline(int fontSize) { return Math.max(3, Math.round(fontSize / 5f)); }

    /** Hand-drawn lettering of a sentence (render hint) that this painter can erase by inpainting and retype. */
    private boolean letters(CleanBoxPainter.CleanRegion region, RenderRequest request) {
        var text = region.region();
        return inpainter != null && request.letteringHints().contains(text.id())
            && !UnchangedText.unchanged(text.sourceText(), text.translatedText());
    }

    /**
     * A shout in the heavy face, filling the original drawing's own box and slanted like it: the box follows the OCR
     * polygon's sides (not the axis-aligned bounds), the text is composed upright in it and rotated by the polygon's
     * tilt from the nearest axis. Isolated strokes must follow their actual slant, with no reconstructed
     * margin available. The inpainting path limits tilt to {@link #MAX_TILT} radians.
     */
    private Plan planLettering(CleanBoxPainter.CleanRegion region, RenderRequest request, boolean isolated) {
        var vertices = region.region().polygon();
        int width = request.source().widthPx(), height = request.source().heightPx();
        double[] xs = new double[4], ys = new double[4];
        for (int k = 0; k < 4; k++) { xs[k] = vertices.get(k).x() * width; ys[k] = vertices.get(k).y() * height; }
        double ax = xs[1] - xs[0], ay = ys[1] - ys[0], bx = xs[2] - xs[1], by = ys[2] - ys[1];
        double lengthA = Math.hypot(ax, ay), lengthB = Math.hypot(bx, by);
        double angleA = Math.atan2(ay, ax);
        double tilt = angleA - Math.round(angleA / (Math.PI / 2)) * (Math.PI / 2);
        if (!isolated && Math.abs(tilt) < MIN_TILT) tilt = 0;
        if (!isolated) tilt = Math.clamp(tilt, -MAX_TILT, MAX_TILT);
        // Side A runs along x when its angle is nearer the horizontal axis.
        boolean aHorizontal = Math.abs(Math.cos(angleA)) >= Math.abs(Math.sin(angleA));
        double boxWidth = aHorizontal ? lengthA : lengthB, boxHeight = aHorizontal ? lengthB : lengthA;
        double cx = (xs[0] + xs[1] + xs[2] + xs[3]) / 4, cy = (ys[0] + ys[1] + ys[2] + ys[3]) / 4;
        int padding = isolated ? 0 : request.policy().paddingPx();
        var box = new RasterPolygon.Bounds((int) Math.round(cx - boxWidth / 2) + padding, (int) Math.round(cy - boxHeight / 2) + padding,
            (int) Math.round(cx + boxWidth / 2) - padding, (int) Math.round(cy + boxHeight / 2) - padding);
        var bounds = region.polygon().bounds();
        var clip = new RasterPolygon.Bounds(bounds.left() - INPAINT_MARGIN, bounds.top() - INPAINT_MARGIN,
            bounds.right() + INPAINT_MARGIN, bounds.bottom() + INPAINT_MARGIN);
        Plan upright;
        var text = region.region().translatedText();
        var policy = request.policy();
        if (isolated) {
            if (text.isBlank() || unsupportedControl(text)) return null;
            upright = compose(text.strip(), request.pair().target(), box, policy, policy.maximumFontPx(), clip,
                false, true, readableMinimum(region), false, Spacing.INK_BOUNDS);
        } else {
            // A title or big shout may reach the source size, past the ceiling for speech.
            int maximum = Math.clamp(sourcePitch(region), policy.maximumFontPx(), policy.largestFontPx());
            upright = compose(text, request.pair().target(), box, policy, maximum, clip, false, true, minimumFor(region, policy));
        }
        if (upright == null || tilt == 0) return upright;
        var rotate = AffineTransform.getRotateInstance(tilt, cx, cy);
        var lines = new ArrayList<GlyphLine>(upright.lines().size());
        for (var line : upright.lines()) {
            var shape = rotate.createTransformedShape(line.outline());
            lines.add(new GlyphLine(shape, shape.getBounds2D(), line.insertedHyphen()));
        }
        return new Plan(upright.size(), List.copyOf(lines), clip, false);
    }

    /** Unchanged lettering and text drawn over artwork (little source ink inside a balloon) keep the original. */
    private static boolean preserveOriginal(CleanBoxPainter.CleanRegion region) {
        var text = region.region();
        return UnchangedText.unchanged(text.sourceText(), text.translatedText())
            || region.mask().enclosedInk() < MIN_ENCLOSED_INK;
    }

    private Plan planFor(CleanBoxPainter.CleanRegion region, RenderRequest request, int maximumFontPx) {
        return planFor(region, request, maximumFontPx, false);
    }

    private Plan planFor(CleanBoxPainter.CleanRegion region, RenderRequest request, int maximumFontPx, boolean syllables) {
        return planFor(region, request, maximumFontPx, syllables, false);
    }

    private Plan planFor(CleanBoxPainter.CleanRegion region, RenderRequest request, int maximumFontPx, boolean syllables,
                         boolean smaller) {
        var text = region.region().translatedText();
        var target = request.pair().target();
        // The layout box is the polygon's inscribed box shrunk until it lies on balloon interior only.
        var padded = region.mask().fit(region.polygon().interiorBox(request.policy().paddingPx()));
        int minimum = minimumFor(region, request.policy(), smaller);
        var plan = compose(text, target, padded, request.policy(), maximumFontPx, padded, false, false, minimum, syllables);
        // Edge letters completed by the mask (outlined/glowing lettering) may free more room: keep the bigger text.
        var completed = region.mask().fitCompleted(region.polygon().interiorBox(request.policy().paddingPx()));
        if (!completed.equals(padded)) {
            var other = compose(text, target, completed, request.policy(), maximumFontPx, completed, false, false, minimum, syllables);
            if (other != null && (plan == null || other.size() > plan.size())) plan = other;
        }
        if (plan != null || request.policy().paddingPx() == 0) return plan;
        // A tight bubble gets a second chance with the whole inscribed box before the text is given up on.
        var whole = region.mask().fit(region.polygon().interiorBox(0));
        return compose(text, target, whole, request.policy(), maximumFontPx, whole, false, false, minimum, syllables);
    }

    /**
     * Compact-leading plan in the region's detected balloon grown into flat paper, clear of the other regions' plans;
     * outside a balloon, try the original box first and then the cleaning halo on clear paper.
     */
    private Plan compact(BufferedImage image, List<CleanBoxPainter.CleanRegion> regions,
                         List<CleanBoxPainter.CleanRegion> obstacles, int i, Plan[] plans,
                         RenderRequest request, int cap) {
        var region = regions.get(i);
        var policy = request.policy();
        var claimed = new ArrayList<RasterPolygon.Bounds>();
        for (int j = 0; j < plans.length; j++) if (j != i && plans[j] != null) claimed.add(plans[j].clipBox());
        var start = region.mask().fit(region.polygon().interiorBox(0));
        var box = region.polygon().bounds();
        int limit = Math.max(box.right() - box.left(), box.bottom() - box.top());
        // Start free text in its own box.
        var grown = region.limit() == null ? start : BalloonExpansion.expand(image, region, obstacles, claimed, start, limit);
        var padded = new RasterPolygon.Bounds(grown.left() + policy.paddingPx(), grown.top() + policy.paddingPx(),
            grown.right() - policy.paddingPx(), grown.bottom() - policy.paddingPx());
        int minimum = minimumFor(region, policy, true);
        var text = region.region().translatedText();
        var target = request.pair().target();
        var plan = compose(text, target, padded, policy, cap, grown, !grown.equals(start), false, minimum, false, Spacing.COMPACT);
        if (plan == null) plan = compose(text, target, padded, policy, cap, grown, !grown.equals(start), false, minimum, true, Spacing.COMPACT);
        // At a curved balloon edge, shrinking the whole box can discard every row even though
        // the padded seed retained a safe strip. Fit actual glyphs there without growing the clean.
        if (plan == null && region.limit() != null && start.left() == start.right() && policy.paddingPx() > 0) {
            var strip = region.mask().fit(region.polygon().interiorBox(policy.paddingPx()));
            if (claimed.stream().noneMatch(other -> overlaps(strip, other))) {
                plan = compose(text, target, strip, policy, cap, strip, false, false,
                    Math.max(minimum, readableMinimum(region)), false, Spacing.INK_BOUNDS);
            }
        }
        if (plan != null || Math.min(box.right() - box.left(), box.bottom() - box.top()) < policy.minimumFontPx()
            || region.mask().enclosedInk() < ORDINARY_LETTERING_INK || unsupportedControl(text) || text.isBlank()) return plan;

        // A shallow caption may use the paper up to the cleaning halo. A balloon has its own boundary.
        // Round the source pitch up for the quality floor, since raster coordinates round to pixels.
        int readable = readableMinimum(region);
        if (readable > cap) return null;
        int reach = region.limit() == null ? CleanBoxPainter.HALO_PX : limit;
        for (double fraction : SEED_BANDS) {
            var seed = centralBand(start, fraction);
            if (seed == null) continue;
            var room = BalloonExpansion.expand(image, region, obstacles, claimed, seed, reach);
            if (claimed.stream().anyMatch(other -> overlaps(room, other))) continue;
            plan = compose(text.strip(), target, room, policy, cap, room, !room.equals(start), false,
                readable, false, Spacing.INK_BOUNDS);
            if (plan != null) return plan;
        }
        return null;
    }

    // In a wide, pointed balloon the ends block vertical growth. Start from the middle columns instead.
    private static RasterPolygon.Bounds centralBand(RasterPolygon.Bounds box, double fraction) {
        int width = box.right() - box.left();
        if (width <= box.bottom() - box.top()) return band(box, fraction);
        int inset = (int) ((1 - fraction) * width / 2);
        return new RasterPolygon.Bounds(box.left() + inset, box.top(), box.right() - inset, box.bottom());
    }

    private Plan recomposeSmallText(BufferedImage image, List<CleanBoxPainter.CleanRegion> regions,
                                    List<CleanBoxPainter.CleanRegion> obstacles, Plan[] plans, int i,
                                    RenderRequest request, int cap) {
        var region = regions.get(i);
        var source = request.source();
        int readable = RenderTextCounts.readableFontPx(region.region().sourceText(),
            region.region().polygon(), source.widthPx(), source.heightPx());
        var current = plans[i];
        if (current.size() >= readable) return current;
        var box = region.polygon().bounds();
        int width = box.right() - box.left(), height = box.bottom() - box.top();
        var policy = request.policy();
        // Isolated single-line display type on a cover or credit sheet follows its own lettering.
        // Only a heading spanning most of the page can use the title ceiling.
        if (current.size() == cap && current.lines().size() == 1 && request.bubbles().isEmpty()
            && box.top() < source.heightPx() / 3 && width >= 4 * height && sourcePitch(region) >= height
            && isolated(regions, plans, i)) {
            int ceiling = width * 2 >= source.widthPx() ? policy.largestFontPx() : policy.maximumFontPx();
            var heading = improveSmallText(region, request, current, Math.min(ceiling, readable), current.clipBox(), current.grown());
            if (heading.lines().size() == 1) return heading;
        }
        int target = Math.min(cap, readable);
        var best = improveSmallText(region, request, current, target, current.clipBox(), current.grown());
        if (best.size() >= target || region.limit() == null || height <= width || !current.grown()) return best;

        // Widening the middle of an oval first can leave only a shallow strip. Try taller
        // bands with syllable breaks, reserving every other plan already on the page.
        var claimed = new ArrayList<RasterPolygon.Bounds>();
        for (int j = 0; j < plans.length; j++) if (j != i && plans[j] != null) claimed.add(plans[j].clipBox());
        var start = region.mask().fit(region.polygon().interiorBox(0));
        for (double fraction : SEED_BANDS) {
            var seed = band(start, fraction);
            if (seed == null) continue;
            var room = BalloonExpansion.expand(image, region, obstacles, claimed, seed, height);
            if (claimed.stream().anyMatch(other -> overlaps(room, other))) continue;
            best = improveSmallText(region, request, best, target, room, true);
            if (best.size() >= target) break;
        }
        return best;
    }

    /** Reuse the verified paper and clip. Never expand the cleanup or change a successful plan for a smaller one. */
    private Plan improveSmallText(CleanBoxPainter.CleanRegion region, RenderRequest request, Plan current, int target,
                                  RasterPolygon.Bounds clip, boolean grown) {
        if (current.size() >= target) return current;
        int pad = grown ? request.policy().paddingPx() : 0;
        var room = new RasterPolygon.Bounds(clip.left() + pad, clip.top() + pad, clip.right() - pad, clip.bottom() - pad);
        var text = region.region().translatedText();
        var best = current;
        for (boolean syllables : new boolean[]{false, true}) {
            var candidate = compose(text, request.pair().target(), room, request.policy(), target, clip,
                grown, false, best.size() + 1, syllables, Spacing.INK_BOUNDS);
            if (candidate != null) best = candidate;
            if (best.size() == target) break;
        }
        return best;
    }

    private static int readableMinimum(CleanBoxPainter.CleanRegion region) {
        return (int) Math.ceil((sourcePitch(region) + 1) * RenderTextCounts.TOO_SMALL_SHARE);
    }

    // A tilted or skewed OCR quadrilateral can be smaller than its rotated layout box. Reject
    // the entire plan if any outline would extend beyond the one-pixel antialiasing fringe.
    private static boolean fitsPolygon(Plan plan, RasterPolygon polygon) {
        var box = polygon.bounds();
        if (!polygon.hasPixels()) return false;
        for (var line : plan.lines()) {
            var bounds = line.bounds();
            if (bounds.getMinY() < box.top() - 1 || bounds.getMaxY() > box.bottom() + 1
                || bounds.getMinX() < box.left() - 1 || bounds.getMaxX() > box.right() + 1) return false;
            for (int y = (int) Math.floor(bounds.getMinY()); y < bounds.getMaxY(); y++) {
                var span = polygon.span(Math.clamp(y, box.top(), box.bottom() - 1));
                if (span == null || line.outline().intersects(box.left() - 1, y, span.start() - box.left(), 1)
                    || line.outline().intersects(span.end() + 1, y, box.right() - span.end(), 1)) return false;
            }
        }
        return !plan.lines().isEmpty();
    }

    private static boolean isolated(List<CleanBoxPainter.CleanRegion> regions, Plan[] plans, int i) {
        return isolated(regions, plans, i, -1);
    }

    private static boolean isolated(List<CleanBoxPainter.CleanRegion> regions, Plan[] plans, int i, int ignored) {
        var box = regions.get(i).polygon().bounds();
        int margin = IsolatedLettering.MARGIN;
        var area = new RasterPolygon.Bounds(box.left() - margin, box.top() - margin, box.right() + margin, box.bottom() + margin);
        return clearOfNeighbours(regions, plans, i, ignored, area);
    }

    private static boolean clearOfNeighbours(List<CleanBoxPainter.CleanRegion> regions, Plan[] plans, int i,
                                             int ignored, RasterPolygon.Bounds area) {
        for (int j = 0; j < plans.length; j++) {
            if (i == j || j == ignored) continue;
            if (overlaps(area, regions.get(j).polygon().bounds())
                || plans[j] != null && overlaps(area, plans[j].clipBox())) return false;
        }
        return true;
    }

    private static boolean overlaps(RasterPolygon.Bounds a, RasterPolygon.Bounds b) {
        return a.left() < b.right() && a.right() > b.left() && a.top() < b.bottom() && a.bottom() > b.top();
    }

    /** Share of another region's box inside a rebuilt box from which that region counts as swallowed. */
    static final double SWALLOWED_SHARE = .5;

    /** Whether region {@code i}'s box holds at least {@link #SWALLOWED_SHARE} of another region's box. */
    static boolean swallows(List<CleanBoxPainter.CleanRegion> regions, int i) {
        var outer = regions.get(i).polygon().bounds();
        for (int j = 0; j < regions.size(); j++) {
            if (j == i) continue;
            var inner = regions.get(j).polygon().bounds();
            long width = Math.max(0, Math.min(outer.right(), inner.right()) - Math.max(outer.left(), inner.left()));
            long height = Math.max(0, Math.min(outer.bottom(), inner.bottom()) - Math.max(outer.top(), inner.top()));
            long area = (long) (inner.right() - inner.left()) * (inner.bottom() - inner.top());
            if (area > 0 && width * height >= SWALLOWED_SHARE * area) return true;
        }
        return false;
    }

    /** Median-relative ceiling so one balloon cannot be typeset several times larger than its neighbours. */
    private static int fontCap(Plan[] plans, RenderPolicy policy) {
        double median = median(plans);
        if (Double.isNaN(median)) return policy.maximumFontPx();
        return Math.clamp((int) Math.ceil(median * MEDIAN_CAP_FACTOR), policy.minimumFontPx(), policy.maximumFontPx());
    }

    /**
     * Median-relative floor. A short line in a tight OCR polygon (or one that did not fit at all) is recomposed in a
     * box grown into the flat balloon background around it. The new plan is kept only if it is strictly larger, so
     * the floor never shrinks text and never paints outside verified background.
     *
     * <p>CJK sources also get a floor from their own lettering: vertical columns are narrow, so a horizontal
     * translation confined to them comes out far smaller than the original glyphs, and the page median (made of
     * such columns) cannot notice it.
     */
    private void raiseToFloor(BufferedImage image, List<CleanBoxPainter.CleanRegion> regions,
                              List<CleanBoxPainter.CleanRegion> obstacles, Plan[] plans,
                              boolean[] preserved, RenderRequest request, int cap) {
        double median = median(plans);
        boolean squareGlyphs = SQUARE_GLYPH_SOURCES.contains(request.pair().source());
        var policy = request.policy();
        int floor = Double.isNaN(median) ? policy.minimumFontPx()
            : Math.clamp((int) Math.ceil(median * MEDIAN_FLOOR_FACTOR), policy.minimumFontPx(), cap);
        var claimed = new ArrayList<RasterPolygon.Bounds>();
        for (int i = 0; i < plans.length; i++) {
            CleanBoxPainter.checkInterrupted();
            var region = regions.get(i);
            int target = Math.max(floor, Math.min(cap, squareGlyphs ? glyphFloor(region) : (int) Math.ceil(LATIN_FLOOR_FACTOR * sourcePitch(region))));
            if (preserved[i] || plans[i] != null && plans[i].size() >= target) continue;
            // Without the page's size (a cover, a credits page), only text that did not fit at all is rescued, to the
            // minimum size, and only from a box that holds at least one glyph; text that fits keeps its box.
            if (Double.isNaN(median) && !squareGlyphs) {
                var own = region.polygon().bounds();
                if (plans[i] != null || Math.min(own.right() - own.left(), own.bottom() - own.top()) < RenderPolicy.COMFORT_FONT_PX / 2) continue;
            }
            var start = region.mask().fit(region.polygon().interiorBox(0));
            int limit = Math.max(start.bottom() - start.top(), 2 * target);
            Plan best = plans[i];
            RasterPolygon.Bounds bestBox = null;
            // A tall column in an oval balloon already touches the curved border at its ends, so it cannot widen;
            // its middle band can. Each seed is grown and the largest resulting font wins.
            for (double band : SEED_BANDS) {
                var seed = band(start, band);
                if (seed == null) continue;
                // Bands widen first (horizontal text needs width), then grow vertically into what is left.
                var grown = band == 1 ? BalloonExpansion.expand(image, region, obstacles, claimed, seed, limit)
                    : BalloonExpansion.expand(image, region, obstacles, claimed,
                        BalloonExpansion.expand(image, region, obstacles, claimed, seed, limit, false), limit);
                if (grown.equals(seed) && band == 1) continue;
                var padded = new RasterPolygon.Bounds(grown.left() + policy.paddingPx(), grown.top() + policy.paddingPx(),
                    grown.right() - policy.paddingPx(), grown.bottom() - policy.paddingPx());
                var plan = compose(region.region().translatedText(), request.pair().target(), padded, policy, cap, grown, true,
                    minimumFor(region, policy));
                if (plan != null && (best == null || plan.size() > best.size())) { best = plan; bestBox = grown; }
            }
            if (bestBox != null) { plans[i] = best; claimed.add(bestBox); }
        }
    }

    /**
     * Smallest font for a region: {@link RenderPolicy#COMFORT_FONT_PX}, or the size of its own source lettering when that
     * is smaller (a low-resolution scan, where 12 px is bigger than the original letters), never below the policy's
     * legibility floor. The size is sqrt(box area / letters), which does not depend on how lines were joined.
     */
    static int minimumFor(CleanBoxPainter.CleanRegion region, RenderPolicy policy) { return minimumFor(region, policy, false); }

    /**
     * {@code smaller}: a translation longer than its source that fits nowhere else (not in its balloon grown, nor
     * with syllables) may go down to {@link #SOURCE_SIZE_SHARE} of the original lettering, as a letterer shrinks the
     * type of a longer line; at the original size it cannot fit the same box at all.
     */
    static int minimumFor(CleanBoxPainter.CleanRegion region, RenderPolicy policy, boolean smaller) {
        long letters = region.region().sourceText().codePoints().filter(Character::isLetterOrDigit).count();
        if (letters == 0) return RenderPolicy.COMFORT_FONT_PX;
        var bounds = region.polygon().bounds();
        double pitch = Math.sqrt((double) (bounds.right() - bounds.left()) * (bounds.bottom() - bounds.top()) / letters);
        return Math.clamp((int) Math.floor((smaller ? SOURCE_SIZE_SHARE : 1) * pitch), policy.minimumFontPx(), RenderPolicy.COMFORT_FONT_PX);
    }

    static final double SOURCE_SIZE_SHARE = .75;
    /** Line spacing of the compact last resort: accents of one line clear the descenders of the line above. */
    static final double COMPACT_LINE_SPACING = 1.18;

    /** sqrt(box area / letters) of the region's source lettering, in pixels (0 without letters). */
    static int sourcePitch(CleanBoxPainter.CleanRegion region) {
        long letters = region.region().sourceText().codePoints().filter(Character::isLetterOrDigit).count();
        if (letters == 0) return 0;
        var bounds = region.polygon().bounds();
        return (int) Math.floor(Math.sqrt((double) (bounds.right() - bounds.left()) * (bounds.bottom() - bounds.top()) / letters));
    }

    /** The vertically centred share {@code fraction} of a box, full width; null when too thin to grow from. */
    private static RasterPolygon.Bounds band(RasterPolygon.Bounds box, double fraction) {
        if (fraction >= 1) return box;
        int height = (int) Math.round((box.bottom() - box.top()) * fraction);
        if (height < 4 || box.right() <= box.left()) return null;
        int top = box.top() + (box.bottom() - box.top() - height) / 2;
        return new RasterPolygon.Bounds(box.left(), top, box.right(), top + height);
    }

    /**
     * Source glyph size of square-glyph scripts, estimated as sqrt(area / characters) of the OCR box (gaps between
     * columns make it a slight overestimate, absorbed by the factor), times {@link #GLYPH_FLOOR_FACTOR}.
     */
    static int glyphFloor(CleanBoxPainter.CleanRegion region) {
        long characters = region.region().sourceText().codePoints().filter(Character::isLetterOrDigit).count();
        if (characters == 0) return 0;
        var bounds = region.polygon().bounds();
        double area = (double) (bounds.right() - bounds.left()) * (bounds.bottom() - bounds.top());
        return (int) Math.ceil(GLYPH_FLOOR_FACTOR * Math.sqrt(area / characters));
    }

    private static double median(Plan[] plans) {
        int[] sizes = Arrays.stream(plans).filter(plan -> plan != null).mapToInt(Plan::size).sorted().toArray();
        if (sizes.length < MEDIAN_CAP_MIN_REGIONS) return Double.NaN;
        return sizes.length % 2 == 1 ? sizes[sizes.length / 2]
            : (sizes[sizes.length / 2 - 1] + sizes[sizes.length / 2]) / 2.0;
    }

    private Plan compose(String text, String target, RasterPolygon.Bounds box, RenderPolicy policy, int maximumFontPx,
                         RasterPolygon.Bounds clipBox, boolean grown, int minimumFontPx) {
        return compose(text, target, box, policy, maximumFontPx, clipBox, grown, false, minimumFontPx, false);
    }

    /** {@code heavy}: the hand-lettering face ({@link BundledRenderingFonts#letteringFontFor}). */
    private Plan compose(String text, String target, RasterPolygon.Bounds box, RenderPolicy policy, int maximumFontPx,
                         RasterPolygon.Bounds clipBox, boolean grown, boolean heavy, int minimumFontPx) {
        return compose(text, target, box, policy, maximumFontPx, clipBox, grown, heavy, minimumFontPx, false);
    }

    /**
     * {@code syllables}: words may break at the target language's syllables, with a hyphen. Only the page's last resort
     * ({@link #paintVerifiedRaster}): whole words, a smaller size and growing into the balloon all come first.
     */
    private Plan compose(String text, String target, RasterPolygon.Bounds box, RenderPolicy policy, int maximumFontPx,
                         RasterPolygon.Bounds clipBox, boolean grown, boolean heavy, int minimumFontPx, boolean syllables) {
        return compose(text, target, box, policy, maximumFontPx, clipBox, grown, heavy, minimumFontPx, syllables, Spacing.NORMAL);
    }

    private enum Spacing { NORMAL, COMPACT, INK_BOUNDS }

    private Plan compose(String text, String target, RasterPolygon.Bounds box, RenderPolicy policy, int maximumFontPx,
                         RasterPolygon.Bounds clipBox, boolean grown, boolean heavy, int minimumFontPx, boolean syllables,
                         Spacing spacing) {
        boolean tight = spacing == Spacing.INK_BOUNDS;
        if (!fonts.canDisplay(target, text) || unsupportedControl(text) || box.right() <= box.left() || box.bottom() <= box.top())
            return null;
        var hyphenator = Hyphenator.forLanguage(target);
        boolean hyphenate = syllables && hyphenator.available();
        if (syllables && !hyphenate) return null;
        for (int size = maximumFontPx; size >= Math.max(policy.minimumFontPx(), minimumFontPx); size--) {
            CleanBoxPainter.checkInterrupted();
            var font = heavy ? fonts.letteringFontFor(target, size) : fonts.fontFor(target, size);
            var metrics = font.getLineMetrics("Ag", FONT_CONTEXT);
            float lineHeight = spacing != Spacing.NORMAL ? (float) Math.ceil(COMPACT_LINE_SPACING * size)
                : (float) Math.ceil(metrics.getAscent() + metrics.getDescent() + metrics.getLeading());
            var lines = new ArrayList<TextLayout>();
            var hyphens = observer != null && hyphenate ? new BitSet() : null;
            boolean fits = true;
            for (String paragraph : text.split("\\r\\n|\\r|\\n", -1)) {
                CleanBoxPainter.checkInterrupted();
                if (paragraph.isEmpty()) {
                    if (tight) { fits = false; break; }
                    lines.add(null);
                    if (lines.size() * lineHeight > box.bottom() - box.top()) { fits = false; break; }
                    continue;
                }
                var attributed = attributed(paragraph, font, heavy);
                int firstLine = lines.size();
                var breaks = new UnbrokenSpanBreaks(BreakIterator.getLineInstance(LOCALES.get(target)), hyphenate ? hyphenator : null);
                var measurer = new LineBreakMeasurer(attributed.getIterator(), breaks, FONT_CONTEXT);
                // Room kept for the hyphen a broken word gets at the end of its line.
                float hyphenWidth = hyphenate ? new TextLayout("-", font, FONT_CONTEXT).getAdvance() : 0;
                // The JDK measurer fails on a width of zero or less: no room left means this pass does not fit.
                if (box.right() - box.left() - hyphenWidth <= 1) { fits = false; break; }
                boolean previousHyphen = false;
                while (measurer.getPosition() < paragraph.length()) {
                    CleanBoxPainter.checkInterrupted();
                    int before = measurer.getPosition();
                    // requireNextWord: a word wider than the box is never split at an arbitrary letter ("YouTu / be");
                    // the font shrinks instead, and if it still does not fit the region keeps its original.
                    var line = measurer.nextLayout(box.right() - box.left() - hyphenWidth, paragraph.length(), true);
                    int after = measurer.getPosition();
                    boolean splitWord = line != null && hyphenate && after < paragraph.length() && after > before
                        && Character.isLetter(paragraph.charAt(after - 1)) && Character.isLetter(paragraph.charAt(after));
                    // Reflow for size must not trade a readable word for consecutive hyphenated lines.
                    if (tight && previousHyphen && splitWord) { fits = false; break; }
                    previousHyphen = splitWord;
                    if (splitWord) {
                        if (hyphens != null) hyphens.set(lines.size());
                        line = new TextLayout(attributed(paragraph.substring(before, after) + "-", font, heavy).getIterator(), FONT_CONTEXT);
                    }
                    if (line == null || after <= before || visualWidth(line) > box.right() - box.left()) {
                        fits = false; break;
                    }
                    lines.add(line);
                    if ((lines.size() - (tight ? 1 : 0)) * lineHeight > box.bottom() - box.top()) { fits = false; break; }
                }
                if (!fits) break;
                if (spacing == Spacing.NORMAL && !heavy && !hyphenate && lines.size() - firstLine >= 2)
                    balanceLines(lines, firstLine, paragraph, attributed, breaks);
            }
            if (!fits) continue;
            float baseline = box.top() + (box.bottom() - box.top() - lines.size() * lineHeight) / 2 + metrics.getAscent();
            if (tight) {
                // Drop only the unused ascent above the first line and descent below the last.
                // Preserve the full compact baseline distance between lines, including accents.
                double ascent = -lines.getFirst().getBounds().getMinY();
                double height = ascent + (lines.size() - 1) * lineHeight + lines.getLast().getBounds().getMaxY();
                if (height > box.bottom() - box.top()) continue;
                baseline = (float) (box.top() + (box.bottom() - box.top() - height) / 2 + ascent);
            }
            var outlines = new ArrayList<GlyphLine>();
            for (int index = 0; index < lines.size(); index++) {
                var line = lines.get(index);
                if (line != null) {
                    double minX = Math.min(0, line.getBounds().getMinX());
                    double x = box.left() + (box.right() - box.left() - visualWidth(line)) / 2 - minX;
                    Shape outline = line.getOutline(AffineTransform.getTranslateInstance(x, baseline));
                    var bounds = outline.getBounds2D();
                    if (tight && (bounds.getMinY() < box.top() || bounds.getMaxY() > box.bottom()
                        || bounds.getMinX() < box.left() || bounds.getMaxX() > box.right())) { fits = false; break; }
                    outlines.add(new GlyphLine(outline, bounds, hyphens != null && hyphens.get(index)));
                }
                baseline += lineHeight;
            }
            if (fits) return new Plan(size, List.copyOf(outlines), clipBox, grown);
        }
        return null;
    }

    /** The face at its size, symbols it lacks from another bundled face (letters never: canDisplay), left to right. */
    private AttributedString attributed(String text, java.awt.Font font, boolean heavy) {
        var attributed = new AttributedString(text);
        attributed.addAttribute(TextAttribute.FONT, font);
        for (int at = 0; at < text.length(); ) {
            int point = text.codePointAt(at), next = at + Character.charCount(point);
            if (!font.canDisplay(point)) {
                var fallback = fonts.symbolFallback(point, heavy);
                if (fallback != null) attributed.addAttribute(TextAttribute.FONT, fallback.deriveFont(font.getSize2D()), at, next);
            }
            at = next;
        }
        attributed.addAttribute(TextAttribute.RUN_DIRECTION, TextAttribute.RUN_DIRECTION_LTR);
        return attributed;
    }

    /** Reflow one word per boundary, staying inside the current paragraph and its original width. */
    static void balanceLines(List<TextLayout> lines, int firstLine, String paragraph, AttributedString text,
                             BreakIterator breaks) {
        int end = paragraph.length();
        for (int last = lines.size() - 1; last > firstLine; last--) {
            var lower = lines.get(last);
            var upper = lines.get(last - 1);
            if (lower.getBounds().getWidth() < .30 * upper.getBounds().getWidth()) {
                int split = end - lower.getCharacterCount();
                int start = split - upper.getCharacterCount();
                int earlier = previousWord(paragraph, breaks, start, split);
                if (earlier > start) {
                    var tail = new TextLayout(text.getIterator(null, earlier, end), FONT_CONTEXT);
                    var head = new TextLayout(text.getIterator(null, start, earlier), FONT_CONTEXT);
                    if (!replaceBalanced(lines, last, head, tail) && last - 2 >= firstLine) {
                        // A single move can strand a short word on the preceding line.
                        int top = start - lines.get(last - 2).getCharacterCount();
                        int middle = previousWord(paragraph, breaks, top, start);
                        if (middle > top) replaceBalanced(lines, last,
                            new TextLayout(text.getIterator(null, top, middle), FONT_CONTEXT),
                            new TextLayout(text.getIterator(null, middle, earlier), FONT_CONTEXT), tail);
                    }
                }
            }
            end -= lines.get(last).getCharacterCount();
        }
    }

    private static int previousWord(String paragraph, BreakIterator breaks, int start, int split) {
        int earlier = breaks.preceding(split);
        return earlier > start && Character.isWhitespace(paragraph.charAt(earlier - 1))
            && Character.isWhitespace(paragraph.charAt(split - 1)) ? earlier : BreakIterator.DONE;
    }

    private static boolean replaceBalanced(List<TextLayout> lines, int last, TextLayout... candidate) {
        int first = last + 1 - candidate.length;
        double min = Double.POSITIVE_INFINITY, max = 0, width = 0, advance = 0, newAdvance = 0;
        for (int i = 0; i < candidate.length; i++) {
            var old = lines.get(first + i);
            width = Math.max(width, old.getBounds().getWidth());
            advance = Math.max(advance, visualWidth(old));
            double ink = candidate[i].getBounds().getWidth();
            min = Math.min(min, ink);
            max = Math.max(max, ink);
            newAdvance = Math.max(newAdvance, visualWidth(candidate[i]));
        }
        if (min < .55 * max || max > width || newAdvance > advance) return false;
        for (int i = 0; i < candidate.length; i++) lines.set(first + i, candidate[i]);
        return true;
    }

    private static double visualWidth(TextLayout line) {
        var bounds = line.getBounds();
        return Math.max(line.getAdvance(), bounds.getMaxX()) - Math.min(0, bounds.getMinX());
    }

    private void draw(BufferedImage image, BufferedImage canvas, CleanBoxPainter.CleanRegion region, RasterPolygon.Bounds clipBox,
                             List<GlyphLine> lines, int ink, int outlineColor, int outlineWidth) {
        var polygon = region.polygon();
        if (observer != null) for (var line : lines)
            observer.record(region.region().id(), line.bounds().getBounds2D(), line.insertedHyphen());
        var row = ((DataBufferInt) canvas.getRaster().getDataBuffer()).getData();
        var graphics = canvas.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            var stroke = outlineWidth > 0
                ? new BasicStroke(2f * outlineWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND) : null;
            int top = Math.max(0, clipBox == null ? polygon.bounds().top() : clipBox.top());
            int bottom = Math.min(image.getHeight(), clipBox == null ? polygon.bounds().bottom() : clipBox.bottom());
            for (int y = top; y < bottom; y++) {
                CleanBoxPainter.checkInterrupted();
                var span = clip(polygon, clipBox, y);
                if (span == null) continue;
                Arrays.fill(row, 0);
                graphics.setTransform(AffineTransform.getTranslateInstance(0, -y));
                for (var line : lines) {
                    if (line.bounds().getMinY() - outlineWidth >= y + 1 || line.bounds().getMaxY() + outlineWidth <= y) continue;
                    if (stroke != null) {
                        // Outline first, glyph on top: the halo never covers the letter itself.
                        graphics.setColor(new Color(outlineColor, true));
                        graphics.setStroke(stroke);
                        graphics.draw(line.outline());
                    }
                    graphics.setColor(new Color(ink, true));
                    graphics.fill(line.outline());
                }
                for (int x = Math.max(0, span.start()); x < Math.min(image.getWidth(), span.end()); x++) {
                    int coverage = row[x] >>> 24;
                    if (coverage != 0) image.setRGB(x, y, over(row[x], image.getRGB(x, y)));
                }
            }
        } finally { graphics.dispose(); }
    }

    /** Every plan is laid out inside its verified box, so that box alone is its clip. */
    private static RasterPolygon.Span clip(RasterPolygon polygon, RasterPolygon.Bounds clipBox, int y) {
        if (clipBox == null) return polygon.span(y);
        return y < clipBox.top() || y >= clipBox.bottom() ? null : new RasterPolygon.Span(clipBox.left(), clipBox.right());
    }

    /** The grown box was verified as flat background or near-text noise, so it is cleaned as a whole. */
    /** Share of the new text's box still covered by source ink after the flat clean, above which nothing is drawn. */
    static final double MAX_LEFTOVER_INK = .03;

    /** Pixels a flat clean of the region may touch: its polygon, its halo band and its (possibly grown) text box. */
    private record Snapshot(int left, int top, int width, int height, int[] pixels) {
        /** The pixel as it was when the snapshot was taken; outside it, as it is now (the clean never got there). */
        int pixel(BufferedImage image, int x, int y) {
            return x >= left && y >= top && x < left + width && y < top + height ? pixels[(y - top) * width + x - left] : image.getRGB(x, y);
        }
    }

    private static Snapshot snapshot(BufferedImage image, CleanBoxPainter.CleanRegion region, Plan plan) {
        var bounds = region.polygon().bounds();
        int reach = Math.max(CleanBoxPainter.HALO_PX + 1, StrayLetters.reach(region));
        int left = Math.max(0, Math.min(bounds.left() - reach, plan.clipBox().left()));
        int top = Math.max(0, Math.min(bounds.top() - reach, plan.clipBox().top()));
        int right = Math.min(image.getWidth(), Math.max(bounds.right() + reach, plan.clipBox().right()));
        int bottom = Math.min(image.getHeight(), Math.max(bounds.bottom() + reach, plan.clipBox().bottom()));
        int width = Math.max(0, right - left), height = Math.max(0, bottom - top);
        var pixels = width == 0 || height == 0 ? new int[0] : image.getRGB(left, top, width, height, null, 0, width);
        return new Snapshot(left, top, width, height, pixels);
    }

    private static void restore(BufferedImage image, Snapshot before) {
        if (before.width() > 0 && before.height() > 0)
            image.setRGB(before.left(), before.top(), before.width(), before.height(), before.pixels(), 0, before.width());
    }

    /**
     * Share of the text box (inside the region's polygon) where source ink, far from the balloon colour, is still
     * there unchanged after the clean. A clean region scores 0; letters the mask kept as art score their coverage.
     */
    static double leftover(Snapshot before, BufferedImage image, CleanBoxPainter.CleanRegion region, RasterPolygon.Bounds box) {
        int area = 0, left = 0;
        for (int y = Math.max(box.top(), before.top()); y < Math.min(box.bottom(), before.top() + before.height()); y++) {
            var span = region.polygon().span(y);
            if (span == null) continue;
            for (int x = Math.max(Math.max(box.left(), span.start()), before.left());
                 x < Math.min(Math.min(box.right(), span.end()), before.left() + before.width()); x++) {
                area++;
                int was = before.pixels()[(y - before.top()) * before.width() + x - before.left()];
                if (CleanBoxPainter.distance(was, region.argb()) <= CleanBoxPainter.INK_DISTANCE) continue;
                if (image.getRGB(x, y) == was) left++;
            }
        }
        return area == 0 ? 0 : (double) left / area;
    }

    private static void fillBox(BufferedImage image, RasterPolygon.Bounds box, int argb) {
        var row = new int[box.right() - box.left()];
        Arrays.fill(row, argb);
        for (int y = box.top(); y < box.bottom(); y++) {
            CleanBoxPainter.checkInterrupted();
            image.setRGB(box.left(), y, row.length, 1, row, 0, row.length);
        }
    }

    private static int over(int source, int destination) {
        int sa = source >>> 24, da = destination >>> 24;
        double alpha = sa / 255.0 + da / 255.0 * (1 - sa / 255.0);
        if (alpha == 0) return destination;
        int result = (int) Math.round(alpha * 255) << 24;
        for (int shift : COLOR_CHANNEL_SHIFTS) {
            double premultiplied = ((source >>> shift) & 255) * sa / 255.0
                + ((destination >>> shift) & 255) * da / 255.0 * (1 - sa / 255.0);
            result |= Math.clamp((int) Math.round(premultiplied / alpha), 0, 255) << shift;
        }
        return result;
    }

    private static int contrast(int argb) {
        double alpha = (argb >>> 24) / 255.0;
        double red = channel(((argb >>> 16) & 255) * alpha + 255 * (1 - alpha));
        double green = channel(((argb >>> 8) & 255) * alpha + 255 * (1 - alpha));
        double blue = channel((argb & 255) * alpha + 255 * (1 - alpha));
        double luminance = .2126 * red + .7152 * green + .0722 * blue;
        return (luminance + .05) / .05 >= 1.05 / (luminance + .05) ? BLACK : WHITE;
    }
    private static double channel(double value) {
        double normalized = value / 255;
        return normalized <= .04045 ? normalized / 12.92 : Math.pow((normalized + .055) / 1.055, 2.4);
    }
    private static boolean unsupportedControl(String text) {
        return text.codePoints().anyMatch(point -> Character.isISOControl(point) && point != '\n' && point != '\r');
    }
    private record GlyphLine(Shape outline, Rectangle2D bounds, boolean insertedHyphen) { }
    /**
     * {@code clipBox} is the layout box, verified to lie on balloon interior (mask-fitted, or grown into flat
     * background when {@code grown}); glyphs are clipped to it, never to the raw OCR polygon.
     */
    private record Plan(int size, List<GlyphLine> lines, RasterPolygon.Bounds clipBox, boolean grown) { }
}
