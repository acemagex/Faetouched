package dev.acemagex.handandhearth.site;

import static dev.acemagex.handandhearth.test.Acts.fallen;
import static dev.acemagex.handandhearth.test.Acts.half;
import static dev.acemagex.handandhearth.test.Acts.hand;
import static dev.acemagex.handandhearth.test.Acts.handler;
import static dev.acemagex.handandhearth.test.Acts.of;
import static dev.acemagex.handandhearth.test.Acts.pass;
import static dev.acemagex.handandhearth.test.Acts.person;
import static dev.acemagex.handandhearth.test.Acts.sweep;
import static dev.acemagex.handandhearth.test.Acts.use;

import com.google.gson.JsonElement;
import com.mojang.serialization.DataResult;
import dev.acemagex.handandhearth.HearthBlocks;
import dev.acemagex.handandhearth.host.SlotsParts;
import dev.acemagex.handandhearth.test.Acts;
import dev.acemagex.handandhearth.test.Scene;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.helve.api.HelveApi;
import dev.acemagex.helve.api.Hold;
import dev.acemagex.helve.api.Look;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.api.Use;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The process site's server rows (docs/testing.md). Under Heddle's test switch only. Helve takes no click from a stand-in, so a
 * row asks the site what Helve would, in Helve's order; the key held down is for a real client.
 */
public final class SiteRows {

    private static final String WHEEL = SlotsParts.handle("wheel");
    /** The wheel as an anvil: so many strokes with shears, each of them eaten. */
    private static final ResourceLocation ANVIL = ResourceLocation.fromNamespaceAndPath("handandhearth", "trial_wheel");
    private static final String STROKES = """
            { "format": 1, "pools": { "strokes": { "holds": 5 } }, "handles": { "wheel": { "fills": "strokes", "gives": 1, "every": 5, "with": "minecraft:shears" } } }""";
    private static final String BEATEN = """
            { "format": 1, "at": ["handandhearth:trial_wheel"], "takes": "minecraft:brick", "stages": [{ "name": "beaten",
              "doses": [{ "name": "blows", "gains": 1, "eats": "strokes", "right": { "min": 3 }, "most": 3 }], "lift": { "right": { "item": "minecraft:flower_pot" } } }] }""";

    /** Clay in a clam after 100 ticks, by itself; the same by another file; and a brick that is laid there. */
    private static final ResourceLocation GROWS = ResourceLocation.fromNamespaceAndPath("handandhearth", "row_grows");
    private static final String GROWS_FILE = """
            { "format": 1, "at": ["handandhearth:trial_clam"], "stages": [{ "name": "growing", "doses": [{ "name": "time", "gains": 1, "right": { "min": 100 } }],
              "lift": { "right": { "item": "minecraft:clay_ball", "count": 2, "run": { "type": "row" } } } }] }""";
    private static final ResourceLocation RENAMED = ResourceLocation.fromNamespaceAndPath("handandhearth", "row_renamed");
    private static final ResourceLocation LAID = ResourceLocation.fromNamespaceAndPath("handandhearth", "row_laid");
    private static final String LAID_FILE = """
            { "format": 1, "at": ["handandhearth:trial_clam"], "takes": "minecraft:brick", "stages": [{ "name": "lying", "doses": [{ "name": "time", "gains": 1, "right": { "min": 100 } }],
              "lift": { "right": { "item": "minecraft:flower_pot" } } }] }""";
    /** The wheel again, with sticks to wind it up as well, and wool that is string after 100 ticks. */
    private static final ResourceLocation SHUNS = ResourceLocation.fromNamespaceAndPath("handandhearth", "row_shuns");
    private static final String SHUNS_STATION = """
            { "format": 1, "machines": %s, "pools": { "spin": { "holds": 200, "fills": [{ "item": "minecraft:stick", "gives": 20 }] } }, "handles": { "wheel": { "fills": "spin", "gives": 20 } } }""";
    private static final String SHUNS_FILE = """
            { "format": 1, "at": ["handandhearth:trial_wheel"], "takes": "minecraft:white_wool", "stages": [{ "name": "lying", "doses": [{ "name": "time", "gains": 1, "right": { "min": 100 } }],
              "lift": { "right": { "item": "minecraft:string" } } }] }""";
    /** What whoever hears of the clay does; each once. */
    private static Runnable heard = () -> { };

