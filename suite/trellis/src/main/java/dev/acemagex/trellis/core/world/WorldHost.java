package dev.acemagex.trellis.core.world;

import dev.acemagex.trellis.core.rules.GardenAct;
import dev.acemagex.trellis.core.rules.GardenData;
import dev.acemagex.trellis.core.rules.GardenHost;
import dev.acemagex.trellis.core.rules.GardenSession;
import dev.acemagex.trellis.core.rules.GardenState;
import dev.acemagex.trellis.core.rules.GardenView;
import dev.acemagex.trellis.core.rules.Kinds;
import dev.acemagex.trellis.core.rules.PestState;
import dev.acemagex.trellis.core.rules.Tile;
import dev.acemagex.trellis.core.rules.TileState;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/**
 * The test host (the contract's "What segment 9a builds", item 5), test switch only: runs a garden session on a staked
 * board with no Stint, placing the blocks itself. One per board, in memory; a holder within {@link #HOLD_RANGE} blocks and
 * the board's chunks loaded hold it (the simulation ticks only then, C5), and the tier's timer runs on the world's clock
 * regardless (C13). A garden in play is Stint's ({@code trellis.wiring}) behind the same {@link GardenHost} and
 * {@link Board}; this one stays for the rows that watch pests and tiles with nobody holding a session.
 */
public final class WorldHost implements GardenHost, Board {

    public static final double HOLD_RANGE = 16;
    private static final Map<Long, WorldHost> ALL = new LinkedHashMap<>();

    final ServerLevel level;
    final BoardWorld world;
    /** The board's corner at ground level: tile (0, 0)'s soil. */
    final BlockPos origin;
    final int width;
    final int depth;
    final Set<UUID> holders = new LinkedHashSet<>();
    final int party;
    GardenSession session;
    long deadline;
    GardenView lastView;
    Set<String> unlocked;
    String failed;
    /** Under the test switch, a position a fleeing pest runs from as from a player (a headless server has none). */
    Vec3 testLure;
    /** Begun from the server console under the test switch: {@link #CONSOLE} holds it, always present. */
    boolean console;
    /** The test host's holder for commands from the console (no player). */
    public static final UUID CONSOLE = new UUID(0x46757272L, 0x6F77L);
    /** Unlocks, in memory only in 0.1.0 (9b keeps them in Heddle's player data). */
    public static final Map<UUID, Set<String>> UNLOCKS = new LinkedHashMap<>();

    WorldHost(final ServerLevel level, final BlockPos origin, final int width, final int depth, final int party) {
        this.level = level;
        this.origin = origin.immutable();
        this.width = width;
        this.depth = depth;
        this.world = new BoardWorld(level, origin, width, depth);
        this.party = party;
    }

    // ---- the boards ---------------------------------------------------------------------------------------------

    public static Collection<WorldHost> all() {
        return List.copyOf(ALL.values());
    }

    /** The board a position lies in (any of its three layers), if any. */
    public static Optional<WorldHost> at(final ServerLevel level, final BlockPos pos) {
        for (final WorldHost h : ALL.values()) if (h.level == level && h.contains(pos)) return Optional.of(h);
        return Optional.empty();
    }

    public long key() {
        return origin.asLong();
    }

    public boolean contains(final BlockPos p) {
        return world.contains(p);
    }

    public Tile tile(final BlockPos p) {
        return world.tile(p);
    }

    public BlockPos ground(final Tile t) {
        return world.ground(t);
    }

    public GardenSession session() {
        return session;
    }

    /** Begins a session on a staked rectangle; the reason key when refused. */
    public static String begin(final ServerLevel level, final BlockPos origin, final int width, final int depth,
                               final ServerPlayer player, final List<String> four, final GardenData data) {
        for (final WorldHost h : ALL.values()) {
            if (h.level == level && overlaps(h, origin, width, depth)) return "trellis.refuse.begin.overlap";
        }
        final WorldHost host = new WorldHost(level, origin, width, depth, data.settings().party());
        if (player != null) host.holders.add(player.getUUID());
        else host.console = true;
        final long seed = level.getSeed() ^ origin.asLong() * 0x9E3779B97F4A7C15L;
        // a refused begin changes nothing in the world
        final dev.acemagex.trellis.core.rules.BeginCheck.Result check = dev.acemagex.trellis.core.rules.BeginCheck.check(four, width, depth, data);
        if (!check.ok()) return check.refused();
        // the air above the board, layer 2, is the board's too: cleared through the host so nothing there drops later
        host.world.clearAbove(host::set);
        final GardenSession.Begun b = GardenSession.begin(four, width, depth, seed, data, host);
        if (!b.ok()) return b.refused();
        host.session = b.session();
        host.deadline = level.getGameTime() + Math.round(b.session().tierTimer() * 20);
        ALL.put(host.key(), host);
        return null;
    }

    private static boolean overlaps(final WorldHost h, final BlockPos o, final int w, final int d) {
        return o.getX() < h.origin.getX() + h.width && h.origin.getX() < o.getX() + w && o.getZ() < h.origin.getZ() + h.depth
                && h.origin.getZ() < o.getZ() + d && Math.abs(o.getY() - h.origin.getY()) <= 2;
    }

    // ---- each server tick ---------------------------------------------------------------------------------------

    /** A server stopping: the test host keeps nothing across it (9b's sessions are Stint's, kept in its record). */
    public static void forgetAll() {
        ALL.clear();
    }

    public static void tickAll() {
        for (final WorldHost h : all()) h.serverTick();
    }

