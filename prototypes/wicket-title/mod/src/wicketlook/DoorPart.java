package wicketlook;

import com.mojang.brigadier.CommandDispatcher;
import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.start.Castle;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.SignableCommand;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.DirectoryLock;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.ClientCommandHandler;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeConfig;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * The door, played: copies of one world are opened as always, and beside the castle, given up, changed for another, and with
 * too little memory. What each opening left behind is written down (Digest), and saves.js lays them beside one another.
 */
final class DoorPart {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final String DOOR = "dev.acemagex.wicket.client.door.";
    private static final String EMI = "dev.emi.emi.runtime.EmiReloadManager";
    List<String> copies = List.of("normal1", "normal2", "normal3", "door", "givenup", "switched", "again", "short", "late", "own");
    /** So long is every world played, in ticks. */
    private static final int PLAYED = 100;
    /** So long the land in the door has to be built anew, in ticks. */
    private static final int BUILT = 160;
    private static final String IRIS = "net.irisshaders.iris.api.v0.IrisApi", ASTAGES = "com.alessandro.astages.AStages";

    private final Scene s;
    private final boolean own;
    private final Halves halves;
    private final WaitPart wayOut;
    /** Whether the next way out is looked at picture by picture. */
    private boolean watched;
    /** The world "door" is chosen on the wheel beside it, the others by a call. */
    private final WheelRow wheel;
    final Beyond door = (Beyond) field("Choosing", null, "IT");
    /** The other half stands in the room: the player can walk through. */
    private static final String HEDDLE = "dev.acemagex.heddle.client.HeddleClient";
    private final boolean doorway = there("dev.acemagex.wicket.client.doorway.Doorstep");
    private boolean crossNow, backNow;
    /** The commands that the chat knows after the first ordinary opening. */
    private Set<String> asAlways;
    /** Servers that a mod only draws with: begun, and ended. */
    private volatile int standIns, standInsGone;
    private ClientLevel beyond;
    private Glance glance;
    private double furthest;
    /** How bright the open doorway was, of 255. */
    private double shown = -1;
    /** The player's level in the world that was copied, -1 if this start didn't copy one. */
    private int level = -1;
    private String wrong = "";
    /** The way back: when they left, when the castle was there under their feet, and when they could walk in it. */
    private long leftAt, thereAt, walksAt;

