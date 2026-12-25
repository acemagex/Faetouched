package dev.acemagex.anneal.test;

import com.mojang.datafixers.util.Either;
import dev.acemagex.anneal.command.Describe;
import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.data.ChargeFile;
import dev.acemagex.anneal.data.Definitions;
import dev.acemagex.anneal.data.FuelFile;
import dev.acemagex.anneal.data.WorkFile;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.piece.ChargeState;
import dev.acemagex.anneal.piece.PieceState;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.rules.Burn;
import dev.acemagex.anneal.rules.Charge;
import dev.acemagex.anneal.rules.Metal;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.anneal.rules.Quenched;
import dev.acemagex.anneal.station.AnnealBlocks;
import dev.acemagex.anneal.station.BloomeryBlock;
import dev.acemagex.anneal.station.BloomeryEntity;
import dev.acemagex.heddle.api.MadeEvent;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.items.IItemHandler;

/** The rows of the bloomery, beside {@link Rows}. The numbers they expect are those the shipped files give, not read from them. */
final class BloomRows {

    private static final ResourceLocation BOG = id("bog_iron");
    private static final ResourceLocation LUMP = id("raw_lump");
    /** The ticks one charcoal burns here. */
    private static final int CHARCOAL = 533;
    private static final long SEED = 7;
    /** The score of the last made notice of smelted ore, and how many there were. */
    private static OptionalDouble score = OptionalDouble.empty();
    private static int notices;

    private BloomRows() {
    }

    static void register(final Map<String, Consumer<Scene>> rows) {
        rows.put("bloom-figures", BloomRows::figures);
        rows.put("bloom-steadier", BloomRows::steadier);
        rows.put("bloom-lump", BloomRows::lump);
        rows.put("bloom-hands", BloomRows::hands);
        rows.put("bloom-files", BloomRows::files);
        rows.put("bloom-smelts", BloomRows::smelts);
        rows.put("bloom-loses", BloomRows::loses);
        rows.put("bloom-held-key", BloomRows::heldKey);
        rows.put("bloom-two-smiths", BloomRows::twoSmiths);
        rows.put("bloom-lifted", BloomRows::lifted);
        rows.put("bloom-broken", BloomRows::broken);
        rows.put("bloom-fed", BloomRows::fed);
        rows.put("bloom-machine", BloomRows::machine);
        rows.put("bloom-goes-out", BloomRows::goesOut);
        rows.put("bloom-unloads", BloomRows::unloads);
        rows.put("bloom-copied", BloomRows::copied);
        rows.put("bloom-purity", BloomRows::purity);
        rows.put("bloom-gone", BloomRows::gone);
        rows.put("bloom-guarded", BloomRows::guarded);
    }

    static void listen() {
        NeoForge.EVENT_BUS.addListener(MadeEvent.class, e -> {
            if (!e.process().equals(BOG)) return;
            score = e.context().score();
            notices++;
        });
    }

