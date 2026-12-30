package dev.acemagex.heddle.input;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The server's switches for the unused right-click (suite/heddle/docs/zone-watches-and-input.md), sent to every client through
 * Heddle's sync channel {@code heddle:input}, since the client decides: {@code whileMining} (report a press made while a
 * block is being mined, which the game ignores) and {@code neverWhileSneaking} (the sneaking setting's {@code never}:
 * report nothing while the player sneaks; {@code allow} reports it). Internal.
 */
public record InputSettings(boolean whileMining, boolean neverWhileSneaking) {

    /** The defaults: the Knack contract's picks for its open questions 1 and 2. */
    public static final InputSettings DEFAULT = new InputSettings(true, false);

    public static final StreamCodec<ByteBuf, InputSettings> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, InputSettings::whileMining,
            ByteBufCodecs.BOOL, InputSettings::neverWhileSneaking,
            InputSettings::new);
}
