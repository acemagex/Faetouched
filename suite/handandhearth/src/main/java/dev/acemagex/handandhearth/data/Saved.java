package dev.acemagex.handandhearth.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.handandhearth.rules.State;
import dev.acemagex.handandhearth.rules.Work;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** How a station and a half-worked piece are kept in a world and sent to a client: whole, so that saving one changes nothing. */
public final class Saved {

    private static final Codec<Map<String, Long>> AMOUNTS = Codec.unboundedMap(Codec.STRING, Codec.LONG);
    /** More slots than any station has: a broken save makes no list without end. */
    private static final int SLOTS = 256;

    public static final Codec<Work> WORK = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("process").forGetter(Work::process),
            Codec.STRING.fieldOf("stage").forGetter(Work::stage),
            AMOUNTS.optionalFieldOf("doses", Map.of()).forGetter(Work::doses)
    ).apply(i, Work::new));

    private record Placed(int slot, Work work) { }

    private static final Codec<Placed> PLACED = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(0, SLOTS - 1).fieldOf("slot").forGetter(Placed::slot),
            WORK.fieldOf("work").forGetter(Placed::work)
    ).apply(i, Placed::new));

    public static final Codec<State> STATE = RecordCodecBuilder.<State>create(i -> i.group(
            Codec.STRING.fieldOf("clock").forGetter(State::clock),
            Codec.LONG.fieldOf("at").forGetter(State::at),
            Codec.LONG.fieldOf("looked").forGetter(State::looked),
            Codec.LONG.optionalFieldOf("alone", 0L).forGetter(State::alone),
            AMOUNTS.optionalFieldOf("seen", Map.of()).forGetter(State::seen),
            AMOUNTS.optionalFieldOf("levels", Map.of()).forGetter(State::levels),
            AMOUNTS.optionalFieldOf("pools", Map.of()).forGetter(State::pools),
            Codec.intRange(0, SLOTS).fieldOf("slots").forGetter(s -> s.slots().size()),
            PLACED.listOf().optionalFieldOf("works", List.of()).forGetter(Saved::placed)
    ).apply(i, (clock, at, looked, alone, seen, levels, pools, count, works) -> {
        final List<Optional<Work>> slots = new ArrayList<>(Collections.nCopies(count, Optional.empty()));
        for (final Placed p : works) {
            while (slots.size() <= p.slot()) slots.add(Optional.empty());
            slots.set(p.slot(), Optional.of(p.work()));
        }
        return new State(clock, at, looked, alone, seen, levels, pools, slots);
    })).validate(s -> s.alone() >= 0 ? DataResult.success(s) : DataResult.error(() -> "alone for less than no time"));

    private Saved() {
    }

    private static List<Placed> placed(final State s) {
        final List<Placed> out = new ArrayList<>();
        for (int k = 0; k < s.slots().size(); k++) {
            final int slot = k;
            s.slots().get(k).ifPresent(w -> out.add(new Placed(slot, w)));
        }
        return out;
    }
}
