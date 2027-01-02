package trulytiny;

import com.google.gson.JsonObject;
import dev.acemagex.dwindle.cells.Spot;
import dev.acemagex.dwindle.cells.TinyBlock;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.hands.Heap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * A tiny player furnishes a wall with the real buttons: double doors, torches, a ladder, a lever, a lantern, candles, a chest and a pot.
 * Then the doors open, the chest is taken with what lies in it, a torch falls with its wall. How they look, by day and by night, and how
 * heaps of them look in the hand and in the bag, is for eyes.
 */
final class Smalls {

    private static final int X = 380, Y = -60, Z = 300;
    /** The real block with the wall; the player stands in the one before it, looking north. */
    private static final BlockPos IN = new BlockPos(X, Y, Z - 1);
    /** The row of whole tiny blocks the wall stands in; its front is at the next one. */
    private static final int WALL = 11, FRONT = WALL + 1;

    private final Driver d;
    private final Scene scene;
    private final Building hand;
    private final Minecraft mc = Minecraft.getInstance();

    Smalls(final Driver d, final Scene scene) {
        this.d = d;
        this.scene = scene;
        this.hand = new Building(d, scene);
    }

    void script() {
        final JsonObject o = Driver.part("small");
        d.section("the wall");
        d.command("gamemode survival @s");
        d.server(() -> {
            wall();
            final List<ItemStack> bag = Driver.player().getInventory().items;
            bag.clear();
            final Item[] all = {Items.OAK_DOOR, Items.TORCH, Items.LADDER, Items.LEVER, Items.LANTERN, Items.CHEST, Items.FLOWER_POT, Items.POPPY, Items.CANDLE};
            for (int i = 0; i < all.length; i++) bag.set(i, new ItemStack(all[i], all[i].getDefaultMaxStackSize() > 1 ? 16 : 1));
        });
        scene.place(X + 0.5, Y, Z + 0.1, 180, 0, false);
        d.command("dwindle @s");
        d.until(() -> mc.player.getScale() < 0.1);
        d.client(() -> mc.options.hideGui = false);
        d.ticks(20);

        d.section("set down");
        sets(o, "a door", 0, 8.25, 0, 11.75, () -> at(16, 0, 23).getBlock() instanceof DoorBlock && at(16, 1, 23).getBlock() instanceof DoorBlock);
        sets(o, "a second door", 0, 8.75, 0, 11.75, () -> at(17, 0, 23).getBlock() instanceof DoorBlock && at(17, 1, 23).getBlock() instanceof DoorBlock);
        sets(o, "a torch on the wall", 1, 6.25, 1.25, FRONT, () -> at(12, 2, 24).is(Blocks.WALL_TORCH));
        sets(o, "a torch on the ground", 1, 5.25, 0, 14.25, () -> at(10, 0, 28).is(Blocks.TORCH));
        for (int i = 0; i < 4; i++) {
            final int y = i;
            sets(o, "ladder " + (i + 1), 2, 10.25, i * 0.5 + 0.25, FRONT, () -> at(20, y, 24).is(Blocks.LADDER));
        }
        sets(o, "a lever", 3, 7.25, 1.25, FRONT, () -> at(14, 2, 24).is(Blocks.LEVER));
        sets(o, "a lantern", 4, 9.25, 2, 12.75, () -> at(18, 3, 25).is(Blocks.LANTERN) && at(18, 3, 25).getValue(LanternBlock.HANGING));
        sets(o, "a chest", 5, 6.25, 0, 14.25, () -> at(12, 0, 28).is(Blocks.CHEST));
        sets(o, "a pot", 6, 10.25, 0, 14.25, () -> at(20, 0, 28).is(Blocks.FLOWER_POT));
        sets(o, "a flower in it", 7, 10.25, 0.1, 14.34, () -> at(20, 0, 28).is(Blocks.POTTED_POPPY));
        sets(o, "a candle", 8, 11.25, 0.5, 13.75, () -> at(22, 1, 27).is(Blocks.CANDLE));
        sets(o, "a second candle", 8, 11.25, 0.6, 13.75, () -> at(22, 1, 27).is(Blocks.CANDLE) && at(22, 1, 27).getValue(CandleBlock.CANDLES) == 2);
        d.server(() -> {
            Driver.player().getInventory().setItem(7, new ItemStack(Items.STICK));
            Driver.player().getInventory().setItem(3, new ItemStack(Items.SOUL_TORCH));
        });
        d.ticks(5);
        sets(o, "the candles are lit", 7, 11.25, 0.6, 13.75, () -> at(22, 1, 27).is(Blocks.CANDLE) && at(22, 1, 27).getValue(CandleBlock.LIT));
        sets(o, "a soul torch", 3, 5.25, 1.25, FRONT, () -> at(10, 2, 24).is(Blocks.SOUL_WALL_TORCH));
        d.client(() -> o.addProperty("doors left", hand.tiny(Items.OAK_DOOR)));
        flames(o);
        hand.aim(IN, 8.5, 0.9, FRONT);
        d.client(() -> Driver.shot("small-all"));
        hand.aim(IN, 6.25, 1.25, FRONT);
        d.client(() -> Driver.shot("small-torch-aimed-at"));

        d.section("used");
        hand.chooses(7);
        click(o, "both doors open", 8.25, 0.4, FRONT, () -> open(16, 0) && open(16, 1) && open(17, 0) && open(17, 1));
        hand.aim(IN, 8.5, 0.6, WALL);
        d.client(() -> Driver.shot("small-doors-open"));
        chest(o);

        d.section("taken up");
        d.client(Moves::grabbed);
        // by the upper half of a leaf; open, it stands at the side of its place
        click(o, "both doors shut", 8.03, 0.4, 11.8, () -> !open(16, 0) && !open(17, 0));
        takes(o, "a door by its upper half", 8.25, 0.75, FRONT, () -> at(16, 0, 23).isAir() && at(16, 1, 23).isAir());
        d.client(() -> {
            o.addProperty("the other leaf stays", at(17, 0, 23).getBlock() instanceof DoorBlock && at(17, 1, 23).getBlock() instanceof DoorBlock);
            o.addProperty("doors then", hand.tiny(Items.OAK_DOOR));
        });
        d.client(() -> o.addProperty("torches", hand.tiny(Items.TORCH)));
        takes(o, "the wall behind the torch", 6.75, 1.6, FRONT, () -> TinyBlock.in(mc.level, IN).state(Spot.whole(6, 1, WALL)).isAir());
        d.client(() -> {
            o.addProperty("the torch falls with it", at(12, 2, 24).isAir());
            o.addProperty("torches then", hand.tiny(Items.TORCH));
            Driver.shot("small-wall-gone");
            Driver.say(o);
        });

        looks("");

        d.section("by night");
        d.server(() -> {
            wall();
            furnish();
        });
        d.command("time set midnight");
        d.ticks(40);
        hand.aim(IN, 8.5, 0.9, FRONT);
        d.client(() -> mc.options.hideGui = true);
        d.ticks(10);
        d.client(() -> Driver.shot("small-by-night"));
        d.section("with shaders");
        d.client(() -> Driver.shaders(true));
        d.ticks(80);
        d.client(() -> Driver.shot("small-by-night-shaders"));
        d.command("time set 6000");
        d.ticks(60);
        d.client(() -> Driver.shot("small-all-shaders"));
        d.client(() -> mc.options.hideGui = false);
        looks("-shaders");
        d.client(() -> Driver.shaders(false));
        d.ticks(40);

        d.section("seen by a large one");
        d.command("dwindle grow");
        d.ticks(20);
        scene.place(X + 0.5, Y, Z + 1.3, 180, 50, false);
        d.ticks(20);
        d.client(() -> {
            mc.options.hideGui = true;
            Driver.shot("small-from-above");
        });
    }

