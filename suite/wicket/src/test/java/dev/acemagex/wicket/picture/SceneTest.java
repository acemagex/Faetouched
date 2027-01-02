package dev.acemagex.wicket.picture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SceneTest {

    private static final double[][] SIZES = {{1280, 720}, {1920, 1080}, {1920, 1017}, {2560, 1440}, {3840, 2160}, {3440, 1440}, {5120, 1440}, {854, 480}, {640, 480}, {1000, 600}, {720, 1280}, {320, 240}, {0, 0}};
    private static final String ABOUT = """
            {"wide": 880, "high": 480, "focal": 270, "pitch": 0, "words": 0.885, "moon": {"x": 448, "y": 166, "r": 14.7}, "dip": {"x": 440, "wide": 350, "deep": 52},
             "strips": [{"file": "far", "speed": 0.5}, {"file": "middle", "speed": 1.1}, {"file": "near", "speed": 2.2}],
             "stars": [[414, 0, 0, 0.22, 0], [481, 9, 2, 0.57, 1], [20, 30, 1, 0.9, 0]]}""";

    private static Scene scene() {
        return Scene.read(ABOUT);
    }

    /** One is for the eye, the other for the picture: a block of the real castle covers as much of the window as its painted one. */
    @Test
    void theRealCastleStandsWhereThePaintedOneDoes() {
        for (final double[] size : SIZES) {
            if (size[1] == 0) continue;
            final double[] part = scene().part(size[0], size[1]);
            final double dot = size[0] / (part[2] - part[0]), block = size[1] / 2 / Math.tan(Math.toRadians(scene().field(size[0], size[1]) / 2)) / 216;
            assertEquals(270.0 / 216 * dot, block, 1e-6, "a block 216 away at " + size[0] + "x" + size[1]);
            assertEquals(dot, size[1] / (part[3] - part[1]), 1e-9, "as high as wide");
            assertEquals(440, (part[0] + part[2]) / 2, 1e-9);
            assertEquals(240, (part[1] + part[3]) / 2, 1e-9);
        }
    }

    @Test
    void theSheetsFillEveryWindow() {
        for (final double[] size : SIZES) {
            final double[] part = scene().part(size[0], size[1]);
            assertTrue(part[0] >= -1e-9 && part[1] >= -1e-9 && part[2] <= 880 + 1e-9 && part[3] <= 480 + 1e-9, size[0] + "x" + size[1]);
        }
        for (final double[] size : new double[][] {{1280, 720}, {1920, 1080}, {2560, 1440}, {3840, 2160}}) {
            final double[] part = scene().part(size[0], size[1]);
            assertEquals(640, part[2] - part[0], 1e-9, "the painter's own part of it at " + size[0] + "x" + size[1]);
        }
    }

    private static final class Counter implements Brush {
        int goes, patches;

        @Override
        public void take(final Sheet next) {
            goes++;
        }

        @Override
        public void patch(final double left, final double top, final double right, final double bottom, final double u0, final double v0, final double u1, final double v1, final int topLeft, final int topRight, final int bottomLeft, final int bottomRight) {
            for (final double n : new double[] {left, top, right, bottom}) assertTrue(Double.isFinite(n));
            assertTrue(left <= right && top <= bottom);
            patches++;
        }
    }

    @Test
    void whatLiesOverItIsCheap() {
        for (final double[] size : SIZES) {
            for (final double shown : new double[] {0, 0.5, 1}) {
                final Counter on = new Counter();
                scene().draw(on, size[0], size[1], shown, 12345.6);
                assertEquals(1, on.goes);
                assertEquals(3 + 4 + 2, on.patches, "stars, the rays of the large one, and the dark behind the words");
            }
        }
    }

    @Test
    void saysWhatIsWrongWithIt() {
        for (final String[] wrong : new String[][] {{"\"wide\": 880", "\"wide\": 100000"}, {"\"focal\": 270", "\"focal\": 0"}, {"\"focal\": 270, ", ""}, {"{\"file\": \"far\", \"speed\": 0.5}, ", ""}, {"\"speed\": 1.1", "\"speed\": -1.1"}, {"\"wide\": 350", "\"wide\": 0"}, {"\"r\": 14.7", "\"r\": 0"}, {"{\"wide", "[\"wide"}}) {
            assertTrue(ABOUT.contains(wrong[0]), wrong[0]);
            assertThrows(IllegalArgumentException.class, () -> Scene.read(ABOUT.replace(wrong[0], wrong[1])), wrong[0]);
        }
    }
}
