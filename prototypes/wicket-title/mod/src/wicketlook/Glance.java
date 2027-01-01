package wicketlook;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;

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
