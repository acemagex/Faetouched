package dev.acemagex.cantrip.test;

import static dev.acemagex.cantrip.test.StaffRows.data;
import static dev.acemagex.cantrip.test.StaffRows.give;
import static dev.acemagex.cantrip.test.WorldRows.lookAt;
import static dev.acemagex.cantrip.test.WorldRows.mob;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.cast.Messages;
import dev.acemagex.cantrip.test.Rows.Row;
import dev.acemagex.cantrip.world.CantripEntities;
import dev.acemagex.cantrip.world.SpellBolt;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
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
        rows.put("species-blink-walled", SpeciesRows::blinkWalled);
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
