package dev.acemagex.heddle.compat.photon.client;

import com.lowdragmc.lowdraglib2.Platform;
import com.lowdragmc.lowdraglib2.math.GradientColor;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXHelper;
import com.lowdragmc.photon.client.fx.FXRuntime;
import com.lowdragmc.photon.client.fx.IEffectExecutor;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import com.lowdragmc.photon.client.gameobject.emitter.Emitter;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.color.HDRGradient;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.lowdragmc.photon.client.gameobject.light.FogVolumeObject;
import com.lowdragmc.photon.client.gameobject.light.LightObject;
import com.lowdragmc.photon.gui.editor.FXProject;
import dev.acemagex.heddle.api.EffectRun;
import dev.acemagex.heddle.client.effect.MomentRun;
import dev.acemagex.heddle.client.effect.SpellHook;
import dev.acemagex.heddle.effect.SpellColour;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** Plays the moments of spell files in Photon (0.28.0). It calls Photon and registers nothing with it. Internal. */
final class PhotonSpells implements SpellHook {

    @Override
    public CompoundTag effect(final CompoundTag project) {
        final int made = project.getCompound("meta").getInt("version_num");
        if (made > FXProject.VERSION) throw new IllegalStateException("a newer Photon wrote it (form " + made + "; this one reads up to " + FXProject.VERSION + ")");
        final CompoundTag fx = project.getCompound("data").getCompound("fx").copy();
        fx.putInt("version", Math.max(1, made));   // an effect that names no form is taken for one of form 5
        return FXHelper.applyVersionFixes(fx);
    }

    @Override
    public Object ready(final CompoundTag fx, final int gem, final int wood) {
        SpellColour.bind(fx, gem, wood, this::gradient);
        return read(fx);
    }

    @Override
    public void known(final CompoundTag fx) {
        read(fx);
    }

    private static FX read(final CompoundTag fx) {
        final HolderLookup.Provider registries = Platform.getFrozenRegistry();
        final FX made = new FX();
        made.deserializeNBT(registries, fx);
        // What Photon does not know it leaves out, or reads as 0, without a throw. It can't write a kind that it doesn't know either.
        final Set<String> lost = kinds(fx, new TreeSet<>());
        lost.removeAll(kinds(made.serializeNBT(registries), new TreeSet<>()));
        if (!lost.isEmpty()) throw new IllegalStateException("this Photon doesn't know " + String.join(", ", outer(fx, lost, new TreeSet<>())));
        final int objects = fx.getCompound("fxData").getList("fxObjects", Tag.TAG_COMPOUND).size();
        final int read = made.getFxData().objects().size();
        if (read != objects) throw new IllegalStateException("of its " + objects + " objects this Photon reads " + read);
        return made;
    }

    /** The kinds named below a tag: Photon saves each object, value, shape and the like as {@code {type, data}}. */
    private static Set<String> kinds(final Tag tag, final Set<String> into) {
        if (tag instanceof final CompoundTag c) {
            if (c.contains("type", Tag.TAG_STRING) && c.contains("data")) into.add(c.getString("type"));
            for (final String key : c.getAllKeys()) kinds(c.get(key), into);
        } else if (tag instanceof final ListTag l) {
            for (final Tag t : l) kinds(t, into);
        }
        return into;
    }

    /** Of the kinds that are lost, those that lie in no other lost one: the rest went with them, and Photon may know it well. */
    private static Set<String> outer(final Tag tag, final Set<String> lost, final Set<String> into) {
        if (tag instanceof final CompoundTag c) {
            if (c.contains("data") && lost.contains(c.getString("type"))) into.add(c.getString("type"));
            else for (final String key : c.getAllKeys()) outer(c.get(key), lost, into);
        } else if (tag instanceof final ListTag l) {
            for (final Tag t : l) outer(t, lost, into);
        }
        return into;
    }

    @Override
    public CompoundTag gradient(final SpellColour.End start, final SpellColour.End end) {
        final GradientColor g = new GradientColor();
        g.getAP().clear();
        g.getRgbP().clear();
        int t = 0;
        for (final SpellColour.End e : List.of(start, end)) {
            g.getAP().add(new Vector2f(t, e.opacity()));
            g.getRgbP().add(new Vector4f(t, e.red(), e.green(), e.blue()));
            t++;
        }
        return new HDRGradient(g).serializeWrapper();
    }

    @Override
    public Played start(final Object ready, final ClientLevel level, final Where where) {
        final FXRuntime runtime = ((FX) ready).createRuntime();
        try {
            return new Playing(runtime, level, where);
        } catch (final RuntimeException | LinkageError e) {
            runtime.destroy(true);   // nothing half begun is left behind
            throw e;
        }
    }

