package wicketlook;

import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.doorway.Doorway;
import dev.acemagex.wicket.start.Castle;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * "Save and Quit" saves the world and leaves it standing behind the castle's door. Until its land fades the player steps back into it
 * and nothing was loaded; once it fades nobody does, and it is closed. What the disk holds meanwhile is what a killed game would leave.
 */
final class StandPart {
    private static final Minecraft MC = Minecraft.getInstance();
    /** So far above the player's head the block lies that the saves are told apart by. */
    private static final int MARK = 9;

    private final Scene s;
    private final DoorPart d;
    private final Beyond door;

    private int in, out, clones, unloads, tags;
    private boolean goesIn;
    private ClientLevel world, castle;
    private int ticks, age;
    private Vec3 stood;
    private BlockPos mark;
    private long left, walks;
    /** From here on it is noted when the player is back in the castle, and when they are in the world once more. */
    private boolean times;
    private long backAt, againAt;
    /** The window's cross was pressed. */
    private volatile boolean stopped;

    StandPart(Scene s, DoorPart d) {
        this.s = s;
        this.d = d;
        door = d.door;
    }

    private void listen() {
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn e) -> in++);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> out++);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.Clone e) -> clones++);
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload e) -> { if (e.getLevel() instanceof ClientLevel) unloads++; });
        // what a server on another computer tells the game about its own blocks and items
        NeoForge.EVENT_BUS.addListener((TagsUpdatedEvent e) -> { if (e.getUpdateCause() == TagsUpdatedEvent.UpdateCause.CLIENT_PACKET_RECEIVED && e.shouldUpdateStaticData()) tags++; });
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> {
            if (left != 0 && walks == 0 && hall()) walks = System.nanoTime();
            if (times && backAt == 0 && door.inCastle()) backAt = System.nanoTime();
            else if (backAt != 0 && againAt == 0 && !door.inCastle()) againAt = System.nanoTime();
            if (!goesIn) return;
            goesIn = false;
            door.cross((here, there) -> { there.setYRot(here.getYRot()); there.setXRot(here.getXRot()); there.input = here.input; });
        });
    }

    void play() {
        s.first();
        s.act("listen", this::listen);
        d.copies = List.of("stand", "quick", "held", "feet", "others", "other", "next", "cross");
        d.source();
        s.act("none was told", () -> tags = 0);
        s.lend();
        s.in("before the door");
        s.act("the castle may sleep", () -> { Scene.fact("control: with no world open, the castle's tags go to the game's own blocks and items", tags > 0, tags); Scene.keep("ALWAYS"); });
        s.section++;
        stepsBack();
        s.section++;
        quick();
        s.section++;
        held();
        s.section++;
        onFoot();
        s.section++;
        toOthers();
        s.section++;
        another();
        s.section++;
        killed();
        s.section++;
        windowCrossed();
    }

    // ---------------------------------------------------------------- the parts

    private void stepsBack() {
        enter("stand", true);
        s.act("a block is set, and the save is copied before it is written", () -> {
            DoorPart.onServer(p -> { mark = p.blockPosition().above(MARK); p.serverLevel().setBlockAndUpdate(mark, Blocks.DIAMOND_BLOCK.defaultBlockState()); });
            DoorPart.copy(Path.of("saves", "stand"), Path.of("saves", "before"));
        });
        menu("stand");
        s.act("look", () -> {
            Scene.line("stood", "ms", (walks - left) / 1_000_000);
            Beyond.View v = door.view();
            Scene.fact("left: the castle has them, and the land behind the door stands still", door.inCastle() && door.left() == Beyond.Left.OPEN && v != null && v.still() && v.level() == world, door.left() + ", " + v);
            Scene.fact("left: its server is still there, and they may step back in", door.mayStepBack() && server() != null && server().isRunning() && !server().isShutdown(), door.mayStepBack());
            Scene.fact("left: mods have heard neither a farewell nor another greeting, and of one other body", in == 0 && out == 0 && unloads == 0 && clones == 1, told());
            Scene.fact("left: the castle's tags went to none of the game's own blocks and items", tags == 0, tags);
            count();
            DoorPart.onServer(p -> {
                p.invulnerableTime = 0;
                float h = p.getHealth();
                Scene.fact("left: nothing hurts them over there", !p.hurt(p.damageSources().generic(), 5) && p.getHealth() == h, p.getHealth() + " of " + h);
            });
            // what the disk holds now is what a game leaves that is killed in this moment
            DoorPart.copy(Path.of("saves", "stand"), Path.of("saves", "killed"));
        });
        s.ticks(15);
        s.act("look", () -> {
            int[] n = since();
            Scene.fact("left: nothing goes on in it", n[0] == 0 && n[1] == 0, n[0] + " ticks of 15, and they " + n[1]);
            Scene.shot("stand-1-left");
        });
        again("stand");
        s.act("look", () -> {
            Scene.fact("back in: it is the land it was, and they stand where they stood", MC.level == world && MC.player.position().distanceTo(stood) < 0.1 && MC.screen == null, MC.player.position() + " and " + stood + ", " + MC.screen);
            Scene.fact("back in: mods have heard neither a farewell nor a greeting", in == 0 && out == 0 && unloads == 0 && clones == 2, told());
            count();
        });
        s.ticks(40);
        s.act("look", () -> {
            int[] n = since();
            Scene.fact("back in: it goes on, and they live in it", n[0] > 30 && n[1] > 30, n[0] + " ticks of 40, and they " + n[1]);
            DoorPart.onServer(p -> Scene.fact("back in: game and server agree where they are", p.position().distanceTo(MC.player.position()) < 0.1, p.position() + " and " + MC.player.position()));
            Scene.fact("back in: the castle's door stands there, as after any step", door.standing(1).size() == 1 && door.mayGoBack(), door.standing(1));
            Scene.shot("stand-2-in-again");
        });
        d.leavesTheDoor();
        s.act("look", () -> Scene.fact("back in: with the castle closed mods were told that its land is gone, which they had heard of", unloads == 1 && out == 0, told()));
        d.playedIn("stand");
        menu("stand");
        s.until("the land fades", 10, () -> door.left() == Beyond.Left.FADES);
        s.act("a step while it fades", () -> {
            long ms = (System.nanoTime() - walks) / 1_000_000;
            Scene.fact("fades: after 3 s", ms > 2900 && ms < 4000, ms + " ms");
            Scene.fact("fades: nobody steps back in any more", !door.mayStepBack(), door.left());
            goesIn = true;
        });
        s.ticks(3);
        s.act("look", () -> Scene.fact("fades: a step that is tried all the same leads nowhere", door.inCastle() && MC.level != world, door.state()));
        gone("stand");
        d.written("stand");
    }

    /** The menu right after the step: the castle is still there, and nothing has to be joined. */
    private void quick() {
        enter("quick", false);
        s.act("the castle behind", () -> castle = door.castle().level());
        menu("quick");
        s.act("look", () -> {
            Scene.line("stood", "ms", (walks - left) / 1_000_000);
            Scene.fact("quick: it is the castle they came from, and no other was joined", MC.level == castle && door.inCastle(), (walks - left) / 1_000_000 + " ms");
            Scene.fact("quick: they may step back in", door.mayStepBack() && door.view() != null && door.view().still(), door.left());
        });
        again("quick");
        s.ticks(10);
        s.act("look", () -> Scene.fact("quick: mods have heard neither a farewell nor a greeting", MC.level == world && in == 0 && out == 0 && unloads == 0 && clones == 2, told()));
        menu("quick");
        gone("quick");
        d.written("quick");
    }

    /** Whoever walks about near the door holds it open, and whoever goes away doesn't. */
    private void held() {
        enter("held", true);
        menu("held");
        s.act("a step to the side", () -> put(0.6, -1));
        s.ticks(100);
        s.act("look", () -> Scene.fact("held: who has walked and is near the door holds it open", door.left() == Beyond.Left.OPEN && door.mayStepBack() && server() != null, door.left() + " after " + (System.nanoTime() - walks) / 1_000_000 + " ms"));
        s.act("away from it", () -> put(0, -6));
        s.until("the land fades", 2, () -> door.left() == Beyond.Left.FADES);
        gone("held");
        d.written("held");
    }

    /** With the player's own feet, so that what is seen of the door says when a step counts: out of the castle, back into it, and in again. */
    private void onFoot() {
        d.choose("feet");
        d.ready("feet");
        s.act("walk in", () -> { s.clear(); world = door.view().level(); walks(true); });
        s.until("they are in it on foot", 20, () -> !door.inCastle());
        s.act("stand", () -> walks(false));
        s.until("all is told", 60, door::mayGoBack);
        s.act("a little on", () -> walks(true));
        s.ticks(4);
        s.act("and round", () -> { walks(false); MC.player.setYRot(MC.player.getYRot() + 180); });
        s.ticks(20);
        s.act("look", () -> { Scene.fact("on foot: they are out of the door and near it, and its way is open", door.mayGoBack() && door.standing(1).size() == 1, door.standing(1) + ", " + MC.player.position()); Scene.shot("stand-3-before-the-free-door"); times = true; walks(true); });
        s.until("they are in the castle on foot", 5, door::inCastle);
        s.act("look", () -> { walks(false); Scene.fact("on foot: back in the castle, and the world goes on behind its door", door.view() != null && door.view().level() == world && !door.view().still() && door.state().stage() == Beyond.Stage.READY, door.state()); Scene.shot("stand-4-back-in-the-hall"); MC.player.setYRot(180); MC.player.setXRot(0); put(0, -2.5); });
        s.ticks(2);
        s.act("the door is open behind them", () -> { Scene.shot("stand-5-the-door-right-after"); walks(true); });
        s.until("they are in it once more", 10, () -> !door.inCastle());
        // a door that played its opening anew would let nobody through for 1.9 s: 0.6 of the 3.2 s that it takes
        s.act("stand", () -> { walks(false); long ms = (againAt - backAt) / 1_000_000; Scene.fact("on foot: the door stood open from the walk back on, and a step counted at once", againAt != 0 && ms < 1500, ms + " ms from the castle's first picture to the step, the walk to the door among them"); });
        d.leavesTheDoor();
        menu("feet");
        s.act("walk in, as soon as they can", () -> walks(true));
        s.until("they are in it again, after Save and Quit", 10, () -> !door.inCastle());
        s.act("look", () -> { walks(false); Scene.fact("on foot: back in after \"Save and Quit\", in the land it was, and nobody was told of a farewell", MC.level == world && out == 0 && in == 0, told()); });
        s.until("all is told", 60, door::mayGoBack);
        d.leavesTheDoor();
        menu("feet");
        gone("feet");
        d.written("feet");
    }

    private static void walks(boolean on) { MC.options.keyUp.setDown(on); }

    /** Open to LAN. Only the server's own mark for it is set: no port is opened on the computer for this. */
    private void toOthers() {
        enter("others", false);
        s.act("it is opened to others", () -> {
            Scene.fact("control: until it is open to others its player may walk back", door.mayGoBack() && door.standing(1).size() == 1 && !MC.getSingleplayerServer().isPublished(), door.standing(1));
            try {
                var port = IntegratedServer.class.getDeclaredField("publishedPort");
                port.setAccessible(true);
                port.setInt(MC.getSingleplayerServer(), 1);
            } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
            Scene.fact("open to others: nobody walks back from then on", MC.getSingleplayerServer().isPublished() && !door.mayGoBack(), door.mayGoBack());
            door.goBack((here, there) -> { });
            Scene.fact("open to others: a step back that is tried all the same leads nowhere", !door.inCastle() && MC.level == world, MC.level);
        });
        s.ticks(2);
        s.act("look", () -> Scene.fact("open to others: the door goes, with the player still beside it", door.standing(1).stream().allMatch(Beyond.Standing::goes), door.standing(1)));
        s.until("the castle is closed behind them", 60, StandPart::alone);
        s.act("look", () -> Scene.fact("open to others: they play on in the world", MC.level == world && MC.player.isAlive() && MC.screen == null, MC.level));
        s.act("leave others", DoorPart::byTheMenu);
        s.until("in the hall, from others", 60, () -> door.inCastle() && MC.screen == null);
        s.act("look", () -> Scene.fact("open to others: it is closed when they leave, and nobody steps back in", !door.mayStepBack(), door.left()));
        d.written("others");
    }

    /**
     * The window's cross in the moment in which the castle has just been joined and the player isn't in the hall yet. It ends the trial,
     * so the end is written down by the world's server itself: without it the trial isn't played to its end.
     */
    private void windowCrossed() {
        enter("cross", true);
        s.act("leave cross, and close the window on the way", () -> {
            s.clear();
            NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> Scene.fact("window closed on the way: the world's server tells mods that its player leaves", stopped, e.getEntity().level().dimension().location()));
            NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> { Scene.fact("window closed on the way: the world's server comes to its end", stopped, e.getServer().getWorldData().getLevelName()); Scene.line("end"); });
            NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> {
                Object front = DoorPart.field("Sessions", null, "front");
                if (stopped || front == null || DoorPart.back() == null || front != DoorPart.field("Sessions", null, "current") || MC.player == null) return;
                stopped = true;
                Scene.fact("control: the castle is joined, and its line isn't noted yet", DoorPart.field("Session", front, "connection") == null && server().isRunning(), MC.screen);
                MC.stop();
            });
            DoorPart.byTheMenu();
        });
        s.until("the game is closed", 60, () -> false);
    }

    /** Another world is chosen while the first one still stands. */
    private void another() {
        enter("other", true);
        menu("other");
        s.act("another is chosen", () -> { door.choose(new Beyond.Save("next")); d.begins(); });
        d.ready("next");
        s.act("look", () -> Scene.fact("another: the first is closed, and mods have left it once and are in the castle", out == 1 && in == 1 && unloads == 1 && DoorPart.field("Sessions", null, "known") == DoorPart.field("Sessions", null, "front"), told()));
        d.written("other");
        giveUp("next");
    }

    private void killed() {
        for (boolean after : new boolean[] {false, true}) {
            String save = after ? "killed" : "before";
            d.choose(save);
            d.ready(save);
            s.act("look for the block", () -> DoorPart.onServer(p -> {
                boolean there = p.serverLevel().getBlockState(mark).is(Blocks.DIAMOND_BLOCK);
                if (after) Scene.fact("killed while it stands: the disk holds all that the world was", there && p.position().distanceTo(stood) < 0.1, there + ", " + p.position() + " and " + stood);
                else Scene.fact("control: before \"Save and Quit\" the disk didn't", !there, there);
            }));
            giveUp(save);
        }
    }

    // ---------------------------------------------------------------- the steps

    private static boolean alone() { return DoorPart.field("Sessions", null, "front") == null && DoorPart.back() == null; }
    private boolean hall() { return door.inCastle() && MC.screen == null && door.mayStepBack(); }
    private static IntegratedServer server() { return DoorPart.back() == null ? null : (IntegratedServer) DoorPart.field("Session", DoorPart.back(), "server"); }
    private String told() { return in + " in, " + out + " out, " + clones + " bodies, " + unloads + " lands gone"; }

    private void enter(String save, boolean letGo) {
        d.choose(save);
        d.ready(save);
        s.act("through the door: " + save, () -> { s.clear(); world = door.view().level(); goesIn = true; });
        s.until("they are in it, and all is told: " + save, 60, () -> !door.inCastle() && door.mayGoBack());
        if (letGo) d.leavesTheDoor();
        s.ticks(20);
    }

    private void menu(String save) {
        s.act("leave " + save, () -> {
            s.clear();
            in = out = clones = unloads = tags = 0;
            walks = 0;
            DoorPart.onServer(p -> stood = p.position());
            left = System.nanoTime();
            DoorPart.byTheMenu();
            Scene.line("saved", "save", save, "ms", (System.nanoTime() - left) / 1_000_000);
        });
        s.until("in the hall, from " + save, 60, () -> walks != 0);
    }

    private void again(String save) {
        s.act("back in: " + save, () -> { left = 0; Scene.fact(save + ": the way is open", door.state().stage() == Beyond.Stage.READY && door.mayStepBack(), door.state()); goesIn = true; });
        s.until("in the world: " + save, 5, () -> !door.inCastle() && door.mayGoBack());
        s.ticks(3);
    }

    /** It fades by itself and is closed, and only then mods take leave of it. */
    private void gone(String save) {
        s.until("the world is closed: " + save, 30, () -> DoorPart.back() == null && DoorPart.field("Sessions", null, "arriving") == null);
        s.act("look", () -> {
            left = 0;
            Scene.fact(save + ", closed: mods have left it once, and have heard of the castle once", out == 1 && in == 1 && unloads == 1, told());
            Scene.fact(save + ", closed: nothing is left of it, and the castle goes on", door.inCastle() && door.view() == null && door.left() == Beyond.Left.NO && door.state().stage() == Beyond.Stage.NOTHING && door.noWay() == null && s.castle.state() == Castle.State.STANDS
                    && DoorPart.field("Sessions", null, "known") == DoorPart.field("Sessions", null, "front"), door.state());
        });
    }

    private void giveUp(String save) {
        s.act("given up: " + save, () -> door.cancel());
        s.until("it is closed: " + save, 60, () -> DoorPart.back() == null);
        s.ticks(5);
    }

    /** Somewhere before the door, as seen by somebody who comes to it. */
    private static void put(double right, double ahead) {
        LocalPlayer p = MC.player;
        Vec3 at = Doorway.CASTLE.point(right, 0, ahead);
        p.setPos(at.x, p.getY(), at.z);
    }

    private void count() {
        DoorPart.onServer(p -> { ticks = p.server.getTickCount(); age = p.tickCount; stood = p.position(); });
    }

    private int[] since() {
        int[] n = {0, 0};
        DoorPart.onServer(p -> { n[0] = p.server.getTickCount() - ticks; n[1] = p.tickCount - age; });
        return n;
    }
}
