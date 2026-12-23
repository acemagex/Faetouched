package net.faetouched.fixes.mixin.immersiveportals;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.faetouched.fixes.fix.immersiveportals.FarLandServer;
import net.faetouched.fixes.fix.immersiveportals.PreviewsSeenDuck;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Unium's server side of far land, given Immersive Portals' view of who holds which chunk (see {@link FarLandServer}). */
@Mixin(targets = "space.yuna.boost.Previews", remap = false)
public abstract class UniumPreviewsMixin {

    @Shadow
    private static int viewDistance(ServerLevel level) {
        throw new AssertionError();
    }

    @WrapMethod(method = "outgoing")
    private static void faetouched_fixes$unwrap(ServerPlayer player, Packet<?> packet, Operation<Void> original) {
        final Packet<?> seen = FarLandServer.asSeenByUnium(player, packet);
        if (seen != null) {
            original.call(player, seen);
        }
    }

    @WrapMethod(method = "sendOwn")
    private static void faetouched_fixes$tag(ServerPlayer player, Packet<?> packet, Operation<Void> original) {
        FarLandServer.sendTagged(player, () -> original.call(player, packet));
    }

    /** The first look-up in both methods asks Unium's list of real chunks. */
    @WrapOperation(method = {"plan", "trySend"}, require = 2, at = @At(value = "INVOKE", ordinal = 0,
            target = "Lit/unimi/dsi/fastutil/longs/LongOpenHashSet;contains(J)Z"))
    private static boolean faetouched_fixes$orSentByPortals(LongOpenHashSet real, long pos, Operation<Boolean> original,
                                                            @Local(argsOnly = true) ServerLevel level,
                                                            @Local(argsOnly = true) ServerPlayer player) {
        return original.call(real, pos) || FarLandServer.hasRealChunk(player, level, pos);
    }

    @WrapOperation(method = {"plan", "trySend"}, require = 2, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ChunkTrackingView;isInViewDistance(IIIII)Z"))
    private static boolean faetouched_fixes$playersOwnView(int centerX, int centerZ, int viewDistance, int x, int z,
                                                           Operation<Boolean> original,
                                                           @Local(argsOnly = true) ServerPlayer player) {
        return original.call(centerX, centerZ, FarLandServer.viewOf(player, viewDistance), x, z);
    }

    @Inject(method = "retract", at = @At("HEAD"))
    private static void faetouched_fixes$takeBackLeftBehind(ServerPlayer player, @Coerce Object seen, CallbackInfo ci) {
        final PreviewsSeenDuck duck = (PreviewsSeenDuck) seen;
        FarLandServer.takeBackLeftBehind(player, duck, viewDistance(duck.faetouched_fixes$level()));
    }
}
