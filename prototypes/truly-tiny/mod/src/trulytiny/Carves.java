package trulytiny;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.acemagex.dwindle.cells.Spot;
import dev.acemagex.dwindle.cells.TinyBlock;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.cells.TinyCells;
import dev.acemagex.dwindle.cells.TinyItem;
import dev.acemagex.dwindle.client.TinyModels;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntPredicate;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A tiny player carves real blocks with the real button, and is told why some don't let them. How carved blocks look beside whole ones,
 * from afar, from within, in the hand and in the bag, is for eyes; whether a wall carved from one side still keeps the day out is counted.
 */
final class Carves {

    private static final int X = 340, Y = -60, Z = 300;
    /** The real block that is carved by hand; the player stands in the one before it, looking north. */
    private static final BlockPos IN = new BlockPos(X, Y, Z - 1);
    /** The first of a row of kinds, each carved one beside a whole one. */
    private static final BlockPos ROW = new BlockPos(X + 20, Y, Z - 1);
    /** A closed room of stone. */
    private static final BlockPos ROOM = new BlockPos(X, Y, Z + 30);
    private static final Block[] KINDS = {Blocks.STONE, Blocks.GRASS_BLOCK, Blocks.OAK_LOG, Blocks.OAK_PLANKS, Blocks.IRON_ORE, Blocks.GLASS, Blocks.OAK_LEAVES, Blocks.SEA_LANTERN};

    private final Driver d;
    private final Scene scene;
    private final Building hand;
    private final Minecraft mc = Minecraft.getInstance();
    /** What had been drawn before any of it stood there: some of the row is in sight from where the carving begins. */
    private final long[] before = new long[3];

    Carves(final Driver d, final Scene scene) {
        this.d = d;
        this.scene = scene;
        this.hand = new Building(d, scene);
    }

    void script() {
        final JsonObject o = Driver.part("carved");
        final int[] n = {0};

        d.section("the ground");
        d.command("gamemode survival @s");
        d.client(() -> System.arraycopy(TinyModels.tally(), 0, before, 0, 3));
        d.server(() -> {
            for (int x = -1; x <= 1; x++) Scene.level().setBlock(IN.east(x), Blocks.STONE.defaultBlockState(), 3);
            final List<ItemStack> bag = Driver.player().getInventory().items;
            bag.clear();
            bag.set(0, new ItemStack(Items.IRON_PICKAXE));
            row();
            room();
        });
        scene.place(X + 0.5, Y, Z + 0.1, 180, 0, false);
        d.command("dwindle @s");
        d.until(() -> mc.player.getScale() < 0.1);
        d.client(() -> mc.options.hideGui = false);
        d.ticks(20);

        d.section("carved by hand");
        d.client(Moves::grabbed);
        hand.chooses(0);
        hand.aim(IN, 8.5, 0.5, 16);
        d.client(() -> Driver.shot("carve-before"));
        final int[] first = {0};
        press(true);
        d.until(() -> {
            n[0]++;
            if (first[0] == 0 && gone(8, 0, 15)) {
                first[0] = n[0];
                Driver.shot("carve-one-pixel");
            }
            return gone(8, 0, 14) || n[0] > 60;
        });
        press(false);
        d.ticks(5);
        d.client(() -> {
            o.addProperty("ticks to the first", first[0]);
            o.addProperty("ticks to the second", n[0]);
            o.addProperty("left of the stone", TinyBlock.in(mc.level, IN).left());
            o.addProperty("cobblestone in the bag", hand.tiny(Items.COBBLESTONE));
            o.addProperty("stone in the bag", hand.tiny(Items.STONE));
            Driver.shot("carve-two-pixels");
        });
        refused(o, "with an empty hand", Blocks.STONE, 5, "dwindle.tiny.tool");
        refused(o, "glass", Blocks.GLASS, 0, "dwindle.tiny.crumbles");
        refused(o, "a chest", Blocks.CHEST, 0, "dwindle.refused.dig");

        d.section("carved and mended");
        d.server(() -> Scene.level().setBlock(IN, Blocks.DIRT.defaultBlockState(), 3));
        d.ticks(5);
        hand.chooses(1);
        hand.aim(IN, 8.5, 0.5, 16);
        press(true);
        n[0] = 0;
        d.until(() -> ++n[0] > 60 || gone(8, 0, 15));
        press(false);
        d.ticks(5);
        d.client(() -> {
            o.addProperty("earth in the bag", hand.tiny(Items.DIRT));
            for (int i = 0; i < 9; i++) if (hand.holds(i, Items.DIRT)) mc.player.getInventory().selected = i;
        });
        d.ticks(5);
        hand.aim(IN, 8.5, 0.5, 15);
        d.client(() -> KeyMapping.click(mc.options.keyUse.getKey()));
        d.ticks(15);
        d.client(() -> {
            o.addProperty("real earth again", mc.level.getBlockState(IN).is(Blocks.DIRT));
            Driver.say(o);
        });

        looks("");
        light();
        held();

        d.section("with shaders");
        d.client(() -> Driver.shaders(true));
        d.ticks(80);
        looks("-shaders");
        d.client(() -> Driver.shaders(false));
        d.ticks(40);
    }

