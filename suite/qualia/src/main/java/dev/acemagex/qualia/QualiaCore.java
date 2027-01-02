package dev.acemagex.qualia;

import com.google.gson.JsonElement;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.GasGrades;
import dev.acemagex.qualia.carry.CarryRules;
import dev.acemagex.qualia.carry.Carrying;
import dev.acemagex.qualia.display.Lines;
import dev.acemagex.qualia.gas.Grades;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.api.QualeValue;
import dev.acemagex.qualia.api.QualiaApi;
import dev.acemagex.qualia.api.ShapeType;
import dev.acemagex.qualia.quale.Definitions;
import dev.acemagex.qualia.quale.QualeSet;
import dev.acemagex.qualia.shape.Shapes;
import dev.acemagex.qualia.value.QualiaValues;
import dev.acemagex.qualia.value.StackValues;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import dev.acemagex.qualia.life.Life;
import dev.acemagex.qualia.value.EntityValues;
import net.neoforged.neoforge.common.MutableDataComponentHolder;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Qualia's services: the shapes, both sides' definitions and the stack writer, and every read and write the api, the
 * rule types, the commands and the script binding go through.
 */
public final class QualiaCore implements QualiaApi.Services {

    private final Shapes shapes;
    private final Definitions definitions;
    private final StackValues stacks;
    private final BooleanSupplier threadIsClient;

    /**
     * @param threadIsClient whether the calling thread is the client's (NeoForge's {@code EffectiveSide}): which side
     *        {@link #quale} and {@link #qualia} answer from
     */
    public QualiaCore(final Shapes shapes, final Definitions definitions, final StackValues stacks, final BooleanSupplier threadIsClient) {
        this(shapes, definitions, stacks, null, threadIsClient);
    }

    /** @param entities the writer of the entity attachment (since 0.4.0); null where no game runs (the plain tests) */
    public QualiaCore(final Shapes shapes, final Definitions definitions, final StackValues stacks, final EntityValues entities, final BooleanSupplier threadIsClient) {
        this.shapes = shapes;
        this.definitions = definitions;
        this.stacks = stacks;
        this.entities = entities;
        this.threadIsClient = threadIsClient;
        this.carrying = new Carrying(this, new CarryRules());
        this.life = new Life(this);
        this.gas = new Grades(definitions, stacks);
    }

    private final Grades gas;

    @Override
    public GasGrades gas() {
        return gas;
    }

    private final EntityValues entities;
    private final Life life;

    /** The entity attachment's writer. */
    public EntityValues entities() {
        if (entities == null) throw new IllegalStateException("Qualia: no entity values in this context");
        return entities;
    }

    /** Breeding and spawn rules, the death copy and the conversion copy. */
    public Life life() {
        return life;
    }

    private final Carrying carrying;

    /** The carry rules and the function that runs them. */
    public Carrying carrying() {
        return carrying;
    }

    /** Whether the calling thread is the client's (NeoForge's {@code EffectiveSide}, on a physical client). */
    public boolean threadIsClient() {
        return threadIsClient.getAsBoolean();
    }

    public Shapes shapes() {
        return shapes;
    }

    public Definitions definitions() {
        return definitions;
    }

    public StackValues stacks() {
        return stacks;
    }

    /** The definitions of the context's side. */
    public QualeSet set(final RuleContext ctx) {
        return definitions.side(ctx.level().isClientSide());
    }

    /** The context's carrier of a kind (a stack, or for {@link Carrier#ENTITY} the context's entity), or empty. A gas is in a context as its fluid stack. */
    public static Optional<?> stackOf(final RuleContext ctx, final Carrier carrier) {
        return switch (carrier) {
            case ITEM -> ctx.item().filter(s -> !s.isEmpty());
            case FLUID, GAS -> ctx.fluid().filter(s -> !s.isEmpty());
            case ENTITY -> ctx.entity();
        };
    }

    /** The stored values of a carrier (an item stack, a fluid stack or an entity), or null when it carries none. */
    public QualiaValues valuesOf(final Object carrier) {
        if (carrier instanceof Entity e) return entities == null ? null : entities.get(e);
        if (carrier instanceof ItemStack || carrier instanceof FluidStack) return stacks.get((MutableDataComponentHolder) carrier);
        return null;
    }

    /** A quale's stored value on a carrier, or its default; the default for a kind the quale does not list. */
    public int read(final Object stack, final Quale quale) {
        final Optional<Carrier> c = StackValues.carrierOf(stack);
        return c.isEmpty() ? quale.defaultValue() : read(stack, c.get(), quale);
    }

    /** {@link #read(Object, Quale)} for a carrier asked as this kind: a fluid stack is asked as a fluid or as a gas. */
    public int read(final Object stack, final Carrier as, final Quale quale) {
        return quale.carries(as) ? dev.acemagex.qualia.value.Values.read(valuesOf(stack), quale) : quale.defaultValue();
    }

