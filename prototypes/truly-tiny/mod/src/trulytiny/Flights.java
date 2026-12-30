package trulytiny;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.faetouched.fixes.fix.flight.Flight;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * How fast one flies on open wings with the flight limit of Faetouched Fixes, with the real keys, at full size and then tiny. The
 * server looks at every step as it does at a guest's, and must let each of these flights be. Then one cheats, and it must not.
 */
final class Flights {

    /** The server treats the player as one who joined, not as the owner of the world. Read by a mixin. */
    static volatile boolean guest;
    /** How often the server has put the player somewhere. Counted by a mixin. */
    static volatile int put;

    private static final int HIGH = 300;
    private static final double FALL = 3.9, CHEAT = 3;

    private final Driver d;
    private final Scene scene;
    private final Minecraft mc = Minecraft.getInstance();

    Flights(final Driver d, final Scene scene) {
        this.d = d;
        this.scene = scene;
    }

    void script() {
        d.command("gamerule fallDamage false");
        d.client(Moves::grabbed);
        d.command("gamemode survival");
        all(1);
        d.section("the limit alone");
        // the game's own pace: without the slower one every flight comes to the limit
        d.command("faetouched_flight speed 25.2");
        d.ticks(60);
        wears(true);
        fly("limit alone: wings, ahead", 1, 0, 200, false);
        fly("limit alone: wings, 24 down", 1, -24, 200, false);
        fly("limit alone: wings, straight down", 1, -90, 160, false);
        fly("limit alone: wings, 75 up", 1, 75, 120, false);
        d.client(() -> guest = false);
    }

    private void all(final double first) {
        for (final double size : new double[] {first, Scene.SIZE}) {
            d.section(size == 1 ? "full-size" : "tiny");
            if (size != 1) scene.tiny(true);
            d.client(() -> guest = true);
            wears(true);
            fly("wings, height held", size, 5.5, 240, false);
            fly("wings, ahead", size, 0, 200, false);
            fly("wings, straight down", size, -90, 160, false);
            fly("wings, 75 up", size, 75, 120, false);
            fly("wings, opened in a fall", size, 5, 100, true);
            cheats("cheats", size);
            d.client(() -> guest = false);
            cheats("cheats in their own world", size);
            d.client(() -> guest = true);
            wears(false);
            fly("elytra, ahead", size, 0, 200, false);
            rocket(size);
            d.client(() -> guest = false);
            if (size != 1) scene.tiny(false);
        }
    }

    /** Nobody flies: whether the player's own game goes by what an operator sets while they are in, and by it still when they come back. */
    void numbers() {
        pace("as they joined");
        d.command("faetouched_flight speed 10");
        d.ticks(20);
        pace("set to 10");
        d.leaveAndJoin();
        pace("joined again");
        d.command("faetouched_flight back");
        d.ticks(20);
        pace("set back");
    }

    /** The share of the game's own speeds at which each side would let the player glide right now. */
    private void pace(final String when) {
        final double[] of = new double[2];
        d.client(() -> of[0] = pace(mc.player));
        d.server(() -> of[1] = pace(Driver.player()));
        d.client(() -> {
            final JsonObject o = Driver.part("numbers");
            o.addProperty("when", when);
            o.addProperty("client", Driver.round(of[0]));
            o.addProperty("server", Driver.round(of[1]));
            Driver.say(o);
        });
    }

    private static double pace(final Player player) {
        player.startFallFlying();
        final double pace = Flight.pace(player);
        player.stopFallFlying();
        return pace;
    }

    // ---- flights ----------------------------------------------------------------------------------------------------

    private void fly(final String what, final double size, final double up, final int ticks, final boolean falls) {
        opens(size, up, falls);
        record(what, size, ticks);
    }

