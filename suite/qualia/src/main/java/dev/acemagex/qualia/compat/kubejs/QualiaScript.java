package dev.acemagex.qualia.compat.kubejs;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.qualia.QualiaCore;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.api.QualeValue;
import dev.acemagex.qualia.value.StackValues;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.IntPredicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * The {@code Qualia} binding server scripts see (suite/qualia/docs/scripts.md). A carrier is an item stack or a
 * fluid stack (KubeJS 7's fluid type is NeoForge's {@code FluidStack}); a string is read as one item of that ID. Every
 * read builds a {@link RuleContext}, in the overworld unless a level is given as the last argument. Writes change the
 * stack in place and return it. An undeclared quale, or any refused call, throws with Qualia's message.
 */
public final class QualiaScript {

    private final QualiaCore core;

    QualiaScript(final QualiaCore core) {
        this.core = core;
    }

    // ---- reads

    /** The value as a number (the shape's reading); the default when none is stored. */
    public double read(final Object carrier, final String quale) {
        return read(carrier, quale, null);
    }

    public double read(final Object carrier, final String quale, final Level level) {
        return value(carrier, quale, level).number();
    }

    /** The value as data writes it, as text ("fair", "70", "2.5"; labels as a list, ["a","b"]). */
    public String written(final Object carrier, final String quale) {
        return written(carrier, quale, null);
    }

    public String written(final Object carrier, final String quale, final Level level) {
        final JsonElement w = value(carrier, quale, level).written();
        return w.isJsonPrimitive() ? w.getAsString() : w.toString();
    }

    /** Whether the carrier stores a value for the quale. */
    public boolean isStored(final Object carrier, final String quale) {
        return isStored(carrier, quale, null);
    }

    public boolean isStored(final Object carrier, final String quale, final Level level) {
        return value(carrier, quale, level).isStored();
    }

    /** A test the quale's shape offers (at_least, at_most, exactly; for labels has), its value written as data writes it. */
    public boolean test(final Object carrier, final String quale, final String test, final Object value) {
        return test(carrier, quale, test, value, null);
    }

    public boolean test(final Object carrier, final String quale, final String test, final Object value, final Level level) {
        final QualeValue v = value(carrier, quale, level);
        final DataResult<IntPredicate> t = v.quale().shape().test(test, json(value));
        if (t.error().isPresent()) throw new IllegalArgumentException("Qualia.test: " + quale + ": " + t.error().get().message());
        return t.getOrThrow().test(v.value());
    }

    /** The stored values of declared qualia, written as data writes them: {@code {'mypack:cut': 'clean'}}. */
    public Map<String, String> qualia(final Object carrier) {
        return qualia(carrier, null);
    }

    public Map<String, String> qualia(final Object carrier, final Level level) {
        final Object stack = stack(carrier);
        final Map<String, String> out = new LinkedHashMap<>();
        for (final QualeValue v : core.values(context(stack, level), kind(stack))) {
            final JsonElement w = v.written();
            out.put(v.quale().id().toString(), w.isJsonPrimitive() ? w.getAsString() : w.toString());
        }
        return out;
    }

    /** A declared quale's definition, or null. */
    public Quale quale(final String id) {
        return core.definitions().server().get(id(id)).orElse(null);
    }

    /** The IDs of every declared quale. */
    public List<String> declared() {
        final List<String> out = new ArrayList<>();
        for (final Quale q : core.definitions().server().all()) out.add(q.id().toString());
        return out;
    }

    // ---- writes

    /** Replaces the value with one written as data writes it ('clean', 70, '2.5', ['a', 'b']); the default clears it. */
    public Object set(final Object carrier, final String quale, final Object value) {
        return write(carrier, quale, "replace", value);
    }

    /** Adds labels (a labels quale's write mode {@code add}); landing keeps each group's strongest. */
    public Object add(final Object carrier, final String quale, final Object value) {
        return write(carrier, quale, "add", value);
    }

    /** Takes labels off (the write mode {@code remove}); any of the quale's labels may be named. */
    public Object remove(final Object carrier, final String quale, final Object value) {
        return write(carrier, quale, "remove", value);
    }

    /** Writes in any mode the quale's shape offers. Returns the stack. */
    public Object write(final Object carrier, final String quale, final String mode, final Object value) {
        final Object stack = stack(carrier);
        declared(quale, null);
        check(core.write(stack, kind(stack), id(quale), mode, json(value)), "Qualia." + mode);
        return stack;
    }

