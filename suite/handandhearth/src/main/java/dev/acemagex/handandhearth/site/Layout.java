package dev.acemagex.handandhearth.site;

import dev.acemagex.handandhearth.data.StationFile;
import dev.acemagex.handandhearth.surface.Grid;
import dev.acemagex.handandhearth.surface.Spots;
import dev.acemagex.helve.api.Surfaces;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Where everything of a process site is. A spot is measured from the middle of the block's floor, as somebody sees it who stands
 * before the block.
 *
 * @param body    the block itself, which the crosshair and feet meet; within the block
 * @param places  where things lie, each a slot
 * @param handles what a hand works, by name
 * @param arrow   what sends a finished thing on
 */
public record Layout(Spot body, List<Spot> places, Map<String, Spot> handles, Spot arrow) implements Spots {

    /** Blocks from the middle of the block's floor that a part reaches at most. */
    public static final double REACH = 3;
    /** With what goes before it, no longer than the key of a part may be. */
    private static final Pattern NAME = Pattern.compile("[a-z0-9_]{1,24}");
    private static final double NEAR = 1e-9;

    /**
     * A box that stands so far to the right, up, and ahead towards whoever stands before the block.
     *
     * @param up the height of its floor; the others are its middle's
     */
    public record Spot(double right, double up, double ahead, double wide, double high, double deep) {

        /** Narrower than this no crosshair would find it. */
        private static final double LEAST = 0.05;

        public Spot {
            if (!(wide >= LEAST && high >= LEAST && deep >= LEAST)) throw new IllegalArgumentException("a spot is at least " + LEAST + " blocks wide, high and deep, not " + wide + ", " + high + ", " + deep);
        }

        Vec3 at(final Direction front) {
            return Grid.turned(right, up, ahead, front);
        }

        AABB box(final Direction front) {
            return Grid.box(at(front), wide, deep, high, front);
        }

        private boolean within(final double sideways, final double least, final double most) {
            return Math.abs(right) + wide / 2 <= sideways + NEAR && Math.abs(ahead) + deep / 2 <= sideways + NEAR && up >= least - NEAR && up + high <= most + NEAR;
        }

        private boolean inside(final Spot other) {
            final AABB a = box(Direction.SOUTH);
            final AABB b = other.box(Direction.SOUTH).inflate(NEAR);
            return b.minX <= a.minX && b.minY <= a.minY && b.minZ <= a.minZ && b.maxX >= a.maxX && b.maxY >= a.maxY && b.maxZ >= a.maxZ;
        }
    }

    public Layout {
        places = List.copyOf(places);
        handles = Collections.unmodifiableMap(new TreeMap<>(handles));
        if (places.isEmpty() || places.size() > Grid.MOST) throw new IllegalArgumentException("a site has 1 to " + Grid.MOST + " places, not " + places.size());
        if (handles.size() > StationFile.HANDLES) throw new IllegalArgumentException("a site has at most " + StationFile.HANDLES + " handles, not " + handles.size());
        // with the arrow
        if (places.size() + handles.size() >= Surfaces.MAX_PARTS) throw new IllegalArgumentException("a site has at most " + (Surfaces.MAX_PARTS - 1) + " places and handles together, not " + (places.size() + handles.size()));
        handles.keySet().stream().filter(n -> !NAME.matcher(n).matches()).findFirst().ifPresent(n -> {
            throw new IllegalArgumentException("a handle's name is 1 to 24 lower-case letters, digits or underscores, not " + n);
        });
        if (!body.within(0.5, 0, 1)) throw new IllegalArgumentException("a site's body is within its block, not " + body);
        final Spot solid = body;
        Stream.of(places, handles.values(), List.of(arrow)).flatMap(Collection::stream).forEach(s -> {
            if (!s.within(REACH, -REACH, REACH)) throw new IllegalArgumentException("a site's parts are at most " + REACH + " blocks away, not " + s);
            if (s.inside(solid)) throw new IllegalArgumentException("no crosshair meets what is inside the body: " + s);
        });
    }

    @Override
    public int count() {
        return places.size();
    }

    @Override
    public Vec3 at(final int slot, final Direction front) {
        return places.get(slot).at(front);
    }

    @Override
    public AABB box(final int slot, final Direction front) {
        return places.get(slot).box(front);
    }

    @Override
    public double size(final int slot) {
        return Math.min(places.get(slot).wide(), places.get(slot).deep());
    }

    @Override
    public Vec3 arrow(final Direction front) {
        return arrow.at(front);
    }

    @Override
    public AABB arrowBox(final Direction front) {
        return arrow.box(front);
    }
}
