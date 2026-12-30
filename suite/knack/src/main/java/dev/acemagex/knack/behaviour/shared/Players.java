package dev.acemagex.knack.behaviour.shared;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * "A player Knack acts for", asked by Knack's own behaviours through what any mod has, not through Knack's internal
 * classes (the sketch: the built-ins name only the {@code api} packages, so each proves what a third mod would have): a
 * real player (a machine's stand-in only under Knack's test switch {@code -Dknack.test=true}, the same property Knack
 * reads) in survival exactly. The same test as Knack's own gate; Knack's {@code api} has no call for it yet (a want for
 * its next {@code api} change, knowledge/archive/suite-api-sketches/knack/behaviours-plan-0.2.md).
 */
public final class Players {

    private static final boolean TEST = Boolean.getBoolean("knack.test");

    private Players() {
    }

    /** A machine's stand-in, which Knack passes over (never under the test switch). */
    public static boolean standIn(final ServerPlayer player) {
        return !TEST && player instanceof FakePlayer;
    }

    public static boolean actsFor(final ServerPlayer player) {
        return actsFor(TEST, player instanceof FakePlayer, player.gameMode.getGameModeForPlayer());
    }

    /** The rule alone: a stand-in only under the test switch, and survival exactly. */
    public static boolean actsFor(final boolean testSwitch, final boolean standIn, final GameType mode) {
        return (testSwitch || !standIn) && mode == GameType.SURVIVAL;
    }
}
