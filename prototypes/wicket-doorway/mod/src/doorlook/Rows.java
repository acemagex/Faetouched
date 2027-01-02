package doorlook;

import dev.acemagex.wicket.others.DoorSeen;
import dev.acemagex.wicket.others.Turn;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** What others hear of somebody's door, on a server with nobody at a screen. One step begins each tick, so what the last one did has been told by then. */
final class Rows {
    private static final Vec3 HERE = new Vec3(8.5, 100, 8.5);

    private final Deque<Runnable> steps = new ArrayDeque<>();
    private MinecraftServer server;
    private Guest ann, ben, cleo;
    private int failed, door;

    static void listen() {
        Rows r = new Rows();
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(Commands.literal("doorrows").executes(c -> {
            r.server = c.getSource().getServer();
            r.list();
            return 1;
        })));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre e) -> r.tick());
    }

    private void tick() {
        Runnable step = steps.poll();
        if (step == null) return;
        try {
            step.run();
        } catch (Throwable t) {
            DoorLook.LOG.error("the rows stop", t);
            fact("no step throws", false, t);
            steps.clear();
        }
        if (steps.isEmpty()) DoorLook.LOG.info("DOORROWS OVER, {} failed", failed);
    }

    private void fact(String what, boolean ok, Object seen) {
        if (!ok) failed++;
        DoorLook.LOG.info("DOORROW {} {} ({})", ok ? "ok" : "FAIL", what, seen);
    }

    /** So many blocks on in the way Ann looks, which is east. */
    private static Vec3 on(double blocks) { return HERE.add(blocks, 0, 0); }

    private void heard(String what, Guest who, Turn... want) {
        List<DoorSeen> l = who.heard();
        fact(what, l.stream().map(DoorSeen::turn).toList().equals(Arrays.asList(want)), l);
    }

    private void list() {
        steps.add(() -> {
            ann = Guest.join(server, "Ann", true);
            ben = Guest.join(server, "Ben", true);
            cleo = Guest.join(server, "Cleo", false);
            ann.stands(HERE, -90);
            ben.stands(HERE.add(0, 0, 9), 180);
            cleo.stands(HERE.add(0, 0, -9), 0);
        });
        steps.add(() -> {
            heard("nobody hears of a door before somebody comes by one", ben);
            ann.comesByDoor();
        });
        steps.add(() -> {
            List<DoorSeen> l = ben.heard();
            DoorSeen m = l.size() == 1 ? l.get(0) : null;
            fact("who stands near hears that it comes, where the server has its owner", m != null && m.turn() == Turn.COMES && m.sill().equals(HERE) && m.yaw() == -90 && m.land().equals(server.overworld().dimension()), l);
            door = m == null ? 0 : m.door();
            heard("its owner isn't told", ann);
            heard("nor one without Wicket", cleo);
            ann.stands(on(1.9), -90);
            ann.comesByDoor();
        });
        steps.add(() -> {
            heard("asked for once more, and 1.9 blocks away: it stands as it did", ben);
            ann.stands(on(2.01), -90);
        });
        steps.add(() -> {
            List<DoorSeen> l = ben.heard();
            fact("2 blocks away it goes", l.size() == 1 && l.get(0).turn() == Turn.GOES && l.get(0).door() == door, l);
            ann.comesByDoor();
        });
        steps.add(() -> {
            heard("who has had theirs gets no other before they join again", ben);
            ann.leave();
            ann = Guest.join(server, "Ann", true);
            ann.stands(HERE, -90);
            ann.comesByDoor();
        });
        steps.add(() -> {
            heard("joined again they have one", ben, Turn.COMES);
            ben.stands(on(130), 90);
        });
        steps.add(() -> {
            heard("130 blocks away it is taken back", ben, Turn.OUT_OF_SIGHT);
            ben.stands(on(60), 90);
        });
        steps.add(() -> {
            heard("60 blocks away it stands there", ben, Turn.STANDS);
            ann.leave();
        });
        steps.add(() -> {
            heard("when its owner leaves the server it goes", ben, Turn.GOES);
            ann = Guest.join(server, "Ann", true);
            ann.stands(HERE, -90);
            ann.player.setGameMode(GameType.SPECTATOR);
            ann.comesByDoor();
        });
        steps.add(() -> {
            heard("who only watches comes by no door that others see", ben);
            fact("all three are still on the server", ann.isThere() && ben.isThere() && cleo.isThere(), server.getPlayerList().getPlayers());
            heard("and one without Wicket was never told of anything", cleo);
        });
    }
}
