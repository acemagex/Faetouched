package dev.acemagex.heddle.api;

import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * A kind with its settings: what a target file becomes ({@link Targets#read}). Implemented by mods (the kind's author):
 * may only gain default methods. Every method is called on the server thread and must never load a chunk.
 *
 * <p>Since 0.9.0 (api-sketch-0.9.md, section 3).
 */
public interface TargetSpec {
    ResourceLocation kind();

    /** What a touch makes of this spec: a target, a refusal with a reason, or not this spec's at all. */
    TargetFound find(FindContext ctx);

    /** Whether the target is still there; {@link StillThere#UNKNOWN} while what it needs to look at is not loaded. */
    StillThere stillThere(TargetQuery query);

    /** Numbers the kind works out live (a blob's {@code size}, a zone's {@code area}). Default: none. */
    default Map<String, Double> numbers(final TargetQuery query) {
        return Map.of();
    }

    /** Points props and drawings may use, worked out now (a blob's exposed faces). Default: none. */
    default List<Anchor> anchors(final TargetQuery query) {
        return List.of();
    }

    /**
     * Takes the target: breaks it, gives items, or hands off new targets. Refuses (everything counted in
     * {@link Harvest#refused()}) when the player is not in the target's dimension. Default: nothing happens.
     */
    default Harvest harvest(final HarvestContext ctx) {
        return Harvest.NOTHING;
    }

    /**
     * The blocks a kind claim by this spec covers ({@link InputClaims#claimKinds}): every block a touch on which this spec
     * could find, ignoring its other conditions (a blob's size). Read when called, against the registries, so tags must be
     * bound (a server started, or after a reload). None by default. Since 0.11.0.
     */
    default java.util.Set<net.minecraft.world.level.block.Block> claimBlocks() {
        return java.util.Set.of();
    }

    /** The entity types a kind claim by this spec covers, as {@link #claimBlocks()}. None by default. Since 0.11.0. */
    default java.util.Set<net.minecraft.world.entity.EntityType<?>> claimEntities() {
        return java.util.Set.of();
    }
}
