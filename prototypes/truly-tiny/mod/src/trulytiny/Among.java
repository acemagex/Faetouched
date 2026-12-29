package trulytiny;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import java.lang.reflect.Field;
import java.util.function.BooleanSupplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/**
 * Among the large (step 2): the real keys, in survival, first at full size and then tiny. What a server's rows can't see: that a
 * refusal reaches the eye, that one aims through grass, that the key grows one back, and that the jumping mods hold still.
 */
final class Among {

    private static final int FLOOR = 100, DIG = 8, PLACE = 10, GRASS = 12;
    private static final double BEFORE = -0.6;

    private final Driver d;
    private final Scene scene;
    private final Minecraft mc = Minecraft.getInstance();

    Among(final Driver d, final Scene scene) {
        this.d = d;
        this.scene = scene;
    }

    void script() {
        scene.build();
        d.command("gamemode survival");
        d.client(Among::grabbed);
        all(1);
        // the way in is the draught, drunk with the key held
        hold(Items.AIR, 0);
        d.command("give @s dwindle:draught");
        d.ticks(10);
        d.client(() -> mc.options.keyUse.setDown(true));
        d.until(() -> mc.player.getScale() < 0.5);
        d.client(() -> mc.options.keyUse.setDown(false));
        d.ticks(40);
        all(Scene.SIZE);
        home();
        dies();
    }

    private void all(final double size) {
        dig(size);
        place(size);
        bow(size);
        grass(size);
        wall(size);
    }

    // ---- what one tries ---------------------------------------------------------------------------------------------

    private void dig(final double size) {
        set(DIG, FLOOR, -2, Blocks.DIRT);
        hold(Items.AIR, 0);
        stand(DIG + 0.5, BEFORE, new Vec3(DIG + 0.5, FLOOR + 0.5, -1));
        d.client(() -> {
            mc.options.hideGui = false;
            KeyMapping.click(mc.options.keyAttack.getKey());
            mc.options.keyAttack.setDown(true);
        });
        d.ticks(50);
        d.client(() -> {
            Driver.shot("dig-" + size);
            say("dig", size, mc.level.getBlockState(new BlockPos(DIG, FLOOR, -2)).isAir(), sign());
            mc.options.keyAttack.setDown(false);
            mc.options.hideGui = true;
        });
        there("dig, says the server", size, () -> Scene.level().getBlockState(new BlockPos(DIG, FLOOR, -2)).isAir());
    }

    private void place(final double size) {
        final BlockPos at = new BlockPos(PLACE, FLOOR, -2);
        set(PLACE, FLOOR, -2, Blocks.AIR);
        hold(Items.STONE, 5);
        stand(PLACE + 0.5, BEFORE, new Vec3(PLACE + 0.5, FLOOR, -1.3));
        d.client(() -> KeyMapping.click(mc.options.keyUse.getKey()));
        d.ticks(10);
        d.client(() -> say("place", size, !mc.level.getBlockState(at).isAir() || mc.player.getMainHandItem().getCount() != 5, sign()));
        there("place, says the server", size, () -> !Scene.level().getBlockState(at).isAir() || Driver.player().getMainHandItem().getCount() != 5);
    }

    private void bow(final double size) {
        hold(Items.BOW, 1);
        d.command("give @s arrow 8");
        stand(DIG + 0.5, -6, new Vec3(DIG + 0.5, FLOOR + 2, -14));
        d.client(() -> {
            KeyMapping.click(mc.options.keyUse.getKey());
            mc.options.keyUse.setDown(true);
        });
        d.ticks(15);
        final boolean[] draws = {false};
        d.client(() -> draws[0] = mc.player.isUsingItem());
        d.client(() -> say("draw a bow", size, draws[0], sign()));
        there("draw a bow, says the server", size, () -> Driver.player().isUsingItem());
        d.client(() -> mc.options.keyUse.setDown(false));
        d.ticks(10);
    }

    /** Tall enough to hide the chest from anybody: only a small one, with their eyes in it, looks past it. */
    private void grass(final double size) {
        set(GRASS, FLOOR - 1, -2, Blocks.GRASS_BLOCK);
        set(GRASS, FLOOR, -3, Blocks.CHEST);
        set(GRASS, FLOOR, -2, Blocks.SHORT_GRASS);
        hold(Items.AIR, 0);
        final double low = FLOOR + (size < 1 ? 0.1 : 0.4);
        stand(GRASS + 0.5, size < 1 ? -1.3 : BEFORE, new Vec3(GRASS + 0.5, low, -2.06));
        d.client(() -> say("aim past grass", size, mc.hitResult instanceof BlockHitResult hit && mc.level.getBlockState(hit.getBlockPos()).is(Blocks.CHEST), null));
        d.client(() -> KeyMapping.click(mc.options.keyUse.getKey()));
        d.ticks(15);
        d.client(() -> {
            say("open the chest behind it", size, mc.screen instanceof ContainerScreen, null);
            if (mc.screen != null) mc.player.closeContainer();
        });
        d.ticks(10);
        d.client(Among::grabbed);
    }

    /** Against the white wall: jumps, and in the air the key that clings; as they fall, a glider could open. */
    private void wall(final double size) {
        scene.place(-8.5, FLOOR, 4 - 0.3 * size - 0.001, 0, 0, false);
        final KeyMapping clings = Among.<KeyMapping>of("com.jahirtrap.walljump.WallJumpClient", "KEY_WALL_JUMP", null);
        final int[] n = {0};
        final boolean[] clung = {false}, glid = {false};
        d.client(() -> mc.options.keyJump.setDown(true));
        d.until(() -> {
            clings.setDown(n[0] % 6 > 3);
            clung[0] |= Among.<Integer>of("com.jahirtrap.walljump.logic.WallJumpLogic", "ticksWallClinged", null) > 0;
            glid[0] |= glides(mc.player);
            return ++n[0] > 60;
        });
        d.client(() -> {
            clings.setDown(false);
            mc.options.keyJump.setDown(false);
            say("cling to a wall", size, clung[0], null);
            say("may glide", size, glid[0], null);
        });
        d.ticks(20);
    }

