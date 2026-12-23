package net.faetouched.fixes.mixin.immersiveportals;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Unium's client book of which chunks are far land. It serves one chunk store (its owner) at a time. */
@Mixin(targets = "space.yuna.boost.client.PreviewChunks", remap = false)
public interface UniumPreviewChunksAccess {

    @Accessor("owner")
    static Object faetouched_fixes$owner() {
        throw new AssertionError();
    }

    @Accessor("SHOWN")
    static Long2ObjectOpenHashMap<?> faetouched_fixes$shown() {
        throw new AssertionError();
    }

    @Accessor("loading")
    static boolean faetouched_fixes$isLoading() {
        throw new AssertionError();
    }

    @Accessor("dropping")
    static boolean faetouched_fixes$isDropping() {
        throw new AssertionError();
    }

    @Accessor("dropping")
    static void faetouched_fixes$setDropping(boolean dropping) {
        throw new AssertionError();
    }

    @Invoker("loading")
    static void faetouched_fixes$loading(Object store, long pos, boolean preview) {
        throw new AssertionError();
    }

    @Invoker("loaded")
    static void faetouched_fixes$loaded(Object store, long pos, boolean preview, LevelChunk chunk) {
        throw new AssertionError();
    }

    @Invoker("dropping")
    static void faetouched_fixes$dropping(Object store, long pos) {
        throw new AssertionError();
    }

    @Invoker("retract")
    static boolean faetouched_fixes$retract(ClientLevel level, long pos) {
        throw new AssertionError();
    }
}
