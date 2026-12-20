package dev.acemagex.cantrip.test;

import static dev.acemagex.cantrip.test.StaffRows.data;
import static dev.acemagex.cantrip.test.StaffRows.give;
import static dev.acemagex.cantrip.test.StaffRows.slice;
import static dev.acemagex.cantrip.test.WorldRows.world;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.engine.Kept;
import dev.acemagex.cantrip.test.Rows.Row;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** What a creature keeps when it leaves its level (the sketch of 0.4.0, section 8): over a real unloading, a hiding, a save
 *  before any battle knew it, a player's leaving and dying, and a restart of the server. */
final class KeptRows {

    private KeptRows() {
    }

    /** Where the one creature of the restart stands; its chunk is held loaded, which the level saves. */
    private static final BlockPos RESTART = new BlockPos(-4000, 200, 4000);
    private static final String RESTARTED = "cantrip_restart";

    static void add(final Map<String, Consumer<Row>> rows) {
        rows.put("kept-unload", KeptRows::unload);
        rows.put("kept-hidden", KeptRows::hidden);
        rows.put("kept-autosave", KeptRows::autosave);
        rows.put("kept-frozen", KeptRows::frozen);
        rows.put("kept-player", KeptRows::player);
        rows.put("kept-restart-before", KeptRows::before);
        rows.put("kept-restart-after", KeptRows::after);
    }

    private static Mob ravager(final ServerLevel level, final Vec3 at) {
        final Mob m = EntityType.RAVAGER.create(level);
        m.setPersistenceRequired();
        m.setNoAi(true);
        m.setNoGravity(true);
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        m.setHealth(100);
        m.moveTo(at.x, at.y, at.z, 0, 0);
        level.addFreshEntity(m);
        return m;
    }

    /** Broken, held and chilled for longer than a row lasts, two wards on it. */
    private static void mark(final Row r, final LivingEntity e) {
        final var by = dev.acemagex.cantrip.engine.CastRecord.reactive(1, e.getUUID());
        world(r).battle().takeUp(world(r).combatant(e), new Kept(Map.of(
                slice("rooted"), new Kept.Status(List.of(new Kept.Stack(OptionalInt.of(400), 0, by)), -1),
                slice("chill"), new Kept.Status(List.of(new Kept.Stack(OptionalInt.of(500), 0, by)), -1)),
                2, Optional.of(new Kept.Meter(0, 4, 0, 600, 0, 60, java.util.Set.of(new UUID(1, 2))))));
    }

    private static Kept state(final Row r, final LivingEntity e) {
        return world(r).battle().keep(e.getUUID()).orElseThrow(() -> new IllegalStateException("the battle has nothing of it"));
    }

    private static int left(final Kept k, final String status) {
        final Kept.Status s = k.statuses().get(slice(status));
        if (s == null) throw new IllegalStateException(status + " is gone: " + k.statuses().keySet());
        return s.stacks().get(0).left().orElseThrow();
    }

    /** The same state, its times no more than {@code ticks} on. */
    private static void same(final Row r, final Kept was, final Kept now, final int ticks) {
        r.equal(was.statuses().keySet(), now.statuses().keySet(), "its statuses");
        r.equal(was.wards(), now.wards(), "its wards");
        r.check(was.meter().isPresent() == now.meter().isPresent(), "its meter: was " + was.meter() + ", is " + now.meter());
        r.equal(was.meter().get().fired(), now.meter().get().fired(), "who has had their break effect");
        near(r, was.meter().get().broken(), now.meter().get().broken(), ticks, "broken for");
        for (final ResourceLocation st : was.statuses().keySet()) near(r, left(was, st.getPath()), left(now, st.getPath()), ticks, st + " left");
    }

    private static void near(final Row r, final int was, final int now, final int ticks, final String what) {
        r.check(now <= was && was - now <= ticks, what + ": was " + was + ", is " + now + ", with " + ticks + " ticks gone at most");
    }

