package net.faetouched.fixes.fix.immersiveportals;

import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.world.level.ChunkPos;

/**
 * The rules of {@code immersive_portals_far_land}: Unium's far land (its "distant previews") beside Immersive
 * Portals. Plain, so they are testable without either mod.
 */
public final class FarLand {

    /** Unium marks a preview by this key among the packet's heightmaps. */
    public static final String PREVIEW_MARK = "unium_preview";

    /** Chunks past the view at which far land is taken back; wider than the view, so its edge does not flicker. */
    public static final int MARGIN = 2;

    private FarLand() {
    }

    /**
     * Whether far land shown at {@code pos} lies outside the view around (centerX, centerZ). Nothing else takes it
     * away: Immersive Portals sends "forget" only for real chunks it delivered, and its client store never evicts.
     */
    public static boolean leftBehind(long pos, int centerX, int centerZ, int viewDistance) {
        return !ChunkTrackingView.isInViewDistance(centerX, centerZ, viewDistance + MARGIN,
                ChunkPos.getX(pos), ChunkPos.getZ(pos));
    }

    /**
     * Whether a packet belongs to the world the player stands in.
     *
     * @param tagged  the world Immersive Portals sends the packet for, or null for an ordinary packet
     * @param players the player's world
     */
    public static boolean concerns(Object tagged, Object players) {
        return tagged == null || tagged.equals(players);
    }
}
