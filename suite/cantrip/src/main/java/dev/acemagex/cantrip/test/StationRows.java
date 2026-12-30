package dev.acemagex.cantrip.test;

import static dev.acemagex.cantrip.test.StaffRows.data;
import static dev.acemagex.cantrip.test.StaffRows.gem;
import static dev.acemagex.cantrip.test.StaffRows.give;
import static dev.acemagex.cantrip.test.StaffRows.on;
import static dev.acemagex.cantrip.test.StaffRows.slice;
import static dev.acemagex.cantrip.test.StaffRows.staff;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.engine.CastRecord;
import dev.acemagex.cantrip.engine.Loadout;
import dev.acemagex.cantrip.engine.ResolvedSpell;
import dev.acemagex.cantrip.engine.StatDef;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.MadeParts;
import dev.acemagex.cantrip.staff.PairWords;
import dev.acemagex.cantrip.staff.PartsValue;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.cantrip.station.PageItems;
import dev.acemagex.cantrip.station.Pages;
import dev.acemagex.cantrip.station.StationEntity;
import dev.acemagex.cantrip.station.StationRequest;
import dev.acemagex.cantrip.station.StationRequest.Act;
import dev.acemagex.cantrip.station.StationView;
import dev.acemagex.cantrip.station.StationView.Would;
import dev.acemagex.cantrip.station.Stations;
import dev.acemagex.cantrip.station.Words;
import dev.acemagex.cantrip.test.Rows.Row;
import dev.acemagex.heddle.api.ClaimPlace;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.InputClaim;
import dev.acemagex.heddle.api.InputClaimRequest;
import dev.acemagex.heddle.api.InputClaims;
import dev.acemagex.heddle.api.PickButton;
import io.netty.buffer.Unpooled;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;

/** The workstation through the real menu: each click is the one the game makes of a player's (the sketch of 0.5.0, sections 2 and
 *  10). A raw J1 is an amethyst shard here, a raw J3 what its file names. */
final class StationRows {

    private StationRows() {
    }

    static void add(final Map<String, Consumer<Row>> rows) {
        rows.put("station-open", StationRows::open);
        rows.put("station-far", StationRows::far);
        rows.put("station-cut-click", r -> cut(r, "click", (p, menu) -> {
            menu.clicked(Stations.SLOT_CUT, 0, ClickType.PICKUP, p);
            final ItemStack got = menu.getCarried().copy();
            menu.setCarried(ItemStack.EMPTY);
            return got;
        }));
        rows.put("station-cut-shift", r -> cut(r, "shift", (p, menu) -> {
            menu.clicked(Stations.SLOT_CUT, 0, ClickType.QUICK_MOVE, p);
            return out(p);
        }));
        rows.put("station-cut-number", r -> cut(r, "number", (p, menu) -> {
            menu.clicked(Stations.SLOT_CUT, 5, ClickType.SWAP, p);
            return out(p);
        }));
        rows.put("station-cut-throw", r -> cut(r, "throw", (p, menu) -> {
            menu.clicked(Stations.SLOT_CUT, 0, ClickType.THROW, p);
            final var all = r.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(6));
            final ItemStack got = all.isEmpty() ? ItemStack.EMPTY : all.get(0).getItem().copy();
            r.equal(1, all.size(), "gems on the ground");
            all.forEach(net.minecraft.world.entity.Entity::discard);
            return got;
        }));
        rows.put("station-cut-gather", StationRows::gather);
        rows.put("station-cut-two-players", StationRows::twoPlayers);
        rows.put("station-cut-unknown", StationRows::unknown);
        rows.put("station-gems", StationRows::gems);
        rows.put("station-gem-strange", StationRows::strange);
        rows.put("station-shift-in", StationRows::shiftIn);
        rows.put("station-keep", StationRows::keep);
        rows.put("station-moved", StationRows::moved);
        rows.put("station-numbers", StationRows::numbers);
        rows.put("station-considered", StationRows::considered);
        rows.put("station-attune", StationRows::attune);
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
            for (final String block : List.of("test_workstation", "test_cutting_block")) {
                r.check(PageItems.workstations().stream().anyMatch(w -> BuiltInRegistries.ITEM.getKey(w.getItem()).equals(Cantrip.id(block))), "no page says that a gem is cut at " + block);
            }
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

