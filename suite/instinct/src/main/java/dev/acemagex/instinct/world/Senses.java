package dev.acemagex.instinct.world;

import com.google.gson.JsonParser;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.SmallBodies;
import dev.acemagex.instinct.core.Mind;
import dev.acemagex.instinct.core.json.Json;
import dev.acemagex.instinct.way.Line;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * How each fact of the shelf is read from the world. A fact is read when a door asks for it and at most every so many
 * ticks (its rate); between two readings the last one stands. One creature's own: it remembers what it read.
 */
final class Senses implements Mind.Source {
    /** What nobody is far as; the shelf's own number. */
    private static final double NOBODY = 999;
    /** Ticks over which it sees how fast someone goes, and that may pass unseen. */
    private static final int WATCHED = 5;
    private static final int WATCHED_MISS = 2;

    private interface Reader {
        /** @param before what it was at the last reading; null before the first */
        Object read(Life life, Json.Obj fact, Object before);
    }

    private record Sense(int every, Reader reader) {
    }

    private static final Map<String, Sense> KNOWN = new HashMap<>();

    static {
        KNOWN.put("player_near", new Sense(4, Senses::player));
        KNOWN.put("distance", new Sense(1, (l, f, was) -> {
            final Vec3 to = l.where(f.get("to"));
            final Vec3 from = f.get("from") == null ? l.mob.position() : l.where(f.get("from"));
            return to == null || from == null ? NOBODY : Math.min(NOBODY, to.distanceTo(from));
        }));
        KNOWN.put("closing", new Sense(1, (l, f, was) -> l.senses.closing(l, f)));
        KNOWN.put("rise", new Sense(1, (l, f, was) -> {
            final Vec3 to = l.where(f.get("to"));
            return to == null ? 0.0 : to.y - l.mob.getY();
        }));
        KNOWN.put("facing_off", new Sense(1, (l, f, was) -> {
            final Vec3 to = l.where(f.get("to"));
            return to == null ? 180.0 : off(l.mob, to);
        }));
        KNOWN.put("told", new Sense(1, (l, f, was) -> l.kept.told.contains(String.valueOf(f.get("word")))));
        KNOWN.put("caller", new Sense(1, (l, f, was) -> l.kept.caller != null && l.someone(l.kept.caller.toString()) != null ? l.kept.caller.toString() : null));
        KNOWN.put("airborne", new Sense(1, (l, f, was) -> (double) Math.min(200, l.airborne)));
        KNOWN.put("fell", new Sense(1, (l, f, was) -> Math.min(30, l.fell)));
        KNOWN.put("own_speed", new Sense(1, (l, f, was) -> l.speed));
        KNOWN.put("health_share", new Sense(1, (l, f, was) -> l.mob.getMaxHealth() <= 0 ? 0.0 : (double) (l.mob.getHealth() / l.mob.getMaxHealth())));
        KNOWN.put("since_hurt", new Sense(1, (l, f, was) -> (double) Math.min(999, l.sinceHurt())));
        KNOWN.put("since_hunted", new Sense(1, (l, f, was) -> (double) Math.min(999, l.sinceHunted())));
        KNOWN.put("since_struck", new Sense(1, (l, f, was) -> (double) Math.min(999, l.age - l.struckAt)));
        KNOWN.put("light", new Sense(10, (l, f, was) -> (double) l.mob.level().getMaxLocalRawBrightness(l.mob.blockPosition())));
        KNOWN.put("depth", new Sense(2, (l, f, was) -> Math.min(8.0, Math.max(l.mob.getFluidHeight(FluidTags.WATER), l.mob.getFluidHeight(FluidTags.LAVA)))));
        KNOWN.put("area_empty", new Sense(1, (l, f, was) -> (double) Math.min(999, l.empty())));
        KNOWN.put("home", new Sense(20, (l, f, was) -> l.kept.home == null ? null : Life.place(l.kept.home)));
        KNOWN.put("going", new Sense(1, (l, f, was) -> l.going()));
        KNOWN.put("ahead", new Sense(1, (l, f, was) -> l.ahead()));
        KNOWN.put("crossing", new Sense(1, (l, f, was) -> l.offer == null ? "none" : l.offer.way));
        KNOWN.put("stage", new Sense(1, (l, f, was) -> l.stage()));
        KNOWN.put("landed", new Sense(1, (l, f, was) -> l.landed));
        KNOWN.put("clear_ahead", new Sense(2, (l, f, was) -> {
            final double turn = Math.toRadians(l.mob.getYRot());
            return new Ground(l.mob).look(-Math.sin(turn), Math.cos(turn), 32, Line.Steep.NEVER).far();
        }));
        KNOWN.put("in_hand", new Sense(1, (l, f, was) -> l.grip.who() == null ? null : l.grip.who().getStringUUID()));
        KNOWN.put("hurt_by", new Sense(1, (l, f, was) -> Math.min(40.0, l.grip.dealtBy(l.whom(f.get("who"))))));
        KNOWN.put("wall_near", new Sense(20, (l, f, was) -> {
            final Vec3 at = Grip.wall(l.mob, Mth.ceil(l.number(f.get("height"), 1)), l.number(f.get("within"), 0));
            return at == null ? null : Life.place(at);
        }));
        KNOWN.put("spot", new Sense(20, (l, f, was) -> l.senses.spots.computeIfAbsent(f, k -> Spots.of(l, k)).read()));
        KNOWN.put("find", KNOWN.get("spot"));
        KNOWN.put("my_turn", new Sense(1, (l, f, was) -> l.member == null || l.member.turn(String.valueOf(f.get("attack")))));
        KNOWN.put("my_part", new Sense(1, (l, f, was) -> l.member == null ? "none" : l.member.part()));
        KNOWN.put("my_place", new Sense(1, (l, f, was) -> l.member == null ? null : l.member.place()));
        KNOWN.put("leader", new Sense(1, (l, f, was) -> l.member == null ? null : l.member.leader()));
        KNOWN.put("group_size", new Sense(1, (l, f, was) -> l.member == null ? 1.0 : l.member.size()));
        KNOWN.put("helpers", new Sense(1, (l, f, was) -> l.member == null ? 0.0 : (double) l.member.helpers()));
        KNOWN.put("dismissed", new Sense(1, (l, f, was) -> l.kept.leaves));
        KNOWN.put("way_off", new Sense(10, (l, f, was) -> Summons.wayOff(l, l.number(f.get("within"), 16), was)));
        KNOWN.put("leader_lost", new Sense(1, (l, f, was) -> l.member == null ? 999.0 : l.member.lost()));
        KNOWN.put("since_call", new Sense(1, (l, f, was) -> l.member == null ? 999.0 : l.member.since(String.valueOf(f.get("call")))));
        KNOWN.put("rule", new Sense(2, (l, f, was) -> l.senses.rule(l, f)));
    }

