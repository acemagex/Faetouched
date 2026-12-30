package dev.acemagex.handandhearth.vessel;

import static dev.acemagex.handandhearth.test.Acts.fallen;
import static dev.acemagex.handandhearth.test.Acts.half;
import static dev.acemagex.handandhearth.test.Acts.hand;
import static dev.acemagex.handandhearth.test.Acts.handler;
import static dev.acemagex.handandhearth.test.Acts.hopper;
import static dev.acemagex.handandhearth.test.Acts.of;
import static dev.acemagex.handandhearth.test.Acts.pass;
import static dev.acemagex.handandhearth.test.Acts.person;
import static dev.acemagex.handandhearth.test.Acts.sneaking;
import static dev.acemagex.handandhearth.test.Acts.sweep;
import static dev.acemagex.handandhearth.test.Acts.use;

import com.google.gson.JsonElement;
import com.mojang.serialization.DataResult;
import dev.acemagex.handandhearth.HearthBlocks;
import dev.acemagex.handandhearth.host.HostEntity.Store;
import dev.acemagex.handandhearth.host.Pieces;
import dev.acemagex.handandhearth.host.SlotsParts;
import dev.acemagex.handandhearth.rules.Work;
import dev.acemagex.handandhearth.stack.StackEntity;
import dev.acemagex.handandhearth.test.Acts;
import dev.acemagex.handandhearth.test.Can;
import dev.acemagex.handandhearth.test.Scene;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.helve.api.HelveApi;
import dev.acemagex.helve.api.Look;
import dev.acemagex.helve.api.Offer;
import dev.acemagex.helve.api.Places;
import dev.acemagex.helve.api.SurfaceHandle;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.api.Use;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;

/** The vessel's server rows (docs/testing.md). Under Heddle's test switch only. A row asks it what Helve would, in Helve's order. */
public final class VesselRows {

    /** A brick that turns into a brick, and what is run with it. */
    private static final ResourceLocation TURNS = ResourceLocation.fromNamespaceAndPath("handandhearth", "test_turning");
    private static final String TURNS_FILE = """
            { "format": 1, "at": ["handandhearth:trial_vessel"], "takes": { "items": [{ "item": "minecraft:brick" }], "most": 4 },
              "stages": [{ "name": "on", "doses": [{ "name": "time", "gains": 1, "right": { "min": 10 } }], "lift": { "right": { "item": "minecraft:brick", "run": { "type": "test" } } } }] }""";
    /** How often it was run, and how many more it makes of each stack. */
    private static int runs;
    private static int more;
    /** A bucket of water that turns into brine by itself, or into a thing that is only good if both its doses are. */
    private static final ResourceLocation STEEPS = ResourceLocation.fromNamespaceAndPath("handandhearth", "test_steeping");
    private static final String STEEPS_FILE = """
            { "format": 1, "at": ["handandhearth:trial_vessel"], "takes": { "fluid": { "fluid": "minecraft:water", "amount": 1000 }, "most": 4 },
              "stages": [{ "name": "steeping", "doses": [{ "name": "time", "gains": 1, "right": { "min": 100 } }], "lift": { "right": { "fluid": { "fluid": "minecraft:lava", "amount": 1000 }, "run": { "type": "test" } } } }] }""";
    /** Two doses, each spoilt over 100. */
    private static final ResourceLocation SPOILS = ResourceLocation.fromNamespaceAndPath("handandhearth", "test_spoiling");
    private static final String SPOILS_FILE = """
            { "format": 1, "at": ["handandhearth:trial_vessel"], "takes": { "items": [{ "item": "minecraft:brick" }], "most": 4 },
              "stages": [{ "name": "on", "doses": [{ "name": "one", "gains": 1, "right": { "min": 10, "max": 100 }, "most": 400 }, { "name": "two", "gains": 1, "right": { "min": 10, "max": 100 }, "most": 400 }] }] }""";
    /** A brick that is a pot after 100 ticks, and a bucket of water that is lava: things and a fluid by turns, over a fire of sticks. */
    private static final String SHUNS_STATION = """
            { "format": 1, "machines": %s, "pools": { "fuel": { "holds": 10, "fills": [{ "item": "minecraft:stick", "gives": 1 }] } } }""";
    private static final String SHUNS_THING = """
            { "format": 1, "at": ["handandhearth:trial_vessel"], "takes": { "items": [{ "item": "minecraft:brick" }] },
              "stages": [{ "name": "on", "doses": [{ "name": "time", "gains": 1, "right": { "min": 100 } }], "lift": { "right": { "item": "minecraft:flower_pot" } } }] }""";
    private static final String SHUNS_FLUID = """
            { "format": 1, "at": ["handandhearth:trial_vessel"], "takes": { "fluid": { "fluid": "minecraft:water", "amount": 1000 } },
              "stages": [{ "name": "on", "doses": [{ "name": "time", "gains": 1, "right": { "min": 100 } }], "lift": { "right": { "fluid": { "fluid": "minecraft:lava", "amount": 1000 } } } }] }""";
    /** A brick that gives off water as if it were a gas, and is spoilt if that stays; nothing takes it out. Between two looks, 100 ticks, 500 more gather; it says that it cannot get out from 1500. */
    private static final ResourceLocation AIRS = ResourceLocation.fromNamespaceAndPath("handandhearth", "row_airs");
    private static final String AIRS_FILE = """
            { "format": 1, "at": ["handandhearth:trial_vessel"], "takes": { "items": [{ "item": "minecraft:brick" }], "fluid": { "fluid": "minecraft:water", "amount": 1000, "once": true }, "most": 4 },
              "stages": [{ "name": "on", "doses": [{ "name": "gas", "gains": 5, "gives_off": "minecraft:water", "right": { "max": 3000 } }],
                  "goes": { "too_much": "foul" }, "lift": { "right": "refused" }, "falls": [{ "item": "minecraft:flower_pot", "count": 2 }] },
                { "name": "foul", "lift": { "right": "refused" }, "falls": [{ "item": "minecraft:clay_ball" }] }] }""";
    /** A brick on a rack that cannot be taken yet, and what is left of it. */
    private static final ResourceLocation LOCKED = ResourceLocation.fromNamespaceAndPath("handandhearth", "row_locked");
    private static final String LOCKED_FILE = """
            { "format": 1, "at": ["handandhearth:trial_rack"], "takes": "minecraft:brick",
              "stages": [{ "name": "on", "doses": [{ "name": "age", "gains": 1, "right": { "min": 9000 } }], "lift": { "too_little": "refused" }, "falls": [{ "item": "minecraft:flower_pot" }] }] }""";
    /** What else is done as one of them is made. */
    private static Consumer<Outputs> heard = out -> { };
    /** From cold to as hot as fuel gets it. */
    private static final int HEATS = 200;

