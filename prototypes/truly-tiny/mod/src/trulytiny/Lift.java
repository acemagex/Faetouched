package trulytiny;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Only the lift, tick by tick: set down on it while it moves, and standing on it as it starts, stops and turns. */
final class Lift {

    private final Driver d;
    private final Scene scene;
    private final Minecraft mc = Minecraft.getInstance();
    private final int[] down = {16};

    Lift(final Driver d, final Scene scene) {
        this.d = d;
        this.scene = scene;
    }

    void script() {
        scene.build();
        scene.tiny(true);
        // 1. set down on it while it moves, but clear of the pulley: on a lift that has only just left, one stands inside the
        // pulley's block, and the game shoves one out of it and off the lift (the first two runs of 2026-12-28)
        scene.place(Scene.LIFT_X - 6.5, 108, 0.5, -90, 0, true);
        d.server(() -> Scene.motor(down[0]));
        d.ticks(40);
        d.server(() -> {
            if (Scene.level().getBlockState(new BlockPos(Scene.LIFT_X, Scene.LIFT_Y - 1, 0)).is(Blocks.POLISHED_ANDESITE)) {
                down[0] = -16;
                Scene.motor(-16);
            }
        });
        d.until(() -> scene.platform() != null);
        d.ticks(60);
        final int[] id = {0};
        d.client(() -> id[0] = scene.platform().getId());
        d.server(() -> {
            final Entity e = Scene.level().getEntity(id[0]);
            final ServerPlayer p = Driver.player();
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            p.teleportTo(Scene.level(), e.getX() + 0.8, e.getY() + 1.05, e.getZ() + 0.8, Set.of(), 0, 20);
        });
        record("set down on it while it goes down", Scene.SIZE, 40);
        stop();
        // 2. as one plays: it rests, one steps on, it starts
        for (final double size : new double[] {Scene.SIZE, 1}) {
            d.command("dwindle size @s " + size);
            d.ticks(10);
            stepOn();
            d.server(() -> Scene.motor(down[0]));
            record("starts and goes down", size, 100);
            d.server(() -> Scene.motor(0));
            record("stops", size, 30);
            stepOn();
            d.server(() -> Scene.motor(-down[0]));
            record("starts and goes up", size, 80);
            d.server(() -> Scene.motor(down[0]));
            record("turns and goes down", size, 60);
            stop();
        }
    }

    private void stop() {
        d.server(() -> Scene.motor(0));
        d.ticks(30);
    }

    private void stepOn() {
        final double[] y = {0};
        d.client(() -> y[0] = top());
        // asked for when the step runs, as the lift's height isn't known before
        d.server(() -> {
            final ServerPlayer p = Driver.player();
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            p.setDeltaMovement(Vec3.ZERO);
            p.teleportTo(Scene.level(), Scene.LIFT_X + 0.7, y[0], 0.7, Set.of(), 0, 20);
        });
        d.ticks(20);
    }

    /** The lift's upper side, moving or at rest. */
    private double top() {
        final Entity e = scene.platform();
        if (e != null) return e.getY() + 1;
        for (int y = Scene.LIFT_Y - 1; y > 0; y--) if (mc.level.getBlockState(new BlockPos(Scene.LIFT_X, y, 0)).is(Blocks.POLISHED_ANDESITE)) return y + 1;
        return Double.NaN;
    }

    /** Every tick: above the lift, beside its corner, the speed, the height; and the blocks about the player whenever they change. */
    private void record(final String what, final double size, final int ticks) {
        final JsonArray rows = new JsonArray(), blocks = new JsonArray();
        final String[] last = {""};
        final int[] n = {0};
        d.until(() -> {
            final Vec3 at = mc.player.position(), v = mc.player.getDeltaMovement();
            final JsonArray row = new JsonArray();
            for (final double x : new double[] {at.y - top(), at.x - Scene.LIFT_X, at.z, v.x, v.y, v.z, at.y, scene.platform() == null ? 0 : 1}) row.add(Double.isNaN(x) ? 999 : Driver.round(x));
            rows.add(row);
            final StringBuilder now = new StringBuilder();
            for (final BlockPos p : BlockPos.betweenClosed(BlockPos.containing(at).offset(-1, -1, -1), BlockPos.containing(at).offset(1, 2, 1))) {
                final BlockState s = mc.level.getBlockState(p);
                if (!s.isAir()) now.append(s.getBlock().getDescriptionId()).append(s.isSuffocating(mc.level, p) ? "!" : "").append('@').append(p.toShortString()).append(' ');
            }
            if (!now.toString().equals(last[0])) blocks.add(n[0] + ": " + now);
            last[0] = now.toString();
            return ++n[0] >= ticks;
        });
        d.client(() -> {
            final JsonObject o = Driver.part("ride");
            o.addProperty("what", what);
            o.addProperty("size", size);
            o.add("rows", rows);
            o.add("blocks", blocks);
            Driver.say(o);
        });
    }
}
