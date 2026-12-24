package dev.acemagex.anneal.station;

import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.piece.AnnealItems;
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

    /** A blow as it landed: the piece as it was struck and as the blow left it, and what the blow did. {@code next} is the piece it goes on as, if the last blow made one. */
    public record Landed(Reading struck, Reading after, Blow blow, Optional<Reading> next) { }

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
        final Reading after = r.with(s.piece());
        lastBlow = now();
        switch (s.blow()) {
            case SHAPED, FORGED, CRACKED -> write(s.piece().warned(r.work().shaping()));
            case FINISHED -> {
                write(s.piece());
                lay(AnnealItems.goesOn(AnnealData.of(level), made(player, after), held()));
            }
            case BROKEN -> lose(r.work().brokenLeaves());
            case CRUMBLED -> lose(r.work().burntLeaves());
        }
        final Optional<Reading> next = s.blow() == Blow.FINISHED ? reading() : Optional.empty();
        next.ifPresent(on -> write(on.now().warned(on.work().shaping())));
        return Optional.of(new Landed(r, after, s.blow(), next));
    }
}
