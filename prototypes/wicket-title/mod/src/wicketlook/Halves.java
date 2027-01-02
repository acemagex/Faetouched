package wicketlook;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestions;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.extensions.ICommonPacketListener;

/**
 * Two servers and one game: does the half that is left still work once the other one has ended? Mods clean up when a server stops
 * or a connection ends, and most of them take it for the only one there is.
 */
final class Halves {
    private static final Minecraft MC = Minecraft.getInstance();
    /** Fabric's networking for NeoForge: which mods listen to one connection alone. */
    private static final String FABRIC = "org.sinytra.fabric.networking_api.NeoCommonNetworking";
    private static final ResourceLocation BUILDING = ResourceLocation.withDefaultNamespace("village/plains/town_centers/plains_fountain_01");
    /** An answer takes a tick or two. So long is waited for it, in ticks. */
    private static final int PATIENCE = 200;

    private final Scene s;
    private final DoorPart part;
    private CompletableFuture<Suggestions> asked;
    private int waited;
    /** What is listened for in the castle before any world was opened beside it. */
    private Set<String> inCastle;
    /** What is listened for in a world that was opened as always: by the game, and by the world's server. */
    private Set<String> usual, usualServer;

    Halves(Scene s, DoorPart part) {
        this.s = s;
        this.part = part;
    }

    /** The castle, as it is before anything has ended beside it. */
    void castleAtFirst() {
        part.tried("who listens in the castle", () -> inCastle = heard(MC.getConnection()));
        part.tried("the castle's land, asked by a mod's own thread", () -> Scene.fact("control: with no world behind the door such a thread finds the castle's land", Glance.landFor(true).equals("its own, its own, its own"), Glance.landFor(true)));
    }

    /** A world's server has just ended, and the player stands in the castle. */
    void castleStill(String after) {
        answers(after + ": the castle's server");
        part.tried("who listens in the castle now", () -> {
            Set<String> now = heard(MC.getConnection()), lost = new TreeSet<>(inCastle);
            lost.removeAll(now);
            Scene.fact(after + ": mods still listen to the castle as they did at first", lost.isEmpty(), inCastle.size() + " kinds of packet at first, " + now.size() + " now, lost " + lost);
        });
    }

    /** The player stands in a world, and the castle beside it has ended, or there was none. */
    void world(String save) {
        answers(save + ": the world's server");
        part.tried("who listens in the world", () -> {
            Set<String> mine = heard(MC.getConnection());
            DoorPart.onServer(p -> {
                Set<String> its = heard(p.connection);
                if (save.equals("normal1")) {
                    usual = mine;
                    usualServer = its;
                    // otherwise the facts below would hold of nothing
                    if (Scene.PACK) Scene.fact("control: mods listen to single connections", !mine.isEmpty() || !its.isEmpty(), mine + " in the game, " + its + " on the server");
                } else if (usual != null) {
                    Scene.fact(save + ": mods listen to this world as after an ordinary opening", mine.equals(usual) && its.equals(usualServer), mine + " and " + usual + " in the game, " + its + " and " + usualServer + " on the server");
                }
                Vec3i size = p.server.getStructureManager().get(BUILDING).map(t -> t.getSize()).orElse(Vec3i.ZERO);
                Scene.fact(save + ": the world's server can still build a village", size.getX() > 0 && size.getY() > 0, size);
            });
        });
    }

    /** One question there and back: it takes the connection both ways, the server's own thread and the game's. */
    private void answers(String who) {
        boolean[] early = {false};
        part.tried("ask, " + who, () -> {
            waited = 0;
            asked = null;
            asked = MC.getConnection().getSuggestionsProvider().customSuggestion(new CommandContext<Object>(null, "/", Map.of(), null, null, List.of(), StringRange.at(0), null, null, false));
            early[0] = asked.isDone();
        });
        s.until("an answer, " + who, 60, () -> asked == null || asked.isDone() || ++waited > PATIENCE);
        part.tried("look at the answer", () -> {
            boolean came = asked != null && asked.isDone() && !asked.isCompletedExceptionally();
            // one that is there at once would have been given by the game itself
            Scene.fact(who + " answers", came && !early[0], came ? asked.join().getList().size() + " commands, after " + waited + " ticks" : "nothing in " + waited + " ticks");
            asked = null;
        });
    }

    private static Set<String> heard(ICommonPacketListener by) {
        if (!DoorPart.there(FABRIC)) return Set.of();
        try {
            Field f = Class.forName(FABRIC).getDeclaredField("PLAY_REGISTRY");
            f.setAccessible(true);
            Object all = f.get(null);
            Method m = all.getClass().getDeclaredMethod("getLocalReceivers", ICommonPacketListener.class);
            m.setAccessible(true);
            Set<String> names = new TreeSet<>();
            for (Object n : (Set<?>) m.invoke(all, by)) names.add(String.valueOf(n));
            return names;
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }
}
