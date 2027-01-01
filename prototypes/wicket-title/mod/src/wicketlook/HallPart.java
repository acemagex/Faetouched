package wicketlook;

import dev.acemagex.wicket.client.door.Beyond;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.connection.ConnectionType;

/**
 * The game's item groups are built while the door loads, and the player walks in the hall meanwhile (Wicket's Groups). Four copies of
 * one world are gone through, by turns with that and without: what it costs the pictures of the hall, what it saves at the step, and
 * whether every group holds what it holds when it is built anew in the world.
 */
final class HallPart {
    private static final Minecraft MC = Minecraft.getInstance();
    /** By turns, and the same both ways round: a later world of a start is slower than the first. */
    private static final boolean[] AHEAD = {true, false, false, true};

    /** The hall is looked at for so long from the moment in which a player is in the world behind the door. */
    private static final long HALL = 5_000_000_000L;
    /** The game remembers them only with ModernFix. */
    private final boolean remembered = List.of(CreativeModeTab.class.getDeclaredFields()).stream().anyMatch(f -> f.getName().equals("mfix$oldParameters"));

    private record Built(List<ItemStack> shown, List<ItemStack> searched) {
        static Built of(CreativeModeTab t) { return new Built(List.copyOf(t.getDisplayItems()), List.copyOf(t.getSearchTabDisplayItems())); }
        /** The very same things: a group that is built anew makes new ones. Its list says nothing, since a mod of the pack hands out another at each question. */
        boolean isStill(CreativeModeTab t) {
            Iterator<ItemStack> now = t.getDisplayItems().iterator();
            for (ItemStack x : shown) if (!now.hasNext() || now.next() != x) return false;
            return !now.hasNext();
        }
        boolean like(Built o) { return sent(shown).equals(sent(o.shown)) && sent(searched).equals(sent(o.searched)); }
    }

    /** What can't be sent in the world whose values lie in the game's fields, as an enchantment of the castle's can't. */
    private static final String FOREIGN = "can't be sent: ";

    /**
     * Each thing as the world would send it. NeoForge calls two entries of a registry equal if they have the same name, so an enchantment
     * of the castle's passes for the world's, while the world has no number for it: comparing the things themselves shows no such fault.
     */
    private static List<String> sent(List<ItemStack> things) {
        List<String> l = new ArrayList<>(things.size());
        for (ItemStack t : things) {
            RegistryFriendlyByteBuf b = new RegistryFriendlyByteBuf(Unpooled.buffer(), MC.level.registryAccess(), ConnectionType.NEOFORGE);
            try {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(b, t);
                l.add(ByteBufUtil.hexDump(b));
            } catch (RuntimeException e) {
                l.add(FOREIGN + BuiltInRegistries.ITEM.getKey(t.getItem()) + " " + e.getMessage());
            } finally {
                b.release();
            }
        }
        return l;
    }

    private static List<String> foreign(Map<CreativeModeTab, Built> all) {
        return all.values().stream().flatMap(b -> sent(b.shown()).stream()).filter(x -> x.startsWith(FOREIGN)).toList();
    }

    private final Scene s;
    private final DoorPart d;
    private final Beyond door;
    private final List<Double> pictures = new ArrayList<>();
    private final List<Held> building = new ArrayList<>();

    /** A picture, and how much of it was Wicket's building, in ms. */
    private record Held(double all, double built) {
        boolean pushedOver(double ms) { return all > ms && all - built <= ms; }
        @Override
        public String toString() { return round(all) + " of which " + round(built); }
    }
    private long worked;
    private boolean counts;
    private long last, builtAt, joinedAt;
    private Map<CreativeModeTab, Built> taken = Map.of();

    HallPart(Scene s, DoorPart d) {
        this.s = s;
        this.d = d;
        door = d.door;
    }

