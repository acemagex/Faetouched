package dev.acemagex.heddle.scene;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.EffectRun;
import dev.acemagex.heddle.api.TargetId;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * One level's timed effect runs on the server (suite/heddle/docs/scenes-picking-and-effects.md): each with its id, its end tick and the
 * player left out (never sent to them, late or not). Answers which runs a player newly tracking a chunk or an entity
 * should be sent, with the ticks left. Pure: time is a tick count, so it is tested without the game. Internal.
 */
public final class RunBook {

    /** A live run: it ends after tick {@code end}. */
    public record Live(long id, EffectRun run, long end, @Nullable UUID except) {
        /** The ticks left at {@code now}, 0 once over. */
        public int ticksLeft(final long now) {
            return (int) Math.max(0, end - now);
        }
    }

    private final Map<Long, Live> runs = new LinkedHashMap<>();

    public void add(final Live l) {
        runs.put(l.id(), l);
    }

    @Nullable
    public Live get(final long id) {
        return runs.get(id);
    }

    public boolean remove(final long id) {
        return runs.remove(id) != null;
    }

    public int size() {
        return runs.size();
    }

    public void clear() {
        runs.clear();
    }

    /** Drops the runs over at {@code now}; answers their ids. */
    public List<Long> expire(final long now) {
        final List<Long> out = new ArrayList<>();
        for (final Iterator<Live> it = runs.values().iterator(); it.hasNext();) {
            final Live l = it.next();
            if (l.end() <= now) {
                out.add(l.id());
                it.remove();
            }
        }
        return out;
    }

    /** The live runs whose first anchor lies in this chunk (a face, a zone point, a free point), not left out for this player. */
    public List<Live> inChunk(final ChunkPos chunk, final UUID player, final long now) {
        final List<Live> out = new ArrayList<>();
        for (final Live l : runs.values()) if (l.end() > now && !player.equals(l.except()) && chunkOf(l.run()).filter(chunk::equals).isPresent()) out.add(l);
        return out;
    }

    /** The live runs whose first anchor is on this entity, not left out for this player. */
    public List<Live> onEntity(final UUID entity, final UUID player, final long now) {
        final List<Live> out = new ArrayList<>();
        for (final Live l : runs.values()) {
            if (l.end() > now && !player.equals(l.except()) && l.run().call().at() instanceof Anchor.EntityPoint p && p.uuid().equals(entity)) out.add(l);
        }
        return out;
    }

    /**
     * The live runs with either anchor on this entity (any player): they end when it is removed, and a player's when they
     * respawn or change dimension.
     */
    public List<Long> onEntityAny(final UUID entity) {
        final List<Long> out = new ArrayList<>();
        for (final Live l : runs.values()) {
            final boolean first = l.run().call().at() instanceof Anchor.EntityPoint p && p.uuid().equals(entity);
            final boolean second = l.run().to().isPresent() && l.run().to().get() instanceof Anchor.EntityPoint q && q.uuid().equals(entity);
            if (first || second) out.add(l.id());
        }
        return out;
    }

    /** The chunk holding a run's first anchor, where it has one (an entity point has none: it goes with its entity). */
    public static Optional<ChunkPos> chunkOf(final EffectRun run) {
        return switch (run.call().at()) {
            case Anchor.Face f -> Optional.of(new ChunkPos(f.pos()));
            case Anchor.ZonePoint z -> run.call().target().id() instanceof TargetId.Zone zone
                    ? Optional.of(new ChunkPos(BlockPos.containing(Vec3.atLowerCornerOf(zone.corner()).add(z.offset())))) : Optional.empty();
            case Anchor.Point p -> Optional.of(new ChunkPos(BlockPos.containing(p.pos())));
            default -> Optional.empty();
        };
    }
}
