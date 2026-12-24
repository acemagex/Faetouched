package dev.acemagex.cantrip.test;

import static dev.acemagex.cantrip.test.StaffRows.data;
import static dev.acemagex.cantrip.test.StaffRows.give;
import static dev.acemagex.cantrip.test.WorldRows.look;
import static dev.acemagex.cantrip.test.WorldRows.lookAt;
import static dev.acemagex.cantrip.test.WorldRows.mob;
import static dev.acemagex.cantrip.test.WorldRows.world;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.cast.Messages;
import dev.acemagex.cantrip.test.Rows.Row;
import dev.acemagex.cantrip.world.CantripEntities;
import dev.acemagex.cantrip.world.Driver;
import dev.acemagex.cantrip.world.SpellBolt;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** How a Species answers spells ({@code behaviours}, 0.11.0): the slice's C2 turns bolts of Fire aside, its C3 blinks away
 *  from a blow. */
final class SpeciesRows {

    private SpeciesRows() {
    }

    static void add(final Map<String, Consumer<Row>> rows) {
        rows.put("species-turn-aside", SpeciesRows::turnAside);
        rows.put("species-blink-away", SpeciesRows::blinkAway);
        rows.put("species-blink-summon", SpeciesRows::blinkSummon);
        rows.put("species-blink-walled", SpeciesRows::blinkWalled);
        rows.put("species-driven-told", SpeciesRows::drivenTold);
        rows.put("species-driven-away", SpeciesRows::drivenAway);
        rows.put("species-instinct", SpeciesRows::instinct);
        rows.put("species-instinct-away", SpeciesRows::instinctAway);
    }

    private static int presses;

    private static void press(final ServerPlayer p) {
        Cantrip.casting().request(p, new Messages.CastRequest(++presses, 0, InteractionHand.MAIN_HAND, false, p.getYRot(), p.getXRot()));
    }

    /** The slice's C3, with health enough to outlive what the rows do to it. */
    private static Mob goat(final Row r) {
        final Mob m = mob(r, EntityType.GOAT, 0, 5);
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        m.setHealth(200);
        return m;
    }

    private static boolean whole(final Mob m) {
        return m.getHealth() == m.getMaxHealth();
    }

    /** The bolt goes off to one side, still its caster's, and strikes who stands there; the bear itself is not touched. */
    private static void turnAside(final Row r) {
        final ServerPlayer p = r.player(r.name).player;
        final Mob[] m = new Mob[3];
        r.then(2, () -> {
            give(r, p, data("s1"));
            m[0] = mob(r, EntityType.POLAR_BEAR, 0, 6);
            m[1] = mob(r, EntityType.RAVAGER, 3.5, 6);
            m[2] = mob(r, EntityType.RAVAGER, -3.5, 6);
        }).then(2, () -> {
            lookAt(p, m[0]);
            press(p);
        }).until(() -> !whole(m[0]) || !whole(m[1]) || !whole(m[2]), "the bolt struck nobody").then(0, () -> {
            r.check(whole(m[0]), "the bolt struck who turns it aside");
            r.check(whole(m[1]) != whole(m[2]), "it struck on both sides");
            final Mob struck = whole(m[1]) ? m[2] : m[1];
            r.check(struck.getLastHurtByMob() == p, "it is no longer its caster's: " + struck.getLastHurtByMob());
            final List<SpellBolt> left = r.level.getEntities(CantripEntities.BOLT.get(), new AABB(r.floor).inflate(40), x -> true);
            r.equal(0, left.size(), "bolts left");
        });
    }

    /** A blow moves it at once, 4 to 6 blocks off and not towards who struck, to the floor; then it rests, and stays. Whom it
     *  hunts is left alone. */
    private static void blinkAway(final Row r) {
        final ServerPlayer p = r.player(r.name).player;
        final Mob[] m = new Mob[2];
        final Vec3[] was = new Vec3[1];
        r.then(2, () -> {
            give(r, p, data("s2"));
            m[0] = goat(r);
            m[1] = mob(r, EntityType.PIG, 8, -8);
            m[0].setTarget(m[1]);
            was[0] = m[0].position();
        }).then(2, () -> {
            lookAt(p, m[0]);
            press(p);
        }).then(1, () -> {
            r.check(!whole(m[0]), "a control: it was not hit");
            final double far = m[0].position().distanceTo(was[0]);
            r.check(far > 3.9 && far < 6.1, "it went " + far + " blocks");
            r.check(m[0].getZ() > was[0].z - 0.1, "it went towards who struck: " + m[0].position());
            r.equal(was[0].y, m[0].getY(), "its height, on the floor");
            r.check(m[0].getTarget() == m[1], "it hunts another: " + m[0].getTarget());
            was[0] = m[0].position();
            m[0].invulnerableTime = 0;
            r.check(m[0].hurt(r.level.damageSources().playerAttack(p), 1), "a control: the second blow did not land");
        }).then(2, () -> r.equal(was[0], m[0].position(), "where it is after a blow while it rests"));
    }

