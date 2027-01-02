package wicketlook;

import dev.acemagex.wicket.doorway.Wheel;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.network.chat.Component;

/**
 * The player's own list of servers: what they do to it on the game's page and at the wheel is there as they left it, after a way into the
 * castle and after another start of the game. And what the wheel does while the file can't be read. The servers are addresses of this
 * computer where nobody listens.
 */
final class ServersPart {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final String A = "Alder=127.0.0.1:1", B = "Birch=127.0.0.1:2", C = "Cedar=127.0.0.1:3", D = "Dogwood=127.0.0.1:4", E = "Elm=127.0.0.1:5", RENAMED = "Beech=127.0.0.1:2";
    private static final List<String> FROM_THE_PAGE = List.of(A, RENAMED), FROM_THE_WHEEL = List.of(RENAMED, D);

    private final Scene s;
    private final DoorPart part;
    private final Path file = MC.gameDirectory.toPath().resolve("servers.dat"), aside = MC.gameDirectory.toPath().resolve("servers.aside");
    private String written;

    ServersPart(Scene s, DoorPart part) { this.s = s; this.part = part; }

    /** On the game's own page: three added, one renamed, one deleted. */
    void onThePage() {
        part.tried("servers: none yet", () -> { remove(file); MC.setScreen(new JoinMultiplayerScreen(new TitleScreen())); });
        for (String x : List.of(A, B, C)) {
            press("selectServer.add");
            fill(x);
        }
        select(1);
        press("selectServer.edit");
        fill(RENAMED);
        select(2);
        press("selectServer.delete");
        press("selectServer.deleteButton");
        part.tried("servers: as the page left them", () -> {
            Scene.fact("servers: the game's page wrote down what was added, renamed and deleted", FROM_THE_PAGE.equals(inTheFile()), inTheFile());
            written = written();
            Scene.title();
        });
        s.until("the title", 20, () -> Scene.is("TitleScreen"));
    }

    /** After the way in: the page's list is untouched, and the wheel's own changes. */
    void atTheWheel() {
        s.ticks(20);
        part.tried("servers: after the way in", () -> {
            Scene.fact("servers: the way into the castle didn't touch the file", written.equals(written()) && FROM_THE_PAGE.equals(inTheFile()), written + ", now " + written() + ": " + inTheFile());
            Scene.fact("servers: the wheel has the same", FROM_THE_PAGE.equals(onTheWheel()), onTheWheel());
            order("plus");
        });
        fill(D);
        s.ticks(5);
        part.tried("servers: one to the centre", () -> { Scene.fact("servers: one added at the wheel is on it", List.of(A, RENAMED, D).equals(onTheWheel()), onTheWheel()); wheel().turnTo(0); });
        s.until("servers: turned", 12, () -> wheel().settled());
        part.tried("servers: delete it", () -> order("minus"));
        press("selectServer.deleteButton");
        s.ticks(5);
        part.tried("servers: as the wheel left them", () -> Scene.fact("servers: what the wheel added and deleted is in the file, and the rest is as it was", FROM_THE_WHEEL.equals(inTheFile()) && FROM_THE_WHEEL.equals(onTheWheel()), inTheFile() + ", the wheel " + onTheWheel()));
    }

    /** The next start of the game. */
    void next() {
        s.first();
        part.tried("servers: after another start", () -> { Scene.fact("servers: after another start the file is as it was left", FROM_THE_WHEEL.equals(inTheFile()), inTheFile()); MC.setScreen(new JoinMultiplayerScreen(new TitleScreen())); });
        s.ticks(5);
        part.tried("servers: the page", () -> { Scene.fact("servers: and the game's page shows it", FROM_THE_WHEEL.equals(onThatPage()), onThatPage()); written = written(); Scene.title(); });
        s.until("the title", 20, () -> Scene.is("TitleScreen"));
        s.lend();
        s.in("before the door");
        s.ticks(20);
        part.tried("servers: in the castle again", () -> Scene.fact("servers: in the castle again, file and wheel are as they were left", written.equals(written()) && FROM_THE_WHEEL.equals(onTheWheel()), written() + ", the wheel " + onTheWheel()));
        // whoever changes something saves the list, so each change is tried while the file can't be read
        unreadable("missing", () -> remove(file));
        unreadable("half written", () -> write(Arrays.copyOf(read(aside), read(aside).length / 2)));
        unreadable("empty", () -> write(new byte[0]));
        part.tried("servers: one more", () -> order("plus"));
        fill(E);
        s.ticks(5);
        part.tried("servers: all is well again", () -> Scene.fact("servers: once the file can be read, one added joins the others", List.of(RENAMED, D, E).equals(inTheFile()) && inTheFile().equals(onTheWheel()), inTheFile() + ", the wheel " + onTheWheel()));
    }

