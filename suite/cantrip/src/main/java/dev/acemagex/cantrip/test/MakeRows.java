package dev.acemagex.cantrip.test;

import static dev.acemagex.cantrip.test.StaffRows.data;
import static dev.acemagex.cantrip.test.StaffRows.gem;
import static dev.acemagex.cantrip.test.StaffRows.on;
import static dev.acemagex.cantrip.test.StaffRows.slice;
import static dev.acemagex.cantrip.test.StaffRows.staff;

import com.google.gson.JsonParser;
import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.engine.ChargeBook;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.cantrip.test.Rows.Row;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.Verdict;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The five outcomes that make magic things, run as a pack's rule runs them [contract 7.3]: on the stacks a rule is about to
 *  give, beside the ones it was asked about. And the two conditions that ask before such work. */
final class MakeRows {

    private MakeRows() {
    }

    static void add(final Map<String, Consumer<Row>> rows) {
        rows.put("make-staff", MakeRows::makeStaff);
        rows.put("make-staff-log", MakeRows::staffFromLog);
        rows.put("carve-glyph", MakeRows::carveGlyph);
        rows.put("carve-glyph-taken", MakeRows::faceTaken);
        rows.put("enchant-staff", MakeRows::enchantStaff);
        rows.put("make-worked", MakeRows::worked);
        rows.put("cut-gem", MakeRows::cutGem);
        rows.put("learn-spell", MakeRows::learnSpell);
        rows.put("staff-takes", MakeRows::staffTakes);
        rows.put("knows-spell", MakeRows::knowsSpell);
    }

    /** An outcome from its settings, the names in them the slice's. */
    private static Outcome outcome(final Row r, final String type, final String settings) {
        return HeddleApi.rules(r.level.registryAccess()).outcome(JsonParser.parseString("{\"type\":\"cantrip:" + type + "\"," + settings.replace('\'', '"').replace("~", "cantrip_test:") + "}")).getOrThrow();
    }

    private static RuleContext.Builder by(final Row r, final StandIn s) {
        return RuleContext.of(r.level).actor(s.player);
    }

    /** What comes of a stack that is about to be given. */
    private static ItemStack run(final Outcome o, final RuleContext.Builder ctx, final ItemStack given) {
        final Outputs out = Outputs.ofItems(List.of(given));
        o.apply(ctx.build(), out);
        return out.items().get(0);
    }

    /** The keys of what a stand-in was told over the hotbar since last asked. */
    private static List<String> told(final StandIn s) {
        return s.all().stream().filter(x -> x instanceof ClientboundSystemChatPacket c && c.overlay())
                .map(x -> ((ClientboundSystemChatPacket) x).content().getContents() instanceof TranslatableContents t ? t.getKey() : "words of no key").toList();
    }

    private static Optional<ResourceLocation> its(final String path) {
        return Optional.of(slice(path));
    }

    private static List<Optional<ResourceLocation>> glyphs(final ItemStack staff) {
        return on(staff).faces().stream().map(StaffData.Face::glyph).toList();
    }

