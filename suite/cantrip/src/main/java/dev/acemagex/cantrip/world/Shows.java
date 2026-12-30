package dev.acemagex.cantrip.world;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.cast.CastSounds;
import dev.acemagex.cantrip.cast.SpellShape;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.data.Look;
import dev.acemagex.cantrip.data.Look.Moment;
import dev.acemagex.cantrip.engine.Arena;
import dev.acemagex.cantrip.engine.CastRecord;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.CutGem;
import dev.acemagex.cantrip.staff.PartsValue;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.BodySize;
import dev.acemagex.heddle.api.EffectCall;
import dev.acemagex.heddle.api.EffectRun;
import dev.acemagex.heddle.api.HeddleApi;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** What a spell shows, on either side: the caster's client plays its own at the press, and the server plays each for
 *  everyone else, and for the caster too where no press of theirs showed it: a trigger's cast, a pulse after the first, and
 *  whatever only the server can know, which is what was hit. A bolt, a zone, a pool and a wind-up are shown by each client from the
 *  entity. */
public final class Shows {

    /**
     * What an effect is played in: its layers may ask for either.
     *
     * @param gem  the spell's colour
     * @param wood the staff's wood's, with its top byte full; 0 for none, and those layers take the gem's
     */
    public record Hues(int gem, int wood) {
        /** A spell's, from a staff whose wood has this colour, if it has one. */
        public static Hues of(final int gem, final Optional<Integer> wood) {
            return new Hues(gem, wood.map(w -> OPAQUE | w).orElse(0));
        }

        private EffectCall on(final EffectCall call) {
            return call.withColour(OPAQUE | gem).withSecond(wood);
        }
    }

    /** A client's: shows a cue for as long as an entity is there, or for so many ticks if it is there longer. */
    @FunctionalInterface
    public interface Follower {
        void follow(Entity of, Look.Cue cue, Hues hues, double scale, int ticks);
    }

    private static Follower follower = (of, cue, hues, scale, ticks) -> { };
    private static Predicate<SpellBolt> covered = b -> false;

    private Shows() {
    }

    /** @param drawn whether a bolt of the server's is drawn already, as the one its caster's client let go at the press */
    public static void client(final Follower f, final Predicate<SpellBolt> drawn) {
        follower = f;
        covered = drawn;
    }

    static boolean covered(final SpellBolt b) {
        return covered.test(b);
    }

    static void follow(final Entity of, final Look.Cue cue, final Hues hues, final double scale, final int ticks) {
        follower.follow(of, cue, hues, scale, ticks);
    }

    private static final ResourceLocation LINE = Cantrip.id("line");
    private static final ResourceLocation BURST = Cantrip.id("burst");
    private static final int OPAQUE = 0xFF000000;

    /** What the lengths at a caster's hand are multiplied by: a small one's arm is as much shorter, and what is seen at it as much
     *  smaller. 1 for nobody. What shows the way a spell goes or how far it reaches keeps its size, as the spell does. */
    public static double size(final @Nullable Entity of) {
        return of == null ? 1 : BodySize.length(BodySize.of(of));
    }

    // ---- each look, for either side ------------------------------------------------------------------------------------------

    /** From a little below and beside the eye, so that the caster sees a line and not a dot.
     *  @param size the caster's ({@link #size}) */
    public static Vec3 hand(final double size, final Vec3 eye, final Vec3 way) {
        final Vec3 flat = way.cross(new Vec3(0, 1, 0));
        return eye.add(0, -0.25 * size, 0).add(flat.lengthSqr() < 1.0E-6 ? Vec3.ZERO : flat.normalize().scale(0.3 * size))
                .add(way.lengthSqr() < 1.0E-6 ? Vec3.ZERO : way.normalize().scale(0.6 * size));
    }

