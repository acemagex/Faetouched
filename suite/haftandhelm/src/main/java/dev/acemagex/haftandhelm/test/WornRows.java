package dev.acemagex.haftandhelm.test;

import static dev.acemagex.haftandhelm.test.MendRows.joined;

import com.google.common.collect.Iterables;
import dev.acemagex.haftandhelm.HaftAndHelm;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;

/**
 * The rows about garments: what a blow does to them and they to it, on a pillager (24 health, no armour of its own), and how a
 * player wears and mends one. The coat and the cap protect as the game's iron does, by 6 and by 2. The pieces of a coat put
 * together are the game's own items: leather is the coat, rabbit hide or white wool its lining.
 */
final class WornRows {

    private static final EquipmentSlot CHEST = EquipmentSlot.CHEST;
    private static final EquipmentSlot HEAD = EquipmentSlot.HEAD;

    private final List<String> sounds;

    /** @param sounds what was heard near the rows */
    WornRows(final List<String> sounds) {
        this.sounds = sounds;
    }

    Map<String, Consumer<Rows.Row>> rows() {
        return Map.ofEntries(
                Map.entry("struck-once", joined(WornRows::struckOnce)),
                Map.entry("garment-spared", joined(WornRows::spared)),
                Map.entry("struck-stopped", on(WornRows::struckStopped)),
                Map.entry("struck-rattles", on(this::struckRattles)),
                Map.entry("struck", on(WornRows::struck)),
                Map.entry("struck-by", on(WornRows::struckBy)),
                Map.entry("struck-through", on(WornRows::struckThrough)),
                Map.entry("guards", on(WornRows::guards)),
                Map.entry("guards-own", on(WornRows::guardsOwn)),
                Map.entry("guards-not", on(WornRows::guardsNot)),
                Map.entry("gap", on(this::gap)),
                Map.entry("piece-guards", on(WornRows::pieceGuards)),
                Map.entry("weighs", on(WornRows::weighs)),
                Map.entry("weighs-both", on(WornRows::weighsBoth)),
                Map.entry("garment-kept", on(WornRows::kept)),
                Map.entry("against", joined(WornRows::against)),
                Map.entry("against-worn", joined(WornRows::againstWorn)),
                Map.entry("against-both", on(WornRows::againstBoth)),
                Map.entry("against-void", on(WornRows::againstVoid)),
                Map.entry("asks-of-a-piece", joined(WornRows::asksOfAPiece)),
                Map.entry("pricks", on(WornRows::pricks)),
                Map.entry("pricks-near", on(WornRows::pricksNear)),
                Map.entry("pricks-landed", on(WornRows::pricksLanded)),
                Map.entry("pricks-once", on(WornRows::pricksOnce)),
                Map.entry("trait", on(WornRows::trait)),
                Map.entry("trait-places", on(WornRows::traitPlaces)),
                Map.entry("trait-asked", on(WornRows::traitAsked)),
                Map.entry("trait-no-piece", on(WornRows::traitNoPiece)),
                Map.entry("trait-against", on(WornRows::traitAgainst)),
                Map.entry("trait-pricks", on(WornRows::traitPricks)),
                Map.entry("trait-told", WornRows::traitTold),
                Map.entry("worn", joined(WornRows::worn)),
                Map.entry("worn-dries", joined(WornRows::wornDries)),
                Map.entry("wet", joined(WornRows::wet)),
                Map.entry("reload-attributes", WornRows::reloadAttributes),
                Map.entry("told-whose", joined(WornRows::toldWhose)),
                Map.entry("told-at-once", WornRows::toldAtOnce),
                Map.entry("puts-on", joined(WornRows::putsOn)),
                Map.entry("mends-first", joined(WornRows::mendsFirst)),
                Map.entry("puts-on-few", joined(WornRows::putsOnFew)),
                Map.entry("puts-on-machine", joined(WornRows::putsOnMachine)));
    }

    // ---- who is struck ----

    /** Someone to be struck, and a pig to strike them. */
    private record Body(Rows.Row r, Pillager who, Pig other) {