    private record Hears(JsonElement source) implements Outcome {
        @Override
        public void apply(final RuleContext ctx, final Outputs outputs) {
            final Runnable now = heard;
            heard = () -> { };
            now.run();
        }
    }

    private SiteRows() {
    }

    public static void all(final Map<String, Consumer<Scene>> rows) {
        rows.put("cranks", SiteRows::cranks);
        rows.put("strokes", SiteRows::strokes);
        rows.put("wards", SiteRows::wards);
        rows.put("floods", SiteRows::floods);
        rows.put("grows", SiteRows::grows);
        rows.put("anchors", SiteRows::anchors);
        rows.put("reaps", SiteRows::reaps);
    }

    /** After every older row, whose places stay where they were. */
    public static void more(final Map<String, Consumer<Scene>> rows) {
        rows.put("shuns-site", SiteRows::shuns);
    }

    // ---- the place -----------------------------------------------------------------------------------------------------

    private static void set(final Scene s, final BlockState state, final Consumer<SiteEntity> then) {
        s.level.setBlock(s.at, state.setValue(SiteBlock.FACING, Direction.SOUTH), 3);
        s.later(3, () -> then.accept(at(s)));
    }

    private static void wheel(final Scene s, final Consumer<SiteEntity> then) {
        set(s, HearthBlocks.TRIAL_WHEEL.get().defaultBlockState(), then);
    }

    private static SiteEntity at(final Scene s) {
        s.check(s.level.getBlockEntity(s.at) instanceof SiteEntity, "no site stands there but " + s.level.getBlockState(s.at));
        return (SiteEntity) s.level.getBlockEntity(s.at);
    }

    private static SurfaceId id(final SiteEntity here) {
        return new SurfaceId(SiteEntity.ASKER, here.getBlockPos());
    }

    private static Use on(final SiteEntity here, final ServerPlayer p, final String part) {
        return new Use(p, id(here), part, Use.Phase.PRESS);
    }

    /** The use key held on a part for so many full holds, as Helve hands it over; how many of them it was let. */
    private static int held(final SiteEntity here, final ServerPlayer p, final String part, final int times) {
        final Use use = on(here, p, part);
        here.parts().beforeUse(use);
        if (!here.parts().mayUse(use).yes()) return -1;
        here.parts().used(use);
        int n = 0;
        while (n < times && here.parts().mayUse(use.at(Use.Phase.HELD)).yes()) {
            here.parts().used(use.at(Use.Phase.HELD));
            n++;
        }
        here.parts().used(use.at(Use.Phase.END));
        return n;
    }

    private static ItemStack press(final SiteEntity here, final ServerPlayer p) {
        held(here, p, "slot_0", 0);
        return p.getMainHandItem();
    }

    private static List<String> words(final Look look) {
        return look.words().stream().map(c -> c.getContents() instanceof final TranslatableContents t ? t.getKey() : c.getString()).toList();
    }

    private static Object told(final Component line) {
        return ((TranslatableContents) line.getContents()).getArgs()[0];
    }

    private static boolean working(final Scene s) {
        return s.level.getBlockState(s.at).getValue(SiteBlock.WORKING);
    }

    private static int compared(final Scene s) {
        return s.level.getBlockState(s.at).getAnalogOutputSignal(s.level, s.at);
    }

    // ---- handles -------------------------------------------------------------------------------------------------------