    private record Grows(JsonElement source) implements Outcome {
        @Override
        public void apply(final RuleContext context, final Outputs out) {
            runs++;
            out.items().forEach(i -> i.grow(more));
            heard.accept(out);
        }
    }

    private VesselRows() {
    }

    public static void all(final Map<String, Consumer<Scene>> rows) {
        rows.put("mixes", VesselRows::mixes);
        rows.put("thins", VesselRows::thins);
        rows.put("changes", VesselRows::changes);
        rows.put("recalls", VesselRows::recalls);
        rows.put("covers", VesselRows::covers);
        rows.put("brews", VesselRows::brews);
        rows.put("pours", VesselRows::pours);
        rows.put("tends", VesselRows::tends);
        rows.put("spills", VesselRows::spills);
        rows.put("passes", VesselRows::passes);
        rows.put("keeps", VesselRows::keeps);
        rows.put("bars", VesselRows::bars);
        rows.put("steeps", VesselRows::steeps);
        rows.put("spoils", VesselRows::spoils);
        rows.put("empties", VesselRows::empties);
        rows.put("cans", VesselRows::cans);
    }

    /** After every older row, whose places stay where they were. */
    public static void more(final Map<String, Consumer<Scene>> rows) {
        rows.put("stores", VesselRows::stores);
    }

    /** After those of the scripts too. */
    public static void last(final Map<String, Consumer<Scene>> rows) {
        rows.put("shuns-vessel", VesselRows::shuns);
        rows.put("bathes", VesselRows::bathes);
        rows.put("airs", VesselRows::airs);
        rows.put("ruins", VesselRows::ruins);
    }

    // ---- the place -----------------------------------------------------------------------------------------------------

    /** Goes on once an empty vessel is in the world and its parts are Helve's. */
    private static void vessel(final Scene s, final Consumer<VesselEntity> then) {
        s.level.setBlock(s.at, Blocks.AIR.defaultBlockState(), 3);
        s.level.setBlock(s.at, HearthBlocks.TRIAL_VESSEL.get().defaultBlockState().setValue(VesselBlock.FACING, Direction.SOUTH), 3);
        s.later(3, () -> {
            s.check(s.level.getBlockEntity(s.at) instanceof VesselEntity, "no vessel stands there but " + s.level.getBlockState(s.at));
            then.accept((VesselEntity) s.level.getBlockEntity(s.at));
        });
    }

    /** The same over a fire that has made it as hot as it gets. */
    private static void hot(final Scene s, final Consumer<VesselEntity> then) {
        vessel(s, here -> {
            s.check(here.feed(0, new ItemStack(Items.COAL, 5), false).isEmpty(), "no fuel went in");
            pass(here, HEATS);
            then.accept(here);
        });
    }

    private static SurfaceId id(final VesselEntity here) {
        return new SurfaceId(VesselEntity.ASKER, here.getBlockPos());
    }

    /** A press on a part as Helve hands it over; what is in the hand after it. */
    private static ItemStack press(final VesselEntity here, final ServerPlayer p, final String part) {
        final Use use = new Use(p, id(here), part, Use.Phase.PRESS);
        here.parts().beforeUse(use);
        if (here.parts().mayUse(use).yes()) here.parts().used(use);
        here.parts().used(use.at(Use.Phase.END));
        return p.getMainHandItem();
    }

    private static ItemStack press(final VesselEntity here, final ServerPlayer p) {
        return press(here, p, VesselParts.BATCH);
    }

    /** Puts so many in at once, where a row is about something else. */
    private static void add(final Scene s, final VesselEntity here, final Item item, final int count) {
        final ItemStack stack = new ItemStack(item, count);
        s.check(here.fits(stack, true) == count, "only " + here.fits(stack, true) + " of " + stack + " fit");
        here.add(stack, count);
    }

    private static void water(final Scene s, final VesselEntity here, final int amount) {
        final FluidStack stack = new FluidStack(Fluids.WATER, amount);
        s.check(here.pours(stack, true) == amount, "only " + here.pours(stack, true) + " of " + amount + " water go in");
        here.pour(stack, amount);
    }

    /** Four potatoes in a bucket of water: a batch of the trial's simmering. */
    private static void potatoes(final Scene s, final VesselEntity here) {
        add(s, here, Items.POTATO, 4);
        water(s, here, 1000);
    }

    private static IFluidHandler pipe(final Scene s) {
        final IFluidHandler f = s.level.getCapability(Capabilities.FluidHandler.BLOCK, s.at, null);
        s.check(f != null, "pipes find nothing there");
        return f;
    }

    private static void works(final Scene s, final VesselEntity here, final String when, final String process, final int times, final String dose, final long is) {
        final Work w = here.work(0).orElse(null);
        s.check(w != null && w.process().equals("handandhearth:" + process) && here.times() == times && w.dose(dose) == is * 1000, when + " there is " + w + ", " + here.times() + " times over, not " + process + " " + times + " times with " + is + " " + dose);
    }

    private static void rests(final Scene s, final VesselEntity here, final String when) {
        s.check(here.work(0).isEmpty(), when + " it is at work on " + here.work(0));
    }

    private static void holds(final Scene s, final VesselEntity here, final String when, final Item item, final int count, final int poured) {
        s.check((count == 0 ? here.thing(0).isEmpty() : here.thing(0).is(item) && here.thing(0).getCount() == count) && here.poured().getAmount() == poured,
                when + " it holds " + here.thing(0) + " and " + here.poured() + ", not " + count + " " + item + " and " + poured);
    }

    private static String key(final Component line) {
        return line.getContents() instanceof final TranslatableContents t ? t.getKey() : line.getString();
    }

    // ---- by hand -------------------------------------------------------------------------------------------------------

