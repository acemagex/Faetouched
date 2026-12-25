package dev.acemagex.cantrip.cast;

import dev.acemagex.cantrip.CantripConfig;
import dev.acemagex.cantrip.engine.AreaKind;
import dev.acemagex.cantrip.engine.ResolvedSpell;
import dev.acemagex.cantrip.engine.StatDef;
import dev.acemagex.cantrip.piece.Builtins;
import io.netty.buffer.ByteBuf;
import java.util.OptionalDouble;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * How a spell leaves the hand, as far as the hand has to know: what a client shows before the server's word, and what the
 * server asks for before a charge is spent. Read from the first piece of the resolved spell, by the same numbers the piece
 * itself goes by.
 *
 * @param count   bolts, or summons
 * @param surface whether it needs a surface or a place to stand, and is refused without one
 * @param pierce  how many creatures a bolt goes through
 * @param falls   whether a bolt drops as an arrow does
 */
public record SpellShape(Kind kind, float range, float radius, float width, float speed, int count, float spread, boolean surface, int pierce, boolean falls) {

    public SpellShape(final Kind kind, final float range, final float radius, final float width, final float speed, final int count, final float spread, final boolean surface) {
        this(kind, range, radius, width, speed, count, spread, surface, 0, false);
    }

    public enum Kind { BOLT, LINE, BURST, ZONE, POOL, SUMMON, BLINK, OTHER }

    /** How far from its caster a summon can be put. */
    public static final float SUMMON_RANGE = 8;

    public static SpellShape of(final ResolvedSpell s) {
        return switch (s.cast().read()) {
            case Builtins.BoltSettings b -> new SpellShape(Kind.BOLT, stat(b.range(), s, StatDef.RANGE, 32), 0, 0, stat(b.speed(), s, StatDef.SPEED, 1.5),
                    // No hand is told of more bolts than the engine lets fly. Cut here, on the server: a client's own copy of the setting may be old.
                    Math.clamp(s.whole(StatDef.NUM_PROJECTILES, 1), 1, CantripConfig.current().boltCap()), (float) b.spread(), false, b.pierce(), b.gravity());
            case Builtins.LineSettings l -> new SpellShape(Kind.LINE, stat(l.range(), s, StatDef.RANGE, 24), 0, (float) l.width(), 0, 1, 0, false);
            case Builtins.BurstSettings b -> new SpellShape(Kind.BURST, stat(b.range(), s, StatDef.RANGE, 0), stat(b.radius(), s, StatDef.RADIUS, 2), 0, 0, 1, 0, b.needsSurface());
            case Builtins.AreaSettings z -> new SpellShape(z.kind() == AreaKind.ZONE ? Kind.ZONE : Kind.POOL, stat(z.range(), s, StatDef.RANGE, 16), stat(z.radius(), s, StatDef.RADIUS, 2), 0, 0, 1, 0, z.kind() == AreaKind.POOL);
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
        VarInt.write(b, s.pierce);
        b.writeBoolean(s.falls);
    }, b -> new SpellShape(Messages.one(Kind.values(), b.readByte()), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), VarInt.read(b), b.readFloat(), b.readBoolean(),
            VarInt.read(b), b.readBoolean()));

    /** The way of one bolt of a level fan about the middle's; {@code spread} in degrees between two. */
    public static Vec3 fan(final Vec3 way, final int nth, final int count, final double spread) {
        final Vec3 flat = way.cross(new Vec3(0, 1, 0));
        final Vec3 right = flat.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : flat.normalize();
        final double turn = Math.toRadians((nth - (count - 1) / 2.0) * spread);
        return way.scale(Math.cos(turn)).add(right.scale(Math.sin(turn)));
    }

    /** A bolt's blocks a tick: never so few that it hangs in the air. */
    public static double pace(final double speed) {
        return Math.max(0.05, speed);
    }
}
