package dev.acemagex.instinct.core.group;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;

/**
 * Creatures that hunt one prey together (docs/engine.md, "Groups"): who leads, what each does while it does not strike,
 * what they call, and what becomes of them once the leader is dead. It moves nobody: it says a part and a place, and
 * each creature's own tree decides. Whose turn it is to strike is {@link Turns}'.
 */
public final class Pack {
    /** A spot on the ground, seen from above. */
    public record Spot(double x, double z) {
        /** How far off another one is. */
        public double to(final Spot o) {
            return Math.hypot(o.x - x, o.z - z);
        }

        Spot on(final double dx, final double dz, final double far) {
            return new Spot(x + dx * far, z + dz * far);
        }
    }

    /** The prey now: where it is, which way it looks (a vector of length 1), and how it moves in a tick. */
    public record Prey(Spot at, double lookX, double lookZ, double goesX, double goesZ) {
    }

    /** What the pack may ask of the land. The second question costs the more, and is asked only of whom it would send. */
    public interface Land {
        /** Whether a member of the pack can stand there, about as high as the prey. */
        boolean stands(Spot at);

        /** Whether this one can, about as high as it stands itself: it runs off from there, or steps aside. */
        boolean stands(UUID who, Spot at);

        /** Whether this one can get there. */
        boolean reaches(UUID who, Spot at);
    }

    /** What one does while it does not strike: a name, where, and since which tick. */
    public record Part(String name, Spot at, int since) {
    }

    /** A call to be heard now: whose, its name (or its attack's), and its sound. */
    public record Call(UUID who, String name, String sound) {
    }

    private static final class Member {
        final UUID id;
        final String kind;
        Spot at;
        Part part;
        int place = -1;
        int round = 1; // which way it goes round
        int feinted = Integer.MIN_VALUE;
        Turns own; // those of a prey of its own; null for the pack's
        boolean hunts = true; // the pack's prey, and no other

        Member(final UUID id, final String kind, final Spot at) {
            this.id = id;
            this.kind = kind;
            this.at = at;
        }
    }

    private record Due(int at, Call call) {
    }

    /** Places in one ring round the prey, counted from the leader's side. */
    static final int RING = 8;
    /** The places left empty on each side of the one nearest the leader. */
    private static final int GAP = 1;
    /** How near the way of an attack that fills the room nobody else may stand, and how far beyond the prey that goes. */
    private static final double LANE = 3;
    private static final double BEYOND = 6;
    /** A prey that runs this straight at the leader is not cut off: the cosine of a place and a half round. */
    private static final double OPEN_SIDE = Math.cos(1.5 * 2 * Math.PI / RING);

    private Group group;
    private Turns turns;
    private final DoubleSupplier chance;
    private final Map<UUID, Member> members = new LinkedHashMap<>();
    private final List<Due> due = new ArrayList<>();
    private UUID leader;
    private double leaderHealth = 1;
    private boolean hunting;
    private boolean disorder;
    private int lost;
    private int now;
    private UUID cleared; // for whom the way was last cleared
    private UUID caller; // who called the hunt itself, and when
    private int called;

    /** Ticks for which one that has called the hunt itself is not heard again as it begins. */
    private static final int HEARD = 20;

    /** A pack with no members yet, made at a tick. {@code turns} are the prey's own, shared by every pack that hunts it. */
    public Pack(final Group group, final Turns turns, final DoubleSupplier chance, final int now) {
        this.now = now;
        this.group = group;
        this.turns = turns;
        this.chance = chance;
    }

    /** Its file has other numbers from now on, and names the same creatures. */
    public void tune(final Group next) {
        group = next;
    }

    /** One joins; the kind the file names as leader leads, else the first. False for a kind the file does not name. */
    public boolean join(final UUID who, final String kind, final Spot at) {
        if (!group.kinds().contains(kind)) return false;
        members.putIfAbsent(who, new Member(who, kind, at));
        if (disorder) return true;
        if (leader == null || kind.equals(group.leads()) && !group.leads().equals(members.get(leader).kind)) leader = who;
        return true;
    }

