package dev.acemagex.heddle.compat.photon.client;

import com.lowdragmc.photon.client.fx.BlockEffectExecutor;
import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXData;
import com.lowdragmc.photon.client.fx.FXEffectExecutor;
import com.lowdragmc.photon.client.fx.FXHelper;
import com.lowdragmc.photon.client.fx.FXRuntime;
import com.lowdragmc.photon.client.fx.IEffectExecutor;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import com.lowdragmc.photon.client.gameobject.emitter.beam.BeamConfig;
import com.lowdragmc.photon.client.gameobject.emitter.beam.BeamEmitter;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import dev.acemagex.heddle.client.EffectHook;
import dev.acemagex.heddle.client.effect.SpellHook;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Heddle's Photon hook (api-sketch-0.10.md, section 9): plays a Photon effect file ({@code assets/<ns>/fx/<path>.fx})
 * at a block or on an entity, as the drawing trial played one (its {@code PhotonPiece}, seen in the game): an executor,
 * an offset from the block's centre (or the entity's eye), a rotation, a scale, then {@code start()}. Loaded only when
 * Photon is installed, by name from {@code META-INF/heddle/hooks.properties}; nothing else in Heddle names this class.
 *
 * <p>0.11.0 (api-sketch-0.11.md, section 4.4): a started effect kept as a handle, coloured by each particle emitter's
 * start colour set right after {@code start()}, and a beam built in code and aimed by its transform. These are
 * <b>unseen</b>: written from the calls the second drawing trial makes ({@code PhotonPiece2}, compiled against Photon
 * 2.2.12, never yet seen drawing), and reached only when the client switches {@code photon_colour} and {@code photon_beams} (named {@code photon_tint} and {@code photon_beam} until 0.13.0, which turned them on)
 * are on (on by default since 0.13.0). Internal.
 */
public final class PhotonEffects implements EffectHook {

    private final PhotonSpells spells = new PhotonSpells();

    @Override
    public SpellHook spells() {
        return spells;
    }

    @Override
    public boolean has(final ResourceLocation fx) {
        return FXHelper.getFX(fx) != null;
    }

    @Override
    public boolean playAt(final ClientLevel level, final BlockPos block, final Vec3 offsetFromCentre, final Quaternionf rotation, final float scale,
                          final ResourceLocation fx) {
        return startAt(level, block, offsetFromCentre, rotation, scale, fx, 0) != null;
    }

    @Override
    public boolean playOn(final ClientLevel level, final Entity entity, final Vec3 offsetFromEye, final Quaternionf rotation, final float scale,
                          final ResourceLocation fx) {
        return startOn(level, entity, offsetFromEye, rotation, scale, fx, 0) != null;
    }

    @Override
    public Object startAt(final ClientLevel level, final BlockPos block, final Vec3 offsetFromCentre, final Quaternionf rotation, final float scale,
                          final ResourceLocation fx, final int argb) {
        final FX effect = FXHelper.getFX(fx);
        if (effect == null) return null;
        final BlockEffectExecutor exec = new BlockEffectExecutor(effect, level, block);
        exec.setOffset(new Vector3f((float) offsetFromCentre.x, (float) offsetFromCentre.y, (float) offsetFromCentre.z));
        exec.setRotation(new Quaternionf(rotation));
        exec.setScale(new Vector3f(scale, scale, scale));
        exec.setAllowMulti(true);
        exec.start();
        if (argb != 0) tint(exec, argb);
        return exec;
    }

    @Override
    public Object startOn(final ClientLevel level, final Entity entity, final Vec3 offsetFromEye, final Quaternionf rotation, final float scale,
                          final ResourceLocation fx, final int argb) {
        final FX effect = FXHelper.getFX(fx);
        if (effect == null) return null;
        final EntityEffectExecutor exec = new EntityEffectExecutor(effect, level, entity, EntityEffectExecutor.AutoRotate.NONE);
        exec.setOffset(new Vector3f((float) offsetFromEye.x, (float) offsetFromEye.y, (float) offsetFromEye.z));
        exec.setRotation(new Quaternionf(rotation));
        exec.setScale(new Vector3f(scale, scale, scale));
        exec.setAllowMulti(true);
        exec.start();
        if (argb != 0) tint(exec, argb);
        return exec;
    }

    /** Unseen: each particle emitter's start colour, set after {@code start()} made the runtime (the trial's {@code start} way). */
    private static void tint(final FXEffectExecutor exec, final int argb) {
        if (exec.getRuntime() == null) return;
        for (final IFXObject o : exec.getRuntime().objects.values()) {
            if (o instanceof ParticleEmitter p) p.runtime().startColor.set(NumberFunction.color(argb));
        }
    }

    /** Unseen: a beam built in code, its own config (an end vector is shared by every copy of one config). */
    private record Beam(FXRuntime runtime, BeamEmitter emitter) { }

    @Override
    public Object beam(final ClientLevel level, final Vec3 from, final Vec3 to, final float width, final int argb) {
        final BeamConfig config = new BeamConfig();
        config.getEnd().set(0, 0, -1);
        config.setLooping(true);
        config.setWidth(NumberFunction.constant(width));
        config.setColor(NumberFunction.color(argb == 0 ? 0xFFFFFFFF : argb));
        final List<IFXObject> objects = new ArrayList<>();
        objects.add(new BeamEmitter(config));
        final FXRuntime runtime = new FXRuntime(new FXData(objects));
        runtime.emit((IEffectExecutor) () -> level);
        BeamEmitter found = null;
        for (final IFXObject o : runtime.objects.values()) if (o instanceof BeamEmitter b) found = b;
        if (found == null) {
            runtime.destroy(true);
            return null;
        }
        final Beam beam = new Beam(runtime, found);
        aim(beam, from, to);
        return beam;
    }

    @Override
    public void aim(final Object handle, final Vec3 a, final Vec3 b) {
        if (!(handle instanceof Beam beam)) return;
        final Vector3f from = new Vector3f((float) a.x, (float) a.y, (float) a.z);
        final Vector3f to = new Vector3f((float) (b.x - a.x), (float) (b.y - a.y), (float) (b.z - a.z));
        final float length = to.length();
        beam.emitter().updatePos(from);
        beam.emitter().getConfig().getEnd().set(0, 0, -1);
        if (length > 1e-4F) beam.emitter().updateRotation(new Quaternionf().rotationTo(0, 0, -1, to.x / length, to.y / length, to.z / length));
        beam.emitter().updateScale(new Vector3f(1, 1, Math.max(length, 1e-3F)));
    }

    @Override
    public void move(final Object handle, final Vec3 to) {
        if (handle instanceof BlockEffectExecutor exec && exec.getRuntime() != null) exec.getRuntime().getRoot().updatePos(new Vector3f((float) to.x, (float) to.y, (float) to.z));
    }

    @Override
    public void finish(final Object handle) {
        if (handle instanceof Beam beam) beam.runtime().destroy(false);
        else if (handle instanceof FXEffectExecutor exec && exec.getRuntime() != null) exec.getRuntime().destroy(false);
    }

    @Override
    public boolean alive(final Object handle) {
        if (handle instanceof Beam beam) return beam.runtime().isAlive();
        if (handle instanceof FXEffectExecutor exec) return exec.getRuntime() != null && exec.getRuntime().isAlive();
        return false;
    }

    @Override
    public void stop(final Object handle) {
        if (handle instanceof Beam beam) beam.runtime().destroy(true);
        else if (handle instanceof FXEffectExecutor exec && exec.getRuntime() != null) exec.getRuntime().destroy(true);
    }
}
