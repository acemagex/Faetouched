package dev.acemagex.handandhearth.stack;

import static dev.acemagex.handandhearth.test.Acts.fallen;
import static dev.acemagex.handandhearth.test.Acts.half;
import static dev.acemagex.handandhearth.test.Acts.hand;
import static dev.acemagex.handandhearth.test.Acts.handler;
import static dev.acemagex.handandhearth.test.Acts.hopper;
import static dev.acemagex.handandhearth.test.Acts.in;
import static dev.acemagex.handandhearth.test.Acts.of;
import static dev.acemagex.handandhearth.test.Acts.offhand;
import static dev.acemagex.handandhearth.test.Acts.pass;
import static dev.acemagex.handandhearth.test.Acts.person;
import static dev.acemagex.handandhearth.test.Acts.sneaking;
import static dev.acemagex.handandhearth.test.Acts.sweep;
import static dev.acemagex.handandhearth.test.Acts.use;

import com.google.gson.JsonElement;
import com.mojang.serialization.DataResult;
import dev.acemagex.handandhearth.HearthBlocks;
import dev.acemagex.handandhearth.api.Stacks;
import dev.acemagex.handandhearth.host.Presses;
import dev.acemagex.handandhearth.test.Acts;
import dev.acemagex.handandhearth.test.Scene;
import dev.acemagex.heddle.api.MadeEvent;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.TouchKind;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** The stack's server rows (docs/testing.md). Under Heddle's test switch only. */
public final class StackRows {

    private static final ResourceLocation MADE = ResourceLocation.fromNamespaceAndPath("handandhearth", "row_made");
    /** Clay that is two bricks after 100 ticks, with something for Heddle to run. */
    private static final String MADE_FILE = """
            { "format": 1, "at": ["handandhearth:trial_rack"], "takes": "minecraft:clay_ball", "stages": [{ "name": "setting",
              "doses": [{ "name": "time", "gains": 1, "right": { "min": 100 } }],
              "lift": { "right": { "item": "minecraft:brick", "count": 2, "run": { "type": "row" } } } }] }""";
    /** A carpet on a heap that wants shears, a brick after 100 ticks. */
    private static final ResourceLocation SNEAKS = ResourceLocation.fromNamespaceAndPath("handandhearth", "row_sneaks");
    private static final String SNEAKS_FILE = """
            { "format": 1, "at": ["handandhearth:trial_heap"], "takes": "minecraft:white_carpet", "stages": [{ "name": "setting",
              "doses": [{ "name": "time", "gains": 1, "right": { "min": 100 } }],
              "lift": { "right": { "item": "minecraft:brick" } } }] }""";
    /** String on a rack and on a heap, a brick after 100 ticks; on the ground it is a tripwire. */
    private static final ResourceLocation SHUNS = ResourceLocation.fromNamespaceAndPath("handandhearth", "row_shuns");
    private static final String SHUNS_FILE = """
            { "format": 1, "at": ["handandhearth:trial_rack", "handandhearth:trial_heap"], "takes": "minecraft:string", "stages": [{ "name": "setting",
              "doses": [{ "name": "time", "gains": 1, "right": { "min": 100 } }],
              "lift": { "right": { "item": "minecraft:brick" } } }] }""";
    /** How often {@code run} ran and the made event was heard, and what its listener does besides. */
    private static int runs;
    private static int heard;
    private static Runnable listener = () -> { };
    /** How many an outcome of the row leaves of what is made. */
    private static int leaves;

    private StackRows() {
    }

    public static void all(final Map<String, Consumer<Scene>> rows) {
        rows.put("lays", StackRows::lays);
        rows.put("lifts", StackRows::lifts);
        rows.put("looks", StackRows::looks);
        rows.put("falls", StackRows::falls);
        rows.put("heaps", StackRows::heaps);
        rows.put("held", StackRows::held);
        rows.put("sneaks", StackRows::sneaks);
        rows.put("machines", StackRows::machines);
        rows.put("made", StackRows::made);
        rows.put("alters", StackRows::alters);
        rows.put("regrows", StackRows::regrows);
        rows.put("piles", StackRows::piles);
        rows.put("shut", StackRows::shut);
        rows.put("gone", StackRows::gone);
        rows.put("unloads", StackRows::unloads);
        rows.put("restart-before", StackRows::before);
        rows.put("restart-after", StackRows::after);
    }

    /** After every older row, whose places stay where they were. */
    public static void more(final Map<String, Consumer<Scene>> rows) {
        rows.put("shuns-stack", StackRows::shuns);
    }

    /** Hears of what is made, for the row about that. */
    public static void listen() {
        NeoForge.EVENT_BUS.addListener(MadeEvent.class, m -> {
            if (!m.process().equals(MADE)) return;
            heard++;
            listener.run();
        });
    }

    // ---- the place -----------------------------------------------------------------------------------------------------

    private static StackEntity set(final Scene s, final BlockPos pos, final Block block, final int layers) {
        s.level.setBlock(pos, block.defaultBlockState().setValue(StackBlock.LAYERS, layers), 3);
        return at(s, pos);
    }

    private static StackEntity rack(final Scene s, final BlockPos pos) {
        return set(s, pos, HearthBlocks.TRIAL_RACK.get(), 0);
    }

    private static StackEntity at(final Scene s, final BlockPos pos) {
        s.check(s.level.getBlockEntity(pos) instanceof StackEntity, "no stack stands at " + pos + " but " + s.level.getBlockState(pos));
        return (StackEntity) s.level.getBlockEntity(pos);
    }

