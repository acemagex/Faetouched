package dev.acemagex.cantrip.cast;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.CantripConfig;
import dev.acemagex.cantrip.cast.KeptPresses.Tried;
import dev.acemagex.cantrip.cast.Messages.Answer;
import dev.acemagex.cantrip.cast.Messages.CastAnswer;
import dev.acemagex.cantrip.cast.Messages.CastRequest;
import dev.acemagex.cantrip.cast.Messages.Charges;
import dev.acemagex.cantrip.cast.Messages.FaceCharges;
import dev.acemagex.cantrip.cast.Messages.FaceView;
import dev.acemagex.cantrip.cast.Messages.LoadoutView;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.engine.Battle;
import dev.acemagex.cantrip.engine.ChargeBook;
import dev.acemagex.cantrip.engine.Loadout;
import dev.acemagex.cantrip.engine.ResolvedSpell;
import dev.acemagex.cantrip.engine.StatDef;
import dev.acemagex.cantrip.engine.Tempo;
import dev.acemagex.cantrip.piece.Builtins;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.PartsValue;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.cantrip.staff.Staves;
import dev.acemagex.cantrip.world.Aim;
import dev.acemagex.cantrip.world.Shows;
import dev.acemagex.cantrip.world.WindUp;
import dev.acemagex.cantrip.world.World;
import dev.acemagex.cantrip.world.Worlds;
import dev.acemagex.heddle.api.Activity;
import dev.acemagex.heddle.api.ActivityChange;
import dev.acemagex.heddle.api.ActivityListener;
import dev.acemagex.heddle.api.ActivityRules;
import dev.acemagex.heddle.api.BeginRequest;
import dev.acemagex.heddle.api.Begun;
import dev.acemagex.heddle.api.ClaimedInput;
import dev.acemagex.heddle.api.Claims;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.InputClaims;
import dev.acemagex.heddle.api.Keep;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.WhenOutranked;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * A press, from the message to the answer [contract 3.3; the sketch of 0.4.0, section 4]: the staff in the hand, a stint's
 * place first, somewhere to land, then the engine, all in the message's own handling, so a line's hit lands with no tick
 * waited for. Server thread only.
 */
public final class Casting {

    /** Presses answered in one tick; more than four keys and a button can make. */
    private static final int MOST = 8;
    /** And told that they were let go: past this a client is not pressing keys. */
    private static final int ANSWERED = 64;

    private record Press(CastRequest asked) { }

    /** A held spell under way. {@code stream}: what runs each pulse; a wind-up has none, and has spent nothing. */
    private static final class Held {
        final Press press;
        final ResolvedSpell spell;
        /** The staff as it was: another set of parts ends it, a charge or a curio does not. */
        final StaffData staff;
        final boolean spends;
        final long endsAt;
        long nextPulse;
        Optional<Battle.Stream> stream = Optional.empty();
        /** What shows it being wound up, for a spell that has a look for that. */
        Optional<WindUp> shown = Optional.empty();
        Activity activity;

        Held(final Press press, final ResolvedSpell spell, final StaffData staff, final boolean spends, final long now) {
            this.press = press;
            this.spell = spell;
            this.staff = staff;
            this.spends = spends;
            this.endsAt = now + spell.whole(StatDef.CAST_TIME, 1);
            this.nextPulse = now + spell.whole(StatDef.PULSE, 1);
        }

        void end() {
            activity.end();
            shown.ifPresent(WindUp::discard);
        }
    }

    /** The kind of activity a held spell is: in the spells' band, so a stint's session ends it and is never ended by it. */
    public static final ResourceLocation CHANNEL = Cantrip.id("channel");

    /** What the last press came to, for {@code /cantrip last}. */
    public record Last(CastRequest asked, Answer answer, int waits, int micros, int hits) { }