    /** One goes in with each click, at the mouth or on the block; the work begins once all of it is just what a process takes, and is off again when it is not. */
    private static void mixes(final Scene s) {
        vessel(s, here -> {
            s.check(here.parts().there() && HelveApi.surfaces().get(s.level, id(here)).isPresent(), "its parts are not in the world");
            s.check(here.parts().look(hand(s, of(Items.POTATO)), VesselParts.BATCH).ghost().is(Items.POTATO) && here.parts().look(hand(s, of(Items.DIRT)), VesselParts.BATCH).ghost().isEmpty(), "at an empty one no potato is shown, or dirt is");
            s.check(press(here, hand(s, new ItemStack(Items.POTATO, 2))).getCount() == 1, "no potato went in");
            for (int n = 0; n < 2; n++) press(here, hand(s, of(Items.POTATO)));
            s.check(press(here, hand(s, of(Items.WATER_BUCKET))).is(Items.BUCKET), "no water went in");
            holds(s, here, "after three and a bucket", Items.POTATO, 3, 1000);
            rests(s, here, "with a potato short");
            s.check(press(here, hand(s, of(Items.DIRT))).getCount() == 1, "dirt went in");
            press(here, hand(s, of(Items.POTATO)));
            works(s, here, "with four in a bucket of water", "trial_simmer", 4, "time", 0);
            final Look look = here.parts().look(hand(s, ItemStack.EMPTY), VesselParts.BATCH);
            s.check(look.words().size() == 2 && key(look.words().get(0)).equals("handandhearth.vessel.and") && key(look.words().get(1)).equals("handandhearth.telling.stands.too_little"), "cold, it says " + look.words());
            s.check(s.level.getBlockState(s.at).getAnalogOutputSignal(s.level, s.at) == 4 && s.level.getBlockState(s.at).getValue(VesselBlock.FILL) == 1, "a quarter full a comparator reads " + s.level.getBlockState(s.at).getAnalogOutputSignal(s.level, s.at));
            s.check(use(s, hand(s, of(Items.POTATO)), s.at).isEmpty(), "on the block no potato went in");
            rests(s, here, "with a potato too many");
            final ItemStack out = use(s, hand(s, ItemStack.EMPTY), s.at);
            s.check(out.is(Items.POTATO) && out.getCount() == 5 && !out.has(Pieces.WORK.get()), "a hand took " + out + " " + out.getComponentsPatch());
            holds(s, here, "with the potatoes out", Items.POTATO, 0, 1000);
            s.check(press(here, hand(s, ItemStack.EMPTY)).isEmpty(), "a hand took water");
            s.ok("");
        });
    }

    /** What is added while the work is young thins what was done; once it is well on, nothing goes in. */
    private static void thins(final Scene s) {
        hot(s, here -> {
            potatoes(s, here);
            pass(here, 100);
            works(s, here, "after 100 ticks", "trial_simmer", 4, "cooked", 50);
            press(here, hand(s, of(Items.POTATO)));
            rests(s, here, "with a potato too many");
            pass(here, 100);
            add(s, here, Items.POTATO, 3);
            water(s, here, 1000);
            works(s, here, "with four more", "trial_simmer", 8, "cooked", 25);
            pass(here, 2400);
            works(s, here, "in the end", "trial_simmer", 8, "cooked", 1225);
            s.check(press(here, hand(s, of(Items.POTATO))).getCount() == 1 && press(here, hand(s, of(Items.WATER_BUCKET))).is(Items.WATER_BUCKET), "a raw potato or cold water went to those that are done");
            holds(s, here, "in the end", Items.POTATO, 8, 2000);
            s.ok("");
        });
    }

    /** What hardly began gives way when something is added that makes another batch of it; what cannot be taken yet stays. */
    private static void changes(final Scene s) {
        hot(s, here -> {
            potatoes(s, here);
            pass(here, 100);
            add(s, here, Items.CARROT, 8);
            works(s, here, "with carrots", "trial_stewing", 4, "cooked", 0);
            pass(here, 100);
            works(s, here, "100 ticks on", "trial_stewing", 4, "cooked", 100);
            s.check(press(here, hand(s, ItemStack.EMPTY)).isEmpty() && here.thing(1).getCount() == 8, "something came out of a stew that is not done");
            pass(here, 1100);
            s.check(press(here, hand(s, ItemStack.EMPTY)).is(Items.RABBIT_STEW), "no stew came out");
            s.check(here.thing(0).is(Items.RABBIT_STEW) && here.thing(2).is(Items.RABBIT_STEW) && here.thing(3).isEmpty() && here.poured().isEmpty(), "with one of four out it holds " + here.thing(0) + ", " + here.thing(3) + " and " + here.poured());
            s.ok("");
        });
    }

    /** Half-worked pieces come out with what was done to them, by the gesture too, and go on from there; beside new ones they are thinned. */
    private static void recalls(final Scene s) {
        hot(s, here -> {
            potatoes(s, here);
            pass(here, 100);
            final ItemStack out = use(s, sneaking(hand(s, ItemStack.EMPTY)), s.at);
            s.check(half(out, Items.POTATO, "raw", 50, "cooked") && out.getCount() == 4, "half worked they came out as " + out + " " + out.getComponentsPatch());
            rests(s, here, "without them");
            pass(here, 100);
            s.check(press(here, hand(s, out.copy())).getCount() == 3, "a piece did not go back in");
            here.add(out, 3);
            works(s, here, "with them back", "trial_simmer", 4, "cooked", 50);
            here.take(null);
            here.add(out, 2);
            add(s, here, Items.POTATO, 2);
            works(s, here, "two of them with two new ones", "trial_simmer", 4, "cooked", 25);
            s.ok("");
        });
    }

    /** Under the lid nothing goes in or out but fuel; what its stage reads of the lid counts from that very tick. */
    private static void covers(final Scene s) {
        hot(s, here -> {
            potatoes(s, here);
            pass(here, 100);
            press(here, hand(s, ItemStack.EMPTY), VesselParts.LID);
            s.check(!here.open() && s.level.getBlockState(s.at).getValue(VesselBlock.LID), "the lid did not go on");
            works(s, here, "just shut", "trial_simmer", 4, "cooked", 50);
            pass(here, 100);
            works(s, here, "100 ticks under the lid", "trial_simmer", 4, "cooked", 150);
            s.check(press(here, hand(s, of(Items.POTATO))).getCount() == 1 && use(s, hand(s, of(Items.POTATO)), s.at).getCount() == 1 && press(here, hand(s, ItemStack.EMPTY)).isEmpty(), "a hand reached in through the lid");
            s.check(handler(s, s.at).insertItem(0, of(Items.POTATO), false).getCount() == 1 && pipe(s).fill(new FluidStack(Fluids.WATER, 250), FluidAction.EXECUTE) == 0, "a machine reached in through the lid");
            final long fuel = here.in("fuel");
            s.check(press(here, hand(s, of(Items.STICK)), VesselParts.LID).isEmpty() && here.in("fuel") == fuel + 100_000 && !here.open(), "a stick on the lid filled the fire from " + fuel + " to " + here.in("fuel") + ", open " + here.open());
            s.check(handler(s, s.at).insertItem(VesselEntity.STACKS, of(Items.STICK), false).isEmpty(), "a machine cannot reach the fire of a shut one");
            pass(here, 1200);
            s.check(handler(s, s.at).extractItem(0, 1, false).isEmpty(), "a machine took what is done from under the lid");
            press(here, hand(s, of(Items.DIRT)), VesselParts.LID);
            s.check(here.open() && press(here, hand(s, ItemStack.EMPTY)).is(Items.BAKED_POTATO), "opened again it gives nothing");
            s.ok("");
        });
    }

