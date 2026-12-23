package dev.acemagex.anneal.station;

import com.mojang.logging.LogUtils;
import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.data.WorkFile;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.rules.Course;
import dev.acemagex.anneal.rules.Metal;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.anneal.rules.Piece.Blow;
import dev.acemagex.anneal.rules.Piece.Struck;
import dev.acemagex.heddle.api.MadeEvent;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;

/** The smith's anvil: the piece lies on it, cooling, and takes the blows. */
public final class AnvilEntity extends StationEntity {

    private static final Logger LOG = LogUtils.getLogger();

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
            case SHAPED, CRACKED -> write(s.piece().warned(r.metal(), r.work().shaping()));
            case FINISHED -> {
                write(s.piece());
                lay(made(player, r, score));
            }
            case BROKEN -> lose(r.work().brokenLeaves());
            case CRUMBLED -> lose(r.work().burntLeaves());
        }
        return Optional.of(new Landed(r, s.piece(), s.blow(), score));
    }

    /** What the piece became: the work's result, after its own outcomes and every listener have had it. */
    private ItemStack made(final ServerPlayer player, final Reading r, final double score) {
        final WorkFile.Portion<Item> result = r.work().result();
        final Outputs outputs = Outputs.ofItems(List.of(new ItemStack(result.item(), result.count())));
        final RuleContext context = RuleContext.of(level).position(worldPosition).actor(player).item(held()).score(score).build();
        AnnealData.finish(r.state().work()).ifPresent(finish -> {
            try {
                finish.apply(context, outputs);
            } catch (final RuntimeException ex) {
                LOG.error("Anneal: the finish of {} failed: {}", r.state().work(), ex.toString(), ex);
            }
        });
        return MadeEvent.post(r.state().work(), List.of(held()), List.of(), outputs, context).items().getFirst();
    }
}