        static Body of(final Rows.Row r) {
            final Pillager who = EntityType.PILLAGER.create(r.level);
            who.moveTo(Rows.SPOT.getX() + 0.5, Rows.SPOT.getY(), Rows.SPOT.getZ() + 0.5);
            who.setNoAi(true);
            who.setNoGravity(true);
            r.level.addFreshEntity(who);
            return new Body(r, who, r.pig(Rows.SPOT.east(3)));
        }

        /** Has it on, and a tick has passed, in which the game counts what it adds. */
        Body wears(final EquipmentSlot slot, final ItemStack stack) {
            who.setItemSlot(slot, stack);
            who.tick();
            return this;
        }

        /** Holds a shield up towards the other one, for as long as it takes to stop a blow. */
        void shields() {
            who.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
            who.startUsingItem(InteractionHand.OFF_HAND);
            for (int i = 0; i < 6; i++) who.tick();
            who.setYHeadRot(-90);
        }

        long costs(final DamageSource source, final float blow) {
            return WornRows.costs(who, source, blow);
        }

        long costs(final float blow) {
            return costs(r.level.damageSources().mobAttack(other), blow);
        }

        /** The health such a blow of 4 costs the one who struck, in thousandths. */
        long pricked(final DamageSource source) {
            other.setHealth(other.getMaxHealth());
            other.invulnerableTime = 0;
            costs(source, 4);
            return Math.round((other.getMaxHealth() - other.getHealth()) * 1000.0);
        }

        long pricked() {
            return pricked(r.level.damageSources().mobAttack(other));
        }

        DamageSource arrow() {
            return r.level.damageSources().arrow(new Arrow(EntityType.ARROW, r.level), other);
        }

        double has(final Holder<Attribute> attribute) {
            return Math.round(who.getAttributeValue(attribute) * 1000) / 1000.0;
        }

        void gone() {
            who.discard();
            other.discard();
        }
    }

    /** The health a blow costs them, in thousandths. */
    private static long costs(final LivingEntity who, final DamageSource source, final float blow) {
        who.setHealth(who.getMaxHealth());
        who.invulnerableTime = 0;
        who.hurt(source, blow);
        return Math.round((who.getMaxHealth() - who.getHealth()) * 1000.0);
    }

    private interface OnBody {
        void row(Rows.Row r, Body body);
    }

    private static Consumer<Rows.Row> on(final OnBody row) {
        return r -> {
            final Body body = Body.of(r);
            try {
                row.row(r, body);
            } finally {
                body.gone();
            }
        };
    }

    private static ItemStack garment(final Rows.Row r, final String item) {
        r.stack = new ItemStack(BuiltInRegistries.ITEM.get(HaftAndHelm.id(item)));
        return r.stack;
    }

    private static void lining(final Rows.Row r, final double wanted) {
        r.want("lining", wanted, r.wear().part("lining").wear());
    }

    private static void plate(final Rows.Row r, final double wanted) {
        r.want("plate", wanted, r.wear().part("plate").wear());
    }

    // ---- what a blow does to a garment ----

    /**
     * A player, for whom alone the game counts a point of armour wear of its own at this blow, which the test's files give the
     * plate. By a cactus, whose blow is as hard at any difficulty.
     */
    private static void struckOnce(final Rows.Row r, final StandIn who) {
        who.player.setItemSlot(CHEST, garment(r, "test_coat"));
        who.settles();
        r.want("a blow costs", 3360L, costs(who.player, r.level.damageSources().cactus(), 4));
        lining(r, 4);
        plate(r, 0);
    }

    /** In creative nothing wears it, nor what is unbreakable in survival, which protects no less. */
    private static void spared(final Rows.Row r, final StandIn who) {
        who.player.setGameMode(GameType.CREATIVE);
        who.player.setItemSlot(CHEST, garment(r, "test_coat"));
        seconds(who, 2);
        lining(r, 0);
        who.player.setGameMode(GameType.SURVIVAL);
        r.stack.set(DataComponents.UNBREAKABLE, new Unbreakable(true));
        who.settles();
        r.want("a blow costs", 3360L, costs(who.player, r.level.damageSources().cactus(), 4));
        lining(r, 0);
        plate(r, 0);
    }

