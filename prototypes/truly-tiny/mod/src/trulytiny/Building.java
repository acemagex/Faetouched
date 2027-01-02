package trulytiny;

import com.google.gson.JsonObject;
import dev.acemagex.dwindle.cells.Kind;
import dev.acemagex.dwindle.cells.Spot;
import dev.acemagex.dwindle.cells.TinyBlock;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.hands.Heap;
import dev.acemagex.dwindle.hands.Pile;
import dev.acemagex.dwindle.hands.Pouch;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A tiny player builds (step 4): sets tiny blocks down with the real button, takes them up by holding the other one, one click each in
 * creative, and turns the wheel over the pouch. How the heaps and the pouch look in the hand and in the bag is for eyes.
 */
final class Building {

    private static final int X = 320, Y = -60, Z = 300;
    /** The real block that is built in; the player stands in the one before it, looking north. */
    private static final BlockPos IN = new BlockPos(X, Y, Z - 1);

    private final Driver d;
    private final Scene scene;
    private final Minecraft mc = Minecraft.getInstance();

    Building(final Driver d, final Scene scene) {
        this.d = d;
        this.scene = scene;
    }

    void script() {
        final JsonObject o = Driver.part("built");
        final int[] n = {0};

        d.section("a few blocks and a pouch");
        d.command("gamemode survival @s");
        scene.place(X + 0.5, Y, Z + 0.1, 180, 0, false);
        d.command("dwindle @s");
        d.until(() -> mc.player.getScale() < 0.1);
        d.server(() -> {
            final List<ItemStack> bag = Driver.player().getInventory().items;
            bag.clear();
            final Item[] all = {Items.STONE, Items.OAK_FENCE, Items.SPRUCE_STAIRS, Items.DIRT, Items.POPPY, Items.FURNACE};
            for (int i = 0; i < all.length; i++) bag.set(i, new ItemStack(all[i], 16));
        });
        d.client(() -> mc.options.hideGui = false);
        d.ticks(20);

        d.section("set down");
        sets(o, "a stone", 0, 8, 12);
        sets(o, "a fence beside it", 1, 9, 12);
        sets(o, "stairs", 2, 6, 12);
        sets(o, "earth", 3, 11, 12);
        // on the side of the stone that looks at the player
        chooses(0);
        aim(8.5, 0.5, 13);
        click(o, "a stone against a stone", () -> !at(8, 0, 13).isAir());
        chooses(4);
        aim(11.5, 0.5, 13);
        click(o, "a flower on the real grass", () -> !at(11, 0, 13).isAir());
        d.client(() -> {
            o.addProperty("the fence joins", at(9, 0, 12).getBlock() instanceof FenceBlock && at(9, 0, 12).getValue(FenceBlock.WEST));
            o.addProperty("left of the stone", mc.player.getInventory().countItem(Items.STONE) + " and " + tiny(Items.STONE));
            Driver.shot("hands-set-down");
        });
        chooses(5);
        aim(4.5, 0, 12.5);
        click(o, "a furnace", () -> !at(4, 0, 12).isAir());
        d.client(() -> Driver.shot("hands-a-furnace-is-refused"));

        d.section("taken up");
        d.client(Moves::grabbed);
        chooses(0);
        aim(8.5, 0.5, 14);
        // held on: the one in front, and then the one behind it
        final int[] first = {0};
        final int[] crumbs = {0};
        final float[] largest = {0};
        d.client(() -> {
            n[0] = 0;
            KeyMapping.click(mc.options.keyAttack.getKey());
            mc.options.keyAttack.setDown(true);
        });
        d.until(() -> {
            n[0]++;
            mc.particleEngine.iterateParticles(p -> {
                if (!(p instanceof TerrainParticle crumb)) return;
                crumbs[0]++;
                largest[0] = Math.max(largest[0], crumb.getQuadSize(1));
            });
            if (first[0] == 0 && at(8, 0, 13).isAir()) {
                first[0] = n[0];
                Driver.shot("hands-one-taken");
            }
            return at(8, 0, 12).isAir() || n[0] > 60;
        });
        d.client(() -> {
            mc.options.keyAttack.setDown(false);
            o.addProperty("ticks to the first", first[0]);
            o.addProperty("ticks to the second", n[0]);
            if (!at(8, 0, 12).isAir()) o.addProperty("why it stands", stuck());
            o.addProperty("crumbs", crumbs[0]);
            o.addProperty("the largest crumb", largest[0]);
        });
        d.ticks(5);
        d.client(() -> {
            o.addProperty("stones then", mc.player.getInventory().countItem(Items.STONE) + " and " + tiny(Items.STONE));
            o.addProperty("the fence lets go", at(9, 0, 12).getBlock() instanceof FenceBlock && !at(9, 0, 12).getValue(FenceBlock.WEST));
        });
        d.client(() -> Driver.say(o));

        looks("");
        pouch();

        d.section("one click each in creative");
        final JsonObject c = Driver.part("creative");
        d.command("gamemode creative @s");
        d.ticks(5);
        for (final double[] to : new double[][] {{9.5, 0.5, 13, 9, 12}, {6.5, 0.3, 13, 6, 12}}) {
            aim(to[0], to[1], to[2]);
            d.client(() -> {
                n[0] = 0;
                KeyMapping.click(mc.options.keyAttack.getKey());
            });
            d.until(() -> at((int) to[3], 0, (int) to[4]).isAir() || ++n[0] > 100);
            d.client(() -> {
                if (!at((int) to[3], 0, (int) to[4]).isAir()) c.addProperty("why it stands", stuck());
            });
            d.ticks(8);
        }
        d.client(() -> {
            c.addProperty("left standing", TinyBlock.in(mc.level, IN).standing());
            Driver.say(c);
        });
        d.command("gamemode survival @s");

        d.section("with shaders");
        d.client(() -> Driver.shaders(true));
        d.ticks(80);
        looks("-shaders");
        d.client(() -> Driver.shaders(false));
        d.ticks(40);

        d.section("with a large hand");
        d.command("dwindle grow");
        d.ticks(20);
        scene.place(X + 0.5, Y, Z + 2.2, 180, 40, false);
        final JsonObject g = Driver.part("large");
        final int[] was = {0};
        d.client(() -> {
            was[0] = TinyBlock.in(mc.level, IN).standing();
            mc.player.getInventory().selected = slot(Pouch.ITEM.get());
        });
        d.ticks(5);
        d.client(() -> KeyMapping.click(mc.options.keyUse.getKey()));
        d.ticks(15);
        d.client(() -> {
            g.addProperty("more", TinyBlock.in(mc.level, IN).standing() - was[0]);
            g.addProperty("looks at tiny blocks", mc.level.getBlockState(IN).is(TinyBlockEntity.BLOCK.get()));
            Driver.shot("hands-large");
            Driver.say(g);
            mc.options.hideGui = true;
        });
    }

