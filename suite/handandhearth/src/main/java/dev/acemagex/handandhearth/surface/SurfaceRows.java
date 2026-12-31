package dev.acemagex.handandhearth.surface;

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

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.handandhearth.HearthBlocks;
import dev.acemagex.handandhearth.host.SlotsParts;
import dev.acemagex.handandhearth.stack.StackEntity;
import dev.acemagex.handandhearth.test.Acts;
import dev.acemagex.handandhearth.test.Scene;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.helve.api.HelveApi;
import dev.acemagex.helve.api.Look;
import dev.acemagex.helve.api.Offer;
import dev.acemagex.helve.api.Part;
import dev.acemagex.helve.api.Places;
import dev.acemagex.helve.api.SurfaceHandle;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.api.Use;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The surface's server rows (docs/testing.md). Under Heddle's test switch only. Helve takes no click from a stand-in, so a row asks
 * the surface what Helve would, in Helve's order; the click itself is for a real client.
 */
public final class SurfaceRows {

    /** The table, where one brick fills the pool and the next is worked. */
    private static final ResourceLocation BOTH = ResourceLocation.fromNamespaceAndPath("handandhearth", "trial_table");
    private static final String BOTH_STATION = """
            { "format": 1, "pools": { "salt": { "holds": 1, "fills": [{ "item": "minecraft:brick", "gives": 1 }] } } }""";
    private static final String BOTH_WORK = """
            { "format": 1, "at": ["handandhearth:trial_table"], "takes": "minecraft:brick", "stages": [{ "name": "firing" }] }""";

    private SurfaceRows() {
    }

    public static void all(final Map<String, Consumer<Scene>> rows) {
        rows.put("places", SurfaceRows::places);
        rows.put("tells", SurfaceRows::tells);
        rows.put("fills", SurfaceRows::fills);
        rows.put("slots", SurfaceRows::slots);
        rows.put("feeds", SurfaceRows::feeds);
        rows.put("turns", SurfaceRows::turns);
        rows.put("breaks", SurfaceRows::breaks);
        rows.put("shrinks", SurfaceRows::shrinks);
        rows.put("sends", SurfaceRows::sends);
        rows.put("guards", SurfaceRows::guards);
    }

    /** The later ones: a row's place in the world goes by its number, and those before keep theirs. */
    public static void more(final Map<String, Consumer<Scene>> rows) {
        rows.put("sheds", SurfaceRows::sheds);
        rows.put("seeks", SurfaceRows::seeks);
        rows.put("spares", SurfaceRows::spares);
    }

    // ---- the place -----------------------------------------------------------------------------------------------------

    /** Goes on once the table is in the world and its parts are Helve's. */
    private static void table(final Scene s, final Consumer<SurfaceEntity> then) {
        s.level.setBlock(s.at, HearthBlocks.TRIAL_TABLE.get().defaultBlockState().setValue(SurfaceBlock.FACING, Direction.SOUTH), 3);
        s.later(3, () -> then.accept(at(s, s.at)));
    }

    private static SurfaceEntity at(final Scene s, final BlockPos pos) {
        s.check(s.level.getBlockEntity(pos) instanceof SurfaceEntity, "no surface stands at " + pos + " but " + s.level.getBlockState(pos));
        return (SurfaceEntity) s.level.getBlockEntity(pos);
    }

    private static SurfaceId id(final SurfaceEntity here) {
        return new SurfaceId(SurfaceEntity.ASKER, here.getBlockPos());
    }

    /** A press on a place as Helve hands it over; whether the surface let it. */
    private static ItemStack press(final SurfaceEntity here, final FakePlayer p, final int slot) {
        final Use use = new Use(p, id(here), "slot_" + slot, Use.Phase.PRESS);
        here.parts().beforeUse(use);
        if (here.parts().mayUse(use).yes()) here.parts().used(use);
        here.parts().used(use.at(Use.Phase.END));
        return p.getMainHandItem();
    }