    /** Small things go into the chest and it is taken: they come along, at the size they have. */
    private void chest(final JsonObject o) {
        d.section("the chest");
        final int[] n = {0};
        hand.aim(IN, 6.25, 0.2, 14.47);
        d.client(() -> KeyMapping.click(mc.options.keyUse.getKey()));
        d.until(() -> ++n[0] > 40 || mc.screen instanceof ContainerScreen);
        d.client(() -> o.addProperty("the chest opens", mc.screen instanceof ContainerScreen));
        d.server(() -> {
            if (Driver.player().containerMenu instanceof ChestMenu menu) menu.getContainer().setItem(4, new ItemStack(Items.DIAMOND, 5));
        });
        d.ticks(15);
        d.client(() -> mc.player.closeContainer());
        d.ticks(15);
        d.client(Moves::grabbed);
        takes(o, "the chest", 6.25, 0.2, 14.47, () -> at(12, 0, 28).isAir());
        d.client(() -> o.addProperty("diamonds", mc.player.getInventory().countItem(Items.DIAMOND)));
    }

    /** How many flames burn within two seconds, and the largest, half an edge in blocks. */
    private void flames(final JsonObject o) {
        final int[] n = {0};
        final Map<Object, Float> seen = new HashMap<>();
        d.until(() -> {
            mc.particleEngine.iterateParticles(p -> {
                if (p.getClass().getName().equals("dev.acemagex.dwindle.client.Flame")) seen.merge(p, ((net.minecraft.client.particle.SingleQuadParticle) p).getQuadSize(1), Math::max);
            });
            return ++n[0] > 100;
        });
        d.client(() -> {
            o.addProperty("flames", seen.size());
            o.addProperty("the largest flame", seen.values().stream().max(Float::compare).orElse(0f));
        });
    }

    // ---- how heaps of them look -------------------------------------------------------------------------------------

