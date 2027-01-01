package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Sessions;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.crafting.RecipeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The same for what only the game's own side of a land knows: without it a book of recipes would hold the castle's. */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {

    @Inject(method = "getRecipeManager", at = @At("HEAD"), cancellable = true)
    private void wicket$recipes(final CallbackInfoReturnable<RecipeManager> ci) {
        final ClientLevel other = Sessions.answersFor((ClientLevel) (Object) this);
        if (other != null) ci.setReturnValue(other.getRecipeManager());
    }

    @Inject(method = "potionBrewing", at = @At("HEAD"), cancellable = true)
    private void wicket$brewing(final CallbackInfoReturnable<PotionBrewing> ci) {
        final ClientLevel other = Sessions.answersFor((ClientLevel) (Object) this);
        if (other != null) ci.setReturnValue(other.potionBrewing());
    }

    @Inject(method = "enabledFeatures", at = @At("HEAD"), cancellable = true)
    private void wicket$features(final CallbackInfoReturnable<FeatureFlagSet> ci) {
        final ClientLevel other = Sessions.answersFor((ClientLevel) (Object) this);
        if (other != null) ci.setReturnValue(other.enabledFeatures());
    }
}