    private static void lies(final Scene s, final SurfaceEntity here, final String when, final int... slots) {
        final List<Integer> wanted = IntStream.of(slots).boxed().toList();
        final List<Integer> is = IntStream.range(0, here.count()).filter(k -> !here.free(k)).boxed().toList();
        s.check(wanted.equals(is), when + " something lies at " + is + ", not at " + wanted);
    }

    private static String key(final Component line) {
        return line.getContents() instanceof final TranslatableContents t ? t.getKey() : line.getString();
    }

    // ---- by hand -------------------------------------------------------------------------------------------------------

    /** One thing to each place, whichever is free; an empty hand takes off what lies at the place it clicks and nothing else. */
    private static void places(final Scene s) {
        table(s, here -> {
            s.check(here.parts().there() && HelveApi.surfaces().get(s.level, id(here)).isPresent(), "its parts are not in the world");
            s.check(press(here, hand(s, new ItemStack(Items.BEEF, 2)), 4).getCount() == 1, "no beef was laid at place 4");
            lies(s, here, "after the first", 4);
            s.check(press(here, hand(s, new ItemStack(Items.BEEF, 2)), 4).getCount() == 2, "a second was laid on the first");
            s.check(press(here, hand(s, of(Items.DIRT)), 0).getCount() == 1, "dirt was laid down");
            press(here, hand(s, of(Items.BEEF)), 1);
            lies(s, here, "after the second", 1, 4);
            s.check(s.level.getBlockState(s.at).getAnalogOutputSignal(s.level, s.at) == 5, "with two of six a comparator reads " + s.level.getBlockState(s.at).getAnalogOutputSignal(s.level, s.at));
            s.check(press(here, hand(s, ItemStack.EMPTY), 0).isEmpty(), "something came off an empty place");
            s.check(press(here, hand(s, ItemStack.EMPTY), 4).is(Items.BEEF), "no beef came off place 4");
            lies(s, here, "with one off", 1);

            // one sugar is one salt, and takes 200 ticks
            press(here, hand(s, of(Items.SUGAR)), 0);
            pass(here, 200);
            final ItemStack piece = press(here, sneaking(hand(s, ItemStack.EMPTY)), 1);
            s.check(half(piece, Items.BEEF, "raw", 1, "salt"), "half salted it came off as " + piece + " " + piece.getComponentsPatch());
            press(here, hand(s, piece), 5);
            s.check(here.work(5).orElseThrow().dose("salt") == 1000, "laid at another place it has forgotten its salt");
            s.ok("");
        });
    }

    /** Whoever looks at a place reads what lies there, how it stands and when that changes, and sees what would fit; a stage that says so is drawn as its file has it. */
    private static void tells(final Scene s) {
        table(s, here -> {
            final FakePlayer beef = hand(s, of(Items.BEEF));
            final Look empty = here.parts().look(beef, "slot_2");
            s.check(empty.words().isEmpty() && empty.ghost().is(Items.BEEF), "at an empty place it says " + empty.words() + " and shows " + empty.ghost());
            s.check(here.parts().look(hand(s, of(Items.SUGAR)), "slot_2").ghost().isEmpty(), "what fills a pool is shown lying at a place");
            press(here, beef, 2);
            final List<String> unsalted = here.parts().look(beef, "slot_2").words().stream().map(SurfaceRows::key).toList();
            s.check(unsalted.equals(List.of("item.minecraft.beef", "handandhearth.telling.stands.too_little", "handandhearth.telling.waits")), "with no salt it says " + unsalted);
            for (int n = 0; n < 3; n++) press(here, hand(s, of(Items.SUGAR)), 0);
            final Look raw = here.parts().look(hand(s, of(Items.BEEF)), "slot_2");
            final List<String> keys = raw.words().stream().map(SurfaceRows::key).toList();
            s.check(keys.equals(List.of("item.minecraft.beef", "handandhearth.telling.stands.too_little", "handandhearth.telling.next.stage")), "raw, it says " + keys);
            final Object when = ((TranslatableContents) raw.words().get(2).getContents()).getArgs()[1];
            s.check(when instanceof final Component c && key(c).equals("handandhearth.telling.when.seconds") && ((TranslatableContents) c.getContents()).getArgs()[0].equals(30L), "600 ticks away it says " + when);
            s.check(raw.ghost().isEmpty(), "another is shown where one lies");
            final Part lying = here.part(2);
            s.check(lying.pose().pivot().equals(new Vec3(0.5, 0.5, 0.5)) && lying.box().contains(lying.pose().offset()), "it is drawn beside its place: " + lying);

            pass(here, 601);
            s.check(key(here.parts().look(beef, "slot_2").words().getFirst()).equals("item.minecraft.cooked_beef"), "done, it is called " + here.parts().look(beef, "slot_2").words());
            s.check(drawn(here, 2).is(Items.COOKED_BEEF), "done, it is drawn as " + here.part(2).model());
            pass(here, 6001);
            s.check(drawn(here, 2).is(Items.ROTTEN_FLESH), "left too long it is drawn as " + here.part(2).model() + ", not as its file says");
            s.ok("");
        });
    }