    /** Sets a value from a score from 0 to 1; refused on a shape with no way back from a score. Returns the stack. */
    public Object setFromScore(final Object carrier, final String quale, final double score) {
        final Object stack = stack(carrier);
        check(core.setFromScore(stack, kind(stack), id(quale), score), "Qualia.setFromScore");
        return stack;
    }

    /** Takes a quale's value off, back to its default. Returns the stack. */
    public Object clear(final Object carrier, final String quale) {
        final Object stack = stack(carrier);
        declared(quale, null);
        core.clear(stack, id(quale));
        return stack;
    }

    // ---- carry rules and lines

    /**
     * Carries a recipe's qualia from these inputs to these outputs: runs the carry rule whose target is {@code target}.
     * {@code inputs}: a crafting grid (each non-empty slot one unit, since a crafting recipe takes one item from each),
     * a list of item and fluid stacks (each with its own count or amount), or one stack. {@code outputs}: one stack or
     * a list of them, changed in place. Returns {@code outputs}, so a crafting callback ends
     * {@code event.success(Qualia.carry(...))}. With no rule for the target nothing changes.
     */
    public Object carry(final String target, final Object inputs, final Object outputs) {
        return carry(target, inputs, outputs, null);
    }

    public Object carry(final String target, final Object inputs, final Object outputs, final Level level) {
        final List<ItemStack> inItems = new ArrayList<>();
        final List<FluidStack> inFluids = new ArrayList<>();
        final RuleContext.Builder ctx = RuleContext.of(level != null ? level : overworld());
        if (inputs instanceof Map<?, ?> named) {
            // 0.4.0: inputs named by the script, each a subject a "number" entry reads by that name
            for (final Map.Entry<?, ?> n : named.entrySet()) {
                final String name = String.valueOf(n.getKey());
                if (!dev.acemagex.heddle.api.Subject.isValidName(name)) throw new IllegalArgumentException("Qualia.carry: \"" + name + "\" is not a name (1 to 64 of a-z, 0-9 and _)");
                final Object o = n.getValue();
                if (o instanceof ItemStack i) {
                    inItems.add(i);
                    ctx.itemSubject(name, i);
                } else if (o instanceof FluidStack f) {
                    inFluids.add(f);
                    ctx.fluidSubject(name, f);
                } else {
                    throw new IllegalArgumentException("Qualia.carry: inputs are item or fluid stacks, not " + o);
                }
            }
        } else if (inputs instanceof RecipeInput grid) {
            for (int i = 0; i < grid.size(); i++) {
                final ItemStack s = grid.getItem(i);
                if (!s.isEmpty()) inItems.add(s.copyWithCount(1));
            }
        } else {
            for (final Object o : each(inputs, "inputs")) {
                if (o instanceof ItemStack i) inItems.add(i);
                else inFluids.add((FluidStack) o);
            }
        }
        final List<ItemStack> outItems = new ArrayList<>();
        final List<FluidStack> outFluids = new ArrayList<>();
        for (final Object o : each(outputs, "outputs")) {
            if (o instanceof ItemStack i) outItems.add(i);
            else outFluids.add((FluidStack) o);
        }
        core.carrying().run(id(target), inItems, inFluids, Outputs.of(outItems, outFluids), ctx.build());
        return outputs;
    }

    // ---- 0.4.0: a value from any number, and breeding and spawn rules by hand

    /** Sets a value from any finite number, landed by the shape (rounded down, held in its bounds); refused on labels. Returns the carrier. */
    public Object setFromNumber(final Object carrier, final String quale, final double number) {
        final Object stack = stack(carrier);
        check(core.setFromNumber(stack, kind(stack), id(quale), number), "Qualia.setFromNumber");
        return stack;
    }

    /** Runs every breeding rule for the child's type, as a birth would. Returns how many entries and outcomes ran. */
    public int breed(final Entity parentA, final Entity parentB, final Entity child) {
        return breed(parentA, parentB, child, null);
    }

    /** {@code options}: {@code player} (an entity, the player who caused it) and {@code seed} (a whole number, so the run repeats). */
    public int breed(final Entity parentA, final Entity parentB, final Entity child, final Map<String, Object> options) {
        if (!(child.level() instanceof ServerLevel level)) throw new IllegalArgumentException("Qualia.breed: runs on the server");
        return core.breed(level, parentA, parentB, child, player(options, "Qualia.breed"), base(level, options));
    }

    /** Runs every spawn rule for the entity's type, matched as spawn type {@code command}. Returns how many outcomes ran. */
    public int spawned(final Entity entity) {
        return spawned(entity, null);
    }

