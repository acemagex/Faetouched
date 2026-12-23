package net.faetouched.fixes.mixin.immersiveportals;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.faetouched.fixes.fix.immersiveportals.PreviewsSeenDuck;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "space.yuna.boost.Previews$Seen", remap = false)
public abstract class UniumPreviewsSeenMixin implements PreviewsSeenDuck {

    @Shadow
    @Final
    ServerLevel level;

    @Shadow
    @Final
    Long2IntOpenHashMap shown;

    @Override
    public ServerLevel faetouched_fixes$level() {
        return level;
    }

    @Override
    public Long2IntOpenHashMap faetouched_fixes$shown() {
        return shown;
    }
}