    private static ItemStack drawn(final SurfaceEntity here, final int slot) {
        return here.part(slot).model().filter(m -> m instanceof PropModel.Item).map(m -> ((PropModel.Item) m).stack()).orElse(ItemStack.EMPTY);
    }

    /** A click with what fills a pool fills it, on a place, on what lies there or on the block; what is left of it is the player's, and a full one takes no more. */
    private static void fills(final Scene s) {
        table(s, here -> {
            press(here, hand(s, of(Items.BEEF)), 0);
            s.check(press(here, hand(s, new ItemStack(Items.SUGAR, 2)), 0).getCount() == 1 && here.in("salt") == 1000, "on what lies there it filled " + here.in("salt"));
            s.check(use(s, hand(s, new ItemStack(Items.SUGAR, 2)), s.at).getCount() == 1 && here.in("salt") == 2000, "on the block it filled up to " + here.in("salt"));
            s.check(press(here, hand(s, of(Items.HONEY_BOTTLE)), 3).is(Items.GLASS_BOTTLE) && here.in("salt") == 6000, "honey filled up to " + here.in("salt"));
            s.check(press(here, hand(s, of(Items.HONEY_BOTTLE)), 3).is(Items.HONEY_BOTTLE) && here.in("salt") == 6000, "honey went in where there is no room for all of it");
            for (int n = 0; n < 2; n++) press(here, hand(s, of(Items.SUGAR)), 3);
            s.check(press(here, hand(s, of(Items.SUGAR)), 3).is(Items.SUGAR) && here.in("salt") == 8000, "a full one holds " + here.in("salt"));
            lies(s, here, "after all that", 0);
            pass(here, 600);
            s.check(here.in("salt") == 5000 && here.work(0).orElseThrow().stage().equals("salted"), "the beef left " + here.in("salt") + " and is " + here.work(0).orElseThrow());

            Acts.files(s, Map.of(BOTH, BOTH_STATION), Map.of(BOTH, BOTH_WORK), json -> DataResult.error(() -> "nothing runs here"));
            final BlockPos beside = s.at.offset(2, 0, 0);
            s.level.setBlock(beside, HearthBlocks.TRIAL_TABLE.get().defaultBlockState(), 3);
            s.later(3, () -> {
                final SurfaceEntity both = at(s, beside);
                s.check(both.parts().look(hand(s, of(Items.BRICK)), "slot_0").ghost().isEmpty() && handler(s, beside).insertItem(0, of(Items.BRICK), false).getCount() == 1, "with room in the pool it would be laid down");
                press(both, hand(s, of(Items.BRICK)), 0);
                lies(s, both, "with room in the pool");
                s.check(both.in("salt") == 1000, "the pool holds " + both.in("salt"));
                press(both, hand(s, of(Items.BRICK)), 0);
                lies(s, both, "with the pool full", 0);
                s.ok("");
            });
        });
    }

    // ---- machines ------------------------------------------------------------------------------------------------------

