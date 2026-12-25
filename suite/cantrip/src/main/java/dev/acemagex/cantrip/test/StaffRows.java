package dev.acemagex.cantrip.test;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.engine.ChargeBook;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.CutGem;
import dev.acemagex.cantrip.staff.GemStack;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.cantrip.staff.PartsValue;
import dev.acemagex.cantrip.staff.StaffEdits;
import dev.acemagex.cantrip.staff.StaffLines;
import dev.acemagex.cantrip.test.Rows.Row;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The staff as an item, its forms and whose it is (the sketch of 0.4.0, section 3). What holds an item stack cannot be
 *  tested plainly, so its forms are read and written here, on a server whose registries are there. */
final class StaffRows {

    private StaffRows() {
    }

    static void add(final Map<String, Consumer<Row>> rows) {
        rows.put("staff-forms", StaffRows::forms);
        rows.put("staff-unknown-kept", StaffRows::unknownKept);
        rows.put("staff-edits", StaffRows::edits);
        rows.put("staff-charges", StaffRows::charges);
        rows.put("staff-elsewhere", StaffRows::elsewhere);
        rows.put("staff-handed-over", StaffRows::handedOver);
        rows.put("staff-login", StaffRows::login);
        rows.put("gem-back", StaffRows::gemBack);
        rows.put("staff-parts-under-spend", StaffRows::partsUnderSpend);
        rows.put("staff-emptied", StaffRows::emptied);
        rows.put("staff-lines", StaffRows::lines);
    }

    /** A file of the slice's; one of the rows' own is written with its namespace, {@code cantrip_rows:zombie}. */
    static ResourceLocation slice(final String path) {
        return path.indexOf(':') < 0 ? ResourceLocation.fromNamespaceAndPath("cantrip_test", path) : ResourceLocation.parse(path);
    }

    static ItemStack gem(final String spell) {
        final ItemStack s = new ItemStack(BuiltInRegistries.ITEM.get(Cantrip.definitions().gems().get(Cantrip.definitions().spells().get(slice(spell)).gem().orElseThrow()).cut()));
        s.set(CantripItems.CUT_GEM.get(), CutGem.of(slice(spell)));
        return s;
    }

    /** A test staff of faces written short: {@code s1}, {@code s1+l1}, {@code +l1} or nothing. */
    static StaffData data(final String... faces) {
        StaffData d = StaffData.BARE;
        for (int i = 0; i < faces.length; i++) {
            final int plus = faces[i].indexOf('+');
            final String spell = plus < 0 ? faces[i] : faces[i].substring(0, plus);
            StaffData.Face f = StaffData.Face.EMPTY;
            if (!spell.isEmpty()) f = f.withGem(GemStack.of(gem(spell)));
            if (plus >= 0) f = f.withGlyph(Optional.of(slice(faces[i].substring(plus + 1))));
            d = d.withFace(i, f);
        }
        return d;
    }

    static ItemStack staff(final StaffData data) {
        final ItemStack s = new ItemStack(BuiltInRegistries.ITEM.get(CantripItems.TEST_STAFF));
        s.set(CantripItems.STAFF.get(), data);
        return s;
    }

    /** Puts a staff in a stand-in's main hand, theirs. */
    static void give(final Row r, final ServerPlayer p, final StaffData data) {
        p.setItemInHand(InteractionHand.MAIN_HAND, staff(data));
        r.check(CantripItems.attune(p, p.getMainHandItem()), "the staff was not attuned");
        r.check(r.staves.look(p), "an attuned staff in the hand was not found");
    }

    static StaffData on(final ItemStack stack) {
        return stack.get(CantripItems.STAFF.get());
    }

    private static ItemStack throughTag(final Row r, final ItemStack s) {
        final Tag t = s.save(r.level.registryAccess());
        return ItemStack.parse(r.level.registryAccess(), t).orElseThrow();
    }

    private static ItemStack throughWire(final Row r, final ItemStack s) {
        final RegistryFriendlyByteBuf b = new RegistryFriendlyByteBuf(Unpooled.buffer(), r.level.registryAccess());
        ItemStack.STREAM_CODEC.encode(b, s);
        return ItemStack.STREAM_CODEC.decode(b);
    }

