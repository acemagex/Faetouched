package dev.acemagex.heddle.claim;

import dev.acemagex.heddle.api.PickButton;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.Function;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;

/**
 * What a client's input claim needs from client code (api-sketch-0.11.md, section 2.1, "Which side answers"): the local
 * player's crosshair, and whether a scene's pick volume under it takes a button now. Set by Heddle's client half at
 * start-up, so common code never names a client class (suite/README.md, rule 4); on a dedicated server it stays empty,
 * and a client level is never asked there. Internal.
 */
public final class ClaimClientBridge {

    /** The local player's crosshair hit, for that player only (any other player: empty). */
    private static volatile Function<Player, Optional<HitResult>> crosshair = p -> Optional.empty();
    /** Whether a scene's volume under the local player's crosshair takes the button now. */
    private static volatile BiPredicate<Player, PickButton> hovering = (p, b) -> false;

    /** What empties a client's copy, set by Heddle's common half; run by the client half when the player logs out. */
    private static volatile Runnable clear = () -> { };

    private ClaimClientBridge() {
    }

    public static void clearWith(final Runnable r) {
        clear = r;
    }

    /** The client logged out (client thread). */
    public static void loggedOut() {
        clear.run();
    }

    public static void set(final Function<Player, Optional<HitResult>> crosshairOf, final BiPredicate<Player, PickButton> hoveringFor) {
        crosshair = crosshairOf;
        hovering = hoveringFor;
    }

    static Optional<HitResult> crosshair(final Player p) {
        return crosshair.apply(p);
    }

    static boolean hovering(final Player p, final PickButton b) {
        return hovering.test(p, b);
    }
}