    /** {@code options}: {@code player}, {@code seed}, and {@code type} (the spawn type the rules are matched against, {@code command} by default). */
    public int spawned(final Entity entity, final Map<String, Object> options) {
        if (!(entity.level() instanceof ServerLevel level)) throw new IllegalArgumentException("Qualia.spawned: runs on the server");
        final Object type = options == null ? null : options.get("type");
        final String spawnType = type == null ? "command" : String.valueOf(type);
        if (!dev.acemagex.qualia.life.LifeReader.SPAWN_TYPES.contains(spawnType)) throw new IllegalArgumentException("Qualia.spawned: no spawn type " + spawnType);
        return core.spawned(level, entity, spawnType, player(options, "Qualia.spawned"), base(level, options));
    }

    private static Player player(final Map<String, Object> options, final String call) {
        final Object p = options == null ? null : options.get("player");
        if (p == null) return null;
        if (p instanceof Player player) return player;
        throw new IllegalArgumentException(call + ": \"player\" is a player, not " + p);
    }

    private static RuleContext base(final ServerLevel level, final Map<String, Object> options) {
        final Object seed = options == null ? null : options.get("seed");
        if (seed == null) return null;
        if (!(seed instanceof Number n) || n.doubleValue() != Math.rint(n.doubleValue())) throw new IllegalArgumentException("Qualia: \"seed\" is a whole number, not " + seed);
        return RuleContext.of(level).seed(n.longValue()).build();
    }

    /** Brings the entity's effect-file modifiers, effects and particle entries up to date now (0.5.0). Returns how many changed. */
    public int refreshEffects(final Entity entity) {
        return core.refreshEffects(entity);
    }

    /** Whether any loaded effect file drives this quale (0.5.0). */
    public boolean hasEffects(final String quale) {
        return core.hasEffects(id(quale));
    }

    /** Whether a carry rule for this target is loaded. */
    public boolean hasCarry(final String target) {
        return core.carrying().rules().forTarget(id(target)).isPresent();
    }

    /** The formatter's lines for a carrier, as text components ({@code .getString()} gives the plain text). */
    public List<Component> lines(final Object carrier) {
        return lines(carrier, null);
    }

    public List<Component> lines(final Object carrier, final Level level) {
        final Object stack = stack(carrier);
        return core.lines(context(stack, level), kind(stack));
    }

    /** One stack, or each stack of a list (a JavaScript array arrives as a Java List); each must be an item or a fluid stack. */
    private static List<Object> each(final Object value, final String what) {
        final List<Object> out = new ArrayList<>();
        if (value instanceof Iterable<?> list) {
            for (final Object o : list) out.add(o);
        } else {
            out.add(value);
        }
        for (final Object o : out) {
            if (!(o instanceof ItemStack || o instanceof FluidStack)) throw new IllegalArgumentException("Qualia.carry: " + what + " are item or fluid stacks, not " + o);
        }
        return out;
    }

    // ---- recipe ingredients (0.8.0)

    /**
     * An ingredient that takes the items named and requires a grade of each ({@code qualia:quale}), for any recipe a
     * script writes: {@code Qualia.ingredient('minecraft:iron_ingot', {quale: 'mypack:purity', at_least: 90})}.
     * {@code items}: an ID, a {@code '#tag'}, or an array of them; {@code require}: one requirement or an array, each
     * written as a recipe file writes it. Throws, naming the fault, when the script runs.
     */
    public Ingredient ingredient(final Object items, final Object require) {
        return core.ingredient(members(items, "Qualia.ingredient"), requirements(require, "Qualia.ingredient"));
    }

    /** The same for fluids ({@code qualia:fluid_quale}); KubeJS reads no plain object as a fluid ingredient. */
    public FluidIngredient fluidIngredient(final Object fluids, final Object require) {
        return core.fluidIngredient(members(fluids, "Qualia.fluidIngredient"), requirements(require, "Qualia.fluidIngredient"));
    }

    /**
     * A fluid ingredient with an amount, as Create's and Multiblocked2's fluid inputs take it:
     * {@code Qualia.sizedFluid('minecraft:water', {quale: 'mypack:purity', at_least: 80}, 250)}.
     */
    public SizedFluidIngredient sizedFluid(final Object fluids, final Object require, final int amount) {
        if (amount < 1) throw new IllegalArgumentException("Qualia.sizedFluid: the amount is at least 1 mB, not " + amount);
        return new SizedFluidIngredient(fluidIngredient(fluids, require), amount);
    }

