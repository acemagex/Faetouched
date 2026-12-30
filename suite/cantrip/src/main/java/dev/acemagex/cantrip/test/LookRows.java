package dev.acemagex.cantrip.test;

import static dev.acemagex.cantrip.test.StaffRows.data;
import static dev.acemagex.cantrip.test.StaffRows.give;
import static dev.acemagex.cantrip.test.StaffRows.slice;
import static dev.acemagex.cantrip.test.WorldRows.look;
import static dev.acemagex.cantrip.test.WorldRows.lookAt;
import static dev.acemagex.cantrip.test.WorldRows.mob;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.cast.Messages;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.cantrip.test.Rows.Row;
import dev.acemagex.cantrip.world.CantripEntities;
import dev.acemagex.cantrip.world.Shows;
import dev.acemagex.cantrip.world.SpellArea;
import dev.acemagex.cantrip.world.SpellBolt;
import dev.acemagex.cantrip.world.WindUp;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What a spell shows and to whom ({@code look}, 0.9.0): what two clients are sent, the caster's, which has shown the press
 *  already, and one of a player beside them. The slice's S1 has a look of its own and Fire has one for whatever its spells
 *  leave out; S2 and Lightning have none; S7 names one effect for all its moments (0.14.0). */
final class LookRows {

    private static final ResourceLocation RUN = ResourceLocation.fromNamespaceAndPath("heddle", "effect_run");
    private static final Pattern EFFECT = Pattern.compile("effect=([a-z0-9_.:/-]+)");

    private LookRows() {
    }

    static void add(final Map<String, Consumer<Row>> rows) {
        rows.put("look-cast", LookRows::cast);
        rows.put("look-hit", LookRows::hit);
        rows.put("look-none", LookRows::none);
        rows.put("look-zone", LookRows::zone);
        rows.put("look-charge", LookRows::charge);
        rows.put("look-small", LookRows::small);
        rows.put("look-wood", LookRows::wood);
        rows.put("look-summon", LookRows::summon);
        rows.put("look-break", LookRows::broken);
    }

    /** The two who watch: {@code by} casts, {@code on} looks on. */
    private record Two(StandIn by, StandIn on) { }

    /** Both on the floor and sent its chunks, which is what makes them hear of anything there. */
    private static Two two(final Row r, final String face) {
        return two(r, data(face));
    }

    private static Two two(final Row r, final StaffData staff) {
        final Two t = new Two(r.player(r.name + "-by"), r.player(r.name + "-on", 2, 0));
        r.until(() -> sees(t.by.player) & sees(t.on.player), "the two were never sent the floor's chunk");
        r.then(2, () -> give(r, t.by.player, staff));
        return t;
    }

    /** As a client that has taken each batch of chunks it was sent: with no answer the server stops at the first. */
    private static boolean sees(final ServerPlayer p) {
        p.connection.chunkSender.onChunkBatchReceivedByClient(64);
        return p.getChunkTrackingView().contains(p.chunkPosition()) && !p.connection.chunkSender.isPending(ChunkPos.asLong(p.blockPosition()));
    }

    private static int presses;

    private static void press(final ServerPlayer p) {
        Cantrip.casting().request(p, new Messages.CastRequest(++presses, 0, InteractionHand.MAIN_HAND, false, p.getYRot(), p.getXRot()));
    }

    /** The effects and the players' sounds a client was told of since last asked, by their IDs, in order. */
    private static List<String> shown(final StandIn s) {
        final List<String> out = new ArrayList<>();
        for (final Object m : s.all()) {
            if (m instanceof ClientboundSoundPacket q && q.getSource() == SoundSource.PLAYERS) out.add("sound " + q.getSound().value().getLocation());
            if (m instanceof ClientboundCustomPayloadPacket c && c.payload().type().id().equals(RUN)) {
                final Matcher e = EFFECT.matcher(c.payload().toString());
                out.add("effect " + (e.find() ? e.group(1) : "not found in " + c.payload()));
            }
        }
        return out;
    }

    private static void forget(final Two t) {
        t.by.all();
        t.on.all();
    }