    /** A machine has a slot for each pool that something fills, puts in as much as there is room for, and nothing that would leave something. */
    private static void feeds(final Scene s) {
        table(s, here -> {
            final IItemHandler h = handler(s, s.at);
            s.check(h.getSlots() == 7, "a machine sees " + h.getSlots() + " slots");
            s.check(h.insertItem(0, of(Items.SUGAR), false).getCount() == 1 && h.insertItem(6, of(Items.HONEY_BOTTLE), false).getCount() == 1 && here.in("salt") == 0, "a machine put sugar at a place, or honey in");
            s.check(h.insertItem(6, new ItemStack(Items.SUGAR, 10), true).getCount() == 2 && here.in("salt") == 0, "asking alone filled it up to " + here.in("salt"));
            final HopperBlockEntity above = hopper(s, s.at.above());
            above.setItem(0, new ItemStack(Items.SUGAR, 3));
            s.later(60, () -> {
                s.check(above.isEmpty() && here.in("salt") == 3000, "a hopper of three filled it up to " + here.in("salt") + " and holds " + above.getItem(0));
                s.check(h.insertItem(6, new ItemStack(Items.SUGAR, 10), false).getCount() == 5 && here.in("salt") == 8000, "a machine filled it up to " + here.in("salt"));
                lies(s, here, "after the machines");
                s.ok("");
            });
        });
    }

    /** Each place is a machine's own: it fills a gap, and takes what is finished from between what is not. */
    private static void slots(final Scene s) {
        table(s, here -> {
            final IItemHandler h = handler(s, s.at);
            h.insertItem(3, new ItemStack(Items.BRICK, 2), false);
            pass(here, 1200);
            h.insertItem(5, of(Items.BRICK), false);
            s.check(h.insertItem(1, new ItemStack(Items.BRICK, 2), false).getCount() == 1, "a machine laid nothing in a gap");
            lies(s, here, "after a machine", 1, 3, 5);
            s.check(h.extractItem(1, 1, false).isEmpty() && h.extractItem(5, 1, false).isEmpty(), "a machine took what is not finished");
            final HopperBlockEntity below = hopper(s, s.at.below());
            s.later(60, () -> {
                s.check(below.countItem(Items.FLOWER_POT) == 1 && below.countItem(Items.BRICK) == 0, "the hopper below holds " + below.getItem(0));
                lies(s, here, "over a hopper", 1, 5);
                s.ok("");
            });
        });
    }

    // ---- what else can happen to it ------------------------------------------------------------------------------------

    /** Turned, it keeps what lies on it, and its places turn along. */
    private static void turns(final Scene s) {
        table(s, here -> {
            press(here, hand(s, of(Items.BEEF)), 0);
            final Vec3 before = here.part(0).box().getCenter();
            final SurfaceHandle put = HelveApi.surfaces().get(s.level, id(here)).orElseThrow();
            s.level.setBlock(s.at, s.level.getBlockState(s.at).setValue(SurfaceBlock.FACING, Direction.NORTH), 3);
            final Vec3 after = here.part(0).box().getCenter();
            lies(s, here, "turned", 0);
            s.check(before.distanceTo(new Vec3(-after.x, after.y, -after.z)) < 1e-6, "turned round, the first place went from " + before + " to " + after);
            s.check(here.parts().there() && !put.live() && HelveApi.surfaces().get(s.level, id(here)).filter(h -> h != put).isPresent(), "turned, its parts were not put anew");
            s.ok("");
        });
    }

    /** Taken away, each thing falls as it stands, and its parts are gone with it. */
    private static void breaks(final Scene s) {
        table(s, here -> {
            press(here, hand(s, of(Items.BRICK)), 2);
            here.older(1200);
            press(here, hand(s, of(Items.BRICK)), 4);
            here.older(200);
            sweep(s);
            s.level.setBlock(s.at, Blocks.AIR.defaultBlockState(), 3);
            s.check(fallen(s, i -> i.is(Items.FLOWER_POT)) == 1 && fallen(s, i -> half(i, Items.BRICK, "firing", 200, "time")) == 1 && fallen(s, i -> true) == 2, "of one done and one begun " + fallen(s, i -> true) + " fell, or not as they were");
            s.check(!here.parts().there() && HelveApi.surfaces().get(s.level, id(here)).isEmpty(), "its parts are still in the world");
            s.ok("");
        });
    }

