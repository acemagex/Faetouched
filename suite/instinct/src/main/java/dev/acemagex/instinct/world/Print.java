package dev.acemagex.instinct.world;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * What blocks are in a section of a chunk, as one number: another number once any of them is another, whoever changed it and
 * however. The game writes a section out for whoever loads its chunk; here nothing is written, and what would be is counted in.
 */
final class Print extends FriendlyByteBuf {
    private long sum;

    Print() {
        super(Unpooled.buffer(256));
    }

    long of(final LevelChunkSection section) {
        clear();
        sum = 0;
        section.getStates().write(this);
        while (readableBytes() >= 8) add(readLong()); // which blocks there are
        while (isReadable()) add(readByte());
        return sum;
    }

    /** Which of them lies where: some 2 KB, far too much to write down each time. */
    @Override
    public FriendlyByteBuf writeLongArray(final long[] all) {
        for (final long l : all) add(l);
        return this;
    }

    private void add(final long l) {
        sum = (sum ^ l) * 0x9E3779B97F4A7C15L;
        sum ^= sum >>> 32;
    }
}
