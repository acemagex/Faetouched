package net.faetouched.fixes.mixin.effortlessbuildingexpanded;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fix {@code building_expanded_unloaded_settings}: every setting of the mod is read here. After a failed join the game ticks once
 * more in that world. If the server has stopped by then, NeoForge has unloaded the server settings: the mod asks for one, and the
 * error ends the game. In a world no other kind of setting can be missing: the client's and the common ones stay loaded.
 */
@Mixin(targets = "sophisticated.building.neoforge.platform.NeoForgeConfigHelper$Value", remap = false)
public abstract class ConfigValueMixin {

    /** The default for the game's own thread, while it is in a world. For the server's, and before any world, the error stays. */
    @WrapOperation(method = "get", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/common/ModConfigSpec$ConfigValue;get()Ljava/lang/Object;"))
    private Object faetouched_fixes$unloaded(ModConfigSpec.ConfigValue<?> setting, Operation<Object> read) {
        try {
            return read.call(setting);
        } catch (IllegalStateException e) {
            final Minecraft game = Minecraft.getInstance();
            if (!game.isSameThread() || game.level == null) {
                throw e;
            }
            return setting.getDefault();
        }
    }
}
