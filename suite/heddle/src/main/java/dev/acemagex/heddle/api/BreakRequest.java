package dev.acemagex.heddle.api;

import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import java.util.Objects;
import java.util.OptionalDouble;
import net.minecraft.resources.ResourceLocation;

/**
 * What a break through {@link PlayerActions#breakBlock} asks for. Every check is on unless switched off. Immutable:
 * each method returns a new request.
 *
 * <pre>{@code BreakRequest.of(cause).maxHardness(5)            // a strike: the right tool, in reach, nothing harder than 5
 * BreakRequest.of(cause).anyDistance().collectDrops()  // a harvest: far blocks too, the drops to the caller}</pre>
 *
 * <p>Since 0.7.0 (suite/heddle/docs/actions-and-guards.md).
 */
public final class BreakRequest {

    private final ResourceLocation cause;
    private final boolean correctToolOnly;
    private final boolean reachChecked;
    private final OptionalDouble hardnessLimit;
    private final boolean dropsCollected;
    private final boolean toolUsed;
    @Nullable
    private final Predicate<BlockState> unbreakable;

    private BreakRequest(final ResourceLocation cause, final boolean correctToolOnly, final boolean reachChecked, final OptionalDouble hardnessLimit,
            final boolean dropsCollected, final boolean toolUsed, @Nullable final Predicate<BlockState> unbreakable) {
        this.cause = cause;
        this.correctToolOnly = correctToolOnly;
        this.reachChecked = reachChecked;
        this.hardnessLimit = hardnessLimit;
        this.dropsCollected = dropsCollected;
        this.toolUsed = toolUsed;
        this.unbreakable = unbreakable;
    }

    /** A request with every check on, for this cause (who breaks; also the touch question's asker). */
    public static BreakRequest of(final ResourceLocation cause) {
        return new BreakRequest(Objects.requireNonNull(cause, "cause"), true, true, OptionalDouble.empty(), false, true, null);
    }

    /** Do not refuse a block the tool in the main hand is not the right tool for. */
    public BreakRequest anyTool() {
        return new BreakRequest(cause, false, reachChecked, hardnessLimit, dropsCollected, toolUsed, unbreakable);
    }

    /** Do not refuse a block out of the player's reach. */
    public BreakRequest anyDistance() {
        return new BreakRequest(cause, correctToolOnly, false, hardnessLimit, dropsCollected, toolUsed, unbreakable);
    }

    /** Refuse a block whose hardness is above this (stone is 1.5, deepslate 3, obsidian 50). */
    public BreakRequest maxHardness(final float hardness) {
        if (!Float.isFinite(hardness) || hardness < 0) throw new IllegalArgumentException("a hardness limit is 0 or more, not " + hardness);
        return new BreakRequest(cause, correctToolOnly, reachChecked, OptionalDouble.of(hardness), dropsCollected, toolUsed, unbreakable);
    }

    /**
     * Hand the block's loot drops and experience (what passes through NeoForge's {@code BlockDropsEvent}) to the caller in
     * the result, instead of dropping them in the world. A container's contents, and items a block spawns itself, still
     * fall as they always do.
     */
    public BreakRequest collectDrops() {
        return new BreakRequest(cause, correctToolOnly, reachChecked, hardnessLimit, true, toolUsed, unbreakable);
    }

    /**
     * Break with the main hand empty for the call (since 0.9.0): the loot rolls with no tool, so no enchantment applies and
     * a block that sets {@code requiresCorrectToolForDrops} drops nothing; the tool takes no wear; and the right-tool check
     * ({@link #anyTool()}) is skipped. The stack is put back after the break, whatever happens: into its slot if that is
     * still empty, else into the inventory or around the player's feet, so nothing is overwritten; at the player's feet if the
     * player died inside the call and keepInventory is off. A no-tool break always fails in adventure mode (the game
     * refuses an empty hand there).
     */
    public BreakRequest noTool() {
        return new BreakRequest(cause, false, reachChecked, hardnessLimit, dropsCollected, false, unbreakable);
    }

    /**
     * Do not refuse a block of destroy speed -1 that this test accepts (since 0.9.0): only the blocks the asking mod
     * protects (a stint's vein blocks). Every other check stays and the game's {@code BreakEvent} still fires; a hardness
     * limit is not applied to such a block.
     */
    public BreakRequest allowUnbreakable(final Predicate<BlockState> protectedByAsker) {
        return new BreakRequest(cause, correctToolOnly, reachChecked, hardnessLimit, dropsCollected, toolUsed, Objects.requireNonNull(protectedByAsker, "protectedByAsker"));
    }

    public ResourceLocation cause() {
        return cause;
    }

    /** Whether a block the tool is not the right tool for is refused (default true). */
    public boolean correctToolOnly() {
        return correctToolOnly;
    }

    /** Whether a block out of reach is refused (default true). */
    public boolean reachChecked() {
        return reachChecked;
    }

    /** The hardness above which a block is refused (default none). */
    public OptionalDouble hardnessLimit() {
        return hardnessLimit;
    }

    /** Whether the drops go to the caller (default false). */
    public boolean dropsCollected() {
        return dropsCollected;
    }

    /** Whether the tool in the main hand is used (default true; false after {@link #noTool()}). Since 0.9.0. */
    public boolean toolUsed() {
        return toolUsed;
    }

    /** The test for blocks of destroy speed -1 that may be broken, when {@link #allowUnbreakable} was given. Since 0.9.0. */
    public Optional<Predicate<BlockState>> unbreakableAllowed() {
        return Optional.ofNullable(unbreakable);
    }

    @Override
    public String toString() {
        return "BreakRequest[" + cause + (correctToolOnly ? "" : ", any tool") + (reachChecked ? "" : ", any distance")
                + (hardnessLimit.isPresent() ? ", hardness up to " + hardnessLimit.getAsDouble() : "") + (dropsCollected ? ", drops collected" : "")
                + (toolUsed ? "" : ", no tool") + (unbreakable == null ? "" : ", unbreakable allowed") + "]";
    }
}