    /** Struck by a summon behind it, it comes towards the summon's owner, who did not strike. */
    private static void blinkSummon(final Row r) {
        final ServerPlayer p = r.player(r.name).player;
        final Mob[] m = new Mob[1];
        final Vec3[] was = new Vec3[1];
        r.then(2, () -> {
            give(r, p, data("s5"));
            look(p, Vec3.atBottomCenterOf(r.floor.offset(4, 1, 4)));
            press(p);
            m[0] = goat(r);
            was[0] = m[0].position();
        }).then(2, () -> {
            final List<Entity> s = r.level.getEntities((Entity) null, new AABB(r.floor).inflate(40), e -> world(r).battle().summoned(e.getUUID()).isPresent());
            r.equal(1, s.size(), "summons");
            s.get(0).setPos(was[0].add(0, 0, 2));
            world(r).battle().minionHit(s.get(0).getUUID(), m[0].getUUID());
            r.check(!whole(m[0]), "a control: it was not hit");
        }).then(1, () -> {
            final double far = m[0].position().distanceTo(was[0]);
            r.check(far > 3.9 && far < 6.1, "it went " + far + " blocks");
            r.check(m[0].getZ() < was[0].z + 0.1, "it went towards the summon: " + m[0].position());
        });
    }

    private record Word(String word, long at) { }

    /** Another mod's mind for this one creature, by its ID, while it is {@code there}: it writes down what it is told and when, there
     *  or not. Everyone else is left to whoever drove them before. */
    private static List<Word> mind(final Row r, final Mob m, final BooleanSupplier there) {
        final List<Word> heard = new ArrayList<>();
        final UUID who = m.getUUID();
        final Driver before = Cantrip.worlds().driver();
        Cantrip.worlds().driver(new Driver() {
            @Override
            public boolean drives(final Entity e) {
                return who.equals(e.getUUID()) ? there.getAsBoolean() : before.drives(e);
            }

            @Override
            public void tell(final Entity e, final String word, final boolean on) {
                if (who.equals(e.getUUID())) heard.add(new Word(word + (on ? " on" : " off"), r.level.getGameTime()));
                else before.tell(e, word, on);
            }
        });
        return heard;
    }

    private static List<String> words(final List<Word> heard) {
        return heard.stream().map(Word::word).toList();
    }

    /** Whom a mind drives nobody else moves: a blow tells it the word for its 30 ticks, and a second, which the next blink in the
     *  file answers and which names no word, does nothing. */
    private static void drivenTold(final Row r) {
        final ServerPlayer p = r.player(r.name).player;
        final Mob[] m = new Mob[1];
        final Vec3[] was = new Vec3[1];
        final float[] health = new float[1];
        final List<List<Word>> heard = new ArrayList<>();
        r.then(2, () -> {
            give(r, p, data("s1"));
            m[0] = goat(r);
            was[0] = m[0].position();
            heard.add(mind(r, m[0], () -> true));
        }).then(2, () -> {
            lookAt(p, m[0]);
            press(p);
        }).until(() -> !whole(m[0]), "a control: the first bolt did not land").then(2, () -> {
            r.equal(was[0], m[0].position(), "where it is after the first");
            r.equal(List.of("dodge on"), words(heard.get(0)), "what its mind was told");
            health[0] = m[0].getHealth();
        }).then(12, () -> press(p)).until(() -> m[0].getHealth() < health[0], "a control: the second bolt did not land").then(2, () -> r.equal(was[0], m[0].position(), "where it is after the second"))
                .until(() -> heard.get(0).size() > 1, "the word was never taken back").then(5, () -> {
            r.equal(List.of("dodge on", "dodge off"), words(heard.get(0)), "what its mind was told in the end");
            r.equal(30L, heard.get(0).get(1).at() - heard.get(0).get(0).at(), "for how many ticks");
        });
    }