    /** A staff saved and read, and sent and read, is the same staff to the game: same parts, same gems, names and all. */
    private static void forms(final Row r) {
        r.then(1, () -> {
            final ItemStack named = gem("s1");
            named.set(DataComponents.CUSTOM_NAME, Component.literal("Old Faithful"));
            StaffData d = data("s1+l1", "s2", "+l4").withFrame(Optional.of(slice("f1"))).withWood(Optional.of(slice("w1"))).withEnchantment(Optional.of(slice("n1"))).withId(UUID.randomUUID());
            d = d.withFace(0, d.faces().get(0).withGem(GemStack.of(named)))
                    .withCharges(new StaffData.Charges(Map.of(slice("s1"), new ChargeBook.SpellState(3, 400, 500)), Optional.of(UUID.randomUUID()), 360));
            final ItemStack s = staff(d);
            for (final ItemStack back : List.of(throughTag(r, s), throughWire(r, s), throughWire(r, throughTag(r, s)))) {
                r.check(on(back) != on(s), "the staff did not go through its form");
                r.check(ItemStack.matches(s, back), "a staff read back is another staff: " + on(back) + " for " + on(s));
                r.equal(on(s).hashCode(), on(back).hashCode(), "the hash");
                r.equal(Component.literal("Old Faithful"), on(back).faces().get(0).gem().stack().get(DataComponents.CUSTOM_NAME), "the gem's own name");
            }
            final ItemStack other = staff(d.withFace(1, d.faces().get(1).withGem(GemStack.of(gem("s3")))));
            r.check(!ItemStack.matches(s, other), "another gem makes no other staff");
            on(s).faces().get(0).gem().stack().shrink(1);
            r.check(!on(s).faces().get(0).gem().isEmpty(), "a gem handed out can be changed under the staff");
        });
    }

    /** What this version does not know, or cannot read, is there again when the staff is written. */
    private static void unknownKept(final Row r) {
        r.then(1, () -> {
            final ItemStack s = staff(data("s1+l1", "s2"));
            final CompoundTag tag = (CompoundTag) s.save(r.level.registryAccess());
            final CompoundTag staff = tag.getCompound("components").getCompound("cantrip:staff");
            r.equal(1, staff.getInt("format"), "the staff's format, always written");
            staff.putString("polish", "beeswax");
            final CompoundTag charges = new CompoundTag();
            charges.putInt("overcharge", 3);
            final CompoundTag one = new CompoundTag();
            one.putInt("spent", 2);
            one.putString("source", "shrine");
            final CompoundTag spells = new CompoundTag();
            spells.put("cantrip_test:s1", one);
            charges.put("spells", spells);
            staff.put("charges", charges);
            final ListTag faces = staff.getList("faces", Tag.TAG_COMPOUND);
            faces.getCompound(0).putInt("depth", 3);
            final CompoundTag gem = faces.getCompound(0).getCompound("gem").getCompound("components").getCompound("cantrip:cut_gem");
            r.equal(1, gem.getInt("format"), "the gem's format, always written");
            gem.putString("flaw", "cloudy");
            gem.putInt("format", 2);
            faces.getCompound(1).getCompound("gem").putString("id", "cantrip_test:no_such_item");
            staff.putString("frame", "cantrip_test:no_such_frame");
            final ItemStack read = ItemStack.parse(r.level.registryAccess(), tag).orElseThrow();
            r.check(on(read) != null, "a gem of an item that is gone took the whole staff with it");
            r.check(on(read).faces().get(1).gem().unreadable(), "the lost gem reads as a gem");
            r.equal(Optional.of(slice("s1")), CantripItems.spellOf(on(read).faces().get(0).gem().stack()), "the other gem");
            r.equal(tag, read.save(r.level.registryAccess()), "written again");
            r.equal(tag, throughWire(r, read).save(r.level.registryAccess()), "sent, and written again");
            final StaffData.Charges spent = on(read).charges().next(Map.of(slice("s1"), new ChargeBook.SpellState(3, -1, 0)), new UUID(1, 1), 9);
            final ItemStack after = staff(on(read).withCharges(spent));
            final CompoundTag written = ((CompoundTag) after.save(r.level.registryAccess())).getCompound("components").getCompound("cantrip:staff").getCompound("charges");
            r.equal(3, written.getInt("overcharge"), "kept when a charge is spent");
            r.equal("shrine", written.getCompound("spells").getCompound("cantrip_test:s1").getString("source"), "and beside the spell's own count");
            r.equal(3, written.getCompound("spells").getCompound("cantrip_test:s1").getInt("spent"), "which moved");

            final CompoundTag later = tag.copy();
            final CompoundTag laterStaff = later.getCompound("components").getCompound("cantrip:staff");
            laterStaff.putInt("format", 2);
            laterStaff.putString("faces", "no list any more");
            final ItemStack newer = ItemStack.parse(r.level.registryAccess(), later).orElseThrow();
            r.check(on(newer) != null && !on(newer).readable(), "a later format is read as this one's");
            r.equal(later, newer.save(r.level.registryAccess()), "a later format written again");
            r.check(StaffEdits.glyph(on(newer), 0, Optional.empty()).error().isPresent(), "a later format was changed");
        });
    }

