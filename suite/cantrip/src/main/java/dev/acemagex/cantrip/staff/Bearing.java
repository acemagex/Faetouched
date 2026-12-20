package dev.acemagex.cantrip.staff;

import dev.acemagex.cantrip.engine.ChargeBook;
import dev.acemagex.cantrip.engine.Loadout;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;
import net.minecraft.resources.ResourceLocation;

/**
 * One player bearing one staff: its charges as they are used, and its loadout, kept in step with the component [contract 2.7,
 * 3.1]. While a player bears a staff the book here is the one that
 * counts: what is written on the staff follows it.
 */
public final class Bearing {

    private final UUID bearer;
    private final BiFunction<StaffData, Long, Loadout> loadouts;
    private StaffData data;
    private ChargeBook book;
    private Map<ResourceLocation, ChargeBook.SpellState> written;
    private Loadout loadout;

    /**
     * @param loadouts makes a loadout of a staff's parts under a version number
     * @param version  a number never given to any other loadout on this server
     */
    Bearing(final UUID bearer, final StaffData data, final long clock, final BiFunction<StaffData, Long, Loadout> loadouts, final long version) {
        this.bearer = bearer;
        this.loadouts = loadouts;
        take(data, clock);
        this.loadout = loadouts.apply(data, version);
    }

    private void take(final StaffData next, final long clock) {
        data = next;
        book = ChargeBook.of(next.charges().spells());
        // Another's staff, its waits on that player's clock: carried over as the time they had left. One nobody has borne has none.
        if (next.charges().bearer().filter(b -> !b.equals(bearer)).isPresent()) book.handOver(next.charges().clock(), clock);
        written = next.charges().spells();
    }

    /**
     * The staff as it lies in the inventory now. A change from outside (a command, a gem swapped, a staff put back from
     * somewhere) is taken over: its charges if those changed, its parts if those did. Our own writing is no change.
     *
     * @param version used if a new loadout is made
     * @return whether the loadout is a new one
     */
    boolean see(final StaffData now, final long clock, final java.util.function.LongSupplier version) {
        if (now == data) return false;
        final boolean parts = !now.sameParts(data);
        if (!now.charges().equals(data.charges())) take(now, clock);
        else data = now;
        if (parts) loadout = loadouts.apply(now, version.getAsLong());
        return parts;
    }

    /** The same staff on a bearer who has changed (what they wear): a new loadout of it. */
    void renew(final long version) {
        loadout = loadouts.apply(data, version);
    }

    /** The staff to write back, if its charges have moved since it was last written. */
    Optional<StaffData> toWrite(final long clock) {
        final Map<ResourceLocation, ChargeBook.SpellState> now = book.state();
        if (now.equals(written)) return Optional.empty();
        data = data.withCharges(data.charges().next(now, bearer, clock));
        written = data.charges().spells();
        return Optional.of(data);
    }

    public StaffData data() {
        return data;
    }

    public ChargeBook book() {
        return book;
    }

    public Loadout loadout() {
        return loadout;
    }
}