    /** A staff item with nothing on it becomes a staff of a frame and a wood, once; a rule's other stacks are left alone. */
    private static void makeStaff(final Row r) {
        final StandIn s = r.player("makestaff");
        r.then(5, () -> {
            r.check(BuiltInRegistries.ITEM.containsKey(Cantrip.id("broken_staff")), "there is no broken staff");
            final Outcome f1 = outcome(r, "make_staff", "'frame':'~f1','wood':'~w1'");
            final Outputs out = Outputs.builder().item(new ItemStack(Items.STICK)).item(new ItemStack(BuiltInRegistries.ITEM.get(CantripItems.TEST_STAFF))).build();
            told(s);
            f1.apply(by(r, s).build(), out);
            r.check(ItemStack.matches(new ItemStack(Items.STICK), out.items().get(0)), "the stick beside it was changed");
            final ItemStack made = out.items().get(1);
            r.equal(its("f1"), on(made).frame(), "the frame");
            r.equal(its("w1"), on(made).wood(), "the wood");
            r.equal(List.of(), told(s), "said of a staff that was made");
            final ItemStack again = run(outcome(r, "make_staff", "'frame':'~f2','wood':'~w2'"), by(r, s), made);
            r.check(ItemStack.matches(made, again), "a finished staff was made over: " + on(again));
            r.equal(List.of("cantrip.make.made"), told(s), "said of a finished staff");
            r.equal(its("f2"), on(run(outcome(r, "make_staff", "'frame':'~f2'"), by(r, s), staff(StaffData.BARE))).frame(), "a frame with no wood named");
            r.check(ItemStack.matches(staff(StaffData.BARE), run(outcome(r, "make_staff", "'frame':'~no_such'"), by(r, s), staff(StaffData.BARE))), "a frame no file has was put on");
            r.check(ItemStack.matches(staff(StaffData.BARE), run(outcome(r, "make_staff", "'frame':'~f1','wood':'~no_such'"), by(r, s), staff(StaffData.BARE))), "a wood no file has made a staff");
            // a rule may name one of the stacks it gives, and has no player where a machine runs it
            final Outputs named = Outputs.builder().item("staff", staff(StaffData.BARE)).item("spare", staff(StaffData.BARE)).build();
            outcome(r, "make_staff", "'frame':'~f1','subject':'staff'").apply(RuleContext.of(r.level).build(), named);
            r.equal(its("f1"), on(named.item("staff").orElseThrow()).frame(), "the frame of the stack it was pointed at");
            r.equal(Optional.empty(), on(named.item("spare").orElseThrow()).frame(), "the frame of the other");

            final CompoundTag later = (CompoundTag) staff(StaffData.BARE).save(r.level.registryAccess());
            later.getCompound("components").getCompound("cantrip:staff").putInt("format", 2);
            final ItemStack newer = ItemStack.parse(r.level.registryAccess(), later).orElseThrow();
            r.check(ItemStack.matches(newer, run(f1, by(r, s), newer)), "a later version's staff was changed");
            r.equal(List.of("cantrip.staff.newer"), told(s), "said of a later version's staff");
        });
    }

    /** The wood is the log's that went into it: a block that stood there, or an item. */
    private static void staffFromLog(final Row r) {
        final StandIn s = r.player("makelog");
        r.then(5, () -> {
            final Outcome o = outcome(r, "make_staff", "'frame':'~f1','log':'log'");
            final Map<Block, Optional<ResourceLocation>> woods = Map.of(Blocks.OAK_LOG, its("w1"), Blocks.STRIPPED_BIRCH_LOG, its("w2"), Blocks.STONE, Optional.empty());
            woods.forEach((block, wood) -> {
                final ItemStack fromItem = run(o, by(r, s).itemSubject("log", new ItemStack(block)), staff(StaffData.BARE));
                final ItemStack fromBlock = run(o, by(r, s).blockSubject("log", r.floor.above(), block.defaultBlockState()), staff(StaffData.BARE));
                for (final ItemStack made : List.of(fromItem, fromBlock)) {
                    r.equal(its("f1"), on(made).frame(), "the frame, of " + block);
                    r.equal(wood, on(made).wood(), "the wood, of " + block);
                }
            });
            final ItemStack plain = run(o, by(r, s), staff(StaffData.BARE));
            r.equal(its("f1"), on(plain).frame(), "the frame, with no log there");
            r.equal(Optional.empty(), on(plain).wood(), "the wood, with no log there");
        });
    }

    /** A glyph goes on the face a rule names, or counts out, or on the first that has none. */
    private static void carveGlyph(final Row r) {
        final StandIn s = r.player("carve");
        final Optional<ResourceLocation> no = Optional.empty();
        r.then(5, () -> {
            told(s);
            final ItemStack bare = staff(data("s1", "s2"));
            r.equal(List.of(no, no, its("l1"), no), glyphs(run(outcome(r, "carve_glyph", "'glyph':'~l1','face':3"), by(r, s), bare)), "glyphs, the third face named");
            r.equal(List.of(no, its("l1"), no, no), glyphs(run(outcome(r, "carve_glyph", "'glyph':'~l1','face':{'type':'heddle:sum','terms':[1,1]}"), by(r, s), bare)), "glyphs, the face counted out");
            final Outcome first = outcome(r, "carve_glyph", "'glyph':'~l2'");
            final ItemStack one = run(first, by(r, s), staff(data("s1+l1", "s2", "+l3")));
            r.equal(List.of(its("l1"), its("l2"), its("l3"), no), glyphs(one), "glyphs, no face named");
            r.equal(its("s2"), CantripItems.spellOf(on(one).faces().get(1).gem().stack()), "the gem on the carved face");
            r.equal(List.of(its("l1"), its("l2"), its("l3"), its("l2")), glyphs(run(first, by(r, s), one)), "glyphs, no face named again");
            r.equal(List.of(), told(s), "said of glyphs that were carved");
            r.check(ItemStack.matches(bare, run(outcome(r, "carve_glyph", "'glyph':'~l1','face':{'type':'heddle:sum','terms':[4,1]}"), by(r, s), bare)), "a fifth face was carved");
            r.check(ItemStack.matches(bare, run(outcome(r, "carve_glyph", "'glyph':'~no_such'"), by(r, s), bare)), "a glyph no file has was carved");
        });
    }

