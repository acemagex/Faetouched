package net.faetouched.fixes.mixin.immersiveportals;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.EventHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import qouteall.imm_ptl.core.portal.Portal;
import qouteall.imm_ptl.core.teleportation.ServerTeleportationManager;

/**
 * Posts NeoForge's two dimension events for a crossing, as {@code ServerPlayer.changeDimension} does. Immersive
 * Portals moves the player itself and never calls that method, and the game's own changes never come through here, so
 * no crossing is posted twice.
 */
@Mixin(value = ServerTeleportationManager.class, remap = false)
public abstract class CrossingEventsMixin {

    private static final String TELEPORT = "teleportPlayer";
    private static final String FORCE_TELEPORT = "forceTeleportPlayer(Lnet/minecraft/server/level/ServerPlayer;"
            + "Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/world/phys/Vec3;Z)V";

    /** Notes the crossing's own from and to: a listener or an advancement may move the player on before the end. */
    @WrapOperation(method = {TELEPORT, FORCE_TELEPORT}, at = @At(value = "INVOKE",
            target = "Lqouteall/imm_ptl/core/teleportation/ServerTeleportationManager;changePlayerDimension("
                    + "Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/server/level/ServerLevel;"
                    + "Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;)V"))
    private void faetouched_fixes$noteCrossing(ServerTeleportationManager self, ServerPlayer player, ServerLevel from,
                                               ServerLevel to, Vec3 eyePos, Operation<Void> original,
                                               @Share("from") LocalRef<ResourceKey<Level>> fromRef,
                                               @Share("to") LocalRef<ResourceKey<Level>> toRef) {
        original.call(self, player, from, to, eyePos);
        fromRef.set(from.dimension());
        toRef.set(to.dimension());
    }

    /** At the very end, when the player's place is settled: a listener that teleports the player is not overruled. */
    @Inject(method = {TELEPORT, FORCE_TELEPORT}, at = @At("TAIL"))
    private void faetouched_fixes$postCrossing(CallbackInfo ci,
                                               @Local(argsOnly = true) ServerPlayer player,
                                               @Share("from") LocalRef<ResourceKey<Level>> fromRef,
                                               @Share("to") LocalRef<ResourceKey<Level>> toRef) {
        final ResourceKey<Level> from = fromRef.get();
        if (from != null) {
            EventHooks.firePlayerChangedDimensionEvent(player, from, toRef.get());
        }
    }

    /**
     * Asks other mods before a player crosses. A refusal is one more reason of Immersive Portals' own check, which
     * puts the player back in front of the portal. Only a crossing that would go ahead is asked about.
     */
    @ModifyReturnValue(method = "validatePlayerTeleportationAndGetReason", at = @At("RETURN"))
    private String faetouched_fixes$askForPlayer(String reason,
                                                 @Local(argsOnly = true) ServerPlayer player,
                                                 @Local(argsOnly = true) Portal portal) {
        if (reason != null || portal.getDestDim() == player.level().dimension()) {
            return reason;
        }
        return CommonHooks.onTravelToDimension(player, portal.getDestDim()) ? null : "another mod refused the crossing";
    }

    /** The same for a mob, an item or an empty vehicle: refused, it stays, and nothing of it has been changed yet. */
    @Inject(method = "teleportRegularEntity", cancellable = true, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;getDeltaMovement()Lnet/minecraft/world/phys/Vec3;", ordinal = 0))
    private void faetouched_fixes$askForEntity(Entity entity, Portal portal, CallbackInfo ci) {
        if (portal.getDestDim() != entity.level().dimension()
                && !CommonHooks.onTravelToDimension(entity, portal.getDestDim())) {
            ci.cancel();
        }
    }
}
