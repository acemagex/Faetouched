package wicketlook;

import dev.acemagex.wicket.client.door.Beyond;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import java.util.zip.CRC32;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.DatapackLoadFailureScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.ServerAdvancementManager;
import net.minecraft.util.Unit;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.lwjgl.glfw.GLFW;

/**
 * A chosen world's data is read on a thread of Wicket's own (Apart). Four copies of one world are read by turns so and in the game's
 * own way: how long the castle stands still, and whether the world holds the same, entry by entry, as after an ordinary opening
 * (saves.js). Then a reading is cut off in every way there is: given up, changed for another world, Escape, a mod that fails, and the
 * window closed.
 */
final class ReadPart {
    private static final Minecraft MC = Minecraft.getInstance();
    /** By turns, and the same both ways round: a later world of a start is slower than the first. */
    private static final boolean[] APART = {true, false, false, true};
    /** Apart's own name for it. */
    private static final String THREAD = "Wicket world reader";

    /** What this trial does as one more mod among the steps. */
    private enum Fault {
        NONE,
        /** Loses a recipe and an advancement, which the comparison must find. */
        LOSES,
        /** Takes its time, so that there is something to cut off. */
        SLOW,
        BREAKS
    }

    private final Scene s;
    private final DoorPart d;
    private final Beyond door;
    private volatile Fault fault = Fault.NONE;
    private volatile boolean inAStep;
    private final Set<String> threads = ConcurrentHashMap.newKeySet();
    private final List<Double> pictures = new ArrayList<>();
    private final Map<String, String> before = new HashMap<>();
    /** In MB, after everything that nobody needs was thrown away. */
    private final Map<String, Long> held = new LinkedHashMap<>();
    private boolean counts;
    private long last, began;

    ReadPart(Scene s, DoorPart d) {
        this.s = s;
        this.d = d;
        door = d.door;
    }

