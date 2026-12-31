package dev.acemagex.wicket.client.doorway;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.net.UnknownHostException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.SharedConstants;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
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

    private record Read(LevelSummary of, byte[] png) {
    }

    private List<Hung> worlds = List.of(), servers = List.of();
    private CompletableFuture<List<Read>> reading;
    private boolean came;
    private ServerStatusPinger pinger = new ServerStatusPinger();
    private long asked;

    /** False until the worlds have been read once. */
    boolean came() {
        return came;
    }

    List<Hung> worlds() {
        return worlds;
    }

    List<Hung> servers() {
        return servers;
    }

    /**
     * Read beside the game. Never while this game holds a save open: to see whether a world is taken the game opens its lock file
     * and closes it again, and on Linux that gives up the lock that is held.
     */
    void readWorlds() {
        final LevelStorageSource source = Minecraft.getInstance().getLevelSource();
        reading = CompletableFuture.supplyAsync(() -> {
            try {
                return source.findLevelCandidates();
            } catch (final LevelStorageException e) {
                throw new IllegalStateException(e);
            }
        }, Util.ioPool()).thenCompose(source::loadLevelSummaries).thenApply(l -> l.stream().map(s -> new Read(s, picture(s))).toList());
    }

    void readServers() {
        final ServerList l = new ServerList(Minecraft.getInstance());
        l.load();
        final List<Hung> now = new ArrayList<>();
        for (int i = 0; i < l.size(); i++) {
            final Hung.Server s = new Hung.Server(l.get(i));
            // what it said stays until it says something else
            for (final Hung h : servers) if (h instanceof Hung.Server old && old.is(s.choice())) s.said = old.said;
            now.add(s);
        }
        servers.forEach(h -> h.picture.close());
        servers = now;
        asked = 0;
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
        if (reading == null || !reading.isDone()) return;
        final CompletableFuture<List<Read>> r = reading;
        reading = null;
        came = true;
        try {
            final List<Hung> now = new ArrayList<>();
            for (final Read x : r.join()) now.add(new Hung.World(x.of(), x.png()));
            for (final Hung h : worlds) {
                // a save that this game is still closing is missing in the answer
                if (now.stream().noneMatch(n -> n.is(h.choice())) && ((Hung.World) h).isThere()) now.add(h);
                else h.picture.close();
            }
            now.sort(Comparator.comparing(h -> ((Hung.World) h).of));
            worlds = now;
        } catch (final RuntimeException e) {
            LOG.error("Wicket: the list of worlds can't be read", e);
        }
    }

    /** Called while the player looks at the servers. Nothing is sent to any of them before. */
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

    /** Writes down a new server as the game's own list does. */
    static void add(final ServerData d) {
        final ServerList l = new ServerList(Minecraft.getInstance());
        l.load();
        final ServerData hidden = l.unhide(d.ip);
        if (hidden != null) hidden.copyNameIconFrom(d);
        else l.add(d, false);
        l.save();
    }

    void forget() {
        worlds.forEach(h -> h.picture.close());
        servers.forEach(h -> h.picture.close());
        worlds = List.of();
        servers = List.of();
        reading = null;
        came = false;
        asked = 0;
        pinger.removeAll();
        pinger = new ServerStatusPinger();
    }
}
