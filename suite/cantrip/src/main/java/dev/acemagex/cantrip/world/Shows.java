package dev.acemagex.cantrip.world;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.engine.CastRecord;
import dev.acemagex.cantrip.staff.PartsValue;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.EffectCall;
import dev.acemagex.heddle.api.EffectRun;
import dev.acemagex.heddle.api.HeddleApi;
import java.util.Optional;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** What a line and a burst look like, on either side: the caster's client plays its own at the press, and the server plays
 *  each for everyone else, and for the caster too where no press of theirs showed it: a trigger's cast, a pulse after the first. */
public final class Shows {

    private Shows() {
    }

    private static final ResourceLocation LINE = Cantrip.id("line");
    private static final ResourceLocation BURST = Cantrip.id("burst");
    private static final int OPAQUE = 0xFF000000;

    /** From a little below and beside the eye, so that the caster sees a line and not a dot. */
    public static EffectRun line(final ResourceKey<Level> in, final Vec3 from, final Vec3 to, final int colour) {
        final Vec3 way = to.subtract(from);
        final Vec3 flat = way.cross(new Vec3(0, 1, 0));
        final Vec3 hand = from.add(0, -0.25, 0).add(flat.lengthSqr() < 1.0E-6 ? Vec3.ZERO : flat.normalize().scale(0.3)).add(way.lengthSqr() < 1 ? Vec3.ZERO : way.normalize().scale(0.6));
        return EffectRun.between(EffectCall.at(LINE, new Anchor.Point(in, hand)).withColour(OPAQUE | colour), new Anchor.Point(in, to));
    }

    public static EffectRun burst(final ResourceKey<Level> in, final Vec3 at, final double radius, final int colour) {
        return EffectRun.once(EffectCall.at(BURST, new Anchor.Point(in, at)).withColour(OPAQUE | colour)
                .withScale((float) Math.max(EffectCall.MIN_SCALE, Math.min(EffectCall.MAX_SCALE, radius))));
    }

    static void line(final ServerLevel level, final Vec3 from, final Vec3 to, final CastRecord by) {
        play(level, line(level.dimension(), from, to, colour(by)), by);
    }

    static void burst(final ServerLevel level, final Vec3 at, final double radius, final CastRecord by) {
        play(level, burst(level.dimension(), at, radius, colour(by)), by);
    }

    private static int colour(final CastRecord by) {
        return by.spell().map(Cantrip.definitions().spells()::get).map(s -> PartsValue.colour(Cantrip.definitions(), s)).orElse(0xFFFFFF);
    }

    private static void play(final ServerLevel level, final EffectRun run, final CastRecord by) {
        final Optional<ServerPlayer> shown = by.depth() == 0 && by.paid() && !by.periodic() && level.getPlayerByUUID(by.caster()) instanceof ServerPlayer p ? Optional.of(p) : Optional.empty();
        if (shown.isPresent()) HeddleApi.effects().play(level, run, shown.get());
        else HeddleApi.effects().play(level, run);
    }
}
