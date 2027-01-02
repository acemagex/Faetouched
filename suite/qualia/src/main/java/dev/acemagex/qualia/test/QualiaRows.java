package dev.acemagex.qualia.test;

import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.HeldPortion;
import dev.acemagex.heddle.api.MergeContext;
import dev.acemagex.heddle.api.MergeKind;
import dev.acemagex.heddle.api.MergeResult;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.qualia.QualiaCore;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.GasGrade;
import dev.acemagex.qualia.api.GasGrades;
import dev.acemagex.qualia.api.QualiaApi;
import dev.acemagex.qualia.value.QualiaValues;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import org.slf4j.Logger;

/**
 * Qualia's server rows (0.10.0), under {@code -Dqualia.test=true}: {@code /qualia test row <name>}, for a bare server
 * with nobody on it and {@link TestPack}'s qualia. Each answers {@code [qualia-test] <name> ok} or
 * {@code [qualia-test] <name> FAIL <why>}, which {@code suite/qualia/testing/world.json} waits for. One at a time.
 * Internal: test only.
 */
public final class QualiaRows {

    private static final Logger LOG = LogUtils.getLogger();
    private static final ResourceLocation PURITY = ResourceLocation.fromNamespaceAndPath("qualia_test", "purity");
    private static final ResourceLocation VISCOSITY = ResourceLocation.fromNamespaceAndPath("qualia_test", "viscosity");
    private static final ResourceLocation SCENT = ResourceLocation.fromNamespaceAndPath("qualia_test", "scent");
    private static final ResourceLocation TOUGHNESS = ResourceLocation.fromNamespaceAndPath("qualia_test", "toughness");
    /** What the test pack's effect file gives at 100. */
    private static final double MOST_DAMAGE = 4;
    /** What the test pack gives a zombie for being in a tag that the file names in its own predicate. */
    private static final double FOR_TAG = 3;
    private static final int SOON = 5;

    /** Something to wait for, at most {@code limit} ticks; it says what is wrong, or null once it is as it should be. */
    private record Step(int limit, Supplier<String> wrong) { }

    private final QualiaCore core;
    private final Supplier<DataComponentType<QualiaValues>> values;
    private final PlacedRows placed;
    private final Deque<Step> steps = new ArrayDeque<>();
    private String row;
    private ServerLevel level;
    private Zombie zombie;
    private Drowned drowned;
    private ChunkPos forced;
    private int age;

    public QualiaRows(final QualiaCore core, final Supplier<DataComponentType<QualiaValues>> values) {
        this.core = core;
        this.values = values;
        this.placed = new PlacedRows(core);
    }

