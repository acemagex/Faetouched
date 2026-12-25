package dev.acemagex.anneal.piece;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.anneal.rules.Charge;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/** The {@code anneal:charge} component: which charge file a half-smelted charge is of, and how far it has come. */
public record ChargeState(ResourceLocation file, Charge charge) {

    private static final Codec<Integer> COUNT = Codec.intRange(0, Integer.MAX_VALUE);

    public static final Codec<Charge> CHARGE = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(0, 64).fieldOf("ore").forGetter(Charge::ore),
            Codec.intRange(0, 64).optionalFieldOf("made", 0).forGetter(Charge::made),
            COUNT.optionalFieldOf("gone", 0).forGetter(Charge::gone),
            COUNT.optionalFieldOf("formed", 0).forGetter(Charge::formed),
            COUNT.optionalFieldOf("right", 0).forGetter(Charge::right),
            COUNT.optionalFieldOf("dull", 0).forGetter(Charge::dull),
            COUNT.optionalFieldOf("white", 0).forGetter(Charge::white),
            Codec.LONG.optionalFieldOf("seed", 0L).forGetter(Charge::seed)
    ).apply(i, Charge::new));

    public static final Codec<ChargeState> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("file").forGetter(ChargeState::file),
            CHARGE.fieldOf("charge").forGetter(ChargeState::charge)
    ).apply(i, ChargeState::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ChargeState> STREAM_CODEC = StreamCodec.of((buf, s) -> {
        ResourceLocation.STREAM_CODEC.encode(buf, s.file());
        final Charge c = s.charge();
        buf.writeVarInt(c.ore());
        buf.writeVarInt(c.made());
        buf.writeVarInt(c.gone());
        buf.writeVarInt(c.formed());
        buf.writeVarInt(c.right());
        buf.writeVarInt(c.dull());
        buf.writeVarInt(c.white());
        buf.writeLong(c.seed());
    }, buf -> new ChargeState(ResourceLocation.STREAM_CODEC.decode(buf), new Charge(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
            buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readLong())));
}
