package net.faetouched.fixes.mixin.immersiveportals;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(targets = "space.yuna.boost.PreviewChannels", remap = false)
public interface UniumPreviewChannelsAccess {

    /** Asks the client to drop one far chunk. @return false if this client takes no far land now */
    @Invoker("retractPreview")
    static boolean faetouched_fixes$retract(ServerPlayer player, ServerLevel level, long pos) {
        throw new AssertionError();
    }
}