    public void register(final CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("qualia").then(Commands.literal("test").requires(s -> s.hasPermission(2)).then(Commands.literal("row")
                .then(Commands.literal("describer").executes(c -> start(c.getSource(), "describer", this::describer)))
                .then(Commands.literal("gas").executes(c -> start(c.getSource(), "gas", this::gas)))
                .then(Commands.literal("effect-follows").executes(c -> start(c.getSource(), "effect-follows", this::effect)))
                .then(Commands.literal("conversion-keeps").executes(c -> start(c.getSource(), "conversion-keeps", this::conversion)))
                .then(Commands.literal("inline-tag").executes(c -> start(c.getSource(), "inline-tag", this::inlineTag)))
                .then(Commands.literal("placed").executes(c -> start(c.getSource(), "placed", () -> placed.broken(level, high(), this::step))))
                .then(Commands.literal("placed-pushed").executes(c -> start(c.getSource(), "placed-pushed", () -> placed.pushed(level, high(), this::step))))
                .then(Commands.literal("placed-carried").executes(c -> start(c.getSource(), "placed-carried", () -> placed.carried(level, high(), this::step))))
                .then(Commands.literal("placed-kept").executes(c -> start(c.getSource(), "placed-kept", () -> placed.kept(level, high(), this::step))))
                .then(Commands.literal("placed-saved").executes(c -> start(c.getSource(), "placed-saved", () -> placed.saved(level, high(), this::step))))
                .then(Commands.literal("placed-cost").executes(c -> start(c.getSource(), "placed-cost", () -> placed.cost(level, high(), this::step)))))));
    }

    private void step(final int limit, final Supplier<String> wrong) {
        steps.add(new Step(limit, wrong));
    }

    /** The middle of the spawn's chunk, high over the land. */
    private BlockPos high() {
        return new ChunkPos(level.getSharedSpawnPos()).getMiddleBlockPosition(200);
    }

    private int start(final CommandSourceStack source, final String name, final Runnable what) {
        if (row != null) {
            LOG.info("[qualia-test] {} FAIL row {} is still running", name, row);
            return 0;
        }
        row = name;
        level = source.getServer().overworld();
        age = 0;
        steps.clear();
        try {
            what.run();
        } catch (final RuntimeException ex) {
            // without this a row that failed before its first step would have none left, and be well
            LOG.error("Qualia: row {} threw as it began", row, ex);
            end("FAIL threw " + ex);
            return 0;
        }
        return 1;
    }

    /** Says how the row went, and leaves the world as it was. */
    private void end(final String how) {
        LOG.info("[qualia-test] {} {}", row, how);
        placed.end();
        if (zombie != null) zombie.discard();
        zombie = null;
        if (drowned != null) drowned.discard();
        drowned = null;
        if (forced != null) level.setChunkForced(forced.x, forced.z, false);
        forced = null;
        row = null;
    }

    // ---------- the rows ----------

    /** Heddle's describers give a stack's qualia as the tooltip writes them, for an item and for a fluid's bare components. */
    private void describer() {
        steps.add(new Step(1, () -> {
            final ItemStack ingot = new ItemStack(Items.IRON_INGOT);
            if (!lines(ingot).isEmpty()) return "a plain ingot has the lines " + lines(ingot);
            core.setWritten(ingot, Carrier.ITEM, PURITY, new JsonPrimitive(90)).getOrThrow();
            if (!lines(ingot).equals(List.of("Purity: 90%"))) return "the ingot's lines are " + lines(ingot);
            // a fluid's quale on an item, as one saved before its quale left items holds: unknown there, as in the tooltip
            final ItemStack odd = new ItemStack(Items.IRON_INGOT);
            odd.set(values.get(), QualiaValues.of(Map.of(PURITY, 90, VISCOSITY, 40)));
            final List<String> drawn = text(core.lines(RuleContext.of(level).item(odd).build(), Carrier.ITEM));
            if (drawn.size() != 2 || !lines(odd).equals(drawn)) return "the odd ingot's lines are " + lines(odd) + ", and its tooltip's " + drawn;
            final FluidStack water = new FluidStack(Fluids.WATER, 1000);
            core.setWritten(water, Carrier.FLUID, PURITY, new JsonPrimitive(40)).getOrThrow();
            core.setWritten(water, Carrier.FLUID, VISCOSITY, new JsonPrimitive(15)).getOrThrow();
            final List<String> wet = text(HeddleApi.describers().describe(water.getComponents(), Item.TooltipContext.of(level), TooltipFlag.NORMAL, null));
            if (!wet.equals(List.of("Purity: 40%", "Viscosity: 15%"))) return "the water's lines are " + wet;
            final Condition named = rule("\"carrier\":\"item\",");
            if (!named.readsStackAlone() || rule("").readsStackAlone()) return "only a rule that names the item reads the stack alone";
            if (!named.test(RuleContext.of(level).item(ingot).build()).passed()) return "the ingot is not pure enough for the rule";
            return null;
        }));
    }

    /** A gas's qualia go into a tank and out again with their fraction, Heddle mixes that tank, and a rule reads them off the gas. */
    private void gas() {
        steps.add(new Step(1, () -> {
            final GasGrades gas = QualiaApi.gas();
            final GasGrade pure = gas.with(null, PURITY, new JsonPrimitive(90)).getOrThrow().orElseThrow();
            final GasGrade scented = gas.with(null, SCENT, new JsonPrimitive(40)).getOrThrow().orElseThrow();
            final GasGrade cloud = gas.merge(pure, 3, scented, 1);
            final FluidStack tank = new FluidStack(Fluids.WATER, 1000);
            core.setWritten(tank, Carrier.FLUID, VISCOSITY, new JsonPrimitive(15)).getOrThrow();
            final Tag left = gas.intoTank(cloud, tank);
            final List<String> held = text(core.lines(RuleContext.of(level).fluid(tank).build(), Carrier.FLUID));
            if (!held.equals(List.of("Purity: 67%"))) return "the tank's lines are " + held;
            if (gas.fromTank(tank, left) != gas.merge(pure, 3, null, 1)) return "the tank gave back " + gas.fromTank(tank, left) + " of " + cloud;
            final FluidStack other = new FluidStack(Fluids.WATER, 1000);
            final Tag none = gas.intoTank(pure, other);
            if (none != null) return "a whole value left over " + none;
            final MergeResult both = HeddleApi.mergers().merge(DataComponentMap.EMPTY, MergeContext.of(level, MergeKind.GAS),
                    List.of(new HeldPortion(tank.getComponentsPatch(), 1000, Map.of(values.get(), left)), new HeldPortion(other.getComponentsPatch(), 1000)));
            if (!(both instanceof MergeResult.Joined j)) return "two tanks of gas do not mix: " + both;
            final FluidStack mixed = new FluidStack(Fluids.WATER.builtInRegistryHolder(), 2000, j.patch());
            if (gas.fromTank(mixed, j.remainders().get(values.get())) != gas.merge(pure, 7, null, 1)) return "67.5 and 90 make " + gas.fromTank(mixed, j.remainders().get(values.get()));
            gas.intoTank(cloud, FluidStack.EMPTY);
            gas.forRules(cloud, FluidStack.EMPTY);
            if (FluidStack.EMPTY.has(values.get())) return "the empty stack that the whole game shares has values";
            final FluidStack seen = new FluidStack(Fluids.WATER, 1000);
            gas.forRules(cloud, seen);
            final RuleContext ctx = RuleContext.of(level).fluid(seen).build();
            if (!scent("\"carrier\":\"gas\",", 10).test(ctx).passed() || scent("\"carrier\":\"gas\",", 11).test(ctx).passed()) return "a rule on the gas does not read its scent of 10";
            if (!scent("", 10).test(ctx).passed()) return "with no carrier named, a quale for gas alone is not read off the gas";
            if (scent("\"carrier\":\"fluid\",", 1).test(ctx).passed()) return "a quale for gas alone is read off a fluid";
            final double number = HeddleApi.rules(level.registryAccess()).quantity(JsonParser.parseString(
                    "{\"type\":\"qualia:quale\",\"quale\":\"" + SCENT + "\",\"carrier\":\"gas\"}")).getOrThrow().value(ctx);
            if (number != 10) return "a quantity on the gas reads its scent as " + number;
            final int purity = QualiaApi.value(ctx, Carrier.GAS, PURITY).orElseThrow().value();
            return purity == 67 ? null : "the gas's purity is " + purity;
        }));
    }

    private Condition scent(final String carrier, final int least) {
        return HeddleApi.rules(level.registryAccess()).condition(JsonParser.parseString(
                "{\"type\":\"qualia:quale_is\",\"quale\":\"" + SCENT + "\"," + carrier + "\"at_least\":" + least + "}")).getOrThrow();
    }

    private Condition rule(final String carrier) {
        return HeddleApi.rules(level.registryAccess()).condition(JsonParser.parseString(
                "{\"type\":\"qualia:quale_is\",\"quale\":\"" + PURITY + "\"," + carrier + "\"at_least\":80}")).getOrThrow();
    }

    private List<String> lines(final ItemStack stack) {
        return text(HeddleApi.describers().describe(stack, Item.TooltipContext.of(level), TooltipFlag.NORMAL, null));
    }

    private static List<String> text(final List<Component> lines) {
        return lines.stream().map(Component::getString).toList();
    }

    /** A zombie's attack follows its toughness: with it, with less of it, and without it. */
    private void effect() {
        zombie = spawn(new CompoundTag());
        final double plain = zombie.getAttributeValue(Attributes.ATTACK_DAMAGE);
        tough(100);
        steps.add(new Step(SOON, () -> damage(plain + MOST_DAMAGE)));
        steps.add(new Step(1, () -> tough(50)));
        steps.add(new Step(SOON, () -> damage(plain + MOST_DAMAGE / 2)));
        steps.add(new Step(1, () -> {
            core.clear(zombie, TOUGHNESS);
            return null;
        }));
        steps.add(new Step(SOON, () -> damage(plain)));
    }

    private String damage(final double wanted) {
        final double is = zombie.getAttributeValue(Attributes.ATTACK_DAMAGE);
        return Math.abs(is - wanted) < 1.0E-6 ? null : "its attack is " + is + ", not " + wanted;
    }

    /** A zombie that drowns is a drowned as tough as it was. */
    private void conversion() {
        final CompoundTag drowning = new CompoundTag();
        drowning.putInt("DrownedConversionTime", 5);
        zombie = spawn(drowning);
        tough(70);
        final AABB around = zombie.getBoundingBox().inflate(8);
        steps.add(new Step(60, () -> {
            if (drowned == null) {
                // looked for once: it has gravity again, and falls out of the box
                final List<Drowned> now = level.getEntitiesOfClass(Drowned.class, around);
                if (now.size() != 1) return now.size() + " drowned are there, not 1";
                drowned = now.get(0);
            }
            final int kept = core.read(drowned, core.quale(TOUGHNESS).orElseThrow());
            return kept == 70 ? null : "the drowned's toughness is " + kept + ", not 70";
        }));
    }

    /**
     * A tag named in a file's own predicate is known when the server first starts, before the game fills its tags. It says
     * so only on a server that has loaded its data once: at a reload the tags of the load before are there.
     */
    private void inlineTag() {
        zombie = spawn(new CompoundTag());
        steps.add(new Step(SOON, () -> {
            final double given = zombie.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
            if (given != FOR_TAG) return "a zombie's armour toughness is " + given + ", not " + FOR_TAG + ": its file asks for a tag it is in, and was refused or not heard";
            final double other = zombie.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            return other == 0 ? null : "a tag it is not in gave it a knockback resistance of " + other;
        }));
    }

    // ---------- helpers ----------

    private Zombie spawn(final CompoundTag more) {
        final BlockPos at = level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 20);
        final Zombie z = EntityType.ZOMBIE.create(level);
        z.readAdditionalSaveData(more);
        z.setNoGravity(true);
        z.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        // with nobody on it and nothing forced, a level stops ticking its entities after 300 ticks
        forced = new ChunkPos(at);
        level.setChunkForced(forced.x, forced.z, true);
        level.addFreshEntity(z);
        return z;
    }

    private String tough(final int value) {
        core.setWritten(zombie, Carrier.ENTITY, TOUGHNESS, new JsonPrimitive(value)).getOrThrow();
        return null;
    }

    /** Each server tick. */
    public void tick() {
        if (row == null) return;
        final Step s = steps.peek();
        String wrong;
        try {
            wrong = s == null ? null : s.wrong().get();
        } catch (final RuntimeException ex) {
            LOG.error("Qualia: row {} threw", row, ex);
            wrong = "threw " + ex;
            age = s.limit();
        }
        if (wrong == null) {
            age = 0;
            steps.poll();
            if (steps.isEmpty()) end("ok");
        } else if (++age >= s.limit()) {
            end("FAIL " + wrong);
        }
    }
}
