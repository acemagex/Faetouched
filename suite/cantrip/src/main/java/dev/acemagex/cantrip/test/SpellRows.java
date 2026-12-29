package dev.acemagex.cantrip.test;

import static dev.acemagex.cantrip.test.StaffRows.data;
import static dev.acemagex.cantrip.test.StaffRows.give;
import static dev.acemagex.cantrip.test.StaffRows.slice;
import static dev.acemagex.cantrip.test.WorldRows.cast;
import static dev.acemagex.cantrip.test.WorldRows.heard;
import static dev.acemagex.cantrip.test.WorldRows.look;
import static dev.acemagex.cantrip.test.WorldRows.lookAt;
import static dev.acemagex.cantrip.test.WorldRows.mob;
import static dev.acemagex.cantrip.test.WorldRows.world;

import dev.acemagex.cantrip.engine.Arena;
import dev.acemagex.cantrip.engine.Battle;
import dev.acemagex.cantrip.engine.CastRecord;
import dev.acemagex.cantrip.engine.Event;
import dev.acemagex.cantrip.engine.Model;
import dev.acemagex.cantrip.test.Rows.Row;
import dev.acemagex.cantrip.world.CantripEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What flies, stays and fights (the sketch of 0.4.0, slice 5): the bolt, the pool, the zone, the summon and the blink. */
final class SpellRows {

    private SpellRows() {
    }

    static void add(final Map<String, Consumer<Row>> rows) {
        rows.put("bolt", SpellRows::bolt);
        rows.put("bolt-wall", SpellRows::boltWall);
        rows.put("tiny-caster", SpellRows::tinyCaster);
        rows.put("bolt-three", SpellRows::boltThree);
        rows.put("bolt-pierce", SpellRows::boltPierce);
        rows.put("bolt-dodged", SpellRows::boltDodged);
        rows.put("bolt-passes", SpellRows::passes);
        rows.put("pool-pulses", SpellRows::pool);
        rows.put("pool-on-ground", SpellRows::poolOnGround);
        rows.put("zone-in-air", SpellRows::zoneInAir);
        rows.put("area-laid", SpellRows::laid);
        rows.put("blink-fits", SpellRows::blink);
        rows.put("summon-fights", SpellRows::summonFights);
        rows.put("summon-cap", SpellRows::summonCap);
        rows.put("summon-owner-gone", SpellRows::summonOwnerGone);
        rows.put("summon-from-save", SpellRows::summonFromSave);
        rows.put("summon-stays-itself", SpellRows::summonStaysItself);
        rows.put("bearer-away", SpellRows::bearerAway);
    }

    private static float lost(final LivingEntity e) {
        return e.getMaxHealth() - e.getHealth();
    }

    private static List<? extends Entity> near(final Row r, final EntityType<?> type) {
        return r.level.getEntities(type, new AABB(r.floor).inflate(40), e -> e.isAlive());
    }

    private static void wall(final Row r, final int z, final boolean there) {
        for (int x = -3; x <= 3; x++) for (int y = 1; y <= 4; y++) r.level.setBlockAndUpdate(r.floor.offset(x, y, z), (there ? Blocks.STONE : Blocks.AIR).defaultBlockState());
    }

    /** It takes its first step in the tick of the cast, arrives by its speed, and hits once. */
    private static void bolt(final Row r) {
        final ServerPlayer p = r.player("bolt").player;
        final Mob[] m = new Mob[1];
        r.then(5, () -> {
            give(r, p, data("s1"));
            m[0] = mob(r, EntityType.RAVAGER, 0, 10);
        }).then(2, () -> {
            lookAt(p, m[0]);
            cast(r, p, 0);
            final List<? extends Entity> b = near(r, CantripEntities.BOLT.get());
            r.equal(1, b.size(), "bolts");
            final double gone = b.get(0).position().distanceTo(p.getEyePosition());
            r.check(Math.abs(gone - 1.5) < 0.01, "its first step, of 1.5 blocks, went " + gone);
            r.equal(0F, lost(m[0]), "before it arrives");
        }).then(10, () -> {
            r.equal(6F, lost(m[0]), "6 Fire on the ravager");
            r.equal(0, near(r, CantripEntities.BOLT.get()).size(), "bolts after the hit");
        });
    }