    private static void edits(final Row r) {
        r.then(1, () -> {
            final StaffData d = data("s1", "s2");
            r.check(StaffEdits.gem(d, 2, GemStack.of(gem("s1")), g -> CantripItems.spellOf(g.stack())).error().isPresent(), "a spell twice on one staff");
            r.check(StaffEdits.gem(d, 0, GemStack.of(gem("s1")), g -> CantripItems.spellOf(g.stack())).error().isEmpty(), "its own gem set again is refused");
            r.check(StaffEdits.gem(d, 2, GemStack.of(new ItemStack(Items.STICK)), g -> CantripItems.spellOf(g.stack())).error().isPresent(), "a stick for a gem");
            r.check(StaffEdits.gem(d, 4, GemStack.EMPTY, g -> CantripItems.spellOf(g.stack())).error().isPresent(), "a fifth face");
            r.equal(1, StaffEdits.gem(d, 2, GemStack.of(gem("s3").copyWithCount(5)), g -> CantripItems.spellOf(g.stack())).getOrThrow().faces().get(2).gem().stack().getCount(), "gems on one face");
        });
    }

    /** Charges go onto the held staff as they are spent, once, and an idle staff is neither rewritten nor sent. */
    private static void charges(final Row r) {
        final StandIn s = r.player("charges");
        final ServerPlayer p = s.player;
        final StaffData[] was = new StaffData[1];
        r.then(5, () -> give(r, p, data("s1+l4", "s4")))
                .then(5, () -> {
                    was[0] = on(p.getMainHandItem());
                    s.all();
                })
                .then(20, () -> {
                    r.check(on(p.getMainHandItem()) == was[0], "an idle staff was written");
                    r.equal(0L, s.all().stream().filter(x -> x instanceof ClientboundContainerSetSlotPacket).count(), "an idle staff was sent");
                    r.staves.of(p.getUUID()).spend(slice("s4"), 60, Optional.empty(), false, 1_000);
                })
                .then(2, () -> {
                    final StaffData now = on(p.getMainHandItem());
                    r.equal(1, now.charges().spells().get(slice("s4")).spent(), "written on the staff");
                    r.equal(Optional.of(p.getUUID()), now.charges().bearer(), "its bearer");
                    r.check(now.sameParts(was[0]), "its parts changed with its charges");
                    r.check(!p.getMainHandItem().getItem().shouldCauseReequipAnimation(staff(was[0]), p.getMainHandItem(), false), "a charge spent pulls the staff up anew");
                    r.check(!p.getMainHandItem().getItem().shouldCauseBlockBreakReset(staff(was[0]), p.getMainHandItem()), "a charge spent starts the block being mined over");
                    r.check(p.getMainHandItem().getItem().shouldCauseReequipAnimation(staff(data("s1")), p.getMainHandItem(), false), "another staff is not pulled up");
                    r.equal(1L, s.all().stream().filter(x -> x instanceof ClientboundContainerSetSlotPacket).count(), "times it was sent");
                });
    }

