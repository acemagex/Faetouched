package net.faetouched.fixes.mixin.immersiveportals;

import java.util.function.Consumer;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.faetouched.fixes.fix.immersiveportals.FarLand;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import qouteall.imm_ptl.core.chunk_loading.ImmPtlClientChunkMap;

/**
 * Tells Unium what Immersive Portals' chunk store loads and drops, as Unium's own hooks do in the game's store.
 * Chunk events stay silent for far land, so map mods do not record it. Worlds the player only sees through a portal
 * are left out: Unium's book serves one world, and one chunk from another would wipe it.
 */
@Mixin(value = ImmPtlClientChunkMap.class, remap = false)
public abstract class FarLandChunkStoreMixin {

    @WrapMethod(method = "replaceWithPacketData")
    private LevelChunk faetouched_fixes$bookLoad(int x, int z, FriendlyByteBuf buf, CompoundTag heightmaps,
                                                 Consumer<ClientboundLevelChunkPacketData.BlockEntityTagOutput> blockEntities,
                                                 Operation<LevelChunk> original) {
        final ClientLevel level = (ClientLevel) ((ClientChunkCache) (Object) this).getLevel();
        if (!UniumClientSideAccess.faetouched_fixes$acceptsPreview(level)) {
            return original.call(x, z, buf, heightmaps, blockEntities);
        }
        final long pos = ChunkPos.asLong(x, z);
        final boolean preview = heightmaps != null && heightmaps.contains(FarLand.PREVIEW_MARK);
        LevelChunk chunk = null;
        UniumPreviewChunksAccess.faetouched_fixes$loading(this, pos, preview);
        try {
            chunk = original.call(x, z, buf, heightmaps, blockEntities);
            return chunk;
        } finally {
            UniumPreviewChunksAccess.faetouched_fixes$loaded(this, pos, preview, chunk);
        }
    }

    @WrapWithCondition(method = "replaceWithPacketData", at = @At(value = "INVOKE",
            target = "Lqouteall/imm_ptl/core/platform_specific/O_O;postClientChunkLoadEvent(Lnet/minecraft/world/level/chunk/LevelChunk;)V"))
    private boolean faetouched_fixes$realLoadOnly(LevelChunk chunk) {
        return !UniumPreviewChunksAccess.faetouched_fixes$isLoading();
    }

    @WrapMethod(method = "drop")
    private void faetouched_fixes$bookDrop(ChunkPos pos, Operation<Void> original) {
        UniumPreviewChunksAccess.faetouched_fixes$dropping(this, pos.toLong());
        try {
            original.call(pos);
        } finally {
            UniumPreviewChunksAccess.faetouched_fixes$setDropping(false);
        }
    }

    @WrapWithCondition(method = "drop", at = @At(value = "INVOKE",
            target = "Lqouteall/imm_ptl/core/platform_specific/O_O;postClientChunkUnloadEvent(Lnet/minecraft/world/level/chunk/LevelChunk;)V"))
    private boolean faetouched_fixes$realUnloadOnly(LevelChunk chunk) {
        return !UniumPreviewChunksAccess.faetouched_fixes$isDropping();
    }
}
