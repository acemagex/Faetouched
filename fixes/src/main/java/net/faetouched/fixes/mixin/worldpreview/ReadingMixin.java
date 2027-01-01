package net.faetouched.fixes.mixin.worldpreview;

import com.caeruleusTait.world.preview.client.gui.screens.PreviewTab;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.faetouched.fixes.fix.worldpreview.RunningWorld;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import org.spongepowered.asm.mixin.Mixin;

/** Fix {@code world_preview_running_world}: what mods remember of the data read last is put back once a map's is read. */
@Mixin(value = PreviewTab.class, remap = false)
public abstract class ReadingMixin {

    /** It waits until all is read, so nothing is written there any more when it returns. */
    @WrapMethod(method = "previewWorldCreationContext")
    private WorldCreationContext faetouched_fixes$leaveNoTrace(Operation<WorldCreationContext> read) {
        final Runnable putBack = RunningWorld.aroundAReading();
        try {
            return read.call();
        } finally {
            putBack.run();
        }
    }
}
