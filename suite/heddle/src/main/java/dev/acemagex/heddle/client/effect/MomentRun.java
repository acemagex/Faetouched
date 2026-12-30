package dev.acemagex.heddle.client.effect;

import dev.acemagex.heddle.effect.EffectLayer;
import dev.acemagex.heddle.effect.EffectMoment;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** One playing of a set of layers: where it is, how old it is, and when it lets nothing more go. Client thread only. Internal. */
public final class MomentRun {

    /**
     * Where an effect is.
     *
     * @param way its direction, of length 1: out of the surface, or the way a spell flies
     * @param to  the far end of an effect between two points
     */
    public record Place(Vec3 at, Vector3f way, Optional<Vec3> to) { }

    /** Starts a Photon effect where a run is; null when it can't. */
    @FunctionalInterface
    public interface Photon {
        @Nullable Object start(ResourceLocation fx, int argb);
    }

    /**
     * What is asked for.
     *
     * @param file   the effect file, whose fade follows
     * @param moment empty for a plain effect
     * @param ticks  how long it lasts; 0 for one that does not last by itself
     * @param gem    0 for none, as {@code wood}
     * @param where  asked once a tick; empty when what it was on is gone, and it then stays where it was
     */
    public record Ask(ResourceLocation file, Optional<EffectMoment> moment, int ticks, float scale, int gem, int wood, Supplier<Optional<Place>> where, Photon photon) {
        Ask with(final EffectMoment m, final int newTicks, final Place fixed) {
            return new Ask(file, Optional.of(m), newTicks, scale, gem, wood, () -> Optional.of(fixed), photon);
        }

        Ask with(final int newTicks) {
            return new Ask(file, moment, newTicks, scale, gem, wood, where, photon);
        }
    }

    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();

    final Ask ask;
    final ClientLevel level;
    final List<EffectLayer> layers;
    final List<LayerCloud> clouds = new ArrayList<>();
    final EffectBudget.@Nullable Meter meter;
    /** Each Photon layer's handle, by the layer's number; null before it starts and after it is let go. */
    final Object[] photon;
    private Place now;
    private Place before;
    private int age = -1;
    private long asked = -1;
    private boolean stopped;
    private boolean failed;
    private boolean replaced;
    /** Whether its end has been seen to, and its fade begun. */
    boolean faded;
    /** What Photon plays of it, when it is a spell file's; null for any other, and where Photon failed (0.28.0). */
    SpellHook.@Nullable Played spell;
    /** How many ticks a spell file's moment goes on that isn't held; 0 for any other run. */
    int lasts;
    /** How many ticks ago Photon was told to let nothing more go. */
    int after;
    /** Whether it shows the plain mark, since what was asked for can't be played. */
    boolean mark;

    MomentRun(final Ask ask, final ClientLevel level, final List<EffectLayer> layers, final Place first, final EffectBudget.@Nullable Meter meter) {
        this.ask = ask;
        this.level = level;
        this.layers = layers;
        this.now = first;
        this.before = first;
        this.meter = meter;
        this.photon = new Object[layers.size()];
    }

    /** Once a client tick, by whoever comes first: where it is now, and a tick older. */
    void refresh(final long tick) {
        if (tick == asked) return;
        asked = tick;
        age++;
        before = now;
        if (stopped) return;
        where().ifPresent(p -> now = p);
        // what flies points the way it flies, whatever it was given
        if (ask.moment().filter(EffectMoment.FLIGHT::equals).isPresent()) {
            final Vec3 moved = now.at().subtract(before.at());
            final Vector3f way = now.to().map(t -> t.subtract(now.at())).orElse(moved).toVector3f();
            now = new Place(now.at(), way.lengthSquared() > 1.0E-6F ? way.normalize() : before.way(), now.to());
        }
    }

    /** The game ticks its particles with no guard of ours about it: a place that can't be told is one that is gone. */
    private Optional<Place> where() {
        try {
            return ask.where().get();
        } catch (final RuntimeException e) {
            if (!failed) LOG.error("Heddle: effect {}: where it is could not be told; it stays where it was", ask.file(), e);
            failed = true;
            return Optional.empty();
        }
    }

    Place now() {
        return now;
    }

    Place before() {
        return before;
    }

    /** Where it is between the last tick and this one. */
    Place at(final float partial) {
        if (partial >= 1) return now;
        final Vector3f way = new Vector3f(before.way()).lerp(now.way(), partial);
        return new Place(before.at().lerp(now.at(), partial), way.lengthSquared() > 1.0E-6F ? way.normalize() : now.way(),
                now.to().map(to -> before.to().orElse(to).lerp(to, partial)));
    }

    /** How many ticks a layer has been on; below 0 before it starts. */
    int age(final EffectLayer layer) {
        return age - layer.start();
    }

    boolean stopped() {
        return stopped;
    }

    /** Whether a layer lets nothing more go. */
    boolean over(final EffectLayer layer) {
        return stopped || age(layer) >= layer.ticks(ask.ticks());
    }

    /** Whether every layer is over: what is in the air may still be there. */
    boolean over() {
        if (stopped || ask.ticks() > 0 && age >= ask.ticks()) return true;
        if (ask.ticks() > 0) return false;
        if (lasts > 0 && age < lasts) return false;
        for (final EffectLayer l : layers) if (!over(l)) return false;
        return true;
    }

    /** The ticks a run that is held has yet to go on. */
    int toCome() {
        return Math.max(1, ask.ticks() - Math.max(0, age));
    }

    int left() {
        return Math.max(1, ask.ticks() - age);
    }

    /** Lets nothing more go; what is in the air lives out its life, and what fades then fades. */
    public void stop() {
        stopped = true;
    }

    /** Stopped because another takes its place, or nobody wants to see it: no fade follows. */
    public void replace() {
        stopped = true;
        replaced = true;
    }

    boolean replaced() {
        return replaced;
    }
}
