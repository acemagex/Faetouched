package dev.acemagex.pollard.compat.jade.client;

import dev.acemagex.pollard.client.lean.SeenAgain;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;
import snownee.jade.api.Accessor;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.callback.JadeRayTraceCallback;
import snownee.jade.api.config.IWailaConfig;
import snownee.jade.overlay.RayTracing;

/** Jade asks each tick, once it has found something, what is to be named: here that is what is seen beside a leaning tree. */
final class SeenTarget implements JadeRayTraceCallback {

    /** Jade looks a little farther than the hand reaches. */
    private static final double FARTHER = 1.001;

    private final IWailaClientRegistration jade;
    private boolean unfit;

    SeenTarget(final IWailaClientRegistration jade) {
        this.jade = jade;
        // not part of what Jade promises to other mods: a version without it is to show here and not in the game
        own(null);
    }

    @Override
    @Nullable
    public Accessor<?> onRayTrace(final HitResult found, @Nullable final Accessor<?> named, @Nullable final Accessor<?> first) {
        if (found == null || unfit) return named;
        try {
            return own(found) ? seen(found, named) : named;
        } catch (final LinkageError another) {
            unfit = true;
            SeenAgain.unfit();
            return named;
        }
    }

    /**
     * Whether Jade asks about what it found itself. Jade Addons asks too, about a block of a contraption while Jade still looks,
     * and that hit is in the contraption's own coordinates.
     */
    private static boolean own(@Nullable final HitResult found) {
        return found == RayTracing.INSTANCE.getTarget();
    }

    @Nullable
    private Accessor<?> seen(final HitResult found, @Nullable final Accessor<?> named) {
        final Minecraft mc = Minecraft.getInstance();
        final Entity who = mc.getCameraEntity();
        // Jade took over what the game had found
        if (who == null || mc.player == null || mc.hitResult == null || mc.hitResult == found) return named;
        final Vec3 place = SeenAgain.place(mc.hitResult);
        if (place == null) return named;

        // as Jade looks (its RayTracing), but toward the place that is seen
        final IWailaConfig.IConfigGeneral config = IWailaConfig.get().getGeneral();
        final Vec3 eye = who.getEyePosition(mc.getTimer().getGameTimeDeltaPartialTick(true));
        final Vec3 from = config.getPerspectiveMode() == IWailaConfig.PerspectiveMode.EYE ? eye : mc.gameRenderer.getMainCamera().getPosition();
        final double reach = mc.player.blockInteractionRange() + config.getExtendedReach() + from.distanceTo(eye);
        final Vec3 to = from.add(place.subtract(from).normalize().scale(reach * FARTHER));
        final boolean dry = who.level().getFluidState(BlockPos.containing(eye)).isEmpty();
        final IWailaConfig.FluidMode fluids = config.getDisplayFluids();
        final HitResult name = SeenAgain.name(found, mc.hitResult, who.level(), new ClipContext(from, to, ClipContext.Block.OUTLINE, dry ? fluids.ctx : ClipContext.Fluid.NONE, who));
        if (name == found) return named;
        final Accessor<?> block = block(name, who);
        if (block != null || fluids != IWailaConfig.FluidMode.FALLBACK) return block;
        return block(SeenAgain.name(found, mc.hitResult, who.level(), new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, who)), who);
    }

    /** The block as Jade's own look would give it; none if nothing is there, or nothing that is to be named. */
    @Nullable
    private Accessor<?> block(final HitResult name, final Entity who) {
        if (!(name instanceof final BlockHitResult hit) || hit.getType() == HitResult.Type.MISS) return null;
        final Level level = who.level();
        final BlockPos at = hit.getBlockPos();
        BlockState state = level.getBlockState(at);
        final FluidState fluid = state.getFluidState();
        final boolean bare = !fluid.isEmpty() && (state.is(Blocks.BARRIER) && jade.shouldHide(state) || state.getShape(level, at, CollisionContext.of(who)).isEmpty());
        if (bare) state = fluid.createLegacyBlock();
        if (jade.shouldHide(state)) return null;
        return jade.blockAccessor().blockState(state).blockEntity(level.getBlockEntity(at)).hit(hit).requireVerification().build();
    }
}