    // ---- the pouch --------------------------------------------------------------------------------------------------

    /** Picked up from the ground it takes in the heaps; in the hand it sets down what the wheel chose. */
    private void pouch() {
        final JsonObject o = Driver.part("pouch");
        final int[] n = {0};
        d.section("the pouch");
        d.command("summon minecraft:item ~ ~ ~ {Item:{id:\"dwindle:pouch\",count:1},PickupDelay:0}");
        d.until(() -> slot(Pouch.ITEM.get()) >= 0 || ++n[0] > 60);
        d.ticks(5);
        d.client(() -> {
            o.addProperty("heaps beside it", mc.player.getInventory().items.stream().filter(s -> s.is(Heap.ITEM.get())).count());
            mc.player.getInventory().selected = slot(Pouch.ITEM.get());
        });
        d.ticks(5);
        d.client(() -> {
            final Pile now = Pouch.chosen(mc.player.getMainHandItem());
            o.addProperty("chosen first", now == null ? "" : now.kind().toString());
            mc.options.keyShift.setDown(true);
        });
        d.ticks(5);
        d.client(() -> wheel(-1));
        d.ticks(10);
        d.client(() -> {
            final Pile now = Pouch.chosen(mc.player.getMainHandItem());
            o.addProperty("chosen then", now == null ? "" : now.kind().toString());
            o.addProperty("the hotbar stays", mc.player.getInventory().selected == slot(Pouch.ITEM.get()));
            Driver.shot("hands-the-wheel");
            mc.options.keyShift.setDown(false);
        });
        // on to the earth, whatever it began with
        for (int i = 0; i < 5; i++) {
            d.client(() -> {
                final Pile now = Pouch.chosen(mc.player.getMainHandItem());
                if (now != null && now.kind().equals(dev.acemagex.dwindle.cells.Kind.of(Items.DIRT))) return;
                mc.options.keyShift.setDown(true);
            });
            d.ticks(2);
            d.client(() -> {
                if (mc.options.keyShift.isDown()) wheel(-1);
            });
            d.ticks(5);
            d.client(() -> mc.options.keyShift.setDown(false));
        }
        aim(8.5, 0, 12.5);
        click(o, "earth out of it", () -> at(8, 0, 12).is(net.minecraft.world.level.block.Blocks.DIRT));
        d.client(() -> Driver.shot("hands-out-of-the-pouch"));
        named(o);
        d.client(() -> Driver.say(o));
    }