    /** The same bolt from a tiny caster comes to nothing; a summon called before they shrank fights on, and no other is called. */
    private static void tinyCaster(final Row r) {
        final ServerPlayer p = r.player("tinycaster").player;
        final Mob[] m = new Mob[1];
        final float[] was = new float[1];
        r.then(5, () -> {
            give(r, p, data("s5", "s1"));
            m[0] = mob(r, EntityType.RAVAGER, 0, 7);
        }).then(2, () -> {
            look(p, Vec3.atBottomCenterOf(r.floor.offset(3, 1, 3)));
            cast(r, p, 0);
            r.equal(1, summons(r).size(), "summons");
            if (summons(r).get(0) instanceof Mob called) called.setNoAi(true);
            p.getAttribute(Attributes.SCALE).setBaseValue(0.0625);
        }).then(12, () -> {
            lookAt(p, m[0]);
            cast(r, p, 1);
        }).then(15, () -> {
            r.equal(0F, lost(m[0]), "health lost to a tiny caster's bolt");
            r.check(m[0].getLastHurtByMob() == null && m[0].getRemainingFireTicks() <= 0, "the bolt came to something");
            r.staves.of(p.getUUID()).restore(slice("s5"), 3, true, 0);
            r.equal(Battle.CastResult.TOO_SMALL, world(r).battle().cast(world(r).combatant(p), 0), "a summon asked for while tiny");
            r.equal(1, summons(r).size(), "summons");
            world(r).battle().minionHit(summons(r).get(0).getUUID(), m[0].getUUID());
            was[0] = lost(m[0]);
            r.check(was[0] > 0, "the blow of a summon called before does nothing");
            p.getAttribute(Attributes.SCALE).setBaseValue(1);
        }).then(12, () -> {
            lookAt(p, m[0]);
            cast(r, p, 1);
        }).then(15, () -> r.check(lost(m[0]) > was[0], "at full size the same bolt hurts"));
    }

    private static void boltWall(final Row r) {
        final ServerPlayer p = r.player("boltwall").player;
        final Mob[] m = new Mob[1];
        r.then(5, () -> {
            give(r, p, data("s1"));
            m[0] = mob(r, EntityType.RAVAGER, 0, 8);
            wall(r, 4, true);
        }).then(2, () -> {
            lookAt(p, m[0]);
            cast(r, p, 0);
        }).then(15, () -> {
            r.equal(0F, lost(m[0]), "through a wall");
            r.equal(0, near(r, CantripEntities.BOLT.get()).size(), "bolts after the wall");
            wall(r, 4, false);
            lookAt(p, m[0]);
            cast(r, p, 0);
        }).then(15, () -> r.equal(6F, lost(m[0]), "the same shot with the wall gone"));
    }

    private static Arena.Delivery delivery(final Entity by, final int count, final double spread, final double range, final int pierce) {
        return new Arena.Delivery(Arena.Delivery.Kind.BOLT, by.getUUID(), Optional.empty(), Optional.empty(), range, 0, count, spread, 1.5, false, pierce, false, CastRecord.reactive(1, by.getUUID()), false, List.of(), Set.of());
    }

    /** A bolt and a line let go where a creature stands, as a free cast's are, reach the one they are meant for: they go through
     *  the one they pass, and meet it first where they pass nobody. */
    private static void passes(final Row r) {
        final ServerPlayer p = r.player(r.name).player;
        final Mob[] m = new Mob[2];
        final List<List<UUID>> bolts = new ArrayList<>();
        final List<List<UUID>> lines = new ArrayList<>();
        r.then(5, () -> {
            for (int i = 0; i < 2; i++) m[i] = mob(r, EntityType.IRON_GOLEM, 0, 4 + 4 * i);
        }).then(2, () -> {
            for (final Set<UUID> through : List.of(Set.of(m[0].getUUID()), Set.<UUID>of())) {
                world(r).arena().deliver(new Arena.Delivery(Arena.Delivery.Kind.LINE, p.getUUID(), Optional.of(m[0].position()), Optional.of(m[1].getUUID()), 12, 0.5, 1, 0, 0,
                        false, 0, false, CastRecord.reactive(1, p.getUUID()), false, List.of(), through), l -> lines.add(l.targets()));
                world(r).arena().deliver(new Arena.Delivery(Arena.Delivery.Kind.BOLT, p.getUUID(), Optional.of(m[0].position()), Optional.of(m[1].getUUID()), 12, 0, 1, 0, 1.5,
                        false, 0, false, CastRecord.reactive(1, p.getUUID()), false, List.of(), through), l -> bolts.add(l.targets()));
            }
            r.equal(List.of(List.of(m[1].getUUID()), List.of(m[0].getUUID(), m[1].getUUID())), lines, "a line's, passing the first and passing nobody");
        }).then(12, () -> r.equal(List.of(List.of(m[0].getUUID()), List.of(m[1].getUUID())), bolts, "a bolt's that passes nobody, then one's that passes the first"));
    }

