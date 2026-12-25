package dev.acemagex.cantrip.test;

import static dev.acemagex.cantrip.test.StaffRows.data;
import static dev.acemagex.cantrip.test.StaffRows.give;
import static dev.acemagex.cantrip.test.StaffRows.slice;
import static dev.acemagex.cantrip.test.WorldRows.look;
import static dev.acemagex.cantrip.test.WorldRows.lookAt;
import static dev.acemagex.cantrip.test.WorldRows.mob;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.cast.Messages;
import dev.acemagex.cantrip.test.Rows.Row;
import dev.acemagex.cantrip.world.CantripEntities;
import dev.acemagex.cantrip.world.SpellBolt;
import dev.acemagex.cantrip.world.SpellZone;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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

/** What a spell shows and to whom ({@code look}, 0.9.0): what two clients are sent, the caster's, which has shown the press
 *  already, and one of a player beside them. The slice's S1 has a look of its own and Fire has one for whatever its spells
 *  leave out; S2 and Lightning have none. */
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
        rows.put("look-summon", LookRows::summon);
        rows.put("look-break", LookRows::broken);
    }

    /** The two who watch: {@code by} casts, {@code on} looks on. */
    private record Two(StandIn by, StandIn on) { }

    /** Both on the floor and sent its chunks, which is what makes them hear of anything there. */
    private static Two two(final Row r, final String face) {
        final Two t = new Two(r.player(r.name + "-by"), r.player(r.name + "-on", 2, 0));
        r.until(() -> sees(t.by.player) & sees(t.on.player), "the two were never sent the floor's chunk");
        r.then(2, () -> give(r, t.by.player, data(face)));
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

    /** A zone says whose it is, for a client to show it by; its cast is written to make no sound. */
    private static void zone(final Row r) {
        final Two t = two(r, "s4");
        r.then(2, () -> {
            look(t.by.player, r.floor.getBottomCenter().add(0, 1, 5));
            forget(t);
            press(t.by.player);
            r.equal(List.of(), shown(t.on), "shown of a press with no sound");
            final List<SpellZone> z = r.level.getEntities(CantripEntities.ZONE.get(), new AABB(r.floor).inflate(40), x -> true);
            r.equal(1, z.size(), "zones");
            r.equal(slice("s4"), r.keep(z.get(0)).spell(), "the spell it names");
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