    /** The hide's file takes all that a cactus does. */
    private static void struckStopped(final Rows.Row r, final Body body) {
        garment(r, "test_cap");
        body.wears(HEAD, r.madeOf(Map.of("lining", Items.RABBIT_HIDE)).stack);
        r.want("a cactus costs", 0L, body.costs(r.level.damageSources().cactus(), 4));
        lining(r, 4);
    }

    /** Slack cords are heard as a blow lands, and this one always pulls them undone. */
    private void struckRattles(final Rows.Row r, final Body body) {
        body.wears(HEAD, garment(r, "test_cap"));
        sounds.clear();
        body.costs(1);
        r.want("tied cords heard", false, sounds.contains("minecraft:block.chain.hit"));
        r.want("tied cords", "tied", r.state("cords"));
        r.wearTo("cords", 5);
        sounds.clear();
        body.costs(1);
        r.want("slack cords heard", true, sounds.contains("minecraft:block.chain.hit"));
        r.want("slack cords", "undone", r.state("cords"));
    }

    /** By the blow itself, before armour; once the lining is packed the plate takes half of it too. */
    private static void struck(final Rows.Row r, final Body body) {
        body.wears(CHEST, garment(r, "test_coat")).costs(4);
        lining(r, 4);
        body.costs(6.5F);
        lining(r, 10.5);
        plate(r, 0);
        body.costs(4);
        lining(r, 14.5);
        plate(r, 2);
    }

    private static void struckBy(final Rows.Row r, final Body body) {
        body.wears(CHEST, garment(r, "test_coat")).costs(body.arrow(), 4);
        lining(r, 4);
        plate(r, 1);
        body.wears(CHEST, garment(r, "test_coat")).costs(r.level.damageSources().inFire(), 4);
        plate(r, 3);
    }

    /** What goes past armour does nothing to it: neither does a fall nor hunger. */
    private static void struckThrough(final Rows.Row r, final Body body) {
        body.wears(CHEST, garment(r, "test_coat"));
        r.want("a fall costs", 4000L, body.costs(r.level.damageSources().fall(), 4));
        lining(r, 0);
    }

    // ---- what a garment does to a blow ----

    /** Six points of armour take 16 in a hundred off a blow of 4, and three take 4. */
    private static void guards(final Rows.Row r, final Body body) {
        body.wears(CHEST, garment(r, "test_coat"));
        r.want("a blow on a sound one", 3360L, body.costs(4));
        garment(r, "test_coat");
        r.wearTo("lining", 10);
        body.wears(CHEST, r.stack);
        r.want("armour once packed", 3.0, body.has(Attributes.ARMOR));
        r.want("a blow once packed", 3840L, body.costs(4));
    }

    /** One packed coat takes nothing from the cap over it. */
    private static void guardsOwn(final Rows.Row r, final Body body) {
        body.wears(HEAD, garment(r, "test_cap"));
        garment(r, "test_coat");
        r.wearTo("lining", 10);
        body.wears(CHEST, r.stack);
        r.want("armour", 5.0, body.has(Attributes.ARMOR));
    }

    private static void guardsNot(final Rows.Row r, final Body body) {
        body.wears(HEAD, garment(r, "test_cap"));
        garment(r, "test_coat");
        r.wearTo("plate", 8);
        body.wears(CHEST, r.stack);
        r.want("armour", 2.0, body.has(Attributes.ARMOR));
        body.costs(4);
        lining(r, 0);
    }

    /** Eight points take 0.96 off a blow of 4. Through the gap it loses the coat's three quarters of that, and keeps the cap's. */
    private void gap(final Rows.Row r, final Body body) {
        body.wears(HEAD, garment(r, "test_cap"));
        garment(r, "test_coat");
        body.wears(CHEST, r.stack);
        sounds.clear();
        r.want("a blow on a sound one", 3040L, body.costs(4));
        r.want("heard then", false, sounds.contains("minecraft:item.wolf_armor.crack"));
        garment(r, "test_coat");
        r.wearTo("lining", 20);
        body.wears(CHEST, r.stack);
        r.want("a blow through the gap", 3760L, body.costs(4));
        r.want("heard then", true, sounds.contains("minecraft:item.wolf_armor.crack"));
    }