    /** Three in a level fan: each its own instance, the middle one straight ahead; one that meets nothing lands at its range. */
    private static void boltThree(final Row r) {
        final ServerPlayer p = r.player("boltthree").player;
        final List<Arena.Landing> l = new ArrayList<>();
        r.then(5, () -> {
            look(p, p.getEyePosition().add(0, 0, 10));
            world(r).arena().deliver(delivery(p, 3, 20, 9, 0), l::add);
            r.equal(3, near(r, CantripEntities.BOLT.get()).size(), "bolts");
        }).then(15, () -> {
            r.equal(List.of(0, 1, 2), l.stream().map(Arena.Landing::instance).sorted().toList(), "instances landed, each once");
            for (final Arena.Landing x : l) {
                r.check(x.targets().isEmpty(), "met " + x.targets());
                final Vec3 way = x.point().subtract(p.getEyePosition());
                r.check(Math.abs(way.length() - 9) < 0.01 && Math.abs(way.y) < 0.01, "bolt " + x.instance() + " ended " + way + " away");
                final double turn = Math.toDegrees(Math.atan2(-way.x, way.z));
                r.check(Math.abs(Math.abs(turn) - 20 * Math.abs(x.instance() - 1)) < 0.5, "bolt " + x.instance() + " went off by " + turn + " degrees");
            }
            r.check(l.stream().map(x -> Math.round(x.point().x)).distinct().count() == 3, "two went the same way");
        });
    }

    private static void boltPierce(final Row r) {
        final ServerPlayer p = r.player("boltpierce").player;
        final Mob[] m = new Mob[3];
        final List<Arena.Landing> l = new ArrayList<>();
        r.then(5, () -> {
            for (int i = 0; i < 3; i++) m[i] = mob(r, EntityType.IRON_GOLEM, 0, 4 + 3 * i);
        }).then(2, () -> {
            look(p, p.getEyePosition().add(0, 0, 10));
            world(r).arena().deliver(delivery(p, 1, 0, 30, 1), l::add);
        }).then(20, () -> r.equal(List.of(List.of(m[0].getUUID()), List.of(m[1].getUUID())), l.stream().map(Arena.Landing::targets).toList(), "through one, into the next, and no further"));
    }

