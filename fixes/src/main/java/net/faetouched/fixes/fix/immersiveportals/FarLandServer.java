package net.faetouched.fixes.fix.immersiveportals;

import it.unimi.dsi.fastutil.longs.LongIterator;
import net.faetouched.fixes.mixin.immersiveportals.UniumPreviewChannelsAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundForgetLevelChunkPacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;
import qouteall.imm_ptl.core.McHelper;
import qouteall.imm_ptl.core.api.PortalAPI;
import qouteall.imm_ptl.core.chunk_loading.ImmPtlChunkTracking;
import qouteall.imm_ptl.core.network.PacketRedirection;

/** Server half of {@code immersive_portals_far_land}: what Unium's bookkeeping needs to know from Immersive Portals. */
public final class FarLandServer {

    /** Ticks between two looks for far land the player left behind. */
    private static final int EVERY_TICKS = 20;

    private FarLandServer() {
    }

    /**
     * The packet as Unium should see it. Immersive Portals wraps chunk and forget packets with the world they are for,
     * which hides them from Unium, and sends chunks of other worlds, which Unium would take for the player's own.
     *
     * @return null if the packet does not concern the world the player stands in
     */
    @Nullable
    public static Packet<?> asSeenByUnium(ServerPlayer player, Packet<?> packet) {
        if (packet instanceof ClientboundCustomPayloadPacket custom
                && custom.payload() instanceof PacketRedirection.Payload tagged) {
            if (!isChunkOrForget(tagged.packet())) {
                return null; // Unium looks at nothing else
            }
            final int players = PortalAPI.serverDimKeyToInt(player.server, player.serverLevel().dimension());
            return FarLand.concerns(tagged.dimensionIntId(), players) ? tagged.packet() : null;
        }
        if (isChunkOrForget(packet)
                && !FarLand.concerns(PacketRedirection.getForceRedirectDimension(), player.serverLevel().dimension())) {
            return null;
        }
        return packet;
    }

    private static boolean isChunkOrForget(Packet<?> packet) {
        return packet instanceof ClientboundLevelChunkWithLightPacket || packet instanceof ClientboundForgetLevelChunkPacket;
    }

    /**
     * Whether the client holds the real chunk. Unium starts an empty list when the player changes world, but
     * the client may have had that world's chunks through a portal all along.
     */
    public static boolean hasRealChunk(ServerPlayer player, ServerLevel level, long pos) {
        return ImmPtlChunkTracking.isPlayerWatchingChunk(player, level.dimension(), ChunkPos.getX(pos), ChunkPos.getZ(pos));
    }

    /**
     * How far this player gets real chunks. Unium plans with the server's distance; Immersive Portals loads the one the
     * player asked for, and far land beyond it would never be replaced.
     */
    public static int viewOf(ServerPlayer player, int serverDistance) {
        return Math.min(serverDistance, McHelper.getPlayerLoadDistance(player));
    }

    /** Sends a preview tagged with its world, so one that arrives while the player crosses a portal is refused. */
    public static void sendTagged(ServerPlayer player, Runnable send) {
        PacketRedirection.withForceRedirect(player.serverLevel(), send);
    }

    /** Takes back the far land that has left the player's view. */
    public static void takeBackLeftBehind(ServerPlayer player, PreviewsSeenDuck seen, int viewDistance) {
        if (player.tickCount % EVERY_TICKS != 0 || player.hasDisconnected()) {
            return;
        }
        final int view = viewOf(player, viewDistance);
        final SectionPos center = player.getLastSectionPos();
        final LongIterator shown = seen.faetouched_fixes$shown().keySet().iterator();
        while (shown.hasNext()) {
            final long pos = shown.nextLong();
            if (FarLand.leftBehind(pos, center.x(), center.z(), view)
                    && UniumPreviewChannelsAccess.faetouched_fixes$retract(player, seen.faetouched_fixes$level(), pos)) {
                shown.remove();
            }
        }
    }
}