    private static void files(final Scene s, final Map<ResourceLocation, String> processes) {
        Acts.files(s, Map.of(), processes, json -> DataResult.success(new Stamps(json)));
    }

    /** Writes on the thing how often it ran. */
    private record Leaves(JsonElement source) implements Outcome {
        @Override
        public void apply(final RuleContext ctx, final Outputs outputs) {
            outputs.items().getFirst().setCount(leaves);
        }
    }

    private record Stamps(JsonElement source) implements Outcome {
        @Override
        public void apply(final RuleContext ctx, final Outputs outputs) {
            outputs.items().getFirst().set(DataComponents.CUSTOM_NAME, Component.literal("run " + ++runs));
        }
    }

    private static void layers(final Scene s, final BlockPos pos, final int wanted, final Stands stands, final String when) {
        final BlockState is = s.level.getBlockState(pos);
        s.check(is.getBlock() instanceof StackBlock && is.getValue(StackBlock.LAYERS) == wanted && at(s, pos).layers() == wanted, when + ": not " + wanted + " layer(s) but " + is);
        s.check(is.getValue(StackBlock.STANDS) == stands, when + ": not " + stands + " but " + is);
    }

    // ---- by hand -------------------------------------------------------------------------------------------------------

    /** Eight layers go on by hand, each a real step higher, with whoever stands there on top; no ninth, and nothing else. */
    private static void lays(final Scene s) {
        rack(s, s.at);
        s.check(use(s, hand(s, of(Items.DIRT)), s.at).getCount() == 1 && s.level.getBlockState(s.at.above()).isAir(), "dirt was laid down or placed");
        layers(s, s.at, 0, Stands.RIGHT, "after dirt");
        final ArmorStand on = new ArmorStand(s.level, s.at.getX() + 0.5, s.at.getY() + 0.0625, s.at.getZ() + 0.5);
        s.level.addFreshEntity(on);
        s.afterwards(on::discard);
        final FakePlayer p = hand(s, new ItemStack(Items.RABBIT_HIDE, 10));
        for (int n = 1; n <= StackBlock.MOST; n++) {
            s.check(use(s, p, s.at).getCount() == 10 - n, "layer " + n + " took another number of things");
            layers(s, s.at, n, Stands.TOO_LITTLE, "after laying " + n);
            final double high = s.level.getBlockState(s.at).getCollisionShape(s.level, s.at).max(Direction.Axis.Y);
            s.check(high == n / 8.0, n + " layer(s) are " + high + " high");
            s.check(on.getY() >= s.at.getY() + high - 1e-6, "who stood on it sank to " + (on.getY() - s.at.getY()) + " in " + n + " layer(s)");
            s.check(s.level.getBlockState(s.at).getAnalogOutputSignal(s.level, s.at) == n, "a comparator reads another number at " + n);
        }
        s.check(use(s, p, s.at).getCount() == 2, "a ninth layer was taken");
        layers(s, s.at, 8, Stands.TOO_LITTLE, "after a ninth");

        final BlockPos beside = s.at.offset(2, 0, 0);
        rack(s, beside);
        s.check(use(s, in(GameType.CREATIVE, hand(s, of(Items.RABBIT_HIDE))), beside).getCount() == 1, "in creative it was used up");
        layers(s, beside, 1, Stands.TOO_LITTLE, "laid in creative");
        s.check(use(s, offhand(s, of(Items.RABBIT_HIDE)), beside, InteractionHand.OFF_HAND).getCount() == 1, "the off hand laid it");
        layers(s, beside, 1, Stands.TOO_LITTLE, "after the off hand");
        s.ok("");
    }

    /** The top comes off first, by how it stands: half worked it remembers and goes on, right it is made, too much it is spoilt; each seen before. */
    private static void lifts(final Scene s) {
        final StackEntity rack = rack(s, s.at);
        use(s, hand(s, of(Items.RABBIT_HIDE)), s.at);
        final ItemStack untouched = use(s, hand(s, ItemStack.EMPTY), s.at);
        s.check(untouched.is(Items.RABBIT_HIDE) && untouched.getComponentsPatch().isEmpty(), "lifted at once it is " + untouched.getComponentsPatch());

        use(s, hand(s, of(Items.RABBIT_HIDE)), s.at);
        pass(rack, 500);
        final ItemStack named = of(Items.RABBIT_HIDE);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("mine"));
        use(s, hand(s, named), s.at);
        pass(rack, 700);
        layers(s, s.at, 2, Stands.TOO_LITTLE, "with a younger one on top");
        final FakePlayer p = hand(s, ItemStack.EMPTY);
        final ItemStack piece = use(s, p, s.at);
        s.check(half(piece, Items.RABBIT_HIDE, "curing", 700, "dryness") && piece.getHoverName().getString().equals("mine"), "the top came off as " + piece + " " + piece.getComponentsPatch());
        layers(s, s.at, 1, Stands.RIGHT, "with the older one on top");
        s.check(use(s, hand(s, ItemStack.EMPTY), s.at).is(Items.LEATHER), "the older one is not leather");
        layers(s, s.at, 0, Stands.RIGHT, "with both off");

        use(s, hand(s, piece.copy()), s.at);
        pass(rack, 499);
        layers(s, s.at, 1, Stands.TOO_LITTLE, "a tick before it is right");
        pass(rack, 1);
        layers(s, s.at, 1, Stands.RIGHT, "gone on to 1200");
        pass(rack, 4801);
        layers(s, s.at, 1, Stands.TOO_MUCH, "gone on over 6000");
        final ItemStack spoilt = use(s, hand(s, ItemStack.EMPTY), s.at);
        s.check(spoilt.is(Items.STICK) && spoilt.getCount() == 2, "left too long it came off as " + spoilt);

