package net.faetouched.fixes.mixin.worldpreview;

import net.minecraft.server.level.ServerChunkCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Fix {@code world_preview_put_away}: the thread that a level's chunks belong to, see {@link ClosingThreadMixin}. */
@Mixin(ServerChunkCache.class)
public interface ChunkThreadAccess {

    @Mutable
    @Accessor("mainThread")
    void faetouched_fixes$setMainThread(Thread thread);
}