    // ---- by hand ----------------------------------------------------------------------------------------------------

    private void press(final boolean down) {
        d.client(() -> {
            if (down) KeyMapping.click(mc.options.keyAttack.getKey());
            mc.options.keyAttack.setDown(down);
        });
    }

    /** Held on for a second and a half: the block stays as it is, and words say why. */
    private void refused(final JsonObject o, final String what, final Block block, final int slot, final String words) {
        d.section("refused: " + what);
        d.server(() -> Scene.level().setBlock(IN, block.defaultBlockState(), 3));
        d.ticks(30);
        hand.chooses(slot);
        hand.aim(IN, 8.5, 2.5, 15.9);
        d.client(() -> mc.gui.setOverlayMessage(Component.empty(), false));
        press(true);
        d.ticks(30);
        d.client(() -> {
            // up to the place where a key is named
            final boolean told = said().startsWith(Language.getInstance().getOrDefault(words).split("%")[0]);
            o.addProperty(what, mc.level.getBlockState(IN).is(block) && told ? "stays, with words" : "stays: " + mc.level.getBlockState(IN).is(block) + ", words: " + said());
            Driver.shot("carve-refused-" + what.replace(' ', '-'));
        });
        press(false);
        d.ticks(5);
    }

    private String said() {
        try {
            final Field f = Gui.class.getDeclaredField("overlayMessageString");
            f.setAccessible(true);
            return f.get(mc.gui) instanceof Component c ? c.getString() : "";
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private boolean gone(final int x, final int y, final int z) {
        return mc.level.getBlockState(IN).is(TinyBlockEntity.BLOCK.get()) && TinyBlock.in(mc.level, IN).state(Spot.whole(x, y, z)).isAir();
    }

    // ---- the stage --------------------------------------------------------------------------------------------------

    /** Carved as no hand would in a minute: every pixel of a place goes that the rule names. */
    private static void carve(final BlockPos at, final BlockState block, final IntPredicate goes) {
        final TinyCells uncut = TinyCells.uncut(dev.acemagex.dwindle.cells.Piece.of(block));
        final Map<Integer, BlockState> air = new HashMap<>();
        for (int i = 0; i < TinyCells.SIZE; i++) if (goes.test(i)) air.put(i, Blocks.AIR.defaultBlockState());
        Scene.level().setBlock(at, block, 2);
        TinyBlockEntity.begins(Scene.level(), at, uncut).put(uncut.with(air));
    }

    private static boolean within(final int cell, final int x0, final int y0, final int z0, final int x1, final int y1, final int z1) {
        final BlockPos p = Spot.place(cell);
        return p.getX() >= x0 && p.getX() <= x1 && p.getY() >= y0 && p.getY() <= y1 && p.getZ() >= z0 && p.getZ() <= z1;
    }

    /** A niche from the south, a step off the upper edge and one single pixel; a whole one of its kind stands beside it. */
    private static void row() {
        for (int i = 0; i < KINDS.length; i++) {
            final BlockPos at = ROW.east(3 * i);
            final BlockState plain = KINDS[i].defaultBlockState();
            // leaves without a tree would wither beside the carved ones
            final BlockState s = plain.trySetValue(LeavesBlock.PERSISTENT, true);
            carve(at, s, c -> within(c, 4, 0, 7, 11, 9, 15) || within(c, 0, 13, 13, 15, 15, 15) || within(c, 13, 5, 15, 13, 5, 15));
            Scene.level().setBlock(at.east(), s, 3);
        }
    }

    /** Three real blocks wide and high within, all of stone. */
    private static void room() {
        for (final BlockPos p : BlockPos.betweenClosed(ROOM.offset(-2, -1, -2), ROOM.offset(2, 3, 2))) {
            final boolean wall = Math.abs(p.getX() - ROOM.getX()) == 2 || Math.abs(p.getZ() - ROOM.getZ()) == 2 || p.getY() < ROOM.getY() || p.getY() == ROOM.getY() + 3;
            Scene.level().setBlock(p, (wall ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 3);
        }
    }

    // ---- how they look ----------------------------------------------------------------------------------------------

    /** All kinds from a few steps away, each pair from close by, and the stone one from within its niche. */
    private void looks(final String end) {
        d.section("how they look" + end);
        d.command("dwindle grow");
        d.ticks(20);
        d.client(() -> mc.options.hideGui = true);
        scene.place(ROW.getX() + 11.5, Y, ROW.getZ() + 8.5, 180, 8, false);
        d.ticks(40);
        d.client(() -> {
            if (end.isEmpty()) {
                final long[] now = TinyModels.tally();
                final JsonObject o = Driver.part("faces");
                final JsonArray a = new JsonArray();
                for (int i = 0; i < 3; i++) a.add(now[i] - before[i]);
                o.add("times, faces, microseconds", a);
                Driver.say(o);
            }
            Driver.shot("carve-all" + end);
        });
        for (int i = 0; i < KINDS.length; i++) {
            final String name = KINDS[i].toString().replaceAll(".*:|}.*", "");
            scene.place(ROW.getX() + 3 * i + 1, Y, ROW.getZ() + 2.6, 180, 35, false);
            d.ticks(5);
            d.client(() -> Driver.shot("carve-" + name + end));
        }
        d.command("dwindle @s");
        d.until(() -> mc.player.getScale() < 0.1);
        // in the middle of the niche, looking out of a corner of it, and at its back
        scene.place(ROW.getX() + 0.5, Y, ROW.getZ() + 0.8, 180, 0, false);
        d.ticks(20);
        d.client(() -> Driver.shot("carve-within" + end));
        scene.place(ROW.getX() + 0.5, Y, ROW.getZ() + 1.3, 180, -10, false);
        d.ticks(10);
        d.client(() -> Driver.shot("carve-tiny-before-it" + end));
    }

    /** The day within a closed room: behind a wall that is whole, one that is carved from outside, and one that is carved through. */
    private void light() {
        d.section("light");
        final JsonObject o = Driver.part("light");
        final BlockPos wall = ROOM.offset(0, 0, -2), in = wall.south();
        d.command("dwindle grow");
        d.ticks(20);
        scene.place(ROOM.getX() + 0.5, Y, ROOM.getZ() + 1, 180, 10, false);
        d.ticks(40);
        day(o, "whole", in);
        d.server(() -> carve(wall, Blocks.STONE.defaultBlockState(), c -> within(c, 4, 4, 0, 11, 11, 14)));
        d.ticks(40);
        day(o, "carved from outside", in);
        d.client(() -> Driver.shot("carve-room-dark"));
        d.server(() -> carve(wall, Blocks.STONE.defaultBlockState(), c -> within(c, 4, 4, 0, 11, 11, 15)));
        d.ticks(40);
        day(o, "carved through", in);
        d.client(() -> {
            Driver.shot("carve-room-lit");
            Driver.say(o);
        });
    }

    private void day(final JsonObject o, final String what, final BlockPos in) {
        d.client(() -> o.addProperty(what, mc.level.getBrightness(LightLayer.SKY, in)));
    }

    /** Broken by a large hand: the item, in the hand and in the bag. */
    private void held() {
        d.section("taken by a large hand");
        final JsonObject o = Driver.part("taken");
        final int[] n = {0};
        scene.place(ROW.getX() + 0.5, Y, ROW.getZ() + 2.6, 180, 35, false);
        d.client(Moves::grabbed);
        hand.chooses(0);
        d.client(() -> mc.options.hideGui = false);
        press(true);
        d.until(() -> ++n[0] > 100 || mc.level.getBlockState(ROW).isAir());
        press(false);
        d.client(() -> o.addProperty("ticks to break", n[0]));
        d.command("tp @e[type=item,sort=nearest,limit=1] @s");
        d.ticks(20);
        d.client(() -> {
            for (int i = 0; i < 9; i++) {
                final ItemStack s = mc.player.getInventory().getItem(i);
                if (!s.is(TinyItem.ITEM.get())) continue;
                mc.player.getInventory().selected = i;
                o.addProperty("name", s.getHoverName().getString());
            }
            Driver.say(o);
        });
        d.ticks(15);
        d.client(() -> Driver.shot("carve-in-hand"));
        d.client(() -> {
            mc.options.guiScale().set(3);
            mc.resizeDisplay();
            mc.setScreen(new InventoryScreen(mc.player));
            final double scale = mc.getWindow().getGuiScale();
            hand.mouse(((mc.screen.width - 176) / 2.0 + 16 + 18 * mc.player.getInventory().selected) * scale, ((mc.screen.height - 166) / 2.0 + 150) * scale);
        });
        d.ticks(5);
        d.client(() -> {
            Driver.shot("carve-in-the-bag");
            mc.setScreen(null);
            mc.options.guiScale().set(1);
            mc.resizeDisplay();
        });
        d.ticks(5);
        // for the pictures with shaders it stands there again
        d.server(Carves::row);
        d.ticks(10);
        // the carved ones that stood there fell out as items
        d.command("kill @e[type=item]");
        d.ticks(5);
    }
}