    /** The press: its own sound, its element's effect, to everyone but whose client made them. And the bolt itself. */
    private static void cast(final Row r) {
        final Two t = two(r, "s1");
        r.then(2, () -> {
            look(t.by.player, t.by.player.getEyePosition().add(0, 0, 10));
            forget(t);
            press(t.by.player);
            r.equal(List.of("sound minecraft:item.firecharge.use", "effect cantrip_test:spark"), shown(t.on), "shown of the press to a player beside them");
            r.equal(List.of(), shown(t.by), "shown of it again to who pressed");
            final List<SpellBolt> b = r.level.getEntities(CantripEntities.BOLT.get(), new AABB(r.floor).inflate(40), x -> true);
            r.equal(1, b.size(), "bolts");
            r.equal(slice("s1"), b.get(0).spell(), "the spell its bolt names");
            r.check(b.get(0).getItem().is(Items.BLAZE_POWDER), "its bolt is drawn as " + b.get(0).getItem());
        });
    }

    /** Where it lands is the server's to know, so its caster is told as anyone is. */
    private static void hit(final Row r) {
        final Two t = two(r, "s1");
        final Mob[] m = new Mob[1];
        r.then(2, () -> m[0] = mob(r, EntityType.RAVAGER, 0, 8)).then(2, () -> {
            lookAt(t.by.player, m[0]);
            press(t.by.player);
            forget(t);
        }).then(12, () -> {
            final List<String> wanted = List.of("effect cantrip_test:burn", "sound minecraft:entity.generic.extinguish_fire");
            r.check(m[0].getHealth() < m[0].getMaxHealth(), "a control: it was not hit");
            r.equal(wanted, shown(t.by), "shown of the hit to its caster");
            r.equal(wanted, shown(t.on), "shown of the hit to a player beside them");
        });
    }

    /** With no look anywhere: the line and the sound every line has, and nothing where it lands. */
    private static void none(final Row r) {
        final Two t = two(r, "s2");
        final Mob[] m = new Mob[1];
        r.then(2, () -> m[0] = mob(r, EntityType.RAVAGER, 0, 8)).then(2, () -> {
            lookAt(t.by.player, m[0]);
            forget(t);
            press(t.by.player);
            r.check(m[0].getHealth() < m[0].getMaxHealth(), "a control: it was not hit");
            r.equal(List.of("effect cantrip:line", "sound minecraft:item.trident.riptide_1"), shown(t.on), "shown to a player beside them");
            r.equal(List.of(), shown(t.by), "shown to its caster");
        });
    }

    /** A pool and a zone say whose they are, for a client to show them by; the pool's cast is written to make no sound. */
    private static void zone(final Row r) {
        final Two t = two(r, "s4");
        r.then(2, () -> {
            look(t.by.player, r.floor.getBottomCenter().add(0, 1, 5));
            forget(t);
            press(t.by.player);
            r.equal(List.of(), shown(t.on), "shown of a press with no sound");
            r.equal(List.of(slice("s4")), lying(r, CantripEntities.POOL.get()).stream().map(SpellArea::spell).toList(), "the spell a pool names");
            give(r, t.by.player, data("s9"));
        }).then(12, () -> {
            press(t.by.player);
            r.equal(List.of(slice("s9")), lying(r, CantripEntities.ZONE.get()).stream().map(SpellArea::spell).toList(), "the spell a zone names");
        });
    }

    private static List<SpellArea> lying(final Row r, final EntityType<SpellArea> type) {
        return r.level.getEntities(type, new AABB(r.floor).inflate(40), x -> true).stream().map(r::keep).toList();
    }

    private static List<WindUp> windUps(final Row r) {
        return r.level.getEntities(CantripEntities.WIND_UP.get(), new AABB(r.floor).inflate(40), x -> !x.isRemoved());
    }

