package dev.acemagex.trellis.wiring;

import dev.acemagex.helve.api.Fan;
import dev.acemagex.helve.api.FanChoice;
import dev.acemagex.helve.api.FanHandle;
import dev.acemagex.helve.api.FanOwner;
import dev.acemagex.helve.api.Fans;
import dev.acemagex.helve.api.HelveApi;
import dev.acemagex.trellis.Trellis;
import dev.acemagex.trellis.core.rules.GardenAct;
import dev.acemagex.trellis.core.rules.GardenSession;
import dev.acemagex.trellis.core.rules.Kinds.Mode;
import dev.acemagex.trellis.core.rules.Kinds.Purchase;
import dev.acemagex.trellis.core.rules.Rings;
import dev.acemagex.trellis.core.rules.Rings.Offer;
import dev.acemagex.trellis.core.rules.Rings.SeedChoice;
import dev.acemagex.trellis.core.rules.Tile;
import dev.acemagex.trellis.core.rules.TileState;
import dev.acemagex.trellis.core.rules.TileState.Top;
import dev.acemagex.trellis.core.world.GardeningTool;
import dev.acemagex.trellis.core.world.LastPlanted;
import dev.acemagex.trellis.core.world.Names;
import dev.acemagex.trellis.core.world.SeedItem;
import dev.acemagex.trellis.core.world.TrellisRegistry;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The garden's two rings of choices, in Helve's fan: a seed for an empty tilled tile, and what mana buys. A choice sends the
 * garden's own act, and the garden decides again. Kept true to the garden while it is open, and closed when it no longer
 * fits: the garden over, its player no gardener of it any more, the tool put away, the tile taken. Server thread.
 */
final class GardenRings {

    static final ResourceLocation SEEDS = Trellis.id("seeds");
    static final ResourceLocation PURCHASES = Trellis.id("purchases");
    /** Ticks the button is down on what can't be taken back. */
    private static final int SURE = 10;
    private static final Map<UUID, Ring> OPEN = new HashMap<>();
    /** Helve's; a row puts its own here, since Helve opens nothing for a stand-in. */
    static Supplier<Fans> fans = HelveApi::fans;