    private static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath("anneal", path);
    }

    // ---- the place ---------------------------------------------------------------------------------------------------

    /** An empty bloomery at a place. */
    private static BloomeryEntity bloomery(final Scene s, final BlockPos pos) {
        s.level.setBlock(pos, AnnealBlocks.BLOOMERY.get().defaultBlockState(), 3);
        return (BloomeryEntity) s.level.getBlockEntity(pos);
    }

    /** One with a lit charge in it, as if it had burnt this far. */
    private static BloomeryEntity lit(final Scene s, final BlockPos pos, final Burn burn) {
        final BloomeryEntity furnace = bloomery(s, pos);
        furnace.set(BOG, burn, s.level.getGameTime());
        return furnace;
    }

    private static Burn burn(final Charge charge, final double extra) {
        return burn(charge, extra, 0);
    }

    /** One that drifts, as on a fuel of this kind. */
    private static Burn burn(final Charge charge, final double extra, final double drift) {
        return new Burn(charge, extra, 0, 0, 0, Burn.UNTOLD, 100_000, drift);
    }

    private static Burn is(final Scene s, final BloomeryEntity furnace) {
        return furnace.burn().orElseGet(() -> {
            s.fail("it does not burn: " + Describe.bloomery(furnace));
            return null;
        });
    }

    /** What the fire alone comes to in the layer of a charge that is in the flame. */
    private static double alone(final Charge charge) {
        return 880 + 80 * charge.draught();
    }

    private static double flame(final BloomeryEntity furnace) {
        final BloomeryEntity.Rules rules = furnace.rules().orElseThrow();
        return furnace.burn().orElseThrow().flame(rules.furnace(), rules.smelt());
    }

    static void hold(final FakePlayer p, final ItemStack stack) {
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    static void press(final Scene s, final FakePlayer p, final BloomeryEntity furnace) {
        s.use(p, furnace.getBlockPos(), Direction.SOUTH);
    }

    /** Sneaks with an empty main hand, presses once and stands up again. */
    private static void sneak(final Scene s, final FakePlayer p, final BloomeryEntity furnace) {
        hold(p, ItemStack.EMPTY);
        p.setShiftKeyDown(true);
        press(s, p, furnace);
        p.setShiftKeyDown(false);
    }

    private static Definitions<Item> with(final Definitions<Item> d, final Map<ResourceLocation, Metal> metals, final Map<ResourceLocation, ChargeFile<Item>> charges) {
        return new Definitions<>(metals, d.works(), d.fires(), d.baths(), d.bloomeries(), charges, d.fuels());
    }

    /** The loaded definitions with the shipped charge as given. */
    private static UnaryOperator<Definitions<Item>> charge(final UnaryOperator<ChargeFile<Item>> as) {
        return d -> {
            final Map<ResourceLocation, ChargeFile<Item>> charges = new TreeMap<>(d.charges());
            charges.put(BOG, as.apply(charges.get(BOG)));
            return with(d, d.metals(), charges);
        };
    }

    // ---- the fire ----------------------------------------------------------------------------------------------------

    /** Each number of the furnace's file, seen in a fire of its own: they all burn at once. */
    private static void figures(final Scene s) {
        final FakePlayer p = s.smith("anneal_a");
        final Charge fresh = Charge.of(4, SEED);
        final BloomeryEntity pulled = lit(s, s.at, burn(fresh, 0));
        final BloomeryEntity most = lit(s, s.at.west(2), burn(fresh, 380));
        final BloomeryEntity sinks = lit(s, s.at.east(2), burn(new Charge(3, 1, 1, 395, 795, 0, 0, SEED), 1080 - alone(new Charge(3, 1, 1, 395, 795, 0, 0, SEED))));
        final BloomeryEntity rests = lit(s, s.at.north(2), burn(fresh, 0));
        s.near(alone(fresh), flame(pulled), 1e-6, "the fire alone");
        s.check(Math.abs(fresh.draught()) > 0.1, "a layer with this seed draws no different from the mean");
        press(s, p, pulled);
        s.near(100, is(s, pulled).extra(), 1e-6, "one pull");
        press(s, p, most);
        s.near(400, is(s, most).extra(), 1e-6, "the most that pulls add");
        s.later(8, () -> {
            press(s, p, pulled);
            s.near(100 * Math.exp(-8 / 300.0), is(s, pulled).extra(), 1e-6, "eight ticks after a pull, pressed again before the stroke was over");
            s.check(is(s, sinks).charge().made() == 2 && is(s, sinks).charge().gone() == 2, "a layer did not form in its 400 ticks: " + Describe.bloomery(sinks));
            s.near((1080 - alone(new Charge(3, 1, 1, 0, 0, 0, 0, SEED))) * Math.exp(-8 / 300.0) - 150 * Math.exp(-3 / 300.0), is(s, sinks).extra(), 1e-6, "after a layer sank");
            s.later(7, () -> {
                press(s, p, pulled);
                s.near(100 * Math.exp(-15 / 300.0) + 100, is(s, pulled).extra(), 1e-6, "a pull after the stroke was over");
                s.later(200, () -> {
                    s.check(is(s, rests).fuel() == 100_000 - 100, "at rest it used fuel for " + (100_000 - is(s, rests).fuel()) + " ticks, not 100");
                    s.check(is(s, rests).charge().equals(fresh), "a fire nobody touched did something to its charge: " + Describe.bloomery(rests));
                    s.ok("");
                });
            });
        });
    }

    /** How far the fuel has let the flame drift from what the fire of this charge comes to. */
    private static double drifted(final Scene s, final BloomeryEntity furnace) {
        return flame(furnace) - is(s, furnace).extra() - alone(is(s, furnace).charge());
    }

    /** The better the fuel the steadier the flame: on charcoal and coal it drifts as their files say, on any other fuel as the furnace's does; and it is the fuel in the fire that counts, not the one in the slot. */
    private static void steadier(final Scene s) {
        final Hearing p = s.ready(new Hearing(s.level, "anneal_hears"));
        final Charge half = new Charge(3, 1, 1, 80, 480, 0, 0, SEED); // its layer draws low, so the fire alone is far from the most it can come to
        final BloomeryEntity good = lit(s, s.at, burn(half, 250));
        final BloomeryEntity fair = lit(s, s.at.west(2), burn(half, 250));
        final BloomeryEntity wild = lit(s, s.at.east(2), burn(half, 250));
        final Map<BloomeryEntity, Item> fuels = Map.of(good, Items.CHARCOAL, fair, Items.COAL, wild, Items.COAL_BLOCK);
        // the last tick of a fuel that burns as steady as none does: what comes next is what the slot holds
        fuels.forEach((furnace, fuel) -> {
            furnace.set(BOG, new Burn(half, 250, 0, 0, 0, Burn.UNTOLD, 1, 0), s.level.getGameTime());
            furnace.setFuel(new ItemStack(fuel, 2));
        });
        s.later(5, () -> {
            for (int i = 0; i < 6; i++) {
                final int n = i;
                s.later(1 + 25 * i, () -> {
                    final double way = is(s, wild).charge().drift();
                    s.near(10 * way, drifted(s, good), 1e-6, "drifted on charcoal, look " + n);
                    s.near(35 * way, drifted(s, fair), 1e-6, "drifted on coal, look " + n);
                    s.near(60 * way, drifted(s, wild), 1e-6, "drifted on a fuel of no file, look " + n);
                    s.check(n != 3 || Math.abs(way) > 0.1, "with this seed the flame does not drift by now: " + way);
                });
            }
            s.later(140, () -> embers(s, p, good));
        });
    }

    /** The word at the hand, and what still glows after a fire burns on as the fuel it was. */
    private static void embers(final Scene s, final Hearing p, final BloomeryEntity furnace) {
        sneak(s, p, furnace);
        final ItemStack charge = p.getMainHandItem();
        s.check(charge.is(AnnealItems.HALF_SMELTED_CHARGE.get()), "the charge did not come out: " + charge);
        furnace.setFuel(ItemStack.EMPTY);
        clicks(s, 8, List.of(
                () -> { },
                () -> press(s, p, furnace),
                () -> {
                    furnace.setFuel(new ItemStack(Items.COAL_BLOCK));
                    furnace.light(SEED);
                    s.check(is(s, furnace).drift() == 10, "lit again on what was left of its charcoal it drifts by " + is(s, furnace).drift());
                    furnace.clearContent();
                    hold(p, new ItemStack(Items.CHARCOAL, 2));
                    press(s, p, furnace);
                    s.check(p.last.equals("anneal.bloomery.fuel.steady"), "good fuel laid in, the smith read " + p.last);
                    furnace.clearContent();
                },
                () -> {
                    hold(p, new ItemStack(Items.COAL_BLOCK, 2));
                    AnnealData.tried(d -> new Definitions<>(d.metals(), d.works(), d.fires(), d.baths(), d.bloomeries(), d.charges(),
                            Map.of(id("wild"), new FuelFile<>(new ChargeFile.Ore<>(Either.right(Items.COAL_BLOCK)), 90))), () -> press(s, p, furnace));
                    s.check(p.last.equals("anneal.bloomery.fuel.wild"), "bad fuel laid in, the smith read " + p.last);
                    s.ok("");
                }));
    }

    /**
     * What comes out of the furnace is hammered clean before it is a blade's blank. After its last blow it lies there as that blank, as hot as
     * it is, with its cracks, its burning, its Purity and its name, and takes the next blow as a blade; let go cold it is the blank. What can
     * take it there is said with the same blow, both the burning and the cracks.
     */
    private static void lump(final Scene s) {
        final Hearing p = s.ready(new Hearing(s.level, "anneal_hears"));
        final ItemStack last = AnnealItems.piece(new PieceState(LUMP, new Piece(1080, s.level.getGameTime(), 5, 1, false, 5, 1, Piece.UNTOLD, Quenched.NEVER)));
        last.set(AnnealItems.PURITY.get(), 80);
        last.set(DataComponents.CUSTOM_NAME, Component.literal("Nettle"));
        s.anvil().lay(last);
        s.attack(p, s.anvilPos());
        final ItemStack lies = s.anvil().held();
        final PieceState is = lies.get(AnnealItems.PIECE_STATE.get());
        s.check(is != null && is.work().equals(Rows.BLADE), "after its last blow it is no blade's blank: " + Scene.at(s.anvil()));
        s.check(is.piece().equals(new Piece(1060, s.level.getGameTime(), 5, 0, false, 0, 1, Piece.UNTOLD, Quenched.NEVER)), "it is not the same metal: " + is.piece());
        s.check(lies.getOrDefault(AnnealItems.PURITY.get(), -1) == 80, "its Purity is gone: " + lies);
        s.check(lies.getHoverName().getString().equals("Nettle"), "its name is gone: " + lies.getHoverName().getString());
        s.check(p.last.equals("anneal.strike.goes_on") && p.dangers.isEmpty(), "the smith read " + p.last);
        s.check(!s.visited(s.anvilPos()), "the visit of the lump outlived it");
        s.later(8, () -> {
            s.attack(p, s.anvilPos());
            s.check(Rows.stored(s.anvil()).blows() == 1 && Rows.stored(s.anvil()).heats() == 0, "it did not take the next blow: " + Scene.at(s.anvil()));
            // struck as orange fades, with no crack in it, and left to go cold
            s.anvil().lay(AnnealItems.piece(new PieceState(LUMP, new Piece(870, s.level.getGameTime(), 0, 1, false, 5, 0, Piece.UNTOLD, Quenched.NEVER))));
            s.later(8, () -> {
                s.attack(p, s.anvilPos());
                s.check(p.last.equals("anneal.strike.goes_on.cold"), "too cold to go on, the smith read " + p.last);
                final PieceState cold = new PieceState(Rows.BLADE, new Piece(300, s.level.getGameTime(), 0, 0, false, 0, 0, Piece.UNTOLD, Quenched.NEVER));
                s.check(Rows.stored(s.anvil()).untouched(), "what is left of the lump's work: " + Scene.at(s.anvil()));
                s.anvil().lay(AnnealItems.piece(cold));
                p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                s.later(8, () -> {
                    s.use(p, s.anvilPos(), Direction.UP);
                    s.check(p.getOffhandItem().is(AnnealItems.BLADE_BLANK.get()), "gone cold it is no blank: " + p.getOffhandItem());
                    // burnt to its limit and cracked nearly to its last
                    s.anvil().lay(AnnealItems.piece(new PieceState(LUMP, new Piece(1080, s.level.getGameTime(), 100, 1, false, 5, 3, Piece.UNTOLD, Quenched.NEVER))));
                    s.later(8, () -> {
                        s.attack(p, s.anvilPos());
                        s.check(p.last.equals("anneal.strike.goes_on.cut") && p.dangers.equals(List.of("anneal.danger.spent.short", "anneal.danger.cracking.short")),
                                "in danger twice over, the smith read " + p.last + " and " + p.dangers);
                        s.ok("");
                    });
                });
            });
        });
    }

    /** One layer from ore to a hot piece in the hand, by a smith who watches the flame: the piece, its heat, its Purity and the notice that it was made. */
    private static void smelts(final Scene s) {
        final FakePlayer p = s.smith("anneal_a");
        final BloomeryEntity furnace = bloomery(s, s.at);
        hold(p, new ItemStack(Items.CHARCOAL, 2));
        press(s, p, furnace);
        s.later(8, () -> {
            press(s, p, furnace);
            s.later(8, () -> {
                hold(p, new ItemStack(Items.RAW_IRON, 1));
                press(s, p, furnace);
                s.check(furnace.ore().size() == 1 && p.getMainHandItem().isEmpty(), "the ore did not go in: " + Describe.bloomery(furnace));
                s.later(8, () -> {
                    hold(p, new ItemStack(Items.FLINT_AND_STEEL));
                    press(s, p, furnace);
                    s.check(furnace.burn().isPresent() && s.level.getBlockState(s.at).getValue(BloomeryBlock.LIT) && p.getMainHandItem().getDamageValue() == 1, "it was not lit: " + Describe.bloomery(furnace));
                    s.check(furnace.fuel().getCount() == 1 && is(s, furnace).fuel() == CHARCOAL, "a charcoal does not burn for its " + CHARCOAL + " ticks: " + Describe.bloomery(furnace));
                    hold(p, new ItemStack(AnnealItems.SMITHS_HAMMER.get()));
                    notices = 0;
                    s.later(8, () -> watch(s, p, furnace, s.level.getGameTime(), 0, 0));
                });
            });
        });
    }

    private static void watch(final Scene s, final FakePlayer p, final BloomeryEntity furnace, final long from, final long last, final double seen) {
        final long now = s.level.getGameTime();
        if (furnace.pieces().isEmpty()) {
            s.check(now - from < 1200, "a minute gave no metal: " + Describe.bloomery(furnace));
            final boolean pulls = flame(furnace) < 1040 && now - last >= 12;
            if (pulls) press(s, p, furnace);
            final double flame = furnace.burn().isPresent() ? flame(furnace) : seen;
            s.later(1, () -> watch(s, p, furnace, from, pulls ? now : last, flame));
            return;
        }
        s.check(!s.level.getBlockState(s.at).getValue(BloomeryBlock.LIT) && furnace.burn().isEmpty(), "done, the fire did not go out: " + Describe.bloomery(furnace));
        s.check(notices == 0, "it was said to be made before it was lifted out");
        final double made = furnace.pieces().getFirst().get(AnnealItems.PIECE_STATE.get()).piece().degrees();
        s.check(seen > 1000 && Math.abs(made - seen) < 3, "the last flame stood at " + seen + ", and the piece came out at " + made);
        s.later(8, () -> {
            press(s, p, furnace);
            final ItemStack out = p.getOffhandItem();
            final Piece piece = Reading.inAir(AnnealData.server(), out, s.level.getGameTime()).orElseThrow(() -> new IllegalStateException("no piece came out: " + out)).now();
            s.check(out.get(AnnealItems.PIECE_STATE.get()).work().equals(LUMP), "what came out is no raw lump: " + out.get(AnnealItems.PIECE_STATE.get()));
            s.check(out.getCount() == 1 && furnace.pieces().isEmpty() && furnace.file().isEmpty(), "it was not lifted out whole: " + Describe.bloomery(furnace));
            s.check(piece.degrees() > 950 && piece.degrees() < 1150 && !piece.fresh() && piece.heats() == 0, "it did not come out hot, its heat not counted: " + piece);
            final int purity = out.getOrDefault(AnnealItems.PURITY.get(), -1);
            s.check(purity >= 90, "a smith who watched got a Purity of " + purity);
            s.check(notices == 1 && score.orElse(-1) == purity / 100.0, notices + " notices, the last with a score of " + score);
            s.check(p.getMainHandItem().is(AnnealItems.SMITHS_HAMMER.get()), "the hammer is gone from the hand");
            s.ok("Purity " + purity + " after " + (now - from) + " ticks");
        });
    }

    /** A smith who keeps the last line they were told, and what it added about the piece's danger. */
    private static final class Hearing extends FakePlayer {
        private String last = "";
        private List<String> dangers = List.of();

        Hearing(final ServerLevel level, final String name) {
            super(level, Scene.profile(name));
        }

        @Override
        public void displayClientMessage(final Component line, final boolean aboveTheHotbar) {
            if (!(line.getContents() instanceof TranslatableContents words)) return;
            last = words.getKey();
            dangers = line.getSiblings().stream().filter(c -> c.getContents() instanceof TranslatableContents).map(c -> ((TranslatableContents) c.getContents()).getKey()).toList();
        }
    }

    /** A bellows key held down for good: a layer burns away, but not before its smith was told in so many words and had two seconds after that; the layers that are metal stay. */
    private static void loses(final Scene s) {
        final Hearing p = s.ready(new Hearing(s.level, "anneal_hears"));
        final BloomeryEntity furnace = lit(s, s.at, burn(new Charge(2, 2, 2, 50, 850, 0, 0, SEED), 400));
        holds(s, p, furnace, -1, 0);
    }

    private static void holds(final Scene s, final Hearing p, final BloomeryEntity furnace, final long told, final int presses) {
        s.check(presses < 100, "a key held down burns nothing away: " + Describe.bloomery(furnace));
        press(s, p, furnace);
        final Burn burn = is(s, furnace);
        final long now = s.level.getGameTime();
        if (burn.charge().ore() == 2) {
            s.check(told >= 0 || burn.burnt() <= 60, "it burnt past its limit");
            s.check(burn.told() == Burn.UNTOLD || p.last.equals("anneal.bloomery.limit"), "the word that a layer can go never reached the smith; they read " + p.last);
            s.later(4, () -> holds(s, p, furnace, told < 0 && burn.told() != Burn.UNTOLD ? now : told, presses + 1));
            return;
        }
        s.check(told >= 0 && now - told >= 40, "a layer went " + (told < 0 ? "with no word" : now - told + " ticks after the word"));
        s.check(burn.charge().made() == 2 && burn.charge().ore() == 1, "it took more than the layer in the flame: " + Describe.bloomery(furnace));
        s.check(s.dropped(Items.IRON_NUGGET) == 3, s.dropped(Items.IRON_NUGGET) + " nuggets are left of it, not 3");
        s.ok((now - told) + " ticks after the word");
    }

    // ---- the hands ---------------------------------------------------------------------------------------------------

    /** What goes in and what does not, a click at a time: nothing refused leaves the hand. */
    private static void hands(final Scene s) {
        final FakePlayer p = s.smith("anneal_a");
        final BloomeryEntity furnace = bloomery(s, s.at);
        final ItemStack ore = new ItemStack(Items.RAW_IRON, 16);
        final ItemStack charcoal = new ItemStack(Items.CHARCOAL, 16);
        clicks(s, 8, List.of(
                () -> {
                    hold(p, ore);
                    press(s, p, furnace);
                    s.check(ore.getCount() == 16 && furnace.ore().isEmpty(), "ore went in with no fuel under it");
                    hold(p, new ItemStack(Items.BOW));
                },
                () -> {
                    press(s, p, furnace);
                    s.check(p.getMainHandItem().is(Items.BOW) && furnace.fuel().isEmpty(), "a bow went into the fire");
                    hold(p, charcoal);
                },
                () -> press(s, p, furnace),
                () -> {
                    hold(p, ore);
                    press(s, p, furnace);
                },
                () -> {
                    press(s, p, furnace);
                    s.check(ore.getCount() == 15 && furnace.ore().size() == 1, "a second layer went in on fuel for one: " + Describe.bloomery(furnace));
                    furnace.setFuel(new ItemStack(Items.CHARCOAL, 10));
                },
                () -> press(s, p, furnace),
                () -> press(s, p, furnace),
                () -> press(s, p, furnace),
                () -> {
                    press(s, p, furnace);
                    s.check(ore.getCount() == 12 && furnace.ore().size() == 4, "it does not hold four layers: " + Describe.bloomery(furnace));
                    hold(p, new ItemStack(Items.COAL));
                },
                () -> {
                    press(s, p, furnace);
                    s.check(furnace.fuel().is(Items.CHARCOAL) && p.getMainHandItem().is(Items.COAL), "coal went in on the charcoal");
                    hold(p, new ItemStack(Items.FIRE_CHARGE));
                },
                () -> {
                    press(s, p, furnace);
                    s.check(furnace.burn().isPresent() && furnace.fuel().getCount() == 9 && p.getMainHandItem().isEmpty(), "a fire charge did not light it, or was not used up: " + Describe.bloomery(furnace));
                    hold(p, ore);
                },
                () -> {
                    press(s, p, furnace);
                    s.check(ore.getCount() == 12 && is(s, furnace).charge().ore() == 4, "ore went into the lit furnace");
                    hold(p, charcoal);
                },
                () -> {
                    press(s, p, furnace);
                    s.check(furnace.fuel().getCount() == 10 && charcoal.getCount() == 14, "no fuel went into the lit furnace: " + Describe.bloomery(furnace));
                    furnace.clearContent();
                    furnace.setFuel(new ItemStack(Items.LAVA_BUCKET));
                    hold(p, new ItemStack(Items.RAW_IRON));
                },
                () -> {
                    press(s, p, furnace);
                    furnace.light(SEED);
                    s.check(furnace.burn().isPresent() && furnace.fuel().is(Items.BUCKET), "the bucket of the lava is gone: " + Describe.bloomery(furnace));
                    hold(p, charcoal);
                },
                () -> {
                    press(s, p, furnace);
                    s.check(furnace.fuel().is(Items.CHARCOAL) && p.getOffhandItem().is(Items.BUCKET), "the bucket did not come out for the next fuel: " + Describe.bloomery(furnace));
                    s.ok("");
                }));
    }

    /** One step after another, so many ticks apart. */
    private static void clicks(final Scene s, final int apart, final List<Runnable> steps) {
        steps.getFirst().run();
        if (steps.size() > 1) s.later(apart, () -> clicks(s, apart, steps.subList(1, steps.size())));
    }

    /** What the charge file says and the shipped one does not show: a layer of several items, a tag, results that are no blank, and a metal that this furnace cannot burn. */
    private static void files(final Scene s) {
        final FakePlayer p = s.smith("anneal_a");
        final BloomeryEntity furnace = bloomery(s, s.at);
        furnace.setFuel(new ItemStack(Items.CHARCOAL, 64));
        final ItemStack ore = new ItemStack(Items.RAW_IRON, 2);
        hold(p, ore);
        final UnaryOperator<Definitions<Item>> three = charge(c -> new ChargeFile<>(c.ore(), 3, c.metal(), c.forms(), c.burn(), c.leaves(), c.result()));
        AnnealData.tried(three, () -> press(s, p, furnace));
        s.check(ore.getCount() == 2 && furnace.ore().isEmpty(), "two of them made a layer of three");
        final UnaryOperator<Definitions<Item>> hard = d -> {
            final Map<ResourceLocation, Metal> metals = new TreeMap<>(d.metals());
            final Metal iron = metals.get(id("iron"));
            metals.put(id("hard"), new Metal(iron.air(), iron.slow(), iron.blend(),
                    iron.bands().stream().map(b -> b.burns() ? new Metal.Band(b.name(), 3000, b.colour(), b.glow(), b.works(), true, b.hardens()) : b).toList(), iron.temper(), iron.best()));
            final Map<ResourceLocation, ChargeFile<Item>> charges = new TreeMap<>(d.charges());
            charges.computeIfPresent(BOG, (k, c) -> new ChargeFile<>(c.ore(), c.count(), id("hard"), c.forms(), c.burn(), c.leaves(), c.result()));
            return with(d, metals, charges);
        };
        s.later(8, () -> {
            AnnealData.tried(hard, () -> press(s, p, furnace));
            s.check(ore.getCount() == 2 && furnace.ore().isEmpty(), "it took an ore whose metal it cannot burn");
            s.later(8, () -> {
                ore.setCount(5);
                AnnealData.tried(three, () -> press(s, p, furnace));
                s.check(ore.getCount() == 2 && furnace.ore().size() == 1 && furnace.ore().getFirst().getCount() == 3, "a layer did not take three: " + Describe.bloomery(furnace));
                furnace.clearContent();
                furnace.setFuel(new ItemStack(Items.CHARCOAL, 64));
                final ItemStack gold = new ItemStack(Items.RAW_GOLD, 1);
                hold(p, gold);
                s.later(8, () -> {
                    press(s, p, furnace);
                    s.check(gold.getCount() == 1, "it took an ore that no file names");
                    s.later(8, () -> {
                        final ResourceLocation tag = ResourceLocation.fromNamespaceAndPath("c", "raw_materials");
                        AnnealData.tried(charge(c -> new ChargeFile<>(new ChargeFile.Ore<>(Either.left(tag)), 1, c.metal(), c.forms(), c.burn(), c.leaves(), c.result())), () -> press(s, p, furnace));
                        s.check(gold.isEmpty() && furnace.ore().size() == 1, "it did not take an ore of the tag");
                        // a layer a tick from done, that gives two plain things
                        final BloomeryEntity plain = lit(s, s.at.east(2), burn(new Charge(1, 0, 0, 399, 399, 0, 0, SEED), 1080 - alone(Charge.of(1, SEED))));
                        s.level.setBlock(s.at.east(2), s.level.getBlockState(s.at.east(2)).setValue(BloomeryBlock.LIT, false), 3); // its ticker rests, so that the click finishes it
                        s.later(8, () -> {
                            hold(p, new ItemStack(AnnealItems.SMITHS_HAMMER.get()));
                            AnnealData.tried(charge(c -> new ChargeFile<>(c.ore(), 1, c.metal(), c.forms(), c.burn(), c.leaves(), new WorkFile.Portion<>(Items.IRON_INGOT, 2))), () -> press(s, p, plain));
                            final ItemStack out = p.getOffhandItem();
                            s.check(out.is(Items.IRON_INGOT) && out.getCount() == 2 && out.has(AnnealItems.PURITY.get()), "it did not give two plain ingots with their Purity: " + out + ", " + Describe.bloomery(plain));
                            unstacked(s);
                        });
                    });
                });
            });
        });
    }

    /** A result that does not stack comes out one by one, however many the file asks for. */
    private static void unstacked(final Scene s) {
        final FakePlayer p = s.smith("anneal_b");
        final BloomeryEntity furnace = lit(s, s.at.west(2), burn(new Charge(1, 0, 0, 399, 399, 0, 0, SEED), 1080 - alone(Charge.of(1, SEED))));
        s.level.setBlock(s.at.west(2), s.level.getBlockState(s.at.west(2)).setValue(BloomeryBlock.LIT, false), 3); // as above
        s.later(8, () -> {
            hold(p, new ItemStack(AnnealItems.SMITHS_HAMMER.get()));
            AnnealData.tried(charge(c -> new ChargeFile<>(c.ore(), 1, c.metal(), c.forms(), c.burn(), c.leaves(), new WorkFile.Portion<>(Items.IRON_SWORD, 2))), () -> press(s, p, furnace));
            final long swords = p.getInventory().items.stream().filter(i -> i.is(Items.IRON_SWORD) && i.getCount() == 1).count();
            s.check(swords == 1 && p.getOffhandItem().is(Items.IRON_SWORD) && p.getOffhandItem().getCount() == 1, "two swords did not come out one by one: " + p.getOffhandItem() + " and " + swords + " in the pack, " + Describe.bloomery(furnace));
            s.ok("");
        });
    }

    /** A use key held down goes on doing what its first press did, and nothing else: from the last fuel it does not go over to the bellows, nor from the bellows to the pieces. */
    private static void heldKey(final Scene s) {
        final FakePlayer p = s.smith("anneal_a");
        final FakePlayer other = s.smith("anneal_b");
        final BloomeryEntity furnace = lit(s, s.at, burn(Charge.of(1, SEED), 0));
        final BloomeryEntity done = lit(s, s.at.east(2), burn(new Charge(1, 0, 0, 396, 396, 0, 0, SEED), 1030 - alone(Charge.of(1, SEED))));
        hold(p, new ItemStack(Items.CHARCOAL));
        press(s, p, furnace);
        s.check(furnace.fuel().getCount() == 1 && p.getMainHandItem().isEmpty(), "the fuel did not go in");
        press(s, other, done);
        clicks(s, 4, List.of(() -> { }, () -> {
            press(s, p, furnace);
            s.check(is(s, furnace).extra() == 0, "the key that laid the fuel pulled the bellows too");
            press(s, other, done);
            s.check(done.pieces().size() == 1, "the key held on at the bellows lifted the piece, or it was not done: " + Describe.bloomery(done));
        }, () -> {
            press(s, p, furnace);
            press(s, other, done);
            s.check(is(s, furnace).extra() == 0 && done.pieces().size() == 1, "held on longer it did something else");
        }, () -> { }, () -> {
            press(s, p, furnace);
            s.check(is(s, furnace).extra() == 100, "let go and pressed again it did not pull");
            press(s, other, done);
            s.check(done.pieces().isEmpty() && other.getOffhandItem().is(AnnealItems.PIECE.get()), "let go and pressed again it did not lift the piece");
            s.ok("");
        }));
    }

    /** Two at one furnace in the same moment: one stroke of the bellows, and each piece to one of them. */
    private static void twoSmiths(final Scene s) {
        final FakePlayer a = s.smith("anneal_a");
        final FakePlayer b = s.smith("anneal_b");
        final BloomeryEntity furnace = lit(s, s.at, burn(Charge.of(1, SEED), 0));
        final BloomeryEntity done = lit(s, s.at.east(2), burn(new Charge(1, 0, 0, 399, 399, 0, 0, SEED), 1080 - alone(Charge.of(1, SEED))));
        press(s, a, furnace);
        press(s, b, furnace);
        s.check(is(s, furnace).extra() == 100, "two smiths at one bellows pulled twice: " + Describe.bloomery(furnace));
        // somebody was told long ago that a layer can go, but neither of these two
        final BloomeryEntity white = lit(s, s.at.west(2), new Burn(Charge.of(2, SEED), 400, 0, 0, 60, 500, 100_000, 0));
        press(s, a, white);
        s.check(is(s, white).charge().ore() == 2 && is(s, white).told() == 0, "a smith lost a layer to a word they never had: " + Describe.bloomery(white));
        s.later(8, () -> {
            press(s, a, done);
            press(s, b, done);
            s.check(a.getOffhandItem().is(AnnealItems.PIECE.get()) && b.getOffhandItem().isEmpty() && done.pieces().isEmpty(), "one piece came out for " + a.getOffhandItem() + " and " + b.getOffhandItem());
            s.later(8, () -> {
                press(s, b, white);
                s.check(is(s, white).charge().ore() == 2 && is(s, white).told() == 0, "the word to one smith counted for the other: " + Describe.bloomery(white));
                s.later(44, () -> {
                    press(s, a, white);
                    s.check(is(s, white).charge().ore() == 1, "both told, and two seconds on, nothing went: " + Describe.bloomery(white));
                    s.ok("");
                });
            });
        });
    }

    /** Lifted out half done, a charge goes on in another furnace from where it stood, once that is lit; what is lifted is lifted whole. */
    private static void lifted(final Scene s) {
        final FakePlayer p = s.smith("anneal_a");
        final Charge half = new Charge(2, 1, 2, 120, 520, 40, 11, SEED);
        final BloomeryEntity first = lit(s, s.at, new Burn(half, 30, 0, 100, 0, Burn.UNTOLD, 400, 35));
        final BloomeryEntity second = bloomery(s, s.at.east(2));
        sneak(s, p, first);
        final ItemStack item = p.getMainHandItem();
        s.check(item.is(AnnealItems.HALF_SMELTED_CHARGE.get()) && new ChargeState(BOG, half).equals(item.get(AnnealItems.CHARGE_STATE.get())), "what came out is not the charge as it stood: " + item + ", " + item.get(AnnealItems.CHARGE_STATE.get()));
        s.check(first.burn().isEmpty() && first.file().isEmpty() && !s.level.getBlockState(s.at).getValue(BloomeryBlock.LIT), "the first furnace still has it: " + Describe.bloomery(first));
        clicks(s, 8, List.of(() -> { }, () -> {
            press(s, p, second);
            s.check(p.getMainHandItem().isEmpty() && second.unformed() == 2 && second.burn().isEmpty(), "it did not go into the second: " + Describe.bloomery(second));
            second.light(99);
            s.check(second.burn().isEmpty() && second.unformed() == 2, "it was lit with no fuel");
            second.setFuel(new ItemStack(Items.CHARCOAL, 2));
            final ItemStack lasting = new ItemStack(Items.FLINT_AND_STEEL);
            lasting.set(DataComponents.UNBREAKABLE, new Unbreakable(true));
            hold(p, lasting);
        }, () -> {
            press(s, p, second);
            s.check(is(s, second).charge().equals(half), "lit again it is not the charge it was: " + Describe.bloomery(second));
            s.check(p.getMainHandItem().is(Items.FLINT_AND_STEEL), "a flint and steel that cannot wear was used up");
            notices = 0;
            // two pieces, and only the off hand is free
            second.set(BOG, burn(new Charge(1, 1, 1, 399, 799, 0, 0, SEED), 1080 - alone(new Charge(1, 1, 1, 399, 799, 0, 0, SEED))), s.level.getGameTime());
            for (int slot = 0; slot < p.getInventory().items.size(); slot++) p.getInventory().items.set(slot, new ItemStack(Items.DIRT, 64));
        }, () -> {
            press(s, p, second);
            s.check(p.getOffhandItem().is(AnnealItems.PIECE.get()) && second.pieces().size() == 1, "with room for one, one piece did not come out: " + Describe.bloomery(second));
        }, () -> {
            press(s, p, second);
            s.check(second.pieces().size() == 1 && s.dropped(AnnealItems.PIECE.get()) == 0, "with no room the piece did not stay: " + Describe.bloomery(second));
            p.getInventory().clearContent();
            hold(p, new ItemStack(AnnealItems.SMITHS_HAMMER.get()));
        }, () -> {
            press(s, p, second);
            s.check(second.pieces().isEmpty() && p.getOffhandItem().is(AnnealItems.PIECE.get()) && notices == 1, "lifted one by one, two pieces of a charge gave " + notices + " notices: " + Describe.bloomery(second));
            // the ore of an unlit furnace comes out together
            first.setFuel(new ItemStack(Items.CHARCOAL, 8));
            hold(p, new ItemStack(Items.RAW_IRON, 3));
        }, () -> press(s, p, first), () -> press(s, p, first), () -> press(s, p, first), () -> {
            s.check(first.ore().size() == 3, "three layers did not go in: " + Describe.bloomery(first));
            sneak(s, p, first);
            s.check(p.getMainHandItem().is(Items.RAW_IRON) && p.getMainHandItem().getCount() == 3 && first.fuel().getCount() == 8, "the ore did not come out together, before the fuel: " + p.getMainHandItem());
        }, () -> {
            sneak(s, p, first);
            s.check(p.getMainHandItem().is(Items.CHARCOAL) && p.getMainHandItem().getCount() == 8 && first.fuel().isEmpty(), "the fuel did not come out last: " + p.getMainHandItem());
            s.ok("");
        }));
    }

    /** Whatever takes the furnace away, what was in it falls once, as it was; also in the very moment the last layer is done. */
    private static void broken(final Scene s) {
        final Charge half = new Charge(3, 1, 1, 120, 520, 40, 0, SEED);
        final BloomeryEntity unlit = bloomery(s, s.at);
        final BloomeryEntity burning = lit(s, s.at.west(2), burn(half, 50));
        final BloomeryEntity ends = lit(s, s.at.east(2), burn(new Charge(1, 1, 1, 399, 799, 0, 0, SEED), 1080 - alone(new Charge(1, 1, 1, 399, 799, 0, 0, SEED))));
        final FakePlayer p = s.smith("anneal_a");
        unlit.setFuel(new ItemStack(Items.CHARCOAL, 5));
        burning.setFuel(new ItemStack(Items.COAL, 3));
        hold(p, new ItemStack(Items.RAW_IRON));
        press(s, p, unlit);
        // its own tick has come and gone, so one that is a tick behind is what a piston or a command meets
        ends.set(BOG, burn(new Charge(1, 1, 1, 399, 799, 0, 0, SEED), 1080 - alone(new Charge(1, 1, 1, 399, 799, 0, 0, SEED))), s.level.getGameTime() - 5);
        s.level.setBlock(s.at.east(2), Blocks.STONE.defaultBlockState(), 3);
        s.level.destroyBlock(s.at, false);
        s.withoutBlockDrops(() -> s.level.setBlock(s.at.west(2), Blocks.AIR.defaultBlockState(), 3));
        s.later(5, () -> {
            s.check(s.level.getBlockState(s.at.east(2)).is(Blocks.STONE), "the furnace stands there again: " + s.level.getBlockState(s.at.east(2)));
            s.check(s.dropped(Items.RAW_IRON) == 1 && s.dropped(Items.CHARCOAL) == 5, "of the unlit one fell " + s.dropped(Items.RAW_IRON) + " ore and " + s.dropped(Items.CHARCOAL) + " charcoal");
            s.check(s.dropped(AnnealItems.HALF_SMELTED_CHARGE.get()) == 1 && s.dropped(Items.COAL) == 3, "of the lit one fell " + s.dropped(AnnealItems.HALF_SMELTED_CHARGE.get()) + " charges and " + s.dropped(Items.COAL) + " coal");
            s.check(s.dropped(AnnealItems.PIECE.get()) == 2, "of the finished one fell " + s.dropped(AnnealItems.PIECE.get()) + " pieces, not 2");
            s.check(s.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(s.at).inflate(6)).stream().map(e -> e.getItem().get(AnnealItems.CHARGE_STATE.get()))
                    .filter(c -> c != null).allMatch(c -> c.charge().made() == 1 && c.charge().right() == 520 && c.charge().seed() == SEED), "the charge fell changed");
            s.ok("");
        });
    }

    /** A hopper above and one below: fuel goes in at any time, and out comes only what a fuel left behind. */
    private static void fed(final Scene s) {
        // out of fuel for ten seconds that nobody has reckoned yet, as in a chunk that comes back: what is fed now burns from now on
        final BlockPos far = s.at.east(2);
        final BloomeryEntity waited = bloomery(s, far);
        waited.set(BOG, new Burn(new Charge(1, 1, 1, 340, 740, 0, 0, SEED), 0, 0, 0, 0, Burn.UNTOLD, 0, 0), s.level.getGameTime() - 200);
        final IItemHandler slot = s.level.getCapability(Capabilities.ItemHandler.BLOCK, far, Direction.UP);
        s.check(slot != null && slot.insertItem(0, new ItemStack(Items.CHARCOAL), false).isEmpty(), "no machine reaches its fuel");
        s.until(40, () -> is(s, waited).fuel() > 0, "the fuel to catch", () -> s.check(is(s, waited).charge().dull() < 45, "the fuel burnt for the time before it came: " + Describe.bloomery(waited)));
        final BloomeryEntity furnace = bloomery(s, s.at);
        for (final BlockPos pos : new BlockPos[] {s.at.above(), s.at.below()}) s.level.setBlock(pos, Blocks.HOPPER.defaultBlockState(), 3);
        final Container above = (Container) s.level.getBlockEntity(s.at.above());
        final Container below = (Container) s.level.getBlockEntity(s.at.below());
        above.setItem(0, new ItemStack(Items.RAW_IRON, 4));
        above.setItem(1, new ItemStack(Items.CHARCOAL, 6));
        s.later(80, () -> {
            s.check(furnace.fuel().is(Items.CHARCOAL) && furnace.fuel().getCount() == 6, "the hopper did not fill it: " + Describe.bloomery(furnace));
            s.check(above.getItem(0).getCount() == 4 && furnace.ore().isEmpty(), "the hopper laid ore in");
            s.check(below.isEmpty(), "the hopper below took " + below.getItem(0));
            furnace.set(BOG, burn(new Charge(1, 1, 1, 340, 740, 0, 0, SEED), 1080 - alone(new Charge(1, 1, 1, 340, 740, 0, 0, SEED))), s.level.getGameTime());
            above.setItem(1, new ItemStack(Items.CHARCOAL, 2));
            s.later(40, () -> {
                s.check(furnace.burn().isPresent() && furnace.fuel().getCount() == 8, "nothing was fed while it burnt: " + Describe.bloomery(furnace));
                s.later(60, () -> {
                    s.check(furnace.pieces().size() == 2 && below.isEmpty(), "two pieces do not lie there, or the hopper below took one: " + Describe.bloomery(furnace) + ", " + below.getItem(0));
                    furnace.setFuel(new ItemStack(Items.BUCKET));
                    s.later(30, () -> {
                        s.check(below.getItem(0).is(Items.BUCKET) && furnace.fuel().isEmpty(), "the empty bucket did not come out: " + Describe.bloomery(furnace));
                        s.ok("");
                    });
                });
            });
        });
    }

    /** A machine that clicks as a player does feeds the fire, one fuel a click, and nothing else: it lays no ore, lights nothing, pulls no bellows and gets no piece. */
    private static void machine(final Scene s) {
        final FakePlayer m = s.smith("a_machine"); // no smith of the rows, by its name
        final FakePlayer p = s.smith("anneal_a");
        final BloomeryEntity furnace = lit(s, s.at, burn(Charge.of(2, SEED), 300));
        final BloomeryEntity cold = bloomery(s, s.at.west(2));
        final BloomeryEntity done = lit(s, s.at.east(2), burn(new Charge(1, 0, 0, 399, 399, 0, 0, SEED), 1080 - alone(Charge.of(1, SEED))));
        press(s, m, furnace);
        s.check(is(s, furnace).extra() == 300, "it pulled the bellows: " + Describe.bloomery(furnace));
        hold(m, new ItemStack(Items.CHARCOAL, 4));
        press(s, m, furnace);
        press(s, m, furnace);
        press(s, m, cold);
        s.check(furnace.fuel().getCount() == 2 && cold.fuel().getCount() == 1 && m.getMainHandItem().getCount() == 1, "three clicks did not lay in three fuels: " + m.getMainHandItem() + ", " + Describe.bloomery(furnace));
        hold(m, new ItemStack(Items.RAW_IRON, 2));
        press(s, m, cold);
        s.check(cold.ore().isEmpty() && m.getMainHandItem().getCount() == 2, "it laid in ore: " + Describe.bloomery(cold));
        hold(p, new ItemStack(Items.RAW_IRON));
        press(s, p, cold);
        s.check(!cold.ore().isEmpty(), "a smith could not lay in ore: " + Describe.bloomery(cold));
        hold(m, new ItemStack(Items.FLINT_AND_STEEL));
        press(s, m, cold);
        s.check(cold.burn().isEmpty(), "it lit the furnace: " + Describe.bloomery(cold));
        s.later(8, () -> {
            hold(m, ItemStack.EMPTY);
            press(s, m, done);
            s.check(done.pieces().size() == 1 && m.getMainHandItem().isEmpty() && m.getOffhandItem().isEmpty(), "it took a piece out: " + Describe.bloomery(done));
            s.ok("");
        });
    }

    /** Fuel that a click puts into the fire is kept, also when the click does nothing else; and a furnace that shows a fire it does not have goes out. */
    private static void goesOut(final Scene s) {
        final FakePlayer p = s.smith("anneal_a");
        final BloomeryEntity furnace = bloomery(s, s.at);
        // its last fuel burnt up in the middle of a stroke
        furnace.set(BOG, new Burn(Charge.of(1, SEED), 100, 5, 0, 0, Burn.UNTOLD, 0, 0), s.level.getGameTime());
        furnace.setFuel(new ItemStack(Items.CHARCOAL, 2));
        s.level.getChunkAt(s.at).setUnsaved(false);
        press(s, p, furnace);
        s.check(furnace.fuel().getCount() == 1 && is(s, furnace).fuel() == CHARCOAL && is(s, furnace).extra() == 100, "the click did not feed it, or pulled in the middle of a stroke: " + Describe.bloomery(furnace));
        s.check(s.level.getChunkAt(s.at).isUnsaved(), "the fuel is in the fire, and the chunk would not be saved for it");
        final BlockPos empty = s.at.east(2);
        s.level.setBlock(empty, AnnealBlocks.BLOOMERY.get().defaultBlockState().setValue(BloomeryBlock.LIT, true), 3);
        final BlockPos emptied = s.at.west(2);
        lit(s, emptied, burn(Charge.of(1, SEED), 0)).clearContent();
        s.later(5, () -> {
            s.check(!s.level.getBlockState(empty).getValue(BloomeryBlock.LIT), "placed lit with nothing in it, it burns on");
            s.check(!s.level.getBlockState(emptied).getValue(BloomeryBlock.LIT), "emptied by a command, it burns on");
            s.ok("");
        });
    }

    // ---- away and back -----------------------------------------------------------------------------------------------

    /** The chunk unloaded with the fire at a full blast: back again, the flame stands where the time has brought it, and the fuel it needed was taken from the slot. */
    private static void unloads(final Scene near) {
        final BlockPos spawn = near.level.getSharedSpawnPos();
        final ChunkPos c = new ChunkPos((spawn.getX() >> 4) + 44, (spawn.getZ() >> 4) + 44);
        final Scene s = new Scene(near.level, near.row, new BlockPos(c.getMinBlockX() + 7, 150, c.getMinBlockZ() + 7));
        s.level.setChunkForced(c.x, c.z, true);
        s.until(200, () -> s.level.isLoaded(s.at), "the far chunk", () -> {
            final Burn before = new Burn(new Charge(3, 1, 1, 10, 410, 20, 0, SEED), 390, 0, 0, 0, Burn.UNTOLD, 30, 60);
            final BloomeryEntity furnace = lit(s, s.at, before);
            furnace.setFuel(new ItemStack(Items.CHARCOAL, 5));
            final BloomeryEntity.Rules rules = furnace.rules().orElseThrow();
            final long since = s.level.getGameTime();
            s.level.setChunkForced(c.x, c.z, false);
            s.until(2400, () -> !s.level.isLoaded(s.at), "the far chunk to unload", () -> s.later(60, () -> {
                s.check(!s.level.isLoaded(s.at), "the furnace loaded its chunk again");
                s.level.setChunkForced(c.x, c.z, true);
                s.until(200, () -> s.level.isLoaded(s.at), "the far chunk again", () -> s.later(40, () -> {
                    final BloomeryEntity back = (BloomeryEntity) s.level.getBlockEntity(s.at);
                    s.check(back != furnace, "the furnace was never unloaded");
                    Burn wanted = before;
                    int fed = 0;
                    for (long t = since; t < s.level.getGameTime(); t++) {
                        if (wanted.starved()) {
                            wanted = wanted.fuelled(CHARCOAL, 10);
                            fed++;
                        }
                        wanted = wanted.step(rules.furnace(), rules.smelt());
                    }
                    s.check(is(s, back).equals(wanted), "after " + (s.level.getGameTime() - since) + " ticks it stands at " + is(s, back) + ", not " + wanted);
                    s.check(fed > 0 && back.fuel().getCount() == 5 - fed, "it took " + (5 - back.fuel().getCount()) + " charcoal, not " + fed);
                    s.level.setBlock(s.at, Blocks.AIR.defaultBlockState(), 3);
                    s.level.setChunkForced(c.x, c.z, false);
                    s.ok("away for " + (s.level.getGameTime() - since) + " ticks");
                }));
            }));
        });
    }

    /** Placed as a structure is, with what was saved in a world whose clock is far ahead: it burns from the moment it stands here, also where an earlier Anneal saved it, which knew no drift. */
    private static void copied(final Scene s) {
        final BloomeryEntity there = bloomery(s, s.at);
        there.set(BOG, burn(Charge.of(2, SEED), 390, 35), s.level.getGameTime() + 1_000_000);
        final CompoundTag saved = there.saveWithFullMetadata(s.level.registryAccess());
        s.check(saved.getCompound("burn").contains("drift"), "what it burns on is not saved: " + saved);
        saved.getCompound("burn").remove("drift");
        s.level.setBlock(s.at.east(2), s.level.getBlockState(s.at), 3);
        final BloomeryEntity here = (BloomeryEntity) s.level.getBlockEntity(s.at.east(2));
        here.loadWithComponents(saved, s.level.registryAccess());
        s.later(20, () -> {
            final int used = 100_000 - is(s, here).fuel();
            s.check(used >= 18 && used <= 20 && is(s, here).extra() < 390, "20 ticks after it was placed it had burnt for " + used + ": " + Describe.bloomery(here));
            s.ok("");
        });
    }

    private static final Charge KEPT = new Charge(3, 1, 1, 77, 477, 21, 3, SEED);

    private static BlockPos kept(final Scene s) {
        return s.at.west(3);
    }

    /** The first half of a restart: a lit furnace beside the other stations. */
    static void leavesLit(final Scene s) {
        lit(s, kept(s), burn(KEPT, 390)).setFuel(new ItemStack(Items.CHARCOAL, 5));
    }

    /** The second: the charge is there, the flame has sunk by the clock, and a pull works. */
    static void findsLit(final Scene s, final long since) {
        s.check(s.level.getBlockEntity(kept(s)) instanceof BloomeryEntity, "the furnace is gone");
        final BloomeryEntity furnace = (BloomeryEntity) s.level.getBlockEntity(kept(s));
        final Burn burn = is(s, furnace);
        s.check(burn.charge().layers() == 4 && burn.charge().right() >= KEPT.right() && furnace.fuel().getCount() == 5 && s.level.getBlockState(kept(s)).getValue(BloomeryBlock.LIT), "the furnace changed: " + Describe.bloomery(furnace));
        if (burn.charge().gone() == KEPT.gone()) s.near(since > 1900 ? 0 : 390 * Math.exp(-since / 300.0), burn.extra(), 0.6, "the flame");
        final double was = burn.extra();
        press(s, s.smith("anneal_d"), furnace);
        s.check(is(s, furnace).extra() > was, "the bellows do not blow after a restart: " + Describe.bloomery(furnace));
    }

    // ---- the piece ---------------------------------------------------------------------------------------------------

    /** The Purity of the furnace goes with the piece: through the anvil, cold in the pack as a blank, and onto the finished blade. */
    private static void purity(final Scene s) {
        final FakePlayer p = s.smith("anneal_a");
        final BloomeryEntity furnace = lit(s, s.at, burn(new Charge(1, 0, 0, 398, 398, 60, 40, SEED), 1080 - alone(Charge.of(1, SEED))));
        s.later(8, () -> {
            press(s, p, furnace);
            final ItemStack piece = p.getOffhandItem();
            s.check(piece.getOrDefault(AnnealItems.PURITY.get(), -1) == 80, "400 ticks of 500 right are not a Purity of 80: " + piece.get(AnnealItems.PURITY.get()));
            s.later(8, () -> {
                s.anvil();
                s.use(p, s.anvilPos(), Direction.UP);
                s.check(!s.anvil().held().isEmpty(), "it does not lie on the anvil");
                s.later(8, () -> {
                    s.use(p, s.anvilPos(), Direction.UP);
                    s.check(p.getOffhandItem().getOrDefault(AnnealItems.PURITY.get(), -1) == 80, "the anvil took its Purity: " + p.getOffhandItem());
                    final ItemStack cold = AnnealItems.piece(new PieceState(Rows.BLADE, Piece.smelted(300, s.level.getGameTime())));
                    cold.set(AnnealItems.PURITY.get(), 80);
                    s.anvil().lay(cold);
                    p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                    s.later(8, () -> {
                        s.use(p, s.anvilPos(), Direction.UP);
                        s.check(p.getOffhandItem().is(AnnealItems.BLADE_BLANK.get()) && p.getOffhandItem().getOrDefault(AnnealItems.PURITY.get(), -1) == 80, "gone cold it is no blank with its Purity: " + p.getOffhandItem());
                        final ItemStack hard = AnnealItems.piece(new PieceState(Rows.BLADE, new Piece(240, s.level.getGameTime(), 0, 1, false, Rows.shaping().blows(), 0, Piece.UNTOLD, new Quenched(0, 1, 240))));
                        hard.set(AnnealItems.PURITY.get(), 80);
                        s.anvil().lay(hard);
                        p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                        s.later(8, () -> {
                            s.use(p, s.anvilPos(), Direction.UP);
                            final ItemStack blade = p.getOffhandItem();
                            s.check(blade.is(AnnealItems.PLAIN_BLADE.get()), "it was not finished: " + blade);
                            final boolean qualia = ModList.get().isLoaded("qualia");
                            final String saved = blade.save(s.level.registryAccess()).toString();
                            s.check(!qualia || saved.contains("\"anneal:purity\":80"), "the blade does not carry its Purity: " + saved);
                            s.ok(qualia ? "" : "Qualia is not here, so the blade's Purity was not looked for");
                        });
                    });
                });
            });
        });
    }

    /** A charge whose file is gone from the data stays, burns no further, loses nothing to a pull, and comes out as it was. */
    private static void gone(final Scene s) {
        final FakePlayer p = s.smith("anneal_a");
        final Charge half = new Charge(2, 1, 2, 120, 520, 40, 11, SEED);
        final BloomeryEntity furnace = bloomery(s, s.at);
        furnace.setFuel(new ItemStack(Items.CHARCOAL, 3));
        furnace.set(id("nowhere"), new Burn(half, 400, 0, 0, 60, 500, 40, 10), s.level.getGameTime());
        s.later(20, () -> {
            press(s, p, furnace);
            s.check(is(s, furnace).equals(new Burn(half, 400, 0, 0, 60, 500, 40, 10)) && s.dropped(Items.IRON_NUGGET) == 0, "it went on, or the pull did something: " + Describe.bloomery(furnace));
            s.later(8, () -> {
                sneak(s, p, furnace);
                final ItemStack item = p.getMainHandItem();
                s.check(new ChargeState(id("nowhere"), half).equals(item.get(AnnealItems.CHARGE_STATE.get())) && furnace.fuel().getCount() == 3, "it did not come out as it was: " + item);
                s.later(8, () -> {
                    press(s, p, furnace);
                    s.check(!p.getMainHandItem().isEmpty() && furnace.file().isEmpty(), "a furnace took a charge that nobody can read: " + Describe.bloomery(furnace));
                    oreOfNoFile(s, p, bloomery(s, s.at.east(2)));
                });
            });
        });
    }

    /** Ore laid in, and then its file goes: nobody can light it. The ore itself goes with its mod: the furnace has its fuel in it, once. */
    private static void oreOfNoFile(final Scene s, final FakePlayer p, final BloomeryEntity furnace) {
        furnace.setFuel(new ItemStack(Items.CHARCOAL, 3));
        hold(p, new ItemStack(Items.RAW_IRON));
        press(s, p, furnace);
        clicks(s, 8, List.of(() -> hold(p, new ItemStack(Items.FLINT_AND_STEEL)), () -> {
            AnnealData.tried(d -> with(d, d.metals(), Map.of()), () -> press(s, p, furnace));
            s.check(furnace.ore().size() == 1 && furnace.burn().isEmpty() && p.getMainHandItem().getDamageValue() == 0, "ore of no file was lit: " + Describe.bloomery(furnace));
            final CompoundTag saved = furnace.saveWithFullMetadata(s.level.registryAccess());
            saved.put("ore", new ListTag());
            furnace.loadWithComponents(saved, s.level.registryAccess());
        }, () -> {
            sneak(s, p, furnace);
            s.check(p.getMainHandItem().is(Items.CHARCOAL) && p.getMainHandItem().getCount() == 3 && furnace.fuel().isEmpty() && !furnace.liftable(), "the fuel came out as " + p.getMainHandItem() + ", and there is still " + Describe.bloomery(furnace));
            s.ok("");
        }));
    }

    /** Whom a guard keeps out neither feeds, charges, lights, pulls nor lifts. */
    private static void guarded(final Scene s) {
        final FakePlayer p = s.smith("anneal_a");
        final BloomeryEntity unlit = bloomery(s, s.at);
        final BloomeryEntity burning = lit(s, s.at.east(2), burn(Charge.of(1, SEED), 0));
        final BloomeryEntity done = lit(s, s.at.west(2), burn(new Charge(1, 0, 0, 399, 399, 0, 0, SEED), 1080 - alone(Charge.of(1, SEED))));
        Rows.bar(p);
        clicks(s, 8, List.of(() -> { }, () -> {
            hold(p, new ItemStack(Items.CHARCOAL));
            press(s, p, unlit);
            s.check(unlit.fuel().isEmpty(), "they laid fuel in");
            hold(p, new ItemStack(AnnealItems.SMITHS_HAMMER.get()));
            press(s, p, burning);
            s.check(is(s, burning).extra() == 0, "they pulled the bellows");
            press(s, p, done);
            s.check(done.pieces().size() == 1, "they lifted the piece: " + Describe.bloomery(done));
            unlit.setFuel(new ItemStack(Items.CHARCOAL, 4));
        }, () -> {
            hold(p, new ItemStack(Items.RAW_IRON));
            press(s, p, unlit);
            s.check(unlit.ore().isEmpty(), "they laid ore in");
            sneak(s, p, burning);
            s.check(burning.burn().isPresent() && p.getMainHandItem().isEmpty(), "they lifted the charge out");
        }, () -> {
            final FakePlayer other = s.smith("anneal_b");
            hold(other, new ItemStack(Items.RAW_IRON));
            press(s, other, unlit);
            s.check(unlit.ore().size() == 1, "another smith could not lay ore in");
            hold(p, new ItemStack(Items.FLINT_AND_STEEL));
            press(s, p, unlit);
            s.check(unlit.burn().isEmpty(), "they lit it");
            s.ok("");
        }));
    }
}
