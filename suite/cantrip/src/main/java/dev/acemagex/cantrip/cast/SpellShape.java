package dev.acemagex.cantrip.cast;

import dev.acemagex.cantrip.CantripConfig;
import dev.acemagex.cantrip.engine.ResolvedSpell;
import dev.acemagex.cantrip.engine.StatDef;
import dev.acemagex.cantrip.piece.Builtins;
import io.netty.buffer.ByteBuf;
import java.util.OptionalDouble;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * How a spell leaves the hand, as far as the hand has to know: what a client shows before the server's word, and what the
 * server asks for before a charge is spent. Read from the first piece of the resolved spell, by the same numbers the piece
 * itself goes by.
 *
 * @param count   bolts, or summons
 * @param surface whether it needs a surface or a place to stand, and is refused without one
 */
public record SpellShape(Kind kind, float range, float radius, float width, float speed, int count, float spread, boolean surface) {

    public enum Kind { BOLT, LINE, BURST, ZONE, SUMMON, BLINK, OTHER }

    /** How far from its caster a summon can be put. */
    public static final float SUMMON_RANGE = 8;

    /** No hand is told of more bolts than the engine lets fly. */
    public SpellShape {
        if (kind == Kind.BOLT) count = Math.min(count, CantripConfig.current().boltCap());
    }

    public static SpellShape of(final ResolvedSpell s) {
        return switch (s.cast().read()) {
            case Builtins.BoltSettings b -> new SpellShape(Kind.BOLT, stat(b.range(), s, StatDef.RANGE, 32), 0, 0, stat(b.speed(), s, StatDef.SPEED, 1.5),
                    Math.max(1, s.whole(StatDef.NUM_PROJECTILES, 1)), (float) b.spread(), false);
            case Builtins.LineSettings l -> new SpellShape(Kind.LINE, stat(l.range(), s, StatDef.RANGE, 24), 0, (float) l.width(), 0, 1, 0, false);
            case Builtins.BurstSettings b -> new SpellShape(Kind.BURST, stat(b.range(), s, StatDef.RANGE, 0), stat(b.radius(), s, StatDef.RADIUS, 2), 0, 0, 1, 0, b.needsSurface());
            case Builtins.ZoneSettings z -> new SpellShape(Kind.ZONE, stat(z.range(), s, StatDef.RANGE, 16), stat(z.radius(), s, StatDef.RADIUS, 2), 0, 0, 1, 0, true);
            case Builtins.SummonSettings x -> new SpellShape(Kind.SUMMON, SUMMON_RANGE, 0, 0, 0, Math.max(1, s.whole(StatDef.NUM_SUMMONS, 1)), 0, true);
            case Builtins.BlinkSettings b -> new SpellShape(Kind.BLINK, Math.min(Builtins.MOST_BLINK, stat(b.range(), s, StatDef.RANGE, 12)), 0, 0, 0, 1, 0, true);
            default -> new SpellShape(Kind.OTHER, 0, 0, 0, 0, 1, 0, false);
        };
    }

    private static float stat(final OptionalDouble written, final ResolvedSpell s, final ResourceLocation stat, final double otherwise) {
        return (float) (written.isPresent() ? written.getAsDouble() : Builtins.upTo(stat, s.stat(stat).orElse(otherwise)));
    }

    public static final StreamCodec<ByteBuf, SpellShape> STREAM_CODEC = StreamCodec.of((b, s) -> {
        b.writeByte(s.kind.ordinal());
        b.writeFloat(s.range);
        b.writeFloat(s.radius);
        b.writeFloat(s.width);
        b.writeFloat(s.speed);
        VarInt.write(b, s.count);
        b.writeFloat(s.spread);
        b.writeBoolean(s.surface);
    }, b -> new SpellShape(Messages.one(Kind.values(), b.readByte()), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), VarInt.read(b), b.readFloat(), b.readBoolean()));
}
