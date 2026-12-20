package dev.acemagex.lode.rod;

import dev.acemagex.lode.Lode;
import dev.acemagex.lode.api.LodeApi;
import dev.acemagex.lode.api.VeinRecord;
import dev.acemagex.lode.data.RodSpec;
import dev.acemagex.lode.data.VeinFile;
import dev.acemagex.lode.data.VeinSpec;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The rod's server side (B-173): every {@link #PERIOD} ticks, each player holding a dowsing rod has the rule of
 * {@link Dowsing} run on the records of the loaded chunks round them, and is sent a {@link DowsePayload} when the answer
 * changes. Reads only chunks already loaded and full; never loads or generates one.
 */
public final class DowsingServer {

    public static final int PERIOD = 10;
    /** How often a rod that can find nothing says so on the action bar, in ticks (B-180; the bar shows a line 3 seconds). */
    public static final int TELL_PERIOD = 40;
    /** The action-bar lines for a held rod that can find nothing: not attuned, or attuned to a file that does not exist. */
    public static final String HELD_UNATTUNED = "lode.rod.held_unattuned", HELD_MISSING = "lode.rod.held_missing";
    /** How long a vein's worked answer is kept, in game ticks (2 seconds: the rods let a mined-out vein go within that). */
    static final long WORKED_TTL = 40;

    /** Where the server's answers go: the network in play, a recorder in the server's test (B-180). */
    public interface Sink {
        void send(ServerPlayer player, DowsePayload payload);

        void tell(ServerPlayer player, Component line);
    }

    /** The network: the payload to that player's client, the line to its action bar. */
    public static final Sink NETWORK = new Sink() {
        @Override
        public void send(final ServerPlayer player, final DowsePayload payload) {
            PacketDistributor.sendToPlayer(player, payload);
        }

        @Override
        public void tell(final ServerPlayer player, final Component line) {
            player.displayClientMessage(line, true);
        }
    };

    private record Sent(ResourceKey<Level> level, BlockPos target, boolean over, int overCols, int close, BlockPos second,
                        int blend) {
    }

    private final Map<UUID, Sent> sent = new HashMap<>();
    private final Map<ResourceKey<Level>, WorkedCache> worked = new HashMap<>();
    private Sink sink = NETWORK;

    /** Sets where answers go and returns the one before (the server's test swaps a recorder in and back). */
    public Sink sink(final Sink next) {
        final Sink before = sink;
        sink = next;
        return before;
    }

