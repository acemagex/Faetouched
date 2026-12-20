package dev.acemagex.heddle.api.client;

import java.util.Objects;
import net.minecraft.core.BlockPos;

/**
 * One cue: a block, the faces it covers and its colour. Shown with {@link BlockCues#show}.
 *
 * <p>Since 0.7.0.
 */
public record BlockCue(BlockPos pos, CueFaces faces, CueColour colour) {

    public BlockCue {
        pos = Objects.requireNonNull(pos, "pos").immutable();
        Objects.requireNonNull(faces, "faces");
        Objects.requireNonNull(colour, "colour");
    }
}
