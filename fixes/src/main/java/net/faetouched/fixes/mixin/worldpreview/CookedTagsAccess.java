package net.faetouched.fixes.mixin.worldpreview;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Fix {@code world_preview_cooked_tags}: whether Load My F***ing Tags has something to say, see {@link CookedTagsMixin}. */
@Mixin(targets = "io.wispforest.lmft.LMFTCommon", remap = false)
public interface CookedTagsAccess {

    @Accessor("areTagsCooked")
    static boolean faetouched_fixes$cooked() {
        throw new AssertionError();
    }

    @Accessor("areTagsCooked")
    static void faetouched_fixes$setCooked(boolean cooked) {
        throw new AssertionError();
    }
}