    /** A stone with a name is opened, the player's own game is told what its tiny ones are, and the last one makes it whole again. */
    private void named(final JsonObject o) {
        final int[] n = {0};
        d.section("a stone with a name");
        d.server(() -> Driver.player().getInventory().items.set(8, old()));
        d.ticks(5);
        sets(o, "a stone with a name", 8, 4, 12);
        d.client(() -> {
            final Kind kind = Kind.of(old(), mc.level.registryAccess()).orElseThrow();
            o.addProperty("its tiny ones", Pouch.in(mc.player.getInventory().getItem(slot(Pouch.ITEM.get()))).count(kind) + " " + kind.lines(mc.level).getFirst().getString());
            o.addProperty("plain ones beside them", tiny(Items.STONE));
        });
        bag("-pouch");
        chooses(0);
        aim(4.5, 0.5, 13);
        d.client(() -> {
            KeyMapping.click(mc.options.keyAttack.getKey());
            mc.options.keyAttack.setDown(true);
        });
        d.until(() -> at(4, 0, 12).isAir() || ++n[0] > 100);
        d.client(() -> {
            if (!at(4, 0, 12).isAir()) o.addProperty("why it stands", stuck());
            mc.options.keyAttack.setDown(false);
            n[0] = 0;
        });
        d.until(() -> again() > 0 || ++n[0] > 100);
        d.client(() -> o.addProperty("the stone with its name again", again()));
        d.ticks(5);
    }

    private long again() {
        return mc.player.getInventory().items.stream().filter(s -> ItemStack.matches(s, old())).count();
    }

    private static ItemStack old() {
        final ItemStack out = new ItemStack(Items.STONE);
        out.set(DataComponents.CUSTOM_NAME, Component.literal("Old Stone"));
        return out;
    }

