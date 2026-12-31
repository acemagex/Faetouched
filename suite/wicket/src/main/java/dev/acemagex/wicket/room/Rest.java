package dev.acemagex.wicket.room;

import com.mojang.logging.LogUtils;
import com.sun.jna.Function;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import com.sun.management.HotSpotDiagnosticMXBean;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.Util;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/**
 * The castle's server while its player is in one of their worlds. It stands still within a tick, so no mod in it does anything,
 * and gives its memory back. It wakes by itself when somebody knocks: the game doesn't have to tell it anything.
 */
final class Rest {

    private static final Logger LOG = LogUtils.getLogger();
    /** After a visit. The last of a player's going has been done by then. */
    private static final int AFTER_A_VISIT = 40;
    /** A game that is still loading is about to come in, so before the first visit it takes its time. */
    private static final int BEFORE_ANY = 6000;
    private static final long LOOKS_EVERY_NS = 25_000_000;

    private static boolean visited;
    private static int alone;

    private Rest() {
    }

    static void listen() {
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> visited = true);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> {
            final MinecraftServer s = e.getServer();
            alone = nobody(s) ? alone + 1 : 0;
            if (alone >= (visited ? AFTER_A_VISIT : BEFORE_ANY)) rest(s);
        });
    }

    private static boolean nobody(final MinecraftServer s) {
        return s.getPlayerCount() == 0 && s.getConnection() != null && s.getConnection().getConnections().isEmpty();
    }

    private static void rest(final MinecraftServer s) {
        alone = 0;
        final long begun = System.nanoTime();
        // Java gives a part of its heap back after a full collection, and how much is left over may be said while it runs
        heap("5", "10");
        System.gc();
        final boolean given = giveBack();
        LOG.info("Wicket: the castle rests, after {} ms; its memory is {}", (System.nanoTime() - begun) / 1_000_000, given ? "given back" : "kept");
        while (s.isRunning() && nobody(s)) LockSupport.parkNanos(LOOKS_EVERY_NS);
        heap("40", "70");
        onTime(s);
        LOG.info("Wicket: the castle wakes, after {} s", (System.nanoTime() - begun) / 1_000_000_000);
    }

    /** The least and the most of the heap that may lie empty, in percent; Java's own are 40 and 70. */
    private static void heap(final String least, final String most) {
        try {
            final HotSpotDiagnosticMXBean java = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
            // never the least above the most, not for a moment
            final List<String[]> both = List.of(new String[] {"MinHeapFreeRatio", least}, new String[] {"MaxHeapFreeRatio", most});
            for (final String[] o : Integer.parseInt(least) < 40 ? both : both.reversed()) java.setVMOption(o[0], o[1]);
        } catch (final RuntimeException e) {
            LOG.warn("Wicket: this Java keeps the castle's heap as it is", e);
        }
    }

    /** Windows may use what this program holds for others, and brings it back when it is touched. Elsewhere the system does so by itself when it is short. */
    private static boolean giveBack() {
        if (Util.getPlatform() != Util.OS.WINDOWS) return false;
        try {
            final NativeLibrary windows = NativeLibrary.getInstance("kernel32");
            final Pointer me = (Pointer) windows.getFunction("GetCurrentProcess").invoke(Pointer.class, new Object[0]);
            final Function f = windows.getFunction("SetProcessWorkingSetSize");
            // twice -1: as little as possible
            return f.invokeInt(new Object[] {me, new Pointer(-1), new Pointer(-1)}) != 0;
        } catch (final RuntimeException | LinkageError e) {
            LOG.warn("Wicket: the castle can't give its memory back", e);
            return false;
        }
    }

    /** Else the server would make up for the ticks it has slept through. */
    private static void onTime(final MinecraftServer s) {
        try {
            final Field f = MinecraftServer.class.getDeclaredField("nextTickTimeNanos");
            f.setAccessible(true);
            f.setLong(s, Util.getNanos());
        } catch (final ReflectiveOperationException e) {
            LOG.warn("Wicket: the castle makes up for the ticks it slept through", e);
        }
    }
}
