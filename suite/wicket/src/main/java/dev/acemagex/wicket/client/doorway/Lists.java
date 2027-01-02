package dev.acemagex.wicket.client.doorway;

import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.doorway.InTurn;
import java.io.IOException;
import java.net.UnknownHostException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.SharedConstants;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelStorageException;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;
import org.slf4j.Logger;

/** The player's worlds and servers, read as the game's own lists read them. */
final class Lists {

    private static final Logger LOG = LogUtils.getLogger();
    /** A picture larger than this is none of the game's. */
    private static final long LARGEST = 1 << 20;
    /** A server is asked again who is there after this many milliseconds, and only while somebody looks. */
    private static final long STALE = 30_000;
    /** A list of servers that couldn't be read is read again after this many milliseconds. */
    private static final long AGAIN = 250;

    private record Read(LevelSummary of, byte[] png) {
    }

    private List<Hung> worlds = List.of(), servers = List.of();
    private CompletableFuture<List<Read>> reading;
    /** One reading at a time is enough. Kept over forget(). */
    private final InTurn readings = new InTurn();
    private ServerStatusPinger pinger = new ServerStatusPinger();
    private long asked;
    /** The servers as they were read last, kept over forget(). */
    private List<ServerData> known = List.of();
    /** When their file is read again, or 0 if it could be read. */
    private long again;

    List<Hung> worlds() {
        return worlds;
    }

    List<Hung> servers() {
        return servers;
    }

    /** Read beside the game. A save that this game holds open counts as taken there: the other half of the door answers for it. */
    void readWorlds() {
        final LevelStorageSource source = Minecraft.getInstance().getLevelSource();
        reading = readings.then(() -> CompletableFuture.supplyAsync(() -> {
            try {
                return source.findLevelCandidates();
            } catch (final LevelStorageException e) {
                throw new IllegalStateException(e);
            }
        }, Util.ioPool()).thenCompose(source::loadLevelSummaries).thenApply(l -> l.stream().map(s -> new Read(s, picture(s))).toList()));
    }

    void readServers() {
        final ServerList l = whole();
        if (l == null) {
            if (again == 0) LOG.warn("Wicket: the list of servers can't be read just now, so the wheel keeps the {} it knows", known.size());
            again = Util.getMillis() + AGAIN;
            if (!servers.isEmpty()) return;
        } else {
            again = 0;
            final List<ServerData> read = new ArrayList<>();
            for (int i = 0; i < l.size(); i++) read.add(l.get(i));
            known = read;
        }
        final List<Hung> now = new ArrayList<>();
        for (final ServerData d : known) {
            final Hung.Server s = new Hung.Server(d);
            // what it said stays until it says something else
            for (final Hung h : servers) if (h instanceof Hung.Server old && old.is(s.choice())) s.said = old.said;
            now.add(s);
        }
        servers.forEach(h -> h.picture.close());
        servers = now;
        asked = 0;
    }

    /**
     * The game's own list, or null while its file can't be read. The game says nothing of that and goes on with an empty list, and
     * whoever saves such a one loses every server on it. Each time the game writes the file it is away for a moment, and the old one
     * lies beside it then.
     */
    private static ServerList whole() {
        final Minecraft mc = Minecraft.getInstance();
        final Path game = mc.gameDirectory.toPath();
        try {
            final CompoundTag file = NbtIo.read(game.resolve("servers.dat"));
            if (file == null && Files.exists(game.resolve("servers.dat_old"))) return null;
            final ServerList l = new ServerList(mc);
            l.load();
            // it may have gone between the two readings
            if (file != null) for (final Tag t : file.getList("servers", Tag.TAG_COMPOUND)) if (l.get(((CompoundTag) t).getString("ip")) == null) return null;
            return l;
        } catch (final IOException | RuntimeException e) {
            return null;
        }
    }