    /** Each full turn fills the pool, a tap does not; the work goes on while it lasts, and the block shows it. */
    private static void cranks(final Scene s) {
        wheel(s, here -> {
            s.check(HelveApi.surfaces().get(s.level, id(here)).isPresent() && here.handles().containsKey("wheel"), "its handle is not in the world");
            final FakePlayer p = hand(s, ItemStack.EMPTY);
            s.check(here.parts().hold(on(here, p, WHEEL)).equals(Hold.every(10)) && here.parts().hold(on(here, p, "slot_0")).equals(Hold.NONE), "a turn takes " + here.parts().hold(on(here, p, WHEEL)));
            s.check(held(here, p, WHEEL, 0) == 0 && here.in("spin") == 0 && !working(s), "a tap turned it: " + here.in("spin"));
            press(here, hand(s, of(Items.WHITE_WOOL)));
            pass(here, 50);
            s.check(here.work(0).orElseThrow().dose("twist") == 0, "with nobody at the wheel it has spun " + here.work(0));

            s.check(held(here, p, WHEEL, 3) == 3 && here.in("spin") == 60_000 && working(s), "three turns wound it up to " + here.in("spin"));
            final Look look = here.parts().look(p, WHEEL);
            s.check(words(look).equals(List.of("handandhearth.handle." + here.handles().keySet().iterator().next(), "handandhearth.turning.full")) && told(look.words().get(1)).equals(30L), "it says " + look.words());
            pass(here, 100);
            s.check(here.work(0).orElseThrow().dose("twist") == 60_000 && here.in("spin") == 0 && !working(s), "wound up for 60 ticks it has spun " + here.work(0));

            s.check(held(here, p, WHEEL, 12) == 12 && here.in("spin") == 200_000, "twelve turns wound it up to " + here.in("spin"));
            s.check(half(press(here, hand(s, ItemStack.EMPTY)), Items.WHITE_WOOL, "spinning", 60, "twist"), "half spun it does not remember");
            press(here, hand(s, of(Items.WHITE_WOOL)));
            pass(here, 200);
            final ItemStack thread = press(here, hand(s, ItemStack.EMPTY));
            s.check(thread.is(Items.STRING) && thread.getCount() == 4, "spun it came off as " + thread);

            for (int n = 0; n < 12; n++) here.turned(here.handle("wheel").orElseThrow());
            s.check(use(s, hand(s, of(Items.DIRT)), s.at).getCount() == 1 && s.level.getBlockState(s.at.above()).isAir(), "a machine at a full wheel placed what it held");
            pass(here, 400);

            // turned about, its handle is on the other side
            final Vec3 before = here.handles().get("wheel").box().getCenter();
            s.level.setBlock(s.at, s.level.getBlockState(s.at).setValue(SiteBlock.FACING, Direction.NORTH), 3);
            s.check(here.handles().get("wheel").box().getCenter().distanceTo(before) > 0.4 && here.parts().there(), "turned about, its handle is where it was");

            s.check(held(here, p, WHEEL, 1) == 1 && working(s), "after one more turn it stands still");
            s.later(45, () -> {
                s.check(!working(s), "25 ticks after it ran dry it still turns");
                s.ok("");
            });
        });
    }

