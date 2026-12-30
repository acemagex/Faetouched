package dev.acemagex.heddle.api;

import net.minecraft.resources.ResourceLocation;

/**
 * The askers of the touch questions Heddle asks from the game's own events ({@link TouchOrigin#GAME}, since 0.9.0), so a
 * {@link TouchGuard} can tell them apart: a player's break, an explosion, a block placed, a fluid making a block. A fluid
 * spreading is not asked (no event exists for it).
 *
 * <p>Since 0.9.0 (suite/heddle/docs/actions-and-guards.md).
 */
public final class GameCauses {
    /** A player's break ({@code BlockEvent.BreakEvent}), a machine's stand-in player's included. */
    public static final ResourceLocation BREAK = ResourceLocation.fromNamespaceAndPath("heddle", "game/break");
    /** A block an explosion would take ({@code ExplosionEvent.Detonate}). */
    public static final ResourceLocation EXPLOSION = ResourceLocation.fromNamespaceAndPath("heddle", "game/explosion");
    /** A block an entity places ({@code BlockEvent.EntityPlaceEvent}, {@code EntityMultiPlaceEvent}). */
    public static final ResourceLocation PLACE = ResourceLocation.fromNamespaceAndPath("heddle", "game/place");
    /** A fluid making a block ({@code BlockEvent.FluidPlaceBlockEvent}: lava and water making stone, cobblestone, obsidian). */
    public static final ResourceLocation FLUID = ResourceLocation.fromNamespaceAndPath("heddle", "game/fluid");

    private GameCauses() {
    }
}
