package wicketlook;

import com.mojang.blaze3d.platform.NativeImage;
import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.start.Castle;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.DirectoryLock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelSummary;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The one who waits behind the door lives there: they can be hurt, and the first blow brings the player to them. And the way out of a
 * world leads back through the door, with its land in it. Above all, nobody may die in a world they can't get into: blows are dealt
 * before the way is open, in the very tick in which another world is chosen, and as the game gives the world up, in a hardcore one too.
 */
final class WaitPart {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final String DOOR = "dev.acemagex.wicket.client.door.";
    /** So much is taken by a blow that doesn't kill. */
    private static final float BLOW = 5;

    private final Scene s;
    private final DoorPart d;
    private final Beyond door;

    /** When the blow fell, and how long it took until the player was in the world. */
    private volatile long blow;
    private long rushMs = -1;
    private float health;
    private int deaths, ticks, age;
    private Vec3 stood, early;
    private boolean holds;

    /** The way out: when they left, when the world's picture began to go, when they could walk; and the pictures on the way. */
    private long left, goes, walks, fades;
    private double[] still;
    private double drifted;
    private int stills, shots;
    private boolean landSeen;
    private String out = "";

    WaitPart(Scene s, DoorPart d) {
        this.s = s;
        this.d = d;
        door = d.door;
    }