    /** A face with a glyph keeps it. */
    private static void faceTaken(final Row r) {
        final StandIn s = r.player("carvetaken");
        r.then(5, () -> {
            told(s);
            final ItemStack was = staff(data("s1+l1", "s2"));
            r.check(ItemStack.matches(was, run(outcome(r, "carve_glyph", "'glyph':'~l2','face':1"), by(r, s), was)), "a glyph was carved over another");
            r.equal(List.of("cantrip.make.face_taken"), told(s), "said of a taken face");
            final ItemStack full = staff(data("+l1", "+l2", "+l3", "+l4"));
            r.check(ItemStack.matches(full, run(outcome(r, "carve_glyph", "'glyph':'~l5'"), by(r, s), full)), "a fifth glyph was carved");
            r.equal(List.of("cantrip.make.faces_full"), told(s), "said of a staff with no free face");
        });
    }

    /** An enchantment is for good. */
    private static void enchantStaff(final Row r) {
        final StandIn s = r.player("enchant");
        r.then(5, () -> {
            told(s);
            final ItemStack one = run(outcome(r, "enchant_staff", "'enchantment':'~n1'"), by(r, s), staff(data("s1+l1")));
            r.equal(its("n1"), on(one).enchantment(), "the enchantment");
            r.equal(its("l1"), on(one).faces().get(0).glyph(), "the glyph beside it");
            r.equal(List.of(), told(s), "said of a staff that was enchanted");
            r.check(ItemStack.matches(one, run(outcome(r, "enchant_staff", "'enchantment':'~n2'"), by(r, s), one)), "a second enchantment was put on");
            r.equal(List.of("cantrip.make.enchanted"), told(s), "said of an enchanted staff");
            r.equal(Optional.empty(), on(run(outcome(r, "enchant_staff", "'enchantment':'~no_such'"), by(r, s), staff(data("s1")))).enchantment(), "an enchantment no file has");
        });
    }

    /** A staff that was used up to be worked comes back itself: its gems, its charges, its name and its ID; and when the work is
     *  refused, as it was. */
    private static void worked(final Row r) {
        final StandIn s = r.player("worked");
        r.then(5, () -> {
            told(s);
            final ItemStack old = staff(data("s1+l1", "s2").withFrame(its("f1")).withId(UUID.randomUUID())
                    .withCharges(new StaffData.Charges(Map.of(slice("s1"), new ChargeBook.SpellState(3, 400, 500)), Optional.of(s.player.getUUID()), 360)));
            old.set(DataComponents.CUSTOM_NAME, Component.literal("Old Faithful"));
            final ItemStack before = old.copy();
            final Outputs out = Outputs.builder().item("product", new ItemStack(BuiltInRegistries.ITEM.get(CantripItems.TEST_STAFF))).build();
            final RuleContext ctx = by(r, s).itemSubject("staff", old).build();
            outcome(r, "carve_glyph", "'glyph':'~l2','from':'staff','subject':'product'").apply(ctx, out);
            final ItemStack carved = old.copy();
            carved.set(CantripItems.STAFF.get(), on(old).withFace(1, on(old).faces().get(1).withGlyph(its("l2"))));
            r.check(ItemStack.matches(carved, out.item("product").orElseThrow()), "what came back is not the staff with its glyph: " + on(out.item("product").orElseThrow()));
            r.check(ItemStack.matches(before, old), "the staff that was worked on was changed itself");

            final Outputs refused = Outputs.ofItems(List.of(staff(StaffData.BARE)));
            outcome(r, "carve_glyph", "'glyph':'~l2','face':1,'from':'staff'").apply(ctx, refused);
            r.check(ItemStack.matches(before, refused.items().get(0)), "a refused carving took the staff: " + on(refused.items().get(0)));
            r.equal(List.of("cantrip.make.face_taken"), told(s), "said of it");

            final Outputs none = Outputs.ofItems(List.of(staff(StaffData.BARE)));
            outcome(r, "enchant_staff", "'enchantment':'~n1','from':'staff'").apply(by(r, s).itemSubject("staff", new ItemStack(Items.STICK)).build(), none);
            r.check(ItemStack.matches(staff(StaffData.BARE), none.items().get(0)), "a stick was enchanted");
        });
    }