    /** What the wool adds is the garment's own, and grows less with it once packed. */
    private static void pieceGuards(final Rows.Row r, final Body body) {
        garment(r, "test_coat");
        body.wears(CHEST, r.madeOf(Map.of("lining", Items.WHITE_WOOL)).stack);
        r.want("armour", 8.0, body.has(Attributes.ARMOR));
        r.want("toughness", 1.0, body.has(Attributes.ARMOR_TOUGHNESS));
        garment(r, "test_coat");
        body.wears(CHEST, r.madeOf(Map.of("lining", Items.WHITE_WOOL)).wearTo("lining", 10).stack);
        r.want("armour once packed", 4.0, body.has(Attributes.ARMOR));
        r.want("toughness once packed", 0.5, body.has(Attributes.ARMOR_TOUGHNESS));
    }

    private static void weighs(final Rows.Row r, final Body body) {
        body.wears(CHEST, garment(r, "test_coat"));
        r.want("speed in a sound one", 0.35, body.has(Attributes.MOVEMENT_SPEED));
        garment(r, "test_coat");
        r.wearTo("lining", 10);
        body.wears(CHEST, r.stack);
        r.want("speed once packed", 0.25, body.has(Attributes.MOVEMENT_SPEED));
    }

    /** The game keeps one modifier of a name: two garments' must not take each other's place. */
    private static void weighsBoth(final Rows.Row r, final Body body) {
        for (final Map.Entry<EquipmentSlot, String> e : Map.of(CHEST, "test_coat", HEAD, "test_cap").entrySet()) {
            garment(r, e.getValue());
            r.wearTo("lining", 10);
            body.wears(e.getKey(), r.stack);
        }
        r.want("speed in both", 0.15, body.has(Attributes.MOVEMENT_SPEED));
        body.wears(HEAD, ItemStack.EMPTY);
        r.want("speed in one again", 0.25, body.has(Attributes.MOVEMENT_SPEED));
    }

    /** Neither blows, nor what takes durability from it, nor a mod that sets the damage, uses it up. */
    private static void kept(final Rows.Row r, final Body body) {
        body.wears(CHEST, garment(r, "test_coat"));
        for (int i = 0; i < 3; i++) r.stack.hurtAndBreak(1_000_000, body.who(), CHEST);
        r.stack.setDamageValue(1_000_000);
        r.want("what is worn", r.stack, body.who().getItemBySlot(CHEST));
        r.want("count", 1, r.stack.getCount());
        r.want("damage", 0, r.stack.getDamageValue());
        plate(r, 10);
        r.want("a bar", false, r.stack.isBarVisible());
        r.want("combined in a grid", false, r.stack.isRepairable());
        r.want("mended with iron", false, r.stack.getItem().isValidRepairItem(r.stack, new ItemStack(Items.IRON_INGOT)));
    }

    // ---- what it is made of ----

    private static void makes(final Rows.Row r, final StandIn who, final Item... pieces) {
        MakeRows.puts(r, who, pieces);
        MakeRows.takes(r, who);
        r.want("in the hand", "test_made_coat", MakeRows.id(r.stack));
    }

    /** The hide's file halves what arrows do past its armour, and takes a quarter off a fall, which goes past any armour. */
    private static void against(final Rows.Row r, final StandIn who) {
        makes(r, who, Items.LEATHER, Items.RABBIT_HIDE);
        on((row, body) -> {
            body.wears(CHEST, r.stack.copy());
            r.want("an arrow", 1680L, body.costs(body.arrow(), 4));
            r.want("a blow", 3360L, body.costs(4));
            r.want("a fall", 3000L, body.costs(r.level.damageSources().fall(), 4));
        }).accept(r);
    }

    /** Once packed it does half of it: 3.84 of an arrow's 4 are past three points of armour, and three quarters of that hurt. */
    private static void againstWorn(final Rows.Row r, final StandIn who) {
        makes(r, who, Items.LEATHER, Items.RABBIT_HIDE);
        r.wearTo("lining", 10);
        on((row, body) -> {
            body.wears(CHEST, r.stack.copy());
            r.want("an arrow", 2880L, body.costs(body.arrow(), 4));
        }).accept(r);
    }