    /** The same for a change that the player has just made: it can wait for a moment. */
    private static ServerList wholeSoon() {
        for (int i = 0; i < 10; i++) {
            final ServerList l = whole();
            if (l != null) return l;
            LockSupport.parkNanos(20_000_000);
        }
        LOG.error("Wicket: the list of servers can't be read, so nothing is changed in it. The game's own copy is servers.dat_old");
        return null;
    }

    private static byte[] picture(final LevelSummary s) {
        final Path p = s.getIcon();
        try {
            return p != null && Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS) && Files.size(p) <= LARGEST ? Files.readAllBytes(p) : null;
        } catch (final IOException e) {
            LOG.warn("Wicket: the picture of the world {} can't be read: {}", s.getLevelId(), e.toString());
            return null;
        }
    }

    void tick() {
        pinger.tick();
        for (final Hung h : servers) ((Hung.Server) h).look();
        if (again != 0 && Util.getMillis() >= again) readServers();
        if (reading == null || !reading.isDone()) return;
        final CompletableFuture<List<Read>> r = reading;
        reading = null;
        try {
            final List<Hung> now = new ArrayList<>();
            for (final Read x : r.join()) now.add(new Hung.World(x.of(), x.png()));
            worlds.forEach(h -> h.picture.close());
            now.sort(Comparator.comparing(h -> ((Hung.World) h).of));
            worlds = now;
        } catch (final RuntimeException e) {
            LOG.error("Wicket: the list of worlds can't be read", e);
        }
    }

    /** Called while the wheel of servers is open. Nothing is sent to any of them before. */
    void ask() {
        final long now = Util.getMillis();
        if (asked != 0 && now - asked < STALE) return;
        asked = now;
        final ServerStatusPinger p = pinger;
        for (final Hung h : servers) {
            final Hung.Server s = (Hung.Server) h;
            final ServerData d = new ServerData(s.of.name, s.of.ip, s.of.type());
            d.setState(ServerData.State.PINGING);
            d.motd = Component.translatable("multiplayer.status.pinging");
            s.asking = d;
            Util.ioPool().execute(() -> ask(p, s, d));
        }
    }

    private static void ask(final ServerStatusPinger p, final Hung.Server s, final ServerData d) {
        try {
            p.pingServer(d, () -> {
            }, () -> {
                d.setState(d.protocol == SharedConstants.getCurrentVersion().getProtocolVersion() ? ServerData.State.SUCCESSFUL : ServerData.State.INCOMPATIBLE);
                s.said = d;
            });
        } catch (final UnknownHostException e) {
            unreachable(s, d, "multiplayer.status.cannot_resolve");
        } catch (final Exception e) {
            unreachable(s, d, "multiplayer.status.cannot_connect");
        }
    }

    private static void unreachable(final Hung.Server s, final ServerData d, final String why) {
        d.setState(ServerData.State.UNREACHABLE);
        d.motd = Component.translatable(why).withColor(0xFF5555);
        s.said = d;
    }

    /** Writes down a new server as the game's own list does. False, and nothing is changed, if the others can't be read. */
    static boolean add(final ServerData d) {
        final ServerList l = wholeSoon();
        if (l == null) return false;
        final ServerData hidden = l.unhide(d.ip);
        if (hidden != null) hidden.copyNameIconFrom(d);
        else l.add(d, false);
        l.save();
        return true;
    }

    /** Takes a server out of the game's own list. False, and nothing is changed, if the others can't be read. */
    static boolean remove(final Hung.Server s) {
        final ServerList l = wholeSoon();
        if (l == null) return false;
        for (int i = 0; i < l.size(); i++) {
            if (!s.is(new Beyond.Server(l.get(i)))) continue;
            l.remove(l.get(i));
            l.save();
            break;
        }
        return true;
    }

    void forget() {
        worlds.forEach(h -> h.picture.close());
        servers.forEach(h -> h.picture.close());
        worlds = List.of();
        servers = List.of();
        reading = null;
        again = 0;
        asked = 0;
        pinger.removeAll();
        pinger = new ServerStatusPinger();
    }
}
