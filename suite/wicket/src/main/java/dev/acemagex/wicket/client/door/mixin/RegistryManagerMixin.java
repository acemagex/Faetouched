package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Sessions;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.RegistryManager;
import net.neoforged.neoforge.registries.RegistrySnapshot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A server's numbers for blocks and items are put in the place of the game's by emptying every list first. The castle has the game's own
 * numbers, so nothing would change, but the server of an open world reads these lists on its own thread.
 */
@Mixin(value = RegistryManager.class, remap = false)
public abstract class RegistryManagerMixin {

    @Inject(method = "applySnapshot(Ljava/util/Map;Z)Ljava/util/Set;", at = @At("HEAD"), cancellable = true)
    private static void wicket$keeps(final Map<ResourceLocation, RegistrySnapshot> all, final boolean ownWorld, final CallbackInfoReturnable<Set<ResourceKey<?>>> ci) {
        if (Sessions.sparesTheWorld()) ci.setReturnValue(Set.of());
    }
}