    /** What a save has at places the block no longer has is not lost. */
    private static void shrinks(final Scene s) {
        table(s, here -> {
            press(here, hand(s, of(Items.BRICK)), 0);
            press(here, hand(s, of(Items.BRICK)), 5);
            final CompoundTag saved = here.saveCustomOnly(s.level.registryAccess());
            saved.getList("laid", Tag.TAG_COMPOUND).getCompound(1).putInt("slot", 9);
            sweep(s);
            here.loadCustomOnly(saved, s.level.registryAccess());
            here.onLoad();
            lies(s, here, "after a load", 0);
            s.check(fallen(s, i -> i.is(Items.BRICK)) == 1, fallen(s, i -> i.is(Items.BRICK)) + " brick(s) fell from a place that is gone");
            s.ok("");
        });
    }

    // ---- sending -------------------------------------------------------------------------------------------------------

    /** One click sends what is finished: from a rack to the table's free places, each its one, and what finds none is the player's; and nothing where nothing is finished or free. */
    private static void sends(final Scene s) {
        final BlockPos beside = s.at.offset(2, 0, 0);
        s.level.setBlock(beside, HearthBlocks.TRIAL_RACK.get().defaultBlockState(), 3);
        table(s, here -> {
            final StackEntity rack = (StackEntity) s.level.getBlockEntity(beside);
            final FakePlayer p = hand(s, ItemStack.EMPTY);
            use(s, hand(s, of(Items.CLAY_BALL)), beside);
            s.check(rack.parts().offers(p, SlotsParts.SEND).isEmpty(), "what is not finished is offered");
            pass(rack, 600);
            for (int k = 0; k < 4; k++) press(here, hand(s, of(Items.BRICK)), k);
            final Offer offer = rack.parts().offers(p, SlotsParts.SEND).orElse(null);
            s.check(offer != null && offer.from().equals("top") && offer.thing().is(Items.BRICK) && offer.thing().getCount() == 3, "it offers " + offer);
            final Places places = here.parts().places(p, offer.thing());
            s.check(places.places().size() == 1 && places.places().getFirst().part().equals("slot_4"), "the table names " + places);
            s.check(here.parts().places(p, of(Items.DIRT)).equals(Places.NONE), "the table has a word to say about dirt");
            final ItemStack given = rack.parts().give(p, SlotsParts.SEND);
            s.check(ItemStack.matches(given, offer.thing()) && rack.layers() == 0, "it gave " + given + " and has " + rack.layers() + " layer(s)");
            here.parts().receive(p, "slot_4", given);
            lies(s, here, "with three sent to two places", 0, 1, 2, 3, 4, 5);
            s.check(p.getInventory().countItem(Items.BRICK) == 1, "of three bricks the player got " + p.getInventory().countItem(Items.BRICK));
            final FakePlayer laden = hand(s, ItemStack.EMPTY);
            for (int k = 0; k < laden.getInventory().items.size(); k++) laden.getInventory().items.set(k, of(Items.DIRT));
            sweep(s);
            here.parts().receive(laden, "slot_4", new ItemStack(Items.BRICK, 200));
            s.check(fallen(s, i -> i.is(Items.BRICK)) == 200 && fallen(s, i -> i.getCount() > i.getMaxStackSize()) == 0, "of 200 for a full table and a full pack " + fallen(s, i -> i.is(Items.BRICK)) + " fell, " + fallen(s, i -> i.getCount() > i.getMaxStackSize()) + " of them in stacks too large to save");
            sweep(s);
            final Places full = here.parts().places(p, offer.thing());
            s.check(full.places().isEmpty() && full.why().isPresent(), "a full table names " + full);
            s.check(here.parts().offers(p, SlotsParts.SEND).isEmpty(), "the table offers what is not finished");
            pass(here, 1200);
            s.check(here.parts().offers(p, SlotsParts.SEND).filter(o -> o.from().equals("slot_0") && o.thing().is(Items.FLOWER_POT)).isPresent(), "the table offers " + here.parts().offers(p, SlotsParts.SEND));
            s.ok("");
        });
    }

