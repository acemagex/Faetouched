package wicketlook;

import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.start.Castle;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * The castle's door stands in the world that the player came into, and they walk back through it. The world goes on without them,
 * mods still know it as the player's, and a second step leads into it again. Its other half draws the door and decides where
 * somebody has gone through; here both steps are asked for directly, so that nothing but this half can fail.
 */
final class BackPart {
    private static final Minecraft MC = Minecraft.getInstance();

    private final Scene s;
    private final DoorPart d;
    private final Beyond door;

    /** What other mods are told: joined, left, another body, a land of the game's own side gone. */
    private int in, out, clones, unloads;
    private boolean goesIn, goesBack;
    private ClientLevel world, castle;
    private int ticks, age, deaths;
    private Vec3 stood;
    private float health;

    BackPart(Scene s, DoorPart d) {
        this.s = s;
        this.d = d;
        door = d.door;
    }

    private void listen() {
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn e) -> in++);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> out++);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.Clone e) -> clones++);
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload e) -> { if (e.getLevel() instanceof ClientLevel) unloads++; });
        // between two pictures, as the doorway does it
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> {
            if (goesIn) {
                goesIn = false;
                door.cross((here, there) -> { there.setYRot(here.getYRot()); there.setXRot(here.getXRot()); there.input = here.input; });
            } else if (goesBack) {
                goesBack = false;
                castle = door.castle() == null ? null : door.castle().level();
                door.goBack((here, there) -> { there.setYRot(here.getYRot()); there.setXRot(here.getXRot()); there.input = here.input; });
                Scene.fact("walked back: within the call the castle is in front, and the world lies behind its door without a break", door.inCastle() && door.state().stage() == Beyond.Stage.READY && door.view() != null && !door.view().still() && door.view().level() == world && MC.level == castle, door.state() + ", " + door.view());
            }
        });
    }

    void play() {
        s.first();
        s.act("listen", this::listen);
        d.copies = List.of("back", "hurtaway", "diedaway", "other", "menu");
        d.source();
        s.lend();
        s.in("before the door");
        s.act("the castle may sleep", () -> Scene.keep("ALWAYS"));
        s.section++;
        twice();
        s.section++;
        hurtAway();
        s.section++;
        diedAway();
        s.section++;
        another();
        s.section++;
        byTheMenu();
    }

    // ---------------------------------------------------------------- the parts

    private void twice() {
        enter("back");
        s.act("look", () -> {
            List<Beyond.Standing> all = door.standing(1);
            Scene.fact("in the world: the castle's door stands there, and it is the player's own", all.size() == 1 && all.get(0).own() && !all.get(0).goes() && all.get(0).sill().distanceTo(MC.player.position()) < 0.1, all);
            Scene.fact("in the world: the castle lives behind it", door.castle() != null && door.castle().level() != MC.level && !door.inCastle() && s.castle.state() == Castle.State.STANDS && !s.castle.rests(), s.castle.state());
            Scene.fact("in the world: mods have left the castle and joined the world, once each", in == 1 && out == 1 && clones == 0, in + " in, " + out + " out, " + clones + " bodies");
            Scene.shot("back-1-world");
        });
        asked("in the world");
        s.ticks(60);
        s.act("look", () -> Scene.fact("in the world: the door goes on standing while its owner is near", door.standing(1).size() == 1 && door.mayGoBack(), door.standing(1)));
        back("back");
        s.act("count", this::count);
        asked("in the castle");
        s.ticks(60);
        s.act("look", () -> {
            int[] n = since();
            Scene.fact("in the castle: the world goes on, and they live in it", n[0] > 50 && n[0] < 70 && n[1] > 50, n[0] + " ticks of 60, and they " + n[1]);
            DoorPart.onServer(p -> Scene.fact("in the castle: they stay where they were, and unhurt", p.position().distanceTo(stood) < 0.01 && p.getHealth() == health, p.position() + " from " + stood + ", " + p.getHealth()));
            Scene.fact("in the castle: the player walks there and not in the world", MC.player.level() == castle && MC.screen == null && door.standing(1).isEmpty(), MC.player.level());
            Scene.shot("back-2-castle");
        });
        s.act("the castle's land, asked by a mod's own thread", Glance::afterTheWayBack);
        s.act("Escape", () -> Scene.key(256));
        s.ticks(5);
        s.act("count", () -> { Scene.fact("in the castle: its own menu opens", Scene.onMenu(), MC.screen); count(); });
        s.ticks(30);
        s.act("look", () -> { int[] n = since(); Scene.fact("in the castle: the menu stops the world", n[0] == 0, n[0] + " ticks of 30"); MC.screen.onClose(); });
        s.ticks(20);
        again("back");
        s.ticks(20);
        s.act("look", () -> {
            Scene.fact("once more: mods heard of another body, and of no farewell", in == 1 && out == 1 && clones == 2 && unloads == 1, in + " in, " + out + " out, " + clones + " bodies, " + unloads + " lands gone");
            Scene.fact("once more: it is the land it was, and the door stands there anew", MC.level == world && door.standing(1).size() == 1 && door.castle() != null, door.standing(1));
            Scene.shot("back-3-world");
        });
        s.act("go away from it", () -> DoorPart.onServer(p -> {
            Beyond.Standing door = this.door.standing(1).get(0);
            double yaw = Math.toRadians(door.yaw());
            stood = p.position();
            p.teleportTo(stood.x - Math.sin(yaw) * 2.6, stood.y, stood.z + Math.cos(yaw) * 2.6);
        }));
        s.until("the door goes", 5, () -> !door.standing(1).isEmpty() && door.standing(1).get(0).goes());
        s.act("look", () -> Scene.fact("gone away: nobody goes back any more", !door.mayGoBack() && door.castle() == null && !door.inCastle(), door.standing(1)));
        s.until("the castle is closed behind them", 20, BackPart::alone);
        s.ticks(70);
        s.act("look", () -> Scene.fact("gone away: the door is no more, and the castle sleeps", door.standing(1).isEmpty() && s.castle.rests() && s.castle.state() == Castle.State.STANDS, door.standing(1) + ", " + s.castle.state()));
        d.playedIn("back");
        leave("back");
    }

    /** A blow that doesn't kill, while they are back in the castle. */
    private void hurtAway() {
        enter("hurtaway");
        back("hurtaway");
        // the protection after coming in is over
        s.ticks(80);
        blow(4);
        s.act("look", () -> DoorPart.onServer(p -> Scene.fact("hurt: it cost what it costs, and they live", p.isAlive() && Math.abs(p.getHealth() - health + 4) < 0.01 && deathsOf(p) == deaths, p.getHealth() + " of " + health)));
        s.act("look", () -> Scene.fact("hurt: no page is open", MC.screen == null, MC.screen));
        d.leavesTheDoor();
        leave("hurtaway");
    }

    /** One that does: they have been there once, so it is a death like any other, and they see it. */
    private void diedAway() {
        enter("diedaway");
        back("diedaway");
        s.ticks(80);
        blow(1000);
        s.until("the page of death", 10, () -> Scene.is("DeathScreen"));
        s.ticks(2);
        s.act("look", () -> {
            DoorPart.onServer(p -> Scene.fact("killed: they are dead over there, once", p.isDeadOrDying() && deathsOf(p) == deaths + 1, p.getHealth() + ", " + deathsOf(p) + " deaths"));
            Scene.fact("killed: the door goes with them", !door.mayGoBack() && door.castle() == null, door.standing(1));
            Scene.shot("back-4-dead");
        });
        s.until("the castle is closed behind them", 20, BackPart::alone);
        s.act("come back to life", () -> MC.player.respawn());
        s.until("they live", 20, () -> MC.player != null && MC.player.isAlive() && MC.screen == null);
        s.ticks(40);
        s.act("look", () -> DoorPart.onServer(p -> Scene.fact("killed: they come back to life as ever", p.isAlive() && MC.player.isAlive(), p.getHealth())));
        leave("diedaway");
    }

    /** Back in the castle they choose another world: now mods take leave of the first. */
    private void another() {
        enter("other");
        back("other");
        s.ticks(20);
        int[] was = new int[3];
        s.act("another world is chosen", () -> {
            was[0] = in;
            was[1] = out;
            was[2] = unloads;
            door.choose(new Beyond.Save("menu"));
            d.begins();
        });
        s.ticks(2);
        s.act("look", () -> Scene.fact("another: mods have left the world, and are in the castle", out == was[1] + 1 && in == was[0] + 1 && unloads == was[2] + 1 && DoorPart.field("Sessions", null, "known") == DoorPart.field("Sessions", null, "front"), (in - was[0]) + " in, " + (out - was[1]) + " out, " + (unloads - was[2]) + " lands gone"));
        d.ready("menu");
        d.written("other");
        // what three threads put on the game's list: the world's network, the castle's network and the world's server
        boolean[] ran = new boolean[3];
        s.act("three tasks while it waits", () -> posted(ran));
        // not three ticks: after a long picture the game makes up for ten of them in one go, and the list comes before them
        int[] ticks = {0};
        s.until("the list has had its turn", 5, () -> ran[0] && ran[1] && ran[2] || ++ticks[0] > 40);
        s.act("look", () -> { Scene.fact("control: while a world waits, what its line, the castle's line and its server put on the list all run", ran[0] && ran[1] && ran[2], List.of(ran[0], ran[1], ran[2])); java.util.Arrays.fill(ran, false); });
        s.act("given up, with the same three on the list", () -> { posted(ran); door.cancel(); });
        s.until("it is closed", 60, () -> DoorPart.back() == null);
        s.act("look", () -> Scene.fact("given up: what was read from its line is not run any more, and the castle's and its server's is", !ran[0] && ran[1] && ran[2], List.of(ran[0], ran[1], ran[2])));
        s.act("look", () -> Scene.fact("another: the castle goes on", door.inCastle() && s.castle.state() == Castle.State.STANDS && door.noWay() == null, s.castle.state()));
    }

    /** Right after the step the player leaves the world by its menu, with the castle still behind them. */
    private void byTheMenu() {
        enter("menu");
        leave("menu");
        s.act("look", () -> Scene.fact("by the menu: the castle has them back", door.inCastle() && door.noWay() == null && DoorPart.field("Sessions", null, "known") == DoorPart.field("Sessions", null, "front"), door.noWay()));
    }

    /** One task each on the game's list, as the threads that do so in the game. They lie there when this returns. */
    private static void posted(boolean[] ran) {
        Object world = DoorPart.back(), castle = DoorPart.field("Sessions", null, "front");
        try {
            Method reading = Class.forName("dev.acemagex.wicket.client.door.Sessions").getDeclaredMethod("reading", Class.forName("dev.acemagex.wicket.client.door.Session"));
            reading.setAccessible(true);
            Throwable[] failed = {null};
            Thread net = new Thread(() -> {
                try {
                    reading.invoke(null, world);
                    MC.execute(() -> ran[0] = true);
                    reading.invoke(null, castle);
                    MC.execute(() -> ran[1] = true);
                } catch (ReflectiveOperationException x) { failed[0] = x; }
            }, "a network thread of the trial");
            net.start();
            net.join(5000);
            if (failed[0] != null || net.isAlive()) throw new IllegalStateException("the trial's thread put nothing on the list", failed[0]);
            net.minecraft.server.MinecraftServer server = (net.minecraft.server.MinecraftServer) DoorPart.field("Session", world, "server");
            server.submit(() -> { MC.execute(() -> ran[2] = true); }).get(10, java.util.concurrent.TimeUnit.SECONDS);
        } catch (ReflectiveOperationException | InterruptedException | java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException x) { throw new IllegalStateException(x); }
    }

    // ---------------------------------------------------------------- the steps

    private static boolean alone() { return DoorPart.field("Sessions", null, "front") == null && DoorPart.back() == null; }

    private void enter(String save) {
        d.choose(save);
        d.ready(save);
        s.act("through the door: " + save, () -> { s.clear(); in = out = clones = unloads = 0; world = door.view().level(); goesIn = true; });
        s.until("they may walk back: " + save, 60, () -> !door.inCastle() && door.mayGoBack());
        s.ticks(5);
    }

    private void back(String save) {
        s.act("walk back: " + save, () -> { s.clear(); clones = 0; goesBack = true; });
        s.until("in the castle: " + save, 5, door::inCastle);
        s.ticks(5);
        s.act("look", () -> Scene.fact(save + ", walked back: mods heard of another body, and of no farewell", clones == 1 && out == 1 && in == 1 && unloads == 1, in + " in, " + out + " out, " + clones + " bodies, " + unloads + " lands gone"));
    }

    private void again(String save) {
        s.act("through the door once more: " + save, () -> { s.clear(); Scene.fact(save + ": the way is open", door.state().stage() == Beyond.Stage.READY, door.state()); goesIn = true; });
        s.until("in the world: " + save, 5, () -> !door.inCastle() && door.mayGoBack());
    }

    /** What a thread of another mod gets that has taken the castle's land for the player's. */
    private void asked(String where) {
        s.act("another thread asks the castle's land", () -> {
            ClientLevel c = door.inCastle() ? MC.level : door.castle().level();
            boolean[] same = CompletableFuture.supplyAsync(() -> new boolean[] {c.registryAccess() == world.registryAccess(), c.getRecipeManager() == world.getRecipeManager(), c.enabledFeatures() == world.enabledFeatures()}).join();
            Scene.fact(where + ": another mod's thread that asks the castle's land is answered by the world's", same[0] && same[1] && same[2], same[0] + ", " + same[1] + ", " + same[2]);
            Scene.fact("control: the game's own thread is answered by the castle's", c.registryAccess() != world.registryAccess() && c.getRecipeManager() != world.getRecipeManager(), "");
        });
    }

    private void blow(float much) {
        long[] at = {0, 0};
        s.act("a blow of " + much, () -> DoorPart.onServer(p -> {
            s.clear();
            health = p.getHealth();
            deaths = deathsOf(p);
            p.invulnerableTime = 0;
            at[0] = System.nanoTime();
            Scene.fact("a blow of " + much + " lands while they are in the castle", p.hurt(p.damageSources().generic(), much), p.getHealth() + " of " + health);
        }));
        s.until("they are there", 10, () -> !door.inCastle());
        s.act("look", () -> { at[1] = (System.nanoTime() - at[0]) / 1_000_000; Scene.fact("a blow of " + much + " brings them there within a second", at[1] < 1000, at[1] + " ms"); });
        s.ticks(10);
    }

    private void leave(String save) {
        s.act("leave " + save, () -> { s.clear(); DoorPart.byTheMenu(); });
        s.until("back in the castle from " + save, 60, () -> door.inCastle() && MC.screen == null && door.left() != Beyond.Left.NO);
        d.written(save);
        s.until("nothing is left behind the door", 20, () -> DoorPart.back() == null);
    }

    private void count() {
        DoorPart.onServer(p -> { ticks = p.server.getTickCount(); age = p.tickCount; stood = p.position(); health = p.getHealth(); });
    }

    private int[] since() {
        int[] n = {0, 0};
        DoorPart.onServer(p -> { n[0] = p.server.getTickCount() - ticks; n[1] = p.tickCount - age; });
        return n;
    }

    private static int deathsOf(ServerPlayer p) { return p.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS)); }

    /** Lets the castle go at once, for the parts that are about something else: nobody has to walk two blocks, which a save would show. */
    static void letGo() {
        try {
            if (!"BEHIND".equals(String.valueOf(DoorPart.field("Beside", null, "stage")))) return;
            Method m = Class.forName("dev.acemagex.wicket.client.door.Beside").getDeclaredMethod("letTheCastleGo", String.class);
            m.setAccessible(true);
            m.invoke(null, "the trial has seen enough of it");
        } catch (InvocationTargetException x) { throw new IllegalStateException(x.getCause()); } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }
}
