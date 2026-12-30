package dev.acemagex.cantrip.test;

import static dev.acemagex.cantrip.test.StaffRows.data;
import static dev.acemagex.cantrip.test.StaffRows.gem;
import static dev.acemagex.cantrip.test.StaffRows.give;
import static dev.acemagex.cantrip.test.StaffRows.on;
import static dev.acemagex.cantrip.test.StaffRows.slice;
import static dev.acemagex.cantrip.test.StaffRows.staff;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.test.Rows.Row;
import dev.acemagex.cantrip.workshop.CuttingEntity;
import dev.acemagex.cantrip.workshop.CuttingMarks;
import dev.acemagex.cantrip.workshop.StandEntity;
import dev.acemagex.helve.api.Offer;
import dev.acemagex.helve.api.Place;
import dev.acemagex.helve.api.Places;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.api.Use;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A cut gem on its way from the cutting block's tray to a staff on a stand, on a real server. */
final class SendRows {

    private SendRows() {
    }

    static void add(final Map<String, Consumer<Row>> rows) {
        rows.put("send-gem", SendRows::sent);
        rows.put("send-full", SendRows::full);
        rows.put("send-closed", SendRows::closed);
    }

    private static BlockPos place(final Row r, final String block, final int dx) {
        final BlockPos at = r.floor.offset(dx, 1, 2);
        r.level.setBlockAndUpdate(at, BuiltInRegistries.BLOCK.get(Cantrip.id(block)).defaultBlockState());
        return at;
    }

    private static CuttingEntity cutting(final Row r, final BlockPos at) {
        return (CuttingEntity) r.level.getBlockEntity(at);
    }

    private static StandEntity stand(final Row r, final BlockPos at) {
        return (StandEntity) r.level.getBlockEntity(at);
    }

    private static Optional<ResourceLocation> spell(final StandEntity stand, final int face) {
        return CantripItems.spellOf(on(stand.staff()).faces().get(face).gem().stack());
    }

    private static List<String> parts(final Places places, final boolean full) {
        return places.places().stream().filter(p -> p.full() == full).map(Place::part).toList();
    }

    /** What Helve does on a click on the arrow, in its order: both blocks are asked first, and only then does the gem go. */
    private static boolean send(final CuttingEntity block, final StandEntity stand, final ServerPlayer p, final String face) {
        final Use use = new Use(p, new SurfaceId(Cantrip.id("cutting_block"), block.getBlockPos()), "send", Use.Phase.PRESS);
        final Optional<Offer> offer = block.hands().mayUse(use).yes() ? block.hands().offers(p, "send") : Optional.empty();
        if (offer.isEmpty()) return false;
        final ItemStack thing = offer.get().thing();
        if (stand.hands().places(p, thing).places().stream().noneMatch(x -> x.part().equals(face)) || !stand.hands().mayReceive(p, face, thing).yes()) return false;
        final ItemStack given = block.hands().give(p, "send");
        if (!ItemStack.matches(thing, given)) return false;
        stand.hands().receive(p, face, given.copy());
        return true;
    }

    // ---- the rows ------------------------------------------------------------------------------------------------------------

    private static void sent(final Row r) {
        final ServerPlayer p = r.player("sendgem").player;
        final BlockPos[] pos = new BlockPos[2];
        r.then(5, () -> {
            StationRows.know(p, "s1");
            pos[0] = place(r, "test_cutting_block", 0);
            pos[1] = place(r, "test_staff_stand", 3);
        }).then(5, () -> cutting(r, pos[0]).lay(new ItemStack(Items.AMETHYST_SHARD, 3))).then(6, () -> {
            final CuttingEntity block = cutting(r, pos[0]);
            r.check(block.cut(p, slice("s1")) && block.cut(p, slice("s1")), "S1 can't be cut");
            r.check(block.hands().offers(p, "send").isEmpty(), "a gem can be sent with no staff near by");
            stand(r, pos[1]).lay(staff(data("s3+l1", "+l6", "+l4", "")));
        }).then(6, () -> {
            final CuttingEntity block = cutting(r, pos[0]);
            final StandEntity stand = stand(r, pos[1]);
            final Optional<Offer> offer = block.hands().offers(p, "send");
            r.check(offer.isPresent(), "no gem can be sent with a staff three blocks off");
            r.equal(List.of("tray", 1), List.of(offer.orElseThrow().from(), offer.orElseThrow().thing().getCount()), "what would go, and how many");
            final Places places = stand.hands().places(p, offer.orElseThrow().thing());
            r.equal(List.of("face_2", "face_1", "face_3"), parts(places, false), "the empty faces, the one whose glyph works with S1 first");
            r.equal(List.of("face_0"), parts(places, true), "the face with a gem");
            r.equal("face_0", places.places().getLast().part(), "the last of all");

            r.check(send(block, stand, p, "face_2"), "a gem can't be sent");
            r.equal(1, block.tray().getCount(), "gems on the tray after one of two was sent");
            r.equal(Optional.of(slice("s1")), spell(stand, 2), "the gem on face 3");
            r.equal(Optional.of(slice("l4")), on(stand.staff()).faces().get(2).glyph(), "its glyph");
            r.equal(Optional.of(slice("s3")), spell(stand, 0), "the gem on face 1");
            final Places twice = stand.hands().places(p, gem("s1"));
            r.check(twice.places().isEmpty() && twice.why().isPresent(), "a staff takes a spell it has, or no reason is given");
            r.check(!send(block, stand, p, "face_1") && block.tray().getCount() == 1, "the same gem is sent twice");
            stand.lay(ItemStack.EMPTY);
        }).then(6, () -> r.check(cutting(r, pos[0]).hands().offers(p, "send").isEmpty(), "a gem can still be sent when the staff is gone"));
    }