    /** Behind a guard nothing is laid, taken, filled or sent, by hand or by machine. */
    private static void guards(final Scene s) {
        table(s, here -> {
            final FakePlayer p = hand(s, ItemStack.EMPTY);
            press(here, hand(s, of(Items.BRICK)), 0);
            pass(here, 1200);
            final Use arrow = new Use(p, id(here), SlotsParts.SEND, Use.Phase.PRESS);
            s.check(here.parts().mayUse(arrow).yes() && here.parts().mayReceive(p, "slot_1", of(Items.BRICK)).yes(), "with nobody to guard it nothing may be sent");
            Acts.shut(s, s.at, TouchKind.EXTRACT);
            s.check(!here.parts().mayUse(arrow).yes(), "it may be sent from behind a guard");
            s.check(press(here, hand(s, ItemStack.EMPTY), 0).isEmpty(), "a hand took it");
            Acts.shut(s, s.at, TouchKind.INSERT);
            s.check(!here.parts().mayReceive(p, "slot_1", of(Items.BRICK)).yes(), "it may be sent behind a guard");
            s.check(press(here, hand(s, of(Items.BRICK)), 1).getCount() == 1, "a hand laid something");
            s.check(press(here, hand(s, of(Items.SUGAR)), 1).getCount() == 1 && use(s, hand(s, of(Items.SUGAR)), s.at).getCount() == 1
                    && handler(s, s.at).insertItem(6, of(Items.SUGAR), false).getCount() == 1 && here.in("salt") == 0, "it was filled up to " + here.in("salt"));
            Acts.open();
            s.check(press(here, hand(s, ItemStack.EMPTY), 0).is(Items.FLOWER_POT), "open again it still gives nothing");
            s.ok("");
        });
    }

    // ---- what falls out, and who looks for a place ----------------------------------------------------------------------

    private static final String SHEDS = """
            { "format": 1, "at": ["handandhearth:trial_table"], "takes": "minecraft:brick", "stages": [
              { "name": "firing", "doses": [{ "name": "time", "gains": 1, "right": { "min": 100 } }], "goes": { "right": "loose" }, "lift": { "too_little": "refused" } },
              { "name": "loose", "drops": true, "lift": { "right": { "item": "minecraft:flower_pot" } } }] }""";
    private static final String KEEPS = """
            { "format": 1, "at": ["handandhearth:trial_table"], "takes": "minecraft:beef", "stages": [
              { "name": "raw", "doses": [{ "name": "time", "gains": 1, "right": { "min": 100 } }], "lift": { "right": { "item": "minecraft:cooked_beef" } } }] }""";
    private static final String SALTED = """
            { "format": 1, "pools": { "salt": { "holds": 8, "fills": [{ "item": "minecraft:sugar", "gives": 1 }] } } }""";

    /** One tick of its block, as the game gives it one every 100. */
    private static void tick(final Scene s) {
        s.level.getBlockState(s.at).tick(s.level, s.at, s.level.random);
    }

    /** What is done in a stage that says so falls out beneath at the block's next tick, not into a whole block; what only is done stays. */
    private static void sheds(final Scene s) {
        table(s, here -> {
            Acts.files(s, Map.of(), Map.of(BOTH, SHEDS, BOTH.withPath("trial_kept"), KEEPS), json -> DataResult.error(() -> "nothing runs here"));
            press(here, hand(s, of(Items.BRICK)), 0);
            press(here, hand(s, of(Items.BEEF)), 1);
            sweep(s);
            tick(s);
            lies(s, here, "before it is done", 0, 1);
            pass(here, 200);
            tick(s);
            lies(s, here, "with stone beneath", 0, 1);
            s.level.setBlock(s.at.below(), Blocks.AIR.defaultBlockState(), 3);
            here.look();
            lies(s, here, "after a look alone", 0, 1);
            tick(s);
            lies(s, here, "with nothing beneath", 1);
            s.check(fallen(s, i -> i.is(Items.FLOWER_POT)) == 1 && fallen(s, i -> true) == 1, fallen(s, i -> true) + " fell, " + fallen(s, i -> i.is(Items.FLOWER_POT)) + " of them what the brick became");
            s.ok("");
        });
    }