    /** One moment in Photon, which asks it each tick and each frame where it is. */
    private static final class Playing implements IEffectExecutor, Played {

        private static final Vector3f UP = new Vector3f(0, 1, 0);

        /** A light, whose range Photon does not widen with the effect. */
        private record Lit(LightObject light, NumberFunction range) { }

        private final FXRuntime runtime;
        private final ClientLevel level;
        private final Where where;
        private final List<Lit> lights = new ArrayList<>();
        private final int length;
        private float rate = 1;
        private float age;

        Playing(final FXRuntime runtime, final ClientLevel level, final Where where) {
            this.runtime = runtime;
            this.level = level;
            this.where = where;
            put(where.at(1));
            runtime.emit(this);
            // Only now: emit() puts every object back to what its file says, and what was set before it is lost without a word
            float longest = (float) runtime.getTimelinePlayer().getDuration();
            for (final IFXObject o : runtime.objects.values()) {
                if (runtime.isSubEmitterTemplate(o.id())) continue;   // another emitter plays it, for as long as that one says
                longest = Math.max(longest, once(o));
                if (o instanceof final LightObject l) lights.add(new Lit(l, l.runtime().range.get()));
            }
            length = (int) Math.ceil(Math.min(longest, EffectRun.MAX_TICKS));
            widen();
        }

        /** The ticks an object takes to go through once; 0 for one with no time of its own, as a force field. */
        private static float once(final IFXObject o) {
            return switch (o) {
                case ParticleEmitter p -> {
                    final NumberFunction late = p.runtime().startDelay.get();   // a chance delay is as long as it may be
                    final float delay = p.runtime().getDelayMode() == ParticleConfig.DelayMode.Emitter ? Math.max(late.getFloat(0, () -> 0F), late.getFloat(0, () -> 1F)) : 0;
                    final float speed = p.runtime().simulationSpeed.get();
                    yield (Math.max(0, delay) + p.getLifetime()) / (speed > 0 ? speed : 1);
                }
                case Emitter e -> e.getStartDelay() + e.getLifetime();
                case LightObject l -> l.config.getLifetime();
                case FogVolumeObject f -> f.config.getLifetime();
                default -> 0;
            };
        }

        /** A moment is made pointing up, and one block long where it spans two points. */
        private void put(final MomentRun.Place p) {
            final IFXObject root = runtime.getRoot();
            final float size = where.scale();
            final Vector3f span = p.to().map(to -> to.subtract(p.at()).toVector3f()).orElse(null);
            final float far = span == null ? 0 : Math.max(1.0E-3F, span.length());
            root.setWorldPosition(p.at().x, p.at().y, p.at().z);   // exact: a float is off by up to 1/64 of a block 300,000 blocks out
            root.updateRotation(new Quaternionf().rotationTo(UP, span == null || far <= 1.0E-3F ? p.way() : span.div(far)));
            root.updateScale(new Vector3f(size, span == null ? size : far, size));
        }

        private void widen() {
            final float size = where.scale();
            if (size == 1) return;
            for (final Lit l : lights) {
                final float life = Math.max(1, l.light().config.getLifetime());
                final float t = l.light().config.isLooping() ? age % life / life : Math.min(1, age / life);
                l.light().runtime().range.set(NumberFunction.constant(l.range().getFloat(t, () -> 0.5F) * size));
            }
        }

        @Override
        public Level getLevel() {
            return level;
        }

        /** Photon calls it once for each of the steps it takes in a tick when it plays faster. */
        @Override
        public void updateFXObjectTick(final IFXObject o) {
            if (o != runtime.getRoot()) return;
            where.tick();
            put(where.at(1));
            age += rate / Math.max(1, (float) Math.ceil(rate));
            widen();
        }

        @Override
        public void updateFXObjectFrame(final IFXObject o, final float partial) {
            if (o == runtime.getRoot()) put(where.at(partial));
        }

        @Override
        public int length() {
            return length;
        }

        @Override
        public void rate(final float r) {
            rate = r;
            runtime.setRate(r);
        }

        @Override
        public boolean lost() {
            return !runtime.isFinished() && !runtime.isTracked();
        }

        @Override
        public boolean alive() {
            return !runtime.isFinished() && runtime.isTracked();
        }

        @Override
        public int sprites() {
            int n = 0;
            for (final IFXObject o : runtime.objects.values()) if (o instanceof final Emitter e) n += e.getParticleAmount();
            return n;
        }

        @Override
        public void finish() {
            runtime.destroy(false);
        }

        @Override
        public void end() {
            runtime.destroy(true);
        }
    }
}