    /** Whoever asks a vessel for its fire and its heat has them as they are now, though nobody has looked at it since. */
    private static void stores(final Scene s) {
        vessel(s, here -> {
            s.check(here.stores().equals(List.of(new Store("fuel", 0, 8_000_000), new Store("heat", 20_000, 0))), "cold it has " + here.stores());
            press(here, hand(s, of(Items.STICK)));
            final long lit = s.level.getGameTime();
            s.later(25, () -> {
                final long gone = s.level.getGameTime() - lit;
                s.check(here.stores().equals(List.of(new Store("fuel", 100_000 - 1_000 * gone, 8_000_000), new Store("heat", 20_000 + 500 * gone, 0))), gone + " ticks after a stick it has " + here.stores());
                s.ok("");
            });
        });
    }

    // ---- what is made --------------------------------------------------------------------------------------------------

    /** What it makes is made once, for whoever asks first; nothing begins on it until something is added, and what is more than it holds is the taker's. */
    private static void brews(final Scene s) {
        Acts.files(s, Map.of(), Map.of(TURNS, TURNS_FILE), json -> DataResult.success(new Grows(json)));
        s.afterwards(() -> more = 0);
        runs = 0;
        more = 0;
        vessel(s, here -> {
            final IItemHandler h = handler(s, s.at);
            add(s, here, Items.BRICK, 3);
            s.check(h.extractItem(0, 1, true).isEmpty(), "what is not done is offered");
            pass(here, 10);
            s.check(h.getStackInSlot(0).getCount() == 3 && runs == 0, "seen, it is " + h.getStackInSlot(0) + ", and " + runs + " ran");
            for (int n = 0; n < 3; n++) h.extractItem(0, 1, true);
            here.loadCustomOnly(here.saveCustomOnly(s.level.registryAccess()), s.level.registryAccess());
            s.check(h.extractItem(0, 1, true).getCount() == 1 && runs == 1, "asked for four times, and saved, it was made " + runs + " time(s)");
            s.check(h.extractItem(0, 1, false).is(Items.BRICK) && here.thing(0).getCount() == 2 && runs == 1, "with one taken it holds " + here.thing(0) + " and was made " + runs + " time(s)");
            pass(here, 10);
            rests(s, here, "with only what it made");
            press(here, hand(s, of(Items.BRICK)));
            s.check(here.work(0).isPresent() && here.times() == 3, "with one added it holds " + here.thing(0) + " and works on " + here.work(0));

            pass(here, 10);
            more = 10 * 64 - 3;
            final FakePlayer p = hand(s, ItemStack.EMPTY);
            press(here, p);
            int in = 0;
            for (int k = 0; k < VesselEntity.STACKS; k++) in += here.thing(k).getCount();
            s.check(in == 7 * 64 && p.getInventory().countItem(Items.BRICK) == 3 * 64, "of ten stacks it holds " + in + " and the player got " + p.getInventory().countItem(Items.BRICK));
            s.ok("");
        });
    }

    /** A fluid with nothing in it is a batch like any other: what is well on takes nothing in, neither a raw thing nor a half-worked one, and remembers a save. */
    private static void steeps(final Scene s) {
        Acts.files(s, Map.of(), Map.of(STEEPS, STEEPS_FILE, TURNS, TURNS_FILE), json -> DataResult.success(new Grows(json)));
        s.afterwards(() -> heard = o -> { });
        more = 0;
        vessel(s, here -> {
            final IFluidHandler f = pipe(s);
            water(s, here, 2000);
            works(s, here, "of two buckets", "test_steeping", 2, "time", 0);
            pass(here, 50);
            water(s, here, 2000);
            works(s, here, "with as much again", "test_steeping", 4, "time", 25);
            reload(s, here);
            works(s, here, "after a load", "test_steeping", 4, "time", 25);
            s.check(here.fits(of(Items.BRICK), true) == 1, "to young water nothing may be added");
            pass(here, 75);
            s.check(f.getFluidInTank(0).is(Fluids.LAVA), "steeped, a pipe sees " + f.getFluidInTank(0));
            s.check(press(here, hand(s, of(Items.BRICK))).getCount() == 1 && handler(s, s.at).insertItem(0, of(Items.BRICK), false).getCount() == 1, "a brick went into what is done");
            works(s, here, "after the brick", "test_steeping", 4, "time", 100);
            heard = o -> o.fluids().getFirst().setAmount(6000);
            s.check(f.drain(1000, FluidAction.EXECUTE).getAmount() == 1000 && here.poured().getAmount() == 3000 && f.drain(9000, FluidAction.SIMULATE).getAmount() == 3000, "of more than it holds there is " + here.poured() + " left");
            s.ok("");
        });
    }

    /** What is spoilt in one way and what is spoilt in another are no good one together. */
    private static void spoils(final Scene s) {
        Acts.files(s, Map.of(), Map.of(SPOILS, SPOILS_FILE), json -> DataResult.error(() -> "no outcomes here"));
        vessel(s, here -> {
            here.add(spoilt(150, 20), 1);
            s.check(here.work(0).isPresent() && here.fits(spoilt(170, 30), true) == 1, "one that is spoilt in the same way does not go in: " + here.work(0));
            s.check(here.fits(spoilt(20, 150), true) == 0, "one that is spoilt in another way goes in with it");
            s.check(here.fits(spoilt(50, 50), true) == 0 && here.fits(of(Items.BRICK), true) == 0, "one that is right, or new, goes in with one that is spoilt");
            s.ok("");
        });
    }

    private static ItemStack spoilt(final long one, final long two) {
        final ItemStack stack = of(Items.BRICK);
        stack.set(Pieces.WORK.get(), new Work(SPOILS.toString(), "on", Map.of("one", 1000 * one, "two", 1000 * two)));
        return stack;
    }