    /** One is gone, dead or not: a leader that died leaves disorder behind it, for good. One that only left is followed by the next. */
    public void leave(final UUID who, final boolean died) {
        final Turns its = turns(who);
        if (members.remove(who) == null) return;
        its.takeBack(who);
        its.end(who);
        due.removeIf(d -> d.call().who().equals(who));
        final boolean led = who.equals(leader);
        if (led) {
            leader = null;
            leaderHealth = 1;
        }
        if (!led || !died) {
            if (led) for (final Member m : members.values()) if (leader == null || m.kind.equals(group.leads()) && !members.get(leader).kind.equals(group.leads())) leader = m.id;
            if (members.size() == 1 && !disorder) partless(members.values().iterator().next()); // what it did beside the others is over
            return;
        }
        fall();
    }

    /** It falls into disorder, for good: its leader died, or one that it hunted beside. */
    public void fall() {
        if (disorder) return; // it does not scatter anew
        leader = null;
        leaderHealth = 1;
        disorder = true;
        lost = now;
        due.clear();
        for (final Member m : members.values()) {
            turns(m.id).takeBack(m.id);
            partless(m);
            call(now, m.id, "lost");
        }
    }

    /** The hunt begins: the leader calls, or without one of the kind that leads whoever sensed the prey; each other answers once. */
    public void hunt(final UUID first) {
        if (disorder || hunting || !members.containsKey(first)) return;
        hunting = true;
        final Member lead = lead();
        final UUID who = lead == null ? first : lead.id;
        if (!who.equals(caller) || now - called > HEARD) call(now, who, "hunt");
        int at = now;
        for (final Member m : members.values()) {
            if (m.id.equals(who)) continue;
            at += group.answers.at(chance.getAsDouble());
            call(at, m.id, "answer");
        }
    }

    /** The hunt is over: no parts and no turns, and the next one is called anew. */
    public void over() {
        hunting = false;
        due.removeIf(d -> !(called == now && d.call().who().equals(caller) && d.call().name().equals("hunt"))); // whoever called it itself is heard all the same
        for (final Member m : members.values()) {
            turns(m.id).takeBack(m.id);
            partless(m);
        }
    }

    private static void partless(final Member m) {
        m.part = null;
        m.place = -1;
    }

    /** It turns to another prey, whose turns these are: what is left of the last hunt is over. */
    public void against(final Turns its) {
        if (turns == its) return;
        over();
        turns = its;
        cleared = null;
    }

    /** One of it hunts a prey of its own, whose turns these are; null for the pack's again. An attack under way is left to its end. */
    public void on(final UUID who, final Turns its) {
        final Member m = members.get(who);
        if (m == null || m.own == its) return;
        turns(who).takeBack(who);
        m.own = its;
    }

    /** Whether one of it hunts the pack's prey now: one that does not has no part, and keeps no place from those who do. */
    public void hunts(final UUID who, final boolean does) {
        final Member m = members.get(who);
        if (m != null) m.hunts = does;
    }

    /** The turns a member waits for. */
    public Turns turns(final UUID who) {
        final Member m = members.get(who);
        return m == null || m.own == null ? turns : m.own;
    }

    /** The leader if it is of the kind that leads. One that leads for want of another hunts with the rest. */
    private Member lead() {
        final Member m = leader == null ? null : members.get(leader);
        return m != null && m.kind.equals(group.leads()) ? m : null;
    }

    public UUID leader() {
        return leader;
    }

    public int size() {
        return members.size();
    }

    /** Ticks since the leader died, or -1. */
    public int lost() {
        return disorder ? now - lost : -1;
    }

    /** What it does while it does not strike; null when it hunts for itself, or strikes. */
    public Part part(final UUID who) {
        final Member m = members.get(who);
        return m == null ? null : m.part;
    }

    /** The leader's health as a share: below the file's, the room is the angry one. */
    public void health(final double share) {
        leaderHealth = share;
    }

    /** It would strike now, with what openings it sees and how far off the prey is. */
    public void wish(final UUID who, final String attack, final Collection<String> openings, final double gap) {
        final Member m = members.get(who);
        final Group.Attack a = m == null ? null : group.attack(m.kind, attack);
        if (a == null || scattering()) return;
        turns(who).wish(new Turns.Wish(who, a, group, room(a), group.points(openings) + a.points(), gap));
    }

    /** With no leader left, one at a time; angry, more than calm. */
    private double room(final Group.Attack a) {
        if (disorder) return a.weight();
        return leader != null && leaderHealth < group.angryBelow ? group.roomAngry : group.room;
    }

    /** Whether it may begin this attack now. */
    public boolean may(final UUID who, final String attack) {
        final Member m = members.get(who);
        final Group.Attack a = m == null ? null : group.attack(m.kind, attack);
        return a != null && turns(who).given(who) == a;
    }

