package dev.acemagex.cantrip.test;

import static dev.acemagex.cantrip.test.StaffRows.data;
import static dev.acemagex.cantrip.test.StaffRows.give;
import static dev.acemagex.cantrip.test.StaffRows.slice;
import static dev.acemagex.cantrip.test.WorldRows.lookAt;
import static dev.acemagex.cantrip.test.WorldRows.mob;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.cast.Casting;
import dev.acemagex.cantrip.cast.Messages.Answer;
import dev.acemagex.cantrip.cast.Messages.CastAnswer;
import dev.acemagex.cantrip.cast.Messages.CastRequest;
import dev.acemagex.cantrip.engine.Battle;
import dev.acemagex.cantrip.engine.CastRecord;
import dev.acemagex.cantrip.test.Rows.Row;
import dev.acemagex.heddle.api.Activity;
import dev.acemagex.heddle.api.ActivityListener;
import dev.acemagex.heddle.api.ActivityRules;
import dev.acemagex.heddle.api.BeginRequest;
import dev.acemagex.heddle.api.Begun;
import dev.acemagex.heddle.api.Claims;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.InputClaims;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.WhenOutranked;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Spells that are held (the sketch of 0.5.0, section 7): S7 winds up for 30 ticks, S8 streams for 60, again every 10. */
public final class ChannelRows {

    private ChannelRows() {
    }

    /** A stand-in for a stint's session: the same band, the same claim. */
    private static final ResourceLocation SESSION = Cantrip.id("test_session");

    /** Under the test switch only. */
    public static void registerHeddle(final RegisterHeddleEvent e) {
        e.activityKind(SESSION, ActivityRules.builder().priority(InputClaims.STINT_BAND).claims(Set.of(Claims.USE)).whenOutranked(WhenOutranked.END).build(), new ActivityListener() { });
    }

    static void add(final Map<String, Consumer<Row>> rows) {
        rows.put("channel-windup", ChannelRows::windup);
        rows.put("channel-windup-early", ChannelRows::windupEarly);
        rows.put("channel-windup-no-place", ChannelRows::windupNoPlace);
        rows.put("channel-stream", ChannelRows::stream);
        rows.put("channel-stream-early", ChannelRows::streamEarly);
        rows.put("channel-stream-no-place", ChannelRows::streamNoPlace);
        rows.put("channel-outranked", ChannelRows::outranked);
        rows.put("channel-refused", ChannelRows::refused);
        rows.put("channel-hand", ChannelRows::hand);
        rows.put("channel-silence", ChannelRows::silence);
        rows.put("channel-death", ChannelRows::death);
        rows.put("channel-logout", ChannelRows::logout);
        rows.put("channel-kept", ChannelRows::kept);
        rows.put("channel-turned", ChannelRows::turned);
    }

    private static int presses = 100_000;

    private static int press(final ServerPlayer p, final int face) {
        Cantrip.casting().request(p, new CastRequest(++presses, face - 1, InteractionHand.MAIN_HAND, false, p.getYRot(), p.getXRot()));
        return presses;
    }

    private static List<Answer> answers(final StandIn s) {
        return s.sent(CastAnswer.class).stream().map(CastAnswer::answer).toList();
    }

    private static float lost(final LivingEntity e) {
        return e.getMaxHealth() - e.getHealth();
    }

    private static int spent(final Row r, final ServerPlayer p, final String spell) {
        return r.staves.of(p.getUUID()).state(slice(spell)).spent();
    }

    private static Battle.Ready ready(final Row r, final ServerPlayer p, final int face) {
        final var w = Cantrip.worlds().at((net.minecraft.server.level.ServerLevel) p.level());
        return w.battle().ready(w.combatant(p), face - 1, true);
    }

    private static boolean held(final ServerPlayer p) {
        return HeddleApi.activities().list(p).stream().anyMatch(a -> a.kind().equals(Casting.CHANNEL));
    }

