package dev.acemagex.cantrip.test;

import static dev.acemagex.cantrip.test.StaffRows.slice;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.test.Rows.Row;
import dev.acemagex.cantrip.workshop.ReadingEntity;
import dev.acemagex.helve.api.Answer;
import dev.acemagex.helve.api.Page;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.api.Use;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;

/** The reading stand on a real server: whose book is open where, and that it names no cut its reader has not found. */
final class ReadingRows {

    private ReadingRows() {
    }

    static void add(final Map<String, Consumer<Row>> rows) {
        rows.put("reading-turn", ReadingRows::turn);
        rows.put("reading-found", ReadingRows::found);
    }

    private static BlockPos place(final Row r) {
        final BlockPos at = r.floor.offset(0, 1, 2);
        r.level.setBlockAndUpdate(at, BuiltInRegistries.BLOCK.get(Cantrip.id("test_reading_stand")).defaultBlockState());
        return at;
    }

    private static ReadingEntity at(final Row r, final BlockPos at) {
        return (ReadingEntity) r.level.getBlockEntity(at);
    }

    /** A short click, as Helve does it. Whether it did anything. */
    private static boolean press(final ReadingEntity stand, final ServerPlayer p, final String part) {
        final Use use = new Use(p, new SurfaceId(Cantrip.id("reading_stand"), stand.getBlockPos()), part, Use.Phase.PRESS);
        final Answer may = stand.hands().mayUse(use);
        if (!may.yes()) return false;
        stand.hands().used(use);
        stand.hands().used(use.at(Use.Phase.END));
        return true;
    }

    private static String title(final ReadingEntity stand, final ServerPlayer p) {
        return StandRows.say(stand.hands().page(p, "right").title());
    }

    private static void turn(final Row r) {
        final ServerPlayer p = r.player("reader").player;
        final ServerPlayer q = r.player("readertwo").player;
        final BlockPos[] pos = new BlockPos[1];
        r.then(5, () -> pos[0] = place(r)).then(5, () -> {
            final ReadingEntity stand = at(r, pos[0]);
            final String first = title(stand, p);
            r.check(!press(stand, p, "left"), "there is a leaf before the first");
            r.check(press(stand, p, "right") && !title(stand, p).equals(first), "a click on the right half turns no leaf");
            r.equal(first, title(stand, q), "the leaf of another reader after that");
            r.check(press(stand, p, "left"), "a click on the left half is refused at the second leaf");
            r.equal(first, title(stand, p), "the leaf after turning on and back");

            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LAPIS_LAZULI));
            r.check(press(stand, p, "left") && title(stand, p).contains("gem.cantrip_test.j2"), "a gem in the hand does not open its own leaf: " + title(stand, p));
            r.check(press(stand, p, "right") && !title(stand, p).contains("gem.cantrip_test.j2"), "with the gem in the hand the book can't be turned on");
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

            r.check(press(stand, p, "mark_1") && title(stand, p).contains("glyph."), "the second bookmark does not open the glyphs: " + title(stand, p));
            r.check(!press(stand, p, "mark_1"), "the bookmark does something at the leaf it opens");
            final String glyphs = title(stand, p);
            r.check(press(stand, p, "right") && press(stand, p, "mark_1"), "the bookmark does nothing further on in its own chapter");
            r.equal(glyphs, title(stand, p), "the leaf it opens from there");
            r.check(press(stand, p, "mark_2") && title(stand, p).contains("station.worn"), "the last bookmark does not open what is worn: " + title(stand, p));
            r.check(!press(stand, p, "right"), "there is a leaf after the last");
            r.check(!stand.hands().page(p, "right").isEmpty(), "with nothing worn the last leaf is blank");

            StandRows.guarded = pos[0];
            try {
                r.check(!press(stand, p, "left"), "a leaf is turned where somebody guards the land");
            } finally {
                StandRows.guarded = null;
            }
            WorldRows.look(q, pos[0].getCenter());
            q.gameMode.useItemOn(q, r.level, q.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(pos[0].getCenter(), Direction.UP, pos[0], false));
            r.check(!title(stand, q).equals(first), "a click on the block itself turns no leaf");
        });
    }

    /** Every name on a page or among some words: a cut's is told by its whole key, since one may begin as another does. */
    private static void names(final List<Component> said, final Set<String> into) {
        for (final Component c : said) into.addAll(List.of(StandRows.say(c).split("[^a-z0-9_.]+")));
    }

    private static void names(final Page page, final Set<String> into) {
        names(List.of(page.title()), into);
        page.rows().forEach(row -> names(row, into));
    }

    private static void found(final Row r) {
        final ServerPlayer p = r.player("finder").player;
        final BlockPos[] pos = new BlockPos[1];
        r.then(5, () -> pos[0] = place(r)).then(5, () -> {
            final ReadingEntity stand = at(r, pos[0]);
            StationRows.know(p, "s1");
            final Set<String> named = new TreeSet<>();
            int leaves = 1;
            for (; leaves < 200; leaves++) {
                names(stand.hands().page(p, "right"), named);
                names(stand.hands().look(p, "right").words(), named);
                if (!press(stand, p, "right")) break;
            }
            for (final String mark : List.of("mark_0", "mark_1", "mark_2")) names(stand.hands().page(p, mark), named);
            r.check(leaves > 5 && leaves < 200, leaves + " leaves");
            for (final ResourceLocation spell : Cantrip.definitions().spells().keySet()) {
                if (Cantrip.definitions().spells().get(spell).gem().isEmpty()) continue;
                final boolean there = named.stream().anyMatch(n -> n.endsWith("spell." + spell.getNamespace() + "." + spell.getPath()));
                r.equal(spell.equals(slice("s1")), there, "whether " + spell + " is named to who has found S1 alone");
            }
            r.check(named.stream().anyMatch(n -> n.endsWith("codex.unknown")), "the cuts not found are not counted");
        });
    }
}
