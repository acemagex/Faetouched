package dev.acemagex.wicket.client.door;

import dev.acemagex.wicket.doorway.Doorway;
import dev.acemagex.wicket.others.Doors;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The castle's door in the world that the player came into by it. It stands where they came out for as long as they stay near, and
 * the castle lives on behind it. Then it goes, and with it the way back.
 *
 * <p>On a server there is no way back: the castle has ended, and the door is there to be seen only. The server asks whether the
 * player comes by it, and shows it to those who stand near.
 */
final class Stands {

    /** Whoever draws it has so long to let it vanish. */
    static final long VANISHES_NS = 3_000_000_000L;

    private static Beyond.Standing door;
    private static ClientLevel in;
    private static int ids;
    /** The server that the player went to through the castle's door, until they are in it or somewhere else. */
    private static ServerData to;
    /** They are on that server, and its land isn't before their eyes yet. */
    private static boolean arrives;

    private Stands() {
    }

    /** Once, with the castle switched on. */
    static void listen(final IEventBus modBus) {
        Doors.listen(modBus);
        Doors.shownBy(Theirs::hears);
        Doors.saidBy(() -> to != null);
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingIn.class, e -> {
            arrives = to != null && Minecraft.getInstance().getCurrentServer() == to;
            to = null;
            // a server may send its players through the joining anew, and then nobody says a farewell
            Theirs.forget();
        });
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            arrives = false;
            Theirs.forget();
            // or the land would stay in memory with it for as long as they are in the castle
            forget();
        });
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
    }

    static int nextId() {
        return ++ids;
    }

    /** The player steps through the castle's door to a server, over the game's own way in. */
    static void goesTo(final ServerData server) {
        to = server;
    }

    private static void tick() {
        final Minecraft mc = Minecraft.getInstance();
        // refused, or given up: the next server they join by the game's own list
        if (to != null && isOver(mc.screen)) to = null;
        if (arrives && mc.player != null && mc.level != null && !(mc.screen instanceof ReceivingLevelScreen)) {
            arrives = false;
            comes(mc.level, mc.player.position(), mc.player.getYRot());
        } else if (Sessions.back == null && isOpen() && isLeft(mc.player)) {
            // with the castle behind it, whoever lets that go says so
            goes();
        }
    }

    private static boolean isOver(final Screen s) {
        return s instanceof DisconnectedScreen || s instanceof TitleScreen;
    }

    /** @param sill where whoever waited stood before the step, and {@code yaw} the way they looked */
    static void comes(final ClientLevel level, final Vec3 sill, final float yaw) {
        door = new Beyond.Standing(nextId(), sill, yaw, true, false, Util.getNanos());
        in = level;
    }

    /** What stands in this land now. */
    static List<Beyond.Standing> all(final ClientLevel level) {
        if (door == null) return List.of();
        if (door.goes() && Util.getNanos() - door.since() > VANISHES_NS) {
            forget();
            return List.of();
        }
        return level == in ? List.of(door) : List.of();
    }

    /** Whether its owner may still walk back. */
    static boolean isOpen() {
        return door != null && !door.goes();
    }

    /** Whether they have left it: too far away, in another land, or dead, since nobody comes back to life beside it. */
    static boolean isLeft(final LocalPlayer p) {
        return !isOpen() || p == null || p.level() != in || p.isDeadOrDying() || away(p.position()) >= Doorway.NEAR;
    }

    /** As the one who draws it reckons it: seen by somebody who walks back. */
    private static double away(final Vec3 feet) {
        final Doorway c = Doorway.CASTLE;
        return new Doorway(door.sill(), door.yaw() + 180, c.wide(), c.high(), c.deep()).away(feet);
    }

    static void goes() {
        if (isOpen()) door = new Beyond.Standing(door.id(), door.sill(), door.yaw(), true, true, Util.getNanos());
    }

    static void forget() {
        door = null;
        in = null;
    }
}
