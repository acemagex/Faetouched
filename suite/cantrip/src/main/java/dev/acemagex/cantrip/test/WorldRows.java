package dev.acemagex.cantrip.test;

import static dev.acemagex.cantrip.test.StaffRows.data;
import static dev.acemagex.cantrip.test.StaffRows.give;
import static dev.acemagex.cantrip.test.StaffRows.slice;

import com.google.gson.JsonParser;
import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.engine.Battle;
import dev.acemagex.cantrip.engine.Event;
import dev.acemagex.cantrip.engine.Model;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.cantrip.test.Rows.Row;
import dev.acemagex.cantrip.world.World;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The engine over a real level (the sketch of 0.4.0, sections 6 and 7): hits as the game deals them, its own heals, deaths
 *  and weapon hits told to the battle, roots that hold a body. */
final class WorldRows {

    private WorldRows() {
    }

    static void add(final Map<String, Consumer<Row>> rows) {
        rows.put("hit-kinds", WorldRows::kinds);
        rows.put("line-wall", WorldRows::lineWall);
        rows.put("line-through", WorldRows::lineThrough);
        rows.put("burst-wall", WorldRows::burstWall);
        rows.put("sword-after-spell", WorldRows::swordAfterSpell);
        rows.put("weapon-hit", WorldRows::weaponHit);
        rows.put("weapon-arrow", WorldRows::weaponArrow);
        rows.put("weapon-not", WorldRows::weaponNot);
        rows.put("break-sword", WorldRows::breakSword);
        rows.put("break-effect-once", WorldRows::breakEffect);
        rows.put("refused", WorldRows::refused);
        rows.put("heal-game", WorldRows::healGame);
        rows.put("death-game", WorldRows::deathGame);
        rows.put("chill", WorldRows::chill);
        rows.put("root", WorldRows::root);
        rows.put("rule-words", WorldRows::ruleWords);
        rows.put("two-levels", WorldRows::twoLevels);
        rows.put("recharge", WorldRows::recharge);
        rows.put("rest", WorldRows::rest);
        rows.put("ground-deep", WorldRows::groundDeep);
        rows.put("shot-from-afar", WorldRows::shotFromAfar);
        rows.put("join-refused", WorldRows::joinRefused);
        rows.put("inline-tag", WorldRows::inlineTag);
        rows.put("reload", WorldRows::reload);
        rows.put("not-spared", WorldRows::spared);
    }

    static World world(final Row r) {
        return Cantrip.worlds().at(r.level);
    }

    /** A creature on the row's floor, its mind off, so it stands where it is put. */
    static <T extends Mob> T mob(final Row r, final EntityType<T> type, final double dx, final double dz) {
        return mob(r, r.level, type, dx, dz);
    }

    static <T extends Mob> T mob(final Row r, final ServerLevel level, final EntityType<T> type, final double dx, final double dz) {
        final T m = type.create(level);
        m.setPersistenceRequired();
        m.setNoAi(true);
        m.moveTo(r.floor.getX() + 0.5 + dx, r.floor.getY() + 1, r.floor.getZ() + 0.5 + dz, 180, 0);
        level.addFreshEntity(m);
        return r.keep(m);
    }

