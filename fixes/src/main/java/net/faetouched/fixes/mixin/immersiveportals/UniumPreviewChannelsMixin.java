package net.faetouched.fixes.mixin.immersiveportals;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Unium refuses far land unless its hooks sit in the client's chunk store. Immersive Portals' store has them from
 * {@link FarLandChunkStoreMixin}, so it is judged as the game's own store, which it extends; Unium's other checks stay.
 */
@Mixin(targets = "space.yuna.boost.PreviewChannels", remap = false)
public abstract class UniumPreviewChannelsMixin {

    @Unique
    private static final String faetouched_fixes$PORTAL_STORE = "qouteall.imm_ptl.core.chunk_loading.ImmPtlClientChunkMap";
    @Unique
    private static final String faetouched_fixes$GAME_STORE = "net.minecraft.client.multiplayer.ClientChunkCache";

    @WrapMethod(method = "previewRefusal")
    private static String faetouched_fixes$acceptPortalStore(Connection connection, String listener, String store,
                                                             boolean gameStore, Operation<String> original) {
        return faetouched_fixes$PORTAL_STORE.equals(store)
                ? original.call(connection, listener, faetouched_fixes$GAME_STORE, true)
                : original.call(connection, listener, store, gameStore);
    }
}