    /** It begins the attack it was given, and is heard; false when it has no turn, or one for another attack. */
    public boolean begin(final UUID who, final String attack) {
        final Member m = members.get(who);
        final Group.Attack a = m == null ? null : group.attack(m.kind, attack);
        if (!may(who, attack) || !turns(who).begin(who)) return false;
        partless(m);
        if (a.sound() != null) due.add(new Due(now, new Call(who, attack, a.sound())));
        return true;
    }

    private boolean scattering() {
        return disorder && now - lost < group.scatter;
    }

    /** Once a tick, before {@link #look} and {@link #calls}. */
    public void tick(final int t) {
        now = t;
    }

    /** Where a member stands now. */
    public void at(final UUID who, final Spot at) {
        final Member m = members.get(who);
        if (m != null) m.at = at;
    }

    /** The calls that are due, each once. */
    public List<Call> calls() {
        final List<Call> out = new ArrayList<>();
        due.removeIf(d -> {
            if (d.at() > now) return false;
            out.add(d.call());
            return true;
        });
        return out;
    }

    /** A member is heard now, by the group's sound for this call. */
    public void call(final UUID who, final String name) {
        if (!members.containsKey(who)) return;
        call(now, who, name);
        if (!name.equals("hunt")) return;
        caller = who;
        called = now;
    }

    private void call(final int at, final UUID who, final String name) {
        final String sound = group.calls.get(name);
        if (sound != null) due.add(new Due(at, new Call(who, name, sound)));
    }

    // ---- the parts ----

    /** Whether a look would give nobody anything: one alone does as its tree says, and so does each once a dead leader's pack has scattered. */
    public boolean idle() {
        return disorder ? !scattering() && members.values().stream().allMatch(m -> m.part == null) : members.size() < 2;
    }

    /** Whether to {@link #look} at once: an attack that fills the room was given or is over since the last look. */
    public boolean urgent() {
        return !Objects.equals(cleared, turns.alone());
    }

    /** Every few ticks, and when it is {@link #urgent}: gives each member that does not strike a part and a place. */
    public void look(final Prey prey, final Land land) {
        cleared = turns.alone();
        if (disorder) {
            for (final Member m : members.values()) {
                final Spot to = scattering() && !turns(m.id).striking(m.id) ? away(m, prey.at(), land) : null;
                m.place = -1;
                m.part = to == null ? null : new Part("scatter", to, m.part == null ? now : m.part.since());
            }
            return;
        }
        final Member lead = lead(); // it does as its own tree says
        final List<Member> free = new ArrayList<>();
        for (final Member m : members.values()) {
            if (m == lead || !m.hunts || members.size() < 2 || turns(m.id).striking(m.id)) partless(m); // alone it does as its tree says too
            else free.add(m);
        }
        final Lane lane = lane(prey);
        if (lane != null) free.removeIf(m -> steppedAside(m, lane, land));
        final Looked l = new Looked(prey, land, lead, lane);
        final List<Member> open = new ArrayList<>();
        for (final Member m : free) if (!l.keeps(m)) open.add(m);
        l.cutOff(open);
        if (lead != null) l.fill("drive", open, p -> Math.abs(p - RING / 2) <= 1, Comparator.comparingInt((Integer p) -> Math.abs(p - RING / 2)));
        l.fill("behind", open, p -> l.before(p) < -0.1, Comparator.comparingDouble((Integer p) -> l.before(p)));
        l.feints(open);
        l.circle(open);
    }

    /** The way of an attack that fills the room: from where it stands, through the prey and on beyond it. */
    private record Lane(Spot from, double dx, double dz, double far) {
        double along(final Spot s) {
            return (s.x() - from.x()) * dx + (s.z() - from.z()) * dz;
        }

        /** How far beside it; below 0 on one side, above on the other. */
        double aside(final Spot s) {
            return dx * (s.z() - from.z()) - dz * (s.x() - from.x());
        }

        boolean has(final Spot s) {
            final double a = along(s);
            return a >= 0 && a <= far + BEYOND && Math.abs(aside(s)) < LANE;
        }
    }

    private Lane lane(final Prey prey) {
        final Member from = cleared == null ? null : members.get(cleared);
        final double far = from == null ? 0 : from.at.to(prey.at());
        return far < 0.01 ? null : new Lane(from.at, (prey.at().x() - from.at.x()) / far, (prey.at().z() - from.at.z()) / far, far);
    }

