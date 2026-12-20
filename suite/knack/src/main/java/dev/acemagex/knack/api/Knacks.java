package dev.acemagex.knack.api;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.fml.LogicalSide;

/**
 * The knacks and tool types loaded, and what a stack carries. Implemented by Knack only; reached through
 * {@link KnackApi#knacks()}. Two sets live in one game in single player, the server's and the client's (the one the
 * server last sent, which holds no cost amounts and no {@code on_activate}), so every call names the set it reads: by
 * a {@link LogicalSide}, or by a level or a player (its level's {@code isClientSide()}). Never by the calling thread.
 * Since 0.1.0.
 */
public interface Knacks {

    Optional<KnackDefinition<?>> knack(LogicalSide side, ResourceLocation id);

    /** Typed: the knack when it is run by this behaviour (matched by identity), so a behaviour never casts. */
    <S> Optional<KnackDefinition<S>> knack(LogicalSide side, ResourceLocation id, KnackBehaviour<S> behaviour);

    Collection<KnackDefinition<?>> all(LogicalSide side);

    Optional<ToolType> toolType(LogicalSide side, ResourceLocation id);

    /** The one tool type this stack belongs to: the first whose condition holds, by order, then by ID. */
    Optional<ToolType> toolTypeOf(ItemStack stack, Level level);

    /** Every knack in effect on the stack, in slot order (innate and derived picked now, conferred from the component).
     *  Cached by the stack's item and components and the definitions' generation. */
    List<KnackOnStack> on(ItemStack stack, Level level);

    Optional<KnackOnStack> active(ItemStack stack, Level level);

    List<StoredKnack> stored(ItemStack stack, Level level);

    boolean carries(ItemStack stack, Level level, ResourceLocation knack);

    /** The contexts of every knack the player's main-hand stack carries ({@link CarrierKind#HELD}), in slot order. */
    List<KnackContext<?>> held(Player player);

    /** Typed: those run by this behaviour. */
    <S> List<KnackContext<S>> held(Player player, KnackBehaviour<S> behaviour);

    /** The held stack's context for one knack, if it carries it. */
    Optional<KnackContext<?>> held(Player player, ResourceLocation knack);

    /** The component's value on a stack: conferred knacks only, as stored ({@link KnackSlots#EMPTY} when none). */
    KnackSlots slots(ItemStack stack);

    /** Plays one of a knack's named sounds to that player only; nothing when the file names none under that key. */
    void playSound(Player player, KnackDefinition<?> knack, String key);
}