    /** Two hides: the second takes its quarter of a fall off what the first leaves. */
    private static void againstBoth(final Rows.Row r, final Body body) {
        for (final Map.Entry<EquipmentSlot, String> e : Map.of(CHEST, "test_coat", HEAD, "test_cap").entrySet()) {
            garment(r, e.getValue());
            body.wears(e.getKey(), r.madeOf(Map.of("lining", Items.RABBIT_HIDE)).stack);
        }
        r.want("a fall costs", 2250L, body.costs(r.level.damageSources().fall(), 4));
    }

    /** The hide's file names the void as well, which nothing stops. */
    private static void againstVoid(final Rows.Row r, final Body body) {
        garment(r, "test_cap");
        body.wears(HEAD, r.madeOf(Map.of("lining", Items.RABBIT_HIDE)).stack);
        r.want("the void costs", 4000L, body.costs(r.level.damageSources().fellOutOfWorld(), 4));
    }

    /** A cause asks what the lining is, by its place, and finds the item itself. */
    private static void asksOfAPiece(final Rows.Row r, final StandIn who) {
        for (final Map.Entry<Item, Double> e : Map.of(Items.RABBIT_HIDE, 0.0, Items.WHITE_WOOL, 4.0).entrySet()) {
            makes(r, who, Items.LEATHER, e.getKey());
            on((row, body) -> {
                body.wears(CHEST, r.stack).costs(4);
                r.want("plate over " + e.getKey(), e.getValue(), r.wear().part("plate").wear());
            }).accept(r);
        }
    }

    /** A cap with this at the lining's place. */
    private static ItemStack lined(final Rows.Row r, final Item lining) {
        garment(r, "test_cap");
        return r.madeOf(Map.of("lining", lining)).stack;
    }

    /** Half as much once the lining is packed. */
    private static void pricks(final Rows.Row r, final Body body) {
        body.wears(HEAD, lined(r, Items.CACTUS));
        r.want("the one who struck lost", 3000L, body.pricked());
        lined(r, Items.CACTUS);
        r.wearTo("lining", 10);
        body.wears(HEAD, r.stack);
        r.want("once packed", 1500L, body.pricked());
    }

    /** Not who shot, wherever they stand, nor who strikes from afar with no arrow, as a warden's boom and a guardian's beam do. */
    private static void pricksNear(final Rows.Row r, final Body body) {
        body.wears(HEAD, lined(r, Items.CACTUS));
        r.want("the one who shot lost", 0L, body.pricked(body.arrow()));
        body.other().moveTo(body.who().getX() + 8, body.who().getY(), body.who().getZ());
        r.want("the one far off lost", 0L, body.pricked());
    }

    /** A blow that costs no health pricks all the same if something other than a shield took it. */
    private static void pricksLanded(final Rows.Row r, final Body body) {
        body.wears(HEAD, lined(r, Items.CACTUS));
        body.who().getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(20);
        body.who().setAbsorptionAmount(20);
        r.want("a blow on golden hearts pricks for", 3000L, body.pricked());
        body.who().setAbsorptionAmount(0);
        body.shields();
        r.want("a blow on the shield costs", 0L, body.costs(4));
        r.want("a blow on the shield pricks for", 0L, body.pricked());
    }

    /** Two in spines would prick each other to death over one blow. */
    private static void pricksOnce(final Rows.Row r, final Body body) {
        body.wears(HEAD, lined(r, Items.CACTUS));
        r.want("the one whose spines pricked lost", 0L, body.pricked(r.level.damageSources().thorns(body.other())));
    }

    // ---- what its pieces have about them ----

    /** Two wools of one piece file, of which one has the trait. */
    private static void trait(final Rows.Row r, final Body body) {
        body.wears(HEAD, lined(r, Items.BLUE_WOOL));
        r.want("armour with blue", 2.0, body.has(Attributes.ARMOR));
        body.wears(HEAD, lined(r, Items.RED_WOOL));
        r.want("armour with red", 4.0, body.has(Attributes.ARMOR));
        body.wears(HEAD, ItemStack.EMPTY);
        r.want("armour without", 0.0, body.has(Attributes.ARMOR));
    }

