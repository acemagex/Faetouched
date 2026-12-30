package dev.acemagex.heddle.api;

import java.util.Optional;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbility;

/**
 * A tool's rules, asked of the stack and never read from an item tag, so a tool assembled from parts can answer by its
 * parts. Every answer reads only the stack and the block, so it is the same on a client as on the server. Implemented
 * by Heddle only; reached through {@link HeddleApi#tools()}. Either side, any thread.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/actions-and-guards.md). In data, the condition {@code heddle:tool_can} asks {@link #can}.
 */
public interface ToolRules {

    /**
     * Whether the stack can perform the ability: NeoForge's {@code ItemStack.canPerformAction}, which a pickaxe answers
     * true for {@code ItemAbilities.PICKAXE_DIG}. False for an empty stack.
     */
    boolean can(ItemStack stack, ItemAbility ability);

    /**
     * Whether the stack is the right tool for the block: {@code ItemStack.isCorrectToolForDrops}, which for a tool asks
     * its {@code Tool} component. False for dirt under a pickaxe, unlike the player's harvest test
     * ({@code Player.hasCorrectToolForDrops}), which is true for every block that needs no tool. False for an empty stack.
     */
    boolean correctFor(ItemStack stack, BlockState state);

    /**
     * The ability by its name ("pickaxe_dig"), if a mod has made it. NeoForge makes an ability when it is first named,
     * so a name no loaded mod uses answers empty here rather than making one nobody performs.
     */
    Optional<ItemAbility> ability(String name);
}
