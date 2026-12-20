package dev.acemagex.cantrip.test;

import static dev.acemagex.cantrip.test.StaffRows.data;
import static dev.acemagex.cantrip.test.StaffRows.give;
import static dev.acemagex.cantrip.test.StaffRows.slice;
import static dev.acemagex.cantrip.test.WorldRows.lookAt;
import static dev.acemagex.cantrip.test.WorldRows.mob;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.engine.Battle;
import dev.acemagex.cantrip.engine.CastRecord;
import dev.acemagex.cantrip.staff.WornCurios;
import dev.acemagex.cantrip.test.Rows.Row;
import dev.acemagex.heddle.api.HeddleApi;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Worn curios (the sketch of 0.5.0, section 6), on a server that has Curios: put on and taken off by Curios' own command, so
 *  nothing here names it. O1 (an iron nugget) starts a chain from a chilled creature, R1 (a flint) has it deal 3 Lightning. Without
 *  Curios only {@code worn-none} may run. */
final class WornRows {

    private WornRows() {
    }

    static void add(final Map<String, Consumer<Row>> rows) {
        rows.put("worn-on-off", WornRows::onOff);
        rows.put("worn-no-staff", WornRows::noStaff);
        rows.put("worn-login", WornRows::login);
        rows.put("worn-none", WornRows::none);
    }

    private static void wear(final Row r, final ServerPlayer p, final int slot, final String item) {
        r.check(HeddleApi.worn().curios(), "this server has no Curios: start it with its jar");
        r.level.getServer().getCommands().performPrefixedCommand(r.level.getServer().createCommandSourceStack(), "curios replace charm " + slot + " " + p.getGameProfile().getName() + " with minecraft:" + item);
    }

    private static List<Battle.HitReport> chained(final List<Battle.HitReport> all) {
        return all.stream().filter(h -> !h.hit().record().paid()).toList();
    }

    private static void onOff(final Row r) {
        final StandIn s = r.player("worn");
        final ServerPlayer p = s.player;
        final Mob[] m = new Mob[1];
        final List<Battle.HitReport> hits = new ArrayList<>();
        final long[] version = new long[1];
        r.then(5, () -> {
            give(r, p, data("s3"));
            m[0] = mob(r, EntityType.RAVAGER, 0, 6);
            Cantrip.worlds().at(r.level).battle().onHit(h -> { if (h.hit().record().caster().equals(p.getUUID())) hits.add(h); });
            wear(r, p, 0, "iron_nugget");
        }).then(3, () -> {
            r.equal(new WornCurios(List.of(slice("o1")), List.of()), r.staves.wornBy(p.getUUID()), "with one half on");
            version[0] = r.staves.loadout(p.getUUID()).orElseThrow().version();
            strike(r, p, m[0]);
        }).then(3, () -> {
            r.check(!hits.isEmpty() && chained(hits).isEmpty(), "one half alone made something, or the spell missed");
            wear(r, p, 1, "flint");
        }).then(45, () -> {                                                                 // S3 is ready again, and the curio's own cooldown over
            r.equal(List.of(slice("r1")), r.staves.loadout(p.getUUID()).orElseThrow().results(), "the other half on");
            r.check(r.staves.loadout(p.getUUID()).orElseThrow().version() > version[0], "the loadout has its old version");
            hits.clear();
            strike(r, p, m[0]);
        }).then(3, () -> {
            r.equal(1, chained(hits).size(), "the chain's hits");
            wear(r, p, 0, "air");
        }).then(45, () -> {
            r.equal(List.of(), r.staves.loadout(p.getUUID()).orElseThrow().sources(), "after taking the first off");
            hits.clear();
            strike(r, p, m[0]);
        }).then(3, () -> r.check(!hits.isEmpty() && chained(hits).isEmpty(), "it still chains, or the spell missed"));
    }

    /** S3 at a creature that is chilled already, which is what O1 asks. */
    private static void strike(final Row r, final ServerPlayer p, final Mob m) {
        final var w = Cantrip.worlds().at(r.level);
        lookAt(p, m);
        r.staves.look(p);
        w.battle().statuses().apply(m.getUUID(), Cantrip.definitions().statuses().get(slice("chill")), CastRecord.reactive(0, p.getUUID()), r.level.getGameTime(), java.util.OptionalInt.of(60));
        r.staves.of(p.getUUID()).respawn(slice("s3"), 0, dev.acemagex.cantrip.data.Defs.Respawn.ALL);
        r.equal(Battle.CastResult.CAST, w.battle().cast(w.combatant(p), 0), "the cast");
    }

    /** A curio counts with no staff on its wearer, who still casts nothing and is shown no staff. */
    private static void noStaff(final Row r) {
        final StandIn s = r.player("wornbare");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            wear(r, p, 0, "iron_nugget");
            wear(r, p, 1, "flint");
        }).then(3, () -> {
            r.equal(List.of(slice("o1")), r.staves.loadout(p.getUUID()).orElseThrow().sources(), "with no staff");
            r.check(r.staves.bearing(p.getUUID()).isEmpty(), "they bear a staff");
            final var w = Cantrip.worlds().at(r.level);
            r.equal(Battle.CastResult.NO_SPELL, w.battle().cast(w.combatant(p), 0), "a cast with no staff");
            wear(r, p, 0, "air");
            wear(r, p, 1, "air");
        }).then(3, () -> r.check(r.staves.loadout(p.getUUID()).isEmpty(), "a loadout of nothing at all"));
    }

    private static void login(final Row r) {
        final StandIn s = r.player("wornlogin");
        r.then(5, () -> wear(r, s.player, 0, "iron_nugget")).then(3, s::leave).then(3, () -> r.player("wornlogin"))
                .then(3, () -> {
                    r.equal(List.of(slice("o1")), r.staves.wornBy(s.player.getUUID()).sources(), "after logging in again");
                    wear(r, r.players().get(r.players().size() - 1).player, 0, "air");
                });
    }

    /** Armour never counts, whatever it is; and with no Curios in the game nothing is worn and nothing fails. */
    private static void none(final Row r) {
        final StandIn s = r.player("wornnone");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            give(r, p, data("s3"));
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_NUGGET));
        }).then(3, () -> {
            r.check(HeddleApi.worn().of(p).stream().anyMatch(w -> w.stack().is(Items.IRON_NUGGET)), "Heddle does not say it is worn, so this row shows nothing");
            r.equal(WornCurios.NONE, r.staves.wornBy(p.getUUID()), "a source worn as a hat");
        });
    }
}