    private interface Take {
        ItemStack from(ServerPlayer p, AbstractContainerMenu menu);
    }

    private static BlockPos place(final Row r) {
        final BlockPos at = r.floor.offset(0, 1, 2);
        r.level.setBlockAndUpdate(at, BuiltInRegistries.BLOCK.get(Cantrip.id("test_workstation")).defaultBlockState());
        return at;
    }

    private static StationEntity entity(final Row r, final BlockPos at) {
        if (r.level.getBlockEntity(at) instanceof StationEntity e) return e;
        throw new IllegalStateException("no workstation's block entity stands there: " + r.level.getBlockEntity(at));
    }

    /** Right-clicks it, as the server has a player's click. */
    private static AbstractContainerMenu use(final Row r, final ServerPlayer p, final BlockPos at) {
        p.gameMode.useItemOn(p, r.level, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(at.getCenter(), Direction.UP, at, false));
        r.check(p.containerMenu != p.inventoryMenu, "no screen opened");
        r.check(p.containerMenu.slots.size() == Stations.SLOT_INVENTORY + 36, "slots: " + p.containerMenu.slots.size());
        return p.containerMenu;
    }

    static void know(final ServerPlayer p, final String... spells) {
        final Set<ResourceLocation> known = new TreeSet<>();
        for (final String s : spells) known.add(slice(s));
        CantripItems.CASTER.update(p, c -> c.withKnown(known));
    }

    /** What a player asks at the station, through its wire form. */
    private static void ask(final ServerPlayer p, final int container, final Act act, final String spell) {
        final FriendlyByteBuf b = new FriendlyByteBuf(Unpooled.buffer());
        StationRequest.CODEC.encode(b, new StationRequest(container, act, Optional.ofNullable(spell).map(StaffRows::slice)));
        Stations.request(p, StationRequest.CODEC.decode(b));
    }

