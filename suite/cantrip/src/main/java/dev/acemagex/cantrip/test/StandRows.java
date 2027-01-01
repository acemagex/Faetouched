package dev.acemagex.cantrip.test;

import static dev.acemagex.cantrip.test.StaffRows.data;
import static dev.acemagex.cantrip.test.StaffRows.gem;
import static dev.acemagex.cantrip.test.StaffRows.give;
import static dev.acemagex.cantrip.test.StaffRows.on;
import static dev.acemagex.cantrip.test.StaffRows.slice;
import static dev.acemagex.cantrip.test.StaffRows.staff;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.engine.ResolvedSpell;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.cantrip.test.Rows.Row;
import dev.acemagex.cantrip.workshop.Sight;
import dev.acemagex.cantrip.workshop.StandEntity;
import dev.acemagex.heddle.api.ClaimPlace;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.InputClaim;
import dev.acemagex.heddle.api.InputClaimRequest;
import dev.acemagex.heddle.api.InputClaims;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.helve.api.Answer;
import dev.acemagex.helve.api.HelveApi;
import dev.acemagex.helve.api.Page;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.api.Use;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Clearable;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import org.jetbrains.annotations.Nullable;

/** The staff stand on a real server: what hands do there, what it keeps, whom it lets, and what it says. */
public final class StandRows {

    /** The place that somebody guards, as a claim would, for the row about that. */
    @Nullable
    static BlockPos guarded;

    private StandRows() {
    }

    public static void registerHeddle(final RegisterHeddleEvent e) {
        e.touchGuard(Cantrip.id("test_guard"), q -> q.pos().equals(guarded) ? Verdict.no(Component.literal("guarded")) : Verdict.yes());
    }

    static void add(final Map<String, Consumer<Row>> rows) {
        rows.put("stand-staff", StandRows::staves);
        rows.put("stand-gems", StandRows::gems);
        rows.put("stand-strange", StandRows::strange);
        rows.put("stand-turn", StandRows::turn);
        rows.put("stand-keep", StandRows::keep);
        rows.put("stand-closed", StandRows::closed);
        rows.put("stand-numbers", StandRows::numbers);
        rows.put("stand-compared", StandRows::compared);
        rows.put("stand-page", StandRows::page);
        rows.put("stand-old-station", StandRows::station);
    }

    // ---- hands on a stand ----------------------------------------------------------------------------------------------------

    private static BlockPos place(final Row r, final int dx, final int dz) {
        final BlockPos at = r.floor.offset(dx, 1, dz);
        r.level.setBlockAndUpdate(at, BuiltInRegistries.BLOCK.get(Cantrip.id("test_staff_stand")).defaultBlockState());
        return at;
    }

    private static StandEntity at(final Row r, final BlockPos at) {
        return (StandEntity) r.level.getBlockEntity(at);
    }

    private static Answer press(final StandEntity stand, final ServerPlayer p, final String part) {
        final Use use = new Use(p, new SurfaceId(Cantrip.id("staff_stand"), stand.getBlockPos()), part, Use.Phase.PRESS);
        final Answer may = stand.hands().mayUse(use);
        if (may.yes()) stand.hands().used(use);
        stand.hands().used(use.at(Use.Phase.END));
        return may;
    }

    /** A click on the block itself, as the game does one. */
    private static void click(final Row r, final ServerPlayer p, final BlockPos at) {
        WorldRows.look(p, at.getBottomCenter().add(0, 0.2, 0));
        p.gameMode.useItemOn(p, r.level, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(at.getCenter(), Direction.UP, at, false));
    }

    private static void hold(final ServerPlayer p, final ItemStack what) {
        p.setItemInHand(InteractionHand.MAIN_HAND, what);
    }