    private static void traitPlaces(final Rows.Row r, final Body body) {
        garment(r, "test_cap");
        body.wears(HEAD, r.madeOf(Map.of("garment", Items.RED_WOOL)).stack);
        r.want("armour with red elsewhere", 2.0, body.has(Attributes.ARMOR));
    }

    /** How much a trait gives may be a rule of its own, asked of the piece too. */
    private static void traitAsked(final Rows.Row r, final Body body) {
        body.wears(HEAD, lined(r, Items.RED_WOOL));
        r.want("speed", 0.4, body.has(Attributes.MOVEMENT_SPEED));
    }

    /** No piece file names the candle, though the trait does. */
    private static void traitNoPiece(final Rows.Row r, final Body body) {
        body.wears(HEAD, lined(r, Items.RED_CANDLE));
        r.want("armour", 2.0, body.has(Attributes.ARMOR));
    }

    /** Half of it once the lining is packed. */
    private static void traitAgainst(final Rows.Row r, final Body body) {
        body.wears(HEAD, lined(r, Items.BLUE_WOOL));
        r.want("a fall", 2000L, body.costs(r.level.damageSources().fall(), 4));
        lined(r, Items.BLUE_WOOL);
        r.wearTo("lining", 10);
        body.wears(HEAD, r.stack);
        r.want("a fall once packed", 3000L, body.costs(r.level.damageSources().fall(), 4));
    }

    private static void traitPricks(final Rows.Row r, final Body body) {
        body.wears(HEAD, lined(r, Items.GREEN_WOOL));
        r.want("the one who struck lost", 2000L, body.pricked());
    }

    /** On the garment by the piece's own name, and on the loose piece. */
    private static void traitTold(final Rows.Row r) {
        lined(r, Items.RED_WOOL);
        r.want("told of the cap", true, r.tooltip().contains("Red Wool: Madder"));
        r.want("told of the wool", "Madder", r.loose(new ItemStack(Items.RED_WOOL)).getFirst());
        lined(r, Items.BLUE_WOOL);
        r.want("told of a cap with blue", false, r.tooltip().contains("Blue Wool: Madder"));
    }

    // ---- on a player ----

    private static void seconds(final StandIn who, final int seconds) {
        for (int i = 0; i < seconds * 20; i++) {
            who.player.tickCount++;                                                        // the level counts, not the player
            who.tick(1);
        }
    }

    private static void worn(final Rows.Row r, final StandIn who) {
        who.player.setItemSlot(CHEST, garment(r, "test_coat"));
        seconds(who, 3);
        lining(r, 1.5);
        who.player.setItemSlot(CHEST, ItemStack.EMPTY);
        who.player.setItemInHand(InteractionHand.MAIN_HAND, r.stack);
        seconds(who, 1);
        lining(r, 1.5);
    }

    /** A cause whose wear is below 0 mends, once a second. */
    private static void wornDries(final Rows.Row r, final StandIn who) {
        who.player.setItemSlot(HEAD, garment(r, "test_cap"));
        r.wearTo("lining", 3);
        seconds(who, 2);
        lining(r, 2);
    }

    /** By water, and by rain where it rains: bad weather over a desert wets nobody. */
    private static void wet(final Rows.Row r, final StandIn who) {
        final BlockPos feet = Rows.SPOT.above();
        who.player.setItemSlot(HEAD, garment(r, "test_cap"));
        seconds(who, 1);
        cords(r, "in dry air", 0);
        r.want("open sky", true, r.level.canSeeSky(feet));
        final float rain = r.level.getRainLevel(1);
        r.level.setRainLevel(1);
        try {
            land(r, Biomes.DESERT);
            seconds(who, 1);
            cords(r, "in a desert while it rains", 0);
            land(r, Biomes.PLAINS);
            seconds(who, 1);
            cords(r, "in the rain", 1);
        } finally {
            r.level.setRainLevel(rain);
        }
        r.level.setBlockAndUpdate(feet, Blocks.WATER.defaultBlockState());       // last: light is worked out beside the game's own thread
        seconds(who, 1);
        r.level.setBlockAndUpdate(feet, Blocks.AIR.defaultBlockState());
        cords(r, "in water", 2);
    }