    static void look(final ServerPlayer p, final Vec3 at) {
        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, at);
    }

    static void lookAt(final ServerPlayer p, final LivingEntity e) {
        look(p, e.getBoundingBox().getCenter());
    }

    static void cast(final Row r, final ServerPlayer p, final int slot) {
        r.staves.look(p);
        r.equal(Battle.CastResult.CAST, world(r).battle().cast(world(r).combatant(p), slot), "face " + (slot + 1) + " cast");
    }

    private static float lost(final LivingEntity e) {
        return e.getMaxHealth() - e.getHealth();
    }

    /** S2 and S3 bare, on the slice's four kinds: what each takes off is contract 5.5's table, in the very tick of the cast. */
    private static void kinds(final Row r) {
        final ServerPlayer p = r.player("kinds").player;
        final Mob[] m = new Mob[4];
        r.then(5, () -> {
            give(r, p, data("s2", "s3"));
            m[0] = mob(r, EntityType.RAVAGER, 0, 6);
            m[1] = mob(r, EntityType.IRON_GOLEM, 6, 0);
            m[2] = mob(r, EntityType.SILVERFISH, 0, -6);
            m[2].getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
            m[2].setHealth(100);
        }).then(2, () -> {
            lookAt(p, m[1]);
            cast(r, p, 0);
            r.equal(15F, lost(m[1]), "10 Lightning on the golem (-50)");
            r.check(world(r).battle().breaks().broken(m[1].getUUID(), r.level.getGameTime()), "15 on a weakness fills 30 of 25 and breaks it");
        }).then(35, () -> {
            lookAt(p, m[1]);
            cast(r, p, 0);
            r.equal(35F, lost(m[1]), "broken, 20 more");
        }).then(12, () -> {
            lookAt(p, m[0]);
            cast(r, p, 1);
            r.equal(7F, lost(m[0]), "7 Ice on the ravager");
        }).then(45, () -> {
            lookAt(p, m[2]);
            cast(r, p, 1);
            r.equal(7F, lost(m[2]), "7 Ice on the silverfish");
            r.check(m[2].getLastHurtByMob() == p, "it does not know who struck it");
        });
    }

    private static void lineWall(final Row r) {
        final ServerPlayer p = r.player("linewall").player;
        final Mob[] m = new Mob[1];
        r.then(5, () -> {
            give(r, p, data("s2"));
            m[0] = mob(r, EntityType.RAVAGER, 0, 8);
            for (int x = -2; x <= 2; x++) for (int y = 1; y <= 4; y++) r.level.setBlockAndUpdate(r.floor.offset(x, y, 4), Blocks.STONE.defaultBlockState());
        }).then(2, () -> {
            lookAt(p, m[0]);
            cast(r, p, 0);
            r.equal(0F, lost(m[0]), "through a wall");
            for (int x = -2; x <= 2; x++) for (int y = 1; y <= 4; y++) r.level.setBlockAndUpdate(r.floor.offset(x, y, 4), y == 1 ? Blocks.SHORT_GRASS.defaultBlockState() : Blocks.AIR.defaultBlockState());
        }).then(35, () -> {
            lookAt(p, m[0]);
            cast(r, p, 0);
            r.check(lost(m[0]) > 0, "the wall gone and grass in its place, still nothing");
        });
    }

    private static void lineThrough(final Row r) {
        final ServerPlayer p = r.player("linethrough").player;
        final Mob[] m = new Mob[4];
        r.then(5, () -> {
            give(r, p, data("s2"));
            for (int i = 0; i < 3; i++) m[i] = mob(r, EntityType.PIG, 0, 4 + 2 * i);
            m[3] = mob(r, EntityType.PIG, 3, 6);
        }).then(2, () -> {
            look(p, m[1].getBoundingBox().getCenter().add(0, 0.2, 0));
            cast(r, p, 0);
            for (int i = 0; i < 3; i++) r.check(lost(m[i]) > 0, "creature " + (i + 1) + " on the line");
            r.equal(0F, lost(m[3]), "one beside the line");
            r.equal(20F, p.getHealth(), "the caster");
        });
    }

    /** A burst reaches whom its middle sees, not who stands behind a wall at the same distance. */
    private static void burstWall(final Row r) {
        final ServerPlayer p = r.player("burstwall").player;
        final Mob[] m = new Mob[3];
        r.then(5, () -> {
            give(r, p, data("s3"));
            m[0] = mob(r, EntityType.PIG, 0, 6);
            m[1] = mob(r, EntityType.PIG, 2, 6);
            m[2] = mob(r, EntityType.PIG, -2, 6);
            for (int z = 4; z <= 8; z++) for (int y = 1; y <= 4; y++) r.level.setBlockAndUpdate(r.floor.offset(-1, y, z), Blocks.STONE.defaultBlockState());
        }).then(2, () -> {
            lookAt(p, m[0]);
            cast(r, p, 0);
            r.equal(7F, lost(m[0]), "the one aimed at");
            r.equal(7F, lost(m[1]), "one beside it");
            r.equal(0F, lost(m[2]), "one behind the wall");
        });
    }

    /** The game's window: a sword on the tick after a spell lands whole, where after a sword a second one is cut. */
    private static void swordAfterSpell(final Row r) {
        final ServerPlayer p = r.player("sword").player;
        final Mob[] m = new Mob[1];
        final float[] was = new float[1];
        r.then(5, () -> {
            give(r, p, data("s3"));
            m[0] = mob(r, EntityType.RAVAGER, 0, 5);
        }).then(2, () -> {
            lookAt(p, m[0]);
            cast(r, p, 0);
        }).then(1, () -> {
            was[0] = m[0].getHealth();
            m[0].hurt(r.level.damageSources().playerAttack(p), 6);
            r.equal(6F, was[0] - m[0].getHealth(), "a sword right after a spell");
        }).then(1, () -> {
            was[0] = m[0].getHealth();
            m[0].hurt(r.level.damageSources().playerAttack(p), 6);
            r.equal(0F, was[0] - m[0].getHealth(), "a sword right after a sword: the game's own window");
            lookAt(p, m[0]);
        });
    }

    private static void weaponHit(final Row r) {
        final ServerPlayer p = r.player("weapon").player;
        final Mob[] m = new Mob[2];
        r.then(5, () -> {
            m[0] = mob(r, EntityType.IRON_GOLEM, 0, 3);
            m[1] = mob(r, EntityType.PIG, 3, 3);
        }).then(2, () -> {
            m[0].hurt(r.level.damageSources().playerAttack(p), 6);
            r.equal(3F, lost(m[0]), "6 on the golem's Physical 50");
            r.equal(3, world(r).battle().breaks().fill(m[0].getUUID()), "its meter");
            m[1].hurt(r.level.damageSources().playerAttack(p), 1.5F);
            r.equal(1.5F, lost(m[1]), "a hit on no resistance keeps its fraction");
            m[1].invulnerableTime = 0;
            m[1].hurt(r.level.damageSources().mobAttack(m[0]), 2);
            r.equal(2, world(r).battle().breaks().fill(m[1].getUUID()), "a mob's blow fills nothing: the player's 1.5 alone");
            final var fake = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(r.level);
            m[0].invulnerableTime = 0;
            final float before = m[0].getHealth();
            m[0].hurt(r.level.damageSources().playerAttack(fake), 6);
            r.equal(6F, before - m[0].getHealth(), "a machine's stand-in meets no resistance");
        });
    }

    private static void weaponArrow(final Row r) {
        final ServerPlayer p = r.player("arrow").player;
        final Mob[] m = new Mob[1];
        r.then(5, () -> m[0] = mob(r, EntityType.IRON_GOLEM, 0, 5)).then(2, () -> {
            final Arrow a = r.keep(new Arrow(r.level, p, new ItemStack(Items.ARROW), new ItemStack(Items.BOW)));
            m[0].hurt(r.level.damageSources().arrow(a, p), 8);
            r.equal(4F, lost(m[0]), "a player's arrow meets Physical 50");
            r.equal(4, world(r).battle().breaks().fill(m[0].getUUID()), "and fills the meter");
        });
    }

    private static void weaponNot(final Row r) {
        final ServerPlayer p = r.player("thorns").player;
        final Mob[] m = new Mob[1];
        r.then(5, () -> m[0] = mob(r, EntityType.IRON_GOLEM, 0, 5)).then(2, () -> {
            m[0].hurt(r.level.damageSources().thorns(p), 4);
            m[0].invulnerableTime = 0;
            final Arrow shot = r.keep(new Arrow(r.level, p, new ItemStack(Items.ARROW), new ItemStack(Items.BOW)));
            m[0].hurt(r.level.damageSources().indirectMagic(shot, p), 4);
            r.equal(8F, lost(m[0]), "thorns and a thrown potion land whole");
            r.equal(0, world(r).battle().breaks().fill(m[0].getUUID()), "and fill nothing");
        });
    }

    /** A sword breaks it; then the broken resistance: 6 lands 5 at Physical 25. */
    private static void breakSword(final Row r) {
        final ServerPlayer p = r.player("breaksword").player;
        final Mob[] m = new Mob[1];
        r.then(5, () -> {
            m[0] = mob(r, EntityType.IRON_GOLEM, 0, 3);
            m[0].getAttribute(Attributes.MAX_HEALTH).setBaseValue(60);
            m[0].setHealth(60);
        }).then(2, () -> {
            for (int i = 0; i < 5; i++) {
                r.check(!world(r).battle().breaks().broken(m[0].getUUID(), r.level.getGameTime()), "broken after " + i + " hits of 3 on a meter of 15");
                m[0].invulnerableTime = 0;
                m[0].hurt(r.level.damageSources().playerAttack(p), 6);
            }
            r.check(world(r).battle().breaks().broken(m[0].getUUID(), r.level.getGameTime()), "not broken by the fifth");
            m[0].invulnerableTime = 0;
            m[0].hurt(r.level.damageSources().playerAttack(p), 6);
            r.equal(20F, lost(m[0]), "five of 3 and one of 5");
        });
    }

    private static void breakEffect(final Row r) {
        final ServerPlayer p = r.player("effect").player;
        final Mob[] m = new Mob[1];
        r.then(5, () -> {
            give(r, p, data("s3").withEnchantment(Optional.of(slice("n1"))));
            m[0] = mob(r, EntityType.SILVERFISH, 0, 5);
            m[0].getAttribute(Attributes.MAX_HEALTH).setBaseValue(28);
            m[0].setHealth(28);
        }).then(2, () -> {
            lookAt(p, m[0]);
            cast(r, p, 0);
            r.equal(7F, lost(m[0]), "the hit that breaks it");
        }).then(3, () -> r.equal(12F, lost(m[0]), "and the enchantment's 6 Arcane, 5 against 50 halved by the break"))
                .then(40, () -> {
                    r.staves.of(p.getUUID()).restore(slice("s3"), 5, true, 0);
                    lookAt(p, m[0]);
                    cast(r, p, 0);
                }).then(3, () -> r.equal(19F, lost(m[0]), "the effect does not fire twice in one break"));
    }

    /** A creature that cannot be hurt by the game's word: nothing dealt, nothing on its meter (the author, 158 A). */
    private static void refused(final Row r) {
        final ServerPlayer p = r.player("refused").player;
        final Mob[] m = new Mob[1];
        final Consumer<net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent> no = e -> { if (e.getEntity() == m[0]) e.setCanceled(true); };
        r.then(5, () -> {
            give(r, p, data("s3"));
            m[0] = mob(r, EntityType.SILVERFISH, 0, 5);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent.class, no);
        }).then(2, () -> {
            try {
                lookAt(p, m[0]);
                cast(r, p, 0);
                r.equal(0F, lost(m[0]), "lost by a refuser");
                r.equal(0, world(r).battle().breaks().fill(m[0].getUUID()), "its meter");
            } finally {
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(no);
            }
        });
    }

    static List<Event> heard(final Row r, final Model.EventKind... kinds) {
        final List<Event> out = new ArrayList<>();
        final List<Model.EventKind> wanted = List.of(kinds);
        world(r).battle().onEvent(e -> { if (wanted.contains(e.kind())) out.add(e); });
        return out;
    }

    private static void healGame(final Row r) {
        final Mob[] m = new Mob[1];
        final List<Event> heals = heard(r, Model.EventKind.HEALED);
        r.then(5, () -> m[0] = mob(r, EntityType.PIG, 0, 5)).then(2, () -> {
            m[0].heal(4);
            r.equal(0L, heals.stream().filter(e -> e.target().filter(m[0].getUUID()::equals).isPresent()).count(), "a heal of nothing");
            m[0].setHealth(8);
            m[0].heal(4);
            final List<Event> of = heals.stream().filter(e -> e.target().filter(m[0].getUUID()::equals).isPresent()).toList();
            r.equal(1, of.size(), "heals told");
            r.equal(2.0, of.get(0).fields().dealt(), "what was really restored");
        });
    }

    private static void deathGame(final Row r) {
        final ServerPlayer p = r.player("deaths").player;
        final Mob[] m = new Mob[2];
        final List<Event> deaths = heard(r, Model.EventKind.DIED, Model.EventKind.KILL);
        r.then(5, () -> {
            give(r, p, data("s3"));
            m[0] = mob(r, EntityType.PIG, 0, 5);
            m[1] = mob(r, EntityType.PIG, 8, -8);
            m[0].setHealth(1);
        }).then(2, () -> {
            m[1].hurt(r.level.damageSources().fall(), 100);
            lookAt(p, m[0]);
            cast(r, p, 0);
            r.equal(List.of(Model.EventKind.DIED), deaths.stream().filter(e -> e.target().filter(m[1].getUUID()::equals).isPresent()).map(Event::kind).toList(), "a fall");
            r.equal(List.of(Model.EventKind.KILL, Model.EventKind.DIED), deaths.stream().filter(e -> e.target().filter(m[0].getUUID()::equals).isPresent()).map(Event::kind).toList(), "a spell");
        });
    }

    private static void chill(final Row r) {
        final ServerPlayer p = r.player("chill").player;
        final Mob[] m = new Mob[1];
        r.then(5, () -> {
            give(r, p, data("s3"));
            m[0] = mob(r, EntityType.RAVAGER, 0, 5);
        }).then(2, () -> {
            lookAt(p, m[0]);
            cast(r, p, 0);
            r.check(m[0].hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "chill slows nobody");
            r.equal(100, m[0].getEffect(MobEffects.MOVEMENT_SLOWDOWN).getDuration(), "for as long as it lasts");
        }).then(95, () -> r.check(m[0].hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "gone early"))
                .then(8, () -> r.check(!m[0].hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "stays after the status"));
    }

    /** Over ticks: a wolf after its prey does not leave its place while rooted, and goes on once it is over; a second root is
     *  refused while it is clear. */
    private static void root(final Row r) {
        final Mob[] m = new Mob[2];
        final Vec3[] at = new Vec3[1];
        r.then(5, () -> {
            m[0] = mob(r, EntityType.WOLF, -8, 0);
            m[1] = mob(r, EntityType.PIG, 10, 0);
            m[0].setNoAi(false);
        }).then(2, () -> {
            m[0].setTarget(m[1]);
            world(r).battle().lay(world(r).combatant(m[0]), slice("rooted"));
            at[0] = m[0].position();
        }).then(38, () -> {
            m[0].setTarget(m[1]);
            r.check(m[0].position().distanceTo(at[0]) < 0.3, "a rooted wolf went " + m[0].position().distanceTo(at[0]));
        }).then(30, () -> {
            r.check(m[0].position().distanceTo(at[0]) > 1.5, "free again it went " + m[0].position().distanceTo(at[0]));
            world(r).battle().lay(world(r).combatant(m[0]), slice("rooted"));
            r.check(world(r).battle().statuses().get(m[0].getUUID(), slice("rooted")).isEmpty(), "held again while clear of holds");
            r.check(m[0].getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.1, "its speed is still held");
        }).then(75, () -> {
            world(r).battle().lay(world(r).combatant(m[0]), slice("rooted"));
            r.check(world(r).battle().statuses().get(m[0].getUUID(), slice("rooted")).isPresent(), "not held though the clarity is over");
        });
    }

    /** The words a pack's rules have for the break and for a status: read from text, asked and run on a creature and a player. */
    private static void ruleWords(final Row r) {
        final ServerPlayer p = r.player("rulewords").player;
        final Mob[] m = new Mob[1];
        final RuleReader rules = HeddleApi.rules(r.level.registryAccess());
        final Condition broken = rules.condition(JsonParser.parseString("{\"type\":\"cantrip:broken\"}")).getOrThrow();
        final Outcome hold = rules.outcome(JsonParser.parseString("{\"type\":\"cantrip:give_status\",\"status\":\"" + slice("rooted") + "\"}")).getOrThrow();
        r.check(rules.outcome(JsonParser.parseString("{\"type\":\"cantrip:give_status\"}")).isError(), "a status with no name is read");
        r.check(rules.condition(JsonParser.parseString("{\"type\":\"cantrip:broken\",\"by\":1}")).isError(), "a setting it has not is read");
        r.then(5, () -> {
            m[0] = mob(r, EntityType.IRON_GOLEM, 0, 3);
            m[0].getAttribute(Attributes.MAX_HEALTH).setBaseValue(60);
            m[0].setHealth(60);
        }).then(2, () -> {
            r.check(!broken.test(RuleContext.of(r.level).build()).passed(), "nobody is broken");
            r.check(!broken.test(on(r, m[0])).passed(), "it is broken before a hit");
            for (int i = 0; i < 5; i++) {
                m[0].invulnerableTime = 0;
                m[0].hurt(r.level.damageSources().playerAttack(p), 6);
            }
            r.check(broken.test(on(r, m[0])).passed(), "it is not broken by the fifth hit");
            r.check(!broken.test(on(r, p)).passed(), "a player is broken");
            hold.apply(on(r, m[0]), Outputs.builder().build());
            hold.apply(on(r, p), Outputs.builder().build());
            r.check(m[0].getAttributeValue(Attributes.MOVEMENT_SPEED) == 0, "the creature is not held");
            r.check(p.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0, "the player is not held");
        }).then(45, () -> {
            r.check(p.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0, "the hold does not end by its own time");
            hold.apply(on(r, p), Outputs.builder().build());
            r.check(p.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0, "held again while clear of holds");
        }).then(60, () -> r.check(!broken.test(on(r, m[0])).passed(), "it is broken past its window"));
    }

    private static RuleContext on(final Row r, final LivingEntity e) {
        return RuleContext.of(r.level).position(e.blockPosition()).entity(e).build();
    }

    /** Two fights at the same coordinates: a death in one is not near anyone in the other. */
    private static void twoLevels(final Row r) {
        final ServerLevel nether = r.level.getServer().getLevel(Level.NETHER);
        final Mob[] m = new Mob[2];
        final List<Event> here = heard(r, Model.EventKind.DIED);
        final List<Event> there = new ArrayList<>();
        Cantrip.worlds().at(nether).battle().onEvent(e -> { if (e.kind() == Model.EventKind.DIED) there.add(e); });
        r.then(5, () -> {
            nether.setChunkForced(r.floor.getX() >> 4, r.floor.getZ() >> 4, true);
            m[0] = mob(r, EntityType.PIG, 0, 0);
        }).untilTicking(nether, r.floor).then(1, () -> {
            m[1] = mob(r, nether, EntityType.PIG, 0, 0);
            m[1].setNoGravity(true);
        }).then(5, () -> {
            final World n = Cantrip.worlds().at(nether);
            r.equal(1, world(r).combatants(m[0].position(), 2).size(), "creatures within 2 blocks here");
            r.equal(1, n.combatants(m[0].position(), 2).size(), "and there");
            m[0].hurt(r.level.damageSources().genericKill(), 1000);
            r.equal(1L, here.stream().filter(e -> e.target().filter(m[0].getUUID()::equals).isPresent()).count(), "told where it died");
            r.equal(0, there.size(), "told in the other level");
            nether.setChunkForced(r.floor.getX() >> 4, r.floor.getZ() >> 4, false);
        });
    }

    /** Charges come back on the player's own clock, before any cast in this session, and not in a fight. */
    private static void recharge(final Row r) {
        final ServerPlayer p = r.player("recharge").player;
        r.then(5, () -> {
            give(r, p, data("s1"));
            for (int i = 0; i < 4; i++) r.staves.of(p.getUUID()).spend(slice("s1"), 0, Optional.empty(), false, 0);
        }).then(85, () -> r.equal(2, spent(p), "after two times 40 ticks"))
                .then(1, () -> r.staves.tempo(p.getUUID()).pushCombat(dev.acemagex.heddle.api.HeddleApi.activities().clock(p), 100))
                .then(90, () -> r.equal(2, spent(p), "in a fight"));
    }

    /** Ground is found at any height, below 0 too: the pack's test world stands at -61. */
    private static void groundDeep(final Row r) {
        r.then(1, () -> {
            for (final int y : new int[] {-40, -1, 0, 60}) {
                final var at = r.floor.atY(y);
                r.level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
                for (int k = 1; k <= 3; k++) r.level.setBlockAndUpdate(at.above(k), Blocks.AIR.defaultBlockState());
                final Vec3 above = Vec3.atBottomCenterOf(at).add(0, 3, 0);
                r.equal(Optional.of(new Vec3(above.x, y + 1, above.z)), dev.acemagex.cantrip.world.Aim.ground(r.level, above), "the ground at " + y);
                r.level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            }
        });
    }

    /** An arrow that lands after its shooter has changed level: they are in combat by their own clock, for as long as anyone. */
    private static void shotFromAfar(final Row r) {
        final ServerPlayer p = r.player("afar").player;
        final Mob[] m = new Mob[1];
        r.then(5, () -> m[0] = mob(r, EntityType.IRON_GOLEM, 0, 5)).then(2, () -> {
            final ServerLevel nether = r.level.getServer().getLevel(Level.NETHER);
            nether.setBlockAndUpdate(r.floor, Blocks.STONE.defaultBlockState());
            final Arrow a = r.keep(new Arrow(r.level, p, new ItemStack(Items.ARROW), new ItemStack(Items.BOW)));
            p.teleportTo(nether, r.floor.getX() + 0.5, r.floor.getY() + 1, r.floor.getZ() + 0.5, 0, 0);
            r.check(p.serverLevel() == nether, "they did not go");
            m[0].hurt(r.level.damageSources().arrow(a, p), 8);
            r.check(lost(m[0]) > 0, "the arrow did nothing");
            final long left = r.staves.tempo(p.getUUID()).combatUntil() - dev.acemagex.heddle.api.HeddleApi.activities().clock(p);
            r.check(left > 0 && left <= dev.acemagex.cantrip.CantripConfig.current().combatLinger(), "in combat for " + left + " more ticks");
        });
    }

    /** One whose joining another mod refuses is let go. */
    private static void joinRefused(final Row r) {
        final Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> no = e -> { if (e.getEntity().getTags().contains("cantrip_refused")) e.setCanceled(true); };
        final List<java.lang.ref.WeakReference<Mob>> refs = new ArrayList<>();
        r.then(1, () -> {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, false, net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class, no);
            for (int i = 0; i < 20; i++) {
                final Mob m = EntityType.PIG.create(r.level);
                m.addTag("cantrip_refused");
                m.moveTo(r.floor.getX(), r.floor.getY() + 1, r.floor.getZ(), 0, 0);
                r.check(!r.level.addFreshEntity(m), "it was let in, so nothing is tested");
                refs.add(new java.lang.ref.WeakReference<>(m));
            }
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(no);
        }).then(5, System::gc).then(5, System::gc).then(5, () -> r.check(refs.stream().filter(x -> x.get() != null).count() <= 2,
                refs.stream().filter(x -> x.get() != null).count() + " of 20 refused creatures are still held"));
    }

    /** A file that names a tag in a predicate of its own is read at the server's first start, and the tag is known where it is
     *  asked for. It runs before every row that reloads, since a reload reads the file again with every tag there, and after
     *  rule-words, whose fault (a rule gives no status) it would catch too. */
    private static void inlineTag(final Row r) {
        final ResourceLocation tagged = slice("cantrip_rows:tagged");
        final Mob[] m = new Mob[2];
        r.check(Cantrip.definitions().statuses().containsKey(tagged), "the file was refused");
        r.then(5, () -> {
            m[0] = mob(r, EntityType.ZOMBIE, 0, 3);
            m[1] = mob(r, EntityType.COW, 3, 0);
        }).then(2, () -> {
            for (final Mob x : m) world(r).battle().give(world(r).combatant(x), tagged, Optional.empty());
        }).then(3, () -> {
            r.check(world(r).battle().statuses().get(m[0].getUUID(), slice("honed")).isPresent(), "one in the tag is not found in it");
            r.check(world(r).battle().statuses().get(m[1].getUUID(), slice("honed")).isEmpty(), "one outside the tag is found in it");
        });
    }

    /** A reload's files reach every level's battle. */
    private static void reload(final Row r) {
        final Object[] was = new Object[1];
        final java.util.concurrent.CompletableFuture<?>[] done = new java.util.concurrent.CompletableFuture<?>[1];
        r.then(1, () -> {
            was[0] = world(r).battle().definitions();
            r.check(was[0] == Cantrip.definitions(), "the battle began with other files");
            done[0] = r.level.getServer().reloadResources(r.level.getServer().getPackRepository().getSelectedIds());
        }).then(200, () -> {
            r.check(done[0].isDone(), "the reload is not over after ten seconds");
            r.check(Cantrip.definitions() != was[0], "nothing was read again");
            r.check(world(r).battle().definitions() == Cantrip.definitions(), "the battle still has the old files");
        });
    }

    /** A whole night gives back what the profile's rest says; getting up early, or being woken, gives nothing. */
    private static void rest(final Row r) {
        final ServerPlayer p = r.player("rest").player;
        r.then(5, () -> {
            give(r, p, data("s4"));
            for (int i = 0; i < 3; i++) r.staves.of(p.getUUID()).spend(slice("s4"), 0, Optional.empty(), false, 0);
            p.stopSleepInBed(true, false);
            p.stopSleepInBed(false, true);
            r.equal(3, r.staves.of(p.getUUID()).state(slice("s4")).spent(), "spent after a night cut short");
            p.stopSleepInBed(false, false);
            r.equal(0, StaffRows.on(p.getItemInHand(InteractionHand.MAIN_HAND)).charges().spells().get(slice("s4")).spent(), "spent after a whole night");
        });
    }

    private static int spent(final ServerPlayer p) {
        final StaffData d = StaffRows.on(p.getItemInHand(InteractionHand.MAIN_HAND));
        return d.charges().spells().get(slice("s1")).spent();
    }

    private static void spared(final Row r) {
        final ServerPlayer p = r.player("spared").player;
        final LivingEntity[] e = new LivingEntity[2];
        r.then(5, () -> {
            give(r, p, data("s3"));
            e[0] = mob(r, EntityType.PIG, 0, 5);
            e[0].setInvulnerable(true);
            e[1] = r.keep(EntityType.ARMOR_STAND.create(r.level));
            e[1].moveTo(r.floor.getX() + 1.5, r.floor.getY() + 1, r.floor.getZ() + 5.5);
            r.level.addFreshEntity(e[1]);
        }).then(2, () -> {
            lookAt(p, e[0]);
            cast(r, p, 0);
            r.equal(0F, lost(e[0]), "an invulnerable pig");
            r.equal(0F, lost(e[1]), "an armour stand");
            r.equal(1, world(r).combatants(e[0].position(), 1.2).size(), "an armour stand is no creature");
        });
    }
}