    /** The one cut gem in a player's inventory, taken out of it. */
    private static ItemStack out(final ServerPlayer p) {
        ItemStack found = ItemStack.EMPTY;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (CantripItems.spellOf(p.getInventory().getItem(i)).isEmpty()) continue;
            if (!found.isEmpty()) throw new IllegalStateException("more than one stack of cut gems in the inventory");
            found = p.getInventory().removeItemNoUpdate(i);
        }
        return found;
    }

    static ItemStack raw(final int count) {
        final ItemStack s = new ItemStack(Items.AMETHYST_SHARD, count);
        s.set(DataComponents.CUSTOM_NAME, Component.literal("flawed"));                      // what another mod might have put on it
        return s;
    }

    private static void open(final Row r) {
        final StandIn s = r.player("stationopen");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            final BlockPos at = place(r);
            give(r, p, data("s1"));
            final InputClaim c = HeddleApi.inputClaims().claim(new InputClaimRequest(Cantrip.id("test"), r.level, new ClaimPlace.Blocks(Set.of(at)), InputClaims.STINT_BAND, Set.of(PickButton.USE)));
            WorldRows.look(p, at.getCenter());
            p.gameMode.useItemOn(p, r.level, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(at.getCenter(), Direction.UP, at, false));
            r.check(p.containerMenu == p.inventoryMenu, "a station a stint has claimed opened");
            c.stop();
            use(r, p, at);
            s.all();
        }).then(2, () -> {
            final List<StationView> v = s.sent(StationView.class);
            r.equal(1, v.size(), "times an empty bench was shown");
        });
    }

    /** Out of reach the menu is closed, and before that nothing is done for who asks from afar. */
    private static void far(final Row r) {
        final StandIn s = r.player("stationfar");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            final BlockPos at = place(r);
            final AbstractContainerMenu menu = use(r, p, at);
            entity(r, at).stacks().setItem(StationEntity.BENCH, staff(data("s1")));
            p.teleportTo(r.floor.getX() + 14.5, r.floor.getY() + 1, r.floor.getZ() + 0.5);
            r.check(!menu.stillValid(p), "still valid from 14 blocks away");
            ask(p, menu.containerId, Act.ATTUNE, null);
            r.equal(Optional.empty(), on(entity(r, at).stacks().getItem(StationEntity.BENCH)).id(), "attuned from afar");
        }).then(3, () -> r.check(p.containerMenu == p.inventoryMenu, "the screen stays open from afar"));
    }

    /** One way of taking the cut gem: one raw gem for one cut one, with all the raw one had on it, and the last for the last. */
    private static void cut(final Row r, final String how, final Take take) {
        final StandIn s = r.player("cut" + how);
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            final BlockPos at = place(r);
            know(p, "s1", "s7", "s3");
            final AbstractContainerMenu menu = use(r, p, at);
            final var stacks = entity(r, at).stacks();
            stacks.setItem(StationEntity.RAW, raw(2));
            r.check(menu.slots.get(Stations.SLOT_CUT).getItem().isEmpty(), "a gem before one was chosen");
            ask(p, menu.containerId, Act.CHOOSE, "s3");
            r.check(menu.slots.get(Stations.SLOT_CUT).getItem().isEmpty(), "a cut of another gem type");
            ask(p, menu.containerId + 1, Act.CHOOSE, "s1");
            r.check(menu.slots.get(Stations.SLOT_CUT).getItem().isEmpty(), "chosen for another menu");
            ask(p, menu.containerId, Act.CHOOSE, "s1");
            r.equal(2, stacks.getItem(StationEntity.RAW).getCount(), "raw gems after choosing");
            for (int left = 1; left >= 0; left--) {
                final ItemStack got = take.from(p, menu);
                r.equal(Optional.of(slice("s1")), CantripItems.spellOf(got), "the gem taken");
                r.equal(1, got.getCount(), "gems taken at once");
                r.equal("flawed", got.getOrDefault(DataComponents.CUSTOM_NAME, Component.empty()).getString(), "what the raw gem had on it");
                r.check(got.getItem() == gem("s1").getItem(), "the item is not its gem type's cut one");
                r.equal(left, stacks.getItem(StationEntity.RAW).getCount(), "raw gems left");
            }
            r.check(menu.slots.get(Stations.SLOT_CUT).getItem().isEmpty(), "a gem from no raw gem");
            menu.clicked(Stations.SLOT_CUT, 0, ClickType.PICKUP, p);
            r.check(menu.getCarried().isEmpty() && out(p).isEmpty(), "one was taken all the same");
            p.closeContainer();
        });
    }

    /** A double click with the same gem in hand takes as clicks do: never more than there are raw gems for. */
    private static void gather(final Row r) {
        final StandIn s = r.player("cutgather");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            final BlockPos at = place(r);
            know(p, "s1");
            final AbstractContainerMenu menu = use(r, p, at);
            final var stacks = entity(r, at).stacks();
            stacks.setItem(StationEntity.RAW, raw(5));
            ask(p, menu.containerId, Act.CHOOSE, "s1");
            menu.clicked(Stations.SLOT_CUT, 0, ClickType.PICKUP, p);
            menu.clicked(Stations.SLOT_INVENTORY, 0, ClickType.PICKUP_ALL, p);
            r.equal(5, menu.getCarried().getCount() + stacks.getItem(StationEntity.RAW).getCount(), "raw gems and cut ones together");
            r.check(menu.getCarried().getCount() > 1, "a gather took nothing");
        });
    }

    private static void twoPlayers(final Row r) {
        final StandIn a = r.player("cutter1");
        final StandIn b = r.player("cutter2", 1, 0);
        r.then(5, () -> {
            final BlockPos at = place(r);
            final var stacks = entity(r, at).stacks();
            know(a.player, "s1");
            know(b.player, "s7");
            final AbstractContainerMenu ma = use(r, a.player, at);
            final AbstractContainerMenu mb = use(r, b.player, at);
            stacks.setItem(StationEntity.RAW, raw(1));
            ask(a.player, ma.containerId, Act.CHOOSE, "s1");
            ask(b.player, mb.containerId, Act.CHOOSE, "s7");
            r.equal(Optional.of(slice("s1")), CantripItems.spellOf(ma.slots.get(Stations.SLOT_CUT).getItem()), "the first's choice");
            r.equal(Optional.of(slice("s7")), CantripItems.spellOf(mb.slots.get(Stations.SLOT_CUT).getItem()), "the second's choice");
            ma.clicked(Stations.SLOT_CUT, 0, ClickType.PICKUP, a.player);
            mb.clicked(Stations.SLOT_CUT, 0, ClickType.PICKUP, b.player);
            r.equal(1, ma.getCarried().getCount(), "the first has the gem");
            r.check(mb.getCarried().isEmpty(), "and the second has it too");
        });
    }

    private static void unknown(final Row r) {
        final StandIn s = r.player("cutunknown");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            final BlockPos at = place(r);
            know(p, "s7");
            final AbstractContainerMenu menu = use(r, p, at);
            entity(r, at).stacks().setItem(StationEntity.RAW, raw(1));
            ask(p, menu.containerId, Act.CHOOSE, "s1");
            r.check(menu.slots.get(Stations.SLOT_CUT).getItem().isEmpty(), "a cut they do not know");
            ask(p, menu.containerId, Act.CHOOSE, "s7");
            r.check(!menu.slots.get(Stations.SLOT_CUT).getItem().isEmpty(), "a cut they know is refused");
            know(p);
            r.check(menu.slots.get(Stations.SLOT_CUT).getItem().isEmpty(), "one they no longer know");
        });
    }

    /** Gems by hand: set, swapped with the one in hand, taken; never two of a spell; and what was spent stays spent. */
    private static void gems(final Row r) {
        final StandIn s = r.player("stationgems");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            give(r, p, data("s1", "+l1"));
            r.staves.of(p.getUUID()).spend(slice("s1"), 0, Optional.empty(), false, 0);
            r.staves.write(p);
            final BlockPos at = place(r);
            final ItemStack mine = p.getMainHandItem();
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            final AbstractContainerMenu menu = use(r, p, at);
            final var stacks = entity(r, at).stacks();
            menu.setCarried(mine);
            menu.clicked(Stations.SLOT_BENCH, 0, ClickType.PICKUP, p);
            r.check(menu.getCarried().isEmpty(), "the staff stays in the hand");
            menu.setCarried(gem("s3").copyWithCount(3));
            menu.clicked(Stations.SLOT_FACES + 1, 0, ClickType.PICKUP, p);
            r.equal(2, menu.getCarried().getCount(), "gems left in hand after setting one");
            r.equal(Optional.of(slice("s3")), spell(stacks.getItem(StationEntity.BENCH), 1), "on the staff itself");
            r.equal(Optional.of(slice("l1")), on(stacks.getItem(StationEntity.BENCH)).faces().get(1).glyph(), "the glyph under it");
            menu.clicked(Stations.SLOT_FACES + 2, 0, ClickType.PICKUP, p);
            r.equal(2, menu.getCarried().getCount(), "a second gem of a spell was taken from the hand");
            r.equal(Optional.empty(), spell(stacks.getItem(StationEntity.BENCH), 2), "a second gem of a spell is on the staff");
            menu.setCarried(gem("s2"));
            menu.clicked(Stations.SLOT_FACES, 0, ClickType.PICKUP, p);
            r.equal(Optional.of(slice("s1")), CantripItems.spellOf(menu.getCarried()), "the gem that was there, in hand");
            r.equal(Optional.of(slice("s2")), spell(stacks.getItem(StationEntity.BENCH), 0), "the new one");
            menu.clicked(Stations.SLOT_FACES + 3, 0, ClickType.PICKUP, p);
            r.equal(1, on(stacks.getItem(StationEntity.BENCH)).charges().spells().get(slice("s1")).spent(), "what was spent, with its gem on another face");
            menu.clicked(Stations.SLOT_FACES + 3, 0, ClickType.QUICK_MOVE, p);
            r.equal(Optional.empty(), spell(stacks.getItem(StationEntity.BENCH), 3), "taken off by a shift-click");
            r.equal(Optional.of(slice("s1")), CantripItems.spellOf(out(p)), "and in the bag");
            p.getInventory().setItem(3, gem("s7"));
            menu.clicked(Stations.SLOT_FACES, 3, ClickType.SWAP, p);
            r.equal(Optional.of(slice("s7")), spell(stacks.getItem(StationEntity.BENCH), 0), "by a number key");
            r.equal(Optional.of(slice("s2")), CantripItems.spellOf(p.getInventory().getItem(3)), "the one it took the place of");
            menu.setCarried(new ItemStack(Items.DIRT));
            menu.clicked(Stations.SLOT_FACES + 3, 0, ClickType.PICKUP, p);
            r.check(menu.getCarried().is(Items.DIRT), "dirt on a staff");
            // A bundle takes what it has room for out of a slot, and one with no room asks the slot for none.
            final ItemStack bundle = new ItemStack(Items.BUNDLE);
            bundle.set(DataComponents.BUNDLE_CONTENTS, new net.minecraft.world.item.component.BundleContents(List.of(new ItemStack(Items.DIRT, 64))));
            menu.setCarried(bundle);
            menu.clicked(Stations.SLOT_FACES, 1, ClickType.PICKUP, p);
            r.equal(Optional.of(slice("s7")), spell(stacks.getItem(StationEntity.BENCH), 0), "a gem under a full bundle");
            menu.setCarried(new ItemStack(Items.BUNDLE));
            menu.clicked(Stations.SLOT_FACES, 1, ClickType.PICKUP, p);
            r.equal(Optional.empty(), spell(stacks.getItem(StationEntity.BENCH), 0), "a gem under an empty bundle");
            r.equal(1, menu.getCarried().get(DataComponents.BUNDLE_CONTENTS).size(), "what that bundle took");
            menu.setCarried(ItemStack.EMPTY);
        });
    }

    private static Optional<ResourceLocation> spell(final ItemStack staff, final int face) {
        return CantripItems.spellOf(on(staff).faces().get(face).gem().stack());
    }

    /** A gem the game cannot read is neither taken nor lost under another; a staff of a later Cantrip is left as it is. */
    private static void strange(final Row r) {
        final StandIn s = r.player("stationstrange");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            final BlockPos at = place(r);
            final CompoundTag tag = (CompoundTag) staff(data("s1")).save(r.level.registryAccess());
            final CompoundTag gem = tag.getCompound("components").getCompound("cantrip:staff").getList("faces", 10).getCompound(0).getCompound("gem");
            gem.putString("id", "gone:gem");
            final ItemStack lost = ItemStack.parse(r.level.registryAccess(), tag).orElseThrow();
            r.check(on(lost).faces().get(0).gem().unreadable(), "the gem is read after all");
            final AbstractContainerMenu menu = use(r, p, at);
            final var stacks = entity(r, at).stacks();
            stacks.setItem(StationEntity.BENCH, lost);
            menu.setCarried(gem("s2"));
            menu.clicked(Stations.SLOT_FACES, 0, ClickType.PICKUP, p);
            r.check(on(stacks.getItem(StationEntity.BENCH)).faces().get(0).gem().unreadable(), "the strange gem is gone");
            r.equal(1, menu.getCarried().getCount(), "the gem in hand is gone");
            menu.clicked(Stations.SLOT_FACES + 1, 0, ClickType.PICKUP, p);
            r.check(menu.getCarried().isEmpty() && on(stacks.getItem(StationEntity.BENCH)).faces().get(0).gem().unreadable(), "its other faces do not work, or cost the strange gem");
            final CompoundTag later = (CompoundTag) staff(data("s1")).save(r.level.registryAccess());
            later.getCompound("components").getCompound("cantrip:staff").putInt("format", 9);
            stacks.setItem(StationEntity.BENCH, ItemStack.parse(r.level.registryAccess(), later).orElseThrow());
            final StaffData before = on(stacks.getItem(StationEntity.BENCH));
            menu.setCarried(gem("s2"));
            menu.clicked(Stations.SLOT_FACES + 1, 0, ClickType.PICKUP, p);
            r.equal(before, on(stacks.getItem(StationEntity.BENCH)), "a staff of a later format");
            r.equal(1, menu.getCarried().getCount(), "the gem in hand, over it");
            menu.setCarried(ItemStack.EMPTY);
        });
    }

    /** Shift-clicked in: staves to the bench and then beside it, raw gems to their slot, a cut gem to the first face that takes it. */
    private static void shiftIn(final Row r) {
        final StandIn s = r.player("stationshift");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            final BlockPos at = place(r);
            p.getInventory().setItem(9, staff(data("s1")));
            p.getInventory().setItem(10, staff(data("s2")));
            p.getInventory().setItem(11, raw(7));
            p.getInventory().setItem(12, gem("s3").copyWithCount(2));
            final AbstractContainerMenu menu = use(r, p, at);
            final var stacks = entity(r, at).stacks();
            for (int i = 0; i < 4; i++) menu.clicked(Stations.SLOT_INVENTORY + i, 0, ClickType.QUICK_MOVE, p);
            r.equal(Optional.of(slice("s1")), spell(stacks.getItem(StationEntity.BENCH), 0), "the first staff, on the bench");
            r.equal(Optional.of(slice("s2")), spell(stacks.getItem(StationEntity.COMPARE), 0), "the second, beside it");
            r.equal(7, stacks.getItem(StationEntity.RAW).getCount(), "raw gems");
            r.equal(Optional.of(slice("s3")), spell(stacks.getItem(StationEntity.BENCH), 1), "the cut gem, on the first empty face");
            r.equal(1, p.getInventory().getItem(12).getCount(), "the second gem of that spell stays in the bag");
            ask(p, menu.containerId, Act.TRADE, null);
            r.equal(Optional.of(slice("s2")), spell(stacks.getItem(StationEntity.BENCH), 0), "the second, traded onto the bench");
            r.equal(Optional.of(slice("s1")), spell(stacks.getItem(StationEntity.COMPARE), 0), "the first, beside it");
        });
    }

    /** What lies in it stays when the screen is closed, comes through a save, and falls out when it is broken. */
    private static void keep(final Row r) {
        final StandIn s = r.player("stationkeep");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            final BlockPos at = place(r);
            use(r, p, at);
            entity(r, at).stacks().setItem(StationEntity.BENCH, staff(data("s1")));
            entity(r, at).stacks().setItem(StationEntity.RAW, raw(3));
            p.closeContainer();
            final CompoundTag saved = entity(r, at).saveWithoutMetadata(r.level.registryAccess());
            final StationEntity other = new StationEntity(at, r.level.getBlockState(at));
            other.stacks().setItem(StationEntity.COMPARE, staff(data("s2")));
            other.loadWithComponents(saved, r.level.registryAccess());
            r.equal(Optional.of(slice("s1")), spell(other.stacks().getItem(StationEntity.BENCH), 0), "the staff, saved and read");
            r.equal(3, other.stacks().getItem(StationEntity.RAW).getCount(), "the raw gems");
            r.check(other.stacks().getItem(StationEntity.COMPARE).isEmpty(), "an empty place is not read as one");
            final BlockEntity read = BlockEntity.loadStatic(at, r.level.getBlockState(at), entity(r, at).saveWithFullMetadata(r.level.registryAccess()), r.level.registryAccess());
            r.check(read instanceof final StationEntity s1 && Optional.of(slice("s1")).equals(spell(s1.stacks().getItem(StationEntity.BENCH), 0))
                    && ItemStack.matches(raw(3), s1.stacks().getItem(StationEntity.RAW)), "read as a chunk reads it, it is not the same workstation");
            r.level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            final var fallen = r.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(at).inflate(3));
            r.equal(4, fallen.stream().mapToInt(e -> e.getItem().getCount()).sum(), "things on the ground when it is broken");
            fallen.forEach(net.minecraft.world.entity.Entity::discard);
        });
    }

    /** {@code /clone … move} sets down what it saved, and takes the old block away. */
    private static void moved(final Row r) {
        r.then(5, () -> {
            final BlockPos at = place(r);
            final BlockPos to = at.east(4);
            entity(r, at).stacks().setItem(StationEntity.BENCH, staff(data("s1")));
            entity(r, at).stacks().setItem(StationEntity.RAW, raw(3));
            final var server = r.level.getServer();
            final String from = at.getX() + " " + at.getY() + " " + at.getZ();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "clone " + from + " " + from + " " + to.getX() + " " + to.getY() + " " + to.getZ() + " replace move");
            r.check(r.level.getBlockState(at).isAir(), "it was not moved");
            r.equal(Optional.of(slice("s1")), spell(entity(r, to).stacks().getItem(StationEntity.BENCH), 0), "the staff in the moved one");
            r.equal(3, entity(r, to).stacks().getItem(StationEntity.RAW).getCount(), "its raw gems");
            final var fallen = r.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(at).inflate(3));
            r.equal(0, fallen.stream().mapToInt(e -> e.getItem().getCount()).sum(), "things on the ground where it stood");
        });
    }

    private static StationView last(final Row r, final StandIn s) {
        final List<StationView> all = s.sent(StationView.class);
        r.check(!all.isEmpty(), "nothing was shown");
        final StationView v = all.get(all.size() - 1);
        final FriendlyByteBuf b = new FriendlyByteBuf(Unpooled.buffer());
        StationView.CODEC.encode(b, v);
        r.equal(v, StationView.CODEC.decode(b), "what is shown, through its wire form");
        return v;
    }

    private static Map<ResourceLocation, BigDecimal> plain(final ResolvedSpell s) {
        final Map<ResourceLocation, BigDecimal> out = new TreeMap<>();
        s.stats().forEach((k, v) -> out.put(k, new BigDecimal(v.stripTrailingZeros().toPlainString())));
        return out;
    }

    /** The screen's numbers are the cast's: each face against the same staff in the hand; and what is on the player moves the cast's
     *  and not the screen's. */
    private static void numbers(final Row r) {
        final StandIn s = r.player("stationnumbers");
        final ServerPlayer p = s.player;
        final StaffData one = data("s1+l1", "s2+l4", "s3+l2", "s4+l6").withFrame(Optional.of(slice("f1"))).withWood(Optional.of(slice("w1"))).withEnchantment(Optional.of(slice("n1")));
        final StaffData two = data("s1+l5", "s2+l3", "s3+l1", "s5+l1").withFrame(Optional.of(slice("f2"))).withWood(Optional.of(slice("w2")));
        final StationView[] v = new StationView[1];
        r.then(5, () -> {
            final BlockPos at = place(r);
            use(r, p, at);
            entity(r, at).stacks().setItem(StationEntity.BENCH, staff(one));
            entity(r, at).stacks().setItem(StationEntity.COMPARE, staff(two));
            s.all();
        }).then(2, () -> {
            v[0] = last(r, s);
            r.equal(List.of(3, 3, 1, 1), v[0].bench().orElseThrow().bonuses().stream().map(StationView.Reached::faces).toList(), "faces each bonus of the frame and the wood reaches");
            r.equal(ResolvedSpell.Design.DESIGNED, v[0].bench().get().faces().get(0).design(), "S1 with L1");
            r.check(!v[0].bench().get().yours(), "a staff of nobody's is theirs");
        });
        for (final boolean first : new boolean[] {true, false}) r.then(2, () -> {
            p.closeContainer();
            give(r, p, first ? one : two);
            final StationView.Staff shown = (first ? v[0].bench() : v[0].compare()).orElseThrow();
            for (int i = 0; i < Loadout.FACES; i++) {
                final ResolvedSpell cast = Cantrip.worlds().at(r.level).battle().resolve(p.getUUID(), i).orElseThrow();
                r.equal(plain(cast), shown.faces().get(i).stats(), "face " + (i + 1) + " of staff " + (first ? 1 : 2));
                r.equal(cast.tags(), shown.faces().get(i).tags(), "its tags");
                r.equal(cast.damageTypes(), shown.faces().get(i).elements(), "its damage types");
                r.equal(cast.design(), shown.faces().get(i).design(), "its glyph");
            }
        });
        r.then(2, () -> {
            final BlockPos at = place(r);
            Cantrip.worlds().at(r.level).battle().statuses().apply(p.getUUID(), Cantrip.definitions().statuses().get(slice("honed")), CastRecord.reactive(0, p.getUUID()), r.level.getGameTime(), OptionalInt.empty());
            final int cast = Cantrip.worlds().at(r.level).battle().resolve(p.getUUID(), 0).orElseThrow().whole(StatDef.DAMAGE, 0);
            r.check(cast > v[0].compare().orElseThrow().faces().get(0).stats().get(StatDef.DAMAGE).intValueExact(), "the status does nothing to the cast, so this row shows nothing");
            use(r, p, at);
            entity(r, at).stacks().setItem(StationEntity.BENCH, staff(two));
            s.all();
        }).then(2, () -> r.equal(v[0].compare().orElseThrow().faces(), last(r, s).bench().orElseThrow().faces(), "the same staff, shown to one who has a status on them"));
    }

    /** The gem in hand, or being cut, on each face before it is set; and told again only when something is another. */
    private static void considered(final Row r) {
        final StandIn s = r.player("stationconsider");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            final BlockPos at = place(r);
            know(p, "s1");
            final AbstractContainerMenu menu = use(r, p, at);
            entity(r, at).stacks().setItem(StationEntity.BENCH, staff(data("s2+l1", "+l1", "+l3", "")));
            entity(r, at).stacks().setItem(StationEntity.RAW, raw(1));
            ask(p, menu.containerId, Act.CHOOSE, "s1");
            s.all();
        }).then(2, () -> {
            final StationView v = last(r, s);
            r.equal(Optional.of(slice("s1")), v.considered().map(StationView.Considered::spell), "the gem being cut");
            r.equal(List.of(Would.WORKS, Would.WORKS, Would.SLEEPS, Would.PLAIN), v.considered().orElseThrow().faces().stream().map(StationView.If::would).toList(), "S1 on each face");
            p.containerMenu.setCarried(gem("s2"));
        }).then(2, () -> {
            final StationView v = last(r, s);
            r.equal(Optional.of(slice("s2")), v.considered().map(StationView.Considered::spell), "the gem in hand comes first");
            r.equal(Would.ELSEWHERE, v.considered().orElseThrow().faces().get(1).would(), "S2 on a second face");
            r.equal(Would.SLEEPS, v.considered().get().faces().get(0).would(), "S2 on its own");
        }).then(20, () -> {
            r.equal(0, s.sent(StationView.class).size(), "times it was shown while nothing changed");
            p.containerMenu.setCarried(ItemStack.EMPTY);
        });
    }

    private static void attune(final Row r) {
        final StandIn s = r.player("stationattune");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            final BlockPos at = place(r);
            final AbstractContainerMenu menu = use(r, p, at);
            final ItemStack named = staff(data("s1").withId(new java.util.UUID(5, 5)));
            entity(r, at).stacks().setItem(StationEntity.BENCH, named);
            s.all();
            r.then(2, () -> {
                r.check(!last(r, s).bench().orElseThrow().yours(), "theirs before they asked");
                ask(p, menu.containerId, Act.ATTUNE, null);
                r.equal(Optional.of(new java.util.UUID(5, 5)), CantripItems.CASTER.get(p).staff(), "the staff they are attuned to");
            }).then(2, () -> r.check(last(r, s).bench().orElseThrow().yours(), "not shown as theirs"));
        });
    }

    /** A station, and a pack's shrine, fill the staff in hand by each spell's profile; not another's staff, nor at a stint's place. */
    private static void site(final Row r) {
        final StandIn s = r.player("site");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            give(r, p, data("s3"));
            final BlockPos at = place(r);
            WorldRows.look(p, at.getCenter());
            r.staves.of(p.getUUID()).spend(slice("s3"), 0, Optional.empty(), false, 0);
            use(r, p, at);
            p.closeContainer();
            r.equal(0, r.staves.of(p.getUUID()).state(slice("s3")).spent(), "spent after using the station");
            r.staves.of(p.getUUID()).spend(slice("s3"), 0, Optional.empty(), false, 0);
            final BlockPos shrine = r.floor.offset(2, 1, 0);
            r.level.setBlockAndUpdate(shrine, Blocks.LAPIS_BLOCK.defaultBlockState());
            WorldRows.look(p, shrine.getCenter());
            p.gameMode.useItemOn(p, r.level, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(shrine.getCenter(), Direction.UP, shrine, false));
            r.equal(0, r.staves.of(p.getUUID()).state(slice("s3")).spent(), "spent after using a block of the tag");
            r.check(p.containerMenu == p.inventoryMenu, "it opened something");
            r.staves.of(p.getUUID()).spend(slice("s3"), 0, Optional.empty(), false, 0);
            r.staves.write(p);
            final ItemStack mine = p.getMainHandItem();
            p.getInventory().setItem(20, mine);
            p.setItemInHand(InteractionHand.MAIN_HAND, staff(data("s3")));
            use(r, p, at);
            p.closeContainer();
            r.staves.look(p);
            r.equal(1, r.staves.of(p.getUUID()).state(slice("s3")).spent(), "filled in the bag, with another staff in hand");
        });
    }
}
