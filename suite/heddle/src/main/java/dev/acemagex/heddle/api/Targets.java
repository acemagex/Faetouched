package dev.acemagex.heddle.api;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Kinds of target (H1): what is registered, reading a target file, and two lookups every kind needs. Implemented by
 * Heddle only; reached through {@link HeddleApi#targets()}. Documentation: suite/heddle/docs/targets.md.
 *
 * <p>Since 0.9.0 (api-sketch-0.9.md, section 3).
 */
public interface Targets {
    /** The registered kinds. */
    Set<ResourceLocation> kinds();

    Optional<TargetKind> kind(ResourceLocation id);

    /**
     * Reads a target file's object: its {@code "kind"} (a bare name is Heddle's), then that kind's parse with every key
     * but {@code "kind"} and {@code callerKeys} (the calling mod's own keys, such as Stint's {@code format},
     * {@code numbers}, {@code sequence}). Any thread. An unknown kind, or a kind that throws, is an error, never a throw.
     */
    DataResult<TargetSpec> read(JsonObject json, Set<String> callerKeys, RuleReader reader);

    /** The entity with this UUID wherever it is loaded now, across the server's levels; never loads a chunk. Server thread. */
    Optional<Entity> entity(MinecraftServer server, UUID uuid);

    /**
     * Where an anchor is in the world now, against its target: a face point at once; a zone point from the zone's corner
     * (empty when the identity is not a zone); an entity point in the entity's own frame (its {@link AnchorFrame} when it
     * has one, else its yaw, a living entity's body yaw, then its pitch; empty when the entity is not loaded); since 0.11.0 a
     * free point at its position, read without its target, empty (and logged once) when the target names another
     * dimension than the point's. Server thread.
     */
    Optional<Vec3> position(MinecraftServer server, TargetIdentity target, Anchor anchor);

    /**
     * Where a grid of cells at an anchor and pose sits in the world now (since 0.13.0, api-sketch-0.13.md, section 7.3),
     * as a body of cells is placed on a client: the anchor's frame (as {@link #position} reads it), posed, one cell
     * {@code 1 / resolution} of a model unit. Empty when the anchor has no place now (an entity not loaded, a zone point on
     * a target that is not a zone, a free point in another dimension). Server thread.
     */
    Optional<CellWorld> cellWorld(MinecraftServer server, TargetIdentity target, Anchor at, PropPose pose, int resolution);
}