    /** Whoever hears of a making may leave nothing of it, and the vessel is free; and as it breaks they find nothing in it to take a second time. */
    private static void empties(final Scene s) {
        Acts.files(s, Map.of(), Map.of(TURNS, TURNS_FILE), json -> DataResult.success(new Grows(json)));
        s.afterwards(() -> heard = o -> { });
        runs = 0;
        more = 0;
        vessel(s, here -> {
            final IItemHandler h = handler(s, s.at);
            heard = o -> o.items().forEach(i -> i.setCount(0));
            for (int n = 0; n < 2; n++) {
                add(s, here, Items.BRICK, 3);
                pass(here, 10);
                s.check((n == 0 ? h.extractItem(0, 1, false) : press(here, hand(s, ItemStack.EMPTY))).isEmpty() && here.isEmpty() && runs == n + 1, "nothing was made of it, and it holds " + here.thing(0) + " after " + runs + " time(s)");
            }
            add(s, here, Items.BRICK, 3);
            works(s, here, "with three more", "test_turning", 3, "time", 0);
            pass(here, 10);
            sweep(s);
            final int[] taken = new int[1];
            heard = o -> {
                if (runs < 5) here.take(null).ifPresent(i -> taken[0] += i.getCount());
            };
            s.level.setBlock(s.at, Blocks.AIR.defaultBlockState(), 3);
            s.check(taken[0] == 0 && runs == 3 && fallen(s, i -> i.is(Items.BRICK)) == 3, "as it broke " + taken[0] + " were taken, " + fallen(s, i -> true) + " fell, and it was made " + runs + " time(s)");
            s.ok("");
        });
    }

    /** A bucket pours and draws what is not at work; a pipe draws only what was made, and pours in no more than some batch takes with what is there. */
    private static void pours(final Scene s) {
        hot(s, here -> {
            final IFluidHandler f = pipe(s);
            add(s, here, Items.ICE, 4);
            pass(here, 400);
            s.check(press(here, hand(s, ItemStack.EMPTY)).isEmpty() && here.thing(0).is(Items.ICE), "a hand took ice that has melted");
            s.check(f.getFluidInTank(0).getAmount() == 4000 && f.drain(1500, FluidAction.SIMULATE).is(Fluids.WATER) && here.thing(0).is(Items.ICE), "a pipe sees " + f.getFluidInTank(0));
            s.check(f.drain(1500, FluidAction.EXECUTE).getAmount() == 1500, "a pipe drew nothing off");
            holds(s, here, "after the pipe", Items.ICE, 0, 2500);
            s.check(press(here, hand(s, of(Items.BUCKET))).is(Items.WATER_BUCKET), "a bucket drew nothing off");
            s.check(f.drain(new FluidStack(Fluids.LAVA, 5000), FluidAction.EXECUTE).isEmpty() && f.drain(new FluidStack(Fluids.WATER, 5000), FluidAction.EXECUTE).getAmount() == 1500, "a pipe drew lava, or not the rest");

            press(here, hand(s, of(Items.WATER_BUCKET)));
            s.check(f.drain(1000, FluidAction.EXECUTE).isEmpty(), "a pipe drew off what a bucket poured in");
            s.check(press(here, hand(s, of(Items.LAVA_BUCKET))).is(Items.LAVA_BUCKET), "lava went in");
            s.check(press(here, hand(s, of(Items.BUCKET))).is(Items.WATER_BUCKET) && here.isEmpty(), "a bucket left " + here.poured());

            s.check(f.fill(new FluidStack(Fluids.WATER, 5000), FluidAction.SIMULATE) == 4000 && here.isEmpty(), "a pipe finds room for " + f.fill(new FluidStack(Fluids.WATER, 5000), FluidAction.SIMULATE));
            add(s, here, Items.POTATO, 4);
            add(s, here, Items.CARROT, 8);
            s.check(f.fill(new FluidStack(Fluids.WATER, 5000), FluidAction.EXECUTE) == 1000, "a pipe poured in " + here.poured());
            works(s, here, "with a pipe's water", "trial_stewing", 4, "cooked", 0);
            s.check(f.drain(1000, FluidAction.EXECUTE).isEmpty() && press(here, hand(s, of(Items.BUCKET))).is(Items.BUCKET), "the water of a stew was drawn off");
            s.ok("");
        });
    }

    /** What holds a fluid is poured out, however much room it has; of a stack of buckets none is lost where one does not fit whole; and the key that took something out does not go on with it. */
    private static void cans(final Scene s) {
        hot(s, here -> {
            water(s, here, 1000);
            s.check(press(here, hand(s, buckets(2))).getCount() == 1 && here.poured().getAmount() == 2000, "one of two buckets poured in makes " + here.poured());
            water(s, here, 1500);
            final FakePlayer p = hand(s, buckets(2));
            s.check(press(here, p).getCount() == 2 && p.getInventory().countItem(Items.BUCKET) == 0 && here.poured().getAmount() == 3500, "with room for half a bucket two are " + p.getMainHandItem() + ", and it holds " + here.poured());

            here.clearContent();
            water(s, here, 1000);
            s.check(Can.in(press(here, hand(s, Can.of(8000)))) == 5000 && here.poured().getAmount() == 4000, "a can that is half full made it " + here.poured());
            s.check(Can.in(press(here, hand(s, Can.of(0)))) == 4000 && here.isEmpty(), "an empty can left " + here.poured());
            s.check(new ItemStack(Can.ITEM).getCapability(Capabilities.FluidHandler.ITEM) == null, "a plain nautilus shell holds water while the test switch is on");

            water(s, here, 3000);
            final FakePlayer draws = hand(s, new ItemStack(Items.BUCKET, 4));
            for (int n = 0; n < 3; n++) use(s, draws, s.at);
            s.check(draws.getInventory().countItem(Items.WATER_BUCKET) == 3 && draws.getMainHandItem().is(Items.BUCKET) && here.isEmpty(), "the key held on with empty buckets drew " + draws.getInventory().countItem(Items.WATER_BUCKET) + " and left " + here.poured());

            potatoes(s, here);
            pass(here, 2400);
            final FakePlayer eats = hand(s, ItemStack.EMPTY);
            s.check(use(s, eats, s.at).is(Items.BAKED_POTATO), "nothing came out");
            final BlockHitResult at = new BlockHitResult(Vec3.atCenterOf(s.at).add(0, 0.5, 0), Direction.UP, s.at, false);
            s.check(eats.gameMode.useItemOn(eats, s.level, eats.getMainHandItem(), InteractionHand.MAIN_HAND, at) == InteractionResult.CONSUME, "the key held on goes on with what it took out");
            final FakePlayer other = hand(s, of(Items.BAKED_POTATO));
            s.check(other.gameMode.useItemOn(other, s.level, other.getMainHandItem(), InteractionHand.MAIN_HAND, at) == InteractionResult.PASS, "a hand that took nothing out may not eat there");
            s.ok("");
        });
    }

