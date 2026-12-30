package net.faetouched.fixes.mixin.effortlessbuilding;

import com.llamalad7.mixinextras.sugar.Local;
import net.faetouched.fixes.fix.small.TooSmall;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fix {@code effortless_building_small_players}: Effortless Building sets and takes blocks itself and asks no event, so it is refused where the server hears of it. */
@Mixin(targets = "neoforge.nl.requios.effortlessbuilding.network.PacketHandler", remap = false)
public abstract class PacketHandlerMixin {

    @Inject(method = {"handlePlaceBuildMode", "handleBreakBuildMode", "handleUndo", "handleRedo"}, at = @At("HEAD"), cancellable = true)
    private static void faetouched_fixes$builds(CallbackInfo ci, @Local(argsOnly = true) ServerPlayer player) {
        if (TooSmall.refused(player)) ci.cancel();
    }
}
