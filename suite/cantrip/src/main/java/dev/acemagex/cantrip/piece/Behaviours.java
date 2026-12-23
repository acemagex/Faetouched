package dev.acemagex.cantrip.piece;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.cantrip.api.Answering;
import dev.acemagex.cantrip.api.PieceReadEnv;
import dev.acemagex.cantrip.api.SpeciesBehaviour;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Cantrip's own behaviours of a Species (0.11.0). */
public final class Behaviours {

    private Behaviours() {
    }

    public static void register(final BiConsumer<ResourceLocation, SpeciesBehaviour<?>> into) {
        into.accept(Builtins.id("turn_aside"), new TurnAside());
        into.accept(Builtins.id("blink_away"), new BlinkAway());
    }

    // ---- cantrip:turn_aside ------------------------------------------------------------------------------------------------

    /**
     * @param arc   how wide in degrees the side is that turns bolts, about the way its body faces; 360 for all round
     * @param angle by how many degrees a bolt is turned, to the left or to the right; 180 sends it back
     */
    public record Turning(double arc, double angle) { }

    private static final class TurnAside implements SpeciesBehaviour<Turning> {
        @Override
        public DataResult<Turning> read(final JsonObject s, final PieceReadEnv env) {
            final Builtins.In in = new Builtins.In(s, Set.of("arc", "angle"));
            return in.done(new Turning(in.number("arc", 1, 360).orElse(360), in.number("angle", 1, 180).orElse(90)));
        }

        @Override
        public Optional<Vec3> bolt(final Turning s, final Answering to) {
            if (!faces(s.arc(), Vec3.directionFromRotation(0, to.creature().yBodyRot), to.way())) return Optional.empty();
            return Optional.of(turned(to.way(), s.angle(), to.random().nextBoolean()));
        }
    }

    /** Whether what goes this way comes at the side, so wide, of a body that faces so; both as seen from above. */
    public static boolean faces(final double arc, final Vec3 facing, final Vec3 way) {
        if (arc >= 360) return true;
        final Vec3 from = new Vec3(-way.x, 0, -way.z);
        final Vec3 front = new Vec3(facing.x, 0, facing.z);
        if (from.lengthSqr() < 1.0E-6 || front.lengthSqr() < 1.0E-6) return false;           // from straight above: at no side
        return from.normalize().dot(front.normalize()) >= Math.cos(Math.toRadians(arc / 2)) - 1.0E-9;
    }

    /** A way turned about the upright. */
    public static Vec3 turned(final Vec3 way, final double degrees, final boolean left) {
        final double a = Math.toRadians(left ? degrees : -degrees);
        return new Vec3(way.x * Math.cos(a) + way.z * Math.sin(a), way.y, way.z * Math.cos(a) - way.x * Math.sin(a));
    }

    // ---- cantrip:blink_away ------------------------------------------------------------------------------------------------

    /**
     * @param range how far at most, in blocks
     * @param least how far at least
     * @param tells the word a mind that drives the creature is told in place of the blink
     * @param told  for how many ticks it is told it
     */
    public record Blinking(double range, double least, Optional<String> tells, int told) { }

    private static final int TRIES = 16;

    private static final class BlinkAway implements SpeciesBehaviour<Blinking> {
        @Override
        public DataResult<Blinking> read(final JsonObject s, final PieceReadEnv env) {
            final Builtins.In in = new Builtins.In(s, Set.of("range", "least", "tells", "tells_for"));
            final double range = in.number("range", 2, 32).orElse(8);
            return in.done(new Blinking(range, in.number("least", 1, range).orElse(range / 2), in.word("tells"), in.whole("tells_for", 20, 1200).orElse(40)));
        }

        @Override
        public boolean struck(final Blinking s, final Answering to) {
            if (s.tells().isPresent() && to.driven()) return to.tell(s.tells().get(), s.told());
            for (int i = 0; i < TRIES; i++) {
                final Optional<Vec3> there = to.room(to.creature().position().add(away(to.way(), s, to.random())).add(0, 1, 0));
                if (there.isPresent()) return to.put(there.get());
            }
            return false;
        }
    }

    /** A step on the flat to the far side of whoever struck; to any side where nobody can say whence it came. */
    public static Vec3 away(final Vec3 way, final Blinking s, final RandomSource random) {
        final Vec3 flat = new Vec3(way.x, 0, way.z);
        final boolean known = flat.lengthSqr() > 1.0E-6;
        final double far = s.least() + random.nextDouble() * (s.range() - s.least());
        return turned(known ? flat.normalize() : new Vec3(1, 0, 0), random.nextDouble() * (known ? 90 : 180), random.nextBoolean()).scale(far);
    }
}