    private static List<String> members(final Object value, final String call) {
        final List<String> out = new ArrayList<>();
        if (value instanceof Iterable<?> list) {
            for (final Object o : list) out.add(String.valueOf(o));
        } else if (value instanceof CharSequence s) {
            out.add(s.toString());
        } else {
            throw new IllegalArgumentException(call + ": the items or fluids are an ID, a '#tag', or an array of them, not " + value);
        }
        if (out.isEmpty()) throw new IllegalArgumentException(call + ": name at least one item, fluid or tag");
        return out;
    }

    private static List<JsonObject> requirements(final Object value, final String call) {
        final List<JsonObject> out = new ArrayList<>();
        if (value instanceof Map<?, ?> one) {
            out.add(object(one));
        } else if (value instanceof Iterable<?> list) {
            for (final Object o : list) {
                if (!(o instanceof Map<?, ?> m)) throw new IllegalArgumentException(call + ": a requirement is an object such as {quale: 'mypack:purity', at_least: 90}, not " + o);
                out.add(object(m));
            }
        } else {
            throw new IllegalArgumentException(call + ": the requirements are an object or an array of them, not " + value);
        }
        if (out.isEmpty()) throw new IllegalArgumentException(call + ": give at least one requirement");
        return out;
    }

    /** A script object as JSON: booleans stay booleans (for {@code stored}), the rest as {@link #json} writes it. */
    private static JsonObject object(final Map<?, ?> map) {
        final JsonObject o = new JsonObject();
        for (final Map.Entry<?, ?> e : map.entrySet()) {
            final Object v = e.getValue();
            o.add(String.valueOf(e.getKey()), v instanceof Boolean b ? new JsonPrimitive(b) : json(v));
        }
        return o;
    }

    // ---- helpers

    private QualeValue value(final Object carrier, final String quale, final Level level) {
        final Object stack = stack(carrier);
        final Optional<QualeValue> v = core.value(context(stack, level), kind(stack), id(quale));
        if (v.isEmpty()) throw new IllegalArgumentException("Qualia: no quale " + quale + " is declared");
        return v.get();
    }

    private static RuleContext context(final Object stack, final Level level) {
        if (stack instanceof Entity e) return RuleContext.of(level != null ? level : e.level()).entity(e).build();
        final RuleContext.Builder b = RuleContext.of(level != null ? level : overworld());
        if (stack instanceof ItemStack i) b.item(i);
        else b.fluid((FluidStack) stack);
        return b.build();
    }

    private static Level overworld() {
        final MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) throw new IllegalStateException("Qualia: no server is running; pass a level as the last argument");
        return server.overworld();
    }

    private Quale declared(final String quale, final Level level) {
        final Optional<Quale> q = core.definitions().side(level != null && level.isClientSide()).get(id(quale));
        if (q.isEmpty()) throw new IllegalArgumentException("Qualia: no quale " + quale + " is declared");
        return q.get();
    }

    private static Object stack(final Object carrier) {
        if (carrier instanceof CharSequence s) {
            final ResourceLocation id = id(s.toString());
            return BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new).orElseThrow(() -> new IllegalArgumentException("Qualia: no item " + id));
        }
        if (StackValues.carrierOf(carrier).isEmpty()) throw new IllegalArgumentException("Qualia: a carrier is an item stack, a fluid stack or an entity, not " + carrier);
        return carrier;
    }

    private static Carrier kind(final Object stack) {
        return StackValues.carrierOf(stack).orElseThrow();
    }

    private static ResourceLocation id(final String text) {
        final ResourceLocation id = ResourceLocation.tryParse(text);
        if (id == null || !text.contains(":")) throw new IllegalArgumentException("Qualia: not an ID (namespace:path): " + text);
        return id;
    }

    /** A script value as data would write it: numbers, Booleans, text, and lists (a JavaScript array arrives as a Java List). */
    static JsonElement json(final Object value) {
        if (value instanceof Boolean b) return new JsonPrimitive(b);
        if (value instanceof Number n) {
            return new JsonPrimitive(n instanceof Integer || n instanceof Long ? new BigDecimal(n.longValue()) : BigDecimal.valueOf(n.doubleValue()));
        }
        if (value instanceof Iterable<?> list) {
            final JsonArray a = new JsonArray();
            for (final Object o : list) a.add(json(o));
            return a;
        }
        return new JsonPrimitive(String.valueOf(value));
    }

    private static void check(final DataResult<?> r, final String call) {
        if (r.error().isPresent()) throw new IllegalArgumentException(call + ": " + r.error().get().message());
    }
}