    void serverTick() {
        if (session == null) return;
        if (!session.over() && level.getGameTime() >= deadline && loaded()) session.timerRanOut();
        if (session.over()) {
            finish();
            return;
        }
        if (!held()) return;
        session.tick();
        world.hide(session);
        if (level.getGameTime() % 20 == 0) world.respawnMissing(this, session);
    }

    /** At least one holder online within range, and the board's chunks loaded. */
    @Override
    public boolean held() {
        return loaded() && !holders().isEmpty();
    }

    boolean loaded() {
        return level.isLoaded(origin) && level.isLoaded(origin.offset(width - 1, 0, depth - 1));
    }

    /** The plot afterwards (C19, G7): every Trellis block in the box turned ordinary; weeds and pests already gone. */
    void finish() {
        ALL.remove(key());
        world.ordinary(this::set);
        final Component msg = failed != null ? Component.translatable(failed)
                : Component.translatable("trellis.end.won", Names.allSpecies(unlocked == null ? Set.of() : unlocked));
        for (final ServerPlayer p : players()) p.sendSystemMessage(msg);
    }

    /** Ends the session from outside the rules (a disturbance, a test): won or failed. */
    public void endNow(final Kinds.EndKind kind) {
        if (kind == Kinds.EndKind.FAILED && failed == null) failed = "trellis.end.ended";
        session.end(kind);
        finish();
    }

    /** A new holder, while the party has room. */
    private boolean joins(final ServerPlayer p) {
        if (holders.contains(p.getUUID())) return true;
        // the party is the holders present now: those who left free their place (the contract's "A shared plot")
        final Set<UUID> present = holders();
        present.remove(CONSOLE);
        if (present.size() >= party) return false;
        holders.removeIf(id -> !present.contains(id));
        holders.add(p.getUUID());
        return true;
    }

    // ---- the checkpoint, for the test of a restart ---------------------------------------------------------------

    /** Saves the session through its checkpoint and resumes a fresh host from it, as a restart would. */
    public WorldHost restart(final GardenData data) {
        final GardenState st = session.checkpoint();
        for (final PestState p : session.pests()) {
            final Entity e = level.getEntity(p.id());
            if (e != null) e.discard();
        }
        final WorldHost fresh = new WorldHost(level, origin, width, depth, party);
        fresh.holders.addAll(holders);
        fresh.console = console;
        fresh.deadline = deadline;
        fresh.session = GardenSession.resume(st, data, fresh);
        ALL.put(key(), fresh);
        if (fresh.loaded()) fresh.world.respawn(fresh, fresh.session);   // as the chunk's loading would, at once for the test
        return fresh;
    }

    // ---- GardenHost ---------------------------------------------------------------------------------------------

    List<ServerPlayer> players() {
        final List<ServerPlayer> out = new ArrayList<>();
        for (final UUID id : holders) {
            final ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (p != null && p.level() == level) out.add(p);
        }
        return out;
    }

    @Override
    public Set<UUID> holders() {
        final Set<UUID> out = new LinkedHashSet<>();
        for (final ServerPlayer p : players()) {
            // within HOLD_RANGE blocks of the board's rectangle (the sketch's section 11), across the ground
            final double dx = Math.max(0, Math.max(origin.getX() - p.getX(), p.getX() - (origin.getX() + width)));
            final double dz = Math.max(0, Math.max(origin.getZ() - p.getZ(), p.getZ() - (origin.getZ() + depth)));
            if (dx * dx + dz * dz <= HOLD_RANGE * HOLD_RANGE && !p.isSpectator()) out.add(p.getUUID());
        }
        if (console) out.add(CONSOLE);
        return out;
    }

    @Override
    public void place(final Tile at, final TileState state, final boolean shown) {
        world.place(this::set, at, state, shown);
    }

    private void set(final BlockPos pos, final net.minecraft.world.level.block.state.BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }

    @Override
    public void spawnPest(final PestState pest) {
        world.spawn(this, pest);
    }

    @Override
    public void removePest(final UUID pest, final boolean shown) {
        world.remove(pest, shown);
    }

    @Override
    public void send(final GardenView view) {
        lastView = view;
    }

    @Override
    public void win(final Set<String> unlocked) {
        this.unlocked = Set.copyOf(unlocked);
        for (final ServerPlayer p : players()) UNLOCKS.computeIfAbsent(p.getUUID(), k -> new java.util.TreeSet<>()).addAll(unlocked);
        if (console) UNLOCKS.computeIfAbsent(CONSOLE, k -> new java.util.TreeSet<>()).addAll(unlocked);
    }

    @Override
    public void fail(final String reasonKey) {
        failed = reasonKey;
    }

    // ---- Board ----------------------------------------------------------------------------------------------------

    @Override
    public BoardWorld world() {
        return world;
    }

    @Override
    public Optional<GardenSession> play() {
        return Optional.ofNullable(session).filter(s -> !s.over());
    }

    @Override
    public boolean gone() {
        return play().isEmpty();
    }

    @Override
    public boolean holds(final Player player) {
        return holders().contains(player.getUUID());
    }

    @Override
    public Optional<Component> join(final ServerPlayer player) {
        return joins(player) ? Optional.empty() : Optional.of(Component.translatable("trellis.refuse.party"));
    }

    @Override
    public void act(final ServerPlayer player, final GardenAct act) {
        final GardenAct.Outcome o = session.act(player.getUUID(), act);
        if (!o.applied()) player.displayClientMessage(Component.translatable(o.reason()), true);
    }

    @Override
    public void report(final UUID pest, final PestState.Report report) {
        session.pestReport(pest, report);
    }

    @Override
    public Vec3 lure() {
        return testLure;
    }
}