    private static final class Caster {
        final KeptPresses<Press> kept = new KeptPresses<>();
        long tick;
        int asked;
        long droppedAt = Long.MIN_VALUE;
        LoadoutView view;
        /** The charges last sent, with their times as moments, so that time going by is no change. */
        List<Long> charges = List.of();
        Last last;
        int hits;
        Held held;
    }

    private final Staves staves;
    private final Worlds worlds;
    private final Map<UUID, Caster> casters = new HashMap<>();

    public Casting(final Staves staves, final Worlds worlds) {
        this.staves = staves;
        this.worlds = worlds;
        worlds.onMade(this::listen);
    }

    public void registerHeddle(final RegisterHeddleEvent e) {
        e.activityKind(CHANNEL, ActivityRules.builder().priority(InputClaims.SPELL_BAND).claims(Set.of(Claims.USE)).whenOutranked(WhenOutranked.END)
                .onReload(Keep.END).oneAtATime().build(), new ActivityListener() {
                    @Override
                    public void ended(final ActivityChange change) {
                        // Ours is put aside before we end one ourselves, so one still here was ended by another; one from before a
                        // crash is nobody's any more.
                        final Caster c = casters.get(change.player().getUUID());
                        if (c != null && c.held != null && !c.held.activity.running()) over(change.player(), c, true);
                    }
                });
    }

