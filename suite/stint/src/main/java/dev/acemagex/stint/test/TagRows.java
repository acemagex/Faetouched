package dev.acemagex.stint.test;

import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.data.StintData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * A tag named in a file's own predicate is known when the server first starts, before the game fills its tags (0.24.1,
 * {@code inline-tag}). Asked of what loaded then: at a reload the tags of the load before are there. The file and its tag, which no
 * other file names, are in the folder {@code stint_test/} of the jar, server data under the test switch alone. Internal: test only.
 */
public final class TagRows {

    private static final ResourceLocation FILE = ResourceLocation.fromNamespaceAndPath("stint_test", "inline_tag");
    private static volatile StintData started = StintData.EMPTY;

    private TagRows() {
    }

    public static void onAddPackFinders(final AddPackFindersEvent e) {
        if (e.getPackType() != PackType.SERVER_DATA) return;
        e.addPackFinders(ResourceLocation.fromNamespaceAndPath("stint", "stint_test"), PackType.SERVER_DATA,
                Component.literal("Stint's test data"), PackSource.BUILT_IN, true, Pack.Position.TOP);
    }

    public static void started(final ServerStartedEvent e) {
        started = Stint.data();
    }

    static boolean run(final ServerLevel level, final String row) {
        if (!row.equals("inline-tag")) return false;
        final String why = wrong(level);
        if (why == null) CarveRows.ok(row);
        else CarveRows.fail(row, why);
        return true;
    }

    private static String wrong(final ServerLevel level) {
        final Condition needs = started.sequence(FILE).flatMap(s -> s.steps().getFirst().needs()).orElse(null);
        if (needs == null) return "its file was refused: " + started.refused().stream().filter(r -> r.contains(FILE.toString())).toList();
        final boolean stick = needs.test(RuleContext.of(level).item(new ItemStack(Items.STICK)).build()).passed();
        final boolean stone = needs.test(RuleContext.of(level).item(new ItemStack(Items.STONE)).build()).passed();
        return stick && !stone ? null : "an item in the tag passes: " + stick + ", and one outside it: " + stone;
    }
}