    private void rocket(final double size) {
        d.server(() -> Driver.player().getInventory().setItem(Driver.player().getInventory().selected, new ItemStack(Items.FIREWORK_ROCKET, 3)));
        d.ticks(5);
        opens(size, 0, false);
        d.client(() -> KeyMapping.click(mc.options.keyUse.getKey()));
        record("elytra with a rocket", size, 25);
        d.server(() -> Driver.player().getInventory().setItem(Driver.player().getInventory().selected, ItemStack.EMPTY));
    }

    /** Falls and spreads the wings with the key that jumps. The flight begins from rest, or out of a fall as fast as there is. */
    private void opens(final double size, final double up, final boolean falls) {
        final int[] n = {0};
        scene.hang(0.5, HIGH, 0.5);
        d.client(() -> {
            mc.player.setXRot((float) -up);
            mc.player.xRotO = (float) -up;
            if (falls) mc.player.setDeltaMovement(0, -FALL * share(size), 0);
            mc.options.keyJump.setDown(true);
        });
        d.until(() -> {
            if (++n[0] > 40) throw new IllegalStateException("the wings don't open: " + mc.player.getItemBySlot(EquipmentSlot.CHEST));
            return mc.player.isFallFlying();
        });
        d.client(() -> {
            mc.options.keyJump.setDown(false);
            mc.options.keyUp.setDown(true);
            if (!falls) mc.player.setDeltaMovement(Vec3.ZERO);
        });
    }

    /** The player's own game leaps three blocks a tick, forth and back so that the ground beneath stays loaded. The way that the server grants is written down. */
    private void cheats(final String what, final double size) {
        final int ticks = 160;
        final int[] n = {0, 0};
        final double[] at = {0, 0};
        opens(size, 0, false);
        d.until(() -> {
            final double there = Driver.player().getZ();
            if (n[0] == 0) n[1] = put;
            else at[1] += Math.abs(there - at[0]);
            at[0] = there;
            final Vec3 p = mc.player.position();
            mc.player.setPos(p.x, p.y, p.z + (n[0] / 30 % 2 == 0 ? CHEAT : -CHEAT) * share(size));
            return ++n[0] > ticks;
        });
        d.client(() -> {
            final JsonObject o = part(what, size);
            o.addProperty("way", Driver.round(at[1]));
            o.addProperty("ticks", ticks);
            o.addProperty("put", put - n[1]);
            Driver.say(o);
        });
        d.ticks(20);
    }

    // ---- what is written --------------------------------------------------------------------------------------------

    private void record(final String what, final double size, final int ticks) {
        final JsonArray rows = new JsonArray();
        final Vec3[] from = {null};
        final int[] was = {0};
        d.until(() -> {
            final Vec3 at = mc.player.position();
            if (from[0] == null) {
                from[0] = at;
                was[0] = put;
            }
            final JsonArray row = new JsonArray();
            for (final double v : new double[] {at.x - from[0].x, at.y - from[0].y, at.z - from[0].z}) row.add(Math.round(v * 1e6) / 1e6);
            rows.add(row);
            return rows.size() > ticks;
        });
        d.client(() -> {
            final JsonObject o = part(what, size);
            o.addProperty("put", put - was[0]);
            o.addProperty("glides", mc.player.isFallFlying());
            o.add("rows", rows);
            Driver.say(o);
        });
    }

    private static JsonObject part(final String what, final double size) {
        final JsonObject o = Driver.part("flight");
        o.addProperty("what", what);
        o.addProperty("size", size);
        return o;
    }

    // ---- helpers ----------------------------------------------------------------------------------------------------

    /** Dwindle's own share for whoever is small. */
    private static double share(final double size) {
        return size == 1 ? 1 : 0.25;
    }

    private void wears(final boolean feathers) {
        d.command("curios clear @s back");
        d.command("item replace entity @s armor.chest with minecraft:" + (feathers ? "air" : "elytra"));
        if (feathers) d.command("curios replace back 0 @s with icarus:white_feathered_wings");
        d.ticks(10);
    }
}
