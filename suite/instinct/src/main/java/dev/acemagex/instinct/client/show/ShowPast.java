package dev.acemagex.instinct.client.show;

import com.mojang.blaze3d.platform.InputConstants;
import dev.acemagex.instinct.core.show.Layer;
import dev.acemagex.instinct.core.show.Past;
import dev.acemagex.instinct.core.show.Pose;
import dev.acemagex.instinct.core.show.Rewind;
import dev.acemagex.instinct.core.show.Shot;
import dev.acemagex.instinct.core.show.Strokes;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.jetbrains.annotations.Nullable;

/**
 * Looking back: keeps what was known of the pinned creatures for a while, all of it on this side, and while it is stopped gives
 * the view one tick of that in place of now. What comes in meanwhile is kept too. Client thread only.
 */
final class ShowPast {
    private static boolean isStopped;
    /** The keys that go through it: others may have the same while it is not stopped. */
    private static final IKeyConflictContext STOPPED = new IKeyConflictContext() {
        @Override
        public boolean isActive() {
            return isStopped && KeyConflictContext.IN_GAME.isActive();
        }

        @Override
        public boolean conflicts(final IKeyConflictContext other) {
            return other == this || other == KeyConflictContext.IN_GAME;
        }
    };
    static final KeyMapping STOP = key("stop", KeyConflictContext.IN_GAME, InputConstants.KEY_F8);
    static final KeyMapping BACK = key("back", STOPPED, InputConstants.KEY_LEFT);
    static final KeyMapping ON = key("on", STOPPED, InputConstants.KEY_RIGHT);
    static final KeyMapping EARLIER = key("earlier", STOPPED, InputConstants.KEY_UP);
    static final KeyMapping LATER = key("later", STOPPED, InputConstants.KEY_DOWN);
    private static final List<KeyMapping> KEYS = List.of(STOP, BACK, ON, EARLIER, LATER);
    /** Names kept of those who were seen, since the dead have none. */
    private static final int NAMES = 512;

    private record Known(String id, String name) {
    }

    /** One tick of it, with the layers that are on now. */
    private record Then(Past.Frame of, Map<Integer, Shot> shots) implements Moment {
        @Override
        public boolean pinned(final int creature) {
            return shots.containsKey(creature);
        }

        @Override
        @Nullable
        public Pose pose(final int creature, final float part) {
            return of.poses().get(creature);
        }

        @Override
        public long time() {
            return of.time();
        }
    }

