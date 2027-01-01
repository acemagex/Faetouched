package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Sessions;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Another mod's thread that has taken the castle's land for the player's finds nothing there, as where nothing is loaded. */
@Mixin(ClientChunkCache.class)
public abstract class ClientChunkCacheMixin {

    @Shadow
    @Final
    private LevelChunk emptyChunk;

    @Shadow
    @Final
    ClientLevel level;

    @Inject(method = "getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/LevelChunk;", at = @At("HEAD"), cancellable = true)
    private void wicket$land(final int x, final int z, final ChunkStatus status, final boolean load, final CallbackInfoReturnable<LevelChunk> ci) {
        if (Sessions.hidesTheLand(level)) ci.setReturnValue(load ? emptyChunk : null);
    }
}
