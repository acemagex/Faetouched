package dev.acemagex.heddle.client;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import java.util.SequencedMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/**
 * The buffers of what is drawn in front of the world (0.27.0): the game's own kind of source, which can also give its memory
 * back. After a prop has thrown in the middle of its vertices a source can't be used any more, and nothing else frees its
 * buffers. Made directly and not by {@code MultiBufferSource.immediateWithBuffers}: ImmediatelyFast hands out a source of its
 * own there, with borrowed buffers that a broken frame would never return. Internal.
 */
final class FrontSource extends MultiBufferSource.BufferSource implements AutoCloseable {

    FrontSource(final SequencedMap<RenderType, ByteBufferBuilder> own) {
        super(new ByteBufferBuilder(1 << 16), own);
    }

    /** Frees all buffers, whatever waits in them. The source is of no use afterwards. */
    @Override
    public void close() {
        startedBuilders.clear();
        sharedBuffer.close();
        fixedBuffers.values().forEach(ByteBufferBuilder::close);
    }
}