    /** A handle that takes a tool wears it by one for each turn that filled anything; a machine's click is one turn, a player's none. */
    private static void strokes(final Scene s) {
        Acts.files(s, Map.of(ANVIL, STROKES), Map.of(ResourceLocation.fromNamespaceAndPath("handandhearth", "row_beaten"), BEATEN), json -> DataResult.error(() -> "no outcomes here"));
        wheel(s, here -> {
            final FakePlayer bare = hand(s, ItemStack.EMPTY);
            s.check(held(here, bare, WHEEL, 1) == -1 && here.in("strokes") == 0, "an empty hand worked it");
            s.check(here.parts().mayUse(on(here, bare, WHEEL)).reason().isPresent() && words(here.parts().look(bare, WHEEL)).contains("handandhearth.turning.wants"), "nobody is told that it takes a tool");
            final FakePlayer p = hand(s, of(Items.SHEARS));
            s.check(!words(here.parts().look(p, WHEEL)).contains("handandhearth.turning.wants"), "with the tool it asks for another");
            s.check(held(here, p, WHEEL, 3) == 3 && here.in("strokes") == 3000 && p.getMainHandItem().getDamageValue() == 3, "three strokes: " + here.in("strokes") + ", worn by " + p.getMainHandItem().getDamageValue());
            held(here, p, WHEEL, 4);
            s.check(here.in("strokes") == 5000 && p.getMainHandItem().getDamageValue() == 5, "with room for two of four strokes it is worn by " + p.getMainHandItem().getDamageValue());

            press(here, hand(s, of(Items.BRICK)));
            pass(here, 20);
            s.check(here.in("strokes") == 2000 && here.finished(0), "three strokes are not what it took: " + here.work(0) + ", " + here.in("strokes") + " left");
            s.check(press(here, hand(s, ItemStack.EMPTY)).is(Items.FLOWER_POT), "beaten it gives something else");

            final FakePlayer machine = hand(s, of(Items.SHEARS));
            s.check(use(s, machine, s.at).getDamageValue() == 1 && here.in("strokes") == 3000, "a machine's click made it " + here.in("strokes"));
            use(s, hand(s, of(Items.STICK)), s.at);
            use(s, hand(s, ItemStack.EMPTY), s.at);
            s.check(here.in("strokes") == 3000, "a machine without the tool made it " + here.in("strokes"));
            s.ok("");
        });
    }

    /** Behind a guard nobody turns it: not at the press, not at the next turn, and no machine. */
    private static void wards(final Scene s) {
        wheel(s, here -> {
            final FakePlayer p = hand(s, ItemStack.EMPTY);
            Acts.shut(s, s.at, TouchKind.INTERACT);
            s.check(held(here, p, WHEEL, 2) == -1 && here.parts().mayUse(on(here, p, WHEEL)).reason().isPresent(), "a hand turned it behind a guard, or is not told why it may not");
            use(s, hand(s, ItemStack.EMPTY), s.at);
            s.check(here.in("spin") == 0, "a machine turned it behind a guard: " + here.in("spin"));
            Acts.open();
            final Use use = on(here, p, WHEEL);
            s.check(here.parts().mayUse(use).yes(), "open again it cannot be turned");
            here.parts().used(use);
            here.parts().used(use.at(Use.Phase.HELD));
            Acts.shut(s, s.at, TouchKind.INTERACT);
            s.check(!here.parts().mayUse(use.at(Use.Phase.HELD)).yes() && here.in("spin") == 20_000, "a guard who comes while it is turned does not stop it");
            s.ok("");
        });
    }

    // ---- for hands alone -----------------------------------------------------------------------------------------------

    private static void let(final Scene s, final boolean machines) {
        Acts.files(s, Map.of(ANVIL, SHUNS_STATION.formatted(machines)), Map.of(SHUNS, SHUNS_FILE), json -> DataResult.error(() -> "no outcomes here"));
    }