    /** At the hand for as long as it is held, however its caster turns, and gone when it is let go or cast; and the cast shows the
     *  rest of the one effect its look names, its sounds being Fire's. */
    private static void charge(final Row r) {
        final Two t = two(r, "s7");
        final Vec3 aim = r.floor.getBottomCenter().add(0, 1, 5);
        r.then(2, () -> {
            look(t.by.player, aim);
            forget(t);
            press(t.by.player);
            r.equal(List.of(), shown(t.on), "shown of a press that has cast nothing yet");
            final List<WindUp> w = windUps(r);
            r.equal(1, w.size(), "wind-ups");
            r.equal(slice("s7"), r.keep(w.get(0)).spell(), "the spell it names");
            r.equal(Optional.of(t.by.player.getUUID()), w.get(0).caster(), "whose it is");
            r.equal(30, w.get(0).ticks(), "how long it takes");
            look(t.by.player, t.by.player.getEyePosition().add(10, 0, 0));
        }).then(3, () -> {
            final Vec3 hand = Shows.hand(1, t.by.player.getEyePosition(), t.by.player.getLookAngle());
            r.equal(1, windUps(r).size(), "wind-ups while it is held");
            r.check(windUps(r).get(0).position().distanceTo(hand) < 0.01, "it stays where its caster's hand was");
            Cantrip.casting().release(t.by.player, presses);
            r.equal(0, windUps(r).size(), "wind-ups once it is let go");
            look(t.by.player, aim);
            press(t.by.player);
            r.equal(1, windUps(r).size(), "wind-ups at the next press");
            forget(t);
        }).then(33, () -> {
            r.equal(0, windUps(r).size(), "wind-ups once it is cast");
            r.equal(List.of("effect cantrip_test:ember/impact", "sound minecraft:entity.generic.extinguish_fire", "sound minecraft:entity.ghast.shoot", "effect cantrip_test:ember/release"),
                    shown(t.on), "shown of the cast to a player beside them");
            r.equal(List.of(), shown(t.by), "shown of it to its caster, whose own client does");
        });
    }

    private static final Pattern PLACED = Pattern.compile("effect=([a-z0-9_.:/-]+).*?\\((-?[0-9.E-]+), (-?[0-9.E-]+), (-?[0-9.E-]+)\\).*?scale=([0-9.E-]+)");

    /** An effect a client was told of: where it begins, and at what scale. */
    private record Placed(String effect, Vec3 at, double scale) { }

    private static Optional<Placed> placed(final StandIn s, final String effect) {
        return s.all().stream().filter(m -> m instanceof ClientboundCustomPayloadPacket c && c.payload().type().id().equals(RUN))
                .map(m -> PLACED.matcher(((ClientboundCustomPayloadPacket) m).payload().toString())).filter(Matcher::find)
                .map(m -> new Placed(m.group(1), new Vec3(Double.parseDouble(m.group(2)), Double.parseDouble(m.group(3)), Double.parseDouble(m.group(4))), Double.parseDouble(m.group(5))))
                .filter(p -> p.effect().equals(effect)).findFirst();
    }

    /** Whether an effect of a small caster's begins at their hand, which is as much nearer, and at this scale. */
    private static void atHand(final Row r, final Two t, final String effect, final double size, final double scale) {
        final Optional<Placed> seen = placed(t.on, effect);
        r.check(seen.isPresent(), effect + " was never shown");
        if (seen.isEmpty()) return;
        final Placed p = seen.get();
        final Vec3 hand = Shows.hand(size, t.by.player.getEyePosition(), t.by.player.getLookAngle());
        r.check(p.at().distanceTo(hand) < 1.0E-4, effect + " begins " + p.at().distanceTo(t.by.player.getEyePosition()) + " blocks from the eyes");
        r.check(p.at().y > t.by.player.getY(), effect + " begins in the floor");
        r.equal(scale, p.scale(), "the scale of " + effect);
    }

    /** A caster of a sixteenth: the bolt, the line, the wind-up and the cast itself. */
    private static void small(final Row r) {
        final double size = 0.0625;
        final Two t = two(r, "s1");
        final Vec3 aim = r.floor.getBottomCenter().add(0, 1.1, 5);   // level with such eyes: lower, and the bolt ends in the floor in its first step
        r.then(2, () -> t.by.player.getAttribute(Attributes.SCALE).setBaseValue(size)).then(12, () -> {
            look(t.by.player, aim);
            forget(t);
            press(t.by.player);
            atHand(r, t, "cantrip_test:spark", size, size);
            final List<SpellBolt> b = r.level.getEntities(CantripEntities.BOLT.get(), new AABB(r.floor).inflate(40), x -> true);
            r.equal(1, b.size(), "bolts");
            r.equal((float) size, b.get(0).size(), "the size its bolt's gem is drawn at");
            give(r, t.by.player, data("s2"));
        }).then(12, () -> {
            look(t.by.player, aim);
            forget(t);
            press(t.by.player);
            atHand(r, t, "cantrip:line", size, 1);
            give(r, t.by.player, data("s7"));
        }).then(12, () -> {
            look(t.by.player, aim);
            press(t.by.player);
            r.equal(1, windUps(r).size(), "wind-ups");
            final Vec3 hand = Shows.hand(size, t.by.player.getEyePosition(), t.by.player.getLookAngle());
            r.check(windUps(r).get(0).position().distanceTo(hand) < 1.0E-4, "the wind-up isn't at the small hand");
            Cantrip.casting().release(t.by.player, presses);
        });
    }

