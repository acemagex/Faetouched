package net.faetouched.fixes.mixin.worldpreview;

import com.caeruleusTait.world.preview.client.gui.screens.PreviewTab;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.faetouched.fixes.fix.worldpreview.OneReading;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fix {@code world_preview_one_reading}: notes what was read in the background for a map. */
@Mixin(value = PreviewTab.class, remap = false)
public abstract class ReadBeforeMixin {

    @ModifyReturnValue(method = "previewWorldCreationContext", at = @At("RETURN"))
    private WorldCreationContext faetouched_fixes$note(WorldCreationContext read) {
        OneReading.note(read.worldgenRegistries(), read.dataPackResources());
        return read;
    }
}
