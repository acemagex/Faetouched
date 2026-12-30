package dev.acemagex.heddle.script;

import dev.acemagex.heddle.api.ActivityView;
import dev.acemagex.heddle.api.HeddleApi;
import java.util.List;
import net.minecraft.world.entity.player.Player;

/**
 * {@code Heddle.activities} in server scripts (0.7.0; suite/heddle/docs/scripts-services.md): read only. A kind of activity is
 * startup Java with a listener, so a script reads what runs and the player's clock, and begins nothing. Server thread.
 */
public final class ScriptActivities {

    /** The player's activities, running and paused, in the order begun. */
    public List<ActivityView> list(final Player player) {
        return HeddleApi.activities().list(player);
    }

    /** The player's own clock: game ticks counted only while they are in the world. */
    public long clock(final Player player) {
        return HeddleApi.activities().clock(player);
    }
}