    /** The key, from inside a room of one block in the middle of stone, where nobody of full size has room. */
    private void home() {
        d.server(() -> {
            for (final BlockPos p : BlockPos.betweenClosed(-7, FLOOR, -3, -5, FLOOR + 2, -1)) {
                Scene.level().setBlock(p, (p.equals(new BlockPos(-6, FLOOR + 1, -2)) ? Blocks.AIR : Blocks.STONE).defaultBlockState(), 2 | 16);
            }
        });
        scene.place(-5.5, FLOOR + 1, -1.5, 0, 0, false);
        d.client(() -> KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_HOME)));
        d.ticks(20);
        final float[] there = {0};
        d.server(() -> there[0] = Driver.player().getScale());
        d.client(() -> {
            say("grow back by the key", 1, mc.player.getScale() == 1 && there[0] == 1, null);
            say("in no block then", 1, mc.level.noCollision(mc.player, mc.player.getBoundingBox().deflate(1e-4)), null);
        });
    }

    /** Dies tiny, with three diamonds: wakes big, and the grave that Gravestone puts there gives them back. */
    private void dies() {
        final BlockPos at = new BlockPos(5, FLOOR, 1);
        hold(Items.DIAMOND, 3);
        d.command("dwindle");
        scene.place(at.getX() + 0.5, FLOOR, at.getZ() + 0.5, 0, 0, false);
        d.client(() -> say("tiny before it", Scene.SIZE, Math.abs(mc.player.getScale() - Scene.SIZE) < 1e-4, null));
        d.command("kill @s");
        d.until(() -> mc.screen instanceof DeathScreen);
        d.ticks(30);
        d.client(() -> {
            mc.player.respawn();
            mc.setScreen(null);
        });
        d.until(() -> mc.screen == null && mc.player != null && mc.player.isAlive() && Driver.player().isAlive());
        d.ticks(40);
        final boolean[] there = {false, false, false};
        d.server(() -> {
            final ServerPlayer p = Driver.player();
            there[0] = p.getScale() == 1;
            there[1] = p.getInventory().countItem(Items.DIAMOND) == 0;
            there[2] = BuiltInRegistries.BLOCK.getKey(Scene.level().getBlockState(at).getBlock()).toString().equals("gravestone:gravestone");
        });
        d.client(() -> {
            say("who dies tiny wakes big", 1, mc.player.getScale() == 1 && there[0], null);
            say("a grave stands there, and holds what they had", 1, there[1] && there[2], null);
        });
        scene.place(at.getX() + 0.5, FLOOR + 0.3, at.getZ() + 0.5, 0, 0, false);
        d.client(() -> mc.options.keyShift.setDown(true));
        d.ticks(30);
        d.client(() -> mc.options.keyShift.setDown(false));
        there("sneaking in it gives everything back", 1, () -> Driver.player().getInventory().countItem(Items.DIAMOND) == 3 && Scene.level().getBlockState(at).isAir());
    }

    // ---- helpers ----------------------------------------------------------------------------------------------------

    private void set(final int x, final int y, final int z, final Block b) {
        d.server(() -> Scene.level().setBlock(new BlockPos(x, y, z), b.defaultBlockState(), 2 | 16));
    }

    private void hold(final net.minecraft.world.item.Item item, final int count) {
        d.server(() -> {
            final ServerPlayer p = Driver.player();
            p.getInventory().clearContent();
            p.setItemInHand(InteractionHand.MAIN_HAND, count == 0 ? ItemStack.EMPTY : new ItemStack(item, count));
        });
        d.ticks(5);
    }

    private void stand(final double x, final double z, final Vec3 aim) {
        scene.place(x, FLOOR, z, 180, 0, false);
        d.client(() -> {
            final Vec3 way = aim.subtract(mc.player.getEyePosition());
            mc.player.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
            mc.player.setXRot((float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
            mc.gui.setOverlayMessage(Component.empty(), false);
        });
        d.ticks(35); // a sign comes at most once in a second and a half
    }

    private void there(final String what, final double size, final BooleanSupplier done) {
        d.server(() -> say(what, size, done.getAsBoolean(), null));
    }

    private void say(final String what, final double size, final boolean done, final String sign) {
        final JsonObject o = Driver.part("among");
        o.addProperty("what", what);
        o.addProperty("size", size);
        o.addProperty("done", done);
        if (sign != null) o.addProperty("sign", sign);
        Driver.say(o);
    }

    private String sign() {
        final Component text = of(Gui.class.getName(), "overlayMessageString", mc.gui);
        return text == null ? "" : text.getString();
    }

    private static boolean glides(final Player player) {
        try {
            return (boolean) Class.forName("fuzs.hangglider.helper.PlayerGlidingHelper").getMethod("isAllowedToGlide", Player.class).invoke(null, player);
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The hidden window never has the mouse, and without it the game doesn't dig. */
    private static void grabbed() {
        try {
            final Field f = net.minecraft.client.MouseHandler.class.getDeclaredField("mouseGrabbed");
            f.setAccessible(true);
            f.setBoolean(Minecraft.getInstance().mouseHandler, true);
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** By name: the mods aren't on the compiler's path. */
    @SuppressWarnings("unchecked")
    private static <T> T of(final String type, final String field, final Object from) {
        try {
            final Field f = Class.forName(type).getDeclaredField(field);
            f.setAccessible(true);
            return (T) f.get(from);
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