    private static void full(final Row r) {
        final ServerPlayer p = r.player("sendfull").player;
        final BlockPos[] pos = new BlockPos[3];
        r.then(5, () -> {
            StationRows.know(p, "s1");
            pos[0] = place(r, "test_cutting_block", 0);
            pos[1] = place(r, "test_staff_stand", 2);
            pos[2] = place(r, "test_staff_stand", 4);
        }).then(5, () -> {
            cutting(r, pos[0]).lay(new ItemStack(Items.AMETHYST_SHARD, 2));
            stand(r, pos[1]).lay(staff(data("s2", "s3+l4", "s4", "s5+l1")));
            give(r, p, data("s2"));
            stand(r, pos[2]).lay(p.getMainHandItem().split(1));
        }).then(6, () -> {
            final CuttingEntity block = cutting(r, pos[0]);
            final StandEntity stand = stand(r, pos[1]);
            r.check(block.cut(p, slice("s1")), "S1 can't be cut");
            final Places places = stand.hands().places(p, block.tray());
            r.equal(List.of(), parts(places, false), "empty faces of a full staff");
            r.equal(List.of("face_1", "face_3", "face_0", "face_2"), parts(places, true), "the full faces, those whose glyph works with S1 first");
            r.check(places.places().stream().noneMatch(Place::preferred), "a stranger's staff goes before others");
            r.check(stand(r, pos[2]).hands().places(p, block.tray()).places().stream().allMatch(Place::preferred), "their own staff does not go before others");
            r.check(send(block, stand, p, "face_1"), "a gem can't take another's place when the player says so");
            r.equal(Optional.of(slice("s1")), spell(stand, 1), "the gem on face 2");
            r.equal(List.of(0, 1), List.of(block.tray().getCount(), p.getInventory().items.stream().filter(s -> CantripItems.spellOf(s).equals(Optional.of(slice("s3")))).mapToInt(ItemStack::getCount).sum()),
                    "gems left on the tray, and the replaced gem in the pack");
            stand(r, pos[2]).lay(ItemStack.EMPTY);
            stand.lay(StandRows.lost(r, "s2+l1", "s3+l4"));
            r.equal(List.of("face_2", "face_3", "face_1"), stand.hands().places(p, gem("s1")).places().stream().map(Place::part).toList(), "the faces of a staff with a gem nobody knows on its first");
            final CuttingMarks arc = block.arc(p).orElseThrow();
            final String says = arc.look(p, arc.part(slice("s1")).orElseThrow()).words().stream().map(StandRows::say).collect(Collectors.joining(" / "));
            r.check(says.contains("cantrip.workshop.works_on_stand(2)"), "the cut is said to work where a gem nobody knows sits: " + says);
        });
    }

    private static void closed(final Row r) {
        final ServerPlayer p = r.player("sendclosed").player;
        final BlockPos[] pos = new BlockPos[2];
        r.then(5, () -> {
            StationRows.know(p, "s1");
            pos[0] = place(r, "test_cutting_block", 0);
            pos[1] = place(r, "test_staff_stand", 3);
        }).then(5, () -> {
            cutting(r, pos[0]).lay(new ItemStack(Items.AMETHYST_SHARD, 1));
            stand(r, pos[1]).lay(staff(data("s3+l1")));
        }).then(6, () -> {
            final CuttingEntity block = cutting(r, pos[0]);
            final StandEntity stand = stand(r, pos[1]);
            r.check(block.cut(p, slice("s1")), "S1 can't be cut");
            try {
                StandRows.guarded = pos[1];
                final Places places = stand.hands().places(p, block.tray());
                r.check(places.places().isEmpty() && places.why().isPresent(), "a stand that somebody guards names places, or no reason is given");
                r.check(!stand.hands().mayReceive(p, "face_1", block.tray()).yes() && !send(block, stand, p, "face_1"), "a gem goes onto a stand that somebody guards");
                StandRows.guarded = pos[0];
                r.check(!send(block, stand, p, "face_1"), "a gem goes from a block that somebody guards");
            } finally {
                StandRows.guarded = null;
            }
            r.equal(List.of(1, Optional.empty()), List.of(block.tray().getCount(), spell(stand, 1)), "the gem nobody could send");
            r.check(send(block, stand, p, "face_1"), "a gem can't be sent where it is allowed");
        });
    }
}