    static boolean known(final String type) {
        return KNOWN.containsKey(type);
    }

    private record Was(Object value, int at) {
    }

    /** Where someone was. */
    private record Spot(UUID who, int at, Vec3 place) {
    }

    private final Life life;
    private final Map<String, Was> was = new HashMap<>();
    private final Map<Json.Obj, Object> rules = new HashMap<>();
    private final Map<Json.Obj, Deque<Spot>> gaps = new HashMap<>();
    private final Map<Json.Obj, Spots> spots = new HashMap<>();
    /** Every reading of the world it made, for the count a test asks for. */
    int readings;

    Senses(final Life life) {
        this.life = life;
    }

    /** Another tree: what was read was the old one's. */
    void forget() {
        was.clear();
        rules.clear();
        gaps.clear();
        stops();
        spots.clear();
    }

    /** What its looks for the place of a fact took so far, for a row: places, and nanoseconds. */
    long[] spotted(final String name) {
        final Spots s = spots.get(life.grown.tree().facts.get(name));
        return s == null ? new long[2] : new long[] {s.saw, s.took};
    }

    /** It looks for no place any more until it is asked again. */
    void stops() {
        spots.values().forEach(Spots::stop);
    }

    @Override
    public Object read(final String name) {
        final Json.Obj fact = life.grown.tree().facts.get(name);
        final Sense s = KNOWN.get(String.valueOf(fact.get("type")));
        final Was last = was.get(name);
        if (last != null && life.age - last.at() < s.every()) return last.value();
        readings++;
        final Object v = s.reader().read(life, fact, last == null ? null : last.value());
        was.put(name, new Was(v, life.age));
        return v;
    }

