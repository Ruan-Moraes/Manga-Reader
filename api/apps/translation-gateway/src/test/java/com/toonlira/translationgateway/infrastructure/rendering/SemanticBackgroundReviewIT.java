package com.toonlira.translationgateway.infrastructure.rendering;

import static org.assertj.core.api.Assertions.assertThat;

import com.toonlira.translationgateway.domain.OcrManifest;
import com.toonlira.translationgateway.infrastructure.json.GatewayJsonMapper;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Opt-in, single-region proof. Review the mask first. Never changes regression expectations. */
@EnabledIfSystemProperty(named = "semantic.review", matches = ".+")
class SemanticBackgroundReviewIT {
    @Test
    void retypesetReviewedMasksUsingTheGatewayPainter() throws Exception {
        var directory = Path.of(System.getProperty("semantic.review"));
        var selected = Set.of(System.getProperty("semantic.selected", "").split(","));
        var mapper = GatewayJsonMapper.create();
        int rendered = 0;
        for (var row : mapper.readTree(Files.readAllBytes(directory.resolve("metrics.json")))) {
            String prefix = row.path("prefix").asText();
            if (!selected.contains(prefix)) continue;
            assertThat(row.path("decision").asText("review")).as(prefix).isEqualTo("review");
            String name = row.path("fixture").asText();
            int index = row.path("region").asInt();
            assertThat(name).matches("[A-Za-z0-9_-]+");
            assertThat(prefix).isEqualTo(name + "-" + index);
            var fixture = Path.of("src/test/resources/visual-regression/corpus", name + ".json");
            var page = mapper.readTree(Files.readAllBytes(fixture));
            var region = page.path("regions").get(index);
            var image = RegionChecks.copy(ImageIO.read(directory.resolve(prefix + "-original.png").toFile()));
            var mask = ImageIO.read(directory.resolve(prefix + "-mask.png").toFile());
            var background = ImageIO.read(directory.resolve(prefix + "-background.png").toFile());
            var polygon = new ArrayList<OcrManifest.Vertex>();
            for (var vertex : region.path("polygon")) {
                double x = vertex.get(0).asDouble() * page.path("width").asInt() - row.path("x").asInt();
                double y = vertex.get(1).asDouble() * page.path("height").asInt() - row.path("y").asInt();
                polygon.add(new OcrManifest.Vertex(x / image.getWidth(), y / image.getHeight()));
            }
            var text = new RegionChecks.Text(region.path("source").asText(), region.path("translation").asText(), polygon);
            var request = RegionChecks.request(image, page.path("sourceLanguage").asText(), List.of(text));
            var hints = request.withLetteringHints(Set.of(request.regions().getFirst().id()));
            var protectedPixels = ImageIO.read(directory.resolve(prefix + "-protected.png").toFile());
            var applied = new AtomicBoolean();
            var painter = new PageRasterPainter(new BundledRenderingFonts(), (raster, box, quad) -> {
                pasteMasked(raster, mask, background);
                applied.set(true);
                return true;
            });
            var placement = painter.paint(image, hints).getFirst();
            assertThat(applied.get()).as(prefix).isTrue();
            assertThat(placement.overflow()).as(prefix).isFalse();
            assertThat(RegionChecks.changedOutside(background, image, List.of())).as(prefix).isPositive();
            for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++)
                if (protectedPixels.getRaster().getSample(x, y, 0) != 0)
                    assertThat(image.getRGB(x, y)).as("protected pixel (%d, %d)", x, y).isEqualTo(background.getRGB(x, y));
            ImageIO.write(image, "png", directory.resolve(prefix + "-typeset.png").toFile());
            rendered++;
        }
        assertThat(rendered).isEqualTo(selected.size());
    }

    private static void pasteMasked(BufferedImage image, BufferedImage mask, BufferedImage background) {
        int changed = 0;
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
            int pixel = background.getRGB(x, y);
            if (pixel == image.getRGB(x, y)) continue;
            assertThat(mask.getRaster().getSample(x, y, 0)).isEqualTo(255);
            image.setRGB(x, y, pixel);
            changed++;
        }
        assertThat(changed).isPositive();
    }
}