    /** Whoever stands in that way steps out of it, before anything else; with nowhere to step to it has no part. */
    private boolean steppedAside(final Member m, final Lane lane, final Land land) {
        if (!lane.has(m.at)) return false;
        final double side = lane.aside(m.at) < 0 ? -1 : 1;
        final Spot on = lane.from().on(lane.dx(), lane.dz(), lane.along(m.at));
        Spot to = null;
        for (final double way : new double[] {side, -side}) {
            final Spot s = on.on(-lane.dz() * way, lane.dx() * way, LANE + 1);
            if (to == null && land.stands(m.id, s) && land.reaches(m.id, s)) to = s;
        }
        m.place = -1;
        m.part = to == null ? null : new Part("aside", to, m.part != null && m.part.name().equals("aside") ? m.part.since() : now);
        return true;
    }

    /** Somewhere it can run to, away from the prey or as nearly so as the land lets it; null when there is none. */
    private Spot away(final Member m, final Spot of, final Land land) {
        final double from = of.to(m.at) < 0.01 ? 0 : Math.atan2(m.at.z() - of.z(), m.at.x() - of.x());
        for (final int eighth : new int[] {0, 1, -1, 2, -2}) {
            final double a = from + eighth * Math.PI / 4;
            final Spot s = m.at.on(Math.cos(a), Math.sin(a), group.scatterOff);
            if (land.stands(m.id, s) && land.reaches(m.id, s)) return s;
        }
        return null;
    }

    /** One look: the places taken in it, how many have each part, and what the land has answered. */
    private final class Looked {
        final Prey prey;
        final Land land;
        final Lane lane;
        final double turn;
        final boolean gap;
        final Map<Integer, UUID> taken = new HashMap<>();
        final Map<String, Integer> have = new HashMap<>();
        final Boolean[] stands = new Boolean[2 * RING];
        final Boolean[] springs = new Boolean[RING];
        final Map<UUID, Boolean[]> reaches = new HashMap<>();

        Looked(final Prey prey, final Land land, final Member lead, final Lane lane) {
            this.prey = prey;
            this.land = land;
            this.lane = lane;
            this.gap = lead != null;
            this.turn = lead == null ? 0 : Math.atan2(lead.at.z() - prey.at().z(), lead.at.x() - prey.at().x());
        }

        private double angle(final int place) {
            return turn + place % RING * 2 * Math.PI / RING;
        }

        Spot spot(final int place) {
            return prey.at().on(Math.cos(angle(place)), Math.sin(angle(place)), place < RING ? group.placesOff : group.outerOff);
        }

        /** How far before the prey's eyes a place lies: 1 straight ahead, -1 right behind. */
        double before(final int place) {
            return Math.cos(angle(place)) * prey.lookX() + Math.sin(angle(place)) * prey.lookZ();
        }

        /** Where one stands for a place: a feint springs in towards the prey. */
        Spot stand(final String name, final int place) {
            return name.equals("feint") ? prey.at().on(Math.cos(angle(place)), Math.sin(angle(place)), group.feintOff) : spot(place);
        }

        /** Whether a place can be had by anyone: free, not on the leader's side, out of the lane, and open ground. */
        boolean free(final String name, final int place) {
            final int side = Math.min(place % RING, RING - place % RING);
            if (gap && side <= GAP || taken.containsKey(place) || lane != null && lane.has(stand(name, place))) return false;
            if (stands[place] == null) stands[place] = land.stands(spot(place));
            if (!stands[place] || !name.equals("feint")) return stands[place];
            if (springs[place] == null) springs[place] = land.stands(stand(name, place));
            return springs[place];
        }

        boolean reaches(final Member m, final int place) {
            final Boolean[] of = reaches.computeIfAbsent(m.id, k -> new Boolean[2 * RING]);
            if (of[place] == null) of[place] = land.reaches(m.id, spot(place));
            return of[place];
        }

        boolean mayTake(final Member m, final String name, final int place) {
            return free(name, place) && reaches(m, place);
        }

        void give(final Member m, final String name, final int place, final Spot at) {
            final boolean same = m.part != null && m.part.name().equals(name);
            have.merge(name, 1, Integer::sum);
            if (place >= 0) taken.put(place, m.id);
            m.place = place;
            m.part = new Part(name, at, same && now - m.part.since() < group.keepPart ? m.part.since() : now);
            if (name.equals("feint")) m.feinted = now;
        }