    DoorPart(Scene s, boolean own) {
        this.s = s;
        this.own = own;
        halves = new Halves(s, this);
        wayOut = new WaitPart(s, this);
        wheel = new WheelRow(s, this, door);
        if (!doorway) set("Beside", "open", true);
        // every picture that kept the player waiting, for run.js to lay beside the crossings
        long[] last = {0, 0};
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> {
            long now = System.nanoTime(), ms = (now - last[0] - (Scene.ownTime - last[1])) / 1_000_000;
            last[1] = Scene.ownTime;
            if (last[0] != 0 && ms > 100) Scene.line("slow", "ms", ms);
            last[0] = now;
        });
        // the castle is there long before its player can walk: an unseen look and a flight come between, and a clock that stops at the first is too kind
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> {
            if (leftAt == 0 || MC.level == null || MC.player == null || !door.inCastle()) return;
            if (thereAt == 0 && !MC.level.getBlockState(MC.player.blockPosition().below()).isAir()) thereAt = System.nanoTime();
            // a page that opens after all, and be it for one picture, starts this anew
            if (thereAt == 0 || MC.screen != null) walksAt = 0;
            else if (walksAt == 0) walksAt = System.nanoTime();
        });
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> { if (!(e.getServer() instanceof IntegratedServer)) standIns++; });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> { if (!(e.getServer() instanceof IntegratedServer)) standInsGone++; });
        // as the doorway does it: between two pictures
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> {
            if (backNow) {
                backNow = false;
                door.goBack((world, castle) -> { castle.setYRot(world.getYRot()); castle.setXRot(world.getXRot()); });
            }
            if (!crossNow) return;
            crossNow = false;
            door.cross((castle, world) -> { world.setYRot(castle.getYRot()); world.setXRot(castle.getXRot()); });
        });
    }

    /** all: false ends it after the first way back, as far as a start without some fix is compared (run.js, --without). */
    void play(boolean all) {
        s.first();
        if (own) {
            s.in("with the player's own settings");
            halves.castleAtFirst();
            through("own", true);
            return;
        }
        s.act("the door", () -> Scene.fact("the door: its hooks are in, and it is open", (Boolean) field("Beside", null, "open") && hooks(), ""));
        ServersPart servers = all && !Scene.PACK && WheelRow.there() ? new ServersPart(s, this) : null;
        if (servers != null) servers.onThePage();
        source();
        ordinary("normal1", true);
        ordinary("normal2", false);
        if (Scene.ACCEPT) { s.act("to the page again", () -> s.button().onPress()); s.until("the page", 60, Scene::onTerms); s.accept(); } else s.lend();
        s.in("before the door");
        halves.castleAtFirst();
        if (servers != null) servers.atTheWheel();
        s.section++;
        through("door", true);
        if (!all) return;
        s.section++;
        givenUp();
        s.section++;
        changedForAnother();
        s.section++;
        tooLittle();
        s.section++;
        if (there(ASTAGES)) stopwatchLeft();
        tooLittleLater();
        s.section++;
        s.act("without the castle", () -> { Scene.config("CASTLE", false); s.castle.end(); MC.level.disconnect(); MC.disconnect(); Scene.title(); });
        s.until("the title", 60, () -> MC.level == null && Scene.is("TitleScreen"));
        s.ticks(20);
        ordinary("normal3", false);
        // other mods of the pack keep some after ordinary openings too
        if (!there(EMI)) s.act("what the game still holds", () -> Scene.fact("with nothing open any more, the game has let go of every world and of the castle", Digest.lands == 0, Digest.lands + " lands; " + Digest.dumpedIfAny()));
        if (there(ASTAGES)) s.act("look at the stopwatch", () -> Scene.fact("control: AStages' stopwatch ran all the while", stopwatch().isRunning(), stopwatch()));
    }

    /**
     * One world through the door and back, and none opened as always before it: each of those leaves 120 to 200 MB behind, which a player's
     * evening hasn't. So nothing here is held against an ordinary opening. For what the door costs in memory.
     */
    void straight() {
        s.first();
        copies();
        s.lend();
        s.in("before the door");
        halves.castleAtFirst();
        through("door", true);
    }

    /** Wicket's own castle from the yes on, and one world through its door and back, as on a player's first evening. Nothing is lent. */
    void start() {
        s.first();
        s.act("a copy of the world", () -> copy(Path.of("saves/source"), Path.of("saves", "own")));
        s.accept();
        s.in("in a castle of its own");
        s.act("a picture of the hall", () -> { Scene.line("inside"); Scene.shot("own-castle"); });
        halves.castleAtFirst();
        through("own", true);
    }

    /** The menu for a new world in the wheel's place, and a world made in it. */
    void menu() {
        s.first();
        s.lend();
        s.in("before the door");
        halves.castleAtFirst();
        s.act("the castle may sleep", () -> Scene.keep("ALWAYS"));
        new MenuPart(s, this, wheel, door).play();
        halves.castleStill("back from the new world");
    }

    /** What World Preview's maps leave in memory. */
    void maps() {
        s.first();
        s.lend();
        s.in("before the door");
        new MenuPart(s, this, wheel, door).maps();
    }

    /** The next start: the castle begins by itself, and sleeps behind a world when the game is killed (Scene, run.js). */
    void asleep() {
        s.first();
        s.in("at the second start");
        s.act("the castle may sleep", () -> Scene.keep("ALWAYS"));
        choose("own");
        ready("own");
        s.ticks(60);
        cross("own", false);
        leavesTheDoor();
        s.ticks(200);
        s.act("the castle", () -> Scene.fact("asleep: the castle sleeps behind the world", !s.ended() && s.castle.rests() && s.castle.state() == Castle.State.STANDS, s.castle.state()));
    }

    // ---------------------------------------------------------------- the parts

    /** Chosen, waited for, looked at, gone through, played in, left, and in the castle again. */
    private void through(String save, boolean walks) {
        s.act("the castle may sleep", () -> Scene.keep("ALWAYS"));
        choose(save);
        ready(save);
        if (onTheWheel(save)) wheel.ready(save);
        s.act("what was seen", () -> Scene.fact(save + ": none of the game's pages lay over the castle", !s.saw("GenericMessageScreen"), MC.screen));
        s.act("look", () -> {
            Beyond.View v = door.view();
            Scene.fact(save + ": the world is there beside the castle, with the player in it", v != null && v.level() != MC.level && v.player() != MC.player && door.inCastle(), v);
            beyond = v == null ? null : v.level();
            boolean[] in = {false};
            door.lookInto(() -> in[0] = MC.level == beyond && MC.player == v.player());
            Scene.fact(save + ": looking into it shows it, and the castle is back afterwards", in[0] && MC.level != beyond && door.inCastle(), "");
            Scene.fact(save + ": the save counts as taken", locked(save), "");
            var all = MC.getLevelSource().loadLevelSummaries(MC.getLevelSource().findLevelCandidates()).join();
            Scene.fact(save + ": the game's list of worlds still holds it", all.stream().anyMatch(x -> x.getLevelId().equals(save) && x.isLocked()), all.size() + " worlds");
        });
        // it opens in a whirl of gold first
        s.ticks(100);
        s.act("a picture of the open door", () -> { shown = Scene.light(); Scene.shot("door-" + save + "-ready"); });
        if (save.equals("door")) waits();
        if (save.equals("door")) {
            s.act("a thread that reads the game's world", () -> glance = new Glance(MC.level, () -> true));
            s.ticks(20);
            s.act("look", () -> Scene.fact("control: while a world waits, such a thread finds it too, for a moment in every tick", glance.end().sawAnother(), glance));
        }
        if (save.equals("door") && there(HEDDLE)) known();
        cross(save, walks);
        if (save.equals("door") && there(HEDDLE)) stillKnown();
        int[] played = {0};
        s.act("just after", () -> Scene.fact(save + ": through the door, in the world that was seen in it", MC.level == beyond && !door.inCastle() && door.state().stage() == Beyond.Stage.NOTHING && door.view() == null, MC.screen));
        s.act("such a thread, from the castle's end on", () -> { Object world = field("Sessions", null, "front"); glance = new Glance(beyond, () -> field("Sessions", null, "front") == world); BackPart.letGo(); });
        leavesTheDoor();
        s.act("that thread", () -> Scene.fact(save + ": while the castle was closed, it found the player's own world and nothing else", glance.end().alwaysTheirs(), glance));
        s.act("and it is over", () -> glance = null);
        s.act("the castle", () -> Scene.fact(save + ": the castle is kept behind them", !s.ended() && s.castle.rests() && s.castle.state() == Castle.State.STANDS, s.castle.state()));
        s.ticks(20);
        s.act("a picture", () -> Scene.shot("door-" + save + "-through"));
        if (own) s.ticks(1200);
        playedIn(save);
        s.act("Escape in it", () -> Scene.key(256));
        s.ticks(5);
        s.act("look", () -> { Scene.fact(save + ": Escape opens the world's own menu", MC.level != null && MC.screen != null && !Scene.onMenu(), MC.screen); MC.setScreen(null); });
        s.ticks(5);
        s.act("look at the way out", () -> { wayOut.watch(); watched = true; });
        s.act("time", () -> { thereAt = walksAt = 0; leftAt = System.nanoTime(); });
        goOut(save, false);
        s.standsIn("after " + save);
        s.act("time", () -> {
            Scene.fact(save + ": the same castle let them in again", !s.ended() && !s.castle.rests() && s.castle.state() == Castle.State.STANDS, s.castle.state());
            Scene.keep("NEVER");
        });
        s.flown("after " + save);
        s.act("time", () -> {
            Scene.fact(save + ": the way back was timed until the player could walk", leftAt != 0 && thereAt >= leftAt && walksAt >= thereAt, "");
            Scene.line("back", "save", save, "ms", (walksAt - leftAt) / 1_000_000, "castleMs", (thereAt - leftAt) / 1_000_000);
            leftAt = 0;
        });
        wayOut.seen(save, true);
        // not on the way: it takes a second or two, and would be counted among it
        written(save);
        halves.castleStill("back from " + save);
    }

    /** Nothing the player does in the castle reaches the world, and nothing there reaches the one who waits. */
    private void waits() {
        float[] health = new float[1];
        double[][] at = new double[1][];
        int[] tick = new int[1];
        s.act("jump and strike in the castle", () -> {
            onServer(p -> { health[0] = p.getHealth(); at[0] = new double[] {p.getX(), p.getY(), p.getZ()}; tick[0] = p.server.getTickCount(); });
            MC.options.keyJump.setDown(true);
            MC.options.keyAttack.setDown(true);
        });
        s.ticks(100);
        s.act("look at the one who waits", () -> {
            MC.options.keyJump.setDown(false);
            MC.options.keyAttack.setDown(false);
            onServer(p -> {
                Scene.fact("waiting: neither moved nor hurt", p.getHealth() == health[0] && p.getX() == at[0][0] && p.getY() == at[0][1] && p.getZ() == at[0][2] && !p.swinging, p.position() + ", " + p.getHealth());
                int n = p.server.getTickCount() - tick[0];
                Scene.fact("waiting: the world lives on meanwhile", n > 90 && n < 115, n + " ticks of 100");
            });
            Scene.fact("waiting: nothing from the castle tried to speak to the world", caught().isEmpty(), caught());
        });
        s.ticks(5);
        // it goes on behind the player's back too, and only a page that stops the game stops it (WaitPart)
        s.act("turn the back to it", () -> MC.player.setYRot(0));
        s.ticks(130);
        s.act("count", () -> tick[0] = ((IntegratedServer) field("Session", back(), "server")).getTickCount());
        s.ticks(40);
        s.act("turn round again", () -> {
            int n = ((IntegratedServer) field("Session", back(), "server")).getTickCount() - tick[0];
            Scene.fact("waiting: unseen, the world goes on", n > 30 && n < 50, n + " ticks of 40");
            MC.player.setYRot(180);
        });
        s.ticks(20);
        s.act("count again", () -> tick[0] = ((IntegratedServer) field("Session", back(), "server")).getTickCount());
        s.ticks(40);
        s.act("look", () -> {
            int n = ((IntegratedServer) field("Session", back(), "server")).getTickCount() - tick[0];
            Scene.fact("waiting: seen again, it goes on", n > 30, n + " ticks of 40");
        });
        s.act("planted: a leak", () -> ((Connection) field("Session", back(), "connection")).send(new ServerboundSwingPacket(InteractionHand.MAIN_HAND)));
        s.ticks(5);
        s.act("look", () -> {
            Scene.fact("control: a planted act is caught at the guard", caught().contains("ServerboundSwingPacket"), caught());
            onServer(p -> Scene.fact("control: it never reached the world", !p.swinging, ""));
        });
        s.ticks(5);
    }

    private void givenUp() {
        choose("givenup");
        s.until("it is on its way", 120, () -> door.state().progress() > 0.1);
        // another world is given up before anybody is in it, see changedForAnother
        s.until("somebody is in it", 120, () -> Set.of("JOINED", "READY").contains(String.valueOf(field("Beside", null, "stage"))));
        s.act("give it up", () -> { door.cancel(); Scene.fact("given up: at once nothing is chosen", door.state().stage() == Beyond.Stage.NOTHING && door.inCastle(), door.state()); glance = new Glance(MC.level, () -> true); });
        s.until("it is closed", 90, () -> field("Sessions", null, "back") == null);
        s.act("that thread", () -> Scene.fact("given up: a thread that reads the game's world found the castle, and almost never the closing one", glance.end().nearlyAlwaysTheirs(), glance));
        s.act("and it is over", () -> glance = null);
        s.ticks(5);
        newWorld("givenup");
        s.ticks(20);
        s.act("look", () -> { Scene.fact("given up: the castle goes on, and the save is free", door.inCastle() && !locked("givenup") && s.castle.state() == Castle.State.STANDS, s.castle.state()); Digest.saved("givenup"); });
        halves.castleStill("given up");
    }

    /** The page to make a new world, with its preview, while another world waits in the door. */
    private void newWorld(String save) {
        choose(save);
        ready(save);
        s.act("make a new world", () -> CreateWorldScreen.openFresh(MC, null));
        s.until("the page to make one", 180, () -> MC.screen instanceof CreateWorldScreen);
        s.act("look", () -> Scene.fact("new world: the one that waited is closed and free by then", field("Sessions", null, "back") == null && !locked(save) && door.state().stage() == Beyond.Stage.NOTHING, door.state()));
        if (there("com.caeruleusTait.world.preview.WorldPreview")) {
            s.act("open its preview", DoorPart::preview);
            s.until("the preview's own server", 180, DoorPart::mapStands);
            s.ticks(100);
            s.act("a picture of it", () -> { Scene.shot("door-new-world"); castleHolds("new world: with its preview drawn"); });
        }
        s.act("think better of it", () -> MC.screen.onClose());
        s.until("the preview's server is gone", 60, () -> MC.screen == null && !mapStands());
        s.ticks(20);
        s.act("look", () -> castleHolds("new world: given up again"));
    }

    /** With no castle and no world: a drawn map is put away with Escape, twice, as the second map begins with what the first has left. */
    void page(boolean mended) {
        s.section++;
        for (int time = 1; time <= (mended ? 2 : 1); time++) {
            final int n = time;
            s.act("make a new world", () -> CreateWorldScreen.openFresh(MC, MC.screen));
            s.until("the page to make one", 180, () -> MC.screen instanceof CreateWorldScreen);
            s.act("open its preview", DoorPart::preview);
            s.until("the preview's own server", 180, DoorPart::mapStands);
            s.ticks(100);
            s.act("a picture of it", () -> Scene.shot("page-" + n));
            if (!mended) {
                // called, not pressed: by a key the error would end the game
                s.act("think better of it", () -> {
                    String said = "nothing";
                    try { MC.screen.onClose(); } catch (RuntimeException x) { said = x.toString(); }
                    Scene.fact("control: without the mend a drawn map can't be put away beside C2ME", said.contains("Async update chunks") && MC.screen instanceof CreateWorldScreen, said);
                });
                return;
            }
            s.act("Escape", () -> Scene.key(256));
            s.until("the title again", 60, () -> Scene.is("TitleScreen") && !mapStands());
            s.act("look", () -> Scene.fact("new world: Escape leaves the page after its map was drawn, time " + n, standIns == standInsGone, standIns + " stand-ins announced, " + standInsGone + " gone"));
            s.ticks(20);
        }
    }

    /** Asked of World Preview itself: with world_preview_quiet_server its server is announced to nobody. */
    static boolean mapStands() { return there("com.caeruleusTait.world.preview.WorldPreview") && MenuPart.works("sampleUtils") != null; }

    static void preview() {
        var bar = (TabNavigationBar) MC.screen.children().stream().filter(c -> c instanceof TabNavigationBar).findFirst().orElseThrow();
        bar.selectTab(bar.children().size() - 1, false);
    }

    private void castleHolds(String when) {
        String settings;
        try { settings = "read: " + NeoForgeConfig.SERVER.fullBoundingBoxLadders.get(); } catch (RuntimeException x) { settings = "gone: " + x; }
        Scene.fact(when + ", the castle stands and has its server's settings", s.castle.state() == Castle.State.STANDS && door.inCastle() && MC.getConnection().getConnection().isConnected() && settings.startsWith("read"), s.castle.state() + ", settings " + settings + ", " + standIns + " stand-ins, " + standInsGone + " gone");
    }

    private void changedForAnother() {
        choose("switched");
        s.until("it is on its way", 120, () -> door.state().progress() > 0.1);
        choose("again");
        ready("again");
        s.act("look", () -> { Scene.fact("changed for another: the first is closed and free", !locked("switched") && locked("again"), ""); Digest.saved("switched"); beyond = door.view().level(); });
        // the first world's server has ended while the second one ran beside the castle
        halves.castleStill("changed for another");
        if (doorway) {
            // it opens in a whirl of gold first
            s.ticks(100);
            tried("look straight at the door", () -> { MC.player.setYRot(180); MC.player.setXRot(0); });
            s.ticks(5);
            creature();
            if (there(IRIS)) shaderSwitch();
        }
        cross("again", true);
        s.act("just after", () -> Scene.fact("again: through the door, in the second world", MC.level == beyond && !door.inCastle(), ""));
        // out of it and in again in both ways, before anything of it is written down
        s.act("the castle may sleep", () -> Scene.keep("ALWAYS"));
        s.until("they may walk back", 60, door::mayGoBack);
        s.act("walk back", () -> backNow = true);
        s.until("in the castle", 10, door::inCastle);
        s.ticks(40);
        s.act("the castle's land, asked by a mod's own thread", () -> {
            String other = Glance.landFor(true), game = Glance.landFor(false);
            Scene.fact("walked back: another mod's thread finds nothing of the castle's land while mods know the world", !other.contains("its own") && !other.contains("no answer"), other);
            Scene.fact("walked back: and the game itself finds it", game.equals("its own, its own, its own"), game);
        });
        s.act("and in again", () -> crossNow = true);
        s.until("in the world", 10, () -> !door.inCastle());
        leavesTheDoor();
        s.ticks(20);
        s.act("save and quit", DoorPart::byTheMenu);
        s.until("in the hall, and it still stands", 60, () -> door.inCastle() && MC.screen == null && door.mayStepBack());
        s.ticks(20);
        s.act("and back in", () -> { Scene.fact("again: it can be stepped back into", door.mayStepBack(), door.left()); crossNow = true; });
        s.until("in the world once more", 10, () -> !door.inCastle());
        leavesTheDoor();
        s.ticks(20);
        playedIn("again");
        leave("again", false);
        s.in("after a second time");
        s.act("the castle won't sleep", () -> Scene.keep("NEVER"));
        halves.castleStill("back from again");
    }

    /**
     * Heddle's own list of the client's entities by their ID empties itself at a farewell and at a login, and at the door both are told
     * after the world's entities have come. One the client alone knows is asked for on both sides of the door, and another that comes later.
     */
    private Sheep early, late;
    private void known() {
        tried("Heddle: one that is there before the crossing", () -> door.lookInto(() -> {
            early = unseen(beyond, door.view().player().position());
            Scene.fact("Heddle: before the crossing it finds an entity of the world in the door", heddles(early) == early, "");
        }));
    }
    private void stillKnown() {
        tried("Heddle: after the crossing", () -> {
            late = unseen(MC.level, MC.player.position());
            Scene.fact("control: Heddle finds an entity that comes after the crossing", heddles(late) == late, "");
            Scene.fact("Heddle: it still finds the entity it knew before the crossing", heddles(early) == early, "in the world: " + (MC.level.getEntity(early.getId()) == early));
        });
        // the steps are kept to the end, and would keep the world with them
        tried("Heddle: take both away", () -> { if (early != null) early.discard(); if (late != null) late.discard(); early = late = null; });
    }
    private static Sheep unseen(ClientLevel level, Vec3 at) {
        Sheep it = EntityType.SHEEP.create(level);
        it.setNoAi(true);
        it.setNoGravity(true);
        it.setSilent(true);
        it.setInvisible(true);
        it.moveTo(at.x, at.y + 6, at.z, 0, 0);
        level.addEntity(it);
        return it;
    }
    private static Object heddles(Sheep of) {
        try {
            Object parts = inside(Class.forName(HEDDLE), null, "sceneParts"), picker = inside(parts.getClass(), parts, "picker"), list = inside(picker.getClass(), picker, "entities");
            var get = list.getClass().getDeclaredMethod("get", java.util.UUID.class);
            get.setAccessible(true);
            return get.invoke(list, of.getUUID());
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }
    private static Object inside(Class<?> c, Object o, String name) throws ReflectiveOperationException {
        Field f = c.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }

    /** Mods that leave out what the eye can't see ask from where the player stands, and that is the castle. The creature is the client's alone, so no save hears of it. */
    private void creature() {
        Sheep[] sheep = {null};
        tried("a picture without the creature", () -> Scene.shot("creature-1-without"));
        tried("put a creature behind the door", () -> door.lookInto(() -> {
            var p = door.view().player();
            Sheep it = EntityType.SHEEP.create(beyond);
            it.setColor(DyeColor.MAGENTA);
            it.setNoAi(true);
            it.setNoGravity(true);
            it.setSilent(true);
            Vec3 at = p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(2.5)).add(0, 0.6, 0);
            it.moveTo(at.x, at.y, at.z, p.getYRot() + 90, 0);
            beyond.addEntity(it);
            sheep[0] = it;
        }));
        s.ticks(40);
        tried("look at the creature", () -> {
            Scene.shot("creature-2-with");
            int without = Pictures.magenta("creature-1-without"), with = Pictures.magenta("creature-2-with");
            Scene.fact("creature: one that stands behind the door is seen in it", with > without + 800, with + " points of its colour, " + without + " without it");
        });
        // the steps are kept to the end, and would keep the world with them
        tried("take it away", () -> { if (sheep[0] != null) sheep[0].discard(); sheep[0] = null; });
        s.ticks(5);
        tried("look once more", () -> {
            Scene.shot("creature-3-gone");
            int gone = Pictures.magenta("creature-3-gone");
            Scene.fact("control: with the creature gone its colour is gone too", gone < Pictures.magenta("creature-1-without") + 200, gone + " points");
        });
    }

    /**
     * The shader pack is switched off and on while a world stands in the door. The land there must be built anew for the other way of
     * drawing: the picture is laid beside one for which the trial itself had that land built anew. Iris writes the switch into its
     * config, so this belongs into a copy of the pack alone, and ends with the pack on.
     */
    private void shaderSwitch() {
        tried("a picture before the switch", () -> { Scene.fact("switch: a shader pack is in use", packInUse(), ""); Scene.shot("switch-1-before"); });
        tried("switch the shaders off", () -> shaders(false));
        s.ticks(BUILT);
        tried("a picture without shaders", () -> { Scene.fact("control: the shader pack is off now", !packInUse(), ""); Scene.shot("switch-2-off"); });
        tried("build the land beyond anew", () -> door.lookInto(() -> MC.levelRenderer.allChanged()));
        s.ticks(BUILT);
        tried("a picture to measure by", () -> {
            Scene.shot("switch-3-off-built-anew");
            alike("switch: switched off, the door shows that world as if its land were built for it", "switch-2-off", "switch-3-off-built-anew", true);
            alike("control: with shaders the door is another picture", "switch-1-before", "switch-3-off-built-anew", false);
        });
        tried("switch the shaders on", () -> shaders(true));
        s.ticks(BUILT);
        tried("a picture after the switch", () -> {
            Scene.fact("switch: the shader pack is on again", packInUse(), "");
            Scene.shot("switch-4-on-again");
            alike("switch: switched on again, the door shows what it showed before", "switch-1-before", "switch-4-on-again", true);
        });
    }

    /** A step that fails is a failed fact, and the opening it stands in goes on: its save is still to be compared. */
    void tried(String name, Runnable r) {
        s.act(name, () -> { try { r.run(); } catch (RuntimeException | LinkageError x) { WicketLook.LOG.error("STEP FAILED {}", name, x); Scene.fact("step \"" + name + "\"", false, x); } });
    }

    private static void alike(String what, String a, String b, boolean is) {
        double n = Pictures.alike(a, b);
        Scene.fact(what, n > 0.8 == is, Math.round(n * 100) + " % of its squares alike");
    }

    private static Object iris(String name) {
        try { Class<?> c = Class.forName(IRIS); return c.getMethod(name).invoke(c.getMethod("getInstance").invoke(null)); } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }
    static boolean packInUse() { return (boolean) iris("isShaderPackInUse"); }
    /** What Iris' own key does. */
    private static void shaders(boolean on) {
        try { Class.forName(IRIS + "Config").getMethod("setShadersEnabledAndApply", boolean.class).invoke(iris("getConfig"), on); } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    private void tooLittle() {
        s.act("little is free", () -> set("Choosing", "freeMb", (LongSupplier) () -> 1000));
        choose("short");
        openedAsAlways("short");
    }

    /** As an error in EMI's list leaves it. Without the fix astages_stopwatch nobody gets into a world from here on, through the door or not. */
    private void stopwatchLeft() {
        tried("planted: AStages' stopwatch is left running", () -> { if (!stopwatch().isRunning()) stopwatch().start(); });
    }

    private static com.google.common.base.Stopwatch stopwatch() {
        try {
            var f = Class.forName(ASTAGES).getDeclaredField("TIMER");
            f.setAccessible(true);
            return (com.google.common.base.Stopwatch) f.get(null);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    private void tooLittleLater() {
        choose("late");
        ready("late");
        s.act("little is free", () -> { s.clear(); set("Choosing", "freeMb", (LongSupplier) () -> 500); });
        openedAsAlways("late");
    }

    private void openedAsAlways(String save) {
        s.inTheWorld();
        s.act("look", () -> {
            Scene.fact(save + ": with too little memory the castle ends, and the world opens as always", s.ended() && !door.inCastle() && field("Sessions", null, "front") == null && field("Sessions", null, "back") == null, s.castle.state());
            set("Choosing", "freeMb", (LongSupplier) () -> 20000);
        });
        s.ticks(20);
        playedIn(save);
        leave(save, true);
        s.in("after " + save);
        halves.castleStill("back from " + save);
    }

    // ---------------------------------------------------------------- steps of theirs

    private static boolean onTheWheel(String save) { return save.equals("door") && WheelRow.there(); }

    /** Another world is on its way: how far the last one was counts no more. */
    void begins() {
        furthest = 0;
        wrong = "";
    }

    void choose(String save) {
        if (onTheWheel(save)) wheel.choose(save);
        s.act("choose " + save, () -> {
            begins();
            s.clear();
            Scene.fact(save + ": there is a way", door.noWay() == null, door.noWay());
            Scene.line("chosen", "save", save);
            // a click on the wheel has done it already. If not, that is a failed fact of its own, and the trial goes on
            if (door.state().stage() == Beyond.Stage.NOTHING || !onTheWheel(save)) door.choose(new Beyond.Save(save));
            Scene.fact(save + ": it answers at once", door.state().stage() == Beyond.Stage.LOADING, door.state());
        });
    }

    void ready(String save) {
        long[] since = {0};
        // since it moved last, the longest it stood in ms, the widest step in thousandths, and where it was when the way opened
        long[] even = {0, 0, 0, 0};
        s.until("the way to " + save + " is open", 300, () -> {
            if (since[0] == 0) since[0] = System.nanoTime();
            Beyond.State st = door.state();
            s.repairs();
            if (st.stage() == Beyond.Stage.FAILED || st.stage() == Beyond.Stage.NOTHING) throw new IllegalStateException("no way: " + st);
            if (st.progress() < furthest) wrong += " back from " + furthest + " to " + st.progress();
            if (st.line().getString().isBlank() || st.line().getString().startsWith("wicket.")) wrong += " no words at " + st.progress();
            long now = System.nanoTime();
            if (even[0] == 0 || st.progress() > furthest || st.stage() == Beyond.Stage.READY) even[0] = now;
            else even[1] = Math.max(even[1], (now - even[0]) / 1_000_000);
            // one that was looked at before is somewhere already
            if (even[3] == 0 && furthest == 0) furthest = st.progress();
            if (st.stage() == Beyond.Stage.LOADING) { even[2] = Math.max(even[2], Math.round((st.progress() - furthest) * 1000)); even[3] = Math.round(st.progress() * 1000); }
            furthest = Math.max(furthest, st.progress());
            return st.stage() == Beyond.Stage.READY;
        });
        s.act("time", () -> {
            Scene.fact(save + ": it told how far it was, in words, and never went back", wrong.isEmpty(), wrong);
            // the game itself stands for up to 2.4 s as a world is joined
            Scene.fact(save + ": the number never stood for long, and never jumped", even[1] < 3000 && even[2] < 250, even[1] + " ms at most, " + even[2] + " of 1000 in one step, and " + even[3] + " when the way opened");
            Scene.line("ready", "save", save, "ms", (System.nanoTime() - since[0]) / 1_000_000);
        });
        s.ticks(20);
    }

    void cross(String save, boolean walks) {
        s.act("go through", () -> { s.clear(); if (doorway && walks) MC.options.keyUp.setDown(true); else crossNow = true; });
        s.until("through the door", 60, () -> !door.inCastle() && MC.getSingleplayerServer() != null);
        s.act("stand", () -> { MC.options.keyUp.setDown(false); Scene.line("crossed", "save", save); Scene.shot("door-" + save + "-first-picture");
            if (shown >= 0) { double there = Scene.light(); Scene.fact(save + ": the open door showed the world, and not the dark", shown > there / 3, Math.round(shown) + " of 255 in the doorway, " + Math.round(there) + " in the world"); shown = -1; }
        });
    }

    private void ordinary(String save, boolean plant) {
        s.act("open " + save + " as always", () -> MC.createWorldOpenFlows().openWorld(save, () -> { }));
        s.inTheWorld();
        s.ticks(20);
        playedIn(save);
        if (plant) {
            s.act("planted: a setting", () -> Digest.plant = true);
            tables("planted-setting");
            s.act("and back", () -> Digest.plant = false);
        }
        leave(save, false);
    }

    /** The castle lives on behind the player until they are two blocks away. A save would show that walk, so it is let go without one. */
    void leavesTheDoor() {
        s.act("let the castle go", BackPart::letGo);
        s.until("the castle is closed behind them", 60, () -> field("Sessions", null, "front") == null && field("Sessions", null, "back") == null);
    }

    void playedIn(String save) {
        s.ticks(PLAYED);
        commands(save);
        s.act("look at the player", () -> {
            float mine = MC.player.getHealth();
            net.minecraft.world.phys.Vec3 here = MC.player.position();
            onServer(p -> Scene.fact(save + ": game and server agree about the player", p.position().distanceTo(here) < 0.5 && Math.abs(p.getHealth() - mine) <= 1 && p.isAlive() && (level < 0 || p.experienceLevel == level) && MC.player.experienceLevel == p.experienceLevel, p.position() + " and " + here + ", " + p.getHealth() + " and " + mine));
            Digest.chat(save);
        });
        s.act("look at what the land is called", () -> alike(save, MC.level, MC.player.blockPosition()));
        tables(save);
        halves.world(save);
    }

    /**
     * The server speaks of biomes and the like by their numbers only. So both sides must have them in the same order, or the land gets
     * another one's name, fog, colours and music on the player's side while the world itself is right.
     */
    static void alike(String when, ClientLevel level, BlockPos at) {
        Map<String, List<String>> mine = lists(level.registryAccess());
        List<String> wrong = new ArrayList<>();
        int[] both = {0};
        onServer(p -> {
            lists(p.server.registryAccess()).forEach((kind, theirs) -> {
                List<String> here = mine.get(kind);
                if (here == null) return;
                both[0]++;
                for (int i = 0; i < Math.max(here.size(), theirs.size()); i++) {
                    String a = i < here.size() ? here.get(i) : "nothing", b = i < theirs.size() ? theirs.get(i) : "nothing";
                    if (a.equals(b)) continue;
                    wrong.add(kind + " number " + i + ": " + a + " here, " + b + " on the server");
                    break;
                }
            });
            String here = named(level.getBiome(at)) + ", " + looks(level.getBiome(at).value()), there = named(p.serverLevel().getBiome(at)) + ", " + looks(p.serverLevel().getBiome(at).value());
            Scene.fact(when + ": game and server have the same kinds of things in the same order", wrong.isEmpty() && both[0] > 10, both[0] + " lists, wrong: " + wrong);
            Scene.fact(when + ": game and server call the land alike, and give it the same colours", here.equals(there), at.toShortString() + " is " + here + " here, " + there + " on the server");
        });
    }

    private static String looks(Biome b) {
        return String.format("sky %06x, fog %06x, water %06x, leaves %06x", b.getSkyColor(), b.getFogColor(), b.getWaterColor(), b.getFoliageColor());
    }

    private static String named(Holder<?> h) { return h.unwrapKey().map(k -> k.location().toString()).orElse("nameless"); }

    private static Map<String, List<String>> lists(RegistryAccess all) {
        Map<String, List<String>> m = new TreeMap<>();
        all.registries().forEach(e -> m.put(e.key().location().toString(), inOrder(e.value())));
        return m;
    }

    private static <T> List<String> inOrder(Registry<T> r) {
        List<String> l = new ArrayList<>();
        for (T t : r) l.add(r.getId(t) + " " + r.getKey(t));
        return l;
    }

    /** What the chat knows, and whether it works. The same in every world, so that all saves have gone through the same. */
    private void commands(String save) {
        GameType[] was = {null};
        s.act("ask for the commands", () -> {
            ClientPacketListener l = MC.getConnection();
            Set<String> knows = names(l);
            Scene.fact(save + ": the chat knows the world's commands and the game's own", both(knows), knows.size() + " commands");
            if (asAlways == null && save.startsWith("normal")) asAlways = knows;
            if (asAlways != null) {
                Set<String> gone = new TreeSet<>(asAlways), more = new TreeSet<>(knows);
                gone.removeAll(knows);
                more.removeAll(asAlways);
                // Wicket has its command only while the castle is switched on
                if (!Scene.config("CASTLE")) gone.remove("wicket");
                Scene.fact(save + ": they are those of an ordinary opening", gone.isEmpty() && more.isEmpty(), "missing " + gone + ", new " + more);
            }
            Scene.fact(save + ": /me counts as one that is signed", SignableCommand.hasSignableArguments(l.commands.parse("me waves", l.getSuggestionsProvider())), "");
            if (save.equals("door")) {
                // what NeoForge puts there at a login, before the world has sent its own
                var kept = l.commands;
                l.commands = ClientCommandHandler.mergeServerCommands(new CommandDispatcher<>(), CommandBuildContext.simple(l.registryAccess(), l.enabledFeatures()));
                Set<String> left = names(l);
                Scene.fact("control: a list without the world's commands is noticed", !left.isEmpty() && !both(left) && !left.equals(knows), left.size() + " commands");
                l.commands = kept;
            }
            was[0] = MC.gameMode.getPlayerMode();
            l.sendCommand("gamemode " + (was[0] == GameType.CREATIVE ? GameType.SURVIVAL : GameType.CREATIVE).getName());
        });
        s.until("another game mode", 30, () -> MC.gameMode.getPlayerMode() != was[0]);
        s.act("and back", () -> {
            onServer(p -> Scene.fact(save + ": /gamemode changes the mode", p.gameMode.getGameModeForPlayer() != was[0], was[0] + " before, " + p.gameMode.getGameModeForPlayer() + " after"));
            MC.getConnection().sendCommand("gamemode " + was[0].getName());
        });
        s.until("the old game mode", 30, () -> MC.gameMode.getPlayerMode() == was[0]);
    }

    private static Set<String> names(ClientPacketListener l) {
        Set<String> out = new TreeSet<>();
        l.commands.getRoot().getChildren().forEach(c -> out.add(c.getName()));
        return out;
    }

    private static boolean both(Set<String> names) { return names.contains("gamemode") && names.contains("wicketlook"); }

    private void tables(String label) {
        boolean[] done = {false};
        s.act("write down the running world", () -> { done[0] = false; MC.getSingleplayerServer().execute(() -> { Digest.tables(MC.getSingleplayerServer(), label); done[0] = true; }); });
        s.until("written", 120, () -> done[0]);
    }

    private void leave(String save, boolean castleAgain) {
        goOut(save, castleAgain);
        written(save);
    }

    void goOut(String save, boolean castleAgain) {
        // EMI asks the world for every tooltip: one that is left before complains a few thousand times
        s.until("EMI is ready", 120, DoorPart::emiReady);
        s.act("leave " + save, () -> {
            s.clear();
            // or the trial itself would keep the world in memory
            beyond = null;
            if (castleAgain && !Scene.ACCEPT) s.castle.begin(s.lent = new Lent(s.castleDir));
            if (watched) wayOut.begin(save);
            watched = false;
            byTheMenu();
        });
        s.until("left", 120, () -> MC.level == null || door.inCastle());
    }

    /** What the button of the game's menu does: the way back through the door begins with it, and with nothing else. */
    static void byTheMenu() {
        try {
            PauseScreen p = new PauseScreen(true);
            MC.setScreen(p);
            var leaves = PauseScreen.class.getDeclaredMethod("onDisconnect");
            leaves.setAccessible(true);
            leaves.invoke(p);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    static boolean emiReady() {
        if (!there(EMI)) return true;
        try { return (Boolean) Class.forName(EMI).getMethod("isLoaded").invoke(null); } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    void written(String save) {
        s.until("no land is left behind the door", 30, () -> !List.of("LEAVING", "CLOSING").contains(String.valueOf(field("Beside", null, "stage"))));
        s.act("write down the save", () -> { Digest.saved(save); Digest.kept(save); });
    }

    /** One world somebody has lived in a little, and its copies. */
    void source() {
        s.act("leave the page", () -> { if (Scene.onTerms()) Scene.key(256); });
        s.until("the title", 30, () -> Scene.is("TitleScreen"));
        // run.js puts one there in the whole pack: a copy of the world that was played last
        if (Files.isDirectory(Path.of("saves/source"))) {
            s.act("open the world that was brought along", () -> MC.createWorldOpenFlows().openWorld("source", () -> { }));
            s.inTheWorld();
            calm();
            s.ticks(200);
            sourceMade();
            return;
        }
        s.act("make the world", () -> {
            LevelSettings l = new LevelSettings("source", GameType.CREATIVE, false, Difficulty.EASY, true, new GameRules(), WorldDataConfiguration.DEFAULT);
            MC.createWorldOpenFlows().createFreshLevel("source", l, new WorldOptions(4242, true, false), WorldPresets::createNormalWorldDimensions, MC.screen);
        });
        s.inTheWorld();
        s.ticks(60);
        calm();
        for (String c : new String[] {"tp @s 0.5 150 0.5", "execute positioned over motion_blocking_no_leaves run tp @s ~ ~1 ~ 37 0"}) command(c);
        s.ticks(100);
        for (String c : new String[] {"fill ~-3 ~-1 ~-3 ~3 ~-1 ~3 polished_andesite", "fill ~-3 ~ ~-3 ~3 ~4 ~9 air", "fill ~-1 ~ ~8 ~1 ~5 ~8 gold_block", "kill @e[type=!player]", "give @s bread 7", "give @s iron_pickaxe",
                "give @s oak_log 12", "experience set @s 7 levels", "effect give @s luck 600 0", "gamemode survival @s", "damage @s 7 generic"}) command(c);
        s.ticks(60);
        s.act("hunger", () -> { IntegratedServer server = MC.getSingleplayerServer(); server.execute(() -> server.getPlayerList().getPlayers().get(0).getFoodData().setFoodLevel(11)); });
        int[] land = {0, 0};
        s.until("the land is made", 400, () -> {
            int now = MC.level.getChunkSource().getLoadedChunksCount();
            land[1] = now == land[0] ? land[1] + 1 : 0;
            land[0] = now;
            return land[1] > 200;
        });
        sourceMade();
    }

    /** Two openings shall differ by the door alone. */
    private void calm() {
        for (String c : new String[] {"gamerule doMobSpawning false", "gamerule doPatrolSpawning false", "gamerule doTraderSpawning false", "gamerule doWeatherCycle false", "weather clear", "gamerule doDaylightCycle false", "time set 3000"}) command(c);
    }

    private void sourceMade() {
        leave("source", false);
        // BCLib marks a world as repaired only when it is opened again
        s.act("open it once more", () -> MC.createWorldOpenFlows().openWorld("source", () -> { }));
        s.inTheWorld();
        s.ticks(60);
        s.act("remember", () -> level = MC.player.experienceLevel);
        leave("source", false);
        copies();
    }

    private void copies() {
        s.act("copies", () -> { for (String n : copies) copy(Path.of("saves/source"), Path.of("saves", n)); });
    }

    private void command(String c) {
        s.act("/" + c, () -> { IntegratedServer server = MC.getSingleplayerServer(); server.execute(() -> { ServerPlayer p = server.getPlayerList().getPlayers().get(0); server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), c); }); });
        s.ticks(2);
    }

    // ---------------------------------------------------------------- looking

    static Object back() { return field("Sessions", null, "back"); }
    /** The player on the world's own server, whether it stands beside the castle or in front. */
    static void onServer(Consumer<ServerPlayer> r) {
        Object b = back();
        // the one beside may be the castle, whose server isn't in this game
        IntegratedServer beside = b == null ? null : (IntegratedServer) field("Session", b, "server"), server = beside == null ? MC.getSingleplayerServer() : beside;
        Throwable[] failed = {null};
        // waited for, so that the facts stand in their order
        server.submit(() -> { try { r.accept(server.getPlayerList().getPlayers().get(0)); } catch (Throwable t) { failed[0] = t; } }).join();
        if (failed[0] != null) throw new IllegalStateException(failed[0]);
    }
    @SuppressWarnings("unchecked")
    private static Collection<String> caught() { return (Collection<String>) field("Guard", null, "CAUGHT"); }
    private static boolean locked(String save) { try { return DirectoryLock.isLocked(MC.getLevelSource().getLevelPath(save)); } catch (IOException x) { throw new IllegalStateException(x); } }
    private static boolean hooks() { try { return (Boolean) Class.forName("dev.acemagex.wicket.door.Hooks").getMethod("hold").invoke(null); } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); } }
    static boolean there(String c) { try { Class.forName(c, false, DoorPart.class.getClassLoader()); return true; } catch (ClassNotFoundException x) { return false; } }

    static Object field(String c, Object o, String name) {
        try { return open(c, name).get(o); } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }
    static void set(String c, String name, Object value) {
        try { open(c, name).set(null, value); } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }
    private static Field open(String c, String name) throws ReflectiveOperationException {
        Field f = Class.forName(DOOR + c).getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    static void copy(Path from, Path to) {
        try {
            Files.walkFileTree(from, new SimpleFileVisitor<>() {
                @Override public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes a) throws IOException { Files.createDirectories(to.resolve(from.relativize(d))); return FileVisitResult.CONTINUE; }
                @Override public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException { if (!f.endsWith("session.lock")) Files.copy(f, to.resolve(from.relativize(f))); return FileVisitResult.CONTINUE; }
            });
        } catch (IOException x) { throw new IllegalStateException(x); }
    }
}
