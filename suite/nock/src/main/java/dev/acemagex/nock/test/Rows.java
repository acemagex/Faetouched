package dev.acemagex.nock.test;

import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.nock.command.Describe;
import dev.acemagex.nock.item.NockItems;
import dev.acemagex.nock.rules.Bow;
import dev.acemagex.nock.rules.Figures;
import dev.acemagex.nock.rules.Limbs;
import dev.acemagex.nock.rules.Pull;
import dev.acemagex.nock.rules.Shot;
import dev.acemagex.nock.rules.Stringing;
import dev.acemagex.nock.stick.NockBlocks;
import dev.acemagex.nock.stick.StickEntity;
import dev.acemagex.nock.stick.StickPicks;
import dev.acemagex.nock.stick.Word;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The server's own rows ({@code /nock test row <name>}, testing/world.json): what only a running world shows, played with
 * stand-in players. Under Heddle's test switch only.
 */
public final class Rows {

    private static final Figures F = Figures.PLACEHOLDER;
    private static final Map<String, Consumer<Scene>> ROWS = new LinkedHashMap<>();
    private static boolean listening;

    static {
        ROWS.put("lays", Rows::lays);
        ROWS.put("draws", Rows::draws);
        ROWS.put("creaks", Rows::creaks);
        ROWS.put("cracks", Rows::cracks);
        ROWS.put("scrapes", Rows::scrapes);
        ROWS.put("slips", Rows::slips);
        ROWS.put("walks-off", Rows::walksOff);
        ROWS.put("falls-silent", Rows::fallsSilent);
        ROWS.put("two-bowyers", Rows::twoBowyers);
        ROWS.put("broken", Rows::broken);
        ROWS.put("saved", Rows::saved);
        ROWS.put("shown", Rows::shown);
        ROWS.put("guarded", Rows::guarded);
        ROWS.put("far-hands", Rows::farHands);
        ROWS.put("held-key", Rows::heldKey);
        ROWS.put("sneaks", Rows::sneaks);
        ROWS.put("missed", Rows::missed);
        ROWS.put("tillers", Rows::tillers);
        ROWS.put("shoots", Rows::shoots);
        ROWS.put("strings", Rows::strings);
        ROWS.put("string-slips", Rows::stringSlips);
        ROWS.put("string-strains", Rows::stringStrains);
        ROWS.put("string-late", Rows::stringLate);
        ArrowRows.addTo(ROWS);
        StaveRows.addTo(ROWS);
        MakingRows.addTo(ROWS);
        ROWS.put("string-full", Rows::stringFull);
        StringRows.addTo(ROWS);
        ROWS.put("told-alone", Rows::toldAlone);
    }

    private Rows() {
    }

    public static Iterable<String> names() {
        return ROWS.keySet();
    }

