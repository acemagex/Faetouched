package dev.acemagex.handandhearth.test;

import static dev.acemagex.handandhearth.test.Acts.hand;
import static dev.acemagex.handandhearth.test.Acts.handler;
import static dev.acemagex.handandhearth.test.Acts.of;
import static dev.acemagex.handandhearth.test.Acts.pass;
import static dev.acemagex.handandhearth.test.Acts.use;

import dev.acemagex.handandhearth.data.HearthData;
import dev.acemagex.handandhearth.host.HostEntity;
import dev.acemagex.handandhearth.site.SiteBlock;
import dev.acemagex.handandhearth.site.SiteEntity;
import dev.acemagex.handandhearth.stack.Heaps;
import dev.acemagex.handandhearth.stack.StackBlock;
import dev.acemagex.handandhearth.stack.StackEntity;
import dev.acemagex.handandhearth.surface.SurfaceEntity;
import dev.acemagex.handandhearth.vessel.Body;
import dev.acemagex.handandhearth.vessel.VesselBlock;
import dev.acemagex.handandhearth.vessel.VesselEntity;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * The row of the stations that a startup script made (testing/scripts), for a server with KubeJS: testing/world-scripts.json,
 * and never among the others, which run without it. Under Heddle's test switch only.
 */
public final class ScriptRows {

    /** One station: its block's name, and what is to be seen of it. */
    private record Made(String name, Consumer<HostEntity> seen) { }

    private ScriptRows() {
    }

    public static void all(final Map<String, Consumer<Scene>> rows) {
        rows.put("scripted", ScriptRows::scripted);
    }

    /** One of each kind has what its script said of it, and its file's work goes on in it. */
    private static void scripted(final Scene s) {
        final Queue<Made> all = new ArrayDeque<>(List.of(new Made("rack", here -> rack(s, here)), new Made("heap", here -> heap(s, here)), new Made("bench", here -> bench(s, here)),
                new Made("tub", here -> tub(s, here)), new Made("wheel", here -> wheel(s, here))));
        next(s, all);
    }

    private static void next(final Scene s, final Queue<Made> rest) {
        final Made m = rest.poll();
        if (m == null) {
            s.ok("");
            return;
        }
        final ResourceLocation id = ResourceLocation.fromNamespaceAndPath("hearth_scripts", m.name());
        final Block block = BuiltInRegistries.BLOCK.getOptional(id).orElse(Blocks.AIR);
        s.check(block != Blocks.AIR, "no script made " + id);
        s.check(HearthData.server().definitions().stations().containsKey(id), "the file of " + id + " has not loaded");
        // a heap begins with what is laid there: one without a layer is gone at its first look
        if (block instanceof final StackBlock heap && !heap.stays()) s.check(Heaps.pile(s.level, s.at, heap, of(Items.BRICK), false).isEmpty(), "no brick began " + id);
        else s.level.setBlock(s.at, block.defaultBlockState(), 3);
        s.later(3, () -> {
            s.check(s.level.getBlockEntity(s.at) instanceof HostEntity, "nothing keeps what lies in " + id);
            m.seen().accept((HostEntity) s.level.getBlockEntity(s.at));
            s.level.removeBlock(s.at, false);
            next(s, rest);
        });
    }

    private static void is(final Scene s, final HostEntity here, final Class<?> kind, final int slots) {
        s.check(kind.isInstance(here) && here.count() == slots, here.getBlockState() + " is a " + here.getClass().getSimpleName() + " of " + here.count());
    }

    /** What is laid in the first slot is done after its file's 100 ticks. */
    private static void works(final Scene s, final HostEntity here) {
        s.check(here.work(0).isPresent(), "nothing began in " + here.getBlockState());
        pass(here, 100);
        // a heap's has lain there for a few ticks more
        final long time = here.work(0).orElseThrow().dose("time");
        s.check(here.telling(0).size() >= 2 && time >= 100_000 && time <= 105_000, "after 100 ticks " + here.getBlockState() + " has " + here.work(0));
    }

    /** Only a pickaxe takes a layer off, and the item is there to place it with. */
    private static void rack(final Scene s, final HostEntity here) {
        is(s, here, StackEntity.class, StackBlock.MOST);
        s.check(here.getBlockState().getBlock().asItem() != Items.AIR && ((StackBlock) here.getBlockState().getBlock()).stays(), "the rack has no item, or does not stay");
        use(s, hand(s, of(Items.BRICK)), s.at);
        works(s, here);
        s.check(use(s, hand(s, ItemStack.EMPTY), s.at).isEmpty() && here.lies(0), "it came off the rack by hand");
        use(s, hand(s, of(Items.IRON_PICKAXE)), s.at);
        s.check(!here.lies(0), "it did not come off the rack with a pickaxe");
    }

    private static void heap(final Scene s, final HostEntity here) {
        is(s, here, StackEntity.class, StackBlock.MOST);
        s.check(here.getBlockState().getBlock().asItem() == Items.AIR && !((StackBlock) here.getBlockState().getBlock()).stays(), "the heap has an item, or stays when it is empty");
        s.check(here.getBlockState().is(BlockTags.MINEABLE_WITH_SHOVEL), "the tag its script gave the heap is not there");
        works(s, here);
    }

    /** Three by two places, half a block high, and as hard as the script has it. */
    private static void bench(final Scene s, final HostEntity here) {
        is(s, here, SurfaceEntity.class, 6);
        s.check(here.getBlockState().getShape(s.level, s.at).max(Direction.Axis.Y) == 0.5, "the bench is " + here.getBlockState().getShape(s.level, s.at) + " high");
        s.check(here.getBlockState().getDestroySpeed(s.level, s.at) == 2, "the bench is as hard as " + here.getBlockState().getDestroySpeed(s.level, s.at));
        s.check(handler(s, s.at).insertItem(0, of(Items.BRICK), false).isEmpty(), "no brick went on the bench");
        works(s, here);
    }

    private static void tub(final Scene s, final HostEntity here) {
        is(s, here, VesselEntity.class, 1);
        final Body body = ((VesselBlock) here.getBlockState().getBlock()).body();
        s.check(body.equals(new Body(0.75, 0.0625, 3000, true)), "the tub is " + body);
        s.check(handler(s, s.at).insertItem(0, of(Items.BRICK), false).isEmpty(), "no brick went into the tub");
        works(s, here);
    }

    private static void wheel(final Scene s, final HostEntity here) {
        is(s, here, SiteEntity.class, 2);
        s.check(((SiteBlock) here.getBlockState().getBlock()).layout().handles().keySet().equals(Set.of("crank")), "the wheel has " + ((SiteBlock) here.getBlockState().getBlock()).layout());
        s.check(here.mayTurn(hand(s, of(Items.STICK)), "crank").yes() && here.turned(here.handle("crank").orElseThrow()) && here.in("spin") == 5_000, "a turn of the crank gave " + here.in("spin"));
        s.check(handler(s, s.at).insertItem(0, of(Items.BRICK), false).isEmpty(), "no brick went on the wheel");
        works(s, here);
    }
}