    void play() {
        s.first();
        s.act("listen", () -> NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> picture()));
        d.copies = List.of("hall1", "hall2", "hall3", "hall4", "hall5");
        d.source();
        s.lend();
        s.in("before the door");
        s.ticks(100);
        servers();
        s.act("the hall alone", this::begin);
        s.ticks(60);
        s.act("the hall alone", () -> end("nothing loads", false));
        for (int i = 0; i < AHEAD.length; i++) {
            s.section++;
            world("hall" + (i + 1), AHEAD[i]);
        }
        s.section++;
        givenUp("hall5");
        s.act("without the castle", () -> { Scene.config("CASTLE", false); s.castle.end(); MC.level.disconnect(); MC.disconnect(); Scene.title(); });
        s.until("the title", 60, () -> MC.level == null && Scene.is("TitleScreen"));
        s.ticks(20);
        d.written("hall5");
        // EMI and others of the pack keep the last world after an ordinary opening too
        if (!DoorPart.there("dev.emi.emi.runtime.EmiReloadManager")) s.act("what the game still holds", () -> Scene.fact("with nothing open any more, the game has let go of every world, of the one given up too", Digest.lands == 0, Digest.lands + " lands; " + Digest.dumpedIfAny()));
    }

    // ---------------------------------------------------------------- the parts

    private void world(String save, boolean ahead) {
        s.act("the castle may sleep", () -> { Scene.keep("ALWAYS"); DoorPart.set("Groups", "ahead", ahead); taken = Map.of(); });
        d.choose(save);
        s.until(save + ": its player is there", 120, () -> Set.of("JOINED", "READY").contains(stage()));
        s.act("the hall from here on", () -> { begin(); joinedAt = System.nanoTime(); builtAt = 0; });
        d.ready(save);
        s.until(save + ": nothing is built any more", 30, () -> groups() == null && System.nanoTime() - joinedAt > HALL);
        s.act("the hall", () -> {
            end(save, ahead);
            if (!ahead || !remembered) return;
            Scene.fact(save + ": the groups were built before the step", builtAt != 0, (builtAt - joinedAt) / 1_000_000 + " ms after the player was there");
            Scene.own(() -> taken = all());
            // it is left for the step
            taken.keySet().removeIf(t -> t.getType() == CreativeModeTab.Type.SEARCH);
        });
        if (save.equals("hall2")) sharpness();
        d.cross(save, false);
        s.ticks(200);
        s.until("EMI is ready", 120, DoorPart::emiReady);
        if (ahead) s.act("the groups", () -> compare(save));
        d.leavesTheDoor();
        d.goOut(save, false);
        s.standsIn("after " + save);
        s.flown("after " + save);
        d.written(save);
        s.ticks(60);
    }

    /** Coming into the castle has the game write the list of servers anew, and the castle stands on none. */
    private void servers() {
        Path list = MC.gameDirectory.toPath().resolve("servers.dat");
        ServerData other = new ServerData("The trial's own", "127.0.0.1:1", ServerData.Type.OTHER);
        Object[] was = {null};
        // as a player has it: one server on the list
        s.act("a list of servers", () -> { ServerList l = new ServerList(MC); l.load(); if (l.get(other.ip) == null) l.add(other, false); l.save(); was[0] = written(list); });
        s.ticks(20);
        s.act("what the game does on the way into the castle", () -> ServerList.saveSingleServer(MC.getCurrentServer()));
        s.ticks(20);
        s.act("the list", () -> { Scene.fact("the game doesn't write the list of servers for the castle's sake", was[0].equals(written(list)) && DoorPart.field("Beside", null, "castle") == MC.getCurrentServer(), was[0]); ServerList.saveSingleServer(other); });
        s.ticks(20);
        s.act("the list", () -> Scene.fact("control: for a server of the player's it does", !was[0].equals(written(list)), written(list)));
    }

    private static String written(Path f) {
        try { return Files.getLastModifiedTime(f).toMillis() + ", " + Files.size(f) + " bytes"; } catch (IOException x) { return String.valueOf(x); }
    }

    private static final double[] SHARPNESS = {1, 0.85, 0.7, 0.7, 0.85, 1};

    /** The open door from one spot, drawn finer and coarser, in a window as large as most: how it looks, and what each costs. There and back again, since a game gets faster or slower by itself. */
    private void sharpness() {
        boolean[] packs = {DoorPart.there("net.irisshaders.iris.Iris")};
        s.act("a large window", () -> MC.getWindow().setWindowed(1920, 1080));
        for (int i = 0; i < SHARPNESS.length; i++) {
            double share = SHARPNESS[i];
            boolean again = i >= 3;
            s.act("the door at " + share, () -> Scene.config("DOOR_SHARPNESS", share));
            s.ticks(80);
            s.act("from here on", this::begin);
            s.ticks(100);
            s.act("the door", () -> {
                counts = false;
                double sum = pictures.stream().mapToDouble(x -> x).sum();
                List<Double> p = pictures.stream().sorted().toList();
                Scene.line("sharpness", "share", share, "again", again, "rate", round(pictures.size() * 1000 / sum), "usual", round(p.get(p.size() / 2)), "window", MC.getMainRenderTarget().width + " by " + MC.getMainRenderTarget().height,
                        "shaders", packs[0] && DoorPart.packInUse());
                if (!again) Scene.shot("sharpness-" + Math.round(share * 100));
            });
        }
        s.act("as shipped, in the usual window", () -> { Scene.config("DOOR_SHARPNESS", 1.0); MC.getWindow().setWindowed(1280, 720); });
        s.ticks(40);
    }

    /** In the middle of the building. */
    private void givenUp(String save) {
        s.act("with the building", () -> DoorPart.set("Groups", "ahead", true));
        d.choose(save);
        s.until(save + ": its player is there", 120, () -> Set.of("JOINED", "READY").contains(stage()));
        s.act("give it up", () -> { 
            // with few mods all of it is over before anybody could
            if (Scene.PACK) Scene.fact(save + ": it was given up while the groups were built", groups() != null, groups());
            door.cancel();
        });
        s.until("it is closed", 90, () -> DoorPart.back() == null);
        s.ticks(40);
        s.act("look", () -> Scene.fact(save + ": given up, and the castle goes on", door.inCastle() && door.state().stage() == Beyond.Stage.NOTHING, door.state()));
    }

    // ---------------------------------------------------------------- the pictures

    private void picture() {
        // without what the trial did itself meanwhile
        long now = System.nanoTime() - Scene.ownTime;
        Object g = groups();
        long all = g == null ? 0 : (Long) DoorPart.field("Groups", g, "worked");
        // at the last of them it is gone already, and what that took stands in Wicket's own line
        double built = g == null ? 0 : (all - worked) / 1e6;
        worked = all;
        if (counts && last != 0) { pictures.add((now - last) / 1e6); if (built > 0) building.add(new Held((now - last) / 1e6, built)); }
        last = now;
        if (counts && builtAt == 0 && DoorPart.back() != null && groups() == null) builtAt = System.nanoTime();
    }

    private void begin() {
        pictures.clear();
        building.clear();
        last = 0;
        worked = 0;
        counts = true;
    }

    private void end(String save, boolean ahead) {
        counts = false;
        double[] sum = {0};
        // the same time of each, however long the rest took
        List<Double> p = pictures.stream().filter(x -> (sum[0] += x) < HALL / 1e6).sorted().toList();
        if (p.isEmpty()) { Scene.fact(save + ": the hall was drawn", false, ""); return; }
        Scene.line("hall", "save", save, "ahead", ahead, "pictures", p.size(), "usual", round(p.get(p.size() / 2)), "slow20", round(p.get(p.size() * 19 / 20)), "longest", round(p.getLast()),
                "over33", p.stream().filter(x -> x > 33).count(), "over50", p.stream().filter(x -> x > 50).count(), "seconds", round(p.stream().mapToDouble(x -> x).sum() / 1000),
                "slowest", p.reversed().stream().limit(8).map(HallPart::round).toList(),
                "built", building.size(), "pushedOver33", building.stream().filter(x -> x.pushedOver(33)).count(), "pushedOver50", building.stream().filter(x -> x.pushedOver(50)).count(),
                "slowestBuilt", building.stream().sorted(Comparator.comparingDouble(Held::all).reversed()).limit(12).map(Held::toString).toList());
    }

    private static double round(double x) { return Math.round(x * 10) / 10.0; }

    // ---------------------------------------------------------------- the groups

    // the listeners run in the order in which they came, so what Wicket builds in this very moment counts for the picture that it holds up
    private static String stage() { return String.valueOf(DoorPart.field("Beside", null, "stage")); }

    private static Object groups() {
        Object back = DoorPart.back();
        return back == null ? null : DoorPart.field("Session", back, "groups");
    }

    private static String name(CreativeModeTab t) { return String.valueOf(BuiltInRegistries.CREATIVE_MODE_TAB.getKey(t)); }

    /** As the game does it: the ordinary ones, and then those that gather them. */
    private static List<CreativeModeTab> inOrder() {
        List<CreativeModeTab> l = new ArrayList<>(BuiltInRegistries.CREATIVE_MODE_TAB.stream().toList());
        l.sort(Comparator.comparing(t -> t.getType() != CreativeModeTab.Type.CATEGORY));
        return l;
    }

    private static Map<CreativeModeTab, Built> all() {
        Map<CreativeModeTab, Built> m = new LinkedHashMap<>();
        for (CreativeModeTab t : inOrder()) m.put(t, Built.of(t));
        return m;
    }

    /** Built anew in the session whose values lie in the game's fields, and how long each took. Asked first with an operator's rights, or ModernFix answers from memory. */
    private static Map<String, Double> anew() {
        Map<String, Double> ms = new LinkedHashMap<>();
        for (boolean rights : new boolean[] {true, false}) {
            CreativeModeTab.ItemDisplayParameters asked = new CreativeModeTab.ItemDisplayParameters(MC.player.connection.enabledFeatures(), rights, MC.level.registryAccess());
            for (CreativeModeTab t : inOrder()) {
                long from = System.nanoTime();
                try { t.buildContents(asked); } catch (RuntimeException | LinkageError e) { Scene.line("group failed", "name", name(t), "rights", rights, "why", e.toString()); }
                if (!rights) ms.put(name(t), (System.nanoTime() - from) / 1e6);
            }
        }
        return ms;
    }

    private void compare(String save) {
        if (!remembered) return;
        List<String> again = taken.entrySet().stream().filter(e -> !e.getValue().isStill(e.getKey())).map(e -> name(e.getKey())).toList();
        Scene.fact(save + ": none of the groups was built again at the step", again.isEmpty(), again.size() + " of " + taken.size() + ": " + again.stream().limit(12).toList());
        // planted: what the castle's session makes of them. The player's own world comes after it, so the game is left as it was
        Object castle = DoorPart.back();
        Map<CreativeModeTab, Built> castles = new LinkedHashMap<>();
        if (castle != null) inSession(castle, () -> { anew(); castles.putAll(all()); });
        List<String> others = differ(castles), notOurs = foreign(taken), castlesOwn = foreign(castles);
        String seeds = taken.entrySet().stream().filter(e -> name(e.getKey()).startsWith("agricraft:")).map(e -> name(e.getKey()) + " " + e.getValue().shown().size() + ", in the castle " + (castles.containsKey(e.getKey()) ? castles.get(e.getKey()).shown().size() : "?")).toList().toString();
        Scene.fact(save + ": control: built in the castle's session they are others", castle != null && !others.isEmpty(), others.size() + " of " + castles.size() + " differ, and " + castlesOwn.size() + " things can't be sent in the world: " + castlesOwn.stream().limit(3).toList() + "; " + seeds);
        anew();
        Map<CreativeModeTab, Built> once = all();
        Map<String, Double> ms = anew();
        Map<CreativeModeTab, Built> fresh = all();
        Scene.fact(save + ": control: a group built anew holds new things", taken.entrySet().stream().filter(e -> !e.getValue().shown().isEmpty()).noneMatch(e -> e.getValue().isStill(e.getKey())), "");
        // a thing that comes out otherwise each time it is built, as one with a number drawn by lot, says nothing about us. But nothing else in its group may differ
        Map<CreativeModeTab, String> unsteady = new LinkedHashMap<>();
        once.forEach((t, b) -> { if (!b.like(fresh.get(t))) unsteady.put(t, name(t) + ": " + first(b, fresh.get(t))); });
        List<String> wrong = taken.entrySet().stream().filter(e -> !unsteady.containsKey(e.getKey()) && !fresh.get(e.getKey()).like(e.getValue())).map(e -> name(e.getKey()) + ": " + first(e.getValue(), fresh.get(e.getKey()))).toList();
        unsteady.keySet().retainAll(taken.keySet());
        List<String> lost = unsteady.keySet().stream().filter(t -> !places(once.get(t), fresh.get(t)).containsAll(places(taken.get(t), fresh.get(t)))).map(HallPart::name).toList();
        Scene.fact(save + ": a group with things drawn by lot differs in those alone", lost.isEmpty(), lost + "; drawn by lot: " + unsteady.keySet().stream().map(t -> name(t) + " " + places(once.get(t), fresh.get(t)).size()).toList());
        int things = taken.values().stream().mapToInt(b -> b.shown().size()).sum();
        Scene.fact(save + ": every group holds what it holds when it is built in the world", wrong.isEmpty() && things > 500, wrong.size() + " of " + taken.size() + " differ, " + things + " things: " + wrong.stream().limit(12).toList());
        Scene.line("unsteady", "save", save, "groups", List.copyOf(unsteady.values()));
        List<String> ever = foreign(fresh);
        Scene.fact(save + ": none of them holds a thing that the world can't send, but for those it never can", notOurs.equals(ever), notOurs.size() + ", and built in the world " + ever.size() + ": " + notOurs.stream().limit(3).toList());
        Scene.line("groups", "save", save, "ms", round(ms.values().stream().mapToDouble(x -> x).sum()), "slowest", ms.entrySet().stream().sorted(Map.Entry.<String, Double>comparingByValue().reversed()).limit(12).map(e -> e.getKey() + " " + round(e.getValue())).toList());
    }

    /** Every place where two differ. Another number of things is a place of its own. */
    private static Set<String> places(Built a, Built b) {
        Set<String> all = new java.util.TreeSet<>();
        for (boolean search : new boolean[] {false, true}) {
            List<String> x = sent(search ? a.searched() : a.shown()), y = sent(search ? b.searched() : b.shown());
            if (x.size() != y.size()) all.add((search ? "search " : "") + x.size() + " and " + y.size() + " things");
            for (int i = 0; i < Math.min(x.size(), y.size()); i++) if (!x.get(i).equals(y.get(i))) all.add((search ? "search " : "") + i);
        }
        return all;
    }

    /** The first place where two differ. */
    private static String first(Built a, Built b) {
        List<String> x = sent(a.shown()), y = sent(b.shown());
        for (int i = 0; i < Math.min(x.size(), y.size()); i++) if (!x.get(i).equals(y.get(i))) return "number " + i + " " + a.shown().get(i) + " " + a.shown().get(i).getComponentsPatch() + " and " + b.shown().get(i) + " " + b.shown().get(i).getComponentsPatch();
        return x.size() + " and " + y.size() + " things, and " + a.searched().size() + " and " + b.searched().size() + " for the search";
    }

    private List<String> differ(Map<CreativeModeTab, Built> others) {
        return taken.entrySet().stream().filter(e -> others.containsKey(e.getKey()) && !others.get(e.getKey()).like(e.getValue()))
                .map(e -> name(e.getKey()) + " (" + e.getValue().shown().size() + "/" + e.getValue().searched().size() + " taken, " + others.get(e.getKey()).shown().size() + "/" + others.get(e.getKey()).searched().size() + ")").toList();
    }

    private static void inSession(Object session, Runnable r) {
        try {
            Method m = Class.forName("dev.acemagex.wicket.client.door.Sessions").getDeclaredMethod("in", session.getClass(), Runnable.class);
            m.setAccessible(true);
            m.invoke(null, session, r);
        } catch (InvocationTargetException x) { throw new IllegalStateException(x.getCause()); } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }
}