    /** A raw gem cut into a spell its player knows, with all it had on it; and for one who does not, it stays raw. */
    private static void cutGem(final Row r) {
        final StandIn s = r.player("cutgem");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            CantripItems.CASTER.update(p, c -> c.withKnown(new TreeSet<>(Set.of(slice("s7")))));
            told(s);
            final ItemStack raw = new ItemStack(Items.AMETHYST_SHARD, 3);
            raw.set(DataComponents.CUSTOM_NAME, Component.literal("Flawless"));
            final ItemStack cut = run(outcome(r, "cut_gem", "'spell':'~s7'"), by(r, s), raw);
            final ItemStack wanted = gem("s7").copyWithCount(3);
            wanted.set(DataComponents.CUSTOM_NAME, Component.literal("Flawless"));
            r.check(ItemStack.matches(wanted, cut), "a cut gem that is not the raw one cut: " + cut + " " + cut.getComponentsPatch());
            r.equal(List.of(), told(s), "said of a gem that was cut");

            r.check(ItemStack.matches(raw, run(outcome(r, "cut_gem", "'spell':'~s1'"), by(r, s), raw)), "a cut they do not know");
            r.equal(List.of("cantrip.make.unknown_cut"), told(s), "said of a cut they do not know");
            r.check(ItemStack.matches(raw, run(outcome(r, "cut_gem", "'spell':'~s7'"), RuleContext.of(r.level), raw)), "a cut made by nobody");
            r.equal(its("s1"), CantripItems.spellOf(run(outcome(r, "cut_gem", "'spell':'~s1','known':false"), RuleContext.of(r.level), raw)), "a cut a rule gives to anyone");
            r.check(ItemStack.matches(new ItemStack(Items.LAPIS_LAZULI), run(outcome(r, "cut_gem", "'spell':'~s7'"), by(r, s), new ItemStack(Items.LAPIS_LAZULI))), "another type's gem was cut");

            // the raw gem used up, and the cut item about to be given
            final RuleContext.Builder used = by(r, s).itemSubject("gem", raw);
            final ItemStack one = run(outcome(r, "cut_gem", "'spell':'~s7','from':'gem'"), used, new ItemStack(Items.PRISMARINE_SHARD));
            r.check(ItemStack.matches(wanted.copyWithCount(1), one), "the gem that was used up did not come back cut: " + one + " " + one.getComponentsPatch());
            r.check(ItemStack.matches(raw.copyWithCount(1), run(outcome(r, "cut_gem", "'spell':'~s1','from':'gem'"), used, new ItemStack(Items.PRISMARINE_SHARD))), "a refused cut took the raw gem");
        });
    }

    /** A cut learned stays learned, once. */
    private static void learnSpell(final Row r) {
        final StandIn s = r.player("learn");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            CantripItems.CASTER.update(p, c -> c.withKnown(Set.of(slice("s2"))));
            told(s);
            final Outcome o = outcome(r, "learn_spell", "'spell':'~s1'");
            o.apply(by(r, s).build(), Outputs.none());
            r.equal(Set.of(slice("s1"), slice("s2")), CantripItems.CASTER.get(p).known(), "the cuts they know");
            o.apply(by(r, s).build(), Outputs.none());
            r.equal(Set.of(slice("s1"), slice("s2")), CantripItems.CASTER.get(p).known(), "the cuts they know after learning it again");
            r.equal(List.of("cantrip.learned", "cantrip.learned.already"), told(s), "said of it");
            outcome(r, "learn_spell", "'spell':'~no_such'").apply(by(r, s).build(), Outputs.none());
            o.apply(RuleContext.of(r.level).build(), Outputs.none());
            r.equal(2, CantripItems.CASTER.get(p).known().size(), "how many they know in the end");
        });
    }

    /** What a condition says to a stack in the hand: "yes", or the key of its reason. */
    private static String asked(final Row r, final String settings, final RuleContext.Builder ctx, final ItemStack held) {
        final Verdict v = HeddleApi.rules(r.level.registryAccess()).condition(JsonParser.parseString("{" + settings.replace('\'', '"').replace("~", "cantrip_test:") + "}")).getOrThrow().test(ctx.item(held).build());
        return v.passed() ? "yes" : v.reason().orElseThrow().getContents() instanceof TranslatableContents t ? t.getKey() : "words of no key";
    }

    /** Asked before the work: a staff answers as the work itself would, and nothing is done to it. */
    private static void staffTakes(final Row r) {
        final StandIn s = r.player("takes");
        r.then(5, () -> {
            told(s);
            final String glyph = "'type':'cantrip:staff_takes','glyph':'~l1'";
            final ItemStack bare = staff(StaffData.BARE);
            final ItemStack carved = staff(data("s1+l1", "s2"));
            final ItemStack was = carved.copy();
            r.equal("yes", asked(r, glyph, by(r, s), carved), "a glyph for a staff with free faces");
            r.equal("cantrip.make.face_taken", asked(r, glyph + ",'face':1", by(r, s), carved), "a glyph for a face that has one");
            r.equal("yes", asked(r, glyph + ",'face':2", by(r, s), carved), "a glyph for a face that has none");
            r.equal("cantrip.make.faces_full", asked(r, glyph, by(r, s), staff(data("+l1", "+l2", "+l3", "+l4"))), "a fifth glyph");
            r.check(ItemStack.matches(was, carved), "a staff that was asked about was changed");
            r.equal("yes", asked(r, "'type':'cantrip:staff_takes','frame':'~f1'", by(r, s), bare), "a frame for a plain staff item");
            final ItemStack made = run(outcome(r, "make_staff", "'frame':'~f1'"), by(r, s), bare);
            r.equal("cantrip.make.made", asked(r, "'type':'cantrip:staff_takes','frame':'~f2'", by(r, s), made), "a frame for a staff that has one");
            final String enchantment = "'type':'cantrip:staff_takes','enchantment':'~n1'";
            r.equal("yes", asked(r, enchantment, by(r, s), made), "an enchantment for a staff with none");
            r.equal("cantrip.make.enchanted", asked(r, enchantment, by(r, s), run(outcome(r, "enchant_staff", "'enchantment':'~n1'"), by(r, s), made)), "an enchantment for a staff that has one");
            r.equal("cantrip.ask.no_staff", asked(r, glyph, by(r, s), new ItemStack(Items.STICK)), "a glyph for a stick");
            r.equal("cantrip.ask.no_staff", asked(r, glyph, by(r, s), ItemStack.EMPTY), "a glyph for an empty hand");
            r.equal("cantrip.ask.mistake", asked(r, "'type':'cantrip:staff_takes','glyph':'~no_such'", by(r, s), carved), "a glyph no file has");
            r.equal(List.of(), told(s), "said over the hotbar by asking alone");
        });
    }

    /** The acting player's own cuts, and nobody's where there is no player. */
    private static void knowsSpell(final Row r) {
        final StandIn s = r.player("knows");
        r.then(5, () -> {
            CantripItems.CASTER.update(s.player, c -> c.withKnown(Set.of(slice("s2"))));
            r.equal("yes", asked(r, "'type':'cantrip:knows_spell','spell':'~s2'", by(r, s), ItemStack.EMPTY), "a cut they know");
            r.equal("cantrip.ask.unknown_cut", asked(r, "'type':'cantrip:knows_spell','spell':'~s1'", by(r, s), ItemStack.EMPTY), "a cut they do not know");
            r.equal("cantrip.ask.unknown_cut", asked(r, "'type':'cantrip:knows_spell','spell':'~s2'", RuleContext.of(r.level), ItemStack.EMPTY), "a cut, with no player");
            r.equal("cantrip.ask.mistake", asked(r, "'type':'cantrip:knows_spell','spell':'~no_such'", by(r, s), ItemStack.EMPTY), "a spell no file has");
        });
    }
}
