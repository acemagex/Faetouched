package dev.acemagex.wicket.room;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.Vec3;

/**
 * Where a boat of the castle lies. An empty one that somebody left out on the lake comes back to it by itself. The place is kept with
 * the boat, since its land may be let go of while it is out there.
 */
final class Mooring {

    private static final String KEPT = "wicket_mooring";
    /** Blocks a tick at most, how much slower it gets near the shore, and how near it is there: a wave moves it so far. */
    private static final double SPEED = 0.16, SLOWS = 0.15, THERE = 0.25;
    /** Degrees a tick. */
    private static final float TURNS = 4;

    private Mooring() {
    }

    /** The first place in which the castle sees it is its own. */
    static void keep(final Boat b) {
        final CompoundTag all = b.getPersistentData();
        if (all.contains(KEPT)) return;
        final CompoundTag at = new CompoundTag();
        at.putDouble("x", b.getX());
        at.putDouble("z", b.getZ());
        at.putFloat("yaw", b.getYRot());
        all.put(KEPT, at);
    }

    /** Before the boat moves in this tick. */
    static void pull(final Boat b) {
        if (b.isVehicle() || !b.getPersistentData().contains(KEPT)) return;
        final CompoundTag at = b.getPersistentData().getCompound(KEPT);
        final Vec3 way = new Vec3(at.getDouble("x") - b.getX(), 0, at.getDouble("z") - b.getZ());
        final double far = way.length();
        if (far < THERE) return;
        b.setYRot(Mth.approachDegrees(b.getYRot(), at.getFloat("yaw"), TURNS));
        final Vec3 v = way.scale(Math.min(SPEED, SLOWS * far) / far);
        b.setDeltaMovement(v.x, b.getDeltaMovement().y, v.z);
    }
}