        /** It goes on with its part for a while yet, if its place still can be had. */
        boolean keeps(final Member m) {
            if (m.part == null || now - m.part.since() >= group.keepPart) return false;
            final String name = m.part.name();
            if (name.equals("cut_off")) {
                final Spot at = ahead();
                if (at == null || !land.reaches(m.id, at)) return false;
                give(m, name, -1, at);
                return true;
            }
            if (m.place < 0 || name.equals("drive") && !gap || !mayTake(m, name, m.place)) return false;
            give(m, name, m.place, stand(name, m.place));
            return true;
        }

        boolean room(final String name) {
            return have.getOrDefault(name, 0) < group.most.getOrDefault(name, 0);
        }

        /** Where to cut it off; null when it does not run, runs towards the leader, or nobody could stand there. */
        Spot ahead() {
            final double fast = Math.hypot(prey.goesX(), prey.goesZ());
            if (group.cutOffFaster <= 0 || fast < group.cutOffFaster) return null;
            if (gap && Math.cos(turn) * prey.goesX() / fast + Math.sin(turn) * prey.goesZ() / fast > OPEN_SIDE) return null;
            final Spot at = prey.at().on(prey.goesX() / fast, prey.goesZ() / fast, group.cutOffAhead);
            return lane != null && lane.has(at) || !land.stands(at) ? null : at;
        }

        void cutOff(final List<Member> open) {
            if (!room("cut_off")) return;
            final Spot at = ahead();
            if (at == null) return;
            final Member m = nearest(open, at, x -> land.reaches(x.id, at));
            if (m == null) return;
            open.remove(m);
            final boolean was = m.part != null && m.part.name().equals("cut_off");
            give(m, "cut_off", -1, at);
            if (!was) call(now, m.id, "cut_off");
        }

        /** Fills a part from the best of its places on, each with whoever is nearest to it. */
        void fill(final String name, final List<Member> open, final Predicate<Integer> of, final Comparator<Integer> best) {
            final List<Integer> places = new ArrayList<>();
            for (int p = 0; p < RING; p++) if (of.test(p)) places.add(p);
            places.sort(best);
            for (final int p : places) {
                if (!room(name) || open.isEmpty()) return;
                final Member m = free(name, p) ? nearest(open, spot(p), x -> reaches(x, p)) : null;
                if (m == null) continue;
                open.remove(m);
                give(m, name, p, spot(p));
            }
        }

        /** Whoever has not feinted for longest goes first, from the free place nearest to it. */
        void feints(final List<Member> open) {
            final List<Member> order = new ArrayList<>(open);
            order.sort(Comparator.comparingInt(m -> m.feinted));
            for (final Member m : order) {
                if (!room("feint")) return;
                final int p = place(m, "feint", 0, RING);
                if (p < 0) continue;
                open.remove(m);
                give(m, "feint", p, stand("feint", p));
            }
        }

        /** The rest go round, a place at a time, and turn back where it ends; the outer ring is for when the inner is full. */
        void circle(final List<Member> open) {
            for (final Member m : open) {
                int p = -1;
                if (m.part != null && m.part.name().equals("circle") && m.place >= 0 && m.place < RING) {
                    if (!mayTake(m, "circle", (m.place + m.round + RING) % RING)) m.round = -m.round;
                    final int next = (m.place + m.round + RING) % RING;
                    if (mayTake(m, "circle", next)) p = next;
                }
                if (p < 0) p = place(m, "circle", 0, RING);
                if (p < 0) p = place(m, "circle", RING, 2 * RING);
                if (p >= 0) give(m, "circle", p, spot(p));
                else {
                    partless(m); // nowhere to stand: its tree does as it does alone
                }
            }
        }

        /** The place nearest to it from one to before another, or -1. */
        int place(final Member m, final String name, final int from, final int to) {
            final List<Integer> near = new ArrayList<>();
            for (int p = from; p < to; p++) if (free(name, p)) near.add(p);
            near.sort(Comparator.comparingDouble((Integer p) -> m.at.to(spot(p))));
            for (final int p : near) if (reaches(m, p)) return p;
            return -1;
        }

        /** The nearest of them that may: asked from the nearest on, so mostly once. */
        Member nearest(final List<Member> open, final Spot at, final Predicate<Member> may) {
            final List<Member> near = new ArrayList<>(open);
            near.sort(Comparator.comparingDouble((Member m) -> m.at.to(at)));
            for (final Member m : near) if (may.test(m)) return m;
            return null;
        }
    }
}
