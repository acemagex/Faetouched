package dev.acemagex.heddle.api.client;

import java.util.Objects;
import net.minecraft.core.BlockPos;

/**
 * An outline of a block's full cube: its 12 edges as lines, a hair outside the cube, in one colour ({@code argb}, alpha
 * in the top byte) and width. {@code through} asks for the outline to be seen through everything (no depth test, drawn
 * after the translucent terrain); false tests it against depth like a block's own lines. The player's client setting
 * {@code outline_through} may turn every {@code through} outline into a depth-tested one on their screen.
 *
 * <p>Since 0.12.0 (B-171; suite/stint/docs/api-sketch-0.5.md, section 3).
 */
public record BlockOutline(BlockPos pos, int argb, OutlineWidth width, boolean through) {

    public BlockOutline {
        pos = Objects.requireNonNull(pos, "pos").immutable();
        Objects.requireNonNull(width, "width");
    }
}
