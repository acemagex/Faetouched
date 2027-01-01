package dev.acemagex.cantrip.test;

import static dev.acemagex.cantrip.test.StaffRows.data;
import static dev.acemagex.cantrip.test.StaffRows.give;
import static dev.acemagex.cantrip.test.StaffRows.slice;
import static dev.acemagex.cantrip.test.StaffRows.staff;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.MadeParts;
import dev.acemagex.cantrip.staff.PairWords;
import dev.acemagex.cantrip.staff.PartsValue;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.cantrip.station.PageItems;
import dev.acemagex.cantrip.station.Pages;
import dev.acemagex.cantrip.station.Words;
import dev.acemagex.cantrip.test.Rows.Row;
import dev.acemagex.heddle.api.ClaimPlace;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.InputClaim;
import dev.acemagex.heddle.api.InputClaimRequest;
import dev.acemagex.heddle.api.InputClaims;
import dev.acemagex.heddle.api.PickButton;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;

/** A recipe viewer's pages and the recharge sites, and what other rows lean on: a player who knows cuts, and raw gems. A raw J1 is an
 *  amethyst shard here. */
final class StationRows {

    private StationRows() {
    }

    static void add(final Map<String, Consumer<Row>> rows) {
        rows.put("site-recharge", StationRows::site);
        rows.put("recipe-pages", StationRows::pages);
    }

    /** A recipe viewer's pages over the slice: each has something to show that the game has, and a cut not learned is not named. */
    private static void pages(final Row r) {
        r.then(1, () -> {
            final Definitions defs = Cantrip.definitions();
            final Pages.Sent sent = new Pages.Sent(PartsValue.of(defs), PairWords.of(defs), MadeParts.of(defs));
            final List<Pages.Page> all = Pages.all(sent);
            r.equal(defs.spells().values().stream().filter(s -> s.gem().isPresent()).count() + defs.frames().size() + defs.woods().size() + defs.enchantments().size() + defs.glyphs().size(),
                    (long) all.size(), "pages");
            r.equal(List.of(Cantrip.id("test_cutting_block")), PageItems.cuttingBlocks().stream().map(w -> BuiltInRegistries.ITEM.getKey(w.getItem())).toList(), "where the pages say that a gem is cut");
            for (final Pages.Page p : all) {
                r.check(!Pages.named(p, defs.spells().keySet()) || Pages.lines(p, sent, defs.spells().keySet()).size() > 1, p + " says nothing but its name");
                if (p.kind() == Pages.Kind.CUT) {
                    r.check(!PageItems.from(p).isEmpty(), p + " shows no raw gem");
                    r.equal(Optional.of(p.of()), PageItems.cut(sent.parts(), p.of(), true).map(g -> g.get(CantripItems.CUT_GEM.get()).spell()), "the gem on " + p);
                    r.equal(List.of(false, true), PageItems.gems(sent.parts(), p.of()).stream().map(g -> g.has(CantripItems.CUT_GEM.get())).toList(), "a spell on each gem of " + p + ", the bare one first");
                } else {
                    r.check(PageItems.staves(p).stream().anyMatch(s -> s.is(BuiltInRegistries.ITEM.get(CantripItems.TEST_STAFF)) && !s.get(CantripItems.STAFF.get()).equals(StaffData.BARE)),
                            p + " shows no staff with it");
                }
            }
            all.forEach(p -> Pages.lines(p, sent, Set.of()).forEach(l -> defs.spells().keySet().forEach(s -> r.check(!l.text().getString().contains(Words.name("spell", s).getString()),
                    p + " names " + s + " to one who has not learned it: " + l.text().getString()))));
            final Pages.Page tagged = new Pages.Page(Pages.Kind.WOOD, slice("w1"), Optional.of(new Defs.Things(List.of(), Optional.of(ResourceLocation.withDefaultNamespace("oak_logs")))));
            r.equal(Set.of(Items.OAK_LOG, Items.OAK_WOOD, Items.STRIPPED_OAK_LOG, Items.STRIPPED_OAK_WOOD),
                    PageItems.from(tagged).stream().map(ItemStack::getItem).collect(Collectors.toSet()), "the logs of a wood that names a tag");
        });
    }

    static void know(final ServerPlayer p, final String... spells) {
        final Set<ResourceLocation> known = new TreeSet<>();
        for (final String s : spells) known.add(slice(s));
        CantripItems.CASTER.update(p, c -> c.withKnown(known));
    }

    static ItemStack raw(final int count) {
        final ItemStack s = new ItemStack(Items.AMETHYST_SHARD, count);
        s.set(DataComponents.CUSTOM_NAME, Component.literal("flawed"));                      // what another mod might have put on it
        return s;
    }

    /** A pack's shrine fills the staff in hand by each spell's profile; not one in the bag, and not at a place a stint has claimed. */
    private static void site(final Row r) {
        final ServerPlayer p = r.player("site").player;
        r.then(5, () -> {
            give(r, p, data("s3"));
            final BlockPos shrine = r.floor.offset(2, 1, 0);
            r.level.setBlockAndUpdate(shrine, Blocks.LAPIS_BLOCK.defaultBlockState());
            WorldRows.look(p, shrine.getCenter());
            final Runnable use = () -> p.gameMode.useItemOn(p, r.level, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(shrine.getCenter(), Direction.UP, shrine, false));
            r.staves.of(p.getUUID()).spend(slice("s3"), 0, Optional.empty(), false, 0);
            final InputClaim c = HeddleApi.inputClaims().claim(new InputClaimRequest(Cantrip.id("test"), r.level, new ClaimPlace.Blocks(Set.of(shrine)), InputClaims.STINT_BAND, Set.of(PickButton.USE)));
            use.run();
            r.equal(1, r.staves.of(p.getUUID()).state(slice("s3")).spent(), "spent after using a block of the tag that a stint has claimed");
            c.stop();
            use.run();
            r.equal(0, r.staves.of(p.getUUID()).state(slice("s3")).spent(), "spent after using a block of the tag");
            r.check(p.containerMenu == p.inventoryMenu, "it opened something");
            r.staves.of(p.getUUID()).spend(slice("s3"), 0, Optional.empty(), false, 0);
            r.staves.write(p);
            final ItemStack mine = p.getMainHandItem();
            p.getInventory().setItem(20, mine);
            p.setItemInHand(InteractionHand.MAIN_HAND, staff(data("s3")));
            use.run();
            r.staves.look(p);
            r.equal(1, r.staves.of(p.getUUID()).state(slice("s3")).spent(), "filled in the bag, with another staff in hand");
        });
    }
}
