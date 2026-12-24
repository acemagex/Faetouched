package dev.acemagex.helve.api;

import java.util.Collection;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * The surfaces of a server. They are kept in memory only: a block puts its own when it loads and removes it when it goes, and
 * nothing is left behind in the world. Implemented by Helve only. Server thread only.
 */
public interface Surfaces {

    /** Parts on one surface at most. */
    int MAX_PARTS = 48;
    /** Blocks from the middle of its block position to a surface's origin at most. */
    double MAX_OFFSET = 8;

    /**
     * Puts a surface into a level, in place of one with the same ID.
     *
     * @param origin where its parts are measured from, at most {@link #MAX_OFFSET} blocks from the middle of the ID's position
     */
    SurfaceHandle put(ServerLevel level, SurfaceId id, Vec3 origin, Collection<Part> parts, SurfaceOwner owner);

    /**
     * Puts a surface into this player's level that is there for them alone: nobody else is told of it, sees it or can work it. It is removed
     * when they leave the level or the server. An ID still names one surface: this one replaces a shared one with the same ID, and the other
     * way round, so give each player a place of their own.
     */
    SurfaceHandle put(ServerPlayer only, SurfaceId id, Vec3 origin, Collection<Part> parts, SurfaceOwner owner);

    Optional<SurfaceHandle> get(ServerLevel level, SurfaceId id);
}
