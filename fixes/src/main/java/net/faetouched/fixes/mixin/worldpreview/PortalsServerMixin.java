package net.faetouched.fixes.mixin.worldpreview;

import java.lang.ref.WeakReference;

import com.caeruleusTait.world.preview.backend.stubs.DummyMinecraftServer;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import qouteall.q_misc_util.MiscHelper;

/**
 * Fix {@code world_preview_portals_server}: Immersive Portals takes the server constructed last for the one that runs, and asks
 * it for its overworld in every tick. World Preview's stand-in is such a server and has none, and it is done only seconds later.
 */
@Mixin(value = MiscHelper.class, remap = false)
public abstract class PortalsServerMixin {

    /** The last one that isn't a stand-in. Held weakly: a closed world must be able to go. */
    @Unique
    private static volatile WeakReference<MinecraftServer> faetouched_fixes$world = new WeakReference<>(null);

    @ModifyReturnValue(method = "getServer", at = @At("RETURN"))
    private static MinecraftServer faetouched_fixes$theOneThatRuns(MinecraftServer noted) {
        final MinecraftServer world = faetouched_fixes$world.get();
        if (!(noted instanceof DummyMinecraftServer)) {
            if (noted != null && noted != world) {
                faetouched_fixes$world = new WeakReference<>(noted);
            }
            return noted;
        }
        return world != null && world.isRunning() ? world : noted;
    }
}
