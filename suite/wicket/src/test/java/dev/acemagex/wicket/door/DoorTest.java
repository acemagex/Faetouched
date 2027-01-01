package dev.acemagex.wicket.door;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;

/** What of the door needs no game: the two that take turns, what waits, what may pass, and the hooks' switch. */
class DoorTest {

    /** A game that knows one session. */
    static final class Game {
        private final List<String> own = new ArrayList<>();
        private Object level;
        private int health;
        private static long since;
        private static final Map<String, String> WORLDS = new HashMap<>();
    }

    @Test
    void twoSessionsTakeTurnsAndNothingOfOneIsLeftInTheOther() throws Exception {
        final Game g = new Game();
        final Slots s = new Slots();
        final int level = s.field(g, Game.class, "level", null), health = s.field(g, Game.class, "health", 0), since = s.field(null, Game.class, "since", -1L);
        s.map(Game.class, "WORLDS");
        final Map<String, String> same = Game.WORLDS;
        final Slots.Kept castle = s.fresh(), world = s.fresh();
        g.level = "castle";
        g.health = 20;
        Game.since = 5;
        Game.WORLDS.put("overworld", "castle");

        s.change(castle, world);
        assertNull(g.level, "a new session begins empty");
        assertEquals(0, g.health);
        assertEquals(-1, Game.since);
        assertTrue(Game.WORLDS.isEmpty());
        g.level = "world";
        Game.WORLDS.put("overworld", "world");
        Game.WORLDS.put("nether", "world");
        assertEquals("castle", castle.get(level), "seen by another thread meanwhile");

        s.change(world, castle);
        assertEquals("castle", g.level);
        assertEquals(20, g.health);
        assertEquals(5, Game.since);
        assertEquals(Map.of("overworld", "castle"), Game.WORLDS);
        assertSame(same, Game.WORLDS, "whoever holds the map sees the session in it");

        s.change(castle, world);
        assertEquals("world", g.level);
        assertEquals(Map.of("overworld", "world", "nether", "world"), Game.WORLDS);
        assertEquals(20, castle.get(health));
        assertEquals(5L, castle.get(since));
        assertTrue(g.own.isEmpty());
    }

    /** One is closed while the player is in the other: a thread that reads the game's world at any moment must find theirs. */
    @Test
    void whatStaysIsNeverTheOnesThatIsClosed() throws Exception {
        final Game g = new Game();
        final Slots s = new Slots();
        final int level = s.field(g, Game.class, "level", null), health = s.field(g, Game.class, "health", 0);
        Game.WORLDS.clear();
        s.map(Game.class, "WORLDS");
        final Slots.Kept world = s.fresh(), castle = s.fresh();
        g.level = "world";
        g.health = 20;
        castle.put(level, "castle");
        castle.put(health, 7);

        s.change(world, castle, level);
        assertEquals("world", g.level, "the player's");
        assertEquals(7, g.health, "everything else is the closed one's");
        assertEquals("castle", castle.get(level), "where whoever closes it looks");
        Game.WORLDS.put("overworld", "castle");
        g.health = 0;
        // somebody asks for the other meanwhile, and goes back
        s.change(castle, world, level);
        assertEquals("world", g.level);
        assertEquals(20, g.health);
        assertTrue(Game.WORLDS.isEmpty());
        s.change(world, castle, level);

        s.change(castle, world, level);
        assertEquals("world", g.level);
        assertEquals(20, g.health);
        assertEquals("castle", castle.get(level));
        assertEquals(0, castle.get(health));
        Game.WORLDS.clear();
    }

    /** A world is left: the game empties its fields one by one, and the land is put aside before the last of them. */
    @Test
    void whatWasRememberedBeforeTheEndComesBackWithTheLand() throws Exception {
        final Game g = new Game();
        final Slots s = new Slots();
        s.field(g, Game.class, "level", null);
        s.field(g, Game.class, "health", 0);
        Game.WORLDS.clear();
        s.map(Game.class, "WORLDS");
        g.level = "world";
        g.health = 7;
        Game.WORLDS.put("overworld", "world");
        final Slots.Kept last = s.look();
        assertEquals("world", g.level, "looking takes nothing away");
        g.level = null;

        final Slots.Kept land = s.fresh(), castle = s.fresh();
        s.change(land, castle);
        s.remember(land, last);
        assertNull(g.level);
        assertTrue(Game.WORLDS.isEmpty(), "the game lets go of nothing of the world's");
        g.level = "castle";
        Game.WORLDS.put("overworld", "castle");

        s.change(castle, land);
        assertEquals("world", g.level);
        assertEquals(7, g.health);
        assertEquals(Map.of("overworld", "world"), Game.WORLDS);
        s.change(land, castle);
        assertEquals("castle", g.level);
        Game.WORLDS.clear();
    }

    @Test
    void whatWaitsMayComeOverSeveralPicturesAndNothingOvertakesIt() {
        final Waiting<String> w = new Waiting<>();
        final List<String> came = new ArrayList<>();
        w.add("join");
        w.add("recipes");
        assertFalse(w.letSomeGo(came::add, e -> { }, () -> false));
        assertEquals(List.of("join"), came, "at least one, or it would never end");
        assertTrue(w.add("late"), "between two pictures it still queues");
        assertTrue(w.letSomeGo(came::add, e -> { }, () -> true));
        assertEquals(List.of("join", "recipes", "late"), came);
        assertFalse(w.add("after"), "nothing waits any more");
    }