    private final ShowClient view;
    private final Past past = new Past(Past.BYTES);
    private final Map<Integer, Known> names = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(final Map.Entry<Integer, Known> eldest) {
            return size() > NAMES;
        }
    };
    private final Map<KeyMapping, Strokes> strokes = new LinkedHashMap<>();
    private final ShowCost cost = new ShowCost();
    @Nullable private Rewind stopped;
    @Nullable private Then then;
    private int layers;

    ShowPast(final ShowClient view) {
        this.view = view;
        for (final KeyMapping k : KEYS) strokes.put(k, new Strokes());
    }

    private static KeyMapping key(final String name, final IKeyConflictContext when, final int code) {
        return new KeyMapping("key.instinct.show." + name, when, InputConstants.Type.KEYSYM, code, "key.categories.instinct");
    }

    static void register(final RegisterKeyMappingsEvent e) {
        for (final KeyMapping k : KEYS) e.register(k);
    }

    // ---- what is kept ----

    /** After what came in was taken in. */
    void tick(final ClientLevel level) {
        cost.frame();
        final long since = System.nanoTime();
        past.tick(level.getGameTime());
        final Map<Integer, Shot> shots = new HashMap<>();
        final Map<Integer, Pose> poses = new HashMap<>();
        for (final Map.Entry<Integer, Shot> e : view.shots.entrySet()) {
            if (!view.live.pinned(e.getKey())) continue;
            final Shot s = e.getValue();
            shots.put(e.getKey(), s);
            pose(level, e.getKey(), poses);
            for (final Shot.Mate m : s.pack()) pose(level, m.entity(), poses);
            if (s.sight() != null) pose(level, s.sight().prey(), poses);
        }
        if (shots.isEmpty()) return;
        past.keep(shots, poses);
        cost.add(since);
    }

    private void pose(final ClientLevel level, final int of, final Map<Integer, Pose> poses) {
        final Entity e = level.getEntity(of);
        if (e == null || poses.containsKey(of)) return;
        poses.put(of, pose(e, 1));
        final Known known = names.get(of);
        if (known == null) names.put(of, new Known(e.getStringUUID(), e.getName().getString()));
    }

    static Pose pose(final Entity e, final float part) {
        final var at = e.getPosition(part);
        return new Pose(at.x, at.y, at.z, e.getYRot(), e.getBbWidth(), e.getBbHeight(), e.getEyeHeight());
    }

    /** The name of one that was seen, by the word its mind has for it. */
    @Nullable
    String name(final String id) {
        for (final Known k : names.values()) if (k.id.equals(id)) return k.name;
        return null;
    }

    @Nullable
    String name(final int creature) {
        final Known k = names.get(creature);
        return k == null ? null : k.name;
    }

    /** What is held, and all that was kept. */
    void clear() {
        past.clear();
        names.clear();
        go();
    }

    /** Adds the outlines that anything kept goes by. */
    void sheets(final Set<Integer> to) {
        for (final Past.Frame f : past.frames()) sheets(f, to);
        if (stopped != null) for (final Past.Frame f : stopped.frames()) sheets(f, to);
    }

    private static void sheets(final Past.Frame f, final Set<Integer> to) {
        for (final Shot s : f.shots().values()) if (s.values() != null) to.add(s.values().sheet());
    }

    Component say() {
        return cost.say("instinct.show.keeps", past.size(), String.format(Locale.ROOT, "%.0f", past.bytes() / 1024.0));
    }

    // ---- stopped ----

    @Nullable
    Rewind stopped() {
        return stopped;
    }

    /** What is looked at, or null where that is now. */
    @Nullable
    Moment then() {
        if (stopped == null) return null;
        if (then == null || then.of != stopped.frame() || layers != view.layers()) {
            layers = view.layers();
            final Map<Integer, Shot> shots = new HashMap<>(stopped.frame().shots());
            shots.replaceAll((id, s) -> shown(s));
            then = new Then(stopped.frame(), shots);
        }
        return then;
    }

    private static final Map<Layer, Shot.Part> PARTS = new EnumMap<>(Map.of(Layer.SENSES, Shot.Part.SIGHT, Layer.PACK, Shot.Part.PACK, Layer.ROUTE, Shot.Part.ROUTE,
            Layer.SEARCH, Shot.Part.SEARCH, Layer.GROUND, Shot.Part.GROUND));

    /** Without what is of a layer that has been switched off since. */
    private Shot shown(final Shot of) {
        Shot s = of;
        for (final Map.Entry<Layer, Shot.Part> e : PARTS.entrySet()) if (!view.shows(e.getKey())) s = s.with(e.getValue(), null);
        return s;
    }

    private void go() {
        stopped = null;
        then = null;
        isStopped = false;
        strokes.values().forEach(Strokes::clear);
    }

    /** A key or a button went down. The game's own count takes in the keyboard's repeating as well. */
    void press(final InputConstants.Key key) {
        strokes.forEach((k, s) -> {
            if (k.isActiveAndMatches(key)) s.press();
        });
    }

    /** @return whether it was stopped or let go on in this tick */
    boolean keys() {
        if (strokes.get(STOP).presses() % 2 == 1) {
            if (stopped != null) go();
            else if (past.isEmpty()) ShowClient.say(Component.translatable("instinct.show.no_past", ShowClient.PIN.getTranslatedKeyMessage()));
            else {
                stopped = new Rewind(past);
                isStopped = true;
            }
            return true;
        }
        if (stopped == null) return false;
        final int by = strokes.get(ON).along(ON.isDown()) - strokes.get(BACK).along(BACK.isDown());
        if (by != 0) stopped.step(by);
        for (int n = strokes.get(EARLIER).presses(); n > 0; n--) stopped.change(-1, view.last());
        for (int n = strokes.get(LATER).presses(); n > 0; n--) stopped.change(1, view.last());
        return false;
    }
}