    /** One that is out of the world when its word's time comes has it taken back after it returns, out of what was saved; and only
     *  once its mind is there again, which a reload can take away and give back. */
    private static void drivenAway(final Row r) {
        final ServerPlayer p = r.player(r.name).player;
        final Mob[] m = new Mob[1];
        final CompoundTag saved = new CompoundTag();
        final List<List<Word>> heard = new ArrayList<>();
        final boolean[] there = {true};
        r.then(2, () -> {
            m[0] = goat(r);
            heard.add(mind(r, m[0], () -> there[0]));
        }).then(2, () -> r.check(m[0].hurt(r.level.damageSources().playerAttack(p), 1), "a control: the blow did not land")).then(2, () -> {
            r.equal(List.of("dodge on"), words(heard.get(0)), "what its mind was told");
            r.check(m[0].save(saved), "a control: it was not saved");
            m[0].discard();
        }).then(40, () -> {
            r.equal(1, heard.get(0).size(), "a control: words told to one that is away");
            there[0] = false;
            r.level.addFreshEntity(r.keep(EntityType.loadEntityRecursive(saved, r.level, e -> e)));
        }).then(4, () -> {
            r.equal(List.of("dodge on"), words(heard.get(0)), "what it was told before its mind was there");
            there[0] = true;
        }).then(2, () -> r.equal(List.of("dodge on", "dodge off"), words(heard.get(0)), "what its mind was told in the end"));
    }

    /** With Instinct there, and its own test creatures ({@code -Dinstinct.test=true}): its cow lets nothing hurt it while it is
     *  told "guard", which the slice's C4 tells it for 30 ticks after a blow. */
    private static void instinct(final Row r) {
        final ServerPlayer p = r.player(r.name).player;
        final Mob[] m = new Mob[1];
        final Vec3[] was = new Vec3[1];
        r.then(2, () -> {
            m[0] = mob(r, EntityType.COW, 0, 5);
            m[0].setNoAi(false);                                                         // a tree thinks in a goal of its creature's
        }).then(4, () -> {
            r.check(Cantrip.worlds().driver().drives(m[0]), "no tree of Instinct's drives its cow");
            was[0] = m[0].position();
            r.check(m[0].hurt(r.level.damageSources().playerAttack(p), 1), "a control: the blow did not land");
        }).then(4, () -> {
            r.check(m[0].position().distanceTo(was[0]) < 3, "it was moved, from " + was[0] + " to " + m[0].position());
            m[0].invulnerableTime = 0;
            r.check(!m[0].hurt(r.level.damageSources().playerAttack(p), 1), "its tree was not told: a blow landed in the word's time");
        }).then(36, () -> {
            m[0].invulnerableTime = 0;
            r.check(m[0].hurt(r.level.damageSources().playerAttack(p), 1), "the word was never taken back: no blow lands");
        });
    }

    /** Instinct's cow that was away when its "guard" ran out: its tree has the word out of its own save, and gets it taken back. */
    private static void instinctAway(final Row r) {
        final ServerPlayer p = r.player(r.name).player;
        final Mob[] m = new Mob[1];
        final CompoundTag saved = new CompoundTag();
        r.then(2, () -> {
            m[0] = mob(r, EntityType.COW, 0, 5);
            m[0].setNoAi(false);
        }).then(4, () -> r.check(m[0].hurt(r.level.damageSources().playerAttack(p), 1), "a control: the blow did not land")).then(4, () -> {
            m[0].invulnerableTime = 0;
            r.check(!m[0].hurt(r.level.damageSources().playerAttack(p), 1), "a control: its tree was not told");
            r.check(m[0].save(saved), "a control: it was not saved");
            m[0].discard();
        }).then(40, () -> {
            m[0] = (Mob) r.keep(EntityType.loadEntityRecursive(saved, r.level, e -> e));
            r.level.addFreshEntity(m[0]);
        }).then(8, () -> {
            m[0].invulnerableTime = 0;
            r.check(m[0].hurt(r.level.damageSources().playerAttack(p), 1), "the word was never taken back: no blow lands");
        });
    }

    /** With no free place about it, it stays where it is, whole blocks and all. */
    private static void blinkWalled(final Row r) {
        final ServerPlayer p = r.player(r.name).player;
        final Mob[] m = new Mob[1];
        final Vec3[] was = new Vec3[1];
        r.then(2, () -> {
            final var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
            for (int x = -8; x <= 8; x++) for (int z = 3; z <= 13; z++) for (int y = 1; y <= 4; y++) {
                if (Math.abs(x) > 1 || Math.abs(z - 5) > 1) r.level.setBlockAndUpdate(r.floor.offset(x, y, z), stone);
            }
            m[0] = goat(r);
            was[0] = m[0].position();
        }).then(2, () -> r.check(m[0].hurt(r.level.damageSources().playerAttack(p), 1), "a control: the blow did not land"))
                .then(2, () -> r.equal(was[0], m[0].position(), "where it is"));
    }
}