    /** Now, where a command would wait until the one that runs this row is done. */
    private static void land(final Rows.Row r, final ResourceKey<Biome> biome) {
        final BlockPos feet = Rows.SPOT.above();
        r.want("land made " + biome.location(), true, FillBiomeCommand.fill(r.level, feet.offset(-4, -8, -4), feet.offset(4, 8, 4),
                r.level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(biome)).left().isPresent());
        r.want("land", biome.location(), r.level.getBiome(feet).unwrapKey().orElseThrow().location());
    }

    private static void cords(final Rows.Row r, final String when, final double wanted) {
        r.want("cords " + when, wanted, r.wear().part("cords").wear());
    }

    /**
     * What a body has from files that were other then: here put on by hand, as an attribute that no file gives any more and as
     * the coat's own armour with another number.
     */
    private static void reloadAttributes(final Rows.Row r) {
        final StandIn who = StandIn.join(r.level, "HaftTester", Rows.SPOT.getX() + 0.5, Rows.SPOT.getY() + 1, Rows.SPOT.getZ() + 0.5);
        who.player.setItemSlot(CHEST, garment(r, "test_coat"));
        who.settles();
        r.want("armour at first", 6.0, who.player.getAttributeValue(Attributes.ARMOR));
        final AttributeInstance speed = who.player.getAttribute(Attributes.MOVEMENT_SPEED);
        final double own = speed.getValue();
        final ResourceLocation stale = HaftAndHelm.id("pieces/chestplate");
        speed.addTransientModifier(new AttributeModifier(stale, 0.5, AttributeModifier.Operation.ADD_VALUE));
        final AttributeInstance armour = who.player.getAttribute(Attributes.ARMOR);
        armour.addOrUpdateTransientModifier(new AttributeModifier(ResourceLocation.withDefaultNamespace("armor.chestplate"), 9, AttributeModifier.Operation.ADD_VALUE));
        r.console("reload");
        r.later("the reload's count", () -> !speed.hasModifier(stale), () -> {
            r.want("speed", own, speed.getValue());
            r.want("armour", 6.0, armour.getValue());
            who.leave();
        });
    }

    private static void toldWhose(final Rows.Row r, final StandIn who) {
        who.player.setItemSlot(CHEST, garment(r, "test_coat"));
        r.wearTo("lining", 9.75);
        who.told();
        for (int i = 0; i < 20; i++) {
            who.player.tickCount++;
            who.player.doTick();                                                          // what it is told is kept, to be looked at
        }
        final List<Component> shown = who.shown();
        r.want("told", List.of(r.stack.getHoverName().getString() + ", Lining: packed"), shown.stream().map(Component::getString).toList());
        for (final Component line : shown) r.want("in dark grey", Optional.empty(), line.visit((style, text) -> dark(style) ? Optional.of(text) : Optional.empty(), Style.EMPTY));
    }

    private static boolean dark(final Style style) {
        return TextColor.fromLegacyFormat(ChatFormatting.DARK_GRAY).equals(style.getColor());
    }

    /** A line over the hotbar takes the place of the one before: the last one of a tick says it all, and none that of an earlier tick. */
    private static void toldAtOnce(final Rows.Row r) {
        final StandIn who = StandIn.join(r.level, "HaftTester", Rows.SPOT.getX() + 0.5, Rows.SPOT.getY() + 1, Rows.SPOT.getZ() + 0.5);
        who.player.setItemSlot(CHEST, garment(r, "test_coat"));
        r.wearTo("lining", 9.5).wearTo("plate", 7.5);
        final String coat = r.stack.getHoverName().getString();
        who.player.setItemSlot(HEAD, garment(r, "test_cap"));
        r.wearTo("lining", 9.5);
        final String cap = r.stack.getHoverName().getString();
        who.settles();
        who.told();
        costs(who.player, r.level.damageSources().inFire(), 1);
        r.want("told of a blow", coat + ", Lining: packed, Plate: off; " + cap + ", Lining: packed", Iterables.getLast(who.told(), "nothing"));
        r.wearTo("lining", 19.5);
        final long then = r.level.getGameTime();
        r.later("the next tick", () -> r.level.getGameTime() > then, () -> {
            try {
                who.told();
                costs(who.player, r.level.damageSources().inFire(), 1);
                r.want("told of the next", List.of(cap + ", Lining: torn"), who.told());
            } finally {
                who.leave();
            }
        });
    }

