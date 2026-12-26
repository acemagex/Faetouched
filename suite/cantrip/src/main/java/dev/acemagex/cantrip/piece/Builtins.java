package dev.acemagex.cantrip.piece;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import dev.acemagex.cantrip.api.AimRule;
import dev.acemagex.cantrip.api.ChargeSelector;
import dev.acemagex.cantrip.api.EffectPiece;
import dev.acemagex.cantrip.api.PieceKind;
import dev.acemagex.cantrip.api.PieceReadEnv;
import dev.acemagex.cantrip.api.PieceRun;
import dev.acemagex.cantrip.api.Who;
import dev.acemagex.cantrip.engine.AreaKind;
import dev.acemagex.cantrip.engine.DeliveryRun;
import dev.acemagex.cantrip.engine.StatDef;
import dev.acemagex.heddle.api.Outcome;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.resources.ResourceLocation;

/**
 * Cantrip's built-in effect pieces (the contract, section 3.5; sketch 4): eight deliveries and nine effects. A setting
 * written in a piece call is used as written; where it is absent the piece reads the spell's stat (sketch 6.1).
 * Deliveries reach the world through the engine's {@link DeliveryRun}.
 */
public final class Builtins {

    private Builtins() {
    }

    public static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath("cantrip", path);
    }

    /** Registers every built-in piece. */
    public static void register(final BiConsumer<ResourceLocation, EffectPiece<?>> into) {
        into.accept(id("bolt"), new Bolt());
        into.accept(id("line"), new Line());
        into.accept(id("burst"), new Burst());
        into.accept(id("zone"), new Area(AreaKind.ZONE));
        into.accept(id("pool"), new Area(AreaKind.POOL));
        into.accept(id("summon"), new Summon());
        into.accept(id("chain"), new Chain());
        into.accept(id("blink"), new Blink());
        into.accept(id("self"), new Self());
        into.accept(id("damage"), new Damage());
        into.accept(id("status"), new Status());
        into.accept(id("remove_status"), new RemoveStatus());
        into.accept(id("ward"), new Ward());
        into.accept(id("heal"), new Heal());
        into.accept(id("cast"), new Cast());
        into.accept(id("restore_charges"), new RestoreCharges());
        into.accept(id("outcome"), new RunOutcome());
        into.accept(id("modify_hit"), new ModifyHit());
    }

    /** The pieces that may not stand inside a pulse (a status's pulse.do, a zone's or a pool's each_pulse): they leave something
     *  behind or cast, and a pulse spends no budget (sketch 6.5). */
    public static final Set<ResourceLocation> NOT_IN_PULSES = Set.of(id("cast"), id("zone"), id("pool"), id("summon"), id("blink"));

    /** Whether a piece runs this list of its at every pulse of its own, so that {@link #NOT_IN_PULSES} may not stand in it. */
    public static boolean pulses(final ResourceLocation piece, final String list) {
        return list.equals("each_pulse") && (piece.equals(id("zone")) || piece.equals(id("pool")));
    }

    /** The one piece a hit_pre trigger may run (sketch 6.2 step 5). */
    public static final ResourceLocation MODIFY_HIT = id("modify_hit");

    // ---- settings reading -------------------------------------------------------------------------------------------

    /** Reads optional settings, collecting the first error. Unknown keys are refused by the caller's key list. */
    static final class In {
        private final JsonObject json;
        private String error;

        In(final JsonObject json, final Set<String> allowed) {
            this.json = json;
            for (final String k : json.keySet()) {
                if (!allowed.contains(k)) {
                    fail("unknown setting \"" + k + "\" (it reads " + String.join(", ", allowed.stream().sorted().toList()) + ")");
                    break;
                }
            }
        }

        void fail(final String message) {
            if (error == null) error = message;
        }

        OptionalDouble number(final String key, final double min, final double max) {
            final JsonElement e = json.get(key);
            if (e == null) return OptionalDouble.empty();
            if (!(e instanceof JsonPrimitive p) || !p.isNumber()) {
                fail("\"" + key + "\" must be a number");
                return OptionalDouble.empty();
            }
            final double v = p.getAsDouble();
            if (!Double.isFinite(v) || v < min || v > max) {
                fail("\"" + key + "\" must lie between " + min + " and " + max + ", not " + v);
                return OptionalDouble.empty();
            }
            return OptionalDouble.of(v);
        }

        OptionalInt whole(final String key, final int min, final int max) {
            final OptionalDouble d = number(key, min, max);
            if (d.isEmpty()) return OptionalInt.empty();
            if (d.getAsDouble() != Math.rint(d.getAsDouble())) {
                fail("\"" + key + "\" must be a whole number");
                return OptionalInt.empty();
            }
            return OptionalInt.of((int) d.getAsDouble());
        }

        boolean bool(final String key, final boolean fallback) {
            final JsonElement e = json.get(key);
            if (e == null) return fallback;
            if (!(e instanceof JsonPrimitive p) || !p.isBoolean()) {
                fail("\"" + key + "\" must be true or false");
                return fallback;
            }
            return p.getAsBoolean();
        }

        Optional<ResourceLocation> id(final String key) {
            final JsonElement e = json.get(key);
            if (e == null) return Optional.empty();
            if (!(e instanceof JsonPrimitive p) || !p.isString()) {
                fail("\"" + key + "\" must be an ID");
                return Optional.empty();
            }
            final ResourceLocation r = ResourceLocation.tryParse(p.getAsString().contains(":") ? p.getAsString() : "cantrip:" + p.getAsString());
            if (r == null) fail("\"" + key + "\" is not an ID: " + p.getAsString());
            return Optional.ofNullable(r);
        }

        /** A word of small letters, digits and underscores. */
        Optional<String> word(final String key) {
            final JsonElement e = json.get(key);
            if (e == null) return Optional.empty();
            if (!(e instanceof JsonPrimitive p) || !p.isString() || !p.getAsString().matches("[a-z0-9_]{1,64}")) {
                fail("\"" + key + "\" must be a word of small letters, digits and underscores");
                return Optional.empty();
            }
            return Optional.of(p.getAsString());
        }

        <E extends Enum<E>> Optional<E> choice(final String key, final Class<E> type) {
            final JsonElement e = json.get(key);
            if (e == null) return Optional.empty();
            if (!(e instanceof JsonPrimitive p) || !p.isString()) {
                fail("\"" + key + "\" must be one of " + List.of(type.getEnumConstants()).toString().toLowerCase(Locale.ROOT));
                return Optional.empty();
            }
            try {
                return Optional.of(Enum.valueOf(type, p.getAsString().toUpperCase(Locale.ROOT)));
            } catch (final IllegalArgumentException x) {
                fail("\"" + key + "\" must be one of " + List.of(type.getEnumConstants()).toString().toLowerCase(Locale.ROOT) + ", not " + p.getAsString());
                return Optional.empty();
            }
        }

        /** Whom a piece reaches [contract 3.5]: "all" (the default), "allies", "enemies", or a list of self, ally and enemy. */
        Who who(final String key) {
            final JsonElement e = json.get(key);
            if (e == null) return Who.ALL;
            final String wrong = "\"" + key + "\" must be \"all\", \"allies\", \"enemies\" or a list of \"self\", \"ally\" and \"enemy\"";
            if (e instanceof JsonPrimitive p && p.isString()) {
                switch (p.getAsString()) {
                    case "all": return Who.ALL;
                    case "allies": return Who.ALLIES;
                    case "enemies": return Who.ENEMIES;
                    default: break;
                }
            } else if (e.isJsonArray() && !e.getAsJsonArray().isEmpty()) {
                final Set<Who.Relation> out = java.util.EnumSet.noneOf(Who.Relation.class);
                for (final JsonElement x : e.getAsJsonArray()) {
                    final String s = x instanceof JsonPrimitive p && p.isString() ? p.getAsString() : "";
                    for (final Who.Relation r : Who.Relation.values()) if (r.name().toLowerCase(Locale.ROOT).equals(s)) out.add(r);
                }
                if (out.size() == e.getAsJsonArray().size()) return new Who(out);
            }
            fail(wrong + ", not " + e);
            return Who.ALL;
        }

        JsonElement raw(final String key) {
            return json.get(key);
        }

        <S> DataResult<S> done(final S value) {
            return error == null ? DataResult.success(value) : DataResult.error(() -> error);
        }
    }

    /** The most a blink may write as its range; less than the other pieces. */
    public static final float MOST_BLINK = 128;

    /** The most a piece may write for each. */
    private static final double MOST_RANGE = 256, MOST_RADIUS = 32, MOST_SPEED = 10, MOST_KNOCKBACK = 16;

    static double either(final OptionalDouble setting, final PieceRun run, final ResourceLocation stat, final double fallback) {
        if (setting.isPresent()) return setting.getAsDouble();
        return upTo(stat, run.stat(stat).orElse(fallback));
    }

    /** A stat goes no further than a piece's own setting may: a radius of millions stops the server where it looks for whom it reaches. */
    public static double upTo(final ResourceLocation stat, final double value) {
        if (stat.equals(StatDef.RANGE)) return Math.min(value, MOST_RANGE);
        if (stat.equals(StatDef.RADIUS)) return Math.min(value, MOST_RADIUS);
        if (stat.equals(StatDef.SPEED)) return Math.min(value, MOST_SPEED);
        if (stat.equals(StatDef.KNOCKBACK)) return Math.clamp(value, -MOST_KNOCKBACK, MOST_KNOCKBACK);
        return value;
    }

    static DeliveryRun delivery(final PieceRun run) {
        if (run instanceof DeliveryRun d) return d;
        throw new IllegalStateException("a built-in delivery ran outside Cantrip's engine");
    }

    // ---- deliveries ---------------------------------------------------------------------------------------------------

    public record BoltSettings(OptionalDouble speed, OptionalDouble range, boolean gravity, int pierce, double spread) { }

    static final class Bolt implements EffectPiece<BoltSettings> {
        @Override public PieceKind kind() { return PieceKind.DELIVERY; }
        @Override public Set<String> openSettings() { return Set.of("spread", "pierce", "gravity", "speed"); }
        @Override public Set<String> children() { return Set.of("on_hit"); }
        @Override public Set<String> openChildren() { return Set.of("on_hit"); }

        @Override
        public DataResult<BoltSettings> read(final JsonObject s, final PieceReadEnv env) {
            final In in = new In(s, Set.of("speed", "range", "gravity", "pierce", "spread"));
            return in.done(new BoltSettings(in.number("speed", 0.01, MOST_SPEED), in.number("range", 1, MOST_RANGE), in.bool("gravity", false),
                    in.whole("pierce", 0, 16).orElse(0), in.number("spread", 0, 90).orElse(8)));
        }

        @Override
        public void run(final BoltSettings s, final PieceRun run) {
            final int n = (int) run.stat(StatDef.NUM_PROJECTILES).orElse(1);
            delivery(run).bolts(delivery(run).volley(n), s.spread(), either(s.speed(), run, StatDef.SPEED, 1.5), either(s.range(), run, StatDef.RANGE, 32),
                    s.gravity(), s.pierce(), "on_hit");
        }
    }

    public record LineSettings(OptionalDouble range, double width, int maxTargets, Who who) { }

    static final class Line implements EffectPiece<LineSettings> {
        @Override public PieceKind kind() { return PieceKind.DELIVERY; }
        @Override public Set<String> openSettings() { return Set.of("width"); }
        @Override public Set<String> children() { return Set.of("on_hit"); }
        @Override public Set<String> openChildren() { return Set.of("on_hit"); }

        @Override
        public DataResult<LineSettings> read(final JsonObject s, final PieceReadEnv env) {
            final In in = new In(s, Set.of("range", "width", "max_targets", "who"));
            return in.done(new LineSettings(in.number("range", 1, MOST_RANGE), in.number("width", 0, 8).orElse(0.5), in.whole("max_targets", 1, 256).orElse(256), in.who("who")));
        }

        @Override
        public void run(final LineSettings s, final PieceRun run) {
            final int cap = (int) run.stat(StatDef.NUM_TARGETS).orElse(s.maxTargets());
            delivery(run).line(either(s.range(), run, StatDef.RANGE, 24), s.width(), cap, s.who(), "on_hit");
        }
    }

    public record BurstSettings(OptionalDouble range, OptionalDouble radius, boolean needsSurface, Who who) { }

    static final class Burst implements EffectPiece<BurstSettings> {
        @Override public PieceKind kind() { return PieceKind.DELIVERY; }
        @Override public Set<String> children() { return Set.of("on_hit"); }
        @Override public Set<String> openChildren() { return Set.of("on_hit"); }

        @Override
        public DataResult<BurstSettings> read(final JsonObject s, final PieceReadEnv env) {
            final In in = new In(s, Set.of("range", "radius", "needs_surface", "who"));
            return in.done(new BurstSettings(in.number("range", 0, MOST_RANGE), in.number("radius", 0.5, MOST_RADIUS), in.bool("needs_surface", false), in.who("who")));
        }

        @Override
        public void run(final BurstSettings s, final PieceRun run) {
            delivery(run).burst(either(s.range(), run, StatDef.RANGE, 0), either(s.radius(), run, StatDef.RADIUS, 2), s.needsSurface(), s.who(), "on_hit");
        }
    }

    /** A chain [contract 3.5]: from the event's target, that creature first, then the nearest enemy within range of the
     *  last not yet reached, until enough are. For named effects and triggers: it needs a target to start from. Its jump is
     *  its own setting, never the spell's range. */
    public record ChainSettings(OptionalInt targets, double range) { }

    static final class Chain implements EffectPiece<ChainSettings> {
        @Override public PieceKind kind() { return PieceKind.DELIVERY; }
        @Override public Set<String> openSettings() { return Set.of("targets", "range"); }
        @Override public Set<String> children() { return Set.of("on_hit"); }
        @Override public Set<String> openChildren() { return Set.of("on_hit"); }

        @Override
        public DataResult<ChainSettings> read(final JsonObject s, final PieceReadEnv env) {
            final In in = new In(s, Set.of("targets", "range"));
            return in.done(new ChainSettings(in.whole("targets", 1, 64), in.number("range", 0.5, 64).orElse(5)));
        }

        @Override
        public void run(final ChainSettings s, final PieceRun run) {
            delivery(run).chain(s.targets().isPresent() ? s.targets().getAsInt() : Math.max(1, (int) run.stat(StatDef.NUM_TARGETS).orElse(3)), s.range(), "on_hit");
        }
    }

    /** @param kind whether it is a zone or a pool: the two have the same settings, and lie in different places */
    public record AreaSettings(AreaKind kind, OptionalDouble range, OptionalDouble radius, OptionalInt duration, OptionalInt pulse, Who who) { }

    /** {@code cantrip:zone} and {@code cantrip:pool}. */
    static final class Area implements EffectPiece<AreaSettings> {
        private final AreaKind kind;

        Area(final AreaKind kind) {
            this.kind = kind;
        }

        @Override public PieceKind kind() { return PieceKind.DELIVERY; }
        @Override public Set<String> openSettings() { return Set.of("radius", "duration", "pulse"); }
        @Override public Set<String> children() { return Set.of("each_pulse", "on_end"); }
        @Override public Set<String> openChildren() { return Set.of("each_pulse"); }

        @Override
        public DataResult<AreaSettings> read(final JsonObject s, final PieceReadEnv env) {
            final In in = new In(s, Set.of("range", "radius", "duration", "pulse", "who"));
            return in.done(new AreaSettings(kind, in.number("range", 0, MOST_RANGE), in.number("radius", 0.5, MOST_RADIUS), in.whole("duration", 1, 72000), in.whole("pulse", 1, 1200), in.who("who")));
        }

        @Override
        public void run(final AreaSettings s, final PieceRun run) {
            delivery(run).area(s.kind(), either(s.range(), run, StatDef.RANGE, 16), either(s.radius(), run, StatDef.RADIUS, 2),
                    s.duration().isPresent() ? s.duration().getAsInt() : (int) run.stat(StatDef.DURATION).orElse(100),
                    s.pulse().isPresent() ? s.pulse().getAsInt() : (int) run.stat(StatDef.PULSE).orElse(20), s.who(), "each_pulse", "on_end");
        }
    }

    public record SummonSettings(ResourceLocation entity, ResourceLocation element, OptionalInt maxActive) { }

    static final class Summon implements EffectPiece<SummonSettings> {
        @Override public PieceKind kind() { return PieceKind.DELIVERY; }

        @Override
        public DataResult<SummonSettings> read(final JsonObject s, final PieceReadEnv env) {
            final In in = new In(s, Set.of("entity", "element", "max_active"));
            final Optional<ResourceLocation> entity = in.id("entity");
            if (entity.isEmpty()) in.fail("a summon names its \"entity\"");
            final ResourceLocation element = in.id("element").orElse(id("physical"));
            if (!env.isElement(element)) in.fail("no element " + element);
            return in.done(new SummonSettings(entity.orElse(id("none")), element, in.whole("max_active", 1, 256)));
        }

        @Override
        public void run(final SummonSettings s, final PieceRun run) {
            delivery(run).summon(s.entity(), (int) run.stat(StatDef.NUM_SUMMONS).orElse(1), (int) run.stat(StatDef.MINION_HEALTH).orElse(20),
                    (int) run.stat(StatDef.MINION_DAMAGE).orElse(1), (int) run.stat(StatDef.MINION_DURATION).orElse(400), s.element(), s.maxActive());
        }
    }

    public record BlinkSettings(OptionalDouble range) { }

    static final class Blink implements EffectPiece<BlinkSettings> {
        @Override public PieceKind kind() { return PieceKind.DELIVERY; }

        @Override
        public DataResult<BlinkSettings> read(final JsonObject s, final PieceReadEnv env) {
            final In in = new In(s, Set.of("range"));
            return in.done(new BlinkSettings(in.number("range", 1, MOST_BLINK)));
        }

        @Override
        public void run(final BlinkSettings s, final PieceRun run) {
            delivery(run).blink(Math.min(MOST_BLINK, either(s.range(), run, StatDef.RANGE, 12)));
        }
    }

    static final class Self implements EffectPiece<Boolean> {
        @Override public PieceKind kind() { return PieceKind.DELIVERY; }
        @Override public Set<String> children() { return Set.of("do"); }
        @Override public Set<String> openChildren() { return Set.of("do"); }

        @Override
        public DataResult<Boolean> read(final JsonObject s, final PieceReadEnv env) {
            return new In(s, Set.of()).done(Boolean.TRUE);
        }

        @Override
        public void run(final Boolean s, final PieceRun run) {
            delivery(run).self("do");
        }
    }

    // ---- effects ------------------------------------------------------------------------------------------------------

    /** Damage: of one element if named, else once per damage type of the spell (sketch 6.2); the amount written, else
     *  the damage stat. */
    /** Whom a damage piece hits: the piece's target, or (in a trigger's action) the event's source, a retaliation. */
    public enum To { TARGET, SOURCE }

    /** Where a damage piece's push comes from: the hit's own place, or the caster. */
    public enum PushFrom { IMPACT, CASTER }

    public record DamageSettings(Optional<ResourceLocation> element, OptionalInt amount, boolean hitsCaster, To to, OptionalDouble knockback, PushFrom from) { }

    static final class Damage implements EffectPiece<DamageSettings> {
        @Override public PieceKind kind() { return PieceKind.EFFECT; }

        @Override
        public DataResult<DamageSettings> read(final JsonObject s, final PieceReadEnv env) {
            final In in = new In(s, Set.of("element", "amount", "hits_caster", "to", "knockback", "from"));
            final Optional<ResourceLocation> el = in.id("element");
            el.ifPresent(e -> { if (!env.isElement(e)) in.fail("no element " + e); });
            return in.done(new DamageSettings(el, in.whole("amount", 0, 100000), in.bool("hits_caster", false), in.choice("to", To.class).orElse(To.TARGET),
                    in.number("knockback", -MOST_KNOCKBACK, MOST_KNOCKBACK), in.choice("from", PushFrom.class).orElse(PushFrom.IMPACT)));
        }

        @Override
        public void run(final DamageSettings s, final PieceRun run) {
            final Optional<java.util.UUID> who = s.to() == To.SOURCE ? run.source() : run.target();
            if (who.isEmpty()) return;
            final int amount = (s.amount().isPresent() ? s.amount().getAsInt() : (int) run.stat(StatDef.DAMAGE).orElse(0)) * delivery(run).stacks();
            // The spell's own stat is for its own cast: a pulse and a triggered hit push only by what their piece says (contract 2.12).
            final double push = s.knockback().orElseGet(() -> run.paid() && !run.periodic() ? upTo(StatDef.KNOCKBACK, run.stat(StatDef.KNOCKBACK).orElse(0)) : 0);
            final Optional<net.minecraft.world.phys.Vec3> from = s.from() == PushFrom.CASTER ? delivery(run).casterAt() : run.point();
            if (s.element().isPresent()) {
                run.hit(who.get(), s.element().get(), amount, s.hitsCaster(), push, from);
                return;
            }
            delivery(run).hitEachType(who.get(), amount, s.hitsCaster(), push, from);
        }
    }

    public record StatusSettings(ResourceLocation status, int extraDuration) { }

    static final class Status implements EffectPiece<StatusSettings> {
        @Override public PieceKind kind() { return PieceKind.EFFECT; }
        @Override public Set<String> openSettings() { return Set.of("extra_duration"); }

        @Override
        public DataResult<StatusSettings> read(final JsonObject s, final PieceReadEnv env) {
            final In in = new In(s, Set.of("status", "extra_duration"));
            final Optional<ResourceLocation> st = in.id("status");
            if (st.isEmpty()) in.fail("a status piece names its \"status\"");
            st.ifPresent(x -> { if (!env.isStatus(x)) in.fail("no status " + x); });
            return in.done(new StatusSettings(st.orElse(id("none")), in.whole("extra_duration", 0, 72000).orElse(0)));
        }

        @Override
        public void run(final StatusSettings s, final PieceRun run) {
            run.target().ifPresent(t -> run.applyStatus(t, s.status(), s.extraDuration()));
        }
    }

    public record RemoveSettings(ResourceLocation status) { }

    static final class RemoveStatus implements EffectPiece<RemoveSettings> {
        @Override public PieceKind kind() { return PieceKind.EFFECT; }

        @Override
        public DataResult<RemoveSettings> read(final JsonObject s, final PieceReadEnv env) {
            final In in = new In(s, Set.of("status"));
            final Optional<ResourceLocation> st = in.id("status");
            if (st.isEmpty()) in.fail("a remove_status piece names its \"status\"");
            st.ifPresent(x -> { if (!env.isStatus(x)) in.fail("no status " + x); });
            return in.done(new RemoveSettings(st.orElse(id("none"))));
        }

        @Override
        public void run(final RemoveSettings s, final PieceRun run) {
            run.target().ifPresent(t -> run.removeStatus(t, s.status()));
        }
    }

    /** {@code upTo}: shields fill up to a number and do not add on [contract, "Ways of writing that need no rule"]. */
    public record WardSettings(OptionalInt amount, OptionalInt upTo) { }

    static final class Ward implements EffectPiece<WardSettings> {
        @Override public PieceKind kind() { return PieceKind.EFFECT; }

        @Override
        public DataResult<WardSettings> read(final JsonObject s, final PieceReadEnv env) {
            final In in = new In(s, Set.of("amount", "up_to"));
            return in.done(new WardSettings(in.whole("amount", 0, 64), in.whole("up_to", 1, 64)));
        }

        @Override
        public void run(final WardSettings s, final PieceRun run) {
            run.target().ifPresent(t -> run.ward(t, s.amount().orElseGet(() -> (int) run.stat(StatDef.WARD).orElse(1)), s.upTo()));
        }
    }

    public record AmountSettings(OptionalDouble amount) { }

    static final class Heal implements EffectPiece<AmountSettings> {
        @Override public PieceKind kind() { return PieceKind.EFFECT; }

        @Override
        public DataResult<AmountSettings> read(final JsonObject s, final PieceReadEnv env) {
            final In in = new In(s, Set.of("amount"));
            return in.done(new AmountSettings(in.number("amount", 0, 100000)));
        }

        @Override
        public void run(final AmountSettings s, final PieceRun run) {
            run.target().ifPresent(t -> run.heal(t, either(s.amount(), run, StatDef.HEAL, 0)));
        }
    }

    /** A free cast [contract 3.5]: from the target's place (or the point, or the caster), aimed by a rule within range. One
     *  aimed at the target itself comes from the caster unless it says otherwise. */
    public enum From { TARGET, POINT, CASTER }

    public record CastSettings(ResourceLocation spell, AimRule aim, double range, From from) { }

    static final class Cast implements EffectPiece<CastSettings> {
        @Override public PieceKind kind() { return PieceKind.EFFECT; }

        @Override
        public DataResult<CastSettings> read(final JsonObject s, final PieceReadEnv env) {
            final In in = new In(s, Set.of("spell", "aim", "range", "from"));
            final Optional<ResourceLocation> spell = in.id("spell");
            if (spell.isEmpty()) in.fail("a cast names its \"spell\"");
            spell.ifPresent(x -> { if (!env.isSpell(x)) in.fail("no spell " + x); });
            final AimRule aim = in.choice("aim", AimRule.class).orElse(AimRule.NEAREST_ENEMY);
            return in.done(new CastSettings(spell.orElse(id("none")), aim, in.number("range", 1, 128).orElse(12),
                    in.choice("from", From.class).orElse(aim == AimRule.AT_TARGET ? From.CASTER : From.TARGET)));
        }

        @Override
        public void run(final CastSettings s, final PieceRun run) {
            final Optional<net.minecraft.world.phys.Vec3> at = switch (s.from()) {
                case TARGET -> run.target().flatMap(run::place).or(run::point);
                case POINT -> run.point();
                case CASTER -> run.place(run.caster());
            };
            if (at.isEmpty()) return;
            final Set<java.util.UUID> exclude = run.target().map(Set::of).orElse(Set.of());
            run.freeCast(s.spell(), at.get(), exclude, s.aim(), s.range());
        }
    }

    public record RestoreSettings(ChargeSelector which, OptionalInt amount) { }

    static final class RestoreCharges implements EffectPiece<RestoreSettings> {
        @Override public PieceKind kind() { return PieceKind.EFFECT; }

        @Override
        public DataResult<RestoreSettings> read(final JsonObject s, final PieceReadEnv env) {
            final In in = new In(s, Set.of("spell", "tag", "amount"));
            final Optional<ResourceLocation> spell = in.id("spell");
            final Optional<ResourceLocation> tag = in.id("tag");
            if (spell.isPresent() && tag.isPresent()) in.fail("name a \"spell\" or a \"tag\", not both");
            spell.ifPresent(x -> { if (!env.isSpell(x)) in.fail("no spell " + x); });
            final JsonElement amount = in.raw("amount");
            final OptionalInt n = amount != null && amount.isJsonPrimitive() && amount.getAsJsonPrimitive().isString() && "all".equals(amount.getAsString())
                    ? OptionalInt.empty() : in.whole("amount", 1, 1000);
            return in.done(new RestoreSettings(spell.isPresent() && tag.isPresent() ? ChargeSelector.ALL : new ChargeSelector(spell, tag), amount == null ? OptionalInt.of(1) : n));
        }

        @Override
        public void run(final RestoreSettings s, final PieceRun run) {
            run.restoreCharges(s.which(), s.amount());
        }
    }

    public enum Subject { TARGET, CASTER }

    public record OutcomeSettings(Outcome outcome, Subject subject) { }

    static final class RunOutcome implements EffectPiece<OutcomeSettings> {
        @Override public PieceKind kind() { return PieceKind.EFFECT; }

        @Override
        public DataResult<OutcomeSettings> read(final JsonObject s, final PieceReadEnv env) {
            final In in = new In(s, Set.of("outcome", "subject"));
            final JsonElement o = in.raw("outcome");
            if (o == null) in.fail("an outcome piece holds a Heddle \"outcome\"");
            final Subject subject = in.choice("subject", Subject.class).orElse(Subject.TARGET);
            if (o == null) return in.done(null);
            return env.rules().outcome(o).flatMap(out -> in.done(new OutcomeSettings(out, subject)));
        }

        @Override
        public void run(final OutcomeSettings s, final PieceRun run) {
            final Optional<java.util.UUID> who = s.subject() == Subject.CASTER ? Optional.of(run.caster()) : run.target();
            who.ifPresent(w -> run.outcome(s.outcome(), w));
        }
    }

    public record ModifySettings(int percent, boolean cancel) { }

    static final class ModifyHit implements EffectPiece<ModifySettings> {
        @Override public PieceKind kind() { return PieceKind.EFFECT; }

        @Override
        public DataResult<ModifySettings> read(final JsonObject s, final PieceReadEnv env) {
            final In in = new In(s, Set.of("percent", "cancel"));
            return in.done(new ModifySettings(in.whole("percent", -100, 1000).orElse(0), in.bool("cancel", false)));
        }

        @Override
        public void run(final ModifySettings s, final PieceRun run) {
            if (s.cancel()) run.cancelHit();
            else run.modifyHit(s.percent());
        }
    }
}