        use(s, hand(s, of(Items.CLAY_BALL)), s.at);
        pass(rack, 599);
        s.check(use(s, hand(s, ItemStack.EMPTY), s.at).isEmpty(), "clay came off before it had set");
        layers(s, s.at, 1, Stands.TOO_LITTLE, "with unset clay");
        pass(rack, 1);
        s.check(use(s, hand(s, ItemStack.EMPTY), s.at).getCount() == 3, "set clay did not come off");
        s.ok("");
    }

    /** Nobody touches it, and it shows what became of it all the same: at its next look, and as soon as something changes beside it. */
    private static void looks(final Scene s) {
        final StackEntity rack = rack(s, s.at);
        // it is looked at once more as it comes into the world
        s.later(3, () -> {
            use(s, hand(s, of(Items.RABBIT_HIDE)), s.at);
            rack.older(1199);
            layers(s, s.at, 1, Stands.TOO_LITTLE, "before its next look");
            s.later(105, () -> {
                layers(s, s.at, 1, Stands.RIGHT, "after its next look");
                use(s, hand(s, ItemStack.EMPTY), s.at);
                use(s, hand(s, of(Items.RABBIT_HIDE)), s.at);
                rack.older(1200);
                layers(s, s.at, 1, Stands.TOO_LITTLE, "before anything changes beside it");
                s.level.setBlock(s.at.east(), Blocks.STONE.defaultBlockState(), 3);
                layers(s, s.at, 1, Stands.RIGHT, "with a stone beside it");
                s.ok("");
            });
        });
    }

    /** A heap begins on the ground, comes off by its tool alone, is gone with its last layer, and falls without its ground. */
    private static void heaps(final Scene s) {
        final Block heap = HearthBlocks.TRIAL_HEAP.get();
        final BlockPos ground = s.at.below();
        s.check(use(s, hand(s, new ItemStack(Items.STRING, 2)), ground).getCount() == 1, "no string was laid on the ground");
        layers(s, s.at, 1, Stands.RIGHT, "laid on the ground");
        use(s, hand(s, of(Items.STRING)), s.at);
        layers(s, s.at, 2, Stands.RIGHT, "laid on the heap");
        s.check(use(s, hand(s, ItemStack.EMPTY), s.at).isEmpty(), "it came off by hand");
        s.check(handler(s, s.at).extractItem(1, 1, true).isEmpty(), "a machine takes what needs a tool");
        final FakePlayer p = hand(s, of(Items.SHEARS));
        s.check(use(s, p, s.at).getDamageValue() == 1 && p.getInventory().countItem(Items.STRING) == 1, "the shears took nothing off, or are not worn by one");
        layers(s, s.at, 1, Stands.RIGHT, "after the shears");
        use(s, p, s.at);
        s.check(s.level.getBlockState(s.at).isAir() && p.getInventory().countItem(Items.STRING) == 2, "with nothing on it there is still " + s.level.getBlockState(s.at));

        final FakePlayer sneaks = hand(s, of(Items.STRING));
        sneaks.setShiftKeyDown(true);
        use(s, sneaks, ground);
        s.check(s.level.getBlockState(s.at).is(Blocks.TRIPWIRE), "sneaking, string is not what it was: " + s.level.getBlockState(s.at));
        s.level.setBlock(s.at, Blocks.AIR.defaultBlockState(), 3);
        use(s, offhand(s, of(Items.STRING)), ground, InteractionHand.OFF_HAND);
        s.check(s.level.getBlockState(s.at).is(Blocks.TRIPWIRE), "in the off hand, string is not what it was: " + s.level.getBlockState(s.at));
        s.level.setBlock(s.at, Blocks.AIR.defaultBlockState(), 3);
        sweep(s);

        Stacks.pile(s.level, s.at, heap, new ItemStack(Items.STRING, 2), false);
        s.check(use(s, in(GameType.ADVENTURE, hand(s, of(Items.STRING))), s.at).getCount() == 1, "who may not build added to it");
        use(s, in(GameType.ADVENTURE, hand(s, of(Items.SHEARS))), s.at);
        layers(s, s.at, 2, Stands.RIGHT, "after somebody who may not build");
        s.level.setBlock(s.at, Blocks.AIR.defaultBlockState(), 3);
        sweep(s);

        Stacks.pile(s.level, s.at, heap, new ItemStack(Items.STRING, 3), false);
        s.level.setBlock(ground, Blocks.AIR.defaultBlockState(), 3);
        s.check(s.level.getBlockState(s.at).isAir() && fallen(s, i -> i.is(Items.STRING)) == 3, "without ground " + fallen(s, i -> i.is(Items.STRING)) + " string(s) fell from " + s.level.getBlockState(s.at));
        s.ok("");
    }

    /** One key held down never lays back what it lifted; pressed again it does. */
    private static void held(final Scene s) {
        rack(s, s.at);
        use(s, hand(s, new ItemStack(Items.RABBIT_HIDE)), s.at);
        final FakePlayer p = hand(s, ItemStack.EMPTY);
        use(s, p, s.at);
        final int[] repeats = {0};
        // twice the time, for a server that catches up runs its ticks faster
        repeat(s, p, repeats, () -> s.later(4 * Presses.HELD, () -> {
            use(s, p, s.at);
            layers(s, s.at, 1, Stands.TOO_LITTLE, "pressed again");
            s.ok("");
        }));
    }

    private static void repeat(final Scene s, final FakePlayer p, final int[] repeats, final Runnable then) {
        s.later(4, () -> {
            s.check(use(s, p, s.at).is(Items.RABBIT_HIDE), "the key held down laid it back");
            layers(s, s.at, 0, Stands.RIGHT, "with the key held down");
            if (++repeats[0] == 3) then.run();
            else repeat(s, p, repeats, then);
        });
    }

    /**
     * Sneaking with an empty main hand takes a half-worked piece off any stack, without its tool and with the off hand full, and the
     * key held on does not place it. What is finished still wants the tool.
     */
    private static void sneaks(final Scene s) {
        files(s, Map.of(SNEAKS, SNEAKS_FILE));
        final BlockPos ground = s.at.below();
        use(s, hand(s, of(Items.WHITE_CARPET)), ground);
        pass(at(s, s.at), 50);
        use(s, hand(s, ItemStack.EMPTY), s.at);
        layers(s, s.at, 1, Stands.TOO_LITTLE, "after an empty hand that did not sneak");
        final FakePlayer p = sneaking(offhand(s, of(Items.TORCH)));
        final ItemStack piece = use(s, p, s.at).copy();
        s.check(half(piece, Items.WHITE_CARPET, "setting", 50, "time") && s.level.getBlockState(s.at).isAir(), "sneaking took off " + piece + " " + piece.getComponentsPatch() + " and left " + s.level.getBlockState(s.at));
        s.check(p.getOffhandItem().is(Items.TORCH), "the torch in the off hand was used");
        s.later(4, () -> {
            s.check(use(s, p, ground).is(Items.WHITE_CARPET) && s.level.getBlockState(s.at).isAir(), "the key held on placed what it had lifted: " + s.level.getBlockState(s.at));
            use(s, hand(s, piece), ground);
            pass(at(s, s.at), 50);
            s.check(use(s, sneaking(hand(s, ItemStack.EMPTY)), s.at).isEmpty(), "what is finished came off without the shears");
            layers(s, s.at, 1, Stands.RIGHT, "finished, after somebody who sneaked");
            s.ok("");
        });
    }

    // ---- machines ------------------------------------------------------------------------------------------------------

    /** A hopper above fills it from the bottom, and one below waits for what is finished; what comes in parts leaves its rest. */
    private static void machines(final Scene s) {
        final StackEntity rack = rack(s, s.at);
        final HopperBlockEntity above = hopper(s, s.at.above());
        final HopperBlockEntity below = hopper(s, s.at.below());
        above.setItem(0, new ItemStack(Items.RABBIT_HIDE, 3));
        final BlockPos beside = s.at.offset(2, 0, 0);
        final StackEntity clay = rack(s, beside);
        s.later(60, () -> {
            layers(s, s.at, 3, Stands.TOO_LITTLE, "under a hopper of three");
            s.check(above.isEmpty(), "the hopper above still holds " + above.getItem(0));
            s.check(below.isEmpty(), "the hopper below took " + below.getItem(0) + " half worked");
            rack.older(1200);
            s.later(60, () -> {
                layers(s, s.at, 0, Stands.RIGHT, "over a hopper, all finished");
                s.check(below.countItem(Items.LEATHER) == 3 && below.countItem(Items.RABBIT_HIDE) == 0, "the hopper below holds " + below.getItem(0) + " and " + below.getItem(1));

                final IItemHandler h = handler(s, beside);
                s.check(h.insertItem(1, new ItemStack(Items.CLAY_BALL, 2), false).getCount() == 2, "a layer was laid over nothing");
                s.check(h.insertItem(0, new ItemStack(Items.CLAY_BALL, 2), true).getCount() == 1 && clay.layers() == 0, "asking alone laid a layer");
                s.check(ItemHandlerHelper.insertItem(h, new ItemStack(Items.CLAY_BALL, 10), true).getCount() == 2, "asked for ten it does not say that eight would fit");
                s.check(h.insertItem(0, new ItemStack(Items.CLAY_BALL, 2), false).getCount() == 1, "a machine laid nothing");
                s.check(h.insertItem(0, new ItemStack(Items.CLAY_BALL, 2), false).getCount() == 2 && clay.layers() == 1, "a machine laid a second into the first slot");
                pass(clay, 600);
                s.check(h.extractItem(0, 1, true).getCount() == 1 && clay.layers() == 1 && h.getStackInSlot(0).getCount() == 3, "asking alone took something");
                s.check(h.extractItem(0, 1, false).getCount() == 1, "a machine took nothing");
                final ItemStack rest = use(s, hand(s, ItemStack.EMPTY), beside);
                s.check(rest.is(Items.BRICK) && rest.getCount() == 2 && clay.layers() == 0, "of three bricks one was taken, and left is " + rest);
                s.ok("");
            });
        });
    }

    /** A finished thing is made once, however often and by whomever it is asked for, and nobody who hears of it can lose or double it. */
    private static void made(final Scene s) {
        files(s, Map.of(MADE, MADE_FILE));
        s.afterwards(() -> listener = () -> { });
        runs = 0;
        heard = 0;
        final StackEntity rack = rack(s, s.at);
        final IItemHandler h = handler(s, s.at);
        use(s, hand(s, of(Items.CLAY_BALL)), s.at);
        pass(rack, 100);
        s.check(h.getStackInSlot(0).is(Items.BRICK) && h.getStackInSlot(0).getCount() == 2 && runs == 0 && heard == 0, "seen, it is " + h.getStackInSlot(0) + ", and " + runs + " ran");
        for (int n = 0; n < 3; n++) h.extractItem(0, 1, true);
        s.check(name(h.extractItem(0, 1, true)).equals("run 1") && runs == 1 && heard == 1, "asked for four times it was made " + runs + " time(s) and heard of " + heard);
        use(s, hand(s, of(Items.CLAY_BALL)), s.at);
        use(s, hand(s, ItemStack.EMPTY), s.at);
        rack.loadCustomOnly(rack.saveCustomOnly(s.level.registryAccess()), s.level.registryAccess());
        s.check(name(h.extractItem(0, 1, true)).equals("run 1"), "with one laid on it and off, and saved, it is made anew: " + name(h.extractItem(0, 1, true)));
        final ItemStack lifted = use(s, hand(s, ItemStack.EMPTY), s.at);
        s.check(name(lifted).equals("run 1") && lifted.getCount() == 2 && runs == 1 && heard == 1, "a hand was given " + lifted + " " + name(lifted) + " of " + runs);

        use(s, hand(s, of(Items.CLAY_BALL)), s.at);
        pass(rack, 100);
        h.extractItem(0, 1, true);
        sweep(s);
        s.level.setBlock(s.at, Blocks.AIR.defaultBlockState(), 3);
        s.check(fallen(s, i -> name(i).equals("run 2")) == 2 && runs == 2, "asked for and then broken it was made " + runs + " time(s) in all");

        final StackEntity next = rack(s, s.at);
        for (int n = 0; n < 2; n++) use(s, hand(s, of(Items.CLAY_BALL)), s.at);
        pass(next, 100);
        sweep(s);
        listener = () -> {
            throw new IllegalStateException("the row's own listener fails");
        };
        s.level.setBlock(s.at, Blocks.AIR.defaultBlockState(), 3);
        s.check(fallen(s, i -> i.is(Items.BRICK)) == 4, "with a listener that fails " + fallen(s, i -> i.is(Items.BRICK)) + " of 4 bricks fell");

        final StackEntity last = rack(s, s.at);
        use(s, hand(s, of(Items.CLAY_BALL)), s.at);
        pass(last, 100);
        sweep(s);
        listener = () -> s.level.setBlock(s.at, Blocks.AIR.defaultBlockState(), 3);
        final int inHand = use(s, hand(s, ItemStack.EMPTY), s.at).getCount();
        s.check(inHand + fallen(s, i -> i.is(Items.BRICK)) == 2, "with a listener that takes the block away there are " + inHand + " in the hand and " + fallen(s, i -> i.is(Items.BRICK)) + " on the ground");
        s.ok("");
    }

    private static String name(final ItemStack stack) {
        return stack.getHoverName().getString();
    }

    /** Whoever hears of a making may leave nothing of it, and its place is free; or more than the game writes as one stack, and none of it is lost with a save. */
    private static void alters(final Scene s) {
        Acts.files(s, Map.of(), Map.of(MADE, MADE_FILE), json -> DataResult.success(new Leaves(json)));
        final StackEntity rack = rack(s, s.at);
        final IItemHandler h = handler(s, s.at);
        for (int n = 0; n < 2; n++) use(s, hand(s, of(Items.CLAY_BALL)), s.at);
        pass(rack, 100);
        leaves = 0;
        s.check(h.extractItem(1, 1, false).isEmpty() && rack.layers() == 1, "of the layer that came to nothing there are still " + rack.layers() + " layers");
        leaves = 200;
        s.check(h.extractItem(0, 1, true).getCount() == 1, "of 200 a machine is offered " + h.extractItem(0, 1, true));
        for (final int is : new int[] { 200, 136 }) {
            rack.loadCustomOnly(rack.saveCustomOnly(s.level.registryAccess()), s.level.registryAccess());
            s.check(rack.layers() == 1 && h.getStackInSlot(0).getCount() == is, "saved with " + is + " it has " + h.getStackInSlot(0) + " after a load");
            if (is == 200) s.check(h.extractItem(0, 99, false).getCount() == 64, "a machine took more than a stack at once, or less");
        }
        final FakePlayer p = hand(s, ItemStack.EMPTY);
        use(s, p, s.at);
        s.check(p.getInventory().countItem(Items.BRICK) == 136 && rack.layers() == 0, "a hand got " + p.getInventory().countItem(Items.BRICK) + " of 136");
        s.ok("");
    }

    /** What starts over gives all or nothing, and its layer stays. */
    private static void regrows(final Scene s) {
        final StackEntity rack = rack(s, s.at);
        final IItemHandler h = handler(s, s.at);
        use(s, hand(s, of(Items.MOSS_CARPET)), s.at);
        pass(rack, 600);
        s.check(h.extractItem(0, 1, true).isEmpty() && h.extractItem(0, 1, false).isEmpty(), "a machine took one of two");
        s.check(h.extractItem(0, 64, false).getCount() == 2, "a machine that takes all got nothing");
        layers(s, s.at, 1, Stands.TOO_LITTLE, "starting over");
        pass(rack, 600);
        s.check(use(s, hand(s, ItemStack.EMPTY), s.at).getCount() == 2, "a hand got nothing the second time");
        layers(s, s.at, 1, Stands.TOO_LITTLE, "starting over again");
        s.ok("");
    }

    /** A machine without anything behind it piles up what it made, as far as it goes and only where there is room. */
    private static void piles(final Scene s) {
        final Block heap = HearthBlocks.TRIAL_HEAP.get();
        final ItemStack ten = new ItemStack(Items.STRING, 10);
        s.check(Stacks.pile(s.level, s.at, heap, ten, true).getCount() == 2 && s.level.getBlockState(s.at).isAir(), "asking alone piled something up");
        s.check(Stacks.pile(s.level, s.at, heap, ten, false).getCount() == 2 && ten.getCount() == 10, "not eight of ten were piled up");
        layers(s, s.at, 8, Stands.RIGHT, "piled up");
        s.check(Stacks.pile(s.level, s.at, heap, ten, false).getCount() == 10, "a full heap took more");
        s.check(Stacks.pile(s.level, s.at.above(), heap, ten, false).getCount() == 2, "none began on a full heap");
        s.check(Stacks.pile(s.level, s.at.below(), heap, ten, false).getCount() == 10 && s.level.getBlockState(s.at.below()).is(Blocks.STONE), "a heap began in stone");
        s.check(Stacks.pile(s.level, s.at.offset(2, 1, 0), heap, ten, false).getCount() == 10, "a heap began in the air");
        s.check(Stacks.pile(s.level, s.at.offset(2, 0, 0), heap, new ItemStack(Items.DIRT), false).getCount() == 1, "dirt was piled up");
        s.check(Stacks.pile(s.level, s.at.offset(2, 0, 0), HearthBlocks.TRIAL_RACK.get(), new ItemStack(Items.RABBIT_HIDE), false).getCount() == 1, "a rack came from nothing");
        final BlockPos snowed = s.at.offset(2, 0, 2);
        s.level.setBlock(snowed, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 5), 3);
        s.check(Stacks.pile(s.level, snowed, heap, ten, false).getCount() == 10 && s.level.getBlockState(snowed).is(Blocks.SNOW), "a heap began in deep snow");
        s.level.setBlock(snowed, Blocks.SNOW.defaultBlockState(), 3);
        s.check(Stacks.pile(s.level, snowed, heap, ten, false).getCount() == 2, "none began on a dusting of snow");
        amidst(s, heap, ten);
        s.ok("");
    }

    /** Piled up by an item that is placing a block of its own: that one stays the game's to ask about. */
    private static void amidst(final Scene s, final Block heap, final ItemStack ten) {
        final BlockSnapshot own = BlockSnapshot.create(s.level.dimension(), s.level, s.at.offset(-2, 0, 0));
        s.level.captureBlockSnapshots = true;
        s.level.capturedBlockSnapshots.add(own);
        try {
            s.check(Stacks.pile(s.level, s.at.offset(-2, 0, 2), heap, ten, false).getCount() == 2, "none began while a block was being placed");
            s.check(s.level.captureBlockSnapshots && !s.level.capturedBlockSnapshots.isEmpty() && s.level.capturedBlockSnapshots.getFirst() == own, "the block being placed was forgotten");
        } finally {
            s.level.captureBlockSnapshots = false;
            s.level.capturedBlockSnapshots.clear();
        }
    }

    // ---- what else can happen to it ------------------------------------------------------------------------------------

    /** Taken away by anything, each layer falls as it stands, what could not be lifted yet too. */
    private static void falls(final Scene s) {
        final StackEntity rack = rack(s, s.at);
        use(s, hand(s, of(Items.RABBIT_HIDE)), s.at);
        rack.older(1000);
        use(s, hand(s, of(Items.CLAY_BALL)), s.at);
        use(s, hand(s, of(Items.RABBIT_HIDE)), s.at);
        rack.older(300);
        sweep(s);
        s.level.setBlock(s.at, Blocks.AIR.defaultBlockState(), 3);
        s.check(fallen(s, i -> i.is(Items.LEATHER)) == 1, "the finished one did not fall as leather");
        s.check(fallen(s, i -> half(i, Items.RABBIT_HIDE, "curing", 300, "dryness")) == 1, "the half-worked one did not fall as it was");
        s.check(fallen(s, i -> half(i, Items.CLAY_BALL, "setting", 300, "time")) == 1, "the clay that had not set is lost");
        s.check(fallen(s, i -> true) == 3, "more fell than lay there");

        final BlockPos other = s.at.north(2);
        final BlockPos reads = other.east(2);
        s.level.setBlock(other.east(), Blocks.STONE.defaultBlockState(), 3);
        s.level.setBlock(reads, Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.WEST), 3);
        rack(s, other);
        use(s, hand(s, of(Items.RABBIT_HIDE)), other);
        s.later(5, () -> {
            s.check(signal(s, reads) == 1, "behind a stone a comparator reads " + signal(s, reads) + " of one layer");
            s.level.setBlock(other, Blocks.AIR.defaultBlockState(), 3);
            s.later(5, () -> {
                s.check(signal(s, reads) == 0, "behind a stone a comparator still reads " + signal(s, reads) + " with the stack gone");
                s.ok("");
            });
        });
    }

    private static int signal(final Scene s, final BlockPos pos) {
        return s.level.getBlockEntity(pos) instanceof ComparatorBlockEntity c ? c.getOutputSignal() : -1;
    }

    /** Where somebody guards the place, no hand and no machine moves anything, and what lies there is still to be seen. */
    private static void shut(final Scene s) {
        final StackEntity rack = rack(s, s.at);
        use(s, hand(s, of(Items.RABBIT_HIDE)), s.at);
        pass(rack, 1200);
        final BlockPos grass = s.at.offset(2, 0, 0);
        s.level.setBlock(grass, Blocks.SHORT_GRASS.defaultBlockState(), 2);
        final IItemHandler h = handler(s, s.at);
        Acts.shut(s, s.at, null);
        s.check(use(s, hand(s, ItemStack.EMPTY), s.at).isEmpty(), "a hand took it");
        s.check(use(s, hand(s, of(Items.RABBIT_HIDE)), s.at).getCount() == 1, "a hand laid something");
        s.check(h.extractItem(0, 1, true).isEmpty() && h.extractItem(0, 1, false).isEmpty(), "a machine took it");
        s.check(h.insertItem(1, of(Items.RABBIT_HIDE), false).getCount() == 1, "a machine laid something");
        s.check(h.getStackInSlot(0).is(Items.LEATHER), "a machine sees nothing");
        layers(s, s.at, 1, Stands.RIGHT, "shut");
        // each door on its own: the stack's question, and then the game's own event for a block that is placed
        Acts.shut(s, grass, TouchKind.INSERT);
        s.check(use(s, hand(s, of(Items.STRING)), grass).getCount() == 1 && s.level.getBlockState(grass).is(Blocks.SHORT_GRASS), "a heap began where nothing may be placed: " + s.level.getBlockState(grass));
        s.check(Stacks.pile(s.level, grass, HearthBlocks.TRIAL_HEAP.get(), of(Items.STRING), false).getCount() == 1 && s.level.getBlockState(grass).is(Blocks.SHORT_GRASS), "a machine began a heap where nothing may be placed");
        s.level.setBlock(grass.below(), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
        DoublePlantBlock.placeAt(s.level, Blocks.TALL_GRASS.defaultBlockState(), grass, 2);
        Acts.shut(s, grass, TouchKind.PLACE);
        s.check(use(s, hand(s, of(Items.STRING)), grass).getCount() == 1 && s.level.getBlockState(grass).is(Blocks.TALL_GRASS) && s.level.getBlockState(grass.above()).is(Blocks.TALL_GRASS),
                "a refused heap left " + s.level.getBlockState(grass) + " under " + s.level.getBlockState(grass.above()));
        Acts.open();
        s.check(use(s, hand(s, ItemStack.EMPTY), s.at).is(Items.LEATHER), "open again it still gives nothing");
        s.ok("");
    }

    /** Without its files a stack takes nothing more, and gives back what lies there with its work on it. */
    private static void gone(final Scene s) {
        final StackEntity rack = rack(s, s.at);
        use(s, hand(s, of(Items.RABBIT_HIDE)), s.at);
        pass(rack, 700);
        files(s, Map.of());
        s.check(use(s, hand(s, of(Items.RABBIT_HIDE)), s.at).getCount() == 1, "it took another");
        s.check(handler(s, s.at).extractItem(0, 1, true).isEmpty(), "a machine took it");
        final ItemStack piece = use(s, hand(s, ItemStack.EMPTY), s.at);
        s.check(half(piece, Items.RABBIT_HIDE, "curing", 700, "dryness"), "it came off as " + piece + " " + piece.getComponentsPatch());
        s.ok("");
    }

    /**
     * Its chunk really gone for a while, all of that time has passed as soon as it is back; and what waits while nobody is there
     * has all the time that somebody was, though nothing had marked the chunk since it was last saved.
     */
    private static void unloads(final Scene s) {
        final BlockPos far = s.at.offset(480, 0, 480);
        s.level.setChunkForced(far.getX() >> 4, far.getZ() >> 4, true);
        s.until(200, () -> s.level.hasChunk(far.getX() >> 4, far.getZ() >> 4), "the far chunk", () -> {
            rack(s, far);
            use(s, hand(s, of(Items.RABBIT_HIDE)), far);
            use(s, hand(s, of(Items.MOSS_CARPET)), far);
            final long laid = s.level.getGameTime();
            watched(s, far, () -> away(s, far, laid));
        });
    }

    /** Goes on once the chunk was saved and the stack was then looked at for a while without a change. */
    private static void watched(final Scene s, final BlockPos pos, final Runnable then) {
        s.until(1200, () -> !s.level.getChunkAt(pos).isUnsaved(), "the chunk to be saved", () -> s.later(400, () -> {
            s.check(!s.level.getChunkAt(pos).isUnsaved(), "something marked the chunk, so this shows nothing");
            then.run();
        }));
    }

    private static void away(final Scene s, final BlockPos far, final long laid) {
        final long left = s.level.getGameTime();
        s.level.setChunkForced(far.getX() >> 4, far.getZ() >> 4, false);
        s.until(1200, () -> !s.level.hasChunk(far.getX() >> 4, far.getZ() >> 4), "the far chunk to go", () -> s.later(300, () -> {
            s.check(!s.level.hasChunk(far.getX() >> 4, far.getZ() >> 4), "the far chunk came back by itself");
            final long back = s.level.getGameTime();
            s.level.setChunkForced(far.getX() >> 4, far.getZ() >> 4, true);
            s.afterwards(() -> s.level.setChunkForced(far.getX() >> 4, far.getZ() >> 4, false));
            s.until(200, () -> s.level.hasChunk(far.getX() >> 4, far.getZ() >> 4), "the far chunk again", () -> s.later(2, () -> {
                s.check(at(s, far).parts().there(), "back again, nothing can be sent to it");
                final long dry = at(s, far).work(0).orElseThrow().dose("dryness") / 1000;
                s.check(dry >= back - laid && dry <= s.level.getGameTime() - laid, "back after " + (back - laid) + " ticks it is dry for " + dry);
                // the last look before it went was up to 100 ticks old, and it stood there a little longer than it was wanted
                final long grown = at(s, far).work(1).orElseThrow().dose("time") / 1000;
                s.check(grown >= left - laid - 105 && grown < back - laid - 200, "watched for " + (left - laid) + " ticks and gone for " + (back - left) + ", what waits has " + grown);
                s.ok(back - left + " ticks away");
            }));
        }));
    }

    // ---- a restart: the second row runs on the same world, started again -------------------------------------------------

    /** A place of their own, far from the others: each row's floor is where its name stands in the list. */
    private static BlockPos kept(final Scene s) {
        return Scene.place(s.level, 200);
    }

    private static void before(final Scene s) {
        final BlockPos pos = kept(s);
        s.level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        final StackEntity rack = rack(s, pos);
        final ItemStack named = of(Items.RABBIT_HIDE);
        named.set(DataComponents.CUSTOM_NAME, Component.literal(String.valueOf(s.level.getGameTime())));
        use(s, hand(s, of(Items.CLAY_BALL)), pos);
        use(s, hand(s, of(Items.MOSS_CARPET)), pos);
        use(s, hand(s, named), pos);
        layers(s, pos, 3, Stands.TOO_LITTLE, "before the restart");
        watched(s, pos, () -> s.ok(rack.layers() + " layers"));
    }

    private static void after(final Scene s) {
        final BlockPos pos = kept(s);
        at(s, pos).look();
        final ItemStack piece = use(s, hand(s, ItemStack.EMPTY), pos);
        final long since = s.level.getGameTime() - Long.parseLong(piece.getHoverName().getString());
        s.check(half(piece, Items.RABBIT_HIDE, "curing", since, "dryness"), "after " + since + " ticks and a restart the top is " + piece + " " + piece.getComponentsPatch());
        s.check(at(s, pos).layers() == 2 && at(s, pos).work(0).orElseThrow().dose("time") == since * 1000, "the lowest layer is not what it was");
        s.check(at(s, pos).work(1).orElseThrow().dose("time") == since * 1000, "of " + since + " ticks watched, what waits has " + at(s, pos).work(1).orElseThrow().dose("time") / 1000);
        s.ok(since + " ticks");
    }

    // ---- for hands alone -----------------------------------------------------------------------------------------------

    /** Rack and heap with files that let machines work there, or keep them out. */
    private static void let(final Scene s, final boolean machines) {
        final String station = "{ \"format\": 1, \"machines\": " + machines + " }";
        Acts.files(s, Map.of(ResourceLocation.fromNamespaceAndPath("handandhearth", "trial_rack"), station, ResourceLocation.fromNamespaceAndPath("handandhearth", "trial_heap"), station),
                Map.of(SHUNS, SHUNS_FILE), json -> DataResult.error(() -> "no outcomes here"));
    }

    /** Where the file keeps machines out no hopper, pipe or deployer moves anything and none begins a heap, while a hand works as ever; once the file lets them they work at once. */
    private static void shuns(final Scene s) {
        let(s, false);
        final StackEntity rack = rack(s, s.at);
        final IItemHandler h = handler(s, s.at);
        s.check(use(s, hand(s, of(Items.STRING)), s.at).getCount() == 1 && h.insertItem(0, of(Items.STRING), false).getCount() == 1 && rack.layers() == 0, "a machine laid something");
        s.check(!h.isItemValid(0, of(Items.STRING)), "a machine is told that string goes there");
        s.check(use(s, person(s, of(Items.STRING)), s.at).isEmpty() && rack.layers() == 1, "a hand laid nothing");
        pass(rack, 100);
        s.check(use(s, hand(s, ItemStack.EMPTY), s.at).isEmpty() && h.extractItem(0, 1, false).isEmpty() && rack.layers() == 1, "a machine took something");
        s.check(h.getStackInSlot(0).is(Items.BRICK), "a machine that only looks sees " + h.getStackInSlot(0));
        s.check(use(s, person(s, ItemStack.EMPTY), s.at).is(Items.BRICK) && rack.layers() == 0, "a hand took nothing");

        final Block heap = HearthBlocks.TRIAL_HEAP.get();
        final BlockPos ground = s.at.offset(2, 0, 0);
        s.check(Stacks.pile(s.level, ground, heap, of(Items.STRING), false).getCount() == 1 && s.level.getBlockState(ground).isAir(), "a machine piled a heap up");
        s.check(use(s, hand(s, of(Items.STRING)), ground.below()).isEmpty() && s.level.getBlockState(ground).is(Blocks.TRIPWIRE), "a machine's string is not a tripwire but " + s.level.getBlockState(ground));
        s.level.setBlock(ground, Blocks.AIR.defaultBlockState(), 3);
        s.check(use(s, person(s, of(Items.STRING)), ground.below()).isEmpty(), "a hand began no heap");
        layers(s, ground, 1, Stands.TOO_LITTLE, "begun by hand");
        s.check(Stacks.pile(s.level, ground, heap, of(Items.STRING), false).getCount() == 1 && use(s, hand(s, of(Items.STRING)), ground).getCount() == 1, "a machine added to a heap");

        final HopperBlockEntity above = hopper(s, s.at.above());
        above.setItem(0, new ItemStack(Items.STRING, 2));
        s.later(60, () -> {
            s.check(above.getItem(0).getCount() == 2 && rack.layers() == 0, "a hopper laid something: " + rack.layers());
            let(s, true);
            s.until(60, () -> above.isEmpty() && rack.layers() == 2, "a hopper that is let in again", () -> s.ok(""));
        });
    }
}