    /** Runs a row by name; false when there is none. */
    public static boolean run(final ServerLevel level, final String name) {
        final Consumer<Scene> row = ROWS.get(name);
        if (row == null) return false;
        if (!listening) {
            listening = true;
            NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> Scene.tick(e.getServer().overworld()));
        }
        final Scene s = new Scene(level, name, Scene.slot(level, List.copyOf(ROWS.keySet()).indexOf(name)));
        s.guard(() -> {
            s.lay();
            // a tick for the stick's chunk to be there
            s.later(2, () -> row.accept(s));
        });
        return true;
    }

    /** Ticks from a slack string to this notch. */
    private static int to(final int notch) {
        return notch * F.drawTicks();
    }

    // ---- laying and lifting -------------------------------------------------------------------------------------------

    /** A bow is laid on by hand and lifted off again, with its name and all that was done to it, its string slack. */
    private static void lays(final Scene s) {
        final FakePlayer p = s.bowyer("nock-lays");
        final Bow worked = new Bow(new Limbs(List.of(1.0, 1.1, 1.2, 1.3, 1.0, 1.1, 1.2, 1.3)), 0, 7);
        final ItemStack carried = NockItems.roughBow(worked);
        carried.set(DataComponents.CUSTOM_NAME, Component.literal("Old Yew"));
        p.setItemInHand(InteractionHand.MAIN_HAND, carried);
        s.use(p, s.at.above());
        s.check(s.bow().equals(worked), "it lies there as it was: " + Describe.stick(s.stick()));
        s.check(p.getMainHandItem().isEmpty(), "it left the hand");
        s.press(p);
        s.later(to(1) + 5, () -> {
            s.letGo(p);
            s.check(s.bow().notch() == 1, "hooked in the first notch: " + Describe.stick(s.stick()));
            s.use(p, s.at);
            s.check(s.stick().bow().isPresent(), "a plain click lifts nothing");
            p.setShiftKeyDown(true);
            s.use(p, s.at);
            final ItemStack back = p.getMainHandItem();
            s.check(s.stick().held().isEmpty(), "the stick is empty");
            s.check(worked.equals(back.get(NockItems.BOW.get())), "it comes back slack and as it was: " + back.get(NockItems.BOW.get()));
            s.check(back.getHoverName().getString().equals("Old Yew"), "with its name: " + back.getHoverName().getString());
            // one that nobody looked at yet, as from a chest or a recipe
            s.later(10, () -> {
                p.setShiftKeyDown(false);
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(NockItems.ROUGH_BOW.get()));
                s.use(p, s.at);
                s.check(s.bow().strokes() == 0 && !s.bow().tillered(F), "a new bow gets its wood: " + Describe.stick(s.stick()));
                s.ok("");
            });
        });
    }

    // ---- drawing ------------------------------------------------------------------------------------------------------

    /** Held, the string goes down notch by notch; let go, it falls back to the last one, and nothing goes on. */
    private static void draws(final Scene s) {
        final FakePlayer p = s.bowyer("nock-draws");
        s.withEven();
        s.press(p);
        s.later(to(2) + F.drawTicks() / 2, () -> {
            final double draw = s.stick().pull().map(pull -> pull.draw(s.level.getGameTime(), F)).orElse(0.0);
            s.check(draw > F.at(2) + 0.05 && draw < F.at(3), "half-way to the third notch: " + Describe.stick(s.stick()));
            s.letGo(p);
            s.check(s.stick().pull().isEmpty() && s.bow().notch() == 2, "back in the second: " + Describe.stick(s.stick()));
            s.later(to(2), () -> {
                s.check(s.bow().notch() == 2 && !s.level.getBlockTicks().hasScheduledTick(s.at, NockBlocks.TILLERING_STICK.get()), "nothing goes on: " + Describe.stick(s.stick()));
                s.press(p);
                s.until(to(3) + 10, () -> s.stick().word().filter(w -> w == Word.FULL).isPresent(), "the word of a full draw", () -> {
                    s.letGo(p);
                    s.check(s.bow().notch() == F.notches(), "a full draw: " + Describe.stick(s.stick()));
                    s.ok("");
                });
            });
        });
    }

    /** The wood creaks in time to let go, and a bow let go then is whole. */
    private static void creaks(final Scene s) {
        final FakePlayer p = s.bowyer("nock-creaks");
        s.withStiff();
        s.press(p);
        final long cracks = s.stick().pull().orElseThrow().cracks(F);
        s.until(to(F.notches()), () -> s.stick().word().filter(w -> w == Word.CREAKS).isPresent(), "a creak", () -> {
            s.check(cracks - s.level.getGameTime() >= 20, "a second to let go, not " + (cracks - s.level.getGameTime()) + " ticks");
            s.later(18, () -> {
                s.letGo(p);
                s.later(40, () -> {
                    s.check(s.bow().notch() == 2, "whole, and in the notch before: " + Describe.stick(s.stick()));
                    s.ok("");
                });
            });
        });
    }

    /** Drawn on past the creak it breaks: sticks are left, once, and the stick is free. */
    private static void cracks(final Scene s) {
        final FakePlayer p = s.bowyer("nock-cracks");
        s.withStiff();
        s.press(p);
        final long cracks = s.stick().pull().orElseThrow().cracks(F);
        s.until(to(F.notches()), () -> s.stick().held().isEmpty(), "the crack", () -> {
            s.check(Math.abs(s.level.getGameTime() - cracks) <= 2, "when it was due: " + (s.level.getGameTime() - cracks) + " ticks off");
            s.letGo(p);
            s.later(5, () -> {
                s.check(s.dropped(Items.STICK) == 2 && s.dropped(NockItems.ROUGH_BOW.get()) == 0, "two sticks and no bow: " + s.dropped(Items.STICK) + ", " + s.dropped(NockItems.ROUGH_BOW.get()));
                s.check(s.stick().pull().isEmpty(), "nobody draws");
                s.withEven();
                s.ok("");
            });
        });
    }

    // ---- scraping -----------------------------------------------------------------------------------------------------

    /** A knife takes a shaving off the part it is laid on and no other, and wears; an empty hand takes none; there is an end to the wood. */
    private static void scrapes(final Scene s) {
        final FakePlayer p = s.bowyer("nock-scrapes");
        s.withStiff();
        final Bow before = s.bow();
        s.scrape(p, 2);
        final Bow after = s.bow();
        for (int part = 0; part < Limbs.PARTS; part++) {
            final double by = before.limbs().stiffness().get(part) - after.limbs().stiffness().get(part);
            s.check(Math.abs(by - (part == 2 ? F.scrape() : 0)) < 1e-9, "part " + part + " lost " + by);
        }
        s.check(after.strokes() == 1 && p.getMainHandItem().getDamageValue() == 1, "one stroke, one wear: " + after.strokes() + ", " + p.getMainHandItem().getDamageValue());
        s.scrape(p, 99);
        s.check(s.bow().equals(after), "no such part");
        for (int k = 0; k < 40; k++) s.scrape(p, 2);
        final Bow thin = s.bow();
        s.check(thin.limbs().stiffness().get(2) >= F.thinnest() && p.getMainHandItem().getDamageValue() == thin.strokes(), "a stroke that takes nothing wears nothing: " + Describe.stick(s.stick()) + ", wear " + p.getMainHandItem().getDamageValue());
        s.until(5, () -> s.stick().word().filter(w -> w == Word.THIN).isPresent(), "the word that no more comes off", () -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            s.scrape(p, 0);
            s.check(s.bow().equals(thin), "a bare hand takes nothing");
            s.until(5, () -> s.stick().word().filter(w -> w == Word.KNIFE).isPresent(), "the word that it takes a knife", () -> s.ok(""));
        });
    }

    /** Limbs scraped uneven at a full draw no longer bear it: the string slips back, and they are whole. */
    private static void slips(final Scene s) {
        final FakePlayer p = s.bowyer("nock-slips");
        s.withEven();
        s.press(p);
        s.later(to(F.notches()) + 5, () -> {
            s.letGo(p);
            s.check(s.bow().notch() == F.notches(), "a full draw: " + Describe.stick(s.stick()));
            for (int k = 0; k < 3; k++) s.scrape(p, 6);
            s.check(s.bow().notch() < F.notches() && s.bow().draw(F) <= s.bow().limbs().limit(F), "slipped back: " + Describe.stick(s.stick()));
            s.ok("");
        });
    }

    // ---- leaving and sharing -----------------------------------------------------------------------------------------

    /** Whoever walks off, or is gone, lets go of the string; the bow stays as it was worked. */
    private static void walksOff(final Scene s) {
        final FakePlayer p = s.bowyer("nock-walks");
        s.withEven();
        s.press(p);
        s.later(to(1) + 5, () -> {
            p.setPos(p.getX() + 30, p.getY(), p.getZ());
            s.later(2, () -> {
                s.check(s.stick().pull().isEmpty() && s.bow().notch() == 1, "it was let go: " + Describe.stick(s.stick()));
                s.ok("");
            });
        });
    }

    /** A hand nobody hears of any more lets go, before the wood could crack. */
    private static void fallsSilent(final Scene s) {
        final FakePlayer p = s.bowyer("nock-silent");
        s.withStiff();
        s.press(p);
        s.later(to(1) + 5, () -> {
            s.check(s.stick().pull().isPresent(), "held for a while, it is still drawn");
            s.goesSilent(p);
            s.later(15, () -> {
                s.check(s.stick().pull().isEmpty() && s.bow().notch() == 1, "it was let go: " + Describe.stick(s.stick()));
                s.ok("");
            });
        });
    }

    /** While one draws, nobody else draws, scrapes or lifts; afterwards anyone goes on where it was left. */
    private static void twoBowyers(final Scene s) {
        final FakePlayer a = s.bowyer("nock-first");
        final FakePlayer b = s.bowyer("nock-second");
        s.withStiff();
        s.scrape(a, 2);
        s.press(a);
        s.later(to(1) + 5, () -> {
            final Pull pull = s.stick().pull().orElseThrow();
            s.press(b);
            s.letGo(b);
            s.scrape(b, 2);
            b.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            b.setShiftKeyDown(true);
            s.use(b, s.at);
            s.check(s.stick().pull().filter(pull::equals).isPresent() && s.bow().strokes() == 1, "the first still draws: " + Describe.stick(s.stick()));
            s.letGo(a);
            b.setShiftKeyDown(false);
            b.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(NockItems.DRAWKNIFE.get()));
            s.scrape(b, 2);
            s.check(s.bow().strokes() == 2 && s.bow().notch() == 1, "the second goes on with it: " + Describe.stick(s.stick()));
            s.press(b);
            s.check(s.stick().pull().isPresent(), "and draws");
            s.ok("");
        });
    }

    /** Each reads only what answers their own hand: who draws, of the full draw, and who tries meanwhile, that somebody is at it. */
    private static void toldAlone(final Scene s) {
        final FakePlayer a = s.bowyer("nock-works");
        final FakePlayer b = s.bowyer("nock-watches");
        final List<Word> toA = s.told(a);
        final List<Word> toB = s.told(b);
        s.withEven();
        s.press(a);
        s.until(to(F.notches()) + 10, () -> !toA.isEmpty(), "a word to the one who draws", () -> {
            s.check(toA.equals(List.of(Word.FULL)) && toB.isEmpty(), "the full draw is told to the one who draws alone: " + toA + ", " + toB);
            s.scrape(b, 2);
            s.check(toA.equals(List.of(Word.FULL)) && toB.equals(List.of(Word.BUSY)), "and that it is taken, to the one who tried: " + toA + ", " + toB);
            s.letGo(a);
            s.ok("");
        });
    }

    /** Whatever takes either half away, the stick and the bow on it fall once. */
    private static void broken(final Scene s) {
        final FakePlayer p = s.bowyer("nock-broken");
        s.withEven();
        s.press(p);
        s.later(to(1) + 5, () -> {
            s.level.destroyBlock(s.at.above(), true);
            s.later(3, () -> {
                s.check(s.level.getBlockState(s.at).isAir() && s.level.getBlockState(s.at.above()).isAir(), "both halves are gone");
                s.check(s.dropped(NockItems.ROUGH_BOW.get()) == 1 && s.dropped(NockBlocks.TILLERING_STICK.asItem()) == 1,
                        "one bow and one stick: " + s.dropped(NockItems.ROUGH_BOW.get()) + ", " + s.dropped(NockBlocks.TILLERING_STICK.asItem()));
                s.lay();
                s.withEven();
                s.level.setBlock(s.at, Blocks.AIR.defaultBlockState(), 3);
                s.check(s.dropped(NockItems.ROUGH_BOW.get()) == 1, "the bow falls whoever takes the block: " + s.dropped(NockItems.ROUGH_BOW.get()));
                s.ok("");
            });
        });
    }

    // ---- keeping and showing ----------------------------------------------------------------------------------------

    /** Saved in the middle of a pull, the bow is there again, and nobody draws it. */
    private static void saved(final Scene s) {
        final FakePlayer p = s.bowyer("nock-saved");
        s.withStiff();
        s.scrape(p, 2);
        s.press(p);
        s.later(to(1) + 5, () -> {
            final CompoundTag tag = s.stick().saveWithFullMetadata(s.level.registryAccess());
            s.check(!tag.contains("pulled"), "since when it is drawn is not saved: " + tag);
            final BlockEntity again = BlockEntity.loadStatic(s.at, s.level.getBlockState(s.at), tag, s.level.registryAccess());
            s.check(again instanceof StickEntity stick && stick.pull().isEmpty() && stick.bow().filter(b -> b.equals(s.bow())).isPresent(), "read back: " + (again instanceof StickEntity stick ? stick.bow() + ", " + stick.pull() : again));
            tag.putLong("pulled", 0);
            tag.putLong("bent", 0);
            s.stick().loadWithComponents(tag, s.level.registryAccess());
            s.check(!s.stick().busy(), "a changed save leaves nobody's hand on the stick: " + Describe.stick(s.stick()));
            s.letGo(p);
            changedUnderAHand(s, p, tag);
        });
    }

    /** Another bow, put there by an operator while one is bent for its string, is not strung for it. */
    private static void changedUnderAHand(final Scene s, final FakePlayer p, final CompoundTag stiff) {
        s.withEven();
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(NockItems.BOWSTRING.get()));
        s.press(p);
        s.check(s.stick().stringing().isPresent(), "an even bow is bent for its string: " + Describe.stick(s.stick()));
        s.later(F.meetTicks(), () -> {
            s.stick().loadWithComponents(stiff, s.level.registryAccess());
            s.letGo(p);
            whole(s, p, "a stiff bow lies there now");
            s.ok("");
        });
    }

    /** A client is told of a pull and of its end, and of a stick that was emptied. */
    private static void shown(final Scene s) {
        final FakePlayer p = s.bowyer("nock-shown");
        s.withEven();
        s.check(!s.stick().getUpdateTag(s.level.registryAccess()).contains("pulled"), "nobody draws yet");
        s.press(p);
        s.check(s.stick().getUpdateTag(s.level.registryAccess()).getLong("pulled") == s.level.getGameTime(), "since when it is drawn");
        s.letGo(p);
        s.check(!s.stick().getUpdateTag(s.level.registryAccess()).contains("pulled"), "it was let go");
        s.stick().clear();
        s.check(!s.stick().getUpdateTag(s.level.registryAccess()).isEmpty(), "an empty tag is passed over by a client");
        s.ok("");
    }

    /** Who may not touch the place touches nothing: no laying, drawing, scraping or lifting. */
    private static void guarded(final Scene s) {
        final FakePlayer p = s.bowyer("nock-guarded");
        p.setGameMode(GameType.ADVENTURE);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(NockItems.ROUGH_BOW.get()));
        s.use(p, s.at);
        s.check(s.stick().held().isEmpty(), "laid nothing");
        s.withStiff();
        final Bow before = s.bow();
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(NockItems.DRAWKNIFE.get()));
        s.press(p);
        s.scrape(p, 2);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.setShiftKeyDown(true);
        s.press(p);
        s.use(p, s.at);
        s.check(s.stick().pull().isEmpty() && s.bow().equals(before) && p.getMainHandItem().isEmpty(), "touched nothing: " + Describe.stick(s.stick()));
        s.withEven();
        p.setShiftKeyDown(false);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(NockItems.BOWSTRING.get()));
        s.press(p);
        s.check(!s.stick().busy(), "nor strung one: " + Describe.stick(s.stick()));
        s.ok("");
    }

    /** A client that names a stick out of reach, or one in another dimension, gets nothing done. */
    private static void farHands(final Scene s) {
        final FakePlayer p = s.bowyer("nock-far");
        s.withStiff();
        final Bow before = s.bow();
        s.pick(p, Level.NETHER, StickPicks.STRING, PickButton.USE, PickPhase.PRESS);
        s.check(s.stick().pull().isEmpty(), "a stick in another dimension is not this one");
        p.setPos(p.getX() + 12, p.getY(), p.getZ());
        s.scrape(p, 2);
        s.press(p);
        s.check(s.stick().pull().isEmpty() && s.bow().equals(before), "worked from afar: " + Describe.stick(s.stick()));
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.setShiftKeyDown(true);
        s.press(p);
        s.check(s.stick().bow().isPresent() && p.getMainHandItem().isEmpty(), "taken from afar");
        s.ok("");
    }

    /** A key held down is one press: it lifts the bow and does not lay it back, or lays it and does not lift it. */
    private static void heldKey(final Scene s) {
        final FakePlayer p = s.bowyer("nock-key");
        s.withEven();
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.setShiftKeyDown(true);
        s.use(p, s.at);
        s.check(p.getMainHandItem().is(NockItems.ROUGH_BOW), "lifted");
        // sneaking on with a full hand, the game would pass the stick over by itself
        p.setShiftKeyDown(false);
        again(s, p, 5, () -> {
            s.check(s.stick().held().isEmpty(), "the key held on laid it back");
            s.later(8, () -> {
                s.use(p, s.at);
                s.check(s.stick().bow().isPresent(), "a new press lays it");
                again(s, p, 2, () -> {
                    p.setShiftKeyDown(true);
                    s.use(p, s.at);
                    s.check(s.stick().bow().isPresent(), "the key held on lifted it again");
                    s.ok("");
                });
            });
        });
    }

    /** The game presses again every 4 ticks while the key is down. */
    private static void again(final Scene s, final FakePlayer p, final int times, final Runnable then) {
        s.later(4, () -> {
            s.use(p, s.at);
            if (times > 1) again(s, p, times - 1, then);
            else then.run();
        });
    }

    /** Sneaking with an empty main hand lifts the bow though the off hand holds a torch. */
    private static void sneaks(final Scene s) {
        final FakePlayer p = s.bowyer("nock-sneaks");
        s.withEven();
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
        p.setShiftKeyDown(true);
        s.use(p, s.at.above());
        s.check(s.stick().held().isEmpty() && p.getMainHandItem().is(NockItems.ROUGH_BOW), "lifted: " + p.getMainHandItem());
        s.ok("");
    }

    /** A knife that misses the bow leaves the stick standing, in creative too; without a bow on it a stick breaks as any block. */
    private static void missed(final Scene s) {
        final FakePlayer p = s.bowyer("nock-missed");
        p.setGameMode(GameType.CREATIVE);
        s.withEven();
        s.attack(p, s.at);
        s.attack(p, s.at.above());
        s.check(s.level.getBlockState(s.at).is(NockBlocks.TILLERING_STICK) && s.stick().bow().isPresent(), "the stick stands");
        s.stick().clear();
        s.attack(p, s.at.above());
        s.check(s.level.getBlockState(s.at).isAir() && s.level.getBlockState(s.at.above()).isAir(), "an empty one breaks, both halves");
        s.later(3, () -> {
            s.check(s.dropped(NockBlocks.TILLERING_STICK.asItem()) == 0, "and drops nothing in creative");
            s.ok("");
        });
    }

    // ---- stringing ---------------------------------------------------------------------------------------------------

    private static FakePlayer stringer(final Scene s, final String name, final int strings) {
        final FakePlayer p = s.bowyer(name);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(NockItems.BOWSTRING.get(), strings));
        return p;
    }

    /** Bent until the tip meets the loop and let go then, a tillered bow is a longbow with all it was tillered to, and one string is used up. */
    private static void strings(final Scene s) {
        final FakePlayer p = stringer(s, "nock-strings", 2);
        s.withStiff();
        s.press(p);
        s.check(!s.stick().busy(), "one that bears no full draw takes no string: " + Describe.stick(s.stick()));
        final Bow bow = new Bow(new Limbs(List.of(1.0, 1.1, 1.0, 1.0, 1.05, 1.0, 1.0, 1.0)), 0, 9);
        final ItemStack named = NockItems.roughBow(bow);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Old Yew"));
        named.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Cut at the ford"))));
        s.until(5, () -> s.stick().word().filter(w -> w == Word.ROUGH).isPresent(), "the word that it must hold a full draw", () -> {
            s.stick().lay(named);
            s.press(p);
            s.check(s.stick().stringing().isPresent() && s.stick().pull().isEmpty(), "it is bent for its string, not drawn: " + Describe.stick(s.stick()));
            s.check(s.stick().getUpdateTag(s.level.registryAccess()).getLong("bent") == s.level.getGameTime(), "a client is told since when");
            s.later(F.meetTicks(), () -> {
                s.letGo(p);
                s.check(s.stick().held().isEmpty() && !s.stick().busy(), "the stick is free: " + Describe.stick(s.stick()));
                s.check(p.getMainHandItem().is(NockItems.BOWSTRING) && p.getMainHandItem().getCount() == 1, "one string is used up: " + p.getMainHandItem());
                final ItemStack made = made(p);
                s.check(Shot.of(bow, F).equals(made.get(NockItems.SHOT.get())), "it shoots as it was tillered: " + made.get(NockItems.SHOT.get()) + ", not " + Shot.of(bow, F));
                s.check(made.getHoverName().getString().equals("Old Yew"), "with its name: " + made.getHoverName().getString());
                s.check(made.has(DataComponents.LORE) && !made.has(NockItems.BOW.get()), "and all else that was put on it, but its limbs: " + made.getComponentsPatch());
                s.until(5, () -> s.stick().word().filter(w -> w.key().equals("nock.word.strung_nearly")).isPresent(), "the word that it is strung, and bends a little unevenly: " + Shot.of(bow, F), () -> s.ok(""));
            });
        });
    }

    /** The one longbow a player carries, or nothing. */
    private static ItemStack made(final FakePlayer p) {
        return p.getInventory().items.stream().filter(i -> i.is(NockItems.LONGBOW)).findFirst().orElse(ItemStack.EMPTY);
    }

    /** Let go too early, lost by the client, or swapped for another thing, the loop slips off and nothing is used up; nobody else has a hand on it meanwhile. */
    private static void stringSlips(final Scene s) {
        final FakePlayer p = stringer(s, "nock-string-slips", 1);
        s.withEven();
        s.press(p);
        s.later(F.meetTicks() - F.meetSpare() - 1, () -> {
            final FakePlayer other = s.bowyer("nock-string-other");
            s.scrape(other, 2);
            s.press(other);
            other.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            other.setShiftKeyDown(true);
            s.use(other, s.at);
            s.check(s.stick().stringing().isPresent() && s.stick().pull().isEmpty() && s.bow().strokes() == 0, "the first still bends it: " + Describe.stick(s.stick()));
            s.letGo(p);
            whole(s, p, "let go a tick too early");
            s.until(5, () -> s.stick().word().filter(w -> w == Word.LOOSE).isPresent(), "the word that it slipped off", () -> {
                s.press(p);
                s.later(F.meetTicks(), () -> {
                    s.loses(p);
                    whole(s, p, "the client lost the hand at the right moment");
                    s.press(p);
                    s.later(F.meetTicks(), () -> {
                        final ItemStack string = p.getMainHandItem();
                        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TORCH));
                        s.letGo(p);
                        p.setItemInHand(InteractionHand.MAIN_HAND, string);
                        whole(s, p, "the string left the hand");
                        s.ok("");
                    });
                });
            });
        });
    }

    private static void whole(final Scene s, final FakePlayer p, final String when) {
        s.check(!s.stick().busy() && s.stick().bow().isPresent() && made(p).isEmpty() && p.getMainHandItem().getCount() == 1, when + ": " + Describe.stick(s.stick()) + ", in hand " + p.getMainHandItem());
    }

    /** Bent far past the loop it is strung all the same, as heavy as it was and a little less true; a hand nobody hears of strings nothing. */
    private static void stringStrains(final Scene s) {
        final FakePlayer p = stringer(s, "nock-string-strains", 1);
        s.withEven();
        final Shot even = Shot.of(s.bow(), F);
        s.press(p);
        s.later(F.meetTicks(), () -> {
            s.goesSilent(p);
            s.later(15, () -> {
                whole(s, p, "a hand fell silent");
                s.press(p);
                s.later(F.meetTicks() * 3, () -> {
                    s.letGo(p);
                    final Shot shot = made(p).get(NockItems.SHOT.get());
                    s.check(shot != null && p.getMainHandItem().is(NockItems.LONGBOW), "it is strung, and in the hand the string left: " + p.getMainHandItem());
                    s.check(shot.weight() == even.weight() && Math.abs(even.trueness() - shot.trueness() - F.mostStrain()) < 1e-9 && Stringing.strain(F.meetTicks() * 3L, F) == F.mostStrain(), "less true and no lighter: " + shot + ", from " + even);
                    s.until(5, () -> s.stick().word().filter(w -> w == Word.STRAINED).isPresent(), "the word that it is strained", () -> s.ok(""));
                });
            });
        });
    }

    /** Whoever hears of the world late, and is heard late, lets go in time by what they see. */
    private static void stringLate(final Scene s) {
        final FakePlayer p = stringer(s, "nock-string-late", 1);
        s.late(p, 200);
        s.withEven();
        final Shot even = Shot.of(s.bow(), F);
        s.press(p);
        s.later(F.meetTicks() + F.meetSpare() + 4, () -> {
            s.letGo(p);
            s.check(even.equals(made(p).get(NockItems.SHOT.get())), "four ticks late by the server's clock, and in time by theirs: " + made(p).get(NockItems.SHOT.get()) + ", not " + even);
            s.ok("");
        });
    }

    /** With no room for it the finished bow lies at their feet, in creative mode too. */
    private static void stringFull(final Scene s) {
        final FakePlayer p = stringer(s, "nock-string-full", 2);
        for (int i = 0; i < p.getInventory().items.size(); i++) if (p.getInventory().items.get(i).isEmpty()) p.getInventory().items.set(i, new ItemStack(Items.TORCH, 64));
        s.withEven();
        s.press(p);
        s.later(F.meetTicks(), () -> {
            s.letGo(p);
            s.check(made(p).isEmpty() && s.dropped(NockItems.LONGBOW.get()) == 1, "it lies there: " + s.dropped(NockItems.LONGBOW.get()));
            p.setGameMode(GameType.CREATIVE);
            s.withEven();
            s.press(p);
            s.later(F.meetTicks(), () -> {
                s.letGo(p);
                s.check(s.stick().held().isEmpty() && s.dropped(NockItems.LONGBOW.get()) == 2, "and a creative player's: " + s.dropped(NockItems.LONGBOW.get()));
                s.ok("");
            });
        });
    }

    // ---- the finished bow --------------------------------------------------------------------------------------------

    /** Sixty arrows from each of four bows: how fast they leave, how far they stray, and when a draw is full. */
    private static void shoots(final Scene s) {
        final FakePlayer p = s.bowyer("nock-shoots");
        final ItemStack plain = new ItemStack(NockItems.LONGBOW.get());
        final Volley game = Volley.of(s, p, new ItemStack(Items.BOW), 20);
        final Volley unmarked = Volley.of(s, p, plain, 20);
        s.check(Math.abs(game.speed() - unmarked.speed()) < 0.05 && unmarked.crits() == game.crits() && Math.abs(unmarked.stray() / game.stray() - 1) < 0.4
                && Volley.of(s, p, plain, 19).crits() == 0, "without a shot of its own it shoots as the game's: " + unmarked + ", not " + game);
        final Shot heavy = new Shot(1.15, 0.9);
        final Shot light = new Shot(0.5, 0.4);
        final Volley fast = Volley.of(s, p, NockItems.longbow(heavy), heavy.drawTicks());
        final Volley slow = Volley.of(s, p, NockItems.longbow(light), light.drawTicks());
        s.check(Math.abs(fast.speed() - 3.3) < 0.05 && Math.abs(slow.speed() - 2.4) < 0.1, "a heavy bow shoots faster: " + fast + ", " + slow);
        s.check(fast.stray() * 2 < game.stray() && slow.stray() > game.stray() * 1.4, "a true bow strays less: " + fast + ", " + game + ", " + slow);
        s.check(fast.crits() == Volley.ARROWS && slow.crits() == Volley.ARROWS, "fully drawn when they say so: " + fast + ", " + slow);
        final Volley early = Volley.of(s, p, NockItems.longbow(heavy), heavy.drawTicks() - 1);
        s.check(early.crits() == 0 && early.speed() < fast.speed(), "and not a tick before: " + early);
        final ItemStack worn = p.getMainHandItem();
        s.check(worn.getDamageValue() == Volley.ARROWS, "each arrow wears it by one: " + worn.getDamageValue());
        s.check(s.level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(2, 1, List.of(worn.copy(), worn.copy())), s.level).isEmpty(), "two worn ones make no plain one");
        s.ok(fast + ", " + slow);
    }

    // ---- the whole of it ---------------------------------------------------------------------------------------------

    /** Draws until it creaks, lets go, scrapes the flattest part, and again, until the limbs bear a full draw. */
    private static void tillers(final Scene s) {
        final FakePlayer p = s.bowyer("nock-tillers");
        s.with(1.9, 1.05, 1.0, 1.6, 1.1, 1.0, 1.8, 1.05);
        round(s, p, 12);
    }

    private static void round(final Scene s, final FakePlayer p, final int left) {
        s.check(left > 0, "not done in twelve rounds: " + Describe.stick(s.stick()));
        s.press(p);
        s.until(to(F.notches()) + 10, () -> s.stick().word().filter(w -> w == Word.CREAKS || w == Word.FULL).isPresent(), "a creak or a full draw", () -> {
            s.letGo(p);
            if (s.bow().notch() == F.notches()) {
                s.check(s.bow().tillered(F) && s.bow().trueness(F) > 0.4 && s.bow().limbs().weight() > 0.85, "a good bow: " + Describe.stick(s.stick()));
                s.check(p.getMainHandItem().getDamageValue() == s.bow().strokes(), "each stroke wore the knife");
                s.ok(Describe.stick(s.stick()));
                return;
            }
            for (int k = 0; k < 60; k++) {
                int flat = 0;
                for (int part = 1; part < Limbs.PARTS; part++) if (s.bow().limbs().bend(part) < s.bow().limbs().bend(flat)) flat = part;
                if (k > 0 && s.bow().limbs().bend(flat) > 0.9) break;
                s.scrape(p, flat);
            }
            // the last word must be gone, or it would pass for the next
            s.later(Word.CREAKS.ticks + 1, () -> round(s, p, left - 1));
        });
    }
}
