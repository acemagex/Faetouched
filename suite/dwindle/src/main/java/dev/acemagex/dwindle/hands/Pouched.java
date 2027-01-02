package dev.acemagex.dwindle.hands;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * What is in a pouch (docs/tiny-hands.md): each kind once, in the order they came. Never changed: a change makes a new one.
 *
 * @param chosen which of them the hand sets down, by its place in the list
 */
public record Pouched(List<Pile> kinds, int chosen) {

    /** So many kinds, and it takes no new one. */
    static final int MOST = 256;
    static final Pouched EMPTY = new Pouched(List.of(), 0);

    static final Codec<Pouched> SAVED = RecordCodecBuilder.create(i -> i.group(
            Pile.SAVED.listOf().fieldOf("kinds").forGetter(Pouched::kinds),
            Codec.INT.optionalFieldOf("chosen", 0).forGetter(Pouched::chosen)).apply(i, Pouched::new));
    static final StreamCodec<ByteBuf, Pouched> SENT = StreamCodec.composite(Pile.SENT.apply(ByteBufCodecs.list()), Pouched::kinds, ByteBufCodecs.VAR_INT, Pouched::chosen, Pouched::new);

    public Pouched {
        kinds = List.copyOf(kinds);
        // a pouch written by hand or by a command may name one twice
        if (kinds.stream().map(Pile::kind).distinct().count() < kinds.size()) {
            final Map<ResourceLocation, Pile> once = new LinkedHashMap<>();
            for (final Pile p : kinds) once.merge(p.kind(), p, (a, b) -> a.fits(b.count()) ? a.plus(b.count()) : new Pile(a.kind(), Pile.MOST));
            kinds = List.copyOf(once.values());
        }
        chosen = kinds.isEmpty() ? 0 : Math.clamp(chosen, 0, kinds.size() - 1);
    }

    private int at(final ResourceLocation kind) {
        for (int i = 0; i < kinds.size(); i++) if (kinds.get(i).kind().equals(kind)) return i;
        return -1;
    }

    public int count(final ResourceLocation kind) {
        final int at = at(kind);
        return at < 0 ? 0 : kinds.get(at).count();
    }

    boolean takes(final ResourceLocation kind, final int more) {
        final int at = at(kind);
        return at < 0 ? kinds.size() < MOST && more <= Pile.MOST : kinds.get(at).fits(more);
    }

    /** With so many more of a kind, or fewer. What it holds none of any more leaves the list, and the hand keeps to what it had chosen. */
    Pouched with(final ResourceLocation kind, final int more) {
        if (more == 0) return this;
        final List<Pile> next = new ArrayList<>(kinds);
        final int at = at(kind);
        if (at < 0) {
            next.add(new Pile(kind, more));
            return new Pouched(next, chosen);
        }
        final int now = next.get(at).count() + more;
        if (now < 0) throw new IllegalArgumentException(kind + ": " + now);
        if (now > 0) {
            next.set(at, new Pile(kind, now));
            return new Pouched(next, chosen);
        }
        next.remove(at);
        return new Pouched(next, at < chosen ? chosen - 1 : chosen);
    }

    /** The next one, or the one before, round and round. */
    Pouched step(final int by) {
        return kinds.isEmpty() ? this : new Pouched(kinds, Math.floorMod(chosen + by, kinds.size()));
    }

    Pouched choose(final ResourceLocation kind) {
        final int at = at(kind);
        return at < 0 ? this : new Pouched(kinds, at);
    }
}
