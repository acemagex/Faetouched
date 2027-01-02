package wicketlook;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * A thread like those of other mods: it reads the game's world and the game's player straight out of their fields, whenever it likes. It
 * counts how often that was another world than the one the player is in. EMI fills its book so.
 */
final class Glance {
    private static final VarHandle LEVEL, PLAYER;

    static {
        try {
            // read as they are at that moment: a loop over an ordinary read may keep its first answer
            LEVEL = MethodHandles.lookup().findVarHandle(Minecraft.class, "level", ClientLevel.class);
            PLAYER = MethodHandles.lookup().findVarHandle(Minecraft.class, "player", LocalPlayer.class);
        } catch (ReflectiveOperationException x) { throw new ExceptionInInitializerError(x); }
    }

    private final ClientLevel theirs;
    private final BooleanSupplier from;
    private final Thread thread;
    private volatile boolean over;
    private long looks, otherWorld, otherPlayer;

    /** @param from asked by that thread: it begins to look once this holds */
    Glance(ClientLevel theirs, BooleanSupplier from) {
        this.theirs = theirs;
        this.from = from;
        thread = new Thread(this::look, "a mod that reads the game's world");
        thread.setDaemon(true);
        thread.start();
    }

    private void look() {
        while (!over && !from.getAsBoolean()) Thread.onSpinWait();
        for (; !over; looks++) {
            if (LEVEL.getVolatile(Minecraft.getInstance()) != theirs) otherWorld++;
            if (!(PLAYER.getVolatile(Minecraft.getInstance()) instanceof LocalPlayer p) || p.level() != theirs) otherPlayer++;
        }
    }

    /** Whose land somebody finds under the player who asks the land in the field: a thread of its own, as a map mod has one, or the game itself. */
    static String landFor(boolean elsewhere) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel l = mc.level;
        ChunkPos at = mc.player.chunkPosition();
        String[] found = {"no answer"};
        Runnable look = () -> {
            // the three ways that other mods take
            LevelChunk a = l.getChunkSource().getChunk(at.x, at.z, ChunkStatus.FULL, false), b = l.getChunk(at.x, at.z);
            ChunkAccess c = l.getChunk(at.x, at.z, ChunkStatus.FULL, false);
            found[0] = whose(a, l) + ", " + whose(b, l) + ", " + whose(c, l);
        };
        if (!elsewhere) { look.run(); return found[0]; }
        Thread t = new Thread(look, "a mod that paints a map");
        t.start();
        try { t.join(5000); } catch (InterruptedException x) { throw new IllegalStateException(x); }
        return found[0];
    }
    /** They have walked back into the castle, and mods still know the world behind its door. */
    static void afterTheWayBack() {
        String other = landFor(true), game = landFor(false);
        Scene.fact("walked back: another mod's thread finds nothing of the castle's land while mods know the world", !other.contains("its own") && !other.contains("no answer"), other);
        Scene.fact("walked back: and the game itself finds it", game.equals("its own, its own, its own"), game);
    }

    private static String whose(ChunkAccess c, ClientLevel l) { return c == null || c instanceof EmptyLevelChunk ? "none" : c instanceof LevelChunk k && k.getLevel() == l ? "its own" : "another's"; }

    /** Ends it. */
    Glance end() {
        over = true;
        try { thread.join(5000); } catch (InterruptedException x) { throw new IllegalStateException(x); }
        return this;
    }

    boolean alwaysTheirs() { return looks > 1000 && otherWorld == 0 && otherPlayer == 0; }
    /** But for what the world's server still asks for while it ends. 0.9.0 showed 1 in 7,600 in the whole pack (2027-01-01). */
    boolean nearlyAlwaysTheirs() { return looks > 1000 && otherWorld * 40_000 < looks && otherPlayer * 40_000 < looks; }
    boolean sawAnother() { return otherWorld > 0 && otherPlayer > 0; }

    @Override
    public String toString() { return looks + " looks, " + otherWorld + " at another world, " + otherPlayer + " at another player"; }
}