    /** In the bag it still counts; in nobody's hands it does not; a copy in the hand comes before one in the bag. */
    private static void elsewhere(final Row r) {
        final ServerPlayer p = r.player("elsewhere").player;
        final ItemStack[] chest = new ItemStack[1];
        final long[] version = new long[1];
        r.then(5, () -> {
            give(r, p, data("s1"));
            version[0] = r.staves.loadout(p.getUUID()).orElseThrow().version();
            p.getInventory().setItem(20, p.getMainHandItem());
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        }).then(2, () -> {
            r.equal(version[0], r.staves.loadout(p.getUUID()).orElseThrow().version(), "the loadout of a staff that only moved");
            r.check(!r.staves.inHand(p, InteractionHand.MAIN_HAND), "a staff in the bag is in the hand");
            chest[0] = p.getInventory().removeItemNoUpdate(20);
        }).then(2, () -> {
            r.check(r.staves.loadout(p.getUUID()).isEmpty(), "a staff that is gone still counts");
            r.equal(0, r.staves.of(p.getUUID()).state().size(), "a book with no staff");
            p.getInventory().setItem(21, chest[0].copy());
            p.setItemInHand(InteractionHand.OFF_HAND, chest[0]);
        }).then(2, () -> {
            r.check(r.staves.inHand(p, InteractionHand.OFF_HAND), "of two copies the held one counts");
            r.check(r.staves.loadout(p.getUUID()).orElseThrow().version() > version[0], "a version came round again");
        });
    }

    /** Another player's staff keeps what was spent, and its waits as the time they had left on the last bearer's clock. */
    private static void handedOver(final Row r) {
        final ServerPlayer a = r.player("giver").player;
        final StandIn[] b = new StandIn[1];
        r.then(40, () -> {
            give(r, a, data("s2"));
            final long clock = dev.acemagex.heddle.api.HeddleApi.activities().clock(a);
            r.staves.of(a.getUUID()).spend(slice("s2"), 30, Optional.empty(), false, clock);
            r.staves.write(a);
            b[0] = r.player("taker", 2, 0);
            final ItemStack staff = a.getMainHandItem();
            a.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            b[0].player.setItemInHand(InteractionHand.MAIN_HAND, staff);
            r.check(CantripItems.attune(b[0].player, staff), "the taker cannot attune it");
            r.staves.look(b[0].player);
            final long theirs = dev.acemagex.heddle.api.HeddleApi.activities().clock(b[0].player);
            r.check(Math.abs(theirs - clock) > 20, "the two clocks do not differ: the row shows nothing");
            final ChargeBook.SpellState s = r.staves.of(b[0].player.getUUID()).state(slice("s2"));
            r.equal(1, s.spent(), "spent");
            r.equal(theirs + 30, s.readyAt(), "ready on the taker's clock");
        });
    }

    /** Leaving and coming back: attuned still, the selected face, the tempo, the charges; another version for the loadout. */
    private static void login(final Row r) {
        final StandIn[] s = {r.player("login")};
        final long[] version = new long[1];
        final long[] left = new long[1];
        r.then(5, () -> {
            final ServerPlayer p = s[0].player;
            give(r, p, data("s1", "s2"));
            CantripItems.CASTER.update(p, c -> c.withSelected(2));
            final long clock = dev.acemagex.heddle.api.HeddleApi.activities().clock(p);
            r.staves.of(p.getUUID()).spend(slice("s1"), 0, Optional.empty(), false, clock);
            r.staves.tempo(p.getUUID()).pushCombat(clock, 100);
            version[0] = r.staves.loadout(p.getUUID()).orElseThrow().version();
            left[0] = r.staves.tempo(p.getUUID()).combatUntil() - clock;
            s[0].leave();
        }).then(30, () -> {
            s[0] = r.player("login");
            final ServerPlayer p = s[0].player;
            r.check(r.staves.inHand(p, InteractionHand.MAIN_HAND), "no longer attuned after coming back");
            r.equal(2, CantripItems.CASTER.get(p).selected(), "the selected face");
            r.equal(1, r.staves.of(p.getUUID()).state(slice("s1")).spent(), "spent");
            r.equal(left[0], r.staves.tempo(p.getUUID()).combatUntil() - dev.acemagex.heddle.api.HeddleApi.activities().clock(p), "ticks of combat left");
            r.check(r.staves.loadout(p.getUUID()).orElseThrow().version() > version[0], "a login's loadout has an old version");
        });
    }

