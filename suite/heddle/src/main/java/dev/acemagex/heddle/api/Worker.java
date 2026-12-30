package dev.acemagex.heddle.api;

import com.mojang.authlib.GameProfile;
import java.util.Objects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * The one stand-in player that may do what a player does through the arbiter (0.32.0): the hands of a being that works as it was
 * taught, such as a golem. Any other {@code FakePlayer}, a machine's, is still refused everywhere. To every other mod it is a
 * {@code FakePlayer} like any: it is in no player list, has no client, and the game never ticks it, so none of its activities ends by
 * idling or by distance.
 *
 * <p>Each is made with a UUID of its own, kept by its being and never a real player's: the arbiter keeps what somebody is doing by
 * UUID. Whoever makes one calls {@link #dismiss} when its being goes, or the arbiter keeps it until the server stops. A mod uses it
 * for beings of its own only, and never to let a machine play a player's part.
 */
public class Worker extends FakePlayer {

    public Worker(final ServerLevel level, final GameProfile profile) {
        super(level, Objects.requireNonNull(profile, "profile"));
        gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
    }

    /** Ends all it is doing and lets it go, as a player's logout does. */
    public final void dismiss() {
        HeddleApi.activities().dismiss(this);
    }
}
