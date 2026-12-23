package net.faetouched.fixes.fix.immersiveportals;

import net.faetouched.fixes.mixin.immersiveportals.UniumPreviewChunksAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import qouteall.imm_ptl.core.ClientWorldLoader;
import qouteall.imm_ptl.core.chunk_loading.ImmPtlClientChunkMap;

/** Client half of {@code immersive_portals_far_land}. */
public final class FarLandClient {

    private FarLandClient() {
    }

    /**
     * Drops the far land of the world the player has just left. The game throws that world away; Immersive Portals
     * keeps it, and Unium, which books one world at a time, would forget these chunks were never real.
     */
    public static void leaveWorld() {
        if (!(UniumPreviewChunksAccess.faetouched_fixes$owner() instanceof ImmPtlClientChunkMap store)
                || UniumPreviewChunksAccess.faetouched_fixes$shown().isEmpty()
                || Minecraft.getInstance().player == null || !ClientWorldLoader.getIsInitialized()) {
            return;
        }
        final ClientLevel left = (ClientLevel) store.getLevel();
        if (!ClientWorldLoader.getClientWorlds().contains(left)) {
            return;
        }
        final long[] shown = UniumPreviewChunksAccess.faetouched_fixes$shown().keySet().toLongArray();
        ClientWorldLoader.withSwitchedWorld(left, () -> {
            for (long pos : shown) {
                UniumPreviewChunksAccess.faetouched_fixes$retract(left, pos);
            }
        });
    }
}