    /** What a spell's bolt is drawn as: what its look names, else its cut gem.
     *  @param cut the item that gem is, if it is a cut of any */
    public static ItemStack bolt(final ResourceLocation spell, final Look look, final Optional<ResourceLocation> cut) {
        // The game answers an ID that is no item's, as "none" is, with air.
        if (look.item().isPresent()) return new ItemStack(BuiltInRegistries.ITEM.get(look.item().get()));
        final ItemStack gem = cut.map(i -> new ItemStack(BuiltInRegistries.ITEM.get(i))).orElse(ItemStack.EMPTY);
        if (!gem.isEmpty()) gem.set(CantripItems.CUT_GEM.get(), CutGem.of(spell));
        return gem;
    }

    /** An effect at a place, in the spell's colours. */
    public static EffectRun at(final ResourceKey<Level> in, final ResourceLocation effect, final Vec3 at, final double scale, final Hues hues) {
        return EffectRun.once(call(effect, new Anchor.Point(in, at), scale, hues));
    }

    /** An effect that stays with an entity until it is gone, or for so many ticks. */
    public static EffectRun on(final Entity of, final ResourceLocation effect, final double scale, final Hues hues, final int ticks) {
        return EffectRun.timed(hues.on(EffectCall.at(effect, new Anchor.EntityPoint(of.getUUID(), -1, Vec3.ZERO, new Vec3(0, 1, 0)))).withScale(held(scale)),
                Math.max(1, Math.min(EffectRun.MAX_TICKS, ticks)));
    }

    public static Optional<EffectRun> line(final ResourceKey<Level> in, final double size, final Vec3 from, final Vec3 to, final Look look, final Hues hues) {
        // None beside it for a line that ends at the hand: there is no room for one.
        final Vec3 start = to.subtract(from).lengthSqr() < size * size ? from.add(0, -0.25 * size, 0) : hand(size, from, to.subtract(from));
        return effect(look.cue(Moment.TRAVEL), LINE).map(e -> EffectRun.between(call(e, new Anchor.Point(in, start), 1, hues), new Anchor.Point(in, to)));
    }

    public static Optional<EffectRun> burst(final ResourceKey<Level> in, final Vec3 at, final double radius, final Look look, final Hues hues) {
        return effect(look.cue(Moment.HIT), BURST).map(e -> at(in, e, at, radius, hues));
    }

    /** A cue's effect; the usual one where it names none; none where it says so. */
    private static Optional<ResourceLocation> effect(final Look.Cue cue, final ResourceLocation usual) {
        return cue.effect().isPresent() ? cue.seen() : Optional.of(usual);
    }

    private static EffectCall call(final ResourceLocation effect, final Anchor.Point at, final double scale, final Hues hues) {
        return hues.on(EffectCall.at(effect, at)).withScale(held(scale));
    }

    private static float held(final double scale) {
        return (float) Math.max(EffectCall.MIN_SCALE, Math.min(EffectCall.MAX_SCALE, scale));
    }

    // ---- the server's --------------------------------------------------------------------------------------------------------

    /** A player's cast as it leaves the hand.
     *  @param shown whose client has shown it already, or null */
    public static void cast(final ServerPlayer by, final Vec3 eye, final Vec3 way, final ResourceLocation spell, final SpellShape.Kind kind,
            final @Nullable ServerPlayer shown) {
        final ServerLevel level = by.serverLevel();
        final Look look = Look.of(Cantrip.definitions(), Optional.of(spell));
        final double size = size(by);
        CastSounds.of(look, kind).ifPresent(s -> sound(level, s, eye, shown));
        look.cue(Moment.CAST).seen().ifPresent(e -> play(level, at(level.dimension(), e, hand(size, eye, way), size, hues(level, Optional.of(spell), by.getUUID())), Optional.ofNullable(shown)));
    }

    /** A player winds a spell up: shown at their hand until it is taken away; nothing where the spell has no look for it. */
    public static Optional<WindUp> windUp(final ServerPlayer by, final ResourceLocation spell, final int ticks) {
        final Look.Cue cue = Look.of(Cantrip.definitions(), Optional.of(spell)).cue(Moment.CHARGE);
        if (cue.seen().isEmpty() && cue.heard().isEmpty()) return Optional.empty();
        final WindUp w = new WindUp(CantripEntities.WIND_UP.get(), by.level());
        w.show(by, spell, hues(by.serverLevel(), Optional.of(spell), by.getUUID()), ticks);
        return by.level().addFreshEntity(w) ? Optional.of(w) : Optional.empty();
    }

