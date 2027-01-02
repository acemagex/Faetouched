package dev.acemagex.qualia.api;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * The entry point to Qualia for mods that name it. A suite mod that must not name Qualia reads, tests, sets and blends
 * qualia through Heddle instead (Qualia's rule types and merger).
 *
 * <p><b>Reads take a {@link RuleContext}</b> and the kind of carrier to read from it, so a value that changes over time
 * can arrive later behind the same call. <b>Writes act on the stack in place</b>, as {@code ItemStack.set} does, and
 * land the stack's whole set of values: a value equal to its quale's default is never stored, and a stack whose values
 * are all defaults carries no Qualia data. A refused write changes nothing.
 *
 * <p><b>Which side answers:</b> a read asks {@code ctx.level().isClientSide()}; {@link #quale}, {@link #qualia} and
 * the writes ask the calling thread: on a dedicated server always the server's set; on a client, the server's set for a
 * thread of the integrated server's thread group and the synced set for any other thread (NeoForge's
 * {@code EffectiveSide}). The server answers from the quale files it loaded;
 * a client from what the server last sent, and from nothing after leaving a world.
 */
public final class QualiaApi {

    private static volatile Services services;

    private QualiaApi() {
    }

    /** A declared quale, or empty. */
    public static Optional<Quale> quale(final ResourceLocation id) {
        return services().quale(Objects.requireNonNull(id, "id"));
    }

    /** Every declared quale, in ID order. */
    public static Collection<Quale> qualia() {
        return services().qualia();
    }

    /** The qualities of gas in the world, cell by cell, for a gas engine. Since 0.11.0. */
    public static GasGrades gas() {
        return services().gas();
    }

    /** A registered shape type, or empty. */
    public static Optional<ShapeType> shapeType(final ResourceLocation id) {
        return services().shapeType(Objects.requireNonNull(id, "id"));
    }

    /**
     * A quale's value on the context's carrier of this kind (for {@link Carrier#ENTITY}, the context's entity): its
     * default when the carrier stores none, when the context has none of that kind, and when the quale does not list the
     * kind. A gas is in a context as its fluid stack ({@link GasGrades#forRules}). Empty only when the quale is not declared.
     */
    public static Optional<QualeValue> value(final RuleContext ctx, final Carrier carrier, final ResourceLocation quale) {
        return services().value(Objects.requireNonNull(ctx, "ctx"), Objects.requireNonNull(carrier, "carrier"), Objects.requireNonNull(quale, "quale"));
    }

    /** The values the context's carrier of this kind stores, of declared qualia, in ID order. */
    public static List<QualeValue> values(final RuleContext ctx, final Carrier carrier) {
        return services().values(Objects.requireNonNull(ctx, "ctx"), Objects.requireNonNull(carrier, "carrier"));
    }

    /**
     * The stored entries on the context's carrier of this kind that no other read gives: those whose quale is not
     * declared (its file removed or refused), and those of a declared quale that does not list this kind (its file
     * changed); raw stored numbers in ID order. Qualia keeps them untouched, and no quale is hidden, so a display shows
     * them as unknown values. With {@link #values}, every entry on a carrier is reached.
     */
    public static Map<ResourceLocation, Integer> unread(final RuleContext ctx, final Carrier carrier) {
        return services().unread(Objects.requireNonNull(ctx, "ctx"), Objects.requireNonNull(carrier, "carrier"));
    }

    /** Sets a stored value. Refused: an undeclared quale, one that does not sit on items, a value outside the shape. */
    public static DataResult<Unit> set(final ItemStack stack, final ResourceLocation quale, final int value) {
        return services().set(Objects.requireNonNull(stack, "stack"), Carrier.ITEM, quale, value);
    }

    /** {@link #set(ItemStack, ResourceLocation, int)} for a fluid stack. */
    public static DataResult<Unit> set(final FluidStack stack, final ResourceLocation quale, final int value) {
        return services().set(Objects.requireNonNull(stack, "stack"), Carrier.FLUID, quale, value);
    }

    /** Sets a value written as data writes it ("fair", 70, 2.5). */
    public static DataResult<Unit> setWritten(final ItemStack stack, final ResourceLocation quale, final JsonElement written) {
        return services().setWritten(Objects.requireNonNull(stack, "stack"), Carrier.ITEM, quale, written);
    }

    public static DataResult<Unit> setWritten(final FluidStack stack, final ResourceLocation quale, final JsonElement written) {
        return services().setWritten(Objects.requireNonNull(stack, "stack"), Carrier.FLUID, quale, written);
    }

    /**
     * Writes a value as data writes it, in one of the shape's write modes ({@code replace}, and for labels {@code add}
     * and {@code remove}); the result is landed. Refused for a mode the shape does not offer or a value that mode cannot
     * take.
     */
    public static DataResult<Unit> write(final ItemStack stack, final ResourceLocation quale, final String mode, final JsonElement written) {
        return services().write(Objects.requireNonNull(stack, "stack"), Carrier.ITEM, quale, mode, written);
    }

    public static DataResult<Unit> write(final FluidStack stack, final ResourceLocation quale, final String mode, final JsonElement written) {
        return services().write(Objects.requireNonNull(stack, "stack"), Carrier.FLUID, quale, mode, written);
    }

    /** Sets a value from a score from 0 to 1, through the shape; refused when the shape has no way back from a score. */
    public static DataResult<Unit> setFromScore(final ItemStack stack, final ResourceLocation quale, final double score) {
        return services().setFromScore(Objects.requireNonNull(stack, "stack"), Carrier.ITEM, quale, score);
    }

    public static DataResult<Unit> setFromScore(final FluidStack stack, final ResourceLocation quale, final double score) {
        return services().setFromScore(Objects.requireNonNull(stack, "stack"), Carrier.FLUID, quale, score);
    }

    /** Takes a quale's value off the stack, back to its default. */
    public static void clear(final ItemStack stack, final ResourceLocation quale) {
        services().clear(Objects.requireNonNull(stack, "stack"), quale);
    }

    public static void clear(final FluidStack stack, final ResourceLocation quale) {
        services().clear(Objects.requireNonNull(stack, "stack"), quale);
    }

    // ---- entities (0.4.0): the same writes on an entity's attachment, on the logical server; refused on a client

    /** {@link #set(ItemStack, ResourceLocation, int)} on an entity. Since 0.4.0. */
    public static DataResult<Unit> set(final Entity entity, final ResourceLocation quale, final int value) {
        return services().set(Objects.requireNonNull(entity, "entity"), Carrier.ENTITY, quale, value);
    }

    /** Since 0.4.0. */
    public static DataResult<Unit> setWritten(final Entity entity, final ResourceLocation quale, final JsonElement written) {
        return services().setWritten(Objects.requireNonNull(entity, "entity"), Carrier.ENTITY, quale, written);
    }

    /** Since 0.4.0. */
    public static DataResult<Unit> write(final Entity entity, final ResourceLocation quale, final String mode, final JsonElement written) {
        return services().write(Objects.requireNonNull(entity, "entity"), Carrier.ENTITY, quale, mode, written);
    }

    /** Since 0.4.0. */
    public static DataResult<Unit> setFromScore(final Entity entity, final ResourceLocation quale, final double score) {
        return services().setFromScore(Objects.requireNonNull(entity, "entity"), Carrier.ENTITY, quale, score);
    }

    /** Since 0.4.0. */
    public static void clear(final Entity entity, final ResourceLocation quale) {
        services().clear(Objects.requireNonNull(entity, "entity"), quale);
    }

    // ---- setting from any number (0.4.0)

    /**
     * Sets a value from any finite number, through the shape's way back from a number: rounded down and landed in the
     * shape's bounds (12.7 on a number from 0 to 10 with one decimal stores 10.0). Refused when the shape has no way back
     * from a number (labels). Since 0.4.0.
     */
    public static DataResult<Unit> setFromNumber(final ItemStack stack, final ResourceLocation quale, final double number) {
        return services().setFromNumber(Objects.requireNonNull(stack, "stack"), Carrier.ITEM, quale, number);
    }

    /** Since 0.4.0. */
    public static DataResult<Unit> setFromNumber(final FluidStack stack, final ResourceLocation quale, final double number) {
        return services().setFromNumber(Objects.requireNonNull(stack, "stack"), Carrier.FLUID, quale, number);
    }

    /** Since 0.4.0. */
    public static DataResult<Unit> setFromNumber(final Entity entity, final ResourceLocation quale, final double number) {
        return services().setFromNumber(Objects.requireNonNull(entity, "entity"), Carrier.ENTITY, quale, number);
    }

    // ---- breeding and spawn rules, by hand (0.4.0; built RuleContext since 0.9.0)

    /**
     * Runs every breeding rule whose {@code entities} match the child, as a birth would: subjects {@code parent_a},
     * {@code parent_b}, {@code offspring} and, when given, {@code player}. Server side.
     *
     * <p>Since 0.9.0, {@code base} is a built {@link RuleContext} copied internally with {@link RuleContext#toBuilder()},
     * so the caller's context is never changed; its random source is shared (as {@code toBuilder()} shares it), so pass
     * a fresh context per call for repeatability. Refuses a {@code base} whose {@link RuleContext#level()} is not
     * {@code level} with an {@link IllegalArgumentException}, before any rule is looked up, so even when no rule matches.
     *
     * @param player the player who caused it, or null
     * @param base a context whose random source (a seed) and extra subjects are kept on a copy; null for the level's own
     * @return how many entries and outcomes ran
     * @throws IllegalArgumentException if {@code base} is non-null and its level is not {@code level}
     * @since 0.9.0
     */
    public static int breed(final ServerLevel level, final Entity parentA, final Entity parentB, final Entity child, @Nullable final Player player,
            @Nullable final RuleContext base) {
        return services().breed(Objects.requireNonNull(level, "level"), Objects.requireNonNull(parentA, "parentA"), Objects.requireNonNull(parentB, "parentB"),
                Objects.requireNonNull(child, "child"), player, base);
    }

    /**
     * Runs every spawn rule whose {@code entities} match the entity and whose {@code spawn_types} hold the type, as a
     * spawn would: subjects {@code entity} and, when given, {@code player}. Server side.
     *
     * <p>Since 0.9.0, {@code base} is a built {@link RuleContext} copied internally with {@link RuleContext#toBuilder()},
     * so the caller's context is never changed; its random source is shared (as {@code toBuilder()} shares it), so pass
     * a fresh context per call for repeatability. Refuses a {@code base} whose {@link RuleContext#level()} is not
     * {@code level} with an {@link IllegalArgumentException}, before any rule is looked up, so even when no rule matches.
     *
     * @param spawnType a spawn type as data writes it ({@code "command"}, {@code "natural"}...)
     * @param player the player to scale by, or null (no nearest player is searched for)
     * @param base a context whose random source and extra subjects are kept on a copy; null for the level's own
     * @return how many outcomes ran
     * @throws IllegalArgumentException if {@code base} is non-null and its level is not {@code level}
     * @since 0.9.0
     */
    public static int spawned(final ServerLevel level, final Entity entity, final String spawnType, @Nullable final Player player,
            @Nullable final RuleContext base) {
        return services().spawned(Objects.requireNonNull(level, "level"), Objects.requireNonNull(entity, "entity"), Objects.requireNonNull(spawnType, "spawnType"),
                player, base);
    }

    /**
     * Runs the carry rule whose target is {@code target} on the outputs, in place: each entry reads the inputs its
     * {@code from} names through the context (one portion per input stack, its amount the count or millibuckets),
     * combines them in one call, applies its {@code through}, and writes the value on the outputs its {@code to} names.
     * An output no entry names is left as it is. The made notice's listener runs the same function with the notice's
     * process as the target. Server side.
     *
     * @return how many output stacks received a value: 0 when no rule sits on the target or nothing matched
     */
    public static int carry(final ResourceLocation target, final List<ItemStack> inputItems, final List<FluidStack> inputFluids,
            final Outputs outputs, final RuleContext ctx) {
        return services().carry(Objects.requireNonNull(target, "target"), Objects.requireNonNull(inputItems, "inputItems"),
                Objects.requireNonNull(inputFluids, "inputFluids"), Objects.requireNonNull(outputs, "outputs"), Objects.requireNonNull(ctx, "ctx"));
    }

    /** Whether a carry rule for this target is loaded on the server. */
    public static boolean hasCarry(final ResourceLocation target) {
        return services().hasCarry(Objects.requireNonNull(target, "target"));
    }

    /**
     * The formatter: the context's carrier's values as lines, one per value, declared ones in quale ID order, then the
     * values {@link #values} leaves out (see {@link #unread}) as unknown ones. A value at the default is never stored,
     * so it has no line, and a carrier at every default gives none. Each line is an unstyled root with coloured
     * children: the quale's name in its colour (grey when its file gives none; that colour is for the name only), then
     * its value, red, yellow or green in a band, with a triangle beside a
     * good (up) or a bad (down) value. The item tooltip and Qualia's Jade lines draw exactly these.
     */
    public static List<Component> lines(final RuleContext ctx, final Carrier carrier) {
        return services().lines(Objects.requireNonNull(ctx, "ctx"), Objects.requireNonNull(carrier, "carrier"));
    }

    /** One declared value's line, as {@link #lines} draws it; a value at the default gets its line too, since it was asked for. */
    public static Component line(final QualeValue value) {
        return services().line(Objects.requireNonNull(value, "value"));
    }

    // ---- placed blocks (0.14.0)

    /**
     * For a mod that is about to take a placed block away and set it down elsewhere, as a contraption does: takes up what
     * Qualia keeps for the block that stands there, and forgets it there, so it exists once. Call it before the block goes.
     *
     * @return what to hand to {@link #layPlaced}; it may be saved, and what it says is Qualia's own affair. Null if nothing
     *         is kept for the block, or its chunk is not loaded
     * @since 0.14.0
     */
    @Nullable
    public static CompoundTag liftPlaced(final ServerLevel level, final BlockPos pos) {
        return services().liftPlaced(Objects.requireNonNull(level, "level"), Objects.requireNonNull(pos, "pos"));
    }

    /**
     * Keeps what was {@linkplain #liftPlaced taken up} for the block that stands there now; lost if that is another block,
     * or if it can't be read. Call it after the block is set, once for each time something was taken up.
     *
     * @param lifted null for a block that had nothing: what an earlier block may have left at this place is then let go of
     * @since 0.14.0
     */
    public static void layPlaced(final ServerLevel level, final BlockPos pos, @Nullable final CompoundTag lifted) {
        services().layPlaced(Objects.requireNonNull(level, "level"), Objects.requireNonNull(pos, "pos"), lifted);
    }

    // ---- a block that is an item for a while (0.15.0)

    /**
     * For a mod that takes a placed block apart and keeps it as its item: puts what Qualia keeps for the block that stands there onto that
     * item, and forgets it there, so it exists once. Call it before the block goes. Nothing happens if nothing is kept, or the chunk is
     * not loaded.
     *
     * @param onto one plain item of that block; for a block that was several, such as a double slab, it gets what the first of them had
     * @since 0.15.0
     */
    public static void liftPlacedOnto(final ServerLevel level, final BlockPos pos, final ItemStack onto) {
        services().liftPlacedOnto(Objects.requireNonNull(level, "level"), Objects.requireNonNull(pos, "pos"), Objects.requireNonNull(onto, "onto"));
    }

    /**
     * Keeps this item's values for the block that stands there now, as if it had been placed there by hand. What was kept there before is
     * let go of, for a plain item too, and for one that doesn't place that block. Call it after the block is set, and use the item up: its
     * values stay on it.
     *
     * @since 0.15.0
     */
    public static void layPlacedFrom(final ServerLevel level, final BlockPos pos, final ItemStack from) {
        services().layPlacedFrom(Objects.requireNonNull(level, "level"), Objects.requireNonNull(pos, "pos"), Objects.requireNonNull(from, "from"));
    }

    /**
     * Gives a block's drops what they would get if it were broken in the world: its own item what it was placed from, and the rest nothing,
     * or the same too with the block tag {@code qualia:grades_all_drops}. A drop that has values already keeps them.
     *
     * @param broken the block that is gone
     * @param was    the item it was
     * @param drops  plain items; one of several that gets what the others don't is split off and added, so the list must be one that grows
     * @since 0.15.0
     */
    public static void gradeDrops(final BlockState broken, final ItemStack was, final List<ItemStack> drops) {
        services().gradeDrops(Objects.requireNonNull(broken, "broken"), Objects.requireNonNull(was, "was"), Objects.requireNonNull(drops, "drops"));
    }

    // ---- effects (0.5.0)

    /**
     * Brings the entity's modifiers, mob effects and particle entries from effect files up to date now, as a write
     * would. For a script that changed something a formula reads that is not a quale (a score, the time). Server side;
     * 0 on a client or for an entity that is not living.
     *
     * @return how many modifiers and effects it added, removed or changed
     * @since 0.5.0
     */
    public static int refreshEffects(final Entity entity) {
        return services().refreshEffects(Objects.requireNonNull(entity, "entity"));
    }

    /**
     * Whether any effect file loaded on the server drives this quale.
     *
     * @since 0.5.0
     */
    public static boolean hasEffects(final ResourceLocation quale) {
        return services().hasEffects(Objects.requireNonNull(quale, "quale"));
    }

    /**
     * A recipe ingredient that takes the items named and requires a grade of each ({@code qualia:quale}), for another
     * mod's data generation or code: {@code items} are IDs and {@code #tags}, {@code require} the requirements as a recipe
     * writes them ({@code {"quale": "mypack:purity", "at_least": 90}}). Throws {@link IllegalArgumentException} naming
     * what is wrong; a quale is checked late, when the ingredient is first tested.
     *
     * @since 0.8.0
     */
    public static Ingredient ingredient(final List<String> items, final List<JsonObject> require) {
        return services().ingredient(List.copyOf(items), List.copyOf(require));
    }

    /**
     * The same for fluids ({@code qualia:fluid_quale}), to be wrapped in NeoForge's sized form by the recipe.
     *
     * @since 0.8.0
     */
    public static FluidIngredient fluidIngredient(final List<String> fluids, final List<JsonObject> require) {
        return services().fluidIngredient(List.copyOf(fluids), List.copyOf(require));
    }

    /**
     * Called once by Qualia itself, from its constructor. Refuses any caller outside Qualia's module and
     * {@code dev.acemagex.qualia}, and refuses a second call. <b>Qualia's own wiring</b> (B-114): no other mod calls
     * it.
     */
    @ApiStatus.Internal
    public static synchronized void install(final Services impl) {
        final Class<?> caller = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).getCallerClass();
        if (caller.getModule() != QualiaApi.class.getModule() || !caller.getPackageName().equals("dev.acemagex.qualia")) {
            throw new IllegalStateException("QualiaApi.install is Qualia's own");
        }
        if (services != null) throw new IllegalStateException("Qualia's services are already installed");
        services = Objects.requireNonNull(impl, "services");
    }

    private static Services services() {
        final Services s = services;
        if (s == null) throw new IllegalStateException("Qualia is not loaded yet (QualiaApi was used before Qualia's constructor ran)");
        return s;
    }

    /**
     * What Qualia installs; the stack is an {@link ItemStack} or a {@link FluidStack}. <b>Implemented by Qualia only</b>
     * (B-114): a mod calls {@link QualiaApi}'s static methods and never implements this; it gains methods in releases.
     */
    @ApiStatus.Internal
    public interface Services {
        Optional<Quale> quale(ResourceLocation id);

        Collection<Quale> qualia();

        /** Since 0.11.0. */
        GasGrades gas();

        Optional<ShapeType> shapeType(ResourceLocation id);

        Optional<QualeValue> value(RuleContext ctx, Carrier carrier, ResourceLocation quale);

        List<QualeValue> values(RuleContext ctx, Carrier carrier);

        Map<ResourceLocation, Integer> unread(RuleContext ctx, Carrier carrier);

        DataResult<Unit> set(Object stack, Carrier carrier, ResourceLocation quale, int value);

        DataResult<Unit> setWritten(Object stack, Carrier carrier, ResourceLocation quale, JsonElement written);

        DataResult<Unit> write(Object stack, Carrier carrier, ResourceLocation quale, String mode, JsonElement written);

        DataResult<Unit> setFromScore(Object stack, Carrier carrier, ResourceLocation quale, double score);

        void clear(Object stack, ResourceLocation quale);

        /** Since 0.4.0. */
        DataResult<Unit> setFromNumber(Object stack, Carrier carrier, ResourceLocation quale, double number);

        /** Since 0.9.0. */
        int breed(ServerLevel level, Entity parentA, Entity parentB, Entity child, @Nullable Player player, @Nullable RuleContext base);

        /** Since 0.9.0. */
        int spawned(ServerLevel level, Entity entity, String spawnType, @Nullable Player player, @Nullable RuleContext base);

        int carry(ResourceLocation target, List<ItemStack> inputItems, List<FluidStack> inputFluids, Outputs outputs, RuleContext ctx);

        boolean hasCarry(ResourceLocation target);

        List<Component> lines(RuleContext ctx, Carrier carrier);

        Component line(QualeValue value);

        /** Since 0.5.0. */
        int refreshEffects(Entity entity);

        /** Since 0.5.0. */
        boolean hasEffects(ResourceLocation quale);

        /** Since 0.14.0. */
        @Nullable
        CompoundTag liftPlaced(ServerLevel level, BlockPos pos);

        /** Since 0.14.0. */
        void layPlaced(ServerLevel level, BlockPos pos, @Nullable CompoundTag lifted);

        /** Since 0.15.0. */
        void liftPlacedOnto(ServerLevel level, BlockPos pos, ItemStack onto);

        /** Since 0.15.0. */
        void layPlacedFrom(ServerLevel level, BlockPos pos, ItemStack from);

        /** Since 0.15.0. */
        void gradeDrops(BlockState broken, ItemStack was, List<ItemStack> drops);

        /** Since 0.8.0. */
        Ingredient ingredient(List<String> items, List<JsonObject> require);

        /** Since 0.8.0. */
        FluidIngredient fluidIngredient(List<String> fluids, List<JsonObject> require);
    }
}