    private GardenRings() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> {
            if (!OPEN.isEmpty()) List.copyOf(OPEN.values()).forEach(Ring::tick);
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> OPEN.clear());
    }

    /** One player's open ring. */
    private abstract static class Ring implements FanOwner {
        final ServerPlayer player;
        final StintBoard board;
        FanHandle fan;

        Ring(final ServerPlayer player, final StintBoard board) {
            this.player = player;
            this.board = board;
        }

        /** About the soil that was clicked: a second click there meets the middle. False for somebody Helve shows no ring to. Both rings stand in the world; {@code flattened()} here would lay one on the screen. */
        final boolean open(final ResourceLocation kind, final Tile about, final List<FanChoice> choices) {
            final Optional<FanHandle> made = fans.get().open(player, Fan.of(kind, Vec3.atBottomCenterOf(board.world().ground(about).above()), choices), this);
            if (made.isEmpty()) return false;
            fan = made.get();
            OPEN.put(player.getUUID(), this);
            return true;
        }

        @Override
        public final void picked(final ServerPlayer p, final String choice) {
            OPEN.remove(p.getUUID(), this);
            pick(choice);
        }

        /** Another ring may be this player's by now: only this one is forgotten. */
        @Override
        public final void closed(final ServerPlayer p) {
            OPEN.remove(p.getUUID(), this);
        }

        final void tick() {
            if (!fan.live()) {
                OPEN.remove(player.getUUID(), this);
                return;
            }
            final Optional<GardenSession> s = board.play();
            if (s.isEmpty() || !board.holds(player) || !GardeningTool.inHand(player)) fan.close();
            else news(s.get());
        }

        abstract void pick(String choice);

        abstract void news(GardenSession s);
    }

    // ---- seeds ------------------------------------------------------------------------------------------------------

    private static final class SeedRing extends Ring {
        final Tile tile;
        List<SeedChoice> shown;

        SeedRing(final ServerPlayer player, final StintBoard board, final Tile tile, final List<SeedChoice> shown) {
            super(player, board);
            this.tile = tile;
            this.shown = shown;
        }

        @Override
        void pick(final String choice) {
            shown.stream().filter(c -> c.key().equals(choice)).findFirst().ifPresent(this::plant);
        }

        void plant(final SeedChoice c) {
            board.act(player, new GardenAct.Plant(tile, c.species(), c.bred()));
            final boolean stands = board.play().map(s -> s.tile(tile).top() instanceof Top.Plant p && p.species().equals(c.species())).orElse(false);
            if (stands && !c.bred()) LastPlanted.set(player, c.species());
        }

        @Override
        void news(final GardenSession s) {
            if (!empty(s.tile(tile))) {
                fan.close();
                player.displayClientMessage(Component.translatable("trellis.refuse.plant.tile"), true);
                return;
            }
            final List<SeedChoice> now = Rings.again(shown, s.seeds());
            for (int i = 0; i < now.size(); i++) if (!now.get(i).equals(shown.get(i))) fan.draw(drawn(now.get(i)));
            shown = now;
        }

        static FanChoice drawn(final SeedChoice c) {
            final ItemStack icon = SeedItem.of(c.species(), 1);
            if (c.bred()) icon.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            final Component name = Names.species(c.species());
            FanChoice out = (c.bred() ? FanChoice.of(c.key(), icon, name, Component.translatable("trellis.ring.left", c.left()), Component.translatable("trellis.ring.bred")).held(SURE)
                    : FanChoice.of(c.key(), icon, name, Component.translatable("trellis.ring.left", c.left()))).tagged(count(c.left()));
            if (c.left() <= 0) out = out.greyed(name, Component.translatable("trellis.refuse.plant.seed"));
            return c.middle() ? out.inTheMiddle() : out;
        }
    }

    /** What stands under a seed: how many are left. */
    static Component count(final int left) {
        return Component.translatable("trellis.ring.tag.left", left);
    }

    /** What stands under a purchase. */
    static Component cost(final int mana) {
        return Component.translatable("trellis.ring.tag.price", mana);
    }

    static boolean empty(final TileState t) {
        return t.tilled() && t.top() instanceof Top.None;
    }

    /**
     * A click on an empty tilled tile. One that comes before the ring of an earlier click there was seen is its second click:
     * it plants what lies in the middle, or leaves the ring open. False when there is no seed to choose, or nobody to show them to.
     */
    static boolean seeds(final ServerPlayer player, final StintBoard board, final Tile tile) {
        if (OPEN.get(player.getUUID()) instanceof SeedRing r && r.fan.live() && r.tile.equals(tile) && r.board.identity().equals(board.identity())) {
            r.shown.stream().filter(c -> c.middle() && c.left() > 0).findFirst().ifPresent(c -> {
                r.fan.close();
                r.plant(c);
            });
            return true;
        }
        final Optional<GardenSession> s = board.play();
        if (s.isEmpty()) return false;
        final List<SeedChoice> choices = Rings.seeds(s.get().seeds(), LastPlanted.of(player));
        if (choices.isEmpty()) return false;
        return new SeedRing(player, board, tile, choices).open(SEEDS, tile, choices.stream().map(SeedRing::drawn).toList());
    }

    // ---- purchases --------------------------------------------------------------------------------------------------

    private static final class PurchaseRing extends Ring {
        List<Offer> shown;
        int mana;

        PurchaseRing(final ServerPlayer player, final StintBoard board, final GardenSession s) {
            super(player, board);
            this.shown = s.offers();
            this.mana = s.shownMana();
        }

        /** Nobody pays more than they were shown: another gardener may have raised the price in this very tick, before the ring heard of it. */
        @Override
        void pick(final String choice) {
            shown.stream().filter(o -> o.key().equals(choice)).findFirst().ifPresent(o -> {
                final int now = board.play().flatMap(s -> s.offers().stream().filter(n -> n.key().equals(choice)).findFirst()).map(Offer::price).orElse(o.price());
                if (now > o.price()) player.displayClientMessage(Component.translatable("trellis.refuse.price", now), true);
                else board.act(player, new GardenAct.Buy(o.what(), o.mode()));
            });
        }

        /** Dearer or cheaper it is another offer; what can be paid now, the same one. */
        @Override
        void news(final GardenSession s) {
            final List<Offer> now = s.offers();
            final int has = s.shownMana();
            for (int i = 0; i < now.size(); i++) {
                final Offer o = now.get(i);
                if (o.price() != shown.get(i).price()) fan.changed(drawn(o, has));
                else if (has != mana || !o.equals(shown.get(i))) fan.draw(drawn(o, has));
            }
            shown = now;
            mana = has;
        }

        static FanChoice drawn(final Offer o, final int has) {
            final Component name = o.mode() == null ? Component.translatable("trellis.ring." + o.key())
                    : Component.translatable("trellis.ring." + (o.what() == Purchase.RAISE ? "raise" : "spare"), Component.translatable("trellis.mode." + o.mode().key()));
            final Component price = Component.translatable("trellis.ring.price", o.price(), has);
            final FanChoice out = FanChoice.of(o.key(), new ItemStack(icon(o)), name, price).held(o.what() == Purchase.RAISE ? SURE : 0).tagged(cost(o.price()));
            return o.why() == null ? out : out.greyed(name, price, Component.translatable(o.why()));
        }

        private static Item icon(final Offer o) {
            if (o.what() == Purchase.SUMMON) return TrellisRegistry.SEED.get();
            if (o.what() == Purchase.TROWEL) return Items.IRON_SHOVEL;
            return o.mode() == Mode.MATTOCK ? Items.IRON_PICKAXE : o.mode() == Mode.SCYTHE ? Items.IRON_HOE : Items.WATER_BUCKET;
        }
    }

    /** The button held anywhere on the garden. Not over an open ring of seeds: that press began before its player saw it. */
    static void purchases(final ServerPlayer player, final StintBoard board, final Tile tile) {
        if (OPEN.get(player.getUUID()) instanceof SeedRing open && open.fan.live()) return;
        board.play().ifPresent(s -> {
            final PurchaseRing r = new PurchaseRing(player, board, s);
            r.open(PURCHASES, tile, r.shown.stream().map(o -> PurchaseRing.drawn(o, r.mana)).toList());
        });
    }
}