    /** Held for its 30 ticks, aimed by the look of the last of them, and paid for then. */
    private static void windup(final Row r) {
        final StandIn s = r.player("windup");
        final ServerPlayer p = s.player;
        final Mob[] m = new Mob[2];
        r.then(5, () -> {
            give(r, p, data("s7"));
            m[0] = mob(r, EntityType.RAVAGER, 0, 10);
            m[1] = mob(r, EntityType.RAVAGER, 10, 0);
        }).then(2, () -> {
            lookAt(p, m[0]);
            s.all();
            press(p, 1);
            final List<CastAnswer> a = s.sent(CastAnswer.class);
            r.equal(List.of(Answer.CHANNEL), a.stream().map(CastAnswer::answer).toList(), "the press");
            r.equal(30, a.get(0).waits(), "how long it runs");
            r.equal(0, spent(r, p, "s7"), "charges spent at the press");
            r.check(held(p), "no activity of Heddle's runs");
        }).then(27, () -> {
            r.equal(List.of(), answers(s), "answers before its end");
            r.check(lost(m[0]) == 0, "it struck before its end");
            lookAt(p, m[1]);
        }).then(5, () -> {
            r.equal(List.of(Answer.CAST), answers(s), "at its end");
            r.check(lost(m[0]) == 0 && lost(m[1]) > 0, "it goes where its caster looks at the end");
            r.equal(1, spent(r, p, "s7"), "charges spent");
            r.check(!held(p), "its activity goes on");
        });
    }

    private static void windupEarly(final Row r) {
        final StandIn s = r.player("windupearly");
        final ServerPlayer p = s.player;
        final Mob[] m = new Mob[1];
        final int[] n = new int[1];
        r.then(5, () -> {
            give(r, p, data("s7"));
            m[0] = mob(r, EntityType.RAVAGER, 0, 8);
        }).then(2, () -> {
            lookAt(p, m[0]);
            s.all();
            n[0] = press(p, 1);
        }).then(20, () -> {
            Cantrip.casting().release(p, n[0]);
            r.equal(List.of(Answer.CHANNEL, Answer.ENDED), answers(s), "begun and let go");
        }).then(20, () -> {
            r.check(lost(m[0]) == 0, "it went off after it was let go");
            r.equal(0, spent(r, p, "s7"), "charges spent");
            r.equal(Battle.CastResult.CAST, ready(r, p, 1).result(), "it may be begun again at once");
        });
    }