    public void register(final IEventBus bus) {
        // Before the staves are written and let go: Heddle ends it later than that.
        bus.addListener(EventPriority.HIGH, PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            final Caster c = casters.get(e.getEntity().getUUID());
            if (c != null && c.held != null && e.getEntity() instanceof ServerPlayer p) over(p, c, true);
        });
        bus.addListener(LevelTickEvent.Post.class, e -> { if (e.getLevel() instanceof ServerLevel l) tick(l); });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> casters.remove(e.getEntity().getUUID()));
        // A new player object, on the client too: everything is told again.
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> casters.remove(e.getEntity().getUUID()));
        bus.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> {
            final Caster c = casters.remove(e.getEntity().getUUID());
            if (c != null && e.getEntity() instanceof ServerPlayer p) for (final Press x : c.kept.clear()) answer(p, x, new Tried(Answer.DROPPED, 0), 0);
        });
        bus.addListener(ServerStoppedEvent.class, e -> casters.clear());
    }

    private void listen(final World w) {
        w.battle().onHit(h -> {
            final Caster c = casters.get(h.hit().record().caster());
            if (c != null) c.hits++;
        });
        w.battle().onDropped((who, why) -> {
            if (!(w.level().getPlayerByUUID(who) instanceof ServerPlayer p)) return;
            final Caster c = caster(p);
            if (w.level().getGameTime() - c.droppedAt < 20 && c.droppedAt != Long.MIN_VALUE) return;
            c.droppedAt = w.level().getGameTime();
            send(p, new Messages.Dropped());
        });
    }

    private Caster caster(final ServerPlayer p) {
        return casters.computeIfAbsent(p.getUUID(), k -> new Caster());
    }

    private static void send(final ServerPlayer p, final CustomPacketPayload m) {
        PacketDistributor.sendToPlayer(p, m);
    }

    public Optional<Last> last(final ServerPlayer p) {
        return Optional.ofNullable(casters.get(p.getUUID())).map(c -> c.last);
    }

    void select(final ServerPlayer p, final int slot) {
        if (slot >= 0 && slot < Loadout.FACES) CantripItems.CASTER.update(p, c -> c.withSelected(slot));
    }

    // ---- a press ------------------------------------------------------------------------------------------------------------

    /** A press as it comes. Nonsense, and more than a hand can do, is not answered. */
    public void request(final ServerPlayer p, final CastRequest m) {
        if (p instanceof FakePlayer) return;
        if (m.slot() < 0 || m.slot() >= Loadout.FACES || !Float.isFinite(m.yaw()) || !Float.isFinite(m.pitch())) return;
        final long since = System.nanoTime();
        final Caster c = caster(p);
        final long tick = p.server.getTickCount();
        if (c.tick != tick) c.asked = 0;
        c.tick = tick;
        if (++c.asked > ANSWERED) return;
        if (c.asked > MOST || p.isSpectator() || !p.isAlive() || p.isSleeping()) {
            answer(p, new Press(m), new Tried(Answer.DROPPED, 0), since);
            return;
        }
        p.absRotateTo(net.minecraft.util.Mth.wrapDegrees(m.yaw()), net.minecraft.util.Mth.clamp(net.minecraft.util.Mth.wrapDegrees(m.pitch()), -90, 90));
        c.hits = 0;
        final Press press = new Press(m);
        final Tried t = attempt(p, press);
        if (KeptPresses.keeps(t, CantripConfig.castBuffer())) {
            c.kept.keep(m.slot(), press).ifPresent(was -> answer(p, was, new Tried(Answer.DROPPED, 0), 0));
            answer(p, press, new Tried(Answer.KEPT, t.waits()), since);
            return;
        }
        if (begun(t)) c.kept.forget(m.slot()).ifPresent(was -> answer(p, was, new Tried(Answer.DROPPED, 0), 0));
        answer(p, press, t, since);
        if (begun(t)) {
            staves.write(p);
            charges(p, c);
        }
    }

    private static boolean begun(final Tried t) {
        return t.answer() == Answer.CAST || t.answer() == Answer.CHANNEL;
    }

    private void answer(final ServerPlayer p, final Press press, final Tried t, final long since) {
        final int micros = since == 0 ? 0 : (int) Math.min(Integer.MAX_VALUE, (System.nanoTime() - since) / 1_000);
        final Caster c = caster(p);
        if (t.answer() != Answer.DROPPED && t.answer() != Answer.ENDED) c.last = new Last(press.asked(), t.answer(), t.waits(), micros, c.hits);
        send(p, new CastAnswer(press.asked().press(), t.answer(), t.waits(), micros));
    }

    private static final Tried NOT_ALLOWED = new Tried(Answer.NOT_ALLOWED, 0);

    /** Everything asked of a press, in order, and the cast if nothing stands against it. Nothing is spent before the last. */
    private Tried attempt(final ServerPlayer p, final Press press) {
        final CastRequest m = press.asked();
        staves.look(p);
        final boolean held = m.use() ? staves.inHand(p, m.hand()) : staves.inHand(p, InteractionHand.MAIN_HAND) || staves.inHand(p, InteractionHand.OFF_HAND);
        if (!held) return NOT_ALLOWED;
        final Caster c = caster(p);
        // One at a time: another face's waits as it does for the recovery, and the same one's adds nothing [contract 3.3].
        if (c.held != null) return c.held.press.asked().slot() == m.slot() ? new Tried(Answer.DROPPED, 0) : new Tried(Answer.RECOVERY, left(c.held.endsAt, HeddleApi.activities().clock(p)));
        final World w = worlds.at(p.serverLevel());
        final boolean spends = !(p.isCreative() && CantripConfig.current().creativeFree());
        final Battle.Ready ready = w.battle().ready(w.combatant(p), m.slot(), spends);
        if (ready.spell().isEmpty()) return new Tried(KeptPresses.of(ready.result()), ready.waits());
        final SpellShape shape = SpellShape.of(ready.spell().get());
        // The place comes before the wait: a click on a stint's vein is the vein's, whatever the staff would have said.
        if (claimed(p, m.use(), shape)) return new Tried(Answer.CLAIMED, 0);
        if (ready.result() != Battle.CastResult.CAST) return new Tried(KeptPresses.of(ready.result()), ready.waits());
        return ready.spell().get().held().isPresent() ? begin(p, c, press, w, ready.spell().get(), spends) : strike(p, w, m, spends, ready.spell().get(), shape);
    }

    /** The cast itself, once nothing else stands against it: a place to land, then the charge. */
    private static Tried strike(final ServerPlayer p, final World w, final CastRequest m, final boolean spends, final ResolvedSpell spell, final SpellShape shape) {
        if (spell.cast().read() instanceof Builtins.SummonSettings s) {
            if (!w.battle().mayStand(p.getUUID(), s.entity(), s.maxActive())) return new Tried(Answer.TOO_MANY, 0);
            if (!w.summonFits(p, s.entity())) return new Tried(Answer.NO_PLACE, 0);
        } else if (shape.surface() && !lands(p, shape)) return new Tried(Answer.NO_PLACE, 0);
        // Where it leaves the hand, which a blink's caster has gone from by the time it is cast.
        final Vec3 eye = p.getEyePosition();
        final Vec3 way = p.getLookAngle();
        final Battle.CastResult result = w.pressed(m.press(), () -> w.battle().cast(w.combatant(p), m.slot(), spends));
        if (result == Battle.CastResult.CAST) Shows.cast(p, eye, way, spell.spell(), shape.kind(), p);
        return new Tried(KeptPresses.of(result), 0);
    }

    /** @param shown whose client has shown it already, or null */
    private static void show(final ServerPlayer p, final ResolvedSpell spell, @Nullable final ServerPlayer shown) {
        Shows.cast(p, p.getEyePosition(), p.getLookAngle(), spell.spell(), SpellShape.of(spell).kind(), shown);
    }

    // ---- a spell that is held [contract 3.3; the sketch of 0.5.0, section 7] -------------------------------------------------

    private Tried begin(final ServerPlayer p, final Caster c, final Press press, final World w, final ResolvedSpell spell, final boolean spends) {
        // A stream pays as it opens, so its place is asked for here; a windup's is asked for when it is cast.
        final SpellShape shape = SpellShape.of(spell);
        if (spell.held().get() == Defs.Channel.STREAM && shape.surface() && !lands(p, shape)) return new Tried(Answer.NO_PLACE, 0);
        if (!(HeddleApi.activities().begin(p, BeginRequest.of(CHANNEL, spell.spell().toString())) instanceof Begun.Started s)) return new Tried(Answer.CLAIMED, 0);
        final Held h = new Held(press, spell, staves.data(p).orElseThrow(), spends, HeddleApi.activities().clock(p));
        h.activity = s.activity();
        if (spell.held().get() == Defs.Channel.STREAM) {
            final Battle.Opened o = w.pressed(press.asked().press(), () -> w.battle().open(w.combatant(p), press.asked().slot(), spends));
            if (o.stream().isEmpty()) {
                h.end();
                return new Tried(KeptPresses.of(o.result()), 0);
            }
            h.stream = o.stream();
            show(p, spell, p);
        }
        c.held = h;
        // Its own first pulse may have ended it (a script on the cast, the caster's death): what was told then found nothing of ours.
        if (!h.activity.running()) {
            over(p, c, true);
            return new Tried(Answer.DROPPED, 0);
        }
        final int ticks = spell.whole(StatDef.CAST_TIME, 1);
        if (h.stream.isEmpty()) h.shown = Shows.windUp(p, spell.spell(), ticks);
        return new Tried(Answer.CHANNEL, ticks);
    }

    /** Once a tick while one runs: what breaks it off, its pulses, its end. */
    private void advance(final ServerPlayer p, final Caster c) {
        final Held h = c.held;
        final CastRequest m = h.press.asked();
        staves.look(p);
        final boolean inHand = m.use() ? staves.inHand(p, m.hand()) : staves.inHand(p, InteractionHand.MAIN_HAND) || staves.inHand(p, InteractionHand.OFF_HAND);
        final World w = worlds.at(p.serverLevel());
        if (!inHand || !p.isAlive() || p.isSpectator() || p.isSleeping() || !staves.data(p).filter(h.staff::sameParts).isPresent()
                || w.battle().ready(w.combatant(p), m.slot(), h.spends).result() == Battle.CastResult.SILENCED) {
            over(p, c, true);
            return;
        }
        final long now = HeddleApi.activities().clock(p);
        if (h.stream.isPresent()) {
            while (c.held == h && h.nextPulse <= now && h.nextPulse < h.endsAt) {
                h.nextPulse += h.spell.whole(StatDef.PULSE, 1);
                w.battle().pulse(h.stream.get());
                show(p, h.spell, null);
            }
            if (c.held == h && now >= h.endsAt) over(p, c, false);
            return;
        }
        if (now < h.endsAt) return;
        c.held = null;
        h.end();
        c.hits = 0;
        final long since = System.nanoTime();
        final Optional<ResolvedSpell> spell = w.battle().resolve(p.getUUID(), m.slot());
        answer(p, h.press, spell.isEmpty() ? new Tried(Answer.ENDED, 1) : strike(p, w, m, h.spends, spell.get(), SpellShape.of(spell.get())), since);
        staves.write(p);
    }

    /** It is over with no cast: let go, run out, or broken off. */
    private void over(final ServerPlayer p, final Caster c, final boolean broken) {
        final Held h = c.held;
        c.held = null;
        h.end();
        h.stream.ifPresent(s -> worlds.at(p.serverLevel()).battle().close(s));
        staves.write(p);
        answer(p, h.press, new Tried(Answer.ENDED, broken ? 1 : 0), 0);
    }

    /** A button or a key is up: the spell it held is over, or the press that waited to be one is let go. An instant spell's press
     *  waits on, since its key is always up by then. */
    public void release(final ServerPlayer p, final int press) {
        final Caster c = casters.get(p.getUUID());
        if (c == null) return;
        if (c.held != null && c.held.press.asked().press() == press) {
            over(p, c, false);
            charges(p, c);
            return;
        }
        if (c.kept.isEmpty()) return;
        final Battle battle = worlds.at(p.serverLevel()).battle();
        c.kept.drop(x -> x.asked().press() == press && battle.resolve(p.getUUID(), x.asked().slot()).flatMap(ResolvedSpell::held).isPresent())
                .ifPresent(x -> answer(p, x, new Tried(Answer.DROPPED, 0), 0));
    }

    /** Whether a stint, or whatever stands above the spells' band, has the place this press is aimed at. */
    private static boolean claimed(final ServerPlayer p, final boolean use, final SpellShape shape) {
        final Optional<ClaimedInput> c;
        if (use) c = HeddleApi.inputClaims().under(p, PickButton.USE);
        else {
            final Aim.Ray r = Aim.ray(p.level(), p, p.getEyePosition(), p.getLookAngle(), Math.max(shape.range(), 1), 0);
            c = HeddleApi.inputClaims().atHit(p, hit(p, r), PickButton.USE);
        }
        return c.filter(x -> x.outranks(InputClaims.SPELL_BAND)).isPresent();
    }

    private static HitResult hit(final ServerPlayer p, final Aim.Ray r) {
        if (r.met().isPresent()) return new EntityHitResult(r.met().get().creature(), r.at());
        return r.block().map(b -> (HitResult) b).orElseGet(() -> BlockHitResult.miss(r.at(), p.getDirection(), net.minecraft.core.BlockPos.containing(r.at())));
    }

    /** Whether it has somewhere to land from where the player looks now. */
    private static boolean lands(final ServerPlayer p, final SpellShape s) {
        return switch (s.kind()) {
            case BLINK -> Aim.standing(p.level(), p, p.getEyePosition(), p.getLookAngle(), s.range()).isPresent();
            case BURST -> {
                final Aim.Ray r = Aim.ray(p.level(), p, p.getEyePosition(), p.getLookAngle(), s.range(), Aim.ASSIST);
                yield r.met().isPresent() || r.block().isPresent();
            }
            // It lies wherever the look ends, in the air too.
            case ZONE -> true;
            default -> Aim.place(p.level(), p, p.getEyePosition(), p.getLookAngle(), s.range()).isPresent();
        };
    }

    // ---- each tick ----------------------------------------------------------------------------------------------------------

    private void tick(final ServerLevel level) {
        for (final ServerPlayer p : List.copyOf(level.players())) {
            if (p instanceof FakePlayer) continue;
            final Caster c = caster(p);
            if (c.held != null) advance(p, c);
            if (!c.kept.isEmpty()) {
                if (!staves.inHand(p, InteractionHand.MAIN_HAND) && !staves.inHand(p, InteractionHand.OFF_HAND) || !p.isAlive()) {
                    for (final Press x : c.kept.clear()) answer(p, x, new Tried(Answer.DROPPED, 0), 0);
                } else {
                    c.hits = 0;
                    final long since = System.nanoTime();
                    c.kept.turn(x -> attempt(p, x), CantripConfig.castBuffer(), (x, t) -> answer(p, x, t, since));
                    staves.write(p);
                }
            }
            if (level.getGameTime() % 10 == 0 || c.view == null) view(p, c);
            charges(p, c);
        }
    }

    /** The staff as it works out on this player now: twice a second, since a bonus may hang on anything. */
    private void view(final ServerPlayer p, final Caster c) {
        final LoadoutView now = staves.bearing(p.getUUID()).isEmpty() ? LoadoutView.NONE : new LoadoutView(faces(p), Shows.wood(p.serverLevel(), p.getUUID()));
        if (now.equals(c.view)) return;
        c.view = now;
        send(p, now);
    }

    private List<FaceView> faces(final ServerPlayer p) {
        final List<FaceView> out = new ArrayList<>();
        final Battle battle = worlds.at(p.serverLevel()).battle();
        for (int i = 0; i < Loadout.FACES; i++) {
            final Optional<ResolvedSpell> r = battle.resolve(p.getUUID(), i);
            final int face = i;
            out.add(r.map(s -> new FaceView(Optional.of(s.spell()), staves.data(p).flatMap(d -> d.faces().get(face).glyph()), s.design(),
                    PartsValue.of(Cantrip.definitions()).colour(s.spell()), SpellShape.of(s), s.whole(StatDef.COOLDOWN, 0), s.whole(StatDef.RECOVERY, 0), Messages.Hold.of(s))).orElse(FaceView.EMPTY));
        }
        return out;
    }

    private void charges(final ServerPlayer p, final Caster c) {
        if (staves.bearing(p.getUUID()).isEmpty()) {
            c.charges = List.of();
            return;
        }
        final Battle battle = worlds.at(p.serverLevel()).battle();
        final ChargeBook book = staves.of(p.getUUID());
        final Tempo tempo = staves.tempo(p.getUUID());
        final long now = HeddleApi.activities().clock(p);
        final List<Long> moments = new ArrayList<>();
        final List<FaceCharges> faces = new ArrayList<>();
        for (int i = 0; i < Loadout.FACES; i++) {
            final Optional<ResolvedSpell> r = battle.resolve(p.getUUID(), i);
            final int max = r.map(s -> s.whole(StatDef.MAX_CHARGES, 0)).orElse(0);
            final ChargeBook.SpellState s = r.map(x -> book.state(x.spell())).orElse(new ChargeBook.SpellState(0, -1, 0));
            final int current = r.map(x -> book.current(x.spell(), max)).orElse(0);
            moments.addAll(List.of((long) current, (long) max, s.readyAt(), s.nextRecharge()));
            faces.add(new FaceCharges(current, max, left(s.readyAt(), now), s.nextRecharge() < 0 ? -1 : s.nextRecharge() == Long.MAX_VALUE ? -2 : left(s.nextRecharge(), now)));
        }
        moments.add(tempo.recoveryUntil());
        if (moments.equals(c.charges)) return;
        c.charges = moments;
        send(p, new Charges(faces, left(tempo.recoveryUntil(), now)));
    }

    private static int left(final long until, final long now) {
        return (int) Math.max(0, Math.min(Integer.MAX_VALUE / 2, until - now));
    }
}