    /** Where the file keeps machines out none turns the handle, fills the pool or reaches a place, and its click is as on any other block; a hand works as ever. */
    private static void shuns(final Scene s) {
        let(s, false);
        wheel(s, here -> {
            final IItemHandler h = handler(s, s.at);
            use(s, hand(s, ItemStack.EMPTY), s.at);
            s.check(here.in("spin") == 0, "a machine turned it: " + here.in("spin"));
            s.check(use(s, hand(s, of(Items.DIRT)), s.at).isEmpty() && s.level.getBlockState(s.at.above()).is(Blocks.DIRT), "a machine's dirt was not placed against it");
            s.level.setBlock(s.at.above(), Blocks.AIR.defaultBlockState(), 3);
            s.check(held(here, person(s, ItemStack.EMPTY), WHEEL, 1) == 1 && here.in("spin") == 20_000, "a hand turned it up to " + here.in("spin"));

            s.check(use(s, hand(s, of(Items.STICK)), s.at).getCount() == 1 && h.insertItem(here.count(), of(Items.STICK), false).getCount() == 1 && here.in("spin") == 20_000, "a machine filled it up to " + here.in("spin"));
            s.check(!h.isItemValid(here.count(), of(Items.STICK)), "a machine is told that sticks go into its pool");
            s.check(use(s, person(s, of(Items.STICK)), s.at).isEmpty() && here.in("spin") == 40_000, "a hand filled it up to " + here.in("spin"));

            s.check(h.insertItem(0, of(Items.WHITE_WOOL), false).getCount() == 1 && here.free(0), "a machine laid wool there");
            s.check(press(here, person(s, of(Items.WHITE_WOOL))).isEmpty() && !here.free(0), "a hand laid no wool there");
            pass(here, 100);
            s.check(h.extractItem(0, 1, false).isEmpty() && press(here, person(s, ItemStack.EMPTY)).is(Items.STRING), "a machine took the string, or a hand did not");

            let(s, true);
            use(s, hand(s, ItemStack.EMPTY), s.at);
            s.check(here.in("spin") == 60_000 && h.insertItem(here.count(), of(Items.STICK), false).isEmpty(), "let in again a machine turned it up to " + here.in("spin"));
            s.ok("");
        });
    }

    // ---- water ---------------------------------------------------------------------------------------------------------

    /** Placed in water it stands in it, and the water flows on from there; placed in the dry it does not. */
    private static void floods(final Scene s) {
        final Block block = HearthBlocks.TRIAL_WHEEL.get();
        final FakePlayer p = hand(s, of(block.asItem()));
        final BlockPlaceContext here = new BlockPlaceContext(s.level, p, InteractionHand.MAIN_HAND, p.getMainHandItem(), new BlockHitResult(Vec3.atCenterOf(s.at), Direction.UP, s.at.below(), false));
        s.check(!block.getStateForPlacement(here).getValue(SiteBlock.WATERLOGGED), "in the dry it stands in water");
        s.level.setBlock(s.at, Blocks.WATER.defaultBlockState(), 3);
        final BlockState wet = block.getStateForPlacement(here);
        s.check(wet.getValue(SiteBlock.WATERLOGGED) && wet.getValue(SiteBlock.FACING) == p.getDirection().getOpposite(), "in water it is placed as " + wet);
        // set into air: real water that stood there would leave a tick behind, and with it flow on by itself
        s.level.setBlock(s.at, Blocks.AIR.defaultBlockState(), 3);
        s.until(40, () -> !s.level.getFluidTicks().hasScheduledTick(s.at, Fluids.WATER), "the real water to be done", () -> {
            s.level.setBlock(s.at, wet, 3);
            s.check(s.level.getFluidState(s.at).isSource() && !s.level.getFluidTicks().hasScheduledTick(s.at, Fluids.WATER), "it stands in no water, or that flows already");
            // a block set beside it, as anything might be: only then is the water asked to flow
            s.level.setBlock(s.at.west(), Blocks.STONE.defaultBlockState(), 3);
            s.until(40, () -> s.level.getFluidState(s.at.east()).is(FluidTags.WATER), "its water to flow on", () -> s.ok(""));
        });
    }

    // ---- what grows ----------------------------------------------------------------------------------------------------