    public void onPlayerTick(final PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % PERIOD != 0) {
            return;
        }
        update(player, player.tickCount % TELL_PERIOD == 0);
    }

    /**
     * One step for a player: the choice for the rod held (none for no rod, no attunement or a missing file), sent when it
     * differs from the last sent; with {@code tell}, a held rod that can find nothing says why on the action bar.
     */
    public void update(final ServerPlayer player, final boolean tell) {
        final ItemStack rod = heldRod(player);
        if (rod.isEmpty()) {
            if (sent.remove(player.getUUID()) != null) {
                sink.send(player, DowsePayload.of(Dowsing.Choice.NONE));
            }
            return;
        }
        final ServerLevel level = player.serverLevel();
        final Sent before = sent.get(player.getUUID());
        final BlockPos current = before != null && before.level() == level.dimension() ? before.target() : null;
        final ResourceLocation id = rod.get(Lode.ATTUNEMENT.get());
        final RodSpec spec = rodSpec(level, id);
        if (spec == null && tell) {
            sink.tell(player, id == null ? Component.translatable(HELD_UNATTUNED)
                    : Component.translatable(HELD_MISSING, id.toString()));
        }
        final Dowsing.Choice choice = spec == null ? Dowsing.Choice.NONE
                : decide(level, player.getEyePosition(), player.blockPosition(), spec,
                        current, worked.computeIfAbsent(level.dimension(), k -> new WorkedCache()));
        final int overCols = spec == null ? 0 : spec.file().over();
        final int close = spec == null ? 0 : closeOf(spec);
        final int blend = spec == null ? 0 : blendOf(spec);
        final Sent now = new Sent(level.dimension(), choice.target(), choice.over(), overCols, close, choice.second(), blend);
        if (!now.equals(before)) {
            sent.put(player.getUUID(), now);
            sink.send(player, DowsePayload.of(choice, overCols, close, blend));
        }
    }

    /** The rod file's {@code close}, as sent to the client (B-191). */
    static int closeOf(final RodSpec spec) {
        return spec.file().close();
    }

    /** The rod file's {@code blend}, as sent to the client (B-193). */
    static int blendOf(final RodSpec spec) {
        return spec.file().blend();
    }

    /**
     * What this server last sent the player: the target (null for none), over and the second vein; null when nothing is
     * held as sent.
     */
    public Dowsing.Choice lastSent(final ServerPlayer player) {
        final Sent s = sent.get(player.getUUID());
        return s == null ? null : new Dowsing.Choice(s.target(), s.over(), s.second());
    }

    /** Forgets one player (the server's test, between its cases). */
    public void forget(final ServerPlayer player) {
        sent.remove(player.getUUID());
    }

    /**
     * {@code /lode rod} with no file (B-180): what the rod in the player's hands knows, as plain lines: its attunement,
     * the rod file's numbers, how many veins of its files are in the loaded chunks in range (and how many of those are
     * worked out), the vein it is drawn to with the distance across, the compass bearing, the turn from where the player
     * faces and the depth, whether the player is over it (where the rods are fully crossed) and how far they have closed
     * (B-191), and what was last sent to the player's client.
     */
    public List<String> report(final ServerPlayer player) {
        final List<String> out = new ArrayList<>();
        final ItemStack rod = heldRod(player);
        if (rod.isEmpty()) {
            out.add("[lode] no dowsing rod in either hand");
            return out;
        }
        final ServerLevel level = player.serverLevel();
        final ResourceLocation id = rod.get(Lode.ATTUNEMENT.get());
        if (id == null) {
            out.add("[lode] rod: not attuned, so it finds nothing (an attuned rod: /lode rod <file>, or the pack's recipe)");
            return out;
        }
        final RodSpec spec = rodSpec(level, id);
        if (spec == null) {
            out.add("[lode] rod: attuned to " + id + ", but no lode:rod file " + id + " is loaded, so it finds nothing");
            return out;
        }
        final Dowsing.Settings s = settings(spec);
        out.add("[lode] rod: attuned to " + id + "; range " + s.range() + " across, fully crossed within " + s.over()
                + " column(s) of a vein's centre, closing from " + closeOf(spec) + " block(s) beyond that, easing between the"
                + " vein it is drawn to and the nearest other within " + blendOf(spec) + " block(s) of a tie, worked radius " + s.worked() + "; veins "
                + new java.util.TreeSet<>(s.veins()));
        final Vec3 eye = player.getEyePosition();
        final WorkedCache cache = new WorkedCache();
        final LevelWorld world = new LevelWorld(level, cache);
        int listed = 0, inRange = 0, workedOut = 0;
        for (final VeinRecord v : world.veinsNear(player.blockPosition(), s.range())) {
            if (!s.veins().contains(v.ore())) {
                continue;
            }
            listed++;
            final double dx = v.centre().getX() + 0.5 - eye.x, dz = v.centre().getZ() + 0.5 - eye.z;
            if (dx * dx + dz * dz <= (double) s.range() * s.range()) {
                inRange++;
                if (s.worked() > 0 && world.worked(v, s.worked())) {
                    workedOut++;
                }
            }
        }
        out.add("[lode] veins of these files in the loaded chunks round you: " + listed + ", in range " + inRange
                + ", worked out " + workedOut);
        final Dowsing.Choice last = lastSent(player);
        final Dowsing.Choice choice = Dowsing.choose(world, eye.x, eye.y, eye.z, player.blockPosition(), s,
                last == null ? null : last.target());
        if (choice.target() == null) {
            out.add("[lode] drawn to: none in range");
        } else {
            final BlockPos c = choice.target();
            final double dx = c.getX() + 0.5 - eye.x, dz = c.getZ() + 0.5 - eye.z;
            final float bearing = (float) Math.toDegrees(Math.atan2(-dx, dz));
            final float turn = net.minecraft.util.Mth.wrapDegrees(bearing - player.getYRot());
            // B-191: "over it" is the server's answer (feet within `over` columns, above the centre), where the rods are
            // fully crossed; "closing" is how far they have closed, from the same rule the drawing uses (RodAim.closing)
            final DowseState.Snapshot snap = new DowseState.Snapshot(c, choice.over(), s.over(), closeOf(spec),
                    choice.second(), blendOf(spec));
            final float closing = RodAim.closing(snap, player.getX(), player.getY(), player.getZ());
            out.add(String.format(java.util.Locale.ROOT,
                    "[lode] drawn to: the vein centred at %s, %.1f blocks across, to the %s, %.0f degrees %s of where you face, %d below your feet; over it (fully crossed): %s; closing: %.0f%%",
                    c.toShortString(), Math.sqrt(dx * dx + dz * dz), compass(bearing), Math.abs(turn),
                    turn >= 0 ? "right" : "left", player.blockPosition().getY() - c.getY(), choice.over() ? "yes" : "no",
                    closing * 100.0F));
            // B-193: what the rods ease between, by the drawing's own rule (RodAim.weight), and where they point
            final float w = RodAim.weight(snap, player.getX(), player.getZ());
            final float aim = RodAim.relativeTurn(snap, player.getX(), player.getZ(), player.getYRot());
            if (choice.second() == null) {
                out.add("[lode] easing between: no second vein in range, so the rods point at the one alone");
            } else {
                final BlockPos o = choice.second();
                final double ox = o.getX() + 0.5 - player.getX(), oz = o.getZ() + 0.5 - player.getZ();
                out.add(String.format(java.util.Locale.ROOT,
                        "[lode] easing between: this vein (%.0f%%) and the one centred at %s, %.1f blocks across (%.0f%%); the rods point %.0f degrees %s of where you face",
                        w * 100.0F, o.toShortString(), Math.sqrt(ox * ox + oz * oz), (1.0F - w) * 100.0F, Math.abs(aim),
                        aim >= 0 ? "right" : "left"));
            }
        }
        out.add("[lode] last sent to your client: " + (last == null ? "nothing yet"
                : last.target() == null ? "none" : last.target().toShortString() + (last.over() ? ", over" : ", not over")));
        return out;
    }

    /** The compass point of a Minecraft bearing (0 is south, +z; 90 is west). */
    public static String compass(final float bearing) {
        final String[] points = {"south", "south-west", "west", "north-west", "north", "north-east", "east", "south-east"};
        return points[Math.floorMod(Math.round(bearing / 45.0F), 8)];
    }

    public void onLoggedOut(final PlayerEvent.PlayerLoggedOutEvent event) {
        sent.remove(event.getEntity().getUUID());
    }

    /** Forgets every player and cached answer (a new server). */
    public void reset() {
        sent.clear();
        worked.clear();
    }

    /** The rod in the main hand, else in the off hand, else empty. */
    static ItemStack heldRod(final ServerPlayer player) {
        final ItemStack main = player.getMainHandItem();
        if (main.is(Lode.DOWSING_ROD.get())) {
            return main;
        }
        final ItemStack off = player.getOffhandItem();
        return off.is(Lode.DOWSING_ROD.get()) ? off : ItemStack.EMPTY;
    }

    /** The {@code lode:rod} entry a rod names, or null for none or one that does not exist. */
    public static RodSpec rodSpec(final ServerLevel level, final ResourceLocation id) {
        if (id == null) {
            return null;
        }
        return level.registryAccess().registry(RodSpec.REGISTRY).flatMap(r -> r.getOptional(id)).orElse(null);
    }

    /** The settings a rod file gives the rule: its vein files' IDs and its numbers. */
    public static Dowsing.Settings settings(final RodSpec spec) {
        final Set<ResourceLocation> ids = new HashSet<>();
        final HolderSet<VeinSpec> veins = spec.file().veins();
        for (final Holder<VeinSpec> h : veins) {
            h.unwrapKey().ifPresent(k -> ids.add(k.location()));
        }
        return new Dowsing.Settings(Set.copyOf(ids), spec.file().range(), spec.file().over(), spec.file().worked());
    }

    /** The choice for eyes at {@code eye} and feet in {@code feet}, read from the level's loaded chunks. */
    public static Dowsing.Choice decide(final ServerLevel level, final Vec3 eye, final BlockPos feet, final RodSpec spec,
                                        final BlockPos current, final WorkedCache cache) {
        return Dowsing.choose(new LevelWorld(level, cache), eye.x, eye.y, eye.z, feet, settings(spec), current);
    }

    /**
     * Each vein's worked answer, by its centre block and the radius looked in (rod files may set different radii for the
     * same vein), with the game time it was found.
     */
    public static final class WorkedCache {
        private record Key(long centre, int radius) {
        }

        private final Map<Key, long[]> answers = new HashMap<>();
    }

    /** The rule's world on a server level: loaded chunks only. */
    private record LevelWorld(ServerLevel level, WorkedCache cache) implements Dowsing.World {

        @Override
        public List<VeinRecord> veinsNear(final BlockPos feet, final int range) {
            final List<VeinRecord> out = new ArrayList<>();
            final int r = (range + 15) >> 4;
            final int fx = feet.getX() >> 4, fz = feet.getZ() >> 4;
            for (int cx = fx - r; cx <= fx + r; cx++) {
                for (int cz = fz - r; cz <= fz + r; cz++) {
                    final LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                    if (chunk != null) {
                        out.addAll(LodeApi.veinsIn(chunk));
                    }
                }
            }
            return out;
        }

        @Override
        public boolean worked(final VeinRecord vein, final int radius) {
            final long now = level.getGameTime();
            final WorkedCache.Key key = new WorkedCache.Key(vein.centre().asLong(), radius);
            final long[] seen = cache.answers.get(key);
            if (seen != null && now - seen[0] < WORKED_TTL && now >= seen[0]) {
                return seen[1] != 0;
            }
            final boolean answer = scanWorked(vein, radius);
            if (cache.answers.size() > 4096) {
                cache.answers.values().removeIf(a -> now - a[0] >= WORKED_TTL || now < a[0]);
            }
            cache.answers.put(key, new long[]{now, answer ? 1 : 0});
            return answer;
        }

        /** True when none of the vein file's own blocks is in the loaded part of the box round the centre. */
        private boolean scanWorked(final VeinRecord vein, final int radius) {
            final VeinSpec spec = level.registryAccess().registry(VeinSpec.REGISTRY).flatMap(r -> r.getOptional(vein.ore())).orElse(null);
            if (spec == null) {
                return false;
            }
            final Set<Block> blocks = new HashSet<>();
            for (final VeinFile.HostLine<HolderSet<Block>, Block> line : spec.file().hosts()) {
                blocks.add(line.vein());
            }
            final BlockPos c = vein.centre();
            final BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int x = c.getX() - radius; x <= c.getX() + radius; x++) {
                for (int z = c.getZ() - radius; z <= c.getZ() + radius; z++) {
                    final LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
                    if (chunk == null) {
                        continue;
                    }
                    for (int y = c.getY() - radius; y <= c.getY() + radius; y++) {
                        if (blocks.contains(chunk.getBlockState(p.set(x, y, z)).getBlock())) {
                            return false;
                        }
                    }
                }
            }
            return true;
        }
    }
}
