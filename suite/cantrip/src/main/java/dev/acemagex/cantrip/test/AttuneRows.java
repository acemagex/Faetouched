package dev.acemagex.cantrip.test;

import static dev.acemagex.cantrip.test.StaffRows.data;
import static dev.acemagex.cantrip.test.StaffRows.give;
import static dev.acemagex.cantrip.test.StaffRows.on;
import static dev.acemagex.cantrip.test.StaffRows.slice;
import static dev.acemagex.cantrip.test.StaffRows.staff;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.cantrip.test.Rows.Row;
import dev.acemagex.cantrip.workshop.AttuningEntity;
import dev.acemagex.helve.api.Answer;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.api.Use;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The attuning stone on a real server: whose staff is filled, whose becomes yours and when, and what is said of the one before. */
final class AttuneRows {

    private AttuneRows() {
    }

    static void add(final Map<String, Consumer<Row>> rows) {
        rows.put("stone-fill", AttuneRows::fill);
        rows.put("stone-attune", AttuneRows::attune);
        rows.put("stone-closed", AttuneRows::closed);
        rows.put("stone-says", AttuneRows::says);
    }

    private static BlockPos place(final Row r) {
        final BlockPos at = r.floor.offset(0, 1, 2);
        r.level.setBlockAndUpdate(at, BuiltInRegistries.BLOCK.get(Cantrip.id("test_attuning_stone")).defaultBlockState());
        return at;
    }

    private static AttuningEntity at(final Row r, final BlockPos at) {
        return (AttuningEntity) r.level.getBlockEntity(at);
    }

    private static Use use(final AttuningEntity stone, final ServerPlayer p) {
        return new Use(p, new SurfaceId(Cantrip.id("attuning_stone"), stone.getBlockPos()), "stone", Use.Phase.PRESS);
    }

    /** A press as Helve does it: let go at once, or held for as long as the stone asks, and asked again before that is done. */
    private static boolean press(final AttuningEntity stone, final ServerPlayer p, final boolean toItsEnd) {
        final Use use = use(stone, p);
        final Answer may = stone.hands().mayUse(use);
        if (!may.yes()) return false;
        final int ticks = stone.hands().hold(use).ticks();
        stone.hands().used(use);
        if (toItsEnd && ticks > 0 && stone.hands().mayUse(use).yes()) stone.hands().used(use.at(Use.Phase.HELD));
        stone.hands().used(use.at(Use.Phase.END));
        return true;
    }

    private static Optional<UUID> yours(final ServerPlayer p) {
        return CantripItems.CASTER.get(p).staff();
    }

    private static void spend(final Row r, final ServerPlayer p) {
        r.staves.of(p.getUUID()).spend(slice("s3"), 0, Optional.empty(), false, 0);
    }

    private static int spent(final Row r, final ServerPlayer p) {
        return r.staves.of(p.getUUID()).state(slice("s3")).spent();
    }

    private static void fill(final Row r) {
        final ServerPlayer p = r.player("stonefill").player;
        final BlockPos[] pos = new BlockPos[1];
        r.then(5, () -> pos[0] = place(r)).then(5, () -> {
            final AttuningEntity stone = at(r, pos[0]);
            give(r, p, data("s3"));
            spend(r, p);
            r.equal(1, spent(r, p), "spent before");
            r.check(press(stone, p, false), "their own staff is refused");
            r.equal(0, spent(r, p), "spent after a click with it in the main hand");
            spend(r, p);
            p.setItemInHand(InteractionHand.OFF_HAND, p.getMainHandItem().copy());
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            r.staves.look(p);
            r.check(!press(stone, p, true), "a stick in the main hand does something");
            r.equal(1, spent(r, p), "spent after a click with a stick in the main hand");
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            r.check(press(stone, p, false), "their own staff in the off hand is refused, with the main hand empty");
            r.equal(0, spent(r, p), "spent after a click with it in the off hand");
        });
    }

