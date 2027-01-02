package dev.acemagex.wicket.client.door;

import dev.acemagex.wicket.door.Rests;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Queue;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTab;

/**
 * The game's item groups, as the creative inventory shows them. JEI and EMI ask for all of them at once when the player comes into a
 * world, and with many mods that is one picture of half a second. So they are built while the door still loads, a few at a time and with
 * rests, since the player walks about in the hall meanwhile. ModernFix remembers each, and both mods find them ready. Nobody waits for
 * this: whatever isn't built at the step is built then, as ever.
 *
 * <p>Mods fill the groups from what the world has told the game, its settings and tags and its land's registries. All of that is there
 * before the player is, and is asked of "the" world: so this runs with the world's values in the game's fields.
 */
final class Groups {

    /**
     * Off: it gains nothing that can be shown. In the whole pack the slow pictures at the step came to 697 and 825 ms with it, and to 773 and
     * 722 without. The trial turns it on and compares.
     */
    static volatile boolean ahead;

    private final CreativeModeTab.ItemDisplayParameters asked;
    private final Queue<CreativeModeTab> left = new ArrayDeque<>();
    private final Rests rests = new Rests();
    private final long begun = System.nanoTime();
    private final List<Took> took = new ArrayList<>();
    private long worked;

    private record Took(Object group, long ns) {
        @Override
        public String toString() {
            return group + " " + ns / 1_000_000;
        }
    }

    private Groups(final CreativeModeTab.ItemDisplayParameters asked) {
        this.asked = asked;
        // the ordinary ones first: once one of them is built anew, ModernFix forgets the others.
        // Not the search, which gathers them all: it is one piece of up to a tenth of a second, and the player would see that in the hall
        for (final boolean ordinary : new boolean[] {true, false}) {
            BuiltInRegistries.CREATIVE_MODE_TAB.stream().filter(t -> (t.getType() == CreativeModeTab.Type.CATEGORY) == ordinary && t.getType() != CreativeModeTab.Type.SEARCH).forEach(left::add);
        }
    }

    /** With the world's values in the fields. Null: nobody would remember them. */
    static Groups of(final ClientLevel world, final LocalPlayer there) {
        if (!ahead || !OtherMods.remembersGroups()) return null;
        // without an operator's rights: EMI always asks so, and JEI does as long as the world hasn't told the player theirs
        return new Groups(new CreativeModeTab.ItemDisplayParameters(there.connection.enabledFeatures(), false, world.registryAccess()));
    }

    /** Whether this picture is left alone. Asked first, since changing the values in the fields takes time too. */
    boolean rest() {
        return !rests.isOver(System.nanoTime());
    }

    /** Once between two pictures, with the world's values in the fields. False: all are built. */
    boolean goOn() {
        final long from = System.nanoTime();
        long now = from;
        while (!left.isEmpty() && Rests.hasRoom(from, now)) {
            final long before = now;
            final CreativeModeTab t = left.poll();
            try {
                t.buildContents(asked);
            } catch (final RuntimeException | LinkageError e) {
                // it isn't remembered then, and whoever asks for it next builds it
                Sessions.LOG.info("Wicket: the item group {} can't be built before the player is in the world: {}", name(t), e.toString());
            }
            now = System.nanoTime();
            took.add(new Took(name(t), now - before));
        }
        rests.after(from, now);
        worked += now - from;
        if (!left.isEmpty()) return true;
        Sessions.LOG.info("Wicket: {} item groups were built while the door stood before the player, in {} ms with {} ms of work; the slowest, in ms: {}", took.size(), (now - begun) / 1_000_000, worked / 1_000_000,
                took.stream().sorted(Comparator.comparingLong(Took::ns).reversed()).limit(8).toList());
        return false;
    }

    private static Object name(final CreativeModeTab t) {
        return BuiltInRegistries.CREATIVE_MODE_TAB.getKey(t);
    }
}