    /** Another mod's word on the impact (a dodge) stands: the bolt flies on and meets the next. */
    private static void boltDodged(final Row r) {
        final ServerPlayer p = r.player("boltdodged").player;
        final Mob[] m = new Mob[2];
        final Consumer<net.neoforged.neoforge.event.entity.ProjectileImpactEvent> dodge = e -> {
            if (e.getRayTraceResult() instanceof net.minecraft.world.phys.EntityHitResult h && h.getEntity() == m[0]) e.setCanceled(true);
        };
        r.then(5, () -> {
            give(r, p, data("s1"));
            m[0] = mob(r, EntityType.IRON_GOLEM, 0, 4);
            m[1] = mob(r, EntityType.RAVAGER, 0, 9);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.ProjectileImpactEvent.class, dodge);
        }).then(2, () -> {
            look(p, p.getEyePosition().add(0, 0, 10));
            cast(r, p, 0);
        }).then(12, () -> {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(dodge);
            r.equal(0F, lost(m[0]), "one that dodged");
            r.equal(6F, lost(m[1]), "the one behind it");
        });
    }

    /** 160 ticks of 20: eight pulses of 3 Poison, on who stands inside and nobody else; the ring goes with it. */
    private static void pool(final Row r) {
        final ServerPlayer p = r.player("pool").player;
        final Mob[] m = new Mob[2];
        r.then(5, () -> {
            give(r, p, data("s4"));
            m[0] = mob(r, EntityType.PIG, 0, 6);
            m[1] = mob(r, EntityType.PIG, 5, 6);
            for (final Mob x : m) {
                x.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
                x.setHealth(100);
            }
        }).then(2, () -> {
            lookAt(p, m[0]);
            cast(r, p, 0);
            final List<? extends Entity> z = near(r, CantripEntities.POOL.get());
            r.equal(1, z.size(), "rings");
            r.check(z.get(0).position().distanceTo(m[0].position()) < 0.2, "the ring lies " + z.get(0).position().distanceTo(m[0].position()) + " from who was aimed at");
            r.equal(0F, lost(m[0]), "before its first pulse");
        }).then(30, () -> r.equal(3F, lost(m[0]), "one pulse"))
                .then(140, () -> {
                    r.equal(24F, lost(m[0]), "eight pulses");
                    r.equal(0F, lost(m[1]), "one outside");
                    r.equal(0, near(r, CantripEntities.POOL.get()).size(), "rings after its end");
                });
    }

    /** A pig that hangs in the air, its feet so far above the floor. */
    private static Mob hung(final Row r, final double z, final double up) {
        final Mob m = mob(r, EntityType.PIG, 0, z);
        m.setNoGravity(true);
        m.moveTo(m.getX(), r.floor.getY() + 1 + up, m.getZ(), 180, 0);
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        m.setHealth(100);
        return m;
    }

    /** On the ground under who is aimed at, four blocks down at most; with none so near there is no pool, and nothing is spent.
     *  It reaches who stands there and who is as high as a jump, and nobody above that. */
    private static void poolOnGround(final Row r) {
        final StandIn s = r.player("poolground");
        final ServerPlayer p = s.player;
        final Mob[] m = new Mob[4];
        final Vec3 under = Vec3.atBottomCenterOf(r.floor.offset(0, 1, 6));
        r.then(5, () -> {
            give(r, p, data("s4"));
            m[0] = hung(r, 6, 4);
            m[1] = hung(r, 6, 1.5);
            m[2] = hung(r, 5, 0);
            m[3] = hung(r, 7, 1.25);
        }).then(2, () -> {
            lookAt(p, m[0]);
            cast(r, p, 0);
            final List<? extends Entity> z = near(r, CantripEntities.POOL.get());
            r.equal(1, z.size(), "pools");
            r.check(z.get(0).position().distanceTo(under) < 0.01, "the pool lies at " + z.get(0).position().subtract(under) + " from the ground under it");
            r.equal(0, near(r, CantripEntities.ZONE.get()).size(), "zones");
        }).then(30, () -> {
            r.equal(0F, lost(m[0]), "who hangs further up than it reaches");
            r.equal(0F, lost(m[1]), "who hangs in its radius, but higher than a jump");
            r.equal(3F, lost(m[2]), "who stands in it");
            r.equal(3F, lost(m[3]), "who is as high as a jump");
        }).then(50, () -> {
            m[0].moveTo(m[0].getX(), r.floor.getY() + 7, m[0].getZ(), 180, 0);
            lookAt(p, m[0]);
            r.staves.of(p.getUUID()).restore(slice("s4"), 4, true, 0);
            r.equal("NO_PLACE", s.press(1), "at one six blocks up");
            r.equal(0, r.staves.of(p.getUUID()).state(slice("s4")).spent(), "charges it cost");
            r.equal(Optional.of(under), world(r).arena().ground(under.add(0, 4, 0)), "the ground four blocks down, which what a trigger lays goes by");
            r.equal(Optional.empty(), world(r).arena().ground(under.add(0, 5, 0)), "and five");
        });
    }

    /** Where its caster looks, in the air too, and there it stays: it reaches who is up there, and nobody on the ground below. */
    private static void zoneInAir(final Row r) {
        final ServerPlayer p = r.player("zoneair").player;
        final Mob[] m = new Mob[2];
        final Vec3[] at = new Vec3[1];
        r.then(5, () -> {
            give(r, p, data("s9"));
            m[0] = hung(r, 6, 8);
            m[1] = hung(r, 6, 0);
        }).then(2, () -> {
            lookAt(p, m[0]);
            cast(r, p, 0);
            final List<? extends Entity> z = near(r, CantripEntities.ZONE.get());
            r.equal(1, z.size(), "zones");
            at[0] = z.get(0).position();
            r.check(at[0].distanceTo(m[0].getBoundingBox().getCenter()) < 0.2, "the zone lies " + at[0].distanceTo(m[0].getBoundingBox().getCenter()) + " from the middle of who was aimed at");
            r.equal(0, near(r, CantripEntities.POOL.get()).size(), "pools");
        }).then(30, () -> {
            r.equal(2F, lost(m[0]), "one pulse");
            r.equal(0F, lost(m[1]), "one on the ground below");
            m[0].moveTo(m[0].getX() + 8, m[0].getY(), m[0].getZ(), 180, 0);
        }).then(40, () -> {
            r.equal(2F, lost(m[0]), "after they left it");
            r.equal(List.of(at[0]), near(r, CantripEntities.ZONE.get()).stream().map(Entity::position).toList(), "where it lies then");
        }).then(40, () -> {
            r.equal(0, near(r, CantripEntities.ZONE.get()).size(), "zones after its end");
            r.staves.of(p.getUUID()).restore(slice("s9"), 4, true, 0);
            look(p, p.getEyePosition().add(0, 20, 0.1));
            cast(r, p, 0);
            final double off = near(r, CantripEntities.ZONE.get()).get(0).position().distanceTo(p.getEyePosition());
            r.check(Math.abs(off - 16) < 0.01, "at the empty sky it lies " + off + " away, where its range is 16");
        });
    }

    /** What another piece lays: a pool at the foot of the wall its bolt strikes, whichever way that faces, and under whom a line
     *  strikes, however far that runs on; a zone about whom a free cast is aimed at. And a line pushes from where it struck. */
    private static void laid(final Row r) {
        final ServerPlayer p = r.player("arealaid").player;
        final Mob[] m = new Mob[1];
        final Vec3 here = Vec3.atBottomCenterOf(r.floor.above());
        r.then(5, () -> {
            give(r, p, data("cantrip_rows:bolt_lays", "cantrip_rows:line_lays"));
            wall(r, 4, true);
            wall(r, -4, true);
        });
        for (final int side : new int[] {1, -1}) r.then(20, () -> {
            look(p, here.add(0, 2.5, 4 * side));
            cast(r, p, 0);
        }).then(8, () -> {
            final List<? extends Entity> z = near(r, CantripEntities.POOL.get());
            r.equal(1, z.size(), "pools of a bolt that struck a wall, " + side);
            r.check(z.get(0).position().distanceTo(here.add(0, 0, 3.4 * side)) < 0.01, "the pool lies " + z.get(0).position().subtract(here) + " from the caster, where the wall's foot is at " + 3.5 * side);
        });
        r.then(20, () -> {
            wall(r, 4, false);
            wall(r, -4, false);
            m[0] = hung(r, 5, 1.5);
        }).then(2, () -> {
            lookAt(p, m[0]);
            cast(r, p, 1);
            r.check(m[0].getDeltaMovement().z > 0.1, "a line of knockback 1 moves them by " + m[0].getDeltaMovement() + ", where away is z");
            final List<? extends Entity> z = near(r, CantripEntities.POOL.get());
            r.equal(1, z.size(), "pools of a line that runs on into the air");
            final Vec3 off = z.get(0).position().subtract(here);
            r.check(off.y == 0 && off.z > 4 && off.z < 5, "the pool lies " + off + " from the caster, where the one struck is at 5");
            final List<? extends Entity> air = near(r, CantripEntities.ZONE.get());
            r.equal(1, air.size(), "zones of a free cast");
            r.check(air.get(0).position().distanceTo(m[0].getBoundingBox().getCenter()) < 0.01, "the zone lies at " + air.get(0).position().subtract(here) + " from the caster");
        });
    }

    /** To the ground before a wall, never into it; and nowhere at all where there is no ground. */
    private static void blink(final Row r) {
        final ServerPlayer p = r.player("blink").player;
        final Vec3[] was = new Vec3[1];
        r.then(5, () -> {
            give(r, p, data("s6"));
            wall(r, 6, true);
        }).then(2, () -> {
            look(p, p.getEyePosition().add(0, 0, 10));
            cast(r, p, 0);
            r.check(p.getZ() > r.floor.getZ() + 4.5 && p.getZ() < r.floor.getZ() + 5.75, "before a wall at 6 they stand at " + (p.getZ() - r.floor.getZ()));
            r.equal((double) r.floor.getY() + 1, p.getY(), "their feet");
            r.check(r.level.noCollision(p), "they stand in something");
            was[0] = p.position();
            look(p, p.getEyePosition().add(0, 20, 0.1));
            r.equal(Optional.empty(), world(r).arena().move(p.getUUID(), 12), "up into the air, more than 4 above the ground");
            r.equal(was[0], p.position(), "and they stay");
        });
    }

    private static List<LivingEntity> summons(final Row r) {
        final List<LivingEntity> out = new ArrayList<>();
        for (final Entity e : r.level.getEntities((Entity) null, new AABB(r.floor).inflate(40), e -> e instanceof LivingEntity l && l.isAlive())) {
            if (world(r).battle().summoned(e.getUUID()).isPresent()) out.add((LivingEntity) e);
        }
        return out;
    }

    /** It goes for whom its owner struck; its blow is the spell's hit, of the spell's amount, and not the creature's own. */
    private static void summonFights(final Row r) {
        final ServerPlayer p = r.player("summon").player;
        final Mob[] m = new Mob[1];
        final List<Event> hits = heard(r, Model.EventKind.HIT);
        r.then(5, () -> {
            give(r, p, data("s5"));
            m[0] = mob(r, EntityType.RAVAGER, 0, 7);
        }).then(2, () -> {
            look(p, Vec3.atBottomCenterOf(r.floor.offset(3, 1, 3)));
            cast(r, p, 0);
            r.equal(1, summons(r).size(), "summons");
            r.equal(20F, summons(r).get(0).getMaxHealth(), "its health is the spell's");
            m[0].hurt(r.level.damageSources().playerAttack(p), 1);
        }).then(100, () -> {
            final List<Event> of = hits.stream().filter(e -> e.record().minion() && e.target().filter(m[0].getUUID()::equals).isPresent()).toList();
            r.check(!of.isEmpty(), "it never struck; it stands " + (summons(r).isEmpty() ? "nowhere" : "" + summons(r).get(0).distanceTo(m[0])) + " away");
            r.check(of.stream().allMatch(e -> e.fields().raw() == 4), "its blows were " + of.stream().map(e -> e.fields().raw()).toList());
            r.check(lost(m[0]) > 1, "nothing was lost of them");
            r.equal(20F, p.getHealth(), "its owner's health");
            final LivingEntity s = summons(r).get(0);
            final int[] items = {near(r, EntityType.ITEM).size()};
            s.hurt(r.level.damageSources().genericKill(), 1_000);
            r.equal(items[0], near(r, EntityType.ITEM).size(), "things it dropped");
            r.equal(0, summons(r).size(), "summons after its death");
        });
    }

    /** The setting's most for a player: the ninth is not made. */
    private static void summonCap(final Row r) {
        final ServerPlayer p = r.player("summoncap").player;
        r.then(5, () -> {
            give(r, p, data("s5"));
            look(p, Vec3.atBottomCenterOf(r.floor.offset(0, 1, 5)));
        });
        for (int i = 0; i < 8; i++) r.then(12, () -> {
            r.staves.of(p.getUUID()).restore(slice("s5"), 3, true, 0);
            cast(r, p, 0);
        });
        r.then(12, () -> {
            final StandIn s = r.players().get(0);
            r.staves.of(p.getUUID()).restore(slice("s5"), 3, true, 0);
            r.equal("TOO_MANY", s.press(1), "the ninth");
            r.equal(0, r.staves.of(p.getUUID()).state(slice("s5")).spent(), "charges it cost");
            r.equal(8, summons(r).size(), "summons after eight casts");
            r.check(!world(r).battle().mayStand(p.getUUID(), net.minecraft.resources.ResourceLocation.withDefaultNamespace("wolf"), java.util.OptionalInt.empty()), "a ninth may stand");
        });
    }

    private static void summonOwnerGone(final Row r) {
        final ServerPlayer p = r.player("owner").player;
        final List<Event> lost = heard(r, Model.EventKind.SUMMON_LOST);
        r.then(5, () -> {
            give(r, p, data("s5"));
            look(p, Vec3.atBottomCenterOf(r.floor.offset(0, 1, 5)));
            cast(r, p, 0);
            r.equal(1, summons(r).size(), "summons");
        }).then(3, () -> r.players().get(0).leave()).then(3, () -> {
            r.equal(0, summons(r).size(), "summons of one who left");
            r.equal(1L, lost.stream().filter(e -> e.record().caster().equals(p.getUUID())).count(), "told lost");
        });
    }

    /** One that would turn into another creature stays what it is, and one that would split when it dies does not: what came of it
     *  would be wild, and stay for good. Creatures nobody summoned do both. */
    private static void summonStaysItself(final Row r) {
        final ServerPlayer p = r.player("itself").player;
        final Slime[] wild = new Slime[1];
        r.then(5, () -> {
            give(r, p, data("cantrip_rows:zombie", "cantrip_rows:slime"));
            look(p, Vec3.atBottomCenterOf(r.floor.offset(0, 1, 5)));
            cast(r, p, 0);
        }).then(12, () -> {
            look(p, Vec3.atBottomCenterOf(r.floor.offset(5, 1, 0)));
            cast(r, p, 1);
            r.equal(1, near(r, EntityType.ZOMBIE).size(), "zombies summoned");
            r.equal(1, near(r, EntityType.SLIME).size(), "slimes summoned");
            turns((Zombie) near(r, EntityType.ZOMBIE).get(0));
            splits((Slime) near(r, EntityType.SLIME).get(0));
        }).then(30, () -> {
            r.equal(0, near(r, EntityType.DROWNED).size(), "what a summoned zombie turned into");
            r.equal(1, near(r, EntityType.ZOMBIE).size(), "the summoned zombie, still itself");
            r.equal(0, near(r, EntityType.SLIME).size(), "what a summoned slime split into");
            final Zombie z = mob(r, EntityType.ZOMBIE, 0, 8);
            z.setNoAi(false);
            turns(z);
            wild[0] = mob(r, EntityType.SLIME, 8, 0);
            splits(wild[0]);
        }).then(30, () -> {
            final List<? extends Entity> drowned = near(r, EntityType.DROWNED);
            final List<? extends Entity> slimes = near(r, EntityType.SLIME);
            drowned.forEach(r::keep);
            slimes.forEach(r::keep);
            r.equal(1, drowned.size(), "a control: what a wild zombie turned into");
            r.check(!slimes.isEmpty(), "a control: a wild slime does not split");
        });
    }

    /** As one that has stood in water long enough: it turns at its next tick. */
    private static void turns(final Zombie z) {
        final CompoundTag t = new CompoundTag();
        z.addAdditionalSaveData(t);
        t.putInt("DrownedConversionTime", 0);
        z.readAdditionalSaveData(t);
    }

    /** One of the size that splits, killed: it splits when its body goes, a second later. */
    private static void splits(final Slime s) {
        s.setSize(2, true);
        s.kill();
    }

    /** One that comes back from a save is known by no battle, and goes. */
    private static void summonFromSave(final Row r) {
        final ServerPlayer p = r.player("saved").player;
        final Entity[] e = new Entity[1];
        r.then(5, () -> {
            give(r, p, data("s5"));
            look(p, Vec3.atBottomCenterOf(r.floor.offset(0, 1, 5)));
            cast(r, p, 0);
            final CompoundTag saved = new CompoundTag();
            r.check(summons(r).get(0).saveAsPassenger(saved), "it would not be saved");
            saved.putUUID("UUID", new java.util.UUID(5, r.floor.getX()));
            e[0] = r.keep(EntityType.create(saved, r.level).orElseThrow());
            r.level.addFreshEntity(e[0]);
        }).then(3, () -> {
            r.check(e[0].isRemoved(), "the one from a save is still there");
            r.equal(1, summons(r).size(), "and the real one");
        });
    }

    /** A caster who has left their pool behind in another level: it goes on, and the tick with it. */
    private static void bearerAway(final Row r) {
        final ServerPlayer p = r.player("away").player;
        final Mob[] m = new Mob[1];
        r.then(5, () -> {
            give(r, p, data("s4+l6"));
            m[0] = mob(r, EntityType.RAVAGER, 0, 6);
        }).then(2, () -> {
            lookAt(p, m[0]);
            cast(r, p, 0);
        }).then(5, () -> {
            final var nether = r.level.getServer().getLevel(Level.NETHER);
            final BlockPos there = r.floor;
            nether.setBlockAndUpdate(there, Blocks.STONE.defaultBlockState());
            p.teleportTo(nether, there.getX() + 0.5, there.getY() + 1, there.getZ() + 0.5, 0, 0);
            r.check(p.serverLevel() == nether, "they did not go");
        }).then(60, () -> {
            r.check(lost(m[0]) >= 6, "the pool left behind did " + lost(m[0]));
            r.check(world(r).battle().instruments().nonFiniteCount() == 0, "a number went wrong");
        });
    }
}