    private static void attune(final Row r) {
        final ServerPlayer p = r.player("stoneattune").player;
        final BlockPos[] pos = new BlockPos[1];
        r.then(5, () -> pos[0] = place(r)).then(5, () -> {
            final AttuningEntity stone = at(r, pos[0]);
            give(r, p, data("s3"));
            final UUID first = yours(p).orElseThrow();
            spend(r, p);
            p.getInventory().setItem(20, p.getMainHandItem());
            p.setItemInHand(InteractionHand.MAIN_HAND, staff(data("s1")));
            r.check(press(stone, p, false), "another staff is refused");
            r.equal(Optional.of(first), yours(p), "yours after a short click with another");
            final ItemStack second = p.getMainHandItem();
            final Use use = use(stone, p);
            stone.hands().used(use);
            p.setItemInHand(InteractionHand.MAIN_HAND, staff(data("s2")));
            stone.hands().used(use.at(Use.Phase.HELD));
            stone.hands().used(use.at(Use.Phase.END));
            r.equal(Optional.of(first), yours(p), "yours after the staff in the hand was changed for another halfway");
            p.setItemInHand(InteractionHand.MAIN_HAND, second);
            r.check(press(stone, p, true), "another staff is refused");
            final StaffData now = on(p.getMainHandItem());
            r.check(now.id().isPresent() && now.id().equals(yours(p)) && !now.id().get().equals(first), "the staff that was held to the stone is not theirs");
            r.staves.look(p);
            r.equal(0, spent(r, p), "spent of the second staff");
            p.setItemInHand(InteractionHand.OFF_HAND, p.getMainHandItem());
            p.setItemInHand(InteractionHand.MAIN_HAND, p.getInventory().removeItemNoUpdate(20));
            r.check(press(stone, p, true), "the first staff is refused");
            r.equal(Optional.of(first), yours(p), "yours after holding the first staff there again");
            r.staves.look(p);
            r.equal(1, spent(r, p), "spent: a staff made theirs again comes back full");
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            r.check(!press(stone, p, true), "a stick can be attuned to");
        });
    }

    private static void closed(final Row r) {
        final ServerPlayer p = r.player("stoneclosed").player;
        final BlockPos[] pos = new BlockPos[1];
        r.then(5, () -> pos[0] = place(r)).then(5, () -> {
            final AttuningEntity stone = at(r, pos[0]);
            give(r, p, data("s3"));
            final UUID first = yours(p).orElseThrow();
            spend(r, p);
            StandRows.guarded = pos[0];
            try {
                r.check(!press(stone, p, false), "a staff is filled where somebody guards the land");
                r.equal(1, spent(r, p), "spent after a click where somebody guards the land");
                p.getInventory().setItem(20, p.getMainHandItem());
                p.setItemInHand(InteractionHand.MAIN_HAND, staff(data("s1")));
                r.check(!press(stone, p, true), "another staff is held to the stone where somebody guards the land");
            } finally {
                StandRows.guarded = null;
            }
            r.equal(Optional.of(first), yours(p), "yours after that");
            r.check(press(stone, p, true) && !yours(p).equals(Optional.of(first)), "another staff can't be made theirs where it is allowed");
        });
    }

    private static void says(final Row r) {
        final ServerPlayer p = r.player("stonesays").player;
        final BlockPos[] pos = new BlockPos[1];
        r.then(5, () -> pos[0] = place(r)).then(5, () -> {
            final AttuningEntity stone = at(r, pos[0]);
            r.check(words(stone, p).contains("cantrip.workshop.hold_a_staff"), "with nothing in the hand: " + words(stone, p));
            give(r, p, data("s3"));
            r.check(words(stone, p).contains("cantrip.workshop.full"), "with their own, full: " + words(stone, p));
            spend(r, p);
            r.check(words(stone, p).contains("cantrip.workshop.fill"), "with their own, spent: " + words(stone, p));
            final ItemStack mine = p.getMainHandItem();
            p.getInventory().setItem(20, mine);
            p.setItemInHand(InteractionHand.MAIN_HAND, staff(data("s1")));
            r.check(words(stone, p).contains("cantrip.workshop.hold_to_attune") && words(stone, p).contains("cantrip.workshop.yours_now"), "with another, theirs in the bag: " + words(stone, p));
            p.getInventory().setItem(20, ItemStack.EMPTY);
            r.check(words(stone, p).contains("cantrip.workshop.yours_elsewhere"), "with another, theirs elsewhere: " + words(stone, p));
        });
    }

    private static String words(final AttuningEntity stone, final ServerPlayer p) {
        return stone.hands().look(p, "stone").words().stream().map(StandRows::say).collect(Collectors.joining(" / "));
    }
}