    private static void unload(final Row r) {
        final BlockPos far = r.floor.offset(0, 0, 1600);
        final Entity[] e = new Entity[1];
        final Kept[] was = new Kept[1];
        final UUID[] id = new UUID[1];
        r.then(1, () -> r.level.setChunkForced(far.getX() >> 4, far.getZ() >> 4, true)).untilTicking(r.level, far).then(1, () -> {
            e[0] = r.keep(ravager(r.level, far.getCenter()));
            id[0] = e[0].getUUID();
        }).then(3, () -> {
            mark(r, (LivingEntity) e[0]);
            was[0] = state(r, (LivingEntity) e[0]);
            r.level.setChunkForced(far.getX() >> 4, far.getZ() >> 4, false);
        }).then(100, () -> {
            r.check(r.level.getEntity(id[0]) == null && e[0].isRemoved(), "its chunk is still loaded, so nothing is tested");
            r.check(world(r).battle().keep(id[0]).isEmpty(), "the battle still has something of it");
            r.level.setChunkForced(far.getX() >> 4, far.getZ() >> 4, true);
        }).until(() -> r.level.getEntity(id[0]) != null, "it did not come back").then(3, () -> {
            final Entity back = r.level.getEntity(id[0]);
            r.check(back instanceof LivingEntity && back != e[0], "it did not come back");
            r.keep(back);
            final LivingEntity l = (LivingEntity) back;
            same(r, was[0], state(r, l), 8);                                              // the steps' own ticks, none of the time away
            r.equal(0.0, l.getAttributeValue(Attributes.MOVEMENT_SPEED), "its speed while still rooted");
            r.level.setChunkForced(far.getX() >> 4, far.getZ() >> 4, false);
        });
    }

    /** Let go and wanted again before it was stored: the same creature is shown again, and no event says so. */
    private static void hidden(final Row r) {
        final BlockPos far = r.floor.offset(0, 0, 1600);
        final LivingEntity[] e = new LivingEntity[1];
        final Entity[] other = new Entity[1];
        final Kept[] was = new Kept[1];
        final String[] seen = {"it stayed, so nothing is tested"};
        // Chunks are let go early in a tick and their creatures stored at its end: another creature's tick lies between.
        final Consumer<EntityTickEvent.Pre> between = t -> {
            if (t.getEntity() != other[0] || r.level.getEntity(e[0].getUUID()) != null || !seen[0].startsWith("it stayed")) return;
            seen[0] = e[0].isRemoved() ? "stored, so this is the other row" : world(r).battle().keep(e[0].getUUID()).isPresent() ? "still in the battle" : "hidden";
            r.level.setChunkForced(far.getX() >> 4, far.getZ() >> 4, true);
            // The chunk comes back through its worker threads: waited for here, or the tick would end and store it.
            final long from = System.nanoTime();
            while (r.level.getEntity(e[0].getUUID()) == null && System.nanoTime() - from < 10_000_000_000L) {
                if (!r.level.getChunkSource().pollTask()) java.util.concurrent.locks.LockSupport.parkNanos(1_000_000);
            }
            if (r.level.getEntity(e[0].getUUID()) == null) seen[0] = "hidden, and not shown after " + (System.nanoTime() - from) / 1_000_000 + " ms";
        };
        r.then(1, () -> r.level.setChunkForced(far.getX() >> 4, far.getZ() >> 4, true)).untilTicking(r.level, far).then(1, () -> e[0] = r.keep(ravager(r.level, far.getCenter()))).then(3, () -> {
            mark(r, e[0]);
            was[0] = state(r, e[0]);
            r.keep(other[0] = WorldRows.mob(r, EntityType.PIG, 0, 0));
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(EntityTickEvent.Pre.class, between);
            r.level.setChunkForced(far.getX() >> 4, far.getZ() >> 4, false);
        }).then(20, () -> {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(between);
            r.level.setChunkForced(far.getX() >> 4, far.getZ() >> 4, false);
            r.equal("hidden", seen[0], "what became of it");
            r.check(r.level.getEntity(e[0].getUUID()) == e[0], "it was not shown again as itself");
            same(r, was[0], state(r, e[0]), 21);
        });
    }

    /** Saved between its joining and its being taken up, and again after. */
    private static void autosave(final Row r) {
        final LivingEntity[] e = new LivingEntity[2];
        final Kept[] was = new Kept[1];
        r.then(2, () -> e[0] = r.keep(ravager(r.level, r.floor.getCenter().add(0, 1, 5)))).then(2, () -> {
            mark(r, e[0]);
            was[0] = state(r, e[0]);
            final CompoundTag saved = new CompoundTag();
            r.check(e[0].saveAsPassenger(saved), "it would not be saved");
            e[0].discard();
            e[1] = (LivingEntity) r.keep(EntityType.create(saved, r.level).orElseThrow());
            r.level.addFreshEntity(e[1]);
            same(r, was[0], read(e[1]), 0);                                               // joined, and no battle has it yet
        }).then(3, () -> {
            same(r, was[0], state(r, e[1]), 4);
            same(r, was[0], read(e[1]), 4);
            r.equal(0.0, e[1].getAttributeValue(Attributes.MOVEMENT_SPEED), "its speed while still rooted");
        });
    }

