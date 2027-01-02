package wicketlook;

import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.start.Castle;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * On the way back from a world there is a moment in which the game has no player: the world is put aside, and the castle isn't joined
 * yet. Its server speaks in that moment, to a mod that asks for the player; and in another world its line is cut there.
 */
final class CutPart {
    private static final Minecraft MC = Minecraft.getInstance();

    private final Scene s;
    private final DoorPart d;
    private final Beyond door;

    private ClientLevel world;
    private Object line;
    private boolean goesIn;
    /** What is to happen in that moment, once. */
    private Runnable then;
    private long did, uncovered;
    /** At the first picture without the world's: whether the game had a player by then. */
    private boolean early;
    /** After that, and before the player is in the hall: pictures that the still one covered again. */
    private int again;

    CutPart(Scene s, DoorPart d) {
        this.s = s;
        this.d = d;
        door = d.door;
    }

    private void listen() {
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> {
            if (goesIn) {
                goesIn = false;
                door.cross((here, there) -> { there.setYRot(here.getYRot()); there.setXRot(here.getXRot()); there.input = here.input; });
            }
            if (then != null && MC.player == null && stage("LEAVING") && covered()) {
                Scene.fact("control: the game has no player, and the world's last picture covers it", MC.level == null, MC.screen);
                did = System.nanoTime();
                then.run();
                then = null;
            } else if (did != 0 && !covered() && uncovered == 0) {
                uncovered = System.nanoTime();
                early = MC.player == null;
            } else if (uncovered != 0 && covered()) again++;
        });
    }

    void play() {
        s.first();
        s.act("listen", this::listen);
        d.copies = List.of("asks", "cut", "next");
        d.source();
        s.lend();
        s.in("before the door");
        s.act("the castle may sleep", () -> Scene.keep("ALWAYS"));
        s.section++;
        asks();
        s.section++;
        cut();
        s.section++;
        after();
    }

    /** In the old way the message cut the line, as the other world's is cut here. */
    private void asks() {
        leaves("asks", () -> {
            Asked.forget();
            IntegratedServer w = (IntegratedServer) DoorPart.field("Session", DoorPart.back(), "server");
            PacketDistributor.sendToPlayer(w.getPlayerList().getPlayers().get(0), new Asked());
        });
        s.act("look", () -> {
            Scene.fact("asks: the world's message was read once, and nothing was thrown", Asked.read == 1 && Asked.threw == null, Asked.read + ", " + Asked.threw);
            Scene.fact("asks: it found the world's own player, not the castle's and not nobody", Asked.found != null && Asked.found.level() == world && Asked.found != MC.player, Asked.found);
            Scene.fact("asks: the world's line holds, and they may step back in", ((Connection) line).isConnected() && door.mayStepBack(), door.left());
            Scene.fact("asks: the last picture went only with the castle there", !early && again == 0, early + ", " + again);
            Scene.shot("cut-1-asked");
        });
        s.until("the world is closed: asks", 30, () -> DoorPart.back() == null && DoorPart.field("Sessions", null, "arriving") == null);
        d.written("asks");
    }

    private void cut() {
        leaves("cut", () -> ((Connection) line).disconnect(Component.literal("cut by the trial")));
        s.act("look", () -> {
            long ms = (uncovered - did) / 1_000_000;
            // the cut is seen in the next tick, and the picture goes before the next one is drawn
            Scene.fact("cut: the last picture is gone at once, before the castle has the player", early && ms < 1000, ms + " ms, " + early);
            Scene.fact("cut: and it doesn't come again", again == 0, again);
            Scene.fact("cut: nothing of the world is seen behind the door, and nobody steps into it", !door.mayStepBack() && door.view() == null && door.left() == Beyond.Left.NO, door.left() + ", " + door.state());
            Scene.shot("cut-2-in-the-hall");
        });
        s.until("the world is closed: cut", 30, () -> DoorPart.back() == null && DoorPart.field("Sessions", null, "arriving") == null);
        d.written("cut");
    }

    /** The castle is whole: another world is chosen in it and gone through. */
    private void after() {
        s.act("look", () -> Scene.fact("after the cut: the castle stands, and mods know it", door.inCastle() && MC.screen == null && door.noWay() == null && s.castle.state() == Castle.State.STANDS && DoorPart.field("Sessions", null, "known") == DoorPart.field("Sessions", null, "front"), door.noWay() + ", " + s.castle.state()));
        enter("next");
        s.act("look", () -> Scene.fact("after the cut: the next world is gone through as ever", MC.level == world && MC.player.isAlive() && MC.screen == null, MC.level));
        d.leavesTheDoor();
        s.act("leave next", DoorPart::byTheMenu);
        s.until("in the hall, from next", 60, () -> door.inCastle() && MC.screen == null && door.mayStepBack());
        s.act("look", () -> { Scene.fact("after the cut: and left again as ever", !covered(), covered()); Scene.shot("cut-3-after"); });
        s.until("the world is closed: next", 30, () -> DoorPart.back() == null && DoorPart.field("Sessions", null, "arriving") == null);
        d.written("next");
    }

    private void leaves(String save, Runnable what) {
        enter(save);
        // or the castle still lives behind the world, and nothing lies between the two
        d.leavesTheDoor();
        s.ticks(20);
        s.act("leave " + save, () -> {
            s.clear();
            did = uncovered = again = 0;
            line = MC.getConnection().getConnection();
            then = what;
            DoorPart.byTheMenu();
        });
        s.until("that moment came: " + save, 60, () -> did != 0);
        // the old fault held the picture for 90 s
        s.until("in the hall, and nothing covers it: " + save, 100, () -> door.inCastle() && MC.screen == null && uncovered != 0);
        s.ticks(2);
    }

    private void enter(String save) {
        d.choose(save);
        d.ready(save);
        s.act("through the door: " + save, () -> { s.clear(); world = door.view().level(); goesIn = true; });
        s.until("they are in it, and all is told: " + save, 60, () -> !door.inCastle() && door.mayGoBack());
        s.ticks(20);
    }

    private static boolean stage(String name) { return name.equals(String.valueOf(DoorPart.field("Beside", null, "stage"))); }
    private static boolean covered() { return WaitPart.here(); }
}