    /** Buckets of water that stack, as some other mod's might. */
    private static ItemStack buckets(final int count) {
        final ItemStack stack = new ItemStack(Items.WATER_BUCKET, count);
        stack.set(DataComponents.MAX_STACK_SIZE, 16);
        return stack;
    }

    /** Hoppers put in only what some batch takes with all that is there, and take only what is finished. */
    private static void tends(final Scene s) {
        hot(s, here -> {
            final IItemHandler h = handler(s, s.at);
            s.check(h.getSlots() == VesselEntity.STACKS + 1, "a machine sees " + h.getSlots() + " slots");
            s.check(h.insertItem(0, of(Items.DIRT), false).getCount() == 1 && h.insertItem(1, of(Items.POTATO), false).getCount() == 1, "a machine put dirt in, or began at the second place");
            s.check(h.insertItem(0, new ItemStack(Items.POTATO, 64), true).getCount() == 48 && here.isEmpty(), "asking alone, " + h.insertItem(0, new ItemStack(Items.POTATO, 64), true) + " are left");
            s.check(h.insertItem(0, new ItemStack(Items.POTATO, 64), false).getCount() == 48 && h.insertItem(1, of(Items.CARROT), false).getCount() == 1, "a machine put in " + here.thing(0) + " and " + here.thing(1));
            here.clearContent();
            add(s, here, Items.POTATO, 3);
            s.check(h.insertItem(1, new ItemStack(Items.CARROT, 64), false).getCount() == 56, "beside three potatoes a machine put in " + here.thing(1));
            here.clearContent();

            final HopperBlockEntity above = hopper(s, s.at.above());
            final HopperBlockEntity below = hopper(s, s.at.below());
            above.setItem(0, new ItemStack(Items.POTATO, 4));
            s.later(60, () -> {
                holds(s, here, "under a hopper", Items.POTATO, 4, 0);
                s.check(below.isEmpty(), "the hopper below took " + below.getItem(0));
                water(s, here, 1000);
                pass(here, 2400);
                s.later(60, () -> {
                    s.check(below.countItem(Items.BAKED_POTATO) == 4 && here.isEmpty(), "the hopper below holds " + below.getItem(0) + ", the vessel " + here.thing(0));
                    s.ok("");
                });
            });
        });
    }

    // ---- what else can happen to it ------------------------------------------------------------------------------------

    /** Taken away, it drops what is in it as it stands, and what is finished as what it became; its parts are gone with it. */
    private static void spills(final Scene s) {
        hot(s, here -> {
            potatoes(s, here);
            pass(here, 100);
            sweep(s);
            s.level.setBlock(s.at, Blocks.AIR.defaultBlockState(), 3);
            s.check(fallen(s, i -> half(i, Items.POTATO, "raw", 50, "cooked")) == 4 && fallen(s, i -> true) == 4, "of four that were begun " + fallen(s, i -> true) + " fell, or not as they were");
            s.check(!here.parts().there() && HelveApi.surfaces().get(s.level, id(here)).isEmpty(), "its parts are still in the world");
            hot(s, next -> {
                potatoes(s, next);
                next.older(2400);
                sweep(s);
                s.level.setBlock(s.at, Blocks.AIR.defaultBlockState(), 3);
                s.check(fallen(s, i -> i.is(Items.BAKED_POTATO)) == 4 && fallen(s, i -> true) == 4, "of four that were done " + fallen(s, i -> true) + " fell, or not as they were");
                s.ok("");
            });
        });
    }

    /** One click sends what is finished on, and brings no more in than a batch takes; what finds no room is the player's. */
    private static void passes(final Scene s) {
        hot(s, here -> {
            final VesselParts parts = here.parts();
            final FakePlayer p = hand(s, ItemStack.EMPTY);
            potatoes(s, here);
            pass(here, 100);
            s.check(parts.offers(p, SlotsParts.SEND).isEmpty(), "what is not finished is offered");
            pass(here, 2400);
            final Offer offer = parts.offers(p, SlotsParts.SEND).orElse(null);
            s.check(offer != null && offer.from().equals(VesselParts.BATCH) && offer.thing().is(Items.BAKED_POTATO) && offer.thing().getCount() == 4, "it offers " + offer);
            final ItemStack given = parts.give(p, SlotsParts.SEND);
            s.check(ItemStack.matches(given, offer.thing()) && here.isEmpty(), "it gave " + given + " and holds " + here.thing(0));

            final ItemStack raw = new ItemStack(Items.POTATO, 20);
            final Places places = parts.places(p, raw);
            s.check(places.places().size() == 1 && places.places().getFirst().part().equals(VesselParts.BATCH) && parts.places(p, of(Items.DIRT)).equals(Places.NONE), "it names " + places + ", or has a word to say about dirt");
            parts.receive(p, VesselParts.BATCH, raw);
            s.check(here.thing(0).getCount() == 16 && p.getInventory().countItem(Items.POTATO) == 4, "of twenty it holds " + here.thing(0) + " and the player got " + p.getInventory().countItem(Items.POTATO));
            final Places full = parts.places(p, raw);
            s.check(full.places().isEmpty() && full.why().filter(w -> key(w).equals("handandhearth.send.no_room")).isPresent(), "a full one says " + full);
            here.clearContent();
            here.turn();
            final Places shut = parts.places(p, raw);
            s.check(shut.places().isEmpty() && shut.why().filter(w -> key(w).equals("handandhearth.send.shut")).isPresent(), "a shut one says " + shut);
            s.ok("");
        });
    }

    /** All of it is there again after a save, what was done to its parts included; and a client is told the colour its file gives it, or its fluid. */
    private static void keeps(final Scene s) {
        hot(s, here -> {
            water(s, here, 1000);
            s.check(sent(s, here).tinted() == Fluids.WATER && sent(s, here).colour().isEmpty(), "of water a client is told " + here.getUpdateTag(s.level.registryAccess()));
            add(s, here, Items.POTATO, 4);
            pass(here, 100);
            s.check(sent(s, here).colour().orElse(0) == 0xa08c4a, "at work a client is told " + here.getUpdateTag(s.level.registryAccess()));
            reload(s, here);
            works(s, here, "after a load", "trial_simmer", 4, "cooked", 50);
            holds(s, here, "after a load", Items.POTATO, 4, 1000);
            press(here, hand(s, of(Items.POTATO)));
            reload(s, here);
            rests(s, here, "after a load with one too many");
            s.check(half(press(here, hand(s, ItemStack.EMPTY)), Items.POTATO, "raw", 40, "cooked"), "what was done to its parts is lost with a save");
            final Direction before = here.front();
            final double lid = here.block().body().lid(before, false).getCenter().z;
            final SurfaceHandle put = HelveApi.surfaces().get(s.level, id(here)).orElseThrow();
            s.level.setBlock(s.at, s.level.getBlockState(s.at).setValue(VesselBlock.FACING, Direction.NORTH), 3);
            holds(s, here, "turned", Items.POTATO, 0, 1000);
            s.check(!put.live() && HelveApi.surfaces().get(s.level, id(here)).filter(h -> h != put).isPresent(), "turned, its parts were not put anew");
            s.check(here.parts().there() && here.front() == Direction.NORTH && here.block().body().lid(here.front(), false).getCenter().z == -lid, "turned round its lid leans on the same side");
            s.ok("");
        });
    }

