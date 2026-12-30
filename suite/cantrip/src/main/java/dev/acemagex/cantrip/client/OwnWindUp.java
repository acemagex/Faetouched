package dev.acemagex.cantrip.client;

import dev.acemagex.cantrip.cast.HandCount;
import dev.acemagex.cantrip.cast.Messages.FaceView;
import dev.acemagex.cantrip.world.Shows;
import dev.acemagex.cantrip.world.WindUp;
import java.util.Optional;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import org.jetbrains.annotations.Nullable;

/** What shows this player their own spell being wound up: there while its bar is, from the press on (0.14.0). An entity of this
 *  client's alone, as the bolts of {@link Ghosts} are; the server's is for everyone else. Client thread only. */
final class OwnWindUp {

    private static @Nullable WindUp shown;
    /** The press it is of. A press the server first keeps for later has its bar taken away and brought back, and this with it. */
    private static int press;

    private OwnWindUp() {
    }

    static void tick(final LocalPlayer p) {
        final Optional<HandCount.Bar> bar = CastClient.HAND.bar().filter(b -> !b.hold().stream());
        if (shown != null && (bar.isEmpty() || bar.get().press() != press || shown.level() != p.level())) away();
        if (bar.isEmpty() || shown != null || !(p.level() instanceof ClientLevel level)) return;
        press = bar.get().press();
        CastClient.HAND.face(bar.get().face()).filter(f -> f.spell().isPresent()).ifPresent((final FaceView f) -> {
            shown = WindUp.drawn(p, f.spell().get(), new Shows.Hues(f.colour(), CastClient.HAND.wood()), bar.get().hold().ticks());
            Ghosts.add(level, shown);
        });
    }

    private static void away() {
        shown.discard();
        shown = null;
    }

    static void clear() {
        if (shown != null) away();
    }
}
