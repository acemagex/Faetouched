package dev.acemagex.stint.table;

import dev.acemagex.heddle.api.AnchorFrames;
import dev.acemagex.stint.api.TraceSurface;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** The side of a piece that is turned to whoever works on it, as it lies in the world. Pure. */
public record Front(int number, PieceShape.Side side, Lie lie, Vec3 middle) {

    /** The way it faces in the world. */
    public Direction toward() {
        return lie.inWorld(side.normal());
    }

    public Vec3 at(final double x, final double y) {
        return middle.add(lie.inWorld(side.at(x, y)));
    }

    /** What is picked while it is traced on. A piece that lies on its side has its width where its height was. */
    public TraceSurface surface() {
        final Direction right = lie.inWorld(side.right());
        final Vec3 u = AnchorFrames.uAxis(toward());
        final boolean level = Math.abs(u.x * right.getStepX() + u.y * right.getStepY() + u.z * right.getStepZ()) > 0.5;
        return new TraceSurface(middle.add(lie.inWorld(side.centre())), toward(), level ? side.width() : side.height(), level ? side.height() : side.width());
    }
}
