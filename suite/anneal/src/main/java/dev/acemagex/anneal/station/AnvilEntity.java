package dev.acemagex.anneal.station;

import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.rules.Course;
import dev.acemagex.anneal.rules.Metal;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.anneal.rules.Piece.Blow;
import dev.acemagex.anneal.rules.Piece.Struck;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/** The smith's anvil: the piece lies on it, cooling, and takes the blows. */
public final class AnvilEntity extends StationEntity {

    /** A blow as it landed: the piece as it was struck, what the blow did, and for the last one how well the piece was forged. */
    public record Landed(Reading struck, Piece after, Blow blow, double score) { }

    /** When the last blow landed; never saved, since it only holds blows apart. */
    private long lastBlow = Long.MIN_VALUE / 2;

    public AnvilEntity(final BlockPos pos, final BlockState state) {
        super(AnnealBlocks.ANVIL.get(), pos, state);
    }

    @Override
    protected Course course(final Metal metal, final Piece piece) {
        return metal.cooling(piece.degrees());
    }

    /** Whether a blow this soon after the last still counts as one of its own. */
    public boolean ready(final int interval) {
        return now() - lastBlow >= interval || now() < lastBlow;
    }

    /** One blow (server): the piece takes shape, cracks, is finished or is lost; empty when no piece lies here. */
    public Optional<Landed> strike(final ServerPlayer player) {
        final Optional<Reading> reading = reading();
        if (reading.isEmpty()) return Optional.empty();
        final Reading r = reading.get();
        final Struck s = r.now().struck(r.metal(), r.work().shaping());
        final double score = r.work().shaping().score(s.piece());
        lastBlow = now();
        switch (s.blow()) {
            case SHAPED, FORGED, CRACKED -> write(s.piece().warned(r.work().shaping()));
            case FINISHED -> {
                write(s.piece());
                lay(made(player, r.work(), r.state().work()));
            }
            case BROKEN -> lose(r.work().brokenLeaves());
            case CRUMBLED -> lose(r.work().burntLeaves());
        }
        return Optional.of(new Landed(r, s.piece(), s.blow(), score));
    }
}
