package dev.acemagex.heddle.api;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * A station that goes by a pattern: what is made there depends on which one was picked. Implemented by the station's block entity; a board
 * nearby finds it so, and neither mod knows the other. Server thread.
 *
 * <p><b>The station alone remembers the pick,</b> and a board shows what the station says. It keeps the {@link PatternPeg} with the pattern,
 * and lets the pick go when {@link PatternPeg#still} says that it is gone.
 *
 * <p>Since 0.38.0 (suite/heddle/docs/patterns.md).
 */
public interface PatternStation {

    /** How far a board may be from its station, in blocks along each axis. */
    int REACH = 3;

    /** Whether this is a pattern it can go by. Asked often: keep it cheap. */
    boolean takes(ItemStack pattern);

    /**
     * A player picked a pattern on a board. The station asks here whether they may (claims, somebody else at work), and tells them why not
     * or what they picked. Picking the one it goes by already changes nothing and is a yes.
     *
     * @param pattern what hangs there. It stays there: keep a copy
     * @return whether it goes by that one now
     */
    boolean pick(ServerPlayer player, PatternPeg from, ItemStack pattern);

    /**
     * Whether this player may end the pick of the pattern at this peg: by taking it down, or by picking it for another station. It tells them
     * why not. A yes where the station does not go by that one.
     */
    boolean mayTake(ServerPlayer player, PatternPeg from);

    /** Whether it goes by the pattern at this peg now, and that one still hangs there. Asked every tick by the board that was picked from. */
    boolean goesBy(PatternPeg from);

    /** What hung there is gone, or its board is. Nothing for a station that goes by another. */
    void gone(PatternPeg from);
}
