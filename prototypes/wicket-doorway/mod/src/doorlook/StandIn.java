package doorlook;

import dev.acemagex.wicket.client.door.Beside;
import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.client.door.Sessions;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * The other half of the door for as long as Wicket has none: a world really opens beside the castle, in Wicket's own two
 * sessions, and is looked into. Nobody can step through. A server is a word: one called "mist" is ready without a view, any
 * other fails after two seconds.
 */
final class StandIn implements Beyond {
    private static final Minecraft MC = Minecraft.getInstance();
    private final Field front = field(Sessions.class, "front"), back = field(Sessions.class, "back"), chunks = field(Beside.class, "chunks");
    private final Method in = method(Sessions.class, "in", field(Sessions.class, "back").getType(), Runnable.class), stage = method(Beside.class, "stage"), close = method(Beside.class, "close");
    private Choice choice;
    private Stage said = Stage.NOTHING;
    private long since;
    private double most;
    Component noWay;
    int crossings;

    StandIn() {
        try { field(Beside.class, "open").setBoolean(null, true); } catch (IllegalAccessException x) { throw new IllegalStateException(x); }
    }

    private static Field field(Class<?> c, String name) {
        try { Field f = c.getDeclaredField(name); f.setAccessible(true); return f; } catch (NoSuchFieldException x) { throw new IllegalStateException(x); }
    }
    private static Method method(Class<?> c, String name, Class<?>... with) {
        try { Method m = c.getDeclaredMethod(name, with); m.setAccessible(true); return m; } catch (NoSuchMethodException x) { throw new IllegalStateException(x); }
    }
    private static Object get(Field f) {
        try { return f.get(null); } catch (IllegalAccessException x) { throw new IllegalStateException(x); }
    }
    private static Object call(Method m, Object... with) {
        try { return m.invoke(null, with); } catch (java.lang.reflect.InvocationTargetException x) {
            if (x.getCause() instanceof RuntimeException r) throw r;
            throw new IllegalStateException(x.getCause());
        } catch (IllegalAccessException x) { throw new IllegalStateException(x); }
    }

    @Override public boolean inCastle() { return MC.level != null && MC.player != null && MC.getSingleplayerServer() == null; }
    @Override public Component noWay() { return noWay; }

    @Override
    public State state() {
        if (choice == null) return State.NOTHING;
        String now = String.valueOf(call(stage));
        double seconds = (System.nanoTime() - since) / 1e9;
        if (choice instanceof Server s) {
            if (seconds < 2) return new State(Stage.LOADING, choice, seconds / 4, Component.literal("Knocking"));
            return s.data().name.equals("mist") ? new State(Stage.READY, choice, 1, Component.empty()) : new State(Stage.FAILED, choice, 0, Component.literal("The server didn't answer"));
        }
        double side = 2 * MC.options.getEffectiveRenderDistance() + 1, land;
        try { land = Math.min(1, chunks.getInt(null) / (side * side)); } catch (IllegalAccessException x) { throw new IllegalStateException(x); }
        switch (now) {
            case "READY" -> { return new State(Stage.READY, choice, 1, Component.empty()); }
            case "JOINED" -> most = Math.max(most, 0.45 + 0.5 * land);
            case "JOINING" -> most = Math.max(most, 0.4);
            case "STARTING" -> most = Math.max(most, Math.min(0.38, seconds / 30));
            default -> { if (seconds > 20) return new State(Stage.FAILED, choice, 0, Component.literal("It didn't open")); }
        }
        return new State(Stage.LOADING, choice, most, Component.literal(now.equals("JOINED") ? "The land comes" : "Its server starts"));
    }

    @Override
    public View view() {
        Object b = get(back);
        if (b == null || choice == null || call(stage).toString().equals("CLOSING")) return null;
        View[] v = {null};
        call(in, b, (Runnable) () -> { if (MC.level != null && MC.player != null) v[0] = new View(MC.level, MC.player); });
        return v[0];
    }

    @Override
    public void choose(Choice c) {
        if (get(back) != null) throw new IllegalStateException("the stand-in opens one world at a time");
        choice = c;
        since = System.nanoTime();
        most = 0;
        if (c instanceof Save s) MC.createWorldOpenFlows().openWorld(s.folder(), () -> choice = null);
    }

    @Override
    public void cancel() {
        choice = null;
        if (get(back) != null) call(close);
    }

    boolean closed() { return get(back) == null; }
    boolean twoSessions() { return get(front) != null; }

    @Override public void lookInto(Runnable drawing) { call(in, get(back), drawing); }
    @Override public float fineness() { return 1; }
    @Override public void cross(Step step) { crossings++; }
}
