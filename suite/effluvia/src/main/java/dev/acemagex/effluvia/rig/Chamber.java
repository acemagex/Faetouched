package dev.acemagex.effluvia.rig;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * One sealed glass box of the test rig, planned and not yet built. Its cells count from 0 inside the shell; the shell lies
 * at -1 and at the width, height and depth. A later piece at a cell replaces an earlier one.
 */
final class Chamber {

    static final String GLASS = "minecraft:glass";
    static final String FLOOR = "minecraft:smooth_stone";
    static final String DIVIDER = "minecraft:red_stained_glass";
    /** For a rule that needs the sky: stained glass would shade the gas under it. */
    static final String DARK_DIVIDER = "minecraft:red_concrete";
    /** Lets light and eyes through, and still keeps the sky from the gas under it. */
    static final Piece SHADE = Piece.block("minecraft:gray_stained_glass");
    /** Holds gas and lets rain, light and hands through. */
    static final Piece WINDOW = new Piece("minecraft:light", Map.of("level", "0"), false);

    /** A block by id with some of its properties, or a source of a fluid. */
    record Piece(String id, Map<String, String> state, boolean fluid) {
        static Piece block(final String id) {
            return new Piece(id, Map.of(), false);
        }
    }

    record Placed(int x, int y, int z, Piece piece) {
    }

    /** A cell full of so many layers of a gas, by its number. */
    record Filled(int x, int y, int z, int gas, int layers) {
    }

    /** What stands above the chamber: what it is, what should happen, how to start it, and what to beware of. */
    record Sign(String what, String expect, String start, List<String> beware) {
        List<String> lines() {
            final List<String> out = new ArrayList<>(List.of(what, "Expect: " + expect, "Start: " + start));
            if (!beware.isEmpty()) {
                out.add("Warning: " + String.join("; ", beware));
            }
            return out;
        }
    }

    final int width;
    final int height;
    final int depth;
    final List<Placed> pieces = new ArrayList<>();
    final List<Filled> gases = new ArrayList<>();
    /** The block to break, in {@link #pieces} too. */
    Placed divider;
    /** What the roof is made of over the inside. */
    Piece roof = Piece.block(GLASS);
    /** Whether it shows what a place or a time does to its gas by itself. */
    boolean ofPlace;
    /** How far its explosion reaches, or 0. */
    int reach;
    Sign sign;
    /** Its lowest corner in the world, shell included. */
    int x;
    int y;
    int z;

    Chamber(final int width, final int height, final int depth) {
        this.width = width;
        this.height = height;
        this.depth = depth;
    }

    void put(final int px, final int py, final int pz, final Piece piece) {
        pieces.add(new Placed(px, py, pz, piece));
    }

    void put(final int px, final int py, final int pz, final String block) {
        put(px, py, pz, Piece.block(block));
    }

    void fill(final int px, final int py, final int pz, final int gas, final int layers) {
        gases.add(new Filled(px, py, pz, gas, layers));
    }

    void putLayers(final int from, final int count, final Piece piece) {
        for (int py = from; py < from + count; py++) {
            for (int px = 0; px < width; px++) {
                for (int pz = 0; pz < depth; pz++) {
                    put(px, py, pz, piece);
                }
            }
        }
    }

    /** One divider block in the front row, reached through a window in the front wall. */
    void divide(final int px, final int py, final String block) {
        put(px, py, 0, block);
        divider = pieces.getLast();
        put(px, py, -1, WINDOW);
    }

    /** A whole layer of divider; the block to break is its middle one in the front row. */
    void divideLayer(final int py) {
        putLayers(py, 1, Piece.block(DIVIDER));
        divide(width / 2, py, DIVIDER);
    }

    /** What stands at an inner cell or in the shell once all is placed; null for air and gas. */
    Piece pieceAt(final int px, final int py, final int pz) {
        for (int i = pieces.size() - 1; i >= 0; i--) {
            final Placed p = pieces.get(i);
            if (p.x == px && p.y == py && p.z == pz) {
                return p.piece;
            }
        }
        final boolean inside = px >= 0 && px < width && pz >= 0 && pz < depth;
        if (inside && py >= 0 && py < height) {
            return null;
        }
        return py < 0 ? Piece.block(FLOOR) : inside && py == height ? roof : Piece.block(GLASS);
    }
}