    /** Once Wicket listens already: of two that listen at the same place the later one is called last, and sees the picture as the player does. */
    private void listen() {
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> {
            if (holds) MC.options.keyUp.setDown(true);
            if (blow != 0 && rushMs < 0 && !door.inCastle()) rushMs = (System.nanoTime() - blow) / 1_000_000;
        });
        watch();
    }

    /** The pictures of the way out, for the other trials of the door too. */
    void watch() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, RenderFrameEvent.Post.class, e -> { if (left != 0 && walks == 0) onTheWayOut(); else if (walks != 0 && fades == 0 && door.left() != Beyond.Left.OPEN) fades = System.nanoTime(); });
    }

    void play() {
        s.first();
        s.act("listen", this::listen);
        d.copies = List.of("hurt", "killed", "fallen", "raced", "other");
        d.source();
        s.act("one of them is hardcore", () -> hardcore("killed"));
        s.lend();
        s.in("before the door");
        s.act("the castle may sleep", () -> Scene.keep("ALWAYS"));
        locks();
        s.section++;
        hurt();
        s.section++;
        killed();
        s.section++;
        fallen();
        s.section++;
        raced();
        s.section++;
        escape();
    }

    // ---------------------------------------------------------------- the parts

    private static List<LevelSummary> worlds() { return MC.getLevelSource().loadLevelSummaries(MC.getLevelSource().findLevelCandidates()).join(); }

    /** Java refuses a lock that the same game looks at or holds, and the game's list of worlds then leaves that world out. */
    private void locks() {
        s.act("read the list of worlds while the game has a save open, as with a question on the screen", () -> {
            boolean listed, again = false;
            try (var open = MC.getLevelSource().createAccess("hurt")) {
                listed = worlds().stream().anyMatch(w -> w.getLevelId().equals("hurt") && w.isLocked());
                try { MC.getLevelSource().createAccess("hurt").close(); again = true; } catch (IOException x) { /* as from another game */ }
            } catch (IOException x) { throw new IllegalStateException(x); }
            Scene.fact("a save that the game has open stays in the list, as one that is taken", listed, "");
            Scene.fact("opened a second time it is refused as from another game, and nothing ends", !again, "");
            Scene.fact("closed, it is free again", worlds().stream().anyMatch(w -> w.getLevelId().equals("hurt") && !w.isLocked()), "");
        });
        s.act("read it while another thread looks at a lock without a pause", () -> {
            int all = worlds().size(), fewest = all;
            AtomicBoolean over = new AtomicBoolean();
            AtomicInteger looks = new AtomicInteger(), refused = new AtomicInteger();
            Thread t = new Thread(() -> {
                while (!over.get()) try { DirectoryLock.isLocked(Path.of("saves", "hurt")); looks.incrementAndGet(); } catch (Exception x) { refused.incrementAndGet(); }
            }, "the trial looks at a lock");
            t.setDaemon(true);
            t.start();
            // the copies have no lock file until they were open once
            int refusals = 0;
            for (int i = 0; i < 2000; i++) try (FileChannel c = FileChannel.open(Path.of("saves", "hurt", "session.lock"), StandardOpenOption.WRITE)) { c.tryLock(); } catch (OverlappingFileLockException x) { refusals++; } catch (IOException x) { throw new IllegalStateException(x); }
            Scene.fact("control: two looks do meet, and Java refuses the second", refusals > 0, refusals + " of 2000");
            // that one goes past the game's own methods, and may have been in the way of the other thread
            try { Thread.sleep(50); } catch (InterruptedException x) { throw new IllegalStateException(x); }
            refused.set(0);
            looks.set(0);
            for (int i = 0; i < 40; i++) fewest = Math.min(fewest, worlds().size());
            int opened = 0;
            String why = "";
            for (int i = 0; i < 100; i++) try { MC.getLevelSource().createAccess("hurt").close(); opened++; } catch (IOException | RuntimeException x) { why = ", " + x; }
            over.set(true);
            try { t.join(5000); } catch (InterruptedException x) { throw new IllegalStateException(x); }
            Scene.fact("the list of worlds misses none while another thread looks at a save's lock", all >= 6 && fewest == all && looks.get() > 100 && refused.get() == 0, fewest + " of " + all + " worlds at the least in 40 readings, " + looks + " looks beside them, " + refused + " refused");
            Scene.fact("and the game can open that save each time", opened == 100, opened + " of 100" + why);
        });
    }

    private void hurt() {
        // as the list of worlds does it, only longer
        FileChannel[] lock = {null};
        s.act("somebody in this game looks at the lock of the save", () -> {
            try {
                lock[0] = FileChannel.open(Path.of("saves", "hurt", "session.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                if (lock[0].tryLock() == null) throw new IllegalStateException("the save is taken");
            } catch (IOException x) { throw new IllegalStateException(x); }
        });
        d.choose("hurt");
        s.ticks(8);
        s.act("the lock is free again", () -> {
            int n = (Integer) get(door, "looked");
            Scene.fact("chosen while its lock is looked at: the game goes on and tries again", n > 1 && door.state().stage() == Beyond.Stage.LOADING && MC.screen == null && door.inCastle(), n + " times, " + door.state());
            try { lock[0].close(); } catch (IOException x) { throw new IllegalStateException(x); }
        });
        tooEarly("hurt");
        d.ready("hurt");
        goesOn();
        s.act("a picture of the open door", () -> Scene.shot("wait-1-open"));
        boolean[] no = {false};
        s.act("a blow, and a question of the game about another world is open in the same moment", () -> {
            strike(p -> p.hurt(p.damageSources().generic(), BLOW));
            MC.setScreen(new BackupConfirmScreen(() -> { no[0] = true; MC.setScreen(new SelectWorldScreen(null)); }, (backup, erase) -> { }, Component.literal("a question"), Component.literal("about a save that it holds open"), false));
        });
        rushed("hurt", true);
        s.act("look", () -> Scene.fact("hurt: the question was answered with no, so its save is let go", no[0], MC.screen));
        s.act("look", () -> DoorPart.onServer(p -> Scene.fact("hurt: the blow cost what it costs, and no more", near(p.getHealth(), health - BLOW), p.getHealth() + " of " + health)));
        // the game's own protection after a blow is over by then
        s.ticks(60);
        s.act("another blow", () -> DoorPart.onServer(p -> {
            float h = p.getHealth();
            boolean hit = p.hurt(p.damageSources().generic(), 1);
            Scene.fact("control: once they are there, a blow hurts as ever", hit && near(p.getHealth(), h - 1), p.getHealth() + " of " + h);
        }));
        d.playedIn("hurt");
        goOut("hurt", true);
        s.act("look", () -> d.written("hurt"));
    }

    private void killed() {
        d.choose("killed");
        d.ready("killed");
        s.act("nobody leads, and a key is held", () -> { leads(null); holds = true; });
        s.ticks(5);
        s.act("a blow that kills", () -> strike(p -> {
            p.setHealth(1);
            health = 1;
            p.kill();
        }));
        rushed("killed", false);
        s.act("look", () -> DoorPart.onServer(p -> {
            Scene.fact("killed: the world is a hardcore one", p.serverLevel().getLevelData().isHardcore(), "");
            Scene.fact("killed: they live, with half a heart, and may go on playing", p.isAlive() && near(p.getHealth(), 1) && !p.isSpectator() && deathsOf(p) == deaths, p.getHealth() + ", " + deathsOf(p) + " deaths");
        }));
        s.act("look", () -> Scene.fact("killed: the key that was held in the castle doesn't lead them on", MC.options.keyUp.isDown() && MC.player.position().distanceTo(stood) < 0.05, MC.player.position() + " and " + stood));
        s.act("let go and press anew", () -> { holds = false; MC.options.keyUp.setDown(false); });
        s.ticks(3);
        s.act("press it", () -> holds = true);
        s.ticks(10);
        s.act("look", () -> {
            Scene.fact("control: pressed anew, it does", MC.player.position().distanceTo(stood) > 0.3, MC.player.position() + " and " + stood);
            Scene.fact("killed: no page of death was seen", !s.saw("DeathScreen"), MC.screen);
            holds = false;
            MC.options.keyUp.setDown(false);
            leads("as it was");
        });
        goOut("killed", false);
    }

    /** Nobody steers them: the ground goes, they fall, the picture in the door falls with them, and the fall is the blow. */
    private void fallen() {
        d.choose("fallen");
        d.ready("fallen");
        double[] apart = {0, 0, 0};
        s.act("take the ground away", () -> {
            s.clear();
            blow = 0;
            rushMs = -1;
            DoorPart.onServer(p -> {
                health = p.getHealth();
                deaths = deathsOf(p);
                stood = p.position();
                spawned(p);
                BlockPos at = p.blockPosition();
                p.serverLevel().setBlock(at.below(11), Blocks.STONE.defaultBlockState(), 3);
                for (int i = 1; i < 11; i++) p.serverLevel().setBlock(at.below(i), Blocks.AIR.defaultBlockState(), 3);
            });
        });
        s.until("they are at its bottom, or there", 10, () -> {
            Beyond.View v = door.view();
            if (!door.inCastle() || v == null) return !door.inCastle();
            apart[2] = Math.max(apart[2], v.player().yo - v.player().getY());
            DoorPart.onServer(p -> { apart[0] = Math.max(apart[0], p.position().distanceTo(v.player().position())); apart[1] = Math.max(apart[1], stood.y - v.player().getY()); });
            return false;
        });
        s.ticks(20);
        s.act("look", () -> {
            Scene.fact("fallen: who waits is carried, and the door follows them", apart[1] > 3 && apart[0] < 2, apart[1] + " blocks down in the door, " + apart[0] + " between game and server at most");
            Scene.fact("fallen: between two ticks the door knows where they were, so the picture can glide", apart[2] > 0.3, apart[2] + " blocks in one tick at most");
            DoorPart.onServer(p -> Scene.fact("fallen: the fall hurt them, and brought the player there", near(p.getY(), stood.y - 10) && p.getHealth() < health && p.isAlive() && deathsOf(p) == deaths, p.position() + " from " + stood + ", " + p.getHealth() + " of " + health));
        });
        goOut("fallen", true);
    }

    /** The blow falls in the tick in which the player decides for something else. */
    private void raced() {
        d.choose("raced");
        d.ready("raced");
        s.act("a blow, and another world is chosen in the same tick", () -> {
            strike(p -> p.hurt(p.damageSources().generic(), BLOW));
            door.choose(new Beyond.Save("other"));
            d.begins();
            Scene.fact("raced: what the player chose counts", door.inCastle() && door.state().stage() == Beyond.Stage.LOADING && door.state().choice() instanceof Beyond.Save c && c.folder().equals("other"), door.state());
        });
        d.ready("other");
        s.act("look at the first", () -> {
            float left = healthIn("raced");
            Scene.fact("raced: the world that was given up is closed with its player alive, hurt by the blow alone", door.inCastle() && near(left, health - BLOW), left + " of " + health);
        });
        // what the page for a new world does, and the end of the game: the world is closed within the call
        s.act("a blow that kills, and the world is given up in the same tick", () -> {
            strike(ServerPlayer::kill);
            call("Beside", "giveUpNow");
            float left = healthIn("other");
            Scene.fact("given up: it is closed at once with its player alive", door.inCastle() && door.view() == null && DoorPart.back() == null && near(left, 1), left);
        });
        s.ticks(20);
        // a mod takes the last heart without a blow, and no tick of theirs follows before they are saved
        d.choose("other");
        d.ready("other");
        s.act("the last heart goes without a blow, and the world is given up in the same tick", () -> {
            DoorPart.onServer(p -> {
                Object watched = DoorPart.field("Watch", null, "watched");
                DoorPart.set("Watch", "watched", null);
                p.setHealth(0);
                float without = p.saveWithoutId(new CompoundTag()).getFloat("Health");
                DoorPart.set("Watch", "watched", watched);
                float with = p.saveWithoutId(new CompoundTag()).getFloat("Health");
                Scene.fact("control: without the watch they would be saved dead", without == 0, without);
                Scene.fact("no blow: they are saved alive, with half a heart", near(with, 1) && p.isAlive(), with);
                p.setHealth(0);
            });
            call("Beside", "giveUpNow");
            float left = healthIn("other");
            Scene.fact("no blow: so they are in the closed world", door.inCastle() && DoorPart.back() == null && near(left, 1), left);
        });
        s.ticks(20);
        s.act("look", () -> Scene.fact("given up: the castle goes on", door.inCastle() && s.castle.state() == Castle.State.STANDS, s.castle.state()));
    }

    /** Escape while the world's last picture stands there. */
    private void escape() {
        d.choose("other");
        d.ready("other");
        s.act("a blow", () -> strike(p -> { p.setHealth(10); p.invulnerableTime = 0; p.hurt(p.damageSources().generic(), 1); }));
        s.until("they are there", 20, () -> !door.inCastle());
        s.until("the castle is closed behind them", 60, () -> DoorPart.field("Sessions", null, "front") == null && DoorPart.back() == null);
        s.ticks(40);
        leave("escape");
        s.until("the way back", 30, () -> MC.level == null && MC.screen != null);
        s.act("Escape", () -> { Scene.fact("escape: the world's picture stands there", here(), MC.screen); Scene.key(256); });
        s.until("the title", 30, () -> Scene.is("TitleScreen"));
        s.ticks(5);
        s.act("look", () -> {
            left = 0;
            Scene.fact("escape: the ordinary title, and neither picture nor land is left", !here() && DoorPart.field("Sessions", null, "front") == null && DoorPart.back() == null && MC.level == null, MC.screen);
            Scene.shot("wait-9-title");
            s.clear();
            s.button().onPress();
        });
        s.in("after the title");
        s.act("look", () -> Scene.fact("escape: the castle takes them in from there", door.inCastle() && door.noWay() == null, door.noWay()));
    }

    // ---------------------------------------------------------------- while they wait

    /** The player is in the world already, but its land isn't there: nothing at all may touch them. */
    private void tooEarly(String save) {
        boolean[] was = {false};
        s.until("its player is there, and the way is not open", 120, () -> {
            if (DoorPart.back() == null || !String.valueOf(DoorPart.field("Beside", null, "stage")).equals("JOINED")) return false;
            IntegratedServer server = (IntegratedServer) DoorPart.field("Session", DoorPart.back(), "server");
            if (server.getPlayerList().getPlayers().isEmpty() || DoorPart.field("Session", DoorPart.back(), "rest") == null) return false;
            DoorPart.onServer(p -> {
                health = p.getHealth();
                deaths = deathsOf(p);
                spawned(p);
                boolean hit = p.hurt(p.damageSources().generic(), BLOW);
                p.kill();
                Scene.fact(save + ", too early: neither a blow nor the end of the world harms them", !hit && near(p.getHealth(), health) && p.isAlive(), p.getHealth() + " of " + health);
                // the same blow with nobody to watch over them
                Object watched = DoorPart.field("Watch", null, "watched");
                DoorPart.set("Watch", "watched", null);
                hit = p.hurt(p.damageSources().generic(), 1);
                DoorPart.set("Watch", "watched", watched);
                Scene.fact("control: without the watch the same blow lands", hit && near(p.getHealth(), health - 1), p.getHealth() + " of " + health);
                p.invulnerableTime = 0;
                p.hurtTime = 0;
                p.setHealth(health);
                // as much as a pen full of animals gives them in a few seconds
                early = p.position();
                p.setDeltaMovement(3, 0, 3);
            });
            return was[0] = true;
        });
        s.act("still in the castle", () -> Scene.fact(save + ", too early: the player is still in the castle", was[0] && door.inCastle() && door.state().stage() == Beyond.Stage.LOADING, door.state()));
    }

    /** Seen or not, the world goes on, and the player in it grows older; only a page that stops the game stops it. */
    private void goesOn() {
        s.act("look", () -> DoorPart.onServer(p -> Scene.fact("waiting: what pushed them before the way was open doesn't fling them off", p.position().distanceTo(early) < 0.1 && p.getDeltaMovement().horizontalDistance() < 0.1, p.position() + " from " + early + ", " + p.getDeltaMovement())));
        s.act("turn the back to it", () -> { MC.player.setYRot(0); count(); });
        s.ticks(100);
        s.act("look", () -> {
            int[] n = since();
            Scene.fact("waiting: unseen, the world goes on, and they live in it", n[0] > 90 && n[0] < 115 && n[1] > 90, n[0] + " ticks of 100, and they " + n[1]);
            DoorPart.onServer(p -> Scene.fact("waiting: they stay where they were, and unhurt", p.position().distanceTo(stood) < 0.01 && near(p.getHealth(), health), p.position() + " from " + stood + ", " + p.getHealth()));
            MC.player.setYRot(180);
        });
        s.act("Escape", () -> Scene.key(256));
        s.ticks(5);
        s.act("count", () -> { Scene.fact("waiting: the castle's menu is open", Scene.onMenu(), MC.screen); count(); });
        s.ticks(40);
        s.act("look", () -> { int[] n = since(); Scene.fact("waiting: the menu stops it, as it would over there", n[0] == 0 && n[1] == 0, n[0] + " ticks of 40"); MC.screen.onClose(); });
        s.ticks(20);
        s.act("look", () -> { int[] n = since(); Scene.fact("waiting: with the menu closed it goes on", n[0] > 10, n[0] + " ticks of 20"); });
        // the protection after coming in is over
        s.ticks(60);
    }

    private void count() {
        DoorPart.onServer(p -> { ticks = p.server.getTickCount(); age = p.tickCount; stood = p.position(); health = p.getHealth(); });
    }

    private int[] since() {
        int[] n = {0, 0};
        DoorPart.onServer(p -> { n[0] = p.server.getTickCount() - ticks; n[1] = p.tickCount - age; });
        return n;
    }

    // ---------------------------------------------------------------- the blow, and the rush

    /** And at once another that would kill: the first has to be enough. */
    private void strike(Consumer<ServerPlayer> how) {
        s.clear();
        rushMs = -1;
        DoorPart.onServer(p -> {
            health = p.getHealth();
            deaths = deathsOf(p);
            stood = p.position();
            spawned(p);
            p.invulnerableTime = 0;
            how.accept(p);
            blow = System.nanoTime();
            float after = p.getHealth();
            p.invulnerableTime = 0;
            boolean again = p.hurt(p.damageSources().generic(), 1000);
            p.kill();
            Scene.fact("the blow is the only one until they are there", !again && p.isAlive() && near(p.getHealth(), after) && String.valueOf(get(DoorPart.field("Session", DoorPart.back(), "vigil"), "state")).equals("STRUCK"), after + " and then " + p.getHealth());
        });
    }

    private void rushed(String save, boolean led) {
        s.until("the player is there: " + save, 20, () -> !door.inCastle());
        s.ticks(10);
        s.act("look", () -> {
            Scene.line("rush", "save", save, "ms", rushMs);
            Scene.fact(save + ": the blow brought them into the world, with no page open", MC.level != null && MC.screen == null && MC.getSingleplayerServer() != null, MC.screen);
            Scene.fact(save + ": within a second", rushMs >= 0 && rushMs < 1000, rushMs + " ms" + (led ? "" : ", with nobody to lead them"));
            Vec3 here = MC.player.position();
            DoorPart.onServer(p -> Scene.fact(save + ": they stand where they stood, for game and server", here.distanceTo(stood) < 0.05 && p.position().distanceTo(here) < 0.05, here + ", " + p.position() + ", before " + stood));
            Scene.shot("wait-2-there-" + save);
        });
        s.until("the castle is closed behind them", 60, () -> DoorPart.field("Sessions", null, "front") == null && DoorPart.back() == null);
    }

    /** Null: the door's own way to do without. */
    private Consumer<Runnable> leader;
    @SuppressWarnings("unchecked")
    private void leads(String as) {
        if (leader == null) leader = (Consumer<Runnable>) DoorPart.field("Choosing", null, "leads");
        DoorPart.set("Choosing", "leads", as == null ? (Consumer<Runnable>) Runnable::run : leader);
    }

    /** The first seconds after joining the game itself protects them. */
    private static void spawned(ServerPlayer p) {
        try {
            Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            f.setAccessible(true);
            f.setInt(p, 0);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    private static int deathsOf(ServerPlayer p) { return p.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS)); }
    private static boolean near(double a, double b) { return Math.abs(a - b) < 0.01; }

    // ---------------------------------------------------------------- the way out

    /** Right before the button of the menu is pressed. */
    void begin(String save) {
        goes = walks = fades = 0;
        stills = shots = 0;
        still = null;
        drifted = 0;
        landSeen = false;
        out = save;
        left = System.nanoTime();
    }

    private void leave(String save) {
        s.act("leave " + save, () -> {
            s.clear();
            begin(save);
            DoorPart.byTheMenu();
        });
    }

    /** @param stays whether the land behind the door is given its time, or the next world is chosen at once */
    private void goOut(String save, boolean stays) {
        leave(save);
        seen(save, stays);
    }

    /** What the player saw on the way, and in the door afterwards. @param stays as above */
    void seen(String save, boolean stays) {
        s.until("in the hall, from " + save, 60, () -> walks != 0);
        s.act("look", () -> {
            Scene.line("out", "save", save, "goesMs", (goes - left) / 1_000_000, "walksMs", (walks - left) / 1_000_000, "pictures", stills);
            Scene.fact(save + ", the way out: the world's last picture stood still until the hall was there", stills > 3 && goes != 0 && drifted < 4, stills + " pictures, " + Math.round(drifted * 10) / 10.0 + " apart at most");
            Scene.fact(save + ", the way out: no page of death or of a lost connection was seen", !s.saw("DeathScreen") && !s.saw("DisconnectedScreen"), "");
            Scene.fact(save + ", the way out: its land lay behind the door", landSeen, "");
            Scene.fact(save + ", the way out: back within 5 s", (walks - left) / 1_000_000 < 5000, (walks - left) / 1_000_000 + " ms");
            left = 0;
            Scene.fact(save + ", the way out: the land still stands behind the door, and nobody is told to step through", door.left() == Beyond.Left.OPEN && door.view() != null && door.view().still() && door.state().line().getString().isEmpty(), door.left() + ", " + door.state());
            Scene.shot("wait-5-stands-" + save);
        });
        if (!stays) return;
        s.ticks(30);
        s.act("a picture a while later", () -> Scene.shot("wait-6-still-stands-" + save));
        s.until("the land fades", 10, () -> fades != 0);
        s.act("how long it stood", () -> { long ms = (fades - walks) / 1_000_000; Scene.fact(save + ", the way out: it stands for 3 s", ms > 2900 && ms < 3900, ms + " ms"); });
        s.ticks(8);
        s.act("a picture while it fades", () -> { Scene.fact(save + ", the way out: then it fades", door.left() == Beyond.Left.FADES, door.left()); Scene.shot("wait-7-fades-" + save); });
        s.until("the land is gone", 10, () -> DoorPart.back() == null);
        s.act("how long", () -> { long ms = (System.nanoTime() - walks) / 1_000_000; Scene.fact(save + ", the way out: it was gone by itself, 4 s after they could walk", ms > 3700 && ms < 4900, ms + " ms"); });
        s.ticks(5);
        s.act("look", () -> Scene.fact(save + ", the way out: then it is gone, nothing holds it any more, and the castle is as it was", !here() && DoorPart.field("Leaving", null, "last") == null && DoorPart.back() == null && door.view() == null && door.state().stage() == Beyond.Stage.NOTHING && door.inCastle() && door.noWay() == null && s.castle.state() == Castle.State.STANDS, door.state()));
    }

    /** After each picture on the way out, as the player has it before their eyes. */
    private void onTheWayOut() {
        double[] now = spots();
        boolean here = here(), melts = here && (Long) get(picture(), "melting") != 0;
        if (here && !melts) {
            if (still == null) still = now;
            drifted = Math.max(drifted, apart(still, now));
            if (++stills == 20) Scene.shot("wait-3-saving-" + out);
        } else if (still != null) {
            if (goes == 0) goes = System.nanoTime();
            if (door.view() != null && door.inCastle()) landSeen = true;
            double since = (System.nanoTime() - goes) / 1e9;
            if (shots < 6 && since > shots * 0.25) Scene.shot("wait-4-back-" + out + "-" + shots++);
            if (door.inCastle() && MC.screen == null && (Long) DoorPart.field("Leaving", null, "hall") != 0) walks = System.nanoTime();
        }
    }

    private static Object picture() { return DoorPart.field("Leaving", null, "picture"); }
    private static boolean here() { return (Boolean) get(picture(), "here"); }

    private static double[] spots() {
        double[] d = new double[32 * 16];
        try (NativeImage i = Screenshot.takeScreenshot(MC.getMainRenderTarget())) {
            // without the foot, where the words come
            for (int y = 0; y < 16; y++) for (int x = 0; x < 32; x++) {
                int c = i.getPixelRGBA((2 * x + 1) * i.getWidth() / 64, (2 * y + 1) * i.getHeight() * 9 / 320);
                d[y * 32 + x] = ((c & 255) + (c >> 8 & 255) + (c >> 16 & 255)) / 3.0;
            }
        }
        return d;
    }

    private static double apart(double[] a, double[] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) sum += Math.abs(a[i] - b[i]);
        return sum / a.length;
    }

    // ---------------------------------------------------------------- saves

    private static void hardcore(String save) {
        Path p = Path.of("saves", save, "level.dat");
        try {
            CompoundTag t = NbtIo.readCompressed(p, NbtAccounter.unlimitedHeap());
            t.getCompound("Data").putBoolean("hardcore", true);
            NbtIo.writeCompressed(t, p);
        } catch (IOException x) { throw new IllegalStateException(x); }
    }

    private static float healthIn(String save) {
        try { return NbtIo.readCompressed(Path.of("saves", save, "level.dat"), NbtAccounter.unlimitedHeap()).getCompound("Data").getCompound("Player").getFloat("Health"); } catch (IOException x) { throw new IllegalStateException(x); }
    }

    private static Object get(Object o, String name) {
        try {
            Field f = o.getClass().getDeclaredField(name);
            f.setAccessible(true);
            return f.get(o);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    private static void call(String c, String name) {
        try { Class.forName(DOOR + c).getMethod(name).invoke(null); } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }
}