    private static void reload(final Scene s, final VesselEntity here) {
        final CompoundTag saved = here.saveCustomOnly(s.level.registryAccess());
        here.clearContent();
        here.loadCustomOnly(saved, s.level.registryAccess());
    }

    /** What a client makes of what it is sent. */
    private static VesselEntity sent(final Scene s, final VesselEntity here) {
        final VesselEntity there = new VesselEntity(here.getBlockPos(), here.getBlockState());
        there.handleUpdateTag(here.getUpdateTag(s.level.registryAccess()), s.level.registryAccess());
        return there;
    }

    /** Behind a guard nothing is put in, taken out, poured, drawn off or shut, by hand or by machine. */
    private static void bars(final Scene s) {
        hot(s, here -> {
            final IItemHandler h = handler(s, s.at);
            final IFluidHandler f = pipe(s);
            Acts.shut(s, s.at, TouchKind.INSERT);
            s.check(press(here, hand(s, of(Items.POTATO))).getCount() == 1 && h.insertItem(0, of(Items.POTATO), false).getCount() == 1, "a potato went in behind a guard");
            s.check(press(here, hand(s, of(Items.WATER_BUCKET))).is(Items.WATER_BUCKET) && f.fill(new FluidStack(Fluids.WATER, 250), FluidAction.EXECUTE) == 0, "water went in behind a guard");
            s.check(!here.parts().mayReceive(hand(s, ItemStack.EMPTY), VesselParts.BATCH, of(Items.POTATO)).yes(), "something may be sent in behind a guard");
            Acts.open();
            add(s, here, Items.ICE, 4);
            pass(here, 400);
            Acts.shut(s, s.at, TouchKind.EXTRACT);
            s.check(press(here, hand(s, of(Items.BUCKET))).is(Items.BUCKET) && f.drain(1000, FluidAction.EXECUTE).isEmpty(), "water was drawn off behind a guard");
            here.clearContent();
            potatoes(s, here);
            pass(here, 2400);
            s.check(press(here, hand(s, ItemStack.EMPTY)).isEmpty() && h.extractItem(0, 1, false).isEmpty(), "a potato came out behind a guard");
            final Use arrow = new Use(hand(s, ItemStack.EMPTY), id(here), SlotsParts.SEND, Use.Phase.PRESS);
            s.check(!here.parts().mayUse(arrow).yes(), "something may be sent on behind a guard");
            Acts.shut(s, s.at, TouchKind.INTERACT);
            press(here, hand(s, ItemStack.EMPTY), VesselParts.LID);
            s.check(here.open(), "the lid went on behind a guard");
            Acts.open();
            s.check(here.parts().mayUse(arrow).yes() && press(here, hand(s, ItemStack.EMPTY)).getCount() == 4, "open again it gives nothing");
            s.ok("");
        });
    }

    // ---- baths, gases and what is broken too early ---------------------------------------------------------------------

    /** The same bucket does for one brick and for three, and a pipe pours no second one in. */
    private static void bathes(final Scene s) {
        Acts.files(s, Map.of(), Map.of(AIRS, AIRS_FILE), json -> DataResult.error(() -> "no outcomes here"));
        vessel(s, here -> {
            final IFluidHandler f = pipe(s);
            s.check(f.fill(new FluidStack(Fluids.WATER, 4000), FluidAction.EXECUTE) == 1000, "a pipe poured in " + here.poured());
            add(s, here, Items.BRICK, 1);
            works(s, here, "with one in a bucket", "row_airs", 1, "gas", 0);
            here.clearContent();
            water(s, here, 1000);
            add(s, here, Items.BRICK, 3);
            works(s, here, "with three in a bucket", "row_airs", 3, "gas", 0);
            s.check(f.fill(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE) == 0, "a pipe poured in a second bucket");
            here.clearContent();
            add(s, here, Items.BRICK, 3);
            water(s, here, 500);
            rests(s, here, "in half a bucket");
            s.ok("");
        });
    }

    private static long gas(final VesselEntity here) {
        return here.work(0).orElseThrow().dose("gas") / 1000;
    }

    /** What a batch gives off is out of it with its block's next tick, unless a stone or its lid lies on it: then it says so, and is spoilt in the end. */
    private static void airs(final Scene s) {
        Acts.files(s, Map.of(), Map.of(AIRS, AIRS_FILE), json -> DataResult.error(() -> "no outcomes here"));
        vessel(s, here -> {
            add(s, here, Items.BRICK, 3);
            water(s, here, 1000);
            pass(here, 100);
            s.check(gas(here) >= 500, "a look alone let it out: " + here.work(0));
            s.until(110, () -> gas(here) == 0, "its gas to get out", () -> {
                s.level.setBlock(s.at.above(), Blocks.WATER.defaultBlockState(), 3);
                s.level.setBlock(s.at.above(2), Blocks.WATER.defaultBlockState(), 3);
                s.check(here.outlet().equals(Optional.of(s.at.above(3))), "under two blocks of water its gas leaves at " + here.outlet());
                s.level.setBlock(s.at.above(2), Blocks.AIR.defaultBlockState(), 3);
                s.level.setBlock(s.at.above(), Blocks.STONE.defaultBlockState(), 3);
                pass(here, 250);
                s.later(110, () -> {
                    here.look();
                    s.check(gas(here) > 1500 && here.work(0).orElseThrow().stage().equals("on"), "under a stone it stands at " + here.work(0));
                    s.check(key(here.telling(0).get(1)).equals("handandhearth.telling.stuck"), "under a stone it says " + here.telling(0));
                    s.level.setBlock(s.at.above(), Blocks.AIR.defaultBlockState(), 3);
                    s.until(110, () -> gas(here) == 0, "its gas to get out from under the stone", () -> {
                        s.check(here.work(0).orElseThrow().stage().equals("on"), "with the stone gone it stands at " + here.work(0));
                        here.turn();
                        pass(here, 150);
                        s.later(110, () -> {
                            s.check(gas(here) >= 750, "it got out through the lid: " + here.work(0));
                            pass(here, 500);
                            s.check(here.work(0).orElseThrow().stage().equals("foul"), "under its lid it stands at " + here.work(0));
                            s.ok("");
                        });
                    });
                });
            });
        });
    }