    static void line(final ServerLevel level, final Vec3 from, final Vec3 to, final Arena.Delivery d) {
        line(level.dimension(), size(level.getEntity(d.caster())), from, to, look(d.record()), hues(level, d.record())).ifPresent(run -> play(level, run, shown(level, d)));
    }

    static void burst(final ServerLevel level, final Vec3 at, final Arena.Delivery d) {
        final Look look = look(d.record());
        final Optional<ServerPlayer> shown = shown(level, d);
        burst(level.dimension(), at, d.radiusOrWidth(), look, hues(level, d.record())).ifPresent(run -> play(level, run, shown));
        look.cue(Moment.HIT).heard().ifPresent(s -> sound(level, CastSounds.of(s), at, shown.orElse(null)));
    }

    /** What a spell came to, at each of these places; heard once, at the first. For everyone: no client could know it. */
    static void hit(final ServerLevel level, final List<Vec3> at, final CastRecord by) {
        show(level, at, look(by).cue(Moment.HIT), hues(level, by));
    }

    /** A creature a hit of this element has just broken; no spell for a weapon's. */
    static void broken(final ServerLevel level, final Vec3 at, final CastRecord by, final ResourceLocation element) {
        final Hues hues = by.spell().isPresent() ? hues(level, by)
                : new Hues(Optional.ofNullable(Cantrip.definitions().elements().get(element)).map(e -> e.colour() & 0xFFFFFF).orElse(0xFFFFFF), 0);
        show(level, List.of(at), Look.ofBreak(Cantrip.definitions(), by.spell(), element), hues);
    }

    private static void show(final ServerLevel level, final List<Vec3> at, final Look.Cue cue, final Hues hues) {
        if (at.isEmpty()) return;
        cue.seen().ifPresent(e -> at.forEach(p -> play(level, at(level.dimension(), e, p, 1, hues), Optional.empty())));
        cue.heard().ifPresent(s -> sound(level, CastSounds.of(s), at.get(0), null));
    }

    static Look look(final CastRecord by) {
        return Look.of(Cantrip.definitions(), by.spell());
    }

    /** A record's: its spell's colour, white for none, and the wood's of the staff its caster bears now. */
    static Hues hues(final ServerLevel level, final CastRecord by) {
        return hues(level, by.spell(), by.caster());
    }

    private static Hues hues(final ServerLevel level, final Optional<ResourceLocation> spell, final UUID by) {
        return new Hues(spell.map(Cantrip.definitions().spells()::get).map(s -> PartsValue.colour(Cantrip.definitions(), s)).orElse(0xFFFFFF), spell.isPresent() ? wood(level, by) : 0);
    }

    /** The colour of the wood of the staff somebody bears, as {@link Hues} holds it. */
    public static int wood(final ServerLevel level, final UUID of) {
        return Hues.of(0, Cantrip.worlds().at(level).battle().wood(of).flatMap(Defs.Wood::colour)).wood();
    }

    /** The player whose own client showed this at the press, if one did. */
    static Optional<ServerPlayer> shown(final ServerLevel level, final Arena.Delivery d) {
        return d.atPress() && level.getPlayerByUUID(d.caster()) instanceof ServerPlayer p ? Optional.of(p) : Optional.empty();
    }

    private static void play(final ServerLevel level, final EffectRun run, final Optional<ServerPlayer> shown) {
        if (shown.isPresent()) HeddleApi.effects().play(level, run, shown.get());
        else HeddleApi.effects().play(level, run);
    }

    private static void sound(final ServerLevel level, final CastSounds s, final Vec3 at, final @Nullable ServerPlayer shown) {
        level.playSound(shown, at.x, at.y, at.z, s.sound(), SoundSource.PLAYERS, s.volume(), s.pitch());
    }
}
