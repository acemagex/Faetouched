package net.faetouched.fixes.mixin.minecraft;

import com.llamalad7.mixinextras.sugar.Local;
import net.faetouched.fixes.core.FixesMixinPlugin;
import net.faetouched.fixes.fix.flight.Flight;
import net.faetouched.fixes.fix.flight.FlightAllowance;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code flight_speed_limit}: the player's own game decides where they fly, so the server looks at every step of a glide. This is
 * the place right after the game's own look at whoever moves too quickly, and what follows is the same.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class GlideCheckMixin extends ServerCommonPacketListenerImpl {

    @Shadow
    public ServerPlayer player;

    @Unique
    private final FlightAllowance faetouched_fixes$allowance = new FlightAllowance();

    private GlideCheckMixin() {
        super(null, null, null);
    }

    @Shadow
    public abstract void teleport(double x, double y, double z, float yRot, float xRot);

    @Inject(method = "handleMovePlayer", cancellable = true, at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/server/level/ServerPlayer;getBoundingBox()Lnet/minecraft/world/phys/AABB;"))
    private void faetouched_fixes$looks(ServerboundMovePlayerPacket packet, CallbackInfo ci, @Local(ordinal = 0) double x, @Local(ordinal = 1) double y,
            @Local(ordinal = 2) double z) {
        if (!player.isFallFlying() || player.isChangingDimension() || isSingleplayerOwner()) return;
        if (Flight.lets(faetouched_fixes$allowance, player, x - player.getX(), y - player.getY(), z - player.getZ())) return;
        FixesMixinPlugin.LOG.warn("{} flew faster than the limit and is set back", player.getName().getString());
        teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
        ci.cancel();
    }
}
