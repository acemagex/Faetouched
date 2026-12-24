package dev.acemagex.anneal.station;

import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.piece.PieceState;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.rules.Course;
import dev.acemagex.anneal.rules.Fire;
import dev.acemagex.anneal.rules.Fire.Blaze;
import dev.acemagex.anneal.rules.Metal;
import dev.acemagex.anneal.rules.Piece;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** The forge hearth: its fire heats the piece in it, and the bellows drive the fire higher for a while. */
public final class HearthEntity extends StationEntity {

    /** What a pull of the bellows came to. */
    public enum Pull {
        /** The last stroke is not over, or the hearth has no fire. */
        NOTHING,
        /** The piece's work is not loaded, so what a hotter fire does to it could not be worked out. */
        UNKNOWN,
        PULLED,
        /** The piece was burning at its limit, as the smith had been told: it burnt away. */
        BURNT_AWAY
    }

    private Blaze blaze = Blaze.NONE;
    /** The piece was hard as it was laid here, so it lies beside the fire to be tempered, and stays there also once it is soft again. */
    private boolean beside;

    public HearthEntity(final BlockPos pos, final BlockState state) {
        super(AnnealBlocks.HEARTH.get(), pos, state);
    }

    /** This hearth's fire: the fire file named as its block is. */
    public Optional<Fire> fire() {
        return level == null ? Optional.empty() : Optional.ofNullable(AnnealData.of(level).fires().get(BuiltInRegistries.BLOCK.getKey(getBlockState().getBlock())));
    }

    /** How much hotter than by itself the fire is now, in degrees. */
    public double extra() {
        return fire().map(f -> f.extra(blaze, now())).orElse(0.0);
    }

    @Override
    public void lay(final ItemStack piece) {
        final PieceState state = piece.get(AnnealItems.PIECE_STATE.get());
        beside = state != null && state.piece().quenched().hard();
        super.lay(piece);
    }

    /** In the fire or beside it; in still air when the hearth's fire file did not load. */
    @Override
    protected Course course(final Metal metal, final Piece piece) {
        return fire().map(f -> beside ? f.tempering(metal, piece) : f.heating(metal, piece, blaze)).orElseGet(() -> metal.cooling(piece.degrees()));
    }

    @Override
    protected Reading taken(final Reading r) {
        return new Reading(r.state(), r.work(), r.metal(), r.now().fromFire());
    }

    /** One pull of the bellows (server). The piece is read again first, since the pull changes its course from here on. */
    public Pull pull() {
        final Optional<Fire> fire = fire();
        if (fire.isEmpty() || !fire.get().ready(blaze, now())) return Pull.NOTHING;
        final Optional<Reading> reading = reading();
        if (reading.isEmpty() && !held().isEmpty()) return Pull.UNKNOWN;
        blaze = fire.get().pulled(blaze, now());
        if (reading.isPresent() && reading.get().now().taken(reading.get().metal(), reading.get().work().shaping())) {
            lose(reading.get().work().burntLeaves());
            return Pull.BURNT_AWAY;
        }
        reading.ifPresentOrElse(r -> write(r.warned().now()), this::changed);
        return Pull.PULLED;
    }

    /** Copied here from a world whose clock is ahead (server): what it was driven to there would never sink until this clock had caught up. */
    @Override
    public void onLoad() {
        super.onLoad();
        if (level.isClientSide() || blaze.on(now()).equals(blaze)) return;
        blaze = Blaze.NONE;
        changed();
    }

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("extra", blaze.extra());
        tag.putLong("pulled", blaze.at());
        tag.putBoolean("beside", beside);
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        blaze = tag.contains("pulled") ? new Blaze(tag.getDouble("extra"), tag.getLong("pulled")) : Blaze.NONE;
        beside = tag.getBoolean("beside");
    }
}