    private static final String SPARES = """
            { "format": 1, "at": ["handandhearth:trial_table"], "takes": "minecraft:brick", "stages": [
              { "name": "one", "machines": false, "doses": [{ "name": "time", "gains": 1, "right": { "min": 100 } }], "goes": { "right": "two" }, "lift": { "too_little": { "item": "minecraft:flower_pot" } } },
              { "name": "two", "lift": { "right": { "item": "minecraft:flower_pot" } } }] }""";

    /** A stage for hands alone: neither a machine's side nor what clicks for one takes anything out, a player does; in the next stage every one may. */
    private static void spares(final Scene s) {
        table(s, here -> {
            Acts.files(s, Map.of(), Map.of(BOTH, SPARES), json -> DataResult.error(() -> "nothing runs here"));
            for (int k = 0; k < 3; k++) press(here, hand(s, of(Items.BRICK)), k);
            final IItemHandler h = handler(s, s.at);
            s.check(h.extractItem(0, 1, true).isEmpty() && h.extractItem(0, 1, false).isEmpty(), "a machine's side took what is for hands alone");
            s.check(here.lift(1, hand(s, ItemStack.EMPTY)).isEmpty(), "what clicks for a machine took what is for hands alone");
            s.check(here.lift(2, person(s, ItemStack.EMPTY)).filter(i -> i.is(Items.FLOWER_POT)).isPresent(), "a player gets nothing");
            lies(s, here, "for hands alone", 0, 1);
            pass(here, 200);
            s.check(h.extractItem(0, 1, false).is(Items.FLOWER_POT) && here.lift(1, hand(s, ItemStack.EMPTY)).isPresent(), "in the next stage a machine gets nothing");
            s.ok("");
        });
    }

    private static boolean finds(final Scene s, final BlockPos at, final String asks) {
        final String rule = "{ \"type\": \"handandhearth:station\", " + asks + " }";
        return HeddleApi.rules().condition(JsonParser.parseString(rule)).getOrThrow().test(RuleContext.of(s.level).position(at).build()).passed();
    }

    /** The rule {@code handandhearth:station}: by its ID, so far below, with so much in a pool, and with a place free. */
    private static void seeks(final Scene s) {
        table(s, here -> {
            Acts.files(s, Map.of(BOTH, SALTED), Map.of(BOTH, KEEPS), json -> DataResult.error(() -> "nothing runs here"));
            final String table = "\"station\": \"handandhearth:trial_table\"";
            final BlockPos over = s.at.above();
            s.check(finds(s, s.at, table) && finds(s, over, table + ", \"below\": 1"), "it does not find the table where it stands");
            s.check(!finds(s, over, table) && !finds(s, s.at, "\"station\": \"handandhearth:trial_rack\"") && !finds(s, s.at.offset(1, 0, 0), table), "it finds a table where none stands");
            for (int n = 0; n < 2; n++) press(here, hand(s, of(Items.SUGAR)), 0);
            final String three = table + ", \"pool\": \"salt\", \"least\": 3";
            s.check(!finds(s, s.at, three), "two of salt are enough where three are asked for");
            press(here, hand(s, of(Items.SUGAR)), 0);
            s.check(finds(s, s.at, three), "three of salt are not enough where three are asked for");
            for (int k = 0; k < 5; k++) press(here, hand(s, of(Items.BEEF)), k);
            s.check(finds(s, s.at, table + ", \"free\": true"), "with one place free it finds none");
            press(here, hand(s, of(Items.BEEF)), 5);
            s.check(!finds(s, s.at, table + ", \"free\": true") && finds(s, s.at, table), "a full table has a place free, or is none");
            s.ok("");
        });
    }
}