    /** What begins by itself grows with nothing laid there, as its place lets it; nobody takes it before it is done, and the next begins once it is taken. */
    private static void grows(final Scene s) {
        final BlockState clam = HearthBlocks.TRIAL_CLAM.get().defaultBlockState().setValue(SiteBlock.WATERLOGGED, true);
        // it reads the site, whose side it stands on
        s.level.setBlock(s.at.east(), Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.WEST), 3);
        set(s, clam, here -> {
            here.look();
            s.check(!here.free(0) && here.lying() == 0 && compared(s) == 0, "nothing grows, or it counts already: " + here.work(0) + ", " + compared(s));
            pass(here, 600);
            final IItemHandler h = handler(s, s.at);
            s.check(press(here, hand(s, ItemStack.EMPTY)).isEmpty() && h.extractItem(0, 64, false).isEmpty() && here.work(0).isPresent(), "half grown it was taken");
            final List<String> words = words(here.parts().look(hand(s, ItemStack.EMPTY), "slot_0"));
            s.check(words.equals(List.of("handandhearth.telling.stands.too_little", "handandhearth.telling.next.right")), "half grown it says " + words);
            s.check(here.part(0).model().isEmpty(), "half grown it is drawn as " + here.part(0).model());

            // it goes by that from the very tick on
            s.level.setBlock(s.at, s.level.getBlockState(s.at).setValue(SiteBlock.WATERLOGGED, false), 3);
            final long dry = here.work(0).orElseThrow().dose("nacre");
            pass(here, 2000);
            s.check(here.work(0).orElseThrow().dose("nacre") == dry && dry >= 600_000, "in the dry it grew from " + dry + " to " + here.work(0));
            s.level.setBlock(s.at, s.level.getBlockState(s.at).setValue(SiteBlock.WATERLOGGED, true), 3);
            pass(here, 600);
            s.check(here.finished(0) && here.lying() == 1 && compared(s) == 15, "grown it counts as " + here.lying() + ": " + here.work(0));
            s.check(words(here.parts().look(hand(s, ItemStack.EMPTY), "slot_0")).getFirst().equals("item.minecraft.prismarine_crystals") && here.part(0).model().isPresent(), "grown it is not shown");
            s.until(10, () -> s.level.getBlockEntity(s.at.east()) instanceof final ComparatorBlockEntity c && c.getOutputSignal() == 15, "a comparator to be told", () -> taken(s, here, h));
        });
    }

    private static void taken(final Scene s, final SiteEntity here, final IItemHandler h) {
        final ItemStack crystals = press(here, hand(s, ItemStack.EMPTY));
        s.check(crystals.is(Items.PRISMARINE_CRYSTALS) && crystals.getCount() == 2 && here.free(0), "a hand took " + crystals);
        pass(here, 1300);
        s.check(h.extractItem(0, 64, false).getCount() == 2 && here.lying() == 0, "the next is not a machine's to take: " + here.work(0));
        pass(here, 1300);
        sweep(s);
        s.level.setBlock(s.at, Blocks.AIR.defaultBlockState(), 3);
        s.check(fallen(s, i -> i.is(Items.PRISMARINE_CRYSTALS)) == 2 && fallen(s, i -> true) == 2, "of one grown " + fallen(s, i -> true) + " fell");
        sweep(s);
        set(s, HearthBlocks.TRIAL_CLAM.get().defaultBlockState().setValue(SiteBlock.WATERLOGGED, true), young -> {
            pass(young, 300);
            s.check(young.work(0).isPresent(), "a new one grows nothing");
            s.level.setBlock(s.at, Blocks.AIR.defaultBlockState(), 3);
            s.check(fallen(s, i -> true) == 0, "what still grew fell");
            s.ok("");
        });
    }

    /** Set by the world itself, which tells no block that it was placed: it begins with its chunk, and is looked at from then on. */
    private static void anchors(final Scene s) {
        final BlockPos at = s.at;
        final LevelChunk chunk = s.level.getChunkAt(at);
        final BlockState clam = HearthBlocks.TRIAL_CLAM.get().defaultBlockState().setValue(SiteBlock.WATERLOGGED, true);
        chunk.getSection(chunk.getSectionIndex(at.getY())).setBlockState(at.getX() & 15, at.getY() & 15, at.getZ() & 15, clam);
        // as a chunk is when it has just been made: the block entity is no more than a note to make one
        final CompoundTag note = new CompoundTag();
        note.putInt("x", at.getX());
        note.putInt("y", at.getY());
        note.putInt("z", at.getZ());
        note.putString("id", "DUMMY");
        chunk.setBlockEntityNbt(note);
        s.check(!s.level.getBlockTicks().hasScheduledTick(at, clam.getBlock()), "it was told that it was placed, so this shows nothing");
        at(s);
        s.until(20, () -> s.level.getBlockTicks().hasScheduledTick(at, clam.getBlock()), "its first tick", () -> s.until(250, () -> at(s).work(0).isPresent(), "it to begin by itself", () -> copied(s)));
    }

    /** In a structure it is as it was when that was saved, whenever and wherever it is set: the time since is not its own. */
    private static void copied(final Scene s) {
        final SiteEntity here = at(s);
        here.older(5000);
        final StructureTemplate saved = new StructureTemplate();
        saved.fillFromWorld(s.level, s.at, new Vec3i(1, 1, 1), false, null);
        final BlockPos other = s.at.offset(2, 0, 0);
        saved.placeInWorld(s.level, other, other, new StructurePlaceSettings(), s.level.random, 2);
        here.look();
        s.check(here.finished(0), "after 5000 ticks it has " + here.work(0));
        s.check(s.level.getBlockEntity(other) instanceof SiteEntity, "in the place of its copy there is " + s.level.getBlockState(other));
        final SiteEntity copy = (SiteEntity) s.level.getBlockEntity(other);
        copy.look();
        final long grown = copy.work(0).orElseThrow().dose("nacre");
        pass(copy, 100);
        s.check(grown < 300_000 && copy.work(0).orElseThrow().dose("nacre") == grown + 100_000, "its copy had grown for " + grown + ", and 100 ticks later has " + copy.work(0));
        s.ok("");
    }

    /** Whoever hears that something grown is made may take the block, or the thing itself: nothing fails, and nobody has it twice. What no file knows any more makes room. */
    private static void reaps(final Scene s) {
        s.afterwards(() -> heard = () -> { });
        grown(s, Map.of(GROWS, GROWS_FILE));
        final BlockState clam = HearthBlocks.TRIAL_CLAM.get().defaultBlockState();
        set(s, clam, first -> {
            pass(first, 100);
            sweep(s);
            heard = () -> s.level.setBlock(s.at, Blocks.AIR.defaultBlockState(), 3);
            final int got = handler(s, s.at).extractItem(0, 1, true).getCount();
            s.check(got == 0 && fallen(s, i -> i.is(Items.CLAY_BALL)) == 2, "from a clam that was taken away a machine was offered " + got + ", and " + fallen(s, i -> i.is(Items.CLAY_BALL)) + " fell");
            sweep(s);
            set(s, clam, second -> {
                pass(second, 100);
                final List<ItemStack> inner = new ArrayList<>();
                heard = () -> second.lift(0, null).ifPresent(inner::add);
                final ItemStack outer = handler(s, s.at).extractItem(0, 64, false);
                s.check(inner.size() == 1 && inner.getFirst().getCount() == 2 && outer.isEmpty(), "whoever heard of it took " + inner + ", and the machine " + outer);
                pass(second, 50);
                forgets(s, second);
            });
        });
    }

    private static void forgets(final Scene s, final SiteEntity here) {
        s.check(!here.free(0) && here.work(0).orElseThrow().process().equals(GROWS.toString()), "nothing grows anew: " + here.work(0));
        grown(s, Map.of(RENAMED, GROWS_FILE));
        pass(here, 1);
        s.check(here.work(0).orElseThrow().process().equals(RENAMED.toString()), "by a file with another name nothing grows but " + here.work(0));
        grown(s, Map.of(LAID, LAID_FILE));
        s.check(here.free(0) && here.telling(0).isEmpty() && here.lying() == 0, "what no file knows is still there: " + here.telling(0));
        press(here, hand(s, of(Items.BRICK)));
        s.check(!here.free(0) && here.work(0).orElseThrow().process().equals(LAID.toString()), "a brick was not laid where it grew: " + here.work(0));
        s.check(press(here, hand(s, ItemStack.EMPTY)).is(Items.BRICK), "the brick does not come off");
        s.ok("");
    }

    private static void grown(final Scene s, final Map<ResourceLocation, String> processes) {
        Acts.files(s, Map.of(), processes, json -> DataResult.success(new Hears(json)));
    }
}