    /** Come while time is frozen, when no level takes anyone up: a spell still lands on it, and a save still has that. */
    private static void frozen(final Row r) {
        final LivingEntity[] e = new LivingEntity[1];
        r.then(2, () -> r.level.getServer().tickRateManager().setFrozen(true)).then(2, () -> {
            try {
                e[0] = r.keep(ravager(r.level, r.floor.getCenter().add(0, 1, 5)));
            } catch (final RuntimeException x) {
                r.level.getServer().tickRateManager().setFrozen(false);                          // the rows after this one run unfrozen
                throw x;
            }
        }).then(2, () -> {
            try {
                r.check(r.level.getEntity(e[0].getUUID()) == e[0], "the level does not find it, so nothing is tested");
                r.check(world(r).battle().lay(world(r).combatant(e[0]), slice("chill")), "could not be chilled");
                r.equal(state(r, e[0]).statuses().keySet(), read(e[0]).statuses().keySet(), "its statuses in a save");
            } finally {
                r.level.getServer().tickRateManager().setFrozen(false);
            }
        });
    }

    /** What a save of it holds now, read as another creature would. */
    private static Kept read(final LivingEntity e) {
        final CompoundTag saved = e.saveWithoutId(new CompoundTag()).getCompound("neoforge:attachments").getCompound("cantrip:statuses");
        return dev.acemagex.cantrip.world.Keeping.kept(saved).orElseThrow(() -> new IllegalStateException("a save of it holds nothing: " + saved));
    }

    /** A player takes theirs along when they leave the server, and leaves them when they die. */
    private static void player(final Row r) {
        final ServerPlayer p = r.player("kept").player;
        final Kept[] was = new Kept[1];
        r.then(5, () -> {
            r.check(world(r).battle().lay(world(r).combatant(p), slice("chill")), "could not be chilled");
            was[0] = state(r, p);
            r.players().get(0).leave();
            r.check(world(r).battle().keep(p.getUUID()).isEmpty(), "the battle still has something of one who left");
        }).then(30, () -> {
            final ServerPlayer back = r.player("kept").player;
            r.then(3, () -> {
                near(r, left(was[0], "chill"), left(state(r, back), "chill"), 5, "chill left");
                back.hurt(r.level.damageSources().genericKill(), 10_000);
            }).then(2, () -> {
                r.check(world(r).battle().keep(back.getUUID()).isEmpty(), "the dead keep something");
                final ServerPlayer again = back.server.getPlayerList().respawn(back, false, Entity.RemovalReason.KILLED);
                r.check(!again.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN) && world(r).battle().keep(again.getUUID()).isEmpty(), "it came through death");
                again.server.getPlayerList().remove(again);
            });
        });
    }

    private static void before(final Row r) {
        final Entity[] e = new Entity[1];
        r.then(1, () -> r.level.setChunkForced(RESTART.getX() >> 4, RESTART.getZ() >> 4, true)).untilTicking(r.level, RESTART).then(1, () -> {
            e[0] = ravager(r.level, RESTART.getCenter());                                 // not the row's to clear away
            e[0].addTag(RESTARTED);
        }).then(3, () -> {
            final LivingEntity l = (LivingEntity) e[0];
            world(r).battle().takeUp(world(r).combatant(l), new Kept(
                    Map.of(slice("rooted"), new Kept.Status(List.of(new Kept.Stack(OptionalInt.of(100_000), 0, dev.acemagex.cantrip.engine.CastRecord.reactive(1, l.getUUID()))), -1)),
                    3, Optional.of(new Kept.Meter(0, 4, 0, 100_000, 0, 60, java.util.Set.of(new UUID(1, 2))))));
            r.check(world(r).battle().breaks().broken(l.getUUID(), r.level.getGameTime()), "it is not broken");
        });
    }

    private static void after(final Row r) {
        r.then(60, () -> {
            final List<? extends Entity> there = r.level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(LivingEntity.class), x -> x.getTags().contains(RESTARTED));
            r.equal(1, there.size(), "creatures of the first start");
            final LivingEntity l = (LivingEntity) there.get(0);
            final Kept k = state(r, l);
            r.equal(3, k.wards(), "its wards");
            r.equal(java.util.Set.of(new UUID(1, 2)), k.meter().orElseThrow().fired(), "who has had their break effect");
            near(r, 100_000, k.meter().get().broken(), 20 * 120, "broken for");
            near(r, 100_000, left(k, "rooted"), 20 * 120, "rooted left");
            r.check(left(k, "rooted") < 100_000, "no time has gone by, so it was never in a battle");
            r.equal(0.0, l.getAttributeValue(Attributes.MOVEMENT_SPEED), "its speed while still rooted");
            r.check(Cantrip.worlds().at(r.level).battle().breaks().broken(l.getUUID(), r.level.getGameTime()), "it is not broken any more");
        });
    }
}
