package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Reading;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import net.minecraft.server.WorldStem;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A world chosen in the castle is read without a page over it and without a standstill. Every question still comes. */
@Mixin(WorldOpenFlows.class)
public abstract class WorldOpenFlowsMixin {

    @Redirect(method = {"openWorld", "openWorldLoadLevelData", "openWorldLoadLevelStem"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;forceSetScreen(Lnet/minecraft/client/gui/screens/Screen;)V"))
    private void wicket$page(final Minecraft mc, final Screen s) {
        if (!Reading.unseen()) mc.forceSetScreen(s);
    }

    @Redirect(method = "loadWorldDataBlocking", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;managedBlock(Ljava/util/function/BooleanSupplier;)V"))
    private void wicket$waits(final Minecraft mc, final BooleanSupplier done) {
        if (!Reading.goesOn(mc, done)) mc.managedBlock(done);
    }

    @Inject(method = "openWorldCheckWorldStemCompatibility", at = @At("HEAD"), cancellable = true)
    private void wicket$dropped(final LevelStorageSource.LevelStorageAccess access, final WorldStem stem, final PackRepository packs, final Runnable no, final CallbackInfo ci) {
        if (Reading.dropped(access, stem)) ci.cancel();
    }
}