    private static void press(final Level level, final StandIn who) {
        who.player.tickCount += 20;
        holds(level, who, InteractionHand.MAIN_HAND);
    }

    /** One more use of a key that is down: at the same press where no time has gone by. */
    private static void holds(final Level level, final StandIn who, final InteractionHand hand) {
        final ItemStack held = who.player.getItemInHand(hand);
        final var used = held.use(level, who.player, hand);
        if (used.getObject() != held) who.player.setItemInHand(hand, used.getObject());                           // as the game does
    }

    private static void putsOn(final Rows.Row r, final StandIn who) {
        who.player.setItemInHand(InteractionHand.MAIN_HAND, garment(r, "test_coat"));
        press(r.level, who);
        r.want("on the body", "test_coat", MakeRows.id(who.player.getItemBySlot(CHEST)));
        r.want("nothing left in the hand", true, who.player.getMainHandItem().isEmpty());

        r.stack = who.player.getItemBySlot(CHEST);
        r.wearTo("lining", 3);
        who.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(r.stack.getItem()));
        press(r.level, who);
        r.stack = who.player.getMainHandItem();
        lining(r, 3);                                                                      // the two have changed places
        r.stack = who.player.getItemBySlot(CHEST);
        r.want("on the body then", "test_coat", MakeRows.id(r.stack));
        lining(r, 0);

        who.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        who.player.setItemInHand(InteractionHand.OFF_HAND, garment(r, "test_cap"));
        holds(r.level, who, InteractionHand.OFF_HAND);
        r.want("on the head, from the other hand", "test_cap", MakeRows.id(who.player.getItemBySlot(HEAD)));
    }

    /** With thread in the other hand a packed lining is stitched first; the next press, with nothing left to mend, puts the coat on. */
    private static void mendsFirst(final Rows.Row r, final StandIn who) {
        who.player.setItemInHand(InteractionHand.MAIN_HAND, garment(r, "test_coat"));
        r.wearTo("lining", 10);
        who.player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STRING, 5));
        press(r.level, who);
        r.want("nothing on the body at once", true, who.player.getItemBySlot(CHEST).isEmpty());
        who.tick(5);
        lining(r, 0);
        r.want("string left", 3, who.player.getOffhandItem().getCount());
        holds(r.level, who, InteractionHand.MAIN_HAND);
        r.want("nothing on the body while the key stays down", true, who.player.getItemBySlot(CHEST).isEmpty());
        press(r.level, who);
        r.want("on the body then", "test_coat", MakeRows.id(who.player.getItemBySlot(CHEST)));
    }

    private static void putsOnFew(final Rows.Row r, final StandIn who) {
        who.player.setItemInHand(InteractionHand.MAIN_HAND, garment(r, "test_coat"));
        r.wearTo("lining", 10);
        who.player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STRING));
        who.told();
        press(r.level, who);
        r.want("told", List.of("That takes 2 of them"), who.told());
        r.want("nothing on the body", true, who.player.getItemBySlot(CHEST).isEmpty());
    }

    /** A machine that uses what it holds would put it on itself, where nobody finds it. */
    private static void putsOnMachine(final Rows.Row r, final StandIn who) {
        r.player.setItemSlot(CHEST, ItemStack.EMPTY);
        r.player.setItemInHand(InteractionHand.MAIN_HAND, garment(r, "test_coat"));
        r.stack.use(r.level, r.player, InteractionHand.MAIN_HAND);
        r.want("in its hand", "test_coat", MakeRows.id(r.player.getMainHandItem()));
        r.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }
}
