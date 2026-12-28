package net.faetouched.fixes.fix.immersiveportals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** The numbers are the ones Immersive Portals (35056, 34041, 34042) and NeoForge (36013, 34041, 36269) make a depth with. */
class DepthFormatTest {

    @Test
    void aDepthWithStencilIsMadeAsTheTwoModsMakeIt() {
        same(35056, 34042);
        same(36013, 36269);
    }

    private static void same(int internal, int type) {
        DepthFormat format = DepthFormat.of(internal);
        assertEquals(34041, format.pixels());
        assertEquals(type, format.type);
        assertEquals(33306, format.attachment());
    }

    @Test
    void aPlainDepthStaysPlain() {
        for (int internal : new int[] {33189, 33190, 33191, 36012}) {
            DepthFormat format = DepthFormat.of(internal);
            assertEquals(6402, format.pixels());
            assertEquals(5126, format.type);
            assertEquals(36096, format.attachment());
        }
    }

    @Test
    void anUnknownFormatIsLeftAlone() {
        assertNull(DepthFormat.of(0));
        assertNull(DepthFormat.of(6402));
    }
}
