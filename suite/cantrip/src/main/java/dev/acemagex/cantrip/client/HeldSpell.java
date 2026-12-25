package dev.acemagex.cantrip.client;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.cast.HandCount;
import dev.acemagex.cantrip.cast.Messages;
import dev.acemagex.cantrip.cast.Messages.FaceView;
import dev.acemagex.heddle.api.client.HudFrame;
import dev.acemagex.heddle.api.client.HudPiece;
import dev.acemagex.heddle.api.client.HudQuery;
import dev.acemagex.heddle.api.client.RegisterHeddleClientEvent;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A spell that is held, on this client [contract 3.3; the sketch of 0.5.0, section 7]: which button or key holds it, the word to
 * the server when that is let go, the slowdown, and the bar on Heddle's row. The game's own "using an item" is not used: it ends
 * whenever the use button is up, and a spell may be held by a key. Client thread only.
 */
final class HeldSpell {

    /** What drawing a bow leaves of a player's pace. */
    private static final float PACE = 0.2F;
    /** How long after its bar is full a wind-up may still be waiting for the server's word, in ticks. */
    private static final int GRACE = 10;
    /** The use button, where a key has its face's number. */
    static final int USE = -1;

    /** Presses that hold something or wait to, each by what holds it. */
    private static final Map<Integer, Integer> DOWN = new LinkedHashMap<>();

    private HeldSpell() {
    }

    static void register(final RegisterHeddleClientEvent e) {
        e.hudPiece(Cantrip.id("channel"), new Row());
    }

    /** A press on a face whose spell is held has gone out. */
    static void pressed(final int press, final int by) {
        DOWN.put(press, by);
    }

    /** The server has had its last word on a press. */
    static void over(final int press) {
        DOWN.remove(press);
    }

    static void clear() {
        DOWN.clear();
    }

    private static boolean down(final int by) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || !mc.isWindowActive()) return false;
        return by == USE ? mc.options.keyUse.isDown() : CastKeys.down(by);
    }

    /** Once a tick, and whenever a key or a button moves: what has been let go is told. */
    static void look() {
        if (DOWN.isEmpty()) return;
        final double now = now();
        for (final Iterator<Map.Entry<Integer, Integer>> i = DOWN.entrySet().iterator(); i.hasNext();) {
            final Map.Entry<Integer, Integer> e = i.next();
            if (down(e.getValue())) continue;
            final Optional<HandCount.Bar> bar = CastClient.HAND.bar().filter(b -> b.press() == e.getKey() && !b.hold().stream());
            // A wind-up let go as it fills was held to the end: the server's last tick may still be to come. Not for long, though: a
            // server that runs slowly would otherwise never hear of it.
            if (bar.filter(b -> b.gone(now) >= 1 && now - b.since() < b.hold().ticks() + GRACE).isPresent()) continue;
            i.remove();
            CastClient.HAND.letGo(e.getKey());
            PacketDistributor.sendToServer(new Messages.ReleaseRequest(e.getKey()));
        }
    }

    private static double now() {
        return CastClient.now() + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
    }

    /** While the button holds a spell it uses nothing else: the game would go on opening whatever the player looks at. */
    static void use(final InputEvent.InteractionKeyMappingTriggered e) {
        if (!e.isUseItem() || CastClient.HAND.bar().filter(b -> Integer.valueOf(USE).equals(DOWN.get(b.press()))).isEmpty()) return;
        e.setSwingHand(false);
        e.setCanceled(true);
    }

    static void walk(final MovementInputUpdateEvent e) {
        if (e.getEntity() != Minecraft.getInstance().player || e.getEntity().isPassenger() || CastClient.HAND.bar().isEmpty()) return;
        e.getInput().leftImpulse *= PACE;
        e.getInput().forwardImpulse *= PACE;
    }

    /** The bar: a wind-up's fills, a stream's empties, with a notch where each pulse comes. */
    private static final class Row implements HudPiece {
        private static final int WIDTH = 40;
        private static final int HEIGHT = 5;

        @Override
        public boolean visible(final HudQuery query) {
            return CastClient.HAND.bar().isPresent();
        }

        @Override
        public int width(final HudQuery query) {
            return WIDTH;
        }

        @Override
        public int height(final HudQuery query) {
            return HEIGHT;
        }

        @Override
        public void render(final HudFrame f) {
            final HandCount.Bar bar = CastClient.HAND.bar().orElse(null);
            if (bar == null) return;
            final float gone = bar.gone(now());
            final int inner = WIDTH - 2;
            final int full = Math.round(inner * (bar.hold().stream() ? 1 - gone : gone));
            final int colour = 0xFF000000 | CastClient.HAND.face(bar.face()).map(FaceView::colour).orElse(0xFFFFFF);
            f.graphics().fill(f.x(), f.y(), f.x() + WIDTH, f.y() + HEIGHT, 0xC0101010);
            f.graphics().fill(f.x() + 1, f.y() + 1, f.x() + 1 + full, f.y() + HEIGHT - 1, colour);
            // More pulses than the bar has pixels are no notches to see, and a stream meant to last as long as it is held has thousands.
            if (!bar.hold().stream() || bar.hold().pulse() <= 0 || bar.hold().ticks() / bar.hold().pulse() > inner) return;
            for (long t = bar.hold().pulse(); t < bar.hold().ticks(); t += bar.hold().pulse()) {
                final int x = f.x() + 1 + Math.round(inner * (1 - (float) t / bar.hold().ticks()));
                f.graphics().fill(x, f.y() + 1, x + 1, f.y() + HEIGHT - 1, 0x80000000);
            }
        }
    }
}
