package trulytiny;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.acemagex.dwindle.cells.TinyBlock;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.cells.TinyCells;
import dev.acemagex.dwindle.cells.TinyItem;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * A large player carries the tiny house away: broken by the real button, seen on the ground, in the hand, in the bag and from behind, set
 * down by the real button looking another way, and what a bag full of houses costs to draw.
 */
final class Carry {

    private static final int X = 300, Y = -60, Z = 300;
    private static final BlockPos HOUSE = new BlockPos(X, Y, Z - 1), THERE = new BlockPos(X - 4, Y, Z);

    private final Driver d;
    private final Scene scene;
    private final Minecraft mc = Minecraft.getInstance();
    private final List<Long> frames = new ArrayList<>();
    private boolean counts;
    private long last;

    Carry(final Driver d, final Scene scene) {
        this.d = d;
        this.scene = scene;
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Post.class, e -> {
            final long now = System.nanoTime();
            if (counts && last != 0) frames.add(now - last);
            last = now;
        });
    }

    void script() {
        final JsonObject o = Driver.part("carried");
        final int[] n = {0};

        d.section("a house with five diamonds in its chest");
        d.command("gamemode survival @s");
        scene.place(X + 0.5, Y, Z + 0.5, 180, 0, false);
        d.command("dwindle house");
        d.until(() -> mc.player.getScale() < 0.1 && TinyBlock.in(mc.level, HOUSE).standing() > 5);
        d.server(() -> {
            final int chest = TinyBlock.in(Scene.level(), HOUSE).chests()[0];
            Driver.say("data modify block " + X + " " + Y + " " + (Z - 1) + " chests append value {cell:" + chest + ",Items:[{Slot:0b,id:\"minecraft:diamond\",count:5},{Slot:1b,id:\"minecraft:oak_planks\",count:64}]}");
        });
        d.command("dwindle grow");
        d.ticks(20);
        // in front of the garden, looking over its fence at the door
        scene.place(X + 0.5, Y, Z + 2.2, 180, 30, false);
        d.ticks(10);
        d.client(() -> {
            o.addProperty("blocks", TinyBlock.in(mc.level, HOUSE).standing());
            o.addProperty("front", front(HOUSE));
            Driver.shot("carry-stands");
        });

        d.section("taken by hand");
        d.client(Moves::grabbed);
        d.client(() -> {
            mc.options.hideGui = false;
            KeyMapping.click(mc.options.keyAttack.getKey());
            mc.options.keyAttack.setDown(true);
        });
        d.until(() -> mc.level.getBlockState(HOUSE).isAir() || ++n[0] > 100);
        d.client(() -> {
            mc.options.keyAttack.setDown(false);
            mc.options.hideGui = true;
            o.addProperty("ticks to break", n[0]);
        });
        d.ticks(15);
        d.client(() -> {
            o.addProperty("lie there", lie());
            Driver.shot("carry-on-the-ground");
        });
        d.command("tp @e[type=item,limit=1] @s");
        d.until(() -> held().is(TinyItem.ITEM.get()) || slot() >= 0);
        d.client(() -> {
            mc.player.getInventory().selected = slot();
            o.addProperty("in the bag", mc.player.getInventory().items.stream().filter(s -> s.is(TinyItem.ITEM.get())).count());
        });

        looks("", 5);

        d.section("set down looking west");
        scene.place(X - 1.5, Y, Z + 0.5, 90, 24, false);
        d.client(() -> mc.options.hideGui = false);
        d.ticks(5);
        d.client(() -> {
            Driver.shot("carry-before");
            KeyMapping.click(mc.options.keyUse.getKey());
        });
        n[0] = 0;
        d.until(() -> !placed().isEmpty() || ++n[0] > 40);
        d.ticks(15);
        d.client(() -> {
            final List<BlockPos> all = placed();
            o.addProperty("stand there", all.size());
            o.addProperty("blocks there", all.isEmpty() ? 0 : TinyBlock.in(mc.level, all.getFirst()).standing());
            o.addProperty("front there", all.isEmpty() ? "" : front(all.getFirst()));
            o.addProperty("left in the hand", held().getCount());
            Driver.shot("carry-set-down");
            mc.options.hideGui = true;
        });
        d.server(() -> {
            final List<BlockPos> all = placed(Scene.level());
            o.addProperty("in its chest", all.isEmpty() ? "" : Scene.level().getBlockEntity(all.getFirst()).saveWithFullMetadata(Scene.level().registryAccess()).getList("chests", 10).toString());
            Driver.say(o);
        });

        d.section("with shaders");
        d.server(() -> {
            for (final BlockPos p : placed(Scene.level())) Driver.player().gameMode.destroyBlock(p);
        });
        d.command("tp @e[type=item,limit=1] @s");
        d.until(() -> slot() >= 0);
        d.client(() -> {
            mc.player.getInventory().selected = slot();
            Driver.shaders(true);
        });
        d.ticks(80);
        looks("-shaders", 25);
        d.client(() -> Driver.shaders(false));
        d.ticks(40);

        cost();
    }

    /** In the hand, from behind, dropped close by, and in the bag with its words. */
    private void looks(final String end, final int wait) {
        d.section("in the hand" + end);
        scene.place(X + 0.5, Y, Z + 2.2, 180, 5, false);
        d.client(() -> mc.options.hideGui = false);
        d.ticks(20 + wait);
        d.client(() -> {
            Driver.shot("carry-in-hand" + end);
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        });
        d.ticks(5 + wait);
        d.client(() -> {
            Driver.shot("carry-seen-by-others" + end);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        });
        d.section("in the bag" + end);
        d.client(() -> {
            mc.options.guiScale().set(3);
            mc.resizeDisplay();
            mc.setScreen(new InventoryScreen(mc.player));
            // over its slot: the hotbar's stand 18 apart, the first 8 from the window's left side, in a window of 176 x 166
            final double scale = mc.getWindow().getGuiScale();
            mouse(((mc.screen.width - 176) / 2.0 + 16 + 18 * mc.player.getInventory().selected) * scale, ((mc.screen.height - 166) / 2.0 + 150) * scale);
        });
        d.ticks(5 + wait);
        d.client(() -> {
            Driver.shot("carry-in-the-bag" + end);
            mc.setScreen(null);
            mc.options.guiScale().set(1);
            mc.resizeDisplay();
            mc.options.hideGui = true;
        });
        d.ticks(5);
    }

    /** The bag open with 36 stacks of planks in it, then with 36 houses: milliseconds a frame. */
    private void cost() {
        final JsonObject o = Driver.part("bag");
        for (final boolean houses : new boolean[] {false, true}) {
            final String what = houses ? "houses" : "planks";
            d.section("a bag full of " + what);
            d.server(() -> {
                final List<ItemStack> bag = Driver.player().getInventory().items;
                final ItemStack house = bag.stream().filter(s -> s.is(TinyItem.ITEM.get())).findFirst().orElseThrow().copy();
                // one stays a house, so that the second round finds it
                for (int i = 0; i < bag.size(); i++) bag.set(i, houses || i == 0 ? house.copy() : new ItemStack(Items.OAK_PLANKS, 64));
            });
            d.ticks(20);
            d.client(() -> mc.setScreen(new InventoryScreen(mc.player)));
            d.ticks(20);
            d.client(() -> {
                if (houses) Driver.shot("carry-bag-full");
                frames.clear();
                last = 0;
                counts = true;
            });
            d.ticks(100);
            d.client(() -> {
                counts = false;
                final List<Long> all = new ArrayList<>(frames);
                Collections.sort(all);
                final JsonArray a = new JsonArray();
                a.add(all.size());
                for (final double at : new double[] {0.5, 0.99}) a.add(Driver.round(all.get((int) (all.size() * at)) / 1e6));
                o.add(what, a);
                mc.setScreen(null);
            });
        }
        d.client(() -> Driver.say(o));
    }

    // ---- what is there ----------------------------------------------------------------------------------------------

    /** Which way the door's side of a house looks: the doors stand in the wall that one meets first from there. */
    private String front(final BlockPos in) {
        final TinyCells c = TinyBlock.in(mc.level, in);
        final int[] doors = c.where(b -> b.getBlock() instanceof DoorBlock);
        return doors.length == 0 ? "no door" : c.state(doors[0]).getValue(DoorBlock.FACING).getOpposite().getName();
    }

    private ItemStack held() {
        return mc.player.getMainHandItem();
    }

    /** Where in the hotbar the house is, or -1. */
    private int slot() {
        for (int i = 0; i < 9; i++) if (mc.player.getInventory().getItem(i).is(TinyItem.ITEM.get())) return i;
        return -1;
    }

    private String lie() {
        final List<String> out = new ArrayList<>();
        for (final Entity e : mc.level.entitiesForRendering()) if (e instanceof ItemEntity i) out.add(i.getItem().getCount() + " " + i.getItem().getItem());
        return String.join(", ", out);
    }

    private List<BlockPos> placed() {
        return placed(mc.level);
    }

    private static List<BlockPos> placed(final net.minecraft.world.level.Level level) {
        final List<BlockPos> out = new ArrayList<>();
        for (final BlockPos p : BlockPos.betweenClosed(THERE.offset(-4, -1, -4), THERE.offset(3, 2, 4))) if (level.getBlockState(p).is(TinyBlockEntity.BLOCK.get())) out.add(p.immutable());
        return out;
    }

    private void mouse(final double x, final double y) {
        try {
            for (final Object[] to : new Object[][] {{"xpos", x}, {"ypos", y}}) {
                final Field f = MouseHandler.class.getDeclaredField((String) to[0]);
                f.setAccessible(true);
                f.setDouble(mc.mouseHandler, (double) to[1]);
            }
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