    private static List<ItemEntity> fallen(final Row r, final BlockPos at) {
        return r.level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(5));
    }

    private static Optional<ResourceLocation> spell(final ItemStack staff, final int face) {
        return CantripItems.spellOf(on(staff).faces().get(face).gem().stack());
    }

    /** How many gems of a spell a player carries. */
    private static int carried(final ServerPlayer p, final String spell) {
        return p.getInventory().items.stream().filter(s -> CantripItems.spellOf(s).equals(Optional.of(slice(spell)))).mapToInt(ItemStack::getCount).sum();
    }

    private static long staves(final ServerPlayer p) {
        return p.getInventory().items.stream().filter(s -> s.has(CantripItems.STAFF.get())).count();
    }

    // ---- the rows ------------------------------------------------------------------------------------------------------------

    private static void staves(final Row r) {
        final ServerPlayer p = r.player("standstaff").player;
        final ServerPlayer other = r.player("standother", 2, 0).player;
        final BlockPos[] pos = new BlockPos[1];
        r.then(5, () -> pos[0] = place(r, 0, 2)).then(5, () -> {
            final BlockPos at = pos[0];
            final StandEntity stand = at(r, at);
            r.check(HelveApi.surfaces().get(r.level, new SurfaceId(Cantrip.id("staff_stand"), at)).isPresent(), "the stand has no parts");
            click(r, p, at);
            r.check(stand.staff().isEmpty() && !press(stand, p, "shaft").yes(), "an empty hand does something at an empty stand");
            give(r, p, data("s1", "s4"));
            final long clock = HeddleApi.activities().clock(p);
            r.staves.of(p.getUUID()).spend(slice("s4"), 60, Optional.empty(), false, clock);
            click(r, p, at);
            r.check(p.getMainHandItem().isEmpty(), "a click on the block with a staff in hand leaves it there");
            r.equal(Optional.of(slice("s1")), spell(stand.staff(), 0), "the staff on the stand");
            r.equal(1, on(stand.staff()).charges().spells().get(slice("s4")).spent(), "the charge spent just before, on the staff that was set down");
            click(r, p, at);
            r.equal(Optional.of(slice("s1")), spell(stand.staff(), 0), "the staff after a click on the block with an empty hand");

            hold(other, staff(data("s2")));
            click(r, other, at);
            r.equal(Optional.of(slice("s2")), spell(other.getMainHandItem(), 0), "a click on the block of a full stand trades");
            r.check(press(stand, other, "shaft").yes(), "a staff is not traded for the one there");
            r.equal(Optional.of(slice("s1")), spell(other.getMainHandItem(), 0), "the staff they traded for");
            r.equal(Optional.of(slice("s2")), spell(stand.staff(), 0), "the staff they left");
            r.equal(1L, staves(other), "the staves they carry");

            r.check(press(stand, p, "grip").yes(), "an empty hand takes no staff");
            r.equal(Optional.of(slice("s2")), spell(p.getMainHandItem(), 0), "the staff taken");
            r.check(stand.staff().isEmpty(), "the staff is in two places");
            press(stand, other, "shaft");
            r.equal(2L, staves(p) + staves(other) + (stand.staff().isEmpty() ? 0 : 1), "the staves there are");
            hold(p, new ItemStack(Items.STICK));
            r.check(!press(stand, p, "shaft").yes(), "a stick does something at a stand");

            hold(other, ItemStack.EMPTY);
            press(stand, other, "shaft");
            other.setShiftKeyDown(true);
            click(r, other, at);
            other.setShiftKeyDown(false);
            r.check(other.getMainHandItem().isEmpty() && !stand.staff().isEmpty(), "one who sneaks can't set a staff down");
        });
    }

    private static void gems(final Row r) {
        final ServerPlayer p = r.player("standgems").player;
        final BlockPos[] pos = new BlockPos[1];
        r.then(5, () -> pos[0] = place(r, 0, 2)).then(5, () -> {
            final StandEntity stand = at(r, pos[0]);
            hold(p, staff(data("s1+l1", "+l4")));
            click(r, p, pos[0]);
            final ItemStack two = gem("s2");
            two.setCount(2);
            hold(p, two);
            r.check(press(stand, p, "face_1").yes(), "a gem can't be set on an empty face");
            r.equal(Optional.of(slice("s2")), spell(stand.staff(), 1), "the gem on face 2");
            r.equal(Optional.of(slice("l4")), on(stand.staff()).faces().get(1).glyph(), "its glyph");
            r.equal(1, p.getMainHandItem().getCount(), "gems left in the hand");
            final Answer twice = press(stand, p, "face_2");
            r.check(!twice.yes() && twice.reason().isPresent(), "the same spell on a second face is not refused with a reason");
            r.equal(1, p.getMainHandItem().getCount(), "gems in the hand after a refusal");

            hold(p, gem("s3"));
            r.check(press(stand, p, "face_0").yes(), "a gem can't take another's place");
            r.equal(Optional.of(slice("s3")), spell(stand.staff(), 0), "the gem on face 1");
            r.equal(0, carried(p, "s3"), "the gem that was set");
            r.equal(1, carried(p, "s1"), "the gem that was there");

            hold(p, ItemStack.EMPTY);
            r.check(press(stand, p, "face_0").yes(), "a gem can't be taken off");
            r.equal(Optional.of(slice("s3")), CantripItems.spellOf(p.getMainHandItem()), "the gem in the hand");
            r.equal(Optional.empty(), spell(stand.staff(), 0), "the face it was on");
            r.equal(Optional.of(slice("l1")), on(stand.staff()).faces().get(0).glyph(), "its glyph stays");
            hold(p, ItemStack.EMPTY);
            r.check(!press(stand, p, "face_0").yes(), "an empty hand on an empty face takes something");

            p.setGameMode(GameType.CREATIVE);
            hold(p, gem("s4"));
            press(stand, p, "face_3");
            r.check(p.getMainHandItem().isEmpty(), "a creative player keeps the gem they set: there are two now");
            p.setGameMode(GameType.SURVIVAL);

            for (int i = 0; i < p.getInventory().items.size(); i++) p.getInventory().items.set(i, new ItemStack(Items.STICK, 64));
            final ItemStack more = gem("s5");
            more.setCount(2);
            hold(p, more);
            press(stand, p, "face_3");
            final List<ItemEntity> ground = fallen(r, pos[0]);
            r.equal(List.of(slice("s4")), ground.stream().map(e -> CantripItems.spellOf(e.getItem()).orElseThrow()).toList(), "what lies on the ground when the pack is full");
            ground.forEach(net.minecraft.world.entity.Entity::discard);
            p.getInventory().clearContent();
        });
    }

    /** A staff of these faces, the gem on its first from a mod that is gone. */
    static ItemStack lost(final Row r, final String... faces) {
        final CompoundTag tag = (CompoundTag) staff(data(faces)).save(r.level.registryAccess());
        tag.getCompound("components").getCompound("cantrip:staff").getList("faces", 10).getCompound(0).getCompound("gem").putString("id", "gone:gem");
        return ItemStack.parse(r.level.registryAccess(), tag).orElseThrow();
    }

    private static void strange(final Row r) {
        final ServerPlayer p = r.player("standstrange").player;
        final BlockPos[] pos = new BlockPos[1];
        r.then(5, () -> pos[0] = place(r, 0, 2)).then(5, () -> {
            final StandEntity stand = at(r, pos[0]);
            final ItemStack lost = lost(r, "s1");
            r.check(on(lost).faces().get(0).gem().unreadable(), "the gem is read after all");
            hold(p, lost);
            click(r, p, pos[0]);
            r.check(!press(stand, p, "face_0").yes(), "an empty hand takes a gem nobody knows");
            hold(p, gem("s2"));
            r.check(!press(stand, p, "face_0").yes(), "a gem takes the place of one nobody knows");
            r.check(on(stand.staff()).faces().get(0).gem().unreadable() && p.getMainHandItem().getCount() == 1, "the strange gem or the one in the hand is gone");
            r.check(press(stand, p, "face_1").yes() && on(stand.staff()).faces().get(0).gem().unreadable(), "its other faces do not work, or cost the strange gem");
            r.check(!stand.hands().look(p, "face_0").words().isEmpty(), "nothing is said of the strange gem");
            hold(p, ItemStack.EMPTY);
            press(stand, p, "shaft");

            final CompoundTag later = (CompoundTag) staff(data("s1")).save(r.level.registryAccess());
            later.getCompound("components").getCompound("cantrip:staff").putInt("format", 9);
            hold(p, ItemStack.parse(r.level.registryAccess(), later).orElseThrow());
            final StaffData before = on(p.getMainHandItem());
            click(r, p, pos[0]);
            hold(p, gem("s2"));
            r.check(!press(stand, p, "face_1").yes() && p.getMainHandItem().getCount() == 1, "a gem is set on a staff of a later version");
            r.check(!stand.hands().look(p, "shaft").words().isEmpty(), "nothing is said of a staff of a later version");
            hold(p, ItemStack.EMPTY);
            r.check(press(stand, p, "shaft").yes(), "a staff of a later version can't be had back");
            r.equal(before, on(p.getMainHandItem()), "the staff of a later version");
        });
    }

    private static void turn(final Row r) {
        final ServerPlayer p = r.player("standturn").player;
        final BlockPos[] pos = new BlockPos[1];
        r.then(5, () -> pos[0] = place(r, 0, 2)).then(5, () -> {
            final StandEntity stand = at(r, pos[0]);
            hold(p, staff(data("s1", "s2")));
            click(r, p, pos[0]);
            final ItemStack was = stand.staff();
            for (final Direction to : List.of(Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.NORTH)) {
                r.check(press(stand, p, "turn").yes(), "the staff can't be turned");
                r.check(at(r, pos[0]) == stand, "a turn makes another stand");
                r.equal(to, stand.front(), "where its first face points");
                r.check(ItemStack.matches(was, stand.staff()), "a turn changes the staff");
            }
        }).then(2, () -> r.equal(0, fallen(r, pos[0]).size(), "things on the ground after four turns"));
    }

    private static void keep(final Row r) {
        final ServerPlayer p = r.player("standkeep").player;
        final BlockPos[] pos = new BlockPos[1];
        r.then(5, () -> pos[0] = place(r, 0, 2)).then(5, () -> {
            final BlockPos at = pos[0];
            final StandEntity stand = at(r, at);
            hold(p, staff(data("s1+l1")));
            click(r, p, at);
            for (final Direction side : Direction.values()) r.check(r.level.getCapability(Capabilities.ItemHandler.BLOCK, at, side) == null, "a hopper reaches the staff");
            final CompoundTag saved = stand.saveWithoutMetadata(r.level.registryAccess());
            final StandEntity other = new StandEntity(at, r.level.getBlockState(at));
            other.loadWithComponents(saved, r.level.registryAccess());
            r.check(ItemStack.matches(stand.staff(), other.staff()) && !other.staff().isEmpty(), "the staff is not the same, saved and read");
            r.level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            final List<ItemEntity> ground = fallen(r, at);
            r.equal(1, ground.size(), "things on the ground when it is broken");
            r.equal(Optional.of(slice("s1")), spell(ground.getFirst().getItem(), 0), "the staff on the ground");
            ground.forEach(net.minecraft.world.entity.Entity::discard);
            r.check(HelveApi.surfaces().get(r.level, new SurfaceId(Cantrip.id("staff_stand"), at)).isEmpty(), "its parts are there still");

            final StandEntity moved = at(r, place(r, 0, 2));
            hold(p, staff(data("s1")));
            click(r, p, at);
            Clearable.tryClear(moved);
            r.level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            r.equal(0, fallen(r, at).size(), "things on the ground when a command moves it, staff and all");

            final ServerPlayer machine = FakePlayerFactory.getMinecraft(r.level);
            final StandEntity bare = at(r, place(r, 0, 2));
            hold(machine, staff(data("s1")));
            click(r, machine, at);
            r.check(bare.staff().isEmpty(), "a machine sets a staff on a stand");
            hold(machine, ItemStack.EMPTY);
        });
    }

    /** A workstation with this in it, as Cantrip 0.26.0 and older saved it in a pack that has given its name to the stand since, read as a chunk reads it. */
    private static BlockPos taken(final Row r, final ItemStack bench, final ItemStack compare) {
        final BlockPos at = r.floor.offset(0, 1, 2);
        final CompoundTag was = new CompoundTag();
        was.putString("id", "cantrip:workstation");
        was.putInt("x", at.getX());
        was.putInt("y", at.getY());
        was.putInt("z", at.getZ());
        ContainerHelper.saveAllItems(was, NonNullList.of(ItemStack.EMPTY, bench, compare, StationRows.raw(3)), r.level.registryAccess());
        final CompoundTag name = new CompoundTag();
        name.putString("Name", Cantrip.id("test_old_station").toString());
        final BlockState state = BlockState.CODEC.parse(NbtOps.INSTANCE, name).getOrThrow();
        r.level.setBlockAndUpdate(at, state);
        r.level.setBlockEntity(Objects.requireNonNull(BlockEntity.loadStatic(at, state, was, r.level.registryAccess()), "what lay in the workstation is lost"));
        return at;
    }

    private static int things(final List<ItemEntity> ground) {
        return ground.stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    /** A pack that gives its workstation up loses nothing that lay in one, and nobody gets it twice. */
    private static void station(final Row r) {
        final ServerPlayer p = r.player("standstation").player;
        final BlockPos[] pos = new BlockPos[1];
        r.then(5, () -> pos[0] = taken(r, staff(data("s1")), staff(data("s2")))).then(5, () -> {
            final BlockPos at = pos[0];
            final StandEntity stand = at(r, at);
            r.equal(Optional.of(slice("s1")), spell(stand.staff(), 0), "the staff from the bench");
            r.equal(List.of(1, 3), stand.remains().stream().map(ItemStack::getCount).toList(), "what lies at its foot");
            r.equal(Optional.of(slice("s2")), spell(stand.remains().getFirst(), 0), "the other staff");
            r.check(ItemStack.matches(StationRows.raw(3), stand.remains().getLast()), "the raw gems are not as they were");
            final StandEntity other = new StandEntity(at, r.level.getBlockState(at));
            other.loadWithComponents(stand.saveWithoutMetadata(r.level.registryAccess()), r.level.registryAccess());
            r.check(ItemStack.matches(stand.staff(), other.staff()) && ItemStack.listMatches(stand.remains(), other.remains()), "it is not the same, saved and read as a stand");
            guarded = at;
            try {
                r.check(!press(stand, p, "remains").yes(), "it can be taken where somebody guards the land");
            } finally {
                guarded = null;
            }
            hold(p, ItemStack.EMPTY);
            click(r, p, at);
            r.equal(List.of(1L, 3), List.of(staves(p), p.getInventory().countItem(Items.AMETHYST_SHARD)), "staves and raw gems of who clicked first");
            r.check(stand.remains().isEmpty() && !stand.staff().isEmpty(), "its foot is not bare, or its staff went too");
            click(r, p, at);
            r.check(!press(stand, p, "remains").yes(), "what was taken can be taken again");
            r.equal(List.of(1L, 3), List.of(staves(p), p.getInventory().countItem(Items.AMETHYST_SHARD)), "staves and raw gems after a second click");
            r.level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            r.equal(1, things(fallen(r, at)), "things on the ground when it is broken");
            fallen(r, at).forEach(net.minecraft.world.entity.Entity::discard);

            final CompoundTag item = new CompoundTag();
            item.putString("id", Cantrip.id("test_old_station").toString());
            item.putInt("count", 1);
            r.equal(BuiltInRegistries.ITEM.get(Cantrip.id("test_staff_stand")), ItemStack.parse(r.level.registryAccess(), item).orElseThrow().getItem(), "a workstation in a chest");
            pos[0] = taken(r, ItemStack.EMPTY, staff(data("s2")));
        }).then(5, () -> {
            r.equal(Optional.of(slice("s2")), spell(at(r, pos[0]).staff(), 0), "with nothing on the bench, the other staff");
            r.level.setBlockAndUpdate(pos[0], Blocks.AIR.defaultBlockState());
            r.equal(4, things(fallen(r, pos[0])), "things on the ground when one is broken that nobody clicked");
            fallen(r, pos[0]).forEach(net.minecraft.world.entity.Entity::discard);
        });
    }

    private static void closed(final Row r) {
        final ServerPlayer p = r.player("standclosed").player;
        final BlockPos[] pos = new BlockPos[1];
        r.then(5, () -> pos[0] = place(r, 0, 2)).then(5, () -> {
            final StandEntity stand = at(r, pos[0]);
            final InputClaim c = HeddleApi.inputClaims().claim(new InputClaimRequest(Cantrip.id("test"), r.level, new ClaimPlace.Blocks(Set.of(pos[0])), InputClaims.STINT_BAND, Set.of(PickButton.USE)));
            hold(p, staff(data("s1")));
            click(r, p, pos[0]);
            r.check(stand.staff().isEmpty() && !press(stand, p, "shaft").yes(), "a staff is set where a stint is at work");
            c.stop();
            click(r, p, pos[0]);
            r.check(!stand.staff().isEmpty(), "a staff can't be set once the stint is over");

            final WorldBorder border = r.level.getWorldBorder();
            final double x = border.getCenterX();
            final double z = border.getCenterZ();
            final double size = border.getSize();
            try {
                border.setCenter(pos[0].getX() + 500, pos[0].getZ());
                border.setSize(20);
                for (final String part : List.of("shaft", "grip", "face_0", "turn")) {
                    final Answer may = press(stand, p, part);
                    r.check(!may.yes() && may.reason().isPresent(), "outside the world's border its " + part + " can be worked, or no reason is given");
                }
            } finally {
                border.setCenter(x, z);
                border.setSize(size);
            }
            guarded = pos[0];
            try {
                for (final String part : List.of("shaft", "grip", "face_0", "turn")) r.check(!press(stand, p, part).yes(), "its " + part + " can be worked where somebody guards the land");
            } finally {
                guarded = null;
            }
            r.equal(Optional.of(slice("s1")), spell(stand.staff(), 0), "the staff nobody could touch");
            r.check(press(stand, p, "shaft").yes(), "a staff can't be taken where it is allowed");
        });
    }

    // ---- what it says --------------------------------------------------------------------------------------------------------

    /** A text as its keys and what fills them: a server has no mod's words. */
    static String say(final Component c) {
        final StringBuilder b = new StringBuilder();
        if (c.getContents() instanceof TranslatableContents t) {
            b.append(t.getKey());
            if (t.getArgs().length > 0) b.append('(').append(Arrays.stream(t.getArgs()).map(a -> a instanceof Component x ? say(x) : String.valueOf(a)).collect(Collectors.joining("|"))).append(')');
        } else if (c.getContents() instanceof PlainTextContents t) {
            b.append(t.text());
        }
        c.getSiblings().forEach(s -> b.append(say(s)));
        return b.toString();
    }

    private static String says(final StandEntity stand, final ServerPlayer p, final String part) {
        return stand.hands().look(p, part).words().stream().map(StandRows::say).collect(Collectors.joining(" / "));
    }

    private static String number(final ResourceLocation stat, final BigDecimal n) {
        return "cantrip.station.number(" + say(dev.acemagex.cantrip.station.Words.stat(stat)) + "|" + (n.signum() == 0 ? "0" : n.stripTrailingZeros().toPlainString()) + ")";
    }

    private static void numbers(final Row r) {
        final ServerPlayer p = r.player("standnumbers").player;
        final StaffData one = data("s1+l1", "s2+l4", "s3+l2", "s4+l6").withFrame(Optional.of(slice("f1"))).withWood(Optional.of(slice("w1"))).withEnchantment(Optional.of(slice("n1")));
        final BlockPos[] pos = new BlockPos[1];
        final String[] shown = new String[4];
        r.then(5, () -> pos[0] = place(r, 0, 2)).then(5, () -> {
            final StandEntity stand = at(r, pos[0]);
            hold(p, staff(one));
            click(r, p, pos[0]);
            for (int i = 0; i < 4; i++) shown[i] = says(stand, p, "face_" + i);
            for (final String part : List.of("shaft", "head", "grip", "turn")) r.check(!says(stand, p, part).isEmpty(), "nothing is said of its " + part);
            r.check(says(stand, p, "face_0").contains("cantrip.station.works"), "S1 with L1 is not said to work: " + shown[0]);
            press(stand, p, "shaft");
            give(r, p, one);
        }).then(2, () -> {
            for (int i = 0; i < 4; i++) {
                final ResolvedSpell cast = Cantrip.worlds().at(r.level).battle().resolve(p.getUUID(), i).orElseThrow();
                final List<ResourceLocation> stats = cast.stats().keySet().stream().sorted(dev.acemagex.cantrip.station.Words.STATS).limit(4).toList();
                for (final ResourceLocation stat : stats) {
                    r.check(shown[i].contains(number(stat, cast.stats().get(stat))), "face " + (i + 1) + " is not said to have the cast's " + number(stat, cast.stats().get(stat)) + ": " + shown[i]);
                }
            }
        });
    }

    /** A part's page as its reader has it: the title, the heads and each row, the cells with " = " between them. */
    private static List<String> paged(final StandEntity stand, final ServerPlayer p, final String part) {
        final Page page = stand.hands().page(p, part);
        return Stream.concat(Stream.of(List.of(page.title()), page.heads()), page.rows().stream()).map(l -> l.stream().map(StandRows::say).collect(Collectors.joining(" = "))).toList();
    }

    private static void page(final Row r) {
        final ServerPlayer p = r.player("standpage").player;
        final StaffData one = data("s1+l1", "s2", "+l4").withFrame(Optional.of(slice("f1"))).withWood(Optional.of(slice("w1"))).withEnchantment(Optional.of(slice("n1")));
        final BlockPos[] pos = new BlockPos[1];
        final List<String> shown = new ArrayList<>();
        r.then(5, () -> pos[0] = place(r, 0, 2)).then(5, () -> {
            final StandEntity stand = at(r, pos[0]);
            StationRows.know(p, "s1");
            r.check(stand.hands().page(p, "shaft").isEmpty(), "an empty stand has a page");
            hold(p, staff(one));
            click(r, p, pos[0]);
            for (final String part : List.of("shaft", "head", "grip", "face_3")) r.check(!stand.hands().page(p, part).isEmpty(), "there is no page of its " + part);
            r.check(stand.hands().page(p, "turn").isEmpty(), "the ring has a page");
            shown.addAll(paged(stand, p, "face_0"));

            final String list = String.join(" / ", paged(stand, p, "face_2"));
            r.check(list.contains("spell.cantrip_test.s1"), "a cut they know is not in the glyph's list: " + list);
            r.check(list.contains("cantrip.codex.unknown("), "the cuts they don't know are not counted: " + list);
            for (final String s : List.of("s2", "s3", "s4", "s6")) r.check(!list.contains("spell.cantrip_test." + s), "a cut they don't know is named: " + s + " in " + list);

            hold(p, gem("s3"));
            r.check(paged(stand, p, "face_2").get(1).contains("cantrip.workshop.with_gem(" + say(dev.acemagex.cantrip.station.Words.name("spell", slice("s3"))) + ")"), "the gem in the hand has no column: " + paged(stand, p, "face_2"));
            hold(p, staff(data("s4+l6")));
            r.check(paged(stand, p, "face_0").get(1).contains("cantrip.workshop.the_hand"), "the staff in the hand has no column: " + paged(stand, p, "face_0"));
            hold(p, ItemStack.EMPTY);
            press(stand, p, "shaft");
            give(r, p, one);
        }).then(2, () -> Cantrip.worlds().at(r.level).battle().resolve(p.getUUID(), 0).orElseThrow().stats().forEach((stat, n) -> {
            final String row = say(dev.acemagex.cantrip.station.Words.stat(stat)) + " = " + (n.signum() == 0 ? "0" : n.stripTrailingZeros().toPlainString());
            r.check(shown.contains(row), "the page has not the cast's " + row + ": " + shown);
        }));
    }

    private static void compared(final Row r) {
        final ServerPlayer p = r.player("standcompared").player;
        final BlockPos[] pos = new BlockPos[4];
        r.then(5, () -> {
            pos[0] = place(r, 0, 2);
            pos[1] = place(r, 1, 2);
            pos[2] = place(r, 4, 2);
            pos[3] = place(r, 5, 2);
        }).then(5, () -> {
            final StandEntity stand = at(r, pos[0]);
            hold(p, staff(data("s1+l1")));
            click(r, p, pos[0]);
            r.check(!says(stand, p, "face_0").contains("workshop.than_"), "one staff alone is compared with something");
            give(r, p, data("s1+l4"));
            r.check(says(stand, p, "face_0").contains("cantrip.workshop.in_hand"), "the staff in the hand is not told beside the one there");
            click(r, p, pos[3]);
            says(stand, p, "face_0");
            r.check(!Sight.of(p).marks(pos[3]), "a stand five blocks off is read");
            press(at(r, pos[3]), p, "shaft");
            click(r, p, pos[2]);
            says(stand, p, "face_0");
            r.check(Sight.of(p).marks(pos[2]), "their own staff four blocks off is not the one read");
            hold(p, staff(data("s1+l5")));
            click(r, p, pos[1]);
            says(stand, p, "face_0");
            r.check(Sight.of(p).marks(pos[2]) && !Sight.of(p).marks(pos[1]), "a stranger's staff goes before their own");
            press(at(r, pos[2]), p, "shaft");
            hold(p, ItemStack.EMPTY);
            says(stand, p, "face_0");
            r.check(Sight.of(p).marks(pos[1]) && !Sight.of(p).marks(pos[2]), "the nearest staff is not read once theirs is gone");
            r.level.setBlockAndUpdate(pos[1], Blocks.AIR.defaultBlockState());
            r.check(!says(stand, p, "face_0").contains("workshop.than_"), "a stand that is gone is still compared with");
            fallen(r, pos[1]).forEach(net.minecraft.world.entity.Entity::discard);
            pos[1] = place(r, 1, 2);
            hold(p, staff(data("s1+l5")));
            click(r, p, pos[1]);
            hold(p, gem("s2"));
            r.check(says(stand, p, "face_1").contains("spell.cantrip_test.s2"), "the gem in the hand is not told on the face looked at: " + says(stand, p, "face_1"));
            r.check(!stand.hands().look(p, "face_1").ghost().isEmpty(), "the gem in the hand does not stand on the face as a ghost");
            hold(p, ItemStack.EMPTY);
        }).then(20, () -> r.check(!Sight.of(p).marks(pos[1]), "the mark stays when nobody looks any more"));
    }
}
