package dev.acemagex.haftandhelm.test;

import static dev.acemagex.haftandhelm.test.MendRows.joined;

import dev.acemagex.haftandhelm.HaftAndHelm;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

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
                Map.entry("struck-once", on(WornRows::struckOnce)),
                Map.entry("struck", on(WornRows::struck)),
                Map.entry("struck-by", on(WornRows::struckBy)),
                Map.entry("struck-through", on(WornRows::struckThrough)),
                Map.entry("guards", on(WornRows::guards)),
                Map.entry("guards-own", on(WornRows::guardsOwn)),
                Map.entry("guards-not", on(WornRows::guardsNot)),
                Map.entry("gap", on(this::gap)),
                Map.entry("weighs", on(WornRows::weighs)),
                Map.entry("weighs-both", on(WornRows::weighsBoth)),
                Map.entry("garment-kept", on(WornRows::kept)),
                Map.entry("against", joined(WornRows::against)),
                Map.entry("against-worn", joined(WornRows::againstWorn)),
                Map.entry("asks-of-a-piece", joined(WornRows::asksOfAPiece)),
                Map.entry("worn", joined(WornRows::worn)),
                Map.entry("told-whose", joined(WornRows::toldWhose)),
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

        /** The health a blow costs them, in thousandths. */
        long costs(final DamageSource source, final float blow) {
            who.setHealth(who.getMaxHealth());
            who.invulnerableTime = 0;
            who.hurt(source, blow);
            return Math.round((who.getMaxHealth() - who.getHealth()) * 1000.0);
        }

        long costs(final float blow) {
            return costs(r.level.damageSources().mobAttack(other), blow);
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

    /** The game would count a point of armour wear of its own for this blow, which the test's files give the plate. */
    private static void struckOnce(final Rows.Row r, final Body body) {
        body.wears(CHEST, garment(r, "test_coat")).costs(4);
        plate(r, 0);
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

    private static void toldWhose(final Rows.Row r, final StandIn who) {
        who.player.setItemSlot(CHEST, garment(r, "test_coat"));
        r.wearTo("lining", 9.75);
        who.told();
        for (int i = 0; i < 20; i++) {
            who.player.tickCount++;
            who.player.doTick();                                                          // what it is told is kept, to be looked at
        }
        r.want("told", List.of(r.stack.getHoverName().getString() + ", Lining: packed"), who.told());
    }

    private static void press(final Level level, final StandIn who) {
        who.player.tickCount += 20;
        final ItemStack held = who.player.getMainHandItem();
        final var used = held.use(level, who.player, InteractionHand.MAIN_HAND);
        if (used.getObject() != held) who.player.setItemInHand(InteractionHand.MAIN_HAND, used.getObject());      // as the game does
    }

    private static void putsOn(final Rows.Row r, final StandIn who) {
        who.player.setItemInHand(InteractionHand.MAIN_HAND, garment(r, "test_coat"));
        press(r.level, who);
        r.want("on the body", "test_coat", MakeRows.id(who.player.getItemBySlot(CHEST)));
        r.want("in the hand", true, who.player.getMainHandItem().isEmpty());
    }

    /** With thread in the other hand a packed lining is stitched first; the next press, with nothing left to mend, puts the coat on. */
    private static void mendsFirst(final Rows.Row r, final StandIn who) {
        who.player.setItemInHand(InteractionHand.MAIN_HAND, garment(r, "test_coat"));
        r.wearTo("lining", 10);
        who.player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STRING, 5));
        press(r.level, who);
        r.want("on the body at once", true, who.player.getItemBySlot(CHEST).isEmpty());
        who.tick(5);
        lining(r, 0);
        r.want("string left", 3, who.player.getOffhandItem().getCount());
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
        r.want("on the body", true, who.player.getItemBySlot(CHEST).isEmpty());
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
