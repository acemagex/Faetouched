package dev.acemagex.tendon.compat.geckolib.client;

import dev.acemagex.tendon.client.Bones;
import dev.acemagex.tendon.core.Pose;
import dev.acemagex.tendon.core.Rig;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.world.entity.Entity;
import org.joml.Vector3d;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationProcessor;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;

/** GeckoLib's bones. One model's bones are shared by every creature drawn with it, so nothing may stay in them. Internal. */
public record GeoBones(BakedGeoModel model, GeoAnimatable animatable) implements Bones, Rig.Skeleton {

    @Override
    public Rig.Skeleton skeleton() {
        return this;
    }

    private GeoBone bone(final String name) {
        return model.getBone(name).orElseThrow(() -> new IllegalStateException("the model has no bone " + name));
    }

    @Override
    public Object[] find(final List<String> names) {
        return names.stream().map(this::bone).toArray();
    }

    @Override
    public void read(final Object[] bones, final Pose to) {
        for (int i = 0; i < bones.length; i++) {
            final GeoBone b = (GeoBone) bones[i];
            final Pose.Joint j = to.joints[i];
            j.pos.set(b.getPosX(), b.getPosY(), b.getPosZ());
            j.rot.set(b.getRotX(), b.getRotY(), b.getRotZ());
            j.scale.set(b.getScaleX(), b.getScaleY(), b.getScaleZ());
        }
    }

    @Override
    public void write(final Object[] bones, final Pose from) {
        for (int i = 0; i < bones.length; i++) {
            final GeoBone b = (GeoBone) bones[i];
            final Pose.Joint j = from.joints[i];
            b.updatePosition((float) j.pos.x, (float) j.pos.y, (float) j.pos.z);
            b.updateRotation((float) j.rot.x, (float) j.rot.y, (float) j.rot.z);
            // GeckoLib takes a marked bone for one its next animation has set, and would then leave our values in it
            b.resetStateChanges();
        }
    }

    @Override
    public Set<String> playing() {
        final Set<String> out = new HashSet<>();
        if (!(animatable instanceof final Entity entity)) return out;
        final AnimatableManager<?> manager = animatable.getAnimatableInstanceCache().getManagerForId(entity.getId());
        for (final AnimationController<?> c : manager.getAnimationControllers().values()) {
            final AnimationProcessor.QueuedAnimation a = c.getCurrentAnimation();
            if (a != null && c.getAnimationState() != AnimationController.State.STOPPED) out.add(a.animation().name());
        }
        return out;
    }

    @Override
    public List<String> tops() {
        return model.topLevelBones().stream().map(GeoBone::getName).toList();
    }

    @Override
    public boolean has(final String name) {
        return model.getBone(name).isPresent();
    }

    @Override
    public String parent(final String name) {
        return Optional.ofNullable(bone(name).getParent()).map(GeoBone::getName).orElse(null);
    }

    @Override
    public boolean hasBoxes(final String name) {
        return !bone(name).getCubes().isEmpty();
    }

    @Override
    public Vector3d pivot(final String name) {
        final GeoBone b = bone(name);
        return new Vector3d(b.getPivotX(), b.getPivotY(), b.getPivotZ());
    }
}
