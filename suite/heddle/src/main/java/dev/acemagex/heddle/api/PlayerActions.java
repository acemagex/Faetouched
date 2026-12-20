package dev.acemagex.heddle.api;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import org.jetbrains.annotations.Nullable;

/**
 * Acting on the world as a player, so other mods see what they expect: the real tool stack, the game's own break with
 * its events, the tool's ordinary damage method. Implemented by Heddle only; reached through {@link HeddleApi#actions()}.
 * Server thread only: every method throws {@link IllegalStateException} from another thread.
 *
 * <p>Since 0.7.0 (api-sketch-0.7.md, section 3). Documentation: suite/heddle/docs/actions.md.
 */
public interface PlayerActions {

    /**
     * The one asking point, for a suite action: the game's own checks for the kind (the position loaded; for
     * {@link TouchKind#BREAK} the world border and spawn protection, {@code ServerLevel.mayInteract}, and for a player
     * {@code Player.blockActionRestricted}, adventure mode), then every {@link TouchGuard} in registration order with
     * {@link TouchOrigin#SUITE}; the first refusal wins.
     */
    Verdict mayTouch(TouchActor actor, ServerLevel level, BlockPos pos, TouchKind kind, ResourceLocation asker);

    /**
     * Breaks a block as the player, with the tool in the main hand. In order: air, an unbreakable block (hardness -1)
     * and one above the request's hardness limit are refused; one out of reach
     * ({@code ServerPlayer.canInteractWithBlock(pos, 1.0)}) unless {@link BreakRequest#anyDistance()}; one the tool is not
     * the right tool for ({@link ToolRules#correctFor}) unless {@link BreakRequest#anyTool()}; then
     * {@link #mayTouch} for {@link TouchKind#BREAK} with the request's cause; then the game's own
     * {@code ServerPlayerGameMode.destroyBlock}, so {@code BreakEvent}, {@code playerWillDestroy}, the tool's own
     * {@code mineBlock} wear, the drops with the real tool and {@code PlayerDestroyItemEvent} happen as for the player's
     * own break (a protection mod that cancels {@code BreakEvent} refuses it). The break's sound and particles, which the
     * game sends to every player but the breaker, are sent to the breaker too.
     */
    BreakResult breakBlock(ServerPlayer player, BlockPos pos, BreakRequest request);

    /**
     * Takes a cost from the stack in the hand through {@code ItemStack.hurtAndBreak}, so anything that changes durability
     * loss (Unbreaking, a mod's {@code damageItem}) applies, and nothing but its damage changes. Never breaks it: nothing
     * is taken, and {@link Charge.WouldBreak} comes back, unless {@code amount + wear} is below
     * {@code getMaxDamage() - getDamageValue()}. {@code wear} is what the game's own {@code mineBlock} will take for
     * breaking the block at {@code breakingNext} with this stack: by the default {@code Item.mineBlock}, the stack's
     * {@code Tool} component's {@code damagePerBlock}, and 0 for a block of destroy speed 0 or a stack with no
     * {@code Tool}; for an item whose class overrides {@code mineBlock}, {@code max(1, damagePerBlock)} (shears' own
     * figure). The game's break wears the main hand only, so the wear is counted only for {@code InteractionHand.MAIN_HAND}.
     * It is 0 when {@code breakingNext} is null: pass the block when the break is still to come (a cost taken
     * in a {@code BreakEvent} listener, or before {@link #breakBlock}), and null once it has happened. A mod item whose
     * {@code damageItem} raises the amount, or whose own {@code mineBlock} takes more than that, can still break.
     *
     * @param simulate answer only, take nothing
     * @throws IllegalArgumentException for a negative amount
     */
    Charge charge(ServerPlayer player, InteractionHand hand, int amount, @Nullable BlockPos breakingNext, boolean simulate);
}