    /**
     * @param reads the worlds read by turns in both ways
     * @param cuts  the readings that are cut off. In the whole pack a start of its own: a mod there keeps every closed world, and 13 of them fill 6 GB
     */
    void play(boolean reads, boolean cuts) {
        s.first();
        s.act("listen", () -> {
            NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> picture());
            NeoForge.EVENT_BUS.addListener(AddReloadListenerEvent.class, this::oneMoreMod);
        });
        d.copies = List.of("normal1", "normal2", "normal3", "planted", "read1", "read2", "read3", "read4", "cut1", "cut2", "next", "escape", "broken", "closed");
        d.source();
        for (String save : List.of("normal1", "normal2", "normal3")) { ordinary(save, Fault.NONE); held(save); }
        if (reads) ordinary("planted", Fault.LOSES);
        s.lend();
        s.in("before the door");
        s.act("the castle may sleep", () -> Scene.keep("ALWAYS"));
        s.ticks(100);
        for (int i = 0; reads && i < APART.length; i++) {
            s.section++;
            world("read" + (i + 1), APART[i]);
        }
        s.act("as shipped", () -> Scene.config("READ_APART", true));
        if (reads) nothingMoreIsKept();
        if (!cuts) return;
        s.section++;
        held("before");
        givenUp();
        held("cut1");
        givenUp();
        held("once more");
        s.section++;
        changedForAnother();
        s.section++;
        escape();
        s.section++;
        aModFails();
        if (!reads) nothingMoreIsKept();
        s.act("the threads", () -> {
            List<String> all = Thread.getAllStackTraces().keySet().stream().map(Thread::getName).filter(THREAD::equals).toList();
            Scene.fact("one thread read all these worlds", all.size() == 1, all.size());
        });
        s.section++;
        theWindowIsClosed();
    }

    // ---------------------------------------------------------------- what stays in memory

    private void held(String when) { s.act("what the game holds, " + when, () -> held.put(when, Digest.kept(when))); }

    /** A mod may keep each closed world, and that is no matter of Wicket's. But its thread must keep nothing more than the game's own does. In small games the numbers say nothing. */
    private void nothingMoreIsKept() {
        s.act("what stays", () -> {
            if (!Scene.PACK) return;
            // many mods remember the data read last, whoever read it. So the first one leaves that, and a second must add nothing
            if (held.containsKey("once more")) Scene.fact("readings that are given up don't add up in memory", held.get("once more") - held.get("cut1") < 40, held);
            // the first world through the door leaves more than a later one, however it was read
            if (held.containsKey("read4")) Scene.fact("a world read on Wicket's own thread leaves no more in memory than one read in the game's own way", held.get("read4") - held.get("read3") < held.get("read3") - held.get("read2") + 40, held);
        });
    }

    // ---------------------------------------------------------------- the same as ever

    private void ordinary(String save, Fault with) {
        s.act("open " + save + " as always", () -> { fault = with; threads.clear(); MC.createWorldOpenFlows().openWorld(save, () -> { }); });
        s.inTheWorld();
        s.act("look", () -> { fault = Fault.NONE; Scene.fact(save + ": an ordinary opening is read by the game itself", threads.equals(Set.of(Thread.currentThread().getName())), threads); });
        s.ticks(20);
        d.tables(save, MC::getSingleplayerServer);
        d.goOut(save, false);
        s.ticks(20);
    }

    private void world(String save, boolean apart) {
        // from before the choice: in the game's own way the first standstill falls into the very tick that opens it
        s.act("who reads", () -> { Scene.config("READ_APART", apart); threads.clear(); begin(); });
        d.choose(save);
        s.until(save + ": it is read", 120, () -> !counts);
        s.act("the pictures", () -> {
            double longest = pictures.stream().mapToDouble(x -> x).max().orElse(0), held = pictures.stream().filter(x -> x > 50).mapToDouble(x -> x).sum();
            Scene.line("read", "save", save, "apart", apart, "ms", (last - began) / 1_000_000, "pictures", pictures.size(), "longest", Math.round(longest), "held", Math.round(held),
                "slowest", pictures.stream().sorted(Comparator.reverseOrder()).limit(6).map(Math::round).toList());
            Scene.fact(save + (apart ? ": read on Wicket's own thread" : ": control: switched off, the game reads it itself"), threads.equals(Set.of(apart ? THREAD : Thread.currentThread().getName())), threads);
            // with few mods there is nothing to stand still for
            if (Scene.PACK && apart) Scene.fact(save + ": the castle never stands still for it", longest < 300, Math.round(longest) + " ms");
            if (Scene.PACK && !apart) Scene.fact(save + ": control: in the game's own way it does", longest > 400, Math.round(longest) + " ms");
        });
        d.ready(save);
        d.tables(save, ReadPart::theirs);
        letGo(save);
        held(save);
    }

    /** What the world holds is known: nobody needs to walk in. */
    private void letGo(String save) {
        s.act("give " + save + " up", () -> { door.cancel(); });
        s.until("it is closed", 90, () -> DoorPart.back() == null);
        s.ticks(20);
    }

    // ---------------------------------------------------------------- cut off

    /** Chosen, and being read: the trial's own step holds it there. */
    private void midway(String save) {
        s.act("before it is opened", () -> { before.put(save, files(save)); fault = Fault.SLOW; inAStep = false; });
        d.choose(save);
        s.until(save + ": it is being read", 120, () -> inAStep);
        s.act("look", () -> Scene.fact(save + ": the castle goes on while a mod takes its time", waits() && door.inCastle(), ""));
    }

    private void untouched(String save, String how) {
        s.until("the reading is over", 60, () -> !waits());
        s.ticks(20);
        s.act("look", () -> {
            fault = Fault.NONE;
            Scene.fact(how + ": the castle goes on, and nothing of that world is open", door.inCastle() && DoorPart.back() == null && MC.screen == null, MC.screen + ", " + DoorPart.back());
            Scene.fact(how + ": its save is free", !DoorPart.locked(save), "");
            Scene.fact(how + ": its save is as it was, to the byte", files(save).equals(before.get(save)), differ(before.get(save), files(save)));
        });
    }

    private void givenUp() {
        midway("cut1");
        s.act("give it up", () -> { door.cancel(); Scene.fact("given up while it is read: at once nothing is chosen", door.state().stage() == Beyond.Stage.NOTHING, door.state()); });
        untouched("cut1", "given up while it is read");
    }

    private void changedForAnother() {
        midway("cut2");
        d.choose("next");
        s.act("no more waiting", () -> fault = Fault.NONE);
        d.ready("next");
        s.act("look", () -> {
            Scene.fact("changed for another while it is read: the first save is free", !DoorPart.locked("cut2"), "");
            Scene.fact("changed for another while it is read: the first save is as it was, to the byte", files("cut2").equals(before.get("cut2")), differ(before.get("cut2"), files("cut2")));
        });
        d.tables("next", ReadPart::theirs);
        letGo("next");
        held("next");
    }

    private void escape() {
        midway("escape");
        s.act("Escape", () -> Scene.key(256));
        s.ticks(5);
        s.act("look", () -> { Scene.line("escape while a world is read", "screen", String.valueOf(MC.screen), "stage", door.state().stage()); fault = Fault.NONE; });
        s.until("the reading is over", 60, () -> !waits());
        s.ticks(20);
        s.act("Escape again", () -> { if (MC.screen != null) Scene.key(256); });
        d.ready("escape");
        d.tables("escape", ReadPart::theirs);
        letGo("escape");
        held("escape");
    }

    private void aModFails() {
        s.act("a mod that fails", () -> { before.put("broken", files("broken")); fault = Fault.BREAKS; });
        d.choose("broken");
        s.until("the game's own page about it", 120, () -> MC.screen instanceof DatapackLoadFailureScreen);
        s.act("back", () -> MC.screen.children().stream().filter(x -> x instanceof Button b && b.getMessage().equals(CommonComponents.GUI_BACK)).map(Button.class::cast).findFirst().orElseThrow().onPress());
        untouched("broken", "a mod that fails");
        // the same world once more, now that nothing fails
        d.choose("broken");
        d.ready("broken");
        d.tables("broken", ReadPart::theirs);
        letGo("broken");
        held("broken");
    }

    /** The last thing: the game ends with a reading half done. What is left of it is looked at as the game's program ends. */
    private void theWindowIsClosed() {
        midway("closed");
        s.act("close the window", () -> {
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                Scene.fact("window closed while it is read: the save is as it was, to the byte", files("closed").equals(before.get("closed")), differ(before.get("closed"), files("closed")));
                Scene.line("end");
            }, "wicketlook at the end"));
            GLFW.glfwSetWindowShouldClose(MC.getWindow().getWindow(), true);
        });
    }

    // ---------------------------------------------------------------- one more mod

    private void oneMoreMod(AddReloadListenerEvent e) {
        ReloadableServerResources all = e.getServerResources();
        // World Preview reads data too, for no world of this trial
        e.addListener((stage, files, before, after, behind, game) -> stage.wait(Unit.INSTANCE).thenRunAsync(() -> step(all), game));
    }

    private void step(ReloadableServerResources all) {
        threads.add(Thread.currentThread().getName());
        inAStep = true;
        switch (fault) {
            case NONE -> { }
            case LOSES -> lose(all);
            case SLOW -> {
                for (int i = 0; i < 100 && fault == Fault.SLOW; i++) {
                    try { Thread.sleep(50); } catch (InterruptedException x) { throw new IllegalStateException(x); }
                }
            }
            case BREAKS -> throw new IllegalStateException("planted: a mod that can't read its data");
        }
    }

    private static void lose(ReloadableServerResources all) {
        List<RecipeHolder<?>> recipes = new ArrayList<>(all.getRecipeManager().getRecipes());
        recipes.remove(recipes.stream().filter(r -> r.id().getNamespace().equals("minecraft")).min(Comparator.comparing(RecipeHolder::id)).orElseThrow());
        all.getRecipeManager().replaceRecipes(recipes);
        try {
            Field f = ServerAdvancementManager.class.getDeclaredField("advancements");
            f.setAccessible(true);
            @SuppressWarnings("unchecked")
            Map<ResourceLocation, AdvancementHolder> left = new HashMap<>((Map<ResourceLocation, AdvancementHolder>) f.get(all.getAdvancements()));
            left.remove(left.keySet().stream().filter(k -> k.getNamespace().equals("minecraft") && k.getPath().startsWith("recipes/")).min(Comparator.naturalOrder()).orElseThrow());
            f.set(all.getAdvancements(), Map.copyOf(left));
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    // ---------------------------------------------------------------- looking

    private void picture() {
        // without what the trial did itself meanwhile
        long now = System.nanoTime() - Scene.ownTime;
        if (counts) {
            pictures.add((now - last) / 1e6);
            // the picture in which its server starts is the last one of the reading
            if (!"NONE".equals(String.valueOf(DoorPart.field("Beside", null, "stage")))) counts = false;
        }
        last = now;
    }

    private void begin() {
        pictures.clear();
        began = last;
        counts = true;
    }

    private static boolean waits() { return (Boolean) DoorPart.field("Reading", null, "waits"); }

    /** The server of the world behind the door. */
    private static MinecraftServer theirs() { return (MinecraftServer) DoorPart.field("Session", DoorPart.back(), "server"); }

    /** Every file of a save with its size and a sum over what is in it, but the lock, which every opening writes. */
    private static String files(String save) {
        Path all = Path.of("saves", save);
        try (Stream<Path> l = Files.walk(all)) {
            StringBuilder o = new StringBuilder();
            for (Path p : (Collection<Path>) l.filter(Files::isRegularFile).filter(p -> !p.endsWith("session.lock")).sorted().toList()) {
                byte[] b = Files.readAllBytes(p);
                CRC32 sum = new CRC32();
                sum.update(b);
                o.append(all.relativize(p)).append(' ').append(b.length).append(' ').append(Long.toHexString(sum.getValue())).append('\n');
            }
            return o.toString();
        } catch (IOException x) { throw new IllegalStateException(x); }
    }

    private static String differ(String a, String b) {
        Set<String> x = Set.copyOf(a.lines().toList()), y = Set.copyOf(b.lines().toList());
        return x.size() + " files; " + Stream.concat(x.stream().filter(l -> !y.contains(l)).map(l -> "- " + l), y.stream().filter(l -> !x.contains(l)).map(l -> "+ " + l)).limit(8).toList();
    }
}
