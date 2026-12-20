package dev.acemagex.cantrip.staff;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.engine.ChargeBook;
import dev.acemagex.cantrip.engine.Loadout;
import dev.acemagex.cantrip.engine.Services;
import dev.acemagex.cantrip.engine.Tempo;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.RuleContext;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * The server's finder of attuned staves [contract 3.2]: each player's, wherever it is in their own inventory, with its charges
 * and its loadout; and each player's tempo. Looked over once a tick and before each cast. Server thread only.
 *
 * <p>A player with no staff on them has an empty book and empty faces, or no loadout at all if they wear no curio either: the
 * engine then casts nothing and recharges nothing. Whether they bear a staff is what {@link #bearing} says, never the loadout.
 */
public final class Staves implements Services.CasterStore {

    /** One player: their tempo, and the staff they bear, if it is on them. */
    private static final class Holder {
        final ServerPlayer player;
        final Tempo tempo;
        int slot = -1;
        ItemStack stack = ItemStack.EMPTY;
        Bearing bearing;
        WornCurios worn = WornCurios.NONE;
        /** The files what is worn was last matched against; -1: something worn has changed since. */
        long wornBy = -1;
        /** With no staff on them, what their curios alone make: four empty faces. */
        Loadout bare;

        Holder(final ServerPlayer player, final Tempo tempo) {
            this.player = player;
            this.tempo = tempo;
        }
    }

    private final Map<UUID, Holder> holders = new HashMap<>();
    /** The loadouts' versions, one count for every player: the pipeline remembers spells by bearer and version, so a count
     *  begun again at a login would bring back an earlier staff's. */
    private final AtomicLong versions = new AtomicLong();

    /** A player is here (a login, a respawn: a new player object), with the tempo they had. */
    public void arrive(final ServerPlayer player) {
        final Holder was = holders.get(player.getUUID());
        if (was != null) write(was);
        final CasterData c = CantripItems.CASTER.get(player);
        holders.put(player.getUUID(), new Holder(player, was != null ? was.tempo : Tempo.of(c.recoveryUntil(), c.combatUntil())));
        look(player);
    }

    /** A player leaves the server: what they hold is written while it is still to be saved. */
    public void leave(final ServerPlayer player) {
        final Holder h = holders.remove(player.getUUID());
        if (h == null) return;
        write(h);
        keepTempo(h);
    }

    /** The server has stopped. */
    public void clear() {
        holders.clear();
    }

    private void keepTempo(final Holder h) {
        CantripItems.CASTER.update(h.player, c -> c.withTempo(h.tempo.recoveryUntil(), h.tempo.combatUntil()));
    }

    private static long clock(final ServerPlayer player) {
        return HeddleApi.activities().clock(player);
    }

    /** Finds the player's attuned staff and takes over what changed on it. Whether what they bear is another staff, or another
     *  set of parts, than before. */
    public boolean look(final ServerPlayer player) {
        final Holder h = holders.get(player.getUUID());
        if (h == null || h.player != player) return false;
        final boolean dressed = dress(h);
        final Optional<UUID> attuned = CantripItems.CASTER.get(player).staff();
        final int slot = attuned.map(id -> find(player, id, h.slot)).orElse(-1);
        if (slot < 0) {
            final boolean had = h.bearing != null;
            h.slot = -1;
            h.stack = ItemStack.EMPTY;
            h.bearing = null;
            if (had || dressed) h.bare = h.worn.isEmpty() ? null : loadout(h, StaffData.BARE, versions.incrementAndGet());
            return had || dressed;
        }
        h.bare = null;
        final ItemStack stack = player.getInventory().getItem(slot);
        final StaffData data = stack.get(CantripItems.STAFF.get());
        h.slot = slot;
        h.stack = stack;
        if (h.bearing == null || !h.bearing.data().id().equals(data.id())) {
            h.bearing = new Bearing(player.getUUID(), data, clock(player), (d, version) -> loadout(h, d, version), versions.incrementAndGet());
            return true;
        }
        if (h.bearing.see(data, clock(player), versions::incrementAndGet)) return true;
        if (dressed) h.bearing.renew(versions.incrementAndGet());
        return dressed;
    }

    /** Something this player wears has changed: it is looked at again the next time they are. */
    public void worn(final ServerPlayer player) {
        final Holder h = holders.get(player.getUUID());
        if (h != null) h.wornBy = -1;
    }

    /** What the player wears, matched again if it or the files have changed; whether it makes another loadout. */
    private static boolean dress(final Holder h) {
        final Definitions defs = Cantrip.definitions();
        if (h.wornBy == defs.generation()) return false;
        h.wornBy = defs.generation();
        final WornCurios now = WornCurios.of(h.player, defs);
        if (now.equals(h.worn)) return false;
        h.worn = now;
        return true;
    }

    /** What a player's worn curios come to, as last looked at. */
    public WornCurios wornBy(final UUID player) {
        return Optional.ofNullable(holders.get(player)).map(h -> h.worn).orElse(WornCurios.NONE);
    }

    /** The slot of the staff with this ID: a hand first (of two copies the one held counts), then where it was, then anywhere. */
    private static int find(final ServerPlayer player, final UUID id, final int last) {
        final Inventory inv = player.getInventory();
        if (is(inv.getItem(inv.selected), id)) return inv.selected;
        if (is(inv.getItem(Inventory.SLOT_OFFHAND), id)) return Inventory.SLOT_OFFHAND;
        if (last >= 0 && is(inv.getItem(last), id)) return last;
        for (int i = 0; i < inv.getContainerSize(); i++) if (is(inv.getItem(i), id)) return i;
        return -1;
    }

    private static boolean is(final ItemStack stack, final UUID id) {
        final StaffData d = stack.get(CantripItems.STAFF.get());
        return d != null && d.id().filter(id::equals).isPresent();
    }

    /** Writes a player's staff if its charges have moved. After a cast and at each tick's end. */
    public void write(final ServerPlayer player) {
        final Holder h = holders.get(player.getUUID());
        if (h != null) write(h);
    }

    private void write(final Holder h) {
        if (h.bearing == null) return;
        // Only on the stack it was read from, and only while that is still the same staff: one that has left meanwhile keeps
        // what it was last given.
        if (h.stack.isEmpty() || h.stack.get(CantripItems.STAFF.get()) != h.bearing.data()) return;
        h.bearing.toWrite(clock(h.player)).ifPresent(next -> h.stack.set(CantripItems.STAFF.get(), next));
    }

    /** Whether the player's attuned staff is in this hand. */
    public boolean inHand(final ServerPlayer player, final InteractionHand hand) {
        final Holder h = holders.get(player.getUUID());
        return h != null && h.bearing != null && player.getItemInHand(hand) == h.stack;
    }

    public Optional<Bearing> bearing(final UUID player) {
        return Optional.ofNullable(holders.get(player)).map(h -> h.bearing);
    }

    /** The staff a player bears, as it was last seen or written. */
    public Optional<StaffData> data(final ServerPlayer player) {
        return bearing(player.getUUID()).map(Bearing::data);
    }

    /** The stack itself, for a rule to look at: Heddle copies what it is given. */
    public Optional<ItemStack> stack(final UUID player) {
        return Optional.ofNullable(holders.get(player)).filter(h -> h.bearing != null).map(h -> h.stack);
    }

    public List<ServerPlayer> players() {
        return holders.values().stream().map(h -> h.player).toList();
    }

    /** A loadout of a staff this player does not bear, as if they did: for a screen. Each is one no other has the version of. */
    public Loadout preview(final ServerPlayer player, final StaffData staff) {
        return loadout(holders.computeIfAbsent(player.getUUID(), k -> new Holder(player, new Tempo())), staff, versions.incrementAndGet());
    }

    private static Loadout loadout(final Holder h, final StaffData d, final long version) {
        return new Loadout(version, d.frame(), d.wood(), d.enchantment(), d.readable() ? d.faces().stream().map(f -> face(h.player, f)).toList() : List.of(),
                h.worn.sources(), h.worn.results());
    }

    private static Loadout.Face face(final ServerPlayer player, final StaffData.Face f) {
        final Optional<CutGem> cut = f.gem().look(s -> Optional.ofNullable(s.get(CantripItems.CUT_GEM.get())));
        return new Loadout.Face(cut.map(CutGem::spell), f.glyph(), cut.map(c -> () -> RuleContext.of(player.level()).actor(player).item(f.gem().stack()).build()));
    }

    // ---- what the engine asks ----

    @Override
    public ChargeBook of(final UUID caster) {
        return bearing(caster).map(Bearing::book).orElseGet(ChargeBook::new);
    }

    @Override
    public Tempo tempo(final UUID caster) {
        final Holder h = holders.get(caster);
        return h == null ? new Tempo() : h.tempo;
    }

    /** The loadout a player bears, in whatever level they are: each level's battle asks only for those in it. One who wears
     *  curios and has no staff on them has one too, with empty faces. */
    public Optional<Loadout> loadout(final UUID bearer) {
        return bearing(bearer).map(Bearing::loadout).or(() -> Optional.ofNullable(holders.get(bearer)).map(h -> h.bare));
    }
}