    /** As the mouse itself would say it. */
    private void wheel(final double by) {
        try {
            final Method m = MouseHandler.class.getDeclaredMethod("onScroll", long.class, double.class, double.class);
            m.setAccessible(true);
            m.invoke(mc.mouseHandler, mc.getWindow().getWindow(), 0.0, by);
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---- how they look ----------------------------------------------------------------------------------------------

    /** Each heap in the hand, and all in the bag. */
    private void looks(final String end) {
        final int wait = end.isEmpty() ? 10 : 30;
        d.section("in the hand" + end);
        look(180, 5);
        for (final Item kind : new Item[] {Heap.ITEM.get(), Pouch.ITEM.get()}) {
            d.client(() -> {
                if (slot(kind) >= 0) mc.player.getInventory().selected = slot(kind);
            });
            d.ticks(wait);
            d.client(() -> Driver.shot("hands-" + (kind == Heap.ITEM.get() ? "heap" : "pouch") + "-in-hand" + end));
        }
        bag(end);
    }

    /** The bag open, with the mouse over the first heap, or over the pouch. */
    private void bag(final String end) {
        d.section("in the bag" + end);
        d.client(() -> {
            mc.options.guiScale().set(3);
            mc.resizeDisplay();
            mc.setScreen(new InventoryScreen(mc.player));
            final int heap = slot(Heap.ITEM.get()), at = heap >= 0 ? heap : Math.max(0, slot(Pouch.ITEM.get()));
            final double scale = mc.getWindow().getGuiScale();
            mouse(((mc.screen.width - 176) / 2.0 + 16 + 18 * at) * scale, ((mc.screen.height - 166) / 2.0 + 150) * scale);
        });
        d.ticks(end.isEmpty() ? 5 : 30);
        d.client(() -> {
            Driver.shot("hands-bag" + end);
            mc.setScreen(null);
            Moves.grabbed(); // an opened screen lets go of the mouse, and a hidden window never catches it again
            mc.options.guiScale().set(1);
            mc.resizeDisplay();
        });
        d.ticks(5);
    }

    void mouse(final double x, final double y) {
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

    // ---- the hand ---------------------------------------------------------------------------------------------------

    /** On the ground, where this tiny block would stand. */
    private void sets(final JsonObject o, final String what, final int slot, final int x, final int z) {
        chooses(slot);
        aim(x + 0.5, 0, z + 0.5);
        click(o, what, () -> !at(x, 0, z).isAir());
    }

    void chooses(final int slot) {
        d.client(() -> mc.player.getInventory().selected = slot);
        d.ticks(3);
    }

    private void click(final JsonObject o, final String what, final BooleanSupplier did) {
        final int[] n = {0};
        d.client(() -> KeyMapping.click(mc.options.keyUse.getKey()));
        d.until(() -> ++n[0] > 60 || did.getAsBoolean());
        d.client(() -> o.addProperty(what, did.getAsBoolean()));
        d.ticks(5);
    }

    /** Turns to a place in the real block that is built in, counted in tiny blocks. */
    private void aim(final double x, final double y, final double z) {
        aim(IN, x, y, z);
    }

    void aim(final BlockPos in, final double x, final double y, final double z) {
        d.client(() -> {
            final Vec3 to = Vec3.atLowerCornerOf(in).add(x / 16, y / 16, z / 16).subtract(mc.player.getEyePosition());
            turn((float) Math.toDegrees(Math.atan2(-to.x, to.z)), (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())));
        });
        d.ticks(4);
    }

    private void look(final float yaw, final float pitch) {
        d.client(() -> turn(yaw, pitch));
        d.ticks(3);
    }

    private void turn(final float yaw, final float pitch) {
        mc.player.setYRot(yaw);
        mc.player.setXRot(pitch);
        mc.player.yRotO = yaw;
        mc.player.xRotO = pitch;
    }

    /** For a tiny block that the hand could not take: what the eye is on, what the hand holds, and the last that was said about it. */
    private String stuck() {
        final String on;
        if (mc.hitResult instanceof BlockHitResult hit) {
            final Vec3 v = hit.getLocation().subtract(Vec3.atLowerCornerOf(IN)).scale(16);
            on = String.format(java.util.Locale.ROOT, "%s at %.2f %.2f %.2f, %s", mc.level.getBlockState(hit.getBlockPos()).getBlock(), v.x, v.y, v.z, hit.getDirection());
        } else {
            on = "nothing";
        }
        final ItemStack hand = mc.player.getMainHandItem();
        return "looks at " + on + "; holds " + hand.getCount() + " " + hand.getItem() + "; has the mouse: " + mc.mouseHandler.isMouseGrabbed()
            + "; button down: " + mc.options.keyAttack.isDown() + "; screen: " + mc.screen + "; last said: " + said();
    }

    /** The line above the hotbar: there the server says why it refused. */
    private String said() {
        try {
            final Field f = Gui.class.getDeclaredField("overlayMessageString");
            f.setAccessible(true);
            return f.get(mc.gui) instanceof Component c ? c.getString() : "nothing";
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---- what is there ----------------------------------------------------------------------------------------------

    private BlockState at(final int x, final int y, final int z) {
        return TinyBlock.in(mc.level, IN).state(Spot.whole(x, y, z));
    }

    /** Tiny ones of a kind, on heaps and in pouches. */
    int tiny(final Item kind) {
        int out = 0;
        for (final ItemStack s : mc.player.getInventory().items) {
            final Pile p = Heap.in(s);
            if (p != null && p.kind().equals(dev.acemagex.dwindle.cells.Kind.of(kind))) out += p.count();
            if (Pouch.in(s) != null) out += Pouch.in(s).count(dev.acemagex.dwindle.cells.Kind.of(kind));
        }
        return out;
    }

    /** Whether tiny ones of a kind lie in this slot. */
    boolean holds(final int slot, final Item kind) {
        final Pile p = Heap.in(mc.player.getInventory().getItem(slot));
        return p != null && p.kind().equals(dev.acemagex.dwindle.cells.Kind.of(kind));
    }

    private int slot(final Item of) {
        for (int i = 0; i < 9; i++) if (mc.player.getInventory().getItem(i).is(of)) return i;
        return -1;
    }
}