    @Test
    void whatWaitsComesInItsOrderAndOneThatFailsKeepsNobody() {
        final Waiting<String> w = new Waiting<>();
        final List<String> came = new ArrayList<>();
        final List<Throwable> failed = new ArrayList<>();
        assertTrue(w.add("join"));
        assertTrue(w.add("breaks"));
        assertTrue(w.add("recipes"));
        w.letGo(s -> {
            // while it is let go the next message of the world arrives
            if (s.equals("join")) assertTrue(w.add("late"), "it queues behind the rest");
            if (s.equals("breaks")) throw new IllegalStateException("a mod");
            came.add(s);
        }, failed::add);
        assertEquals(List.of("join", "recipes", "late"), came);
        assertEquals(1, failed.size());
        assertFalse(w.add("after"), "nothing waits any more");
    }

    @Test
    void whatIsReadAheadKeepsItsPlace() {
        final Waiting<String> w = new Waiting<>();
        final List<Runnable> game = new ArrayList<>();
        final List<String> came = new ArrayList<>();
        // the network thread has read the recipes, then a mod's message; the game comes to them later
        game.add(() -> assertTrue(w.add("recipes")));
        w.addInTurn(game::add, "mod", came::add);
        game.forEach(Runnable::run);
        w.letGo(came::add, e -> { });
        assertEquals(List.of("recipes", "mod"), came);
        // read before the crossing and reached after it
        w.addInTurn(Runnable::run, "late", came::add);
        assertEquals(List.of("recipes", "mod", "late"), came);
    }

    @Test
    void nothingThePlayerDoesInTheCastlePasses() {
        assertTrue(Passes.out("ServerboundKeepAlivePacket"));
        assertTrue(Passes.out("ServerboundAcceptTeleportationPacket"));
        for (final String act : List.of("ServerboundMovePlayerPacket", "ServerboundPlayerActionPacket", "ServerboundUseItemOnPacket", "ServerboundInteractPacket", "ServerboundSetCarriedItemPacket", "ServerboundContainerClickPacket", "ServerboundChatPacket", "ServerboundChatCommandPacket", "ServerboundClientCommandPacket"))
            assertFalse(Passes.out(act), act);
        assertFalse(Passes.outOfMod("create"));
        assertFalse(Passes.outOfMod("imm_ptl"), "it may tell the game something, and not the world");
        assertTrue(Passes.inToMod("imm_ptl", "any"));
        assertFalse(Passes.inToMod("create", "any"));
        assertTrue(Passes.inToMod("modernfix", "mark_client_load_finished"));
        assertFalse(Passes.inToMod("modernfix", "ingredient_sync"), "only the one that lets the world go on");
        assertEquals("DoorTest", Passes.name(Game.class), "the outermost class names it");
    }

    @Test
    void theHooksGoInOnlyWithTheCastlesSwitchOn(@TempDir final Path config) throws IOException {
        assertFalse(Hooks.on(config), "no file yet");
        final Path file = config.resolve("wicket-client.toml");
        Files.writeString(file, "#Whether castle = true\r\ncastle = false\r\nheap_mb = 2560\r\n");
        assertFalse(Hooks.on(config));
        Files.writeString(file, "#Whether\r\ncastle = true\r\nheap_mb = 2560\r\n");
        assertTrue(Hooks.on(config));
        assertFalse(Hooks.on(List.of("[other]", "castle = true")));
        assertTrue(Hooks.on(List.of("castle=true # on")));
        assertFalse(Hooks.on(List.of("castle = yes")));
    }

    @SuppressWarnings("unused")
    static final class Hooked {
        void game() {
            handler$abc000$wicket$found();
        }

        private void handler$abc000$wicket$found() {
        }

        private void handler$abc000$wicket$lost() {
        }
    }

    @Test
    void aHookThatNothingCallsIsMissed() throws IOException {
        final ClassNode n = new ClassNode();
        try (InputStream in = Hooked.class.getResourceAsStream("DoorTest$Hooked.class")) {
            new ClassReader(in.readAllBytes()).accept(n, 0);
        }
        assertEquals(Set.of("wicket$lost"), Hooks.uncalled(n, List.of("wicket$found", "wicket$lost")));
    }

    /** The creation page's constructor and button are opened for us, not hooked: taken for hooks, they closed the door in every run. */
    @Test
    void whatOnlyOpensAMethodIsNoHook() throws IOException {
        assertEquals(List.of(), Hooks.hooks(mixin("CreateWorldScreenInvoker")));
        assertEquals(List.of("wicket$noPage"), Hooks.hooks(mixin("CreateWorldScreenMixin")));
    }

    private static ClassNode mixin(final String name) throws IOException {
        final ClassNode n = new ClassNode();
        try (InputStream in = DoorTest.class.getResourceAsStream("/dev/acemagex/wicket/client/doorway/mixin/" + name + ".class")) {
            new ClassReader(in.readAllBytes()).accept(n, 0);
        }
        return n;
    }

    @Test
    void everyHookOnTheListIsThere() throws IOException {
        final String text;
        try (InputStream in = DoorTest.class.getResourceAsStream("/wicket.mixins.json")) {
            text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        final var json = JsonParser.parseString(text).getAsJsonObject();
        assertEquals(Hooks.class.getName(), json.get("plugin").getAsString());
        final String in = "/" + json.get("package").getAsString().replace('.', '/') + "/";
        final var names = json.getAsJsonArray("client");
        assertEquals(11, names.size());
        for (final JsonElement e : names) assertTrue(DoorTest.class.getResource(in + e.getAsString() + ".class") != null, e.getAsString());
    }
}
