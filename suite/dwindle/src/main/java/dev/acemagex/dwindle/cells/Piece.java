package dev.acemagex.dwindle.cells;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One tiny block or small piece: what it is, and what it carries.
 */
public record Piece(BlockState state, Own own) {

    public static final Piece AIR = new Piece(Blocks.AIR.defaultBlockState(), Own.PLAIN);

    public Piece {
        if (state.isAir()) {
            state = Blocks.AIR.defaultBlockState();
            own = Own.PLAIN;
        }
    }

    /** One like any other. */
    public static Piece of(final BlockState state) {
        return state.isAir() ? AIR : new Piece(state, Own.PLAIN);
    }

    /** What it is in the bag. */
    public Kind kind() {
        return new Kind(Kind.of(state.getBlock()).id(), own);
    }

    public boolean isAir() {
        return state.isAir();
    }

    /** The same one in another state, as a door that opened: it keeps what it carries while its item stays the same. Anything else is a new one, and plain. */
    public Piece now(final BlockState next) {
        return !next.isAir() && next.getBlock().asItem() == state.getBlock().asItem() ? new Piece(next, own) : of(next);
    }
}