    /**
     * Its own last step and what they did over a few ticks, each along the line between them. Theirs is from places: the
     * server knows no speed of a player's own walking, and a player's places come unevenly. Its own is known at once.
     */
    private double closing(final Life l, final Json.Obj f) {
        final Deque<Spot> seen = gaps.computeIfAbsent(f, k -> new ArrayDeque<>());
        final LivingEntity to = l.whom(f.get("to"));
        // another one, or a while in which nobody asked: what it saw says nothing of now
        if (to == null || !seen.isEmpty() && (!seen.getLast().who().equals(to.getUUID()) || l.age - seen.getLast().at() > WATCHED_MISS)) seen.clear();
        if (to == null) return 0;
        seen.addLast(new Spot(to.getUUID(), l.age, to.position()));
        while (l.age - seen.getFirst().at() > WATCHED) seen.removeFirst();
        final int over = Math.max(1, l.age - seen.getFirst().at());
        final Vec3 theirs = to.position().subtract(seen.getFirst().place()).scale(1.0 / over);
        final Vec3 line = to.position().subtract(l.mob.position()).normalize();
        return Mth.clamp(l.moved.subtract(theirs).dot(line), -1, 1);
    }

    /** Degrees between a creature's heading and a point, 0 to 180. */
    static double off(final Entity e, final Vec3 to) {
        final double want = Math.toDegrees(Mth.atan2(to.z - e.getZ(), to.x - e.getX())) - 90;
        return Math.abs(Mth.wrapDegrees(want - e.getYRot()));
    }

    /** Someone this creature may hunt: alive, not one who cannot be hurt, and not one too small for it to notice. */
    static boolean fair(final Mob mob, final ServerPlayer p) {
        return p.isAlive() && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(p) && !p.isInvulnerable() && !SmallBodies.overlooks(mob, p);
    }

    private static Object player(final Life l, final Json.Obj f, final Object before) {
        final double stands = l.number(f.get("stands"), 0);
        final double crouches = l.number(f.get("crouches"), 0);
        final double behind = l.number(f.get("behind"), crouches);
        final double keeps = l.number(f.get("keeps_within"), 0);
        // whom its group hunts comes before anyone it would find for itself
        if (l.member != null && l.member.shared() instanceof ServerPlayer p && fair(l.mob, p) && p.distanceTo(l.mob) <= Math.max(stands, keeps) && l.inArea(p.position())) return p.getStringUUID();
        if (before != null && l.someone(String.valueOf(before)) instanceof ServerPlayer p && fair(l.mob, p) && p.distanceTo(l.mob) <= keeps && l.inArea(p.position())) return before;
        ServerPlayer best = null;
        double least = Double.MAX_VALUE;
        for (final ServerPlayer p : l.level().players()) {
            final double d = p.distanceTo(l.mob);
            if (d >= least || d > Math.max(stands, crouches) || !fair(l.mob, p)) continue;
            if (d > (!p.isCrouching() ? stands : off(l.mob, p.position()) > 90 ? behind : crouches) || !l.inArea(p.position())) continue;
            best = p;
            least = d;
        }
        return best == null ? null : best.getStringUUID();
    }

    /** A Heddle rule asked about the creature, or about someone. Read once for each tree; Heddle binds it to its type late. */
    private Object rule(final Life l, final Json.Obj f) {
        final boolean yes = f.get("condition") != null;
        final Object rule = rules.computeIfAbsent(f, k -> {
            final var json = JsonParser.parseString(Json.write(yes ? k.get("condition") : k.get("quantity")));
            return yes ? HeddleApi.rules().condition(json).getOrThrow() : HeddleApi.rules().quantity(json).getOrThrow();
        });
        final LivingEntity about = f.get("about") == null ? l.mob : l.whom(f.get("about"));
        if (about == null) return yes ? (Object) Boolean.FALSE : (Object) 0.0;
        final RuleContext ctx = RuleContext.of(l.mob.level()).entity(about).position(BlockPos.containing(about.position())).build();
        return rule instanceof Condition c ? (Object) c.test(ctx).passed() : (Object) ((Quantity) rule).value(ctx);
    }

    /** A name of a creature as the mind keeps it, read back: null for a text that is none. */
    static UUID uuid(final String s) {
        try {
            return UUID.fromString(s);
        } catch (final IllegalArgumentException ex) {
            return null;
        }
    }
}
