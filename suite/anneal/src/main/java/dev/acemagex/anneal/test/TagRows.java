package dev.acemagex.anneal.test;

import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * A tag named in a file's own predicate is known when the server first starts, before the game fills its tags ({@code inline-tag}).
 * Asked of what loaded then: at a reload the tags of the load before are there. The work file and its tag, which no other file names,
 * are in the folder {@code anneal_test/} of the jar, server data under the test switch alone.
 */
public final class TagRows {

    private static final ResourceLocation WORK = ResourceLocation.fromNamespaceAndPath("anneal_test", "inline_tag");
    private static volatile Optional<Outcome> started = Optional.empty();

    private TagRows() {
    }

    public static void onAddPackFinders(final AddPackFindersEvent e) {
        if (e.getPackType() != PackType.SERVER_DATA) return;
        e.addPackFinders(ResourceLocation.fromNamespaceAndPath("anneal", "anneal_test"), PackType.SERVER_DATA,
                Component.literal("Anneal's test data"), PackSource.BUILT_IN, true, Pack.Position.TOP);
    }

    public static void started(final ServerStartedEvent e) {
        started = AnnealData.finish(WORK);
    }

    static void register(final Map<String, Consumer<Scene>> rows) {
        rows.put("inline-tag", TagRows::inlineTag);
    }

    private static void inlineTag(final Scene s) {
        s.check(started.isPresent(), "its file was refused as the server started: the log says why");
        s.check(named(s, Items.STICK), "an item in the tag is not found in it");
        s.check(!named(s, Items.STONE), "an item outside the tag is found in it");
        s.ok("");
    }

    /** Whether the work's finish, made with this in hand, gives its result a name, as it does for an item in the tag. */
    private static boolean named(final Scene s, final Item held) {
        final ItemStack made = new ItemStack(Items.BRICK);
        started.orElseThrow().apply(RuleContext.of(s.level).item(new ItemStack(held)).build(), Outputs.ofItems(List.of(made)));
        return made.has(DataComponents.CUSTOM_NAME);
    }
}