    /** Its parts changed by someone else in the very tick a charge went, before either was written: both stand. */
    private static void partsUnderSpend(final Row r) {
        final ServerPlayer p = r.player("under").player;
        r.then(5, () -> {
            give(r, p, data("s3", "s1"));
            r.staves.of(p.getUUID()).spend(slice("s3"), 0, Optional.empty(), false, 0);
            p.getMainHandItem().set(CantripItems.STAFF.get(), StaffEdits.glyph(on(p.getMainHandItem()), 1, Optional.of(slice("l1"))).getOrThrow());
            r.check(r.staves.look(p), "the new part was not seen");
        }).then(2, () -> {
            final StaffData d = on(p.getMainHandItem());
            r.equal(1, d.charges().spells().get(slice("s3")).spent(), "the charge, on the staff");
            r.equal(Optional.of(slice("l1")), d.faces().get(1).glyph(), "the glyph, on the staff");
            r.equal(Optional.of(slice("l1")), r.staves.loadout(p.getUUID()).orElseThrow().faces().get(1).glyph(), "the glyph, in use");
        });
    }

    /** Emptied by command: each face's most is spent and no more, and what is not on a face is left alone. */
    private static void emptied(final Row r) {
        final ServerPlayer p = r.player("emptied").player;
        r.then(5, () -> {
            give(r, p, data("s3", "s1"));
            r.staves.of(p.getUUID()).spend(slice("s4"), 0, Optional.empty(), false, 0);
            r.level.getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2), "cantrip charges empty");
            final int most = Cantrip.worlds().at(r.level).battle().resolve(p.getUUID(), 0).orElseThrow().whole(dev.acemagex.cantrip.engine.StatDef.MAX_CHARGES, 0);
            r.equal(most, on(p.getMainHandItem()).charges().spells().get(slice("s3")).spent(), "spent of the first face's");
            r.equal(1, on(p.getMainHandItem()).charges().spells().get(slice("s4")).spent(), "spent of a spell on no face");
            r.staves.of(p.getUUID()).cool(slice("s3"), 60, dev.acemagex.heddle.api.HeddleApi.activities().clock(p));
            final long ready = r.staves.of(p.getUUID()).state(slice("s3")).readyAt();
            r.level.getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2), "cantrip charges full");
            r.check(on(p.getMainHandItem()).charges().spells().values().stream().allMatch(x -> x.spent() == 0), "filled, and something is still spent");
            r.equal(ready, on(p.getMainHandItem()).charges().spells().get(slice("s3")).readyAt(), "a cooldown, which filling leaves");
        });
    }

    /** What is said of a gem by others stands under its face. */
    private static void lines(final Row r) {
        r.then(1, () -> {
            final List<Component> plain = StaffLines.of(data("s1", "s2"), PartsValue.of(Cantrip.definitions()));
            final List<Component> more = StaffLines.of(data("s1", "s2"), PartsValue.of(Cantrip.definitions()), g -> g.isEmpty() ? List.of() : List.of(Component.literal("Flawless")));
            r.equal(plain.size() + 2, more.size(), "lines");
            r.equal("   Flawless", more.get(more.size() - 3).getString(), "under the second face");
        });
    }

    /** A gem taken out and another of the same spell set: its charges are still spent (contract 3.1). */
    private static void gemBack(final Row r) {
        final ServerPlayer p = r.player("gems").player;
        r.then(5, () -> {
            give(r, p, data("s3", "s1"));
            for (int i = 0; i < 3; i++) r.staves.of(p.getUUID()).spend(slice("s3"), 0, Optional.empty(), false, 0);
            r.staves.write(p);
            p.getMainHandItem().set(CantripItems.STAFF.get(), StaffEdits.gem(on(p.getMainHandItem()), 0, GemStack.EMPTY, g -> Optional.empty()).getOrThrow());
        }).then(3, () -> {
            r.equal(Optional.empty(), r.staves.loadout(p.getUUID()).orElseThrow().faces().get(0).spell(), "the empty face");
            p.getMainHandItem().set(CantripItems.STAFF.get(),
                    StaffEdits.gem(on(p.getMainHandItem()), 3, GemStack.of(gem("s3")), g -> CantripItems.spellOf(g.stack())).getOrThrow());
        }).then(3, () -> {
            r.equal(Optional.of(slice("s3")), r.staves.loadout(p.getUUID()).orElseThrow().faces().get(3).spell(), "the new gem's face");
            r.equal(3, r.staves.of(p.getUUID()).state(slice("s3")).spent(), "spent");
            r.staves.of(p.getUUID()).restore(slice("s3"), 5, false, 1);
        }).then(3, () -> r.equal(2, on(p.getMainHandItem()).charges().spells().get(slice("s3")).spent(), "on the staff after one came back"));
    }
}