    private static final Pattern SECOND = Pattern.compile("second=(-?[0-9]+)");

    /** The second colours of the effects a client was told of since last asked. */
    private static List<Integer> seconds(final StandIn s) {
        return s.all().stream().filter(m -> m instanceof ClientboundCustomPayloadPacket c && c.payload().type().id().equals(RUN))
                .map(m -> SECOND.matcher(((ClientboundCustomPayloadPacket) m).payload().toString())).filter(Matcher::find).map(m -> Integer.parseInt(m.group(1))).toList();
    }

    /** W1 has a colour and W2 none: an effect sent, a bolt, a pool, and what the caster's own client plays by. */
    private static void wood(final Row r) {
        final int brown = 0xFFC98A4B;
        final Two t = two(r, data("s2").withWood(Optional.of(slice("w1"))));
        r.then(2, () -> give(r, t.on.player, data("s2").withWood(Optional.of(slice("w2"))))).then(12, () -> {
            r.equal(brown, t.by.sent(Messages.LoadoutView.class).stream().reduce((a, b) -> b).map(Messages.LoadoutView::wood).orElse(-1), "the wood its bearer's client is told");
            look(t.by.player, t.by.player.getEyePosition().add(0, 0, 10));
            look(t.on.player, t.on.player.getEyePosition().add(0, 0, 10));
            forget(t);
            press(t.by.player);
            r.equal(List.of(brown), seconds(t.on), "the wood of a line's effect");
            press(t.on.player);
            r.equal(List.of(0), seconds(t.by), "of one from a wood with no colour");
            give(r, t.by.player, data("s1").withWood(Optional.of(slice("w1"))));
        }).then(12, () -> {
            press(t.by.player);
            final List<SpellBolt> b = r.level.getEntities(CantripEntities.BOLT.get(), new AABB(r.floor).inflate(40), x -> true);
            r.equal(1, b.size(), "bolts");
            r.equal(brown, b.get(0).hues().wood(), "the wood a bolt carries");
            give(r, t.by.player, data("s4").withWood(Optional.of(slice("w1"))));
            look(t.by.player, r.floor.getBottomCenter().add(0, 1, 5));
        }).then(12, () -> {
            press(t.by.player);
            r.equal(List.of(brown), lying(r, CantripEntities.POOL.get()).stream().map(x -> x.hues().wood()).toList(), "the wood a pool carries");
        });
    }

    private static void summon(final Row r) {
        final Two t = two(r, "s5");
        r.then(2, () -> {
            look(t.by.player, r.floor.getBottomCenter().add(0, 1, 5));
            forget(t);
            press(t.by.player);
            r.equal(List.of("effect cantrip_test:arrive", "sound minecraft:entity.evoker.cast_spell"), shown(t.on), "shown to a player beside them");
            r.equal(List.of("effect cantrip_test:arrive"), shown(t.by), "shown to its caster");
        });
    }

    /** One hit of Fire on a weakness breaks it, once. */
    private static void broken(final Row r) {
        final Two t = two(r, "s1");
        final Mob[] m = new Mob[1];
        r.then(2, () -> {
            m[0] = mob(r, EntityType.SILVERFISH, 0, 6);
            m[0].getAttribute(Attributes.MAX_HEALTH).setBaseValue(28);
            m[0].setHealth(28);
        }).then(2, () -> {
            lookAt(t.by.player, m[0]);
            press(t.by.player);
            forget(t);
        }).then(12, () -> {
            final List<String> wanted = List.of("effect cantrip_test:shatter", "sound minecraft:item.shield.break");
            r.check(m[0].isAlive() && m[0].getHealth() < 28, "a control: it has " + m[0].getHealth() + " of 28");
            for (final StandIn s : List.of(t.by, t.on)) {
                r.equal(wanted, shown(s).stream().filter(x -> x.contains("shatter") || x.contains("shield")).toList(), "shown of the break to " + s.player.getScoreboardName());
            }
        });
    }
}