    private void unreadable(String how, Runnable harm) {
        part.tried("servers: the file is " + how, () -> {
            try { Files.copy(file, aside, StandardCopyOption.REPLACE_EXISTING); } catch (IOException x) { throw new IllegalStateException(x); }
            harm.run();
            ServerList l = new ServerList(MC);
            l.load();
            Scene.fact("control: " + how + ", the game itself reads no server at all", l.size() == 0, l.size());
            order("plus");
        });
        s.ticks(5);
        String[] was = {""};
        part.tried("servers: what is there", () -> was[0] = written());
        fill(E);
        s.ticks(5);
        part.tried("servers: refused", () -> {
            Scene.fact("servers: " + how + ", one that is added is refused with a word, and nothing is written", Scene.is("AlertScreen") && was[0].equals(written()), MC.screen + ", " + was[0] + ", now " + written());
            if (how.equals("missing")) Scene.shot("servers-unread");
            MC.setScreen(null);
        });
        // longer than the wheel waits before it reads again
        s.ticks(15);
        part.tried("servers: the wheel meanwhile", () -> {
            Scene.fact("servers: " + how + ", the wheel keeps what it knew", FROM_THE_WHEEL.equals(onTheWheel()), onTheWheel());
            // the wheel's own things are given back whenever the player leaves the castle
            call(WheelRow.get(OrbsKnown.orbs, "lists"), "forget");
            call(WheelRow.get(OrbsKnown.orbs, "lists"), "readServers");
        });
        s.ticks(15);
        part.tried("servers: the wheel of a new visit", () -> {
            Scene.fact("servers: " + how + ", and so it does on the next visit", FROM_THE_WHEEL.equals(onTheWheel()), onTheWheel());
            try { Files.move(aside, file, StandardCopyOption.REPLACE_EXISTING); } catch (IOException x) { throw new IllegalStateException(x); }
        });
        s.ticks(15);
        part.tried("servers: the file is back", () -> Scene.fact("servers: " + how + " no more, the wheel has read it by itself", FROM_THE_WHEEL.equals(onTheWheel()) && ((Long) WheelRow.get(WheelRow.get(OrbsKnown.orbs, "lists"), "again")) == 0, onTheWheel()));
    }

    // ---------------------------------------------------------------- hands

    private void press(String key) {
        part.tried("servers: press " + key, () -> {
            String word = Component.translatable(key).getString();
            for (GuiEventListener l : MC.screen.children()) if (l instanceof AbstractButton b && b.getMessage().getString().equals(word)) {
                if (!b.active) throw new IllegalStateException(key + " can't be pressed");
                b.onPress();
                return;
            }
            throw new IllegalStateException("no " + key + " on " + MC.screen);
        });
        s.ticks(3);
    }

    /** The page where a server's name and address are written. */
    private void fill(String server) {
        s.ticks(3);
        part.tried("servers: write " + server, () -> {
            List<EditBox> l = new ArrayList<>();
            for (GuiEventListener x : MC.screen.children()) if (x instanceof EditBox e) l.add(e);
            l.get(0).setValue(server.split("=")[0]);
            l.get(1).setValue(server.split("=")[1]);
        });
        press("addServer.add");
    }

    private void select(int place) {
        part.tried("servers: select", () -> {
            JoinMultiplayerScreen p = (JoinMultiplayerScreen) MC.screen;
            p.setSelected(((ServerSelectionList) field(p, "serverSelectionList")).children().get(place));
        });
        s.ticks(2);
    }

    private static Object servers() { return WheelRow.get(OrbsKnown.orbs, "servers"); }
    private static Wheel wheel() { return (Wheel) WheelRow.get(servers(), "wheel"); }

    /** What a click on that button of the servers' wheel leads to. */
    private static void order(String button) {
        Object menu = servers();
        for (Method m : OrbsKnown.orbs.getClass().getDeclaredMethods()) if (m.getName().equals(button) && m.getParameterCount() == 1) {
            try {
                m.setAccessible(true);
                if (!(Boolean) m.invoke(OrbsKnown.orbs, menu)) throw new IllegalStateException("the wheel refuses " + button);
                return;
            } catch (InvocationTargetException | IllegalAccessException x) { throw new IllegalStateException(x); }
        }
        throw new IllegalStateException("no " + button);
    }

    private static void call(Object o, String name) {
        try {
            Method m = o.getClass().getDeclaredMethod(name);
            m.setAccessible(true);
            m.invoke(o);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    private static Object field(Object o, String name) {
        try {
            Field f = JoinMultiplayerScreen.class.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(o);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    // ---------------------------------------------------------------- lists

    private static String told(ServerData d) { return d.name + "=" + d.ip; }
    private static List<String> told(ServerList l) {
        List<String> r = new ArrayList<>();
        for (int i = 0; i < l.size(); i++) r.add(told(l.get(i)));
        return r;
    }
    private static List<String> inTheFile() { ServerList l = new ServerList(MC); l.load(); return told(l); }
    private static List<String> onThatPage() { return told((ServerList) field(MC.screen, "servers")); }
    private static List<String> onTheWheel() {
        List<String> r = new ArrayList<>();
        for (Object h : (List<?>) WheelRow.get(servers(), "things")) r.add(told((ServerData) WheelRow.get(h, "of")));
        return r;
    }

    private String written() {
        if (!Files.exists(file)) return "no file";
        try { return Files.getLastModifiedTime(file).toMillis() + ", " + Files.size(file) + " bytes, " + Arrays.hashCode(Files.readAllBytes(file)); } catch (IOException x) { return String.valueOf(x); }
    }
    private static byte[] read(Path f) { try { return Files.readAllBytes(f); } catch (IOException x) { throw new IllegalStateException(x); } }
    private void write(byte[] b) { try { Files.write(file, b); } catch (IOException x) { throw new IllegalStateException(x); } }
    private static void remove(Path f) { try { Files.deleteIfExists(f); } catch (IOException x) { throw new IllegalStateException(x); } }
}