    public boolean isStored(final Object stack, final Quale quale) {
        final Optional<Carrier> c = StackValues.carrierOf(stack);
        if (c.isEmpty() || !quale.carries(c.get())) return false;
        return dev.acemagex.qualia.value.Values.isStored(valuesOf(stack), quale);
    }

    /**
     * Writes a stored value on a carrier in place, landed by Qualia's one writer for its kind (the stack component, or
     * the entity attachment, server side only). Refused for a kind the quale does not list or a value outside the shape.
     */
    public DataResult<Unit> put(final Object carrier, final Quale quale, final int value, final QualeSet set) {
        if (carrier instanceof Entity e) return entities().set(e, quale, value, set.lookup());
        return stacks.set(carrier, quale, value, set.lookup());
    }

    @Override
    public Optional<Quale> quale(final ResourceLocation id) {
        return definitions.side(threadIsClient.getAsBoolean()).get(id);
    }

    @Override
    public Collection<Quale> qualia() {
        return definitions.side(threadIsClient.getAsBoolean()).all();
    }

    @Override
    public Optional<ShapeType> shapeType(final ResourceLocation id) {
        return shapes.get(id);
    }

    @Override
    public Optional<QualeValue> value(final RuleContext ctx, final Carrier carrier, final ResourceLocation id) {
        final Optional<Quale> q = set(ctx).get(id);
        if (q.isEmpty()) return Optional.empty();
        final Optional<?> stack = stackOf(ctx, carrier);
        if (stack.isEmpty()) return Optional.of(new QualeValue(q.get(), q.get().defaultValue(), false));
        final boolean stored = q.get().carries(carrier) && dev.acemagex.qualia.value.Values.isStored(valuesOf(stack.get()), q.get());
        return Optional.of(new QualeValue(q.get(), read(stack.get(), carrier, q.get()), stored));
    }

    @Override
    public List<QualeValue> values(final RuleContext ctx, final Carrier carrier) {
        final QualiaValues v = stackOf(ctx, carrier).map(this::valuesOf).orElse(null);
        return v == null ? new ArrayList<>() : declared(v, q -> q.carries(carrier), set(ctx));
    }

    /** What is stored of the qualia that belong here, in ID order. */
    private static List<QualeValue> declared(final QualiaValues v, final Predicate<Quale> here, final QualeSet set) {
        final List<QualeValue> out = new ArrayList<>();
        for (final ResourceLocation id : v.map().keySet()) {
            set.get(id).filter(q -> here.test(q) && dev.acemagex.qualia.value.Values.isStored(v, q))
                    .ifPresent(q -> out.add(new QualeValue(q, dev.acemagex.qualia.value.Values.read(v, q), true)));
        }
        return out;
    }

    @Override
    public Map<ResourceLocation, Integer> unread(final RuleContext ctx, final Carrier carrier) {
        final QualiaValues v = stackOf(ctx, carrier).map(this::valuesOf).orElse(null);
        return v == null ? new TreeMap<>(QualeSet.ORDER) : unknown(v, q -> q.carries(carrier), set(ctx));
    }

    /** What is stored that no declared quale belonging here reads, in ID order. */
    private static Map<ResourceLocation, Integer> unknown(final QualiaValues v, final Predicate<Quale> here, final QualeSet set) {
        final Map<ResourceLocation, Integer> out = new TreeMap<>(QualeSet.ORDER);
        v.map().forEach((id, n) -> {
            if (set.get(id).filter(here).isEmpty()) out.put(id, n);
        });
        return out;
    }

    /** A holder's stored values as lines (0.10.0), for one that is known only by its components. */
    public static List<Component> lines(final QualiaValues v, final Predicate<Quale> here, final QualeSet set) {
        return Lines.lines(declared(v, here, set), unknown(v, here, set));
    }

    /** The server's definitions when the stack is written on the server; writes on a client use the client's. */
    public QualeSet threadSet() {
        return definitions.side(threadIsClient.getAsBoolean());
    }

    @Override
    public DataResult<Unit> set(final Object stack, final Carrier carrier, final ResourceLocation id, final int value) {
        final QualeSet set = threadSet();
        final Optional<Quale> q = set.get(id);
        if (q.isEmpty()) return DataResult.error(() -> "no quale " + id + " is declared");
        return put(stack, q.get(), value, set);
    }

    @Override
    public DataResult<Unit> setWritten(final Object stack, final Carrier carrier, final ResourceLocation id, final JsonElement written) {
        return write(stack, carrier, id, "replace", written);
    }

    @Override
    public DataResult<Unit> write(final Object stack, final Carrier carrier, final ResourceLocation id, final String mode, final JsonElement written) {
        final Optional<Quale> q = threadSet().get(id);
        if (q.isEmpty()) return DataResult.error(() -> "no quale " + id + " is declared");
        final DataResult<java.util.function.IntUnaryOperator> change = q.get().shape().write(mode, written);
        if (change.error().isPresent()) return change.map(x -> Unit.INSTANCE).mapError(m -> id + ": " + m);
        return set(stack, carrier, id, q.get().shape().land(change.getOrThrow().applyAsInt(read(stack, q.get()))));
    }