    /** What cannot be taken out yet is no way to get it back: a station that is broken leaves what its file says, a vessel for each time over and a rack for each layer. */
    private static void ruins(final Scene s) {
        Acts.files(s, Map.of(), Map.of(AIRS, AIRS_FILE, LOCKED, LOCKED_FILE), json -> DataResult.error(() -> "no outcomes here"));
        vessel(s, here -> {
            add(s, here, Items.BRICK, 3);
            water(s, here, 1000);
            s.check(press(here, hand(s, ItemStack.EMPTY)).isEmpty(), "a hand took one out");
            sweep(s);
            s.level.setBlock(s.at, Blocks.AIR.defaultBlockState(), 3);
            s.check(fallen(s, i -> i.is(Items.FLOWER_POT)) == 6 && fallen(s, i -> true) == 6, "of three broken early " + fallen(s, i -> i.is(Items.FLOWER_POT)) + " pots fell and " + fallen(s, i -> i.is(Items.BRICK)) + " bricks");
            vessel(s, next -> {
                add(s, next, Items.BRICK, 3);
                sweep(s);
                s.level.setBlock(s.at, Blocks.AIR.defaultBlockState(), 3);
                s.check(fallen(s, i -> i.is(Items.BRICK)) == 3 && fallen(s, i -> true) == 3, "of three that had not begun " + fallen(s, i -> i.is(Items.BRICK)) + " fell");
                sweep(s);
                s.level.setBlock(s.at, HearthBlocks.TRIAL_RACK.get().defaultBlockState(), 3);
                s.check(s.level.getBlockEntity(s.at) instanceof StackEntity, "no rack stands there");
                final StackEntity rack = (StackEntity) s.level.getBlockEntity(s.at);
                rack.lay(of(Items.BRICK));
                rack.lay(of(Items.BRICK));
                s.check(rack.layers() == 2 && rack.lift(1, null).isEmpty(), "a layer came off early, or there are " + rack.layers());
                s.level.setBlock(s.at, Blocks.AIR.defaultBlockState(), 3);
                s.check(fallen(s, i -> i.is(Items.FLOWER_POT)) == 2 && fallen(s, i -> true) == 2, "of two layers broken early " + fallen(s, i -> i.is(Items.FLOWER_POT)) + " pots fell and " + fallen(s, i -> i.is(Items.BRICK)) + " bricks");
                s.ok("");
            });
        });
    }

    // ---- for hands alone -----------------------------------------------------------------------------------------------

    private static void let(final Scene s, final boolean machines) {
        Acts.files(s, Map.of(ResourceLocation.fromNamespaceAndPath("handandhearth", "trial_vessel"), SHUNS_STATION.formatted(machines)),
                Map.of(ResourceLocation.fromNamespaceAndPath("handandhearth", "row_shuns_thing"), SHUNS_THING, ResourceLocation.fromNamespaceAndPath("handandhearth", "row_shuns_fluid"), SHUNS_FLUID),
                json -> DataResult.error(() -> "no outcomes here"));
    }

    /** Where the file keeps machines out no hopper, pipe or deployer puts anything in, takes anything out, feeds the fire or turns the lid, while a hand works as ever. */
    private static void shuns(final Scene s) {
        let(s, false);
        vessel(s, here -> {
            final IItemHandler h = handler(s, s.at);
            final IFluidHandler f = pipe(s);
            s.check(h.insertItem(0, of(Items.BRICK), false).getCount() == 1 && use(s, hand(s, of(Items.BRICK)), s.at).getCount() == 1 && here.isEmpty(), "a machine put a brick in");
            s.check(!h.isItemValid(0, of(Items.BRICK)) && !h.isItemValid(VesselEntity.STACKS, of(Items.STICK)), "a machine is told that a brick goes in, or a stick under it");
            s.check(h.insertItem(VesselEntity.STACKS, of(Items.STICK), false).getCount() == 1 && use(s, hand(s, of(Items.STICK)), s.at).getCount() == 1 && here.in("fuel") == 0, "a machine fed the fire");
            s.check(use(s, person(s, of(Items.STICK)), s.at).isEmpty() && here.in("fuel") == 1000, "a hand did not feed the fire");
            s.check(press(here, person(s, of(Items.BRICK))).isEmpty(), "a hand put no brick in");
            pass(here, 100);
            s.check(h.getStackInSlot(0).is(Items.FLOWER_POT) && h.extractItem(0, 1, false).isEmpty() && press(here, hand(s, ItemStack.EMPTY)).isEmpty(), "a machine took the pot, or does not see it");
            s.check(press(here, person(s, ItemStack.EMPTY)).is(Items.FLOWER_POT), "a hand took no pot");

            final FluidStack water = new FluidStack(Fluids.WATER, 1000);
            s.check(f.fill(water, FluidAction.EXECUTE) == 0 && !f.isFluidValid(0, water) && use(s, hand(s, of(Items.WATER_BUCKET)), s.at).is(Items.WATER_BUCKET), "a machine poured water in, or is told that it goes there");
            s.check(press(here, person(s, of(Items.WATER_BUCKET))).is(Items.BUCKET), "a hand poured nothing in");
            pass(here, 100);
            s.check(f.drain(1000, FluidAction.EXECUTE).isEmpty() && use(s, hand(s, of(Items.BUCKET)), s.at).is(Items.BUCKET), "a machine drew the lava off");
            press(here, hand(s, ItemStack.EMPTY), VesselParts.LID);
            s.check(here.open(), "a machine turned the lid");
            press(here, person(s, ItemStack.EMPTY), VesselParts.LID);
            s.check(!here.open(), "a hand did not turn the lid");
            press(here, person(s, ItemStack.EMPTY), VesselParts.LID);
            s.check(press(here, person(s, of(Items.BUCKET))).is(Items.LAVA_BUCKET), "a hand drew nothing off");

            let(s, true);
            s.check(f.fill(water, FluidAction.EXECUTE) == 1000 && f.isFluidValid(0, water), "let in again a pipe pours nothing in");
            s.ok("");
        });
    }
}
