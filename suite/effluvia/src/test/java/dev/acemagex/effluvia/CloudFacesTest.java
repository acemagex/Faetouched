package dev.acemagex.effluvia;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.effluvia.cloud.CloudFaces;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class CloudFacesTest {

    /** The span of a cloud in its cell, in layers from the floor. */
    private static int bottom(final boolean rising, final int layers) {
        return rising ? 8 - layers : 0;
    }

    private static int top(final boolean rising, final int layers) {
        return rising ? 8 : layers;
    }

    /** Every pair is worked out from the two boxes themselves, apart from the rule's own code. */
    @Test
    void hidesAFaceExactlyWhenTheOtherBoxLiesAgainstAllOfIt() {
        for (final boolean rising : new boolean[] {true, false}) {
            for (int own = 1; own <= 8; own++) {
                for (int other = 1; other <= 8; other++) {
                    for (final Direction side : Direction.values()) {
                        final boolean expected = switch (side) {
                            case UP -> top(rising, own) == 8 && bottom(rising, other) == 0;
                            case DOWN -> bottom(rising, own) == 0 && top(rising, other) == 8;
                            default -> bottom(rising, other) <= bottom(rising, own) && top(rising, other) >= top(rising, own);
                        };
                        assertEquals(expected, CloudFaces.covered(rising, own, other, side),
                                (rising ? "rising " : "sinking ") + own + " beside " + other + " to the " + side);
                    }
                }
            }
        }
    }
}