    /** At its end it needs its ground, and with none nothing is spent. */
    private static void windupNoPlace(final Row r) {
        final StandIn s = r.player("windupsky");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            give(r, p, data("s7"));
            WorldRows.look(p, p.getEyePosition().add(0, 20, 0.5));
            s.all();
            press(p, 1);
        }).then(33, () -> {
            r.equal(List.of(Answer.CHANNEL, Answer.NO_PLACE), answers(s), "wound up at the sky");
            r.equal(0, spent(r, p, "s7"), "charges spent");
        });
    }

    /** A stream pays as it opens: one that needs a surface and has none under the look is refused before that. */
    private static void streamNoPlace(final Row r) {
        final StandIn s = r.player("streamsky");
        final ServerPlayer p = s.player;
        final String spell = "cantrip_rows:burst_stream";
        r.then(5, () -> {
            give(r, p, data(spell));
            WorldRows.look(p, p.getEyePosition().add(0, 20, 0.5));
            s.all();
            press(p, 1);
            r.equal(List.of(Answer.NO_PLACE), answers(s), "a stream opened at the sky");
            r.equal(0, spent(r, p, spell), "charges spent on it");
            r.check(!held(p), "it is held though it was refused");
            WorldRows.look(p, Vec3.atBottomCenterOf(r.floor.offset(0, 1, 5)));
        }).then(2, () -> {
            press(p, 1);
            r.equal(List.of(Answer.CHANNEL), answers(s), "a control: opened at the floor");
            r.equal(1, spent(r, p, spell), "a control: charges spent");
            r.check(held(p), "a control: it is not held");
        });
    }

    /** Six pulses for one charge; the caster is shown all but the first, which its own client has shown; then the waits. */
    private static void stream(final Row r) {
        final StandIn s = r.player("stream");
        final ServerPlayer p = s.player;
        final Mob[] m = new Mob[1];
        final List<Battle.HitReport> hits = new ArrayList<>();
        final int[] shown = new int[1];
        r.then(5, () -> {
            give(r, p, data("s8"));
            m[0] = mob(r, EntityType.RAVAGER, 0, 8);
            Cantrip.worlds().at(r.level).battle().onHit(h -> { if (h.target().equals(m[0].getUUID())) hits.add(h); });
        }).then(2, () -> {
            lookAt(p, m[0]);
            s.all();
            press(p, 1);
            r.equal(1, hits.size(), "its first pulse lands in the press's own handling");
            r.equal(0, sounds(s), "sounds its caster is sent of the first");
        });
        for (int i = 0; i < 75; i++) r.then(1, () -> shown[0] += sounds(s));
        r.then(0, () -> {
            r.equal(6, hits.size(), "pulses in 60 ticks");
            r.equal(List.of(false, true, true, true, true, true), hits.stream().map(h -> h.hit().record().periodic()).toList(), "which of them are pulses to a trigger");
            r.equal(1L, hits.stream().map(h -> h.hit().record()).mapToLong(CastRecord::rootId).distinct().count(), "chains");
            r.equal(1, spent(r, p, "s8"), "charges spent");
            r.equal(5, shown[0], "sounds its caster was sent of the later ones");
            r.equal(Battle.CastResult.COOLDOWN, ready(r, p, 1).result(), "after it");
            final int left = ready(r, p, 1).waits();
            r.check(left >= 20 && left <= 30, "a cooldown of 40 from its end, 15 ticks after that: " + left + " left");
        });
    }

    /** The sounds a player's client has been told to make since last asked. */
    private static int sounds(final StandIn s) {
        return (int) s.all().stream().filter(x -> x instanceof net.minecraft.network.protocol.game.ClientboundSoundPacket q && q.getSource() == net.minecraft.sounds.SoundSource.PLAYERS).count();
    }

    private static void streamEarly(final Row r) {
        final StandIn s = r.player("streamearly");
        final ServerPlayer p = s.player;
        final Mob[] m = new Mob[1];
        final int[] n = new int[1];
        r.then(5, () -> {
            give(r, p, data("s8"));
            m[0] = mob(r, EntityType.RAVAGER, 0, 8);
        }).then(2, () -> {
            lookAt(p, m[0]);
            s.all();
            n[0] = press(p, 1);
        }).then(15, () -> {
            final float before = lost(m[0]);
            Cantrip.casting().release(p, n[0] + 1);
            r.check(held(p), "another press's release ended it");
            Cantrip.casting().release(p, n[0]);
            r.check(!held(p), "its own did not");
            r.equal(List.of(Answer.CHANNEL, Answer.ENDED), answers(s), "begun and let go");
            r.check(before > 0, "nothing landed");
            r.equal(1, spent(r, p, "s8"), "charges spent");
            r.equal(10, ready(r, p, 1).waits(), "the recovery from the end, and not as if it had been held on");
            m[0].setHealth(m[0].getMaxHealth());
        }).then(20, () -> r.check(lost(m[0]) == 0, "it pulsed on"));
    }

    /** A stint begun meanwhile ends it. */
    private static void outranked(final Row r) {
        final StandIn s = r.player("outranked");
        final ServerPlayer p = s.player;
        final Activity[] session = new Activity[1];
        r.then(5, () -> {
            give(r, p, data("s8"));
            p.absRotateTo(0, 0);
            s.all();
            press(p, 1);
        }).then(12, () -> {
            r.check(HeddleApi.activities().begin(p, BeginRequest.of(SESSION, "x")) instanceof Begun.Started b && (session[0] = b.activity()) != null, "the session was refused");
            r.check(!held(p), "the spell is still held");
            final List<CastAnswer> a = s.sent(CastAnswer.class);
            r.equal(List.of(Answer.CHANNEL, Answer.ENDED), a.stream().map(CastAnswer::answer).toList(), "answers");
            r.equal(1, a.get(1).waits(), "told that something broke it off");
            r.equal(10, ready(r, p, 1).waits(), "its recovery runs from then");
            session[0].end();
        });
    }

    /** And while one runs no spell that is held begins; an instant one does. */
    private static void refused(final Row r) {
        final StandIn s = r.player("refusedchannel");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            give(r, p, data("s8", "s7", "s2"));
            p.absRotateTo(0, 0);
            final Begun b = HeddleApi.activities().begin(p, BeginRequest.of(SESSION, "x"));
            s.all();
            press(p, 1);
            press(p, 2);
            r.equal(List.of(Answer.CLAIMED, Answer.CLAIMED), answers(s), "a stream and a wind-up during a session");
            r.equal(0, spent(r, p, "s8"), "charges spent");
            press(p, 3);
            r.equal(List.of(Answer.CAST), answers(s), "an instant spell, aimed at no place of the session's");
            ((Begun.Started) b).activity().end();
        });
    }

    private static void hand(final Row r) {
        final StandIn s = r.player("channelhand");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            give(r, p, data("s8"));
            p.absRotateTo(0, 0);
            s.all();
            press(p, 1);
        }).then(5, () -> p.getInventory().selected = 4).then(2, () -> {
            r.equal(List.of(Answer.CHANNEL, Answer.ENDED), answers(s), "with the staff put away");
            r.check(!held(p), "its activity goes on");
        });
    }

    private static void silence(final Row r) {
        final StandIn s = r.player("channelsilence");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            give(r, p, data("s8"));
            p.absRotateTo(0, 0);
            s.all();
            press(p, 1);
        }).then(5, () -> {
            final var w = Cantrip.worlds().at(r.level);
            w.battle().statuses().apply(p.getUUID(), Cantrip.definitions().statuses().get(slice("hushed")), CastRecord.reactive(0, p.getUUID()), r.level.getGameTime(), OptionalInt.of(20));
        }).then(2, () -> r.equal(List.of(Answer.CHANNEL, Answer.ENDED), answers(s), "silenced"));
    }

    private static void death(final Row r) {
        final StandIn s = r.player("channeldeath");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            give(r, p, data("s8"));
            p.absRotateTo(0, 0);
            s.all();
            press(p, 1);
        }).then(5, () -> {
            p.hurt(r.level.damageSources().genericKill(), 10_000);
            r.equal(List.of(Answer.CHANNEL, Answer.ENDED), answers(s), "its caster dead");
            r.check(!held(p), "its activity goes on");
        });
    }

    /** Logging out and in again gains nothing: the waits are found as they were left, on the staff and on the player. */
    private static void logout(final Row r) {
        final StandIn s = r.player("channellogout");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            give(r, p, data("s8"));
            p.absRotateTo(0, 0);
            press(p, 1);
        }).then(12, s::leave).then(5, () -> {
            final StandIn again = r.player("channellogout");
            r.staves.look(again.player);
            r.check(!held(again.player), "still held after a login");
            r.equal(1, spent(r, again.player, "s8"), "charges spent");
            final Battle.Ready now = ready(r, again.player, 1);
            r.equal(Battle.CastResult.RECOVERY, now.result(), "at once after the login");
            r.check(now.waits() >= 8 && now.waits() <= 10, "a recovery of 10 from the moment they left: " + now.waits());
            r.check(r.staves.of(again.player.getUUID()).state(slice("s8")).readyAt() - HeddleApi.activities().clock(again.player) >= 38, "its cooldown was shortened");
        });
    }

    /** A release lets go a held spell's press that waits its turn, and never an instant one's. */
    private static void kept(final Row r) {
        final StandIn s = r.player("channelkept");
        final ServerPlayer p = s.player;
        final int[] n = new int[2];
        r.then(5, () -> {
            give(r, p, data("s1", "s8", "s2"));
            p.absRotateTo(0, 0);
            s.all();
            press(p, 1);
            n[0] = press(p, 2);
            n[1] = press(p, 3);
            r.equal(List.of(Answer.CAST, Answer.KEPT, Answer.KEPT), answers(s), "three presses");
            Cantrip.casting().release(p, n[0]);
            Cantrip.casting().release(p, n[1]);
            final List<CastAnswer> a = s.sent(CastAnswer.class);
            r.equal(List.of(Answer.DROPPED), a.stream().map(CastAnswer::answer).toList(), "both keys up");
            r.equal(n[0], a.get(0).press(), "the one let go");
        }).then(12, () -> r.equal(List.of(Answer.CAST), answers(s), "the instant one's turn"));
    }

    /** Turned to a place a stint has claimed, a wind-up begun elsewhere still goes off; another press there is the stint's. */
    private static void turned(final Row r) {
        final StandIn s = r.player("channelturned");
        final ServerPlayer p = s.player;
        final BlockPos at = r.floor.offset(0, 2, 2);
        final dev.acemagex.heddle.api.InputClaim[] c = new dev.acemagex.heddle.api.InputClaim[1];
        r.then(5, () -> {
            give(r, p, data("s7"));
            r.level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
            c[0] = HeddleApi.inputClaims().claim(new dev.acemagex.heddle.api.InputClaimRequest(Cantrip.id("test"), r.level, new dev.acemagex.heddle.api.ClaimPlace.Blocks(Set.of(at)),
                    InputClaims.STINT_BAND, Set.of(dev.acemagex.heddle.api.PickButton.USE)));
            WorldRows.look(p, r.floor.offset(5, 1, 5).getCenter());
            s.all();
            press(p, 1);
        }).then(10, () -> WorldRows.look(p, at.getCenter())).then(25, () -> {
            r.equal(List.of(Answer.CHANNEL, Answer.CAST), answers(s), "begun elsewhere, ended at a claimed place");
            c[0].stop();
        });
    }
}