    private void looks(final String end) {
        d.section("heaps" + end);
        final int wait = end.isEmpty() ? 10 : 30;
        final Item[] all = {Items.OAK_DOOR, Items.TORCH, Items.LADDER, Items.LEVER, Items.LANTERN, Items.CHEST, Items.FLOWER_POT, Items.CANDLE};
        d.server(() -> {
            final Inventory bag = Driver.player().getInventory();
            // the heaps come from the bag into the hand: the real ones go where they lay
            for (int i = 0; i < all.length; i++) {
                for (int j = 9; j < 36; j++) {
                    if (Heap.in(bag.getItem(j)) == null || !Heap.in(bag.getItem(j)).kind().equals(dev.acemagex.dwindle.hands.Pile.kind(all[i]))) continue;
                    final ItemStack was = bag.getItem(i);
                    bag.setItem(i, bag.getItem(j));
                    bag.setItem(j, was);
                }
            }
        });
        d.ticks(5);
        for (final int i : end.isEmpty() ? new int[] {0, 1, 5} : new int[] {0}) {
            hand.chooses(i);
            d.ticks(wait);
            d.client(() -> Driver.shot("small-heap-" + i + end));
        }
        d.client(() -> {
            mc.options.guiScale().set(3);
            mc.resizeDisplay();
            mc.setScreen(new InventoryScreen(mc.player));
            final double scale = mc.getWindow().getGuiScale();
            hand.mouse(((mc.screen.width - 176) / 2.0 + 16) * scale, ((mc.screen.height - 166) / 2.0 + 150) * scale);
        });
        d.ticks(wait);
        d.client(() -> {
            Driver.shot("small-bag" + end);
            mc.setScreen(null);
            mc.options.guiScale().set(1);
            mc.resizeDisplay();
        });
        d.ticks(5);
    }

    // ---- what stands there ------------------------------------------------------------------------------------------

    /** Three high, with a gap for the doors, a stone that juts out under which a lantern can hang, and a slab as a shelf. */
    private static void wall() {
        final Map<Integer, BlockState> all = new HashMap<>();
        for (int x = 5; x <= 11; x++) for (int y = 0; y < 3; y++) if (x != 8 || y != 0) all.put(Spot.whole(x, y, WALL), Blocks.STONE_BRICKS.defaultBlockState());
        all.put(Spot.whole(9, 2, FRONT), Blocks.STONE_BRICKS.defaultBlockState());
        all.put(Spot.whole(11, 0, FRONT + 1), Blocks.OAK_SLAB.defaultBlockState());
        put(all);
    }

    /** What the hand set down, all of it, once more. */
    private static void furnish() {
        final Map<Integer, BlockState> all = new HashMap<>();
        all.put(Spot.small(12, 2, 24), facing(Blocks.WALL_TORCH.defaultBlockState()));
        all.put(Spot.small(10, 2, 24), facing(Blocks.SOUL_WALL_TORCH.defaultBlockState()));
        all.put(Spot.small(18, 3, 25), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        all.put(Spot.small(22, 1, 27), Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 2).setValue(CandleBlock.LIT, true));
        all.put(Spot.small(12, 0, 28), facing(Blocks.CHEST.defaultBlockState()));
        all.put(Spot.small(20, 0, 28), Blocks.POTTED_POPPY.defaultBlockState());
        put(all);
    }

    private static BlockState facing(final BlockState s) {
        return s.setValue(BlockStateProperties.HORIZONTAL_FACING, net.minecraft.core.Direction.SOUTH);
    }

    private static void put(final Map<Integer, BlockState> all) {
        if (!(Scene.level().getBlockEntity(IN) instanceof TinyBlockEntity)) Scene.level().setBlock(IN, TinyBlockEntity.BLOCK.get().defaultBlockState(), 3);
        final TinyBlockEntity here = (TinyBlockEntity) Scene.level().getBlockEntity(IN);
        here.put(here.cells().with(all));
    }

    private BlockState at(final int x, final int y, final int z) {
        return TinyBlock.in(mc.level, IN).state(Spot.small(x, y, z));
    }

    private boolean open(final int x, final int y) {
        return at(x, y, 23).getBlock() instanceof DoorBlock && at(x, y, 23).getValue(DoorBlock.OPEN);
    }

    // ---- the hand ---------------------------------------------------------------------------------------------------

    /** With what lies in this slot, at a place in the real block, counted in tiny blocks. */
    private void sets(final JsonObject o, final String what, final int slot, final double x, final double y, final double z, final BooleanSupplier did) {
        hand.chooses(slot);
        click(o, what, x, y, z, did);
    }

    private void click(final JsonObject o, final String what, final double x, final double y, final double z, final BooleanSupplier did) {
        final int[] n = {0};
        hand.aim(IN, x, y, z);
        d.client(() -> KeyMapping.click(mc.options.keyUse.getKey()));
        d.until(() -> ++n[0] > 20 || did.getAsBoolean());
        d.client(() -> o.addProperty(what, did.getAsBoolean()));
        d.ticks(5);
    }

    /** Held until it is gone, or for two seconds. */
    private void takes(final JsonObject o, final String what, final double x, final double y, final double z, final BooleanSupplier did) {
        final int[] n = {0};
        hand.aim(IN, x, y, z);
        d.client(() -> {
            KeyMapping.click(mc.options.keyAttack.getKey());
            mc.options.keyAttack.setDown(true);
        });
        d.until(() -> ++n[0] > 40 || did.getAsBoolean());
        d.client(() -> {
            mc.options.keyAttack.setDown(false);
            o.addProperty(what, did.getAsBoolean());
        });
        d.ticks(5);
    }
}