    @Override
    public DataResult<Unit> setFromScore(final Object stack, final Carrier carrier, final ResourceLocation id, final double score) {
        if (!(score >= 0.0 && score <= 1.0)) return DataResult.error(() -> "a score is from 0 to 1, not " + score);
        final Optional<Quale> q = threadSet().get(id);
        if (q.isEmpty()) return DataResult.error(() -> "no quale " + id + " is declared");
        final java.util.OptionalInt v = q.get().shape().fromScore(score);
        if (v.isEmpty()) return DataResult.error(() -> id + ": the shape " + q.get().shape().type() + " has no way back from a score");
        return set(stack, carrier, id, v.getAsInt());
    }

    @Override
    public void clear(final Object stack, final ResourceLocation id) {
        if (stack instanceof Entity e) entities().clear(e, id, threadSet().lookup());
        else stacks.clear(stack, id, threadSet().lookup());
    }

    @Override
    public DataResult<Unit> setFromNumber(final Object stack, final Carrier carrier, final ResourceLocation id, final double number) {
        if (!Double.isFinite(number)) return DataResult.error(() -> "a number to set from is finite, not " + number);
        final Optional<Quale> q = threadSet().get(id);
        if (q.isEmpty()) return DataResult.error(() -> "no quale " + id + " is declared");
        final java.util.OptionalInt v = q.get().shape().fromNumber(number);
        if (v.isEmpty()) return DataResult.error(() -> id + ": the shape " + q.get().shape().type() + " has no way back from a number");
        return set(stack, carrier, id, q.get().shape().land(v.getAsInt()));
    }

    @Override
    public int breed(final net.minecraft.server.level.ServerLevel level, final Entity parentA, final Entity parentB, final Entity child,
            final net.minecraft.world.entity.player.Player player, final RuleContext base) {
        return life.breed(level, parentA, parentB, child, player, base);
    }

    @Override
    public int spawned(final net.minecraft.server.level.ServerLevel level, final Entity entity, final String spawnType,
            final net.minecraft.world.entity.player.Player player, final RuleContext base) {
        return life.spawned(level, entity, spawnType, player, base);
    }

    @Override
    public int carry(final ResourceLocation target, final List<ItemStack> inputItems, final List<FluidStack> inputFluids, final Outputs outputs, final RuleContext ctx) {
        return carrying.run(target, inputItems, inputFluids, outputs, ctx);
    }

    @Override
    public boolean hasCarry(final ResourceLocation target) {
        return carrying.rules().forTarget(target).isPresent();
    }

    @Override
    public List<Component> lines(final RuleContext ctx, final Carrier carrier) {
        return Lines.lines(values(ctx, carrier), unread(ctx, carrier));
    }

    @Override
    public Component line(final QualeValue value) {
        return Lines.line(value);
    }

    // ---- effects (0.5.0)

    private volatile dev.acemagex.qualia.effect.Effects effects;

    /** Called once by Qualia's constructor. */
    public void installEffects(final dev.acemagex.qualia.effect.Effects e) {
        if (effects != null) throw new IllegalStateException("Qualia's effects are already installed");
        effects = e;
    }

    /** What a quale does at run time; null where no game runs (the plain tests). */
    public dev.acemagex.qualia.effect.Effects effects() {
        return effects;
    }

    @Override
    public int refreshEffects(final Entity entity) {
        final dev.acemagex.qualia.effect.Effects e = effects;
        return e == null ? 0 : e.refresh(entity);
    }

    @Override
    public CompoundTag liftPlaced(final ServerLevel level, final BlockPos pos) {
        return Qualia.placed().lift(level, pos);
    }

    @Override
    public void layPlaced(final ServerLevel level, final BlockPos pos, final CompoundTag lifted) {
        Qualia.placed().lay(level, pos, lifted);
    }

    @Override
    public void liftPlacedOnto(final ServerLevel level, final BlockPos pos, final ItemStack onto) {
        Qualia.placed().liftOnto(level, pos, onto);
    }

    @Override
    public void layPlacedFrom(final ServerLevel level, final BlockPos pos, final ItemStack from) {
        Qualia.placed().layFrom(level, pos, from);
    }

    @Override
    public void gradeDrops(final BlockState broken, final ItemStack was, final List<ItemStack> drops) {
        Qualia.placed().grade(broken, was, drops);
    }

    @Override
    public boolean hasEffects(final ResourceLocation quale) {
        final dev.acemagex.qualia.effect.Effects e = effects;
        return e != null && e.hasEffects(quale);
    }

    @Override
    public net.minecraft.world.item.crafting.Ingredient ingredient(final List<String> items, final List<com.google.gson.JsonObject> require) {
        return dev.acemagex.qualia.recipe.RecipeIngredients.item(items, require);
    }

    @Override
    public net.neoforged.neoforge.fluids.crafting.FluidIngredient fluidIngredient(final List<String> fluids, final List<com.google.gson.JsonObject> require) {
        return dev.acemagex.qualia.recipe.RecipeIngredients.fluid(fluids, require);
    }
}
