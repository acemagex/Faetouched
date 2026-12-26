package photonproof;

import com.google.gson.JsonObject;
import com.lowdragmc.lowdraglib2.Platform;
import com.lowdragmc.lowdraglib2.configurator.ui.ConfiguratorGroup;
import com.lowdragmc.lowdraglib2.editor.ui.EditorWindow;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Dialog;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Menu;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEventDispatcher;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.utils.AssetMounts;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.configurator.NumberFunctionConfigurator;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import dev.acemagex.gobo.client.SpellColour;
import dev.acemagex.gobo.client.SpellEditor;
import dev.acemagex.gobo.client.SpellMoment;
import dev.acemagex.gobo.client.SpellProject;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.EffectCall;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Gobo as its commands open it: a new spell, our two elements, the preview, a change that is saved and then cast, and files that it doesn't open. */
final class GoboScene {

    private static final Path ASSETS = Path.of("kubejs/assets/proof"), FILES = ASSETS.resolve("heddle_effects");
    private static final Vec3 HIT = new Vec3(0.5, -58.5, 6);
    private static final int VIOLET = 0xFF9B4DFF, GREEN = 0xFF35D07F;
    private static final String COLOUR = "Gem or wood";

    private static EditorWindow window;
    private static SpellEditor editor;
    private static double[] empty;

    static void add(final Driver d) {
        d.client(() -> {
            Files.createDirectories(FILES);
            empty = Driver.shot("0-empty");
        });
        fresh(d);
        elements(d);
        preview(d);
        cast(d);
        refused(d);
        d.client(() -> {
            editor.closeCurrentProject(false, null);
            Minecraft.getInstance().setScreen(null);
        });
        d.ticks(10);
    }

    // ---- a new spell --------------------------------------------------------------------------------------------------

    private static void fresh(final Driver d) {
        d.command("gobo open proof:nowhere");
        d.command("gobo new sparks");
        d.ticks(5);
        d.client(() -> {
            Driver.check("an ID with no file is refused in the chat", PlayerScene.chat("There is no spell file proof:nowhere"));
            Driver.check("a new spell wants a namespace", PlayerScene.chat("Name the namespace too"));
            Driver.check("and no window opened", Minecraft.getInstance().screen == null);
        });
        gobo(d, " new proof:first");
        d.client(() -> {
            final List<String> moments = new ArrayList<>();
            for (final Tag t : objects(project())) moments.add(((CompoundTag) t).getCompound("data").getString("moment"));
            Driver.check("a new spell has its six moments in the order of a cast: " + moments, moments.equals(List.of("charge", "release", "flight", "impact", "linger", "fade")));
            Driver.check("nothing is written before it is saved", files().isEmpty());
            Driver.check("the panel names the ID to come", says("Not saved yet. The game will know it as proof:first."));
            Driver.check("the panel says that an empty spell can't be played, and why", says("The game can't play it: ") && says("nothing in it plays yet"));
            Driver.check("the pack's folder is the home of its namespace", AssetMounts.get("proof") != null && AssetMounts.directoryOf("proof").toPath().equals(ASSETS.toAbsolutePath().normalize())
                    && "./ldlib2/assets/proof/textures/a.png".equals(AssetMounts.toAssetPath(ASSETS.resolve("textures/a.png").toAbsolutePath().toString())));
            Driver.check("and a mod's or the game's namespace has none", AssetMounts.get("photonproof") == null && AssetMounts.get("minecraft") == null && AssetMounts.get("heddle") == null);
            Driver.shot("1-new");
            press(editor.menuContainer.getChildren().getFirst());
        });
        d.ticks(5);
        d.client(() -> {
            final Map<String, UIElement> rows = menu(editor);
            say("file menu", rows.keySet());
            Driver.check("the file menu opens a file one way, and exports none", rows.keySet().stream().filter(r -> r.startsWith("Open")).count() == 1 && rows.keySet().stream().noneMatch(r -> r.contains("xport")));
            Driver.shot("1-file-menu");
            press(rows.entrySet().stream().filter(r -> r.getKey().startsWith("Open")).findFirst().orElseThrow().getValue());
        });
        d.ticks(10);
        d.client(() -> {
            Driver.check("Open begins in the assets folder that the game reads", says("kubejs/assets"));
            Driver.shot("1-open");
            dialogs().forEach(Dialog::close);
            editor.saveProject(null, false);
            Driver.check("saved, it is one file and nothing beside it: " + files(), files().equals(List.of("first.spellfx")));
        });
        d.ticks(25);
        d.client(() -> Driver.check("the panel names the ID", says("The game knows this file as proof:first.")));
        // to the game and back, as the window's own button does it
        final SpellEditor[] was = new SpellEditor[1];
        d.client(() -> was[0] = editor);
        minimise(d);
        gobo(d, "");
        d.client(() -> Driver.check("/gobo brings the editor back as it was left", editor == was[0] && editor.getCurrentProject() != null));
        minimise(d);
    }

    // ---- the two elements in Photon's lists ---------------------------------------------------------------------------

    private static void elements(final Driver d) {
        d.client(() -> SpellProject.TYPE.saveProjectToFile(Bolt.fill(new SpellProject()), FILES.resolve("bolt.spellfx").toFile()));
        gobo(d, " open proof:bolt");
        here(d);
        d.client(() -> {
            Driver.check("a spell file opens by its ID", says("The game knows this file as proof:bolt."));
            Driver.check("the panel says that the game can play it", says("The game can play it."));
            Driver.check("a moment lets its effect take an origin of its own", new SpellMoment().followsFxOrigin());
            Driver.check("the hierarchy holds the six moments", editor.runtime.objects.values().stream().filter(o -> o instanceof SpellMoment).count() == 6);
            final var renderer = editor.sceneView.sceneEditor.scene.getRenderer();
            if (renderer != null) renderer.setCameraLookAt(new Vector3f(0.5F, 1.5F, 0.5F), 7, 1.2, 0.4);
            inspect(find("linger"));
        });
        d.ticks(20);
        d.client(() -> Driver.shot("2-moment"));
        d.client(() -> inspect(find("Glow")));
        d.ticks(20);
        pick(d);
    }

    /** Picks another kind of colour in the dropdown, and ours again, by the presses a hand would make. */
    private static void pick(final Driver d) {
        final NumberFunctionConfigurator[] row = new NumberFunctionConfigurator[1];
        final int[] had = new int[1];
        d.client(() -> {
            walk(editor.inspectorView, e -> {
                if (row[0] == null && e instanceof final NumberFunctionConfigurator c && c.getValue() instanceof SpellColour) row[0] = c;
            });
            Driver.check("the inspector shows a spell colour", row[0] != null);
            for (UIElement e = row[0]; e != null; e = e.getParent()) if (e instanceof final ConfiguratorGroup g) g.setCollapse(false);
            had[0] = colours();
            press(row[0].numberFunctionButton);
        });
        d.ticks(10);
        d.client(() -> {
            final Map<String, UIElement> rows = menu(row[0]);
            say("dropdown", rows.keySet());
            Driver.check("the dropdown offers the spell colour", rows.containsKey(COLOUR));
            Driver.shot("2-dropdown");
            press(rows.entrySet().stream().filter(r -> !r.getKey().equals(COLOUR)).findFirst().orElseThrow().getValue());
        });
        d.ticks(10);
        d.client(() -> {
            Driver.check("another kind picked takes its place in the project", colours() == had[0] - 1 && !(row[0].getValue() instanceof SpellColour));
            press(row[0].numberFunctionButton);
        });
        d.ticks(10);
        d.client(() -> press(menu(row[0]).get(COLOUR)));
        d.ticks(10);
        d.client(() -> {
            Driver.check("the spell colour picked is in the project again", colours() == had[0] && row[0].getValue() instanceof SpellColour);
            Driver.shot("2-picked");
        });
    }

    // ---- the preview --------------------------------------------------------------------------------------------------

    private static void preview(final Driver d) {
        d.client(() -> {
            // a creature to aim at, in the preview's own little world
            final var target = EntityType.PIG.create(editor.sceneView.level);
            target.setPos(1.5, 1, 0.5);
            editor.sceneView.level.addEntity(target);
        });
        for (final String m : new String[] {"linger", "charge", "whole cast"}) {
            d.client(() -> press(button(m)));
            d.ticks(25);
            d.client(() -> {
                final JsonObject o = new JsonObject();
                o.addProperty("preview", m);
                for (final IFXObject x : editor.runtime.objects.values()) if (x instanceof final ParticleEmitter e) o.addProperty(e.getName(), e.getParticleAmount());
                Driver.say(o);
                final boolean all = m.equals("whole cast");
                Driver.check("the panel says what the preview shows: " + m, says(all ? "The preview shows every moment at once." : "The preview shows only: " + m));
                Driver.check("the preview shows " + m, all ? amount("Glow") > 0 && amount("Tail") > 0 : editor.runtime.objects.values().stream().allMatch(x -> !(x instanceof final ParticleEmitter e)
                        || e.getParticleAmount() > 0 == e.getName().equals(m.equals("linger") ? "Glow" : "Gathering")));
                Driver.shot("3-preview-" + m.replace(' ', '-'));
            });
        }
        d.client(() -> Driver.check("what the preview shows alone is no part of the file", !editor.isCurrentProjectDirty()));
    }

    // ---- a change, saved and cast -------------------------------------------------------------------------------------

    /** The way an author works: look at a cast, change it in the editor, save, look again. Nothing else is typed in between. */
    private static void cast(final Driver d) {
        minimise(d);
        d.until(() -> HeddleClientApi.spellFiles().folders().size() > 0);
        impact(d, "4-cast-before", "before the change the sparks are the gem's", false);
        gobo(d, "");
        d.client(() -> {
            ((ParticleEmitter) find("Sparks")).config.colorOverLifetime.setColor(new SpellColour(SpellColour.Of.wood, 0F, 0F, 1F));
            Driver.check("control: the change is a change", editor.isCurrentProjectDirty());
            final File file = FILES.resolve("bolt.spellfx").toFile();
            editor.saveProject(null, false);
            final CompoundTag now = project();
            Driver.check("saved as text and read again, the same", !editor.isCurrentProjectDirty() && SpellProject.TYPE.loadProjectFromFile(file).serializeNBT(Platform.getFrozenRegistry()).equals(now));
            final String first = Files.readString(file.toPath());
            SpellProject.TYPE.saveProjectToFile(SpellProject.TYPE.loadProjectFromFile(file), file);
            Driver.check("saving again writes the same text", first.equals(Files.readString(file.toPath())));
            Driver.check("and leaves nothing beside it: " + files(), files().equals(List.of("bolt.spellfx", "first.spellfx")));
            say("text", List.of(first.lines().count() + " lines", first.length() + " signs"));
        });
        minimise(d);
        d.ticks(60);
        impact(d, "4-cast-after", "a cast after the save shows the change", true);
    }

    private static void impact(final Driver d, final String shot, final String what, final boolean wood) {
        d.client(() -> HeddleClientApi.effects().play(EffectCall.at(ResourceLocation.fromNamespaceAndPath("proof", "bolt/impact"), new Anchor.Point(Level.OVERWORLD, HIT, Optional.empty())).withColour(VIOLET).withSecond(GREEN)));
        d.ticks(4);
        d.client(() -> {
            final double[] seen = Driver.shot(shot);
            final double green = seen[1] - empty[1], blue = seen[2] - empty[2];
            say(shot, List.of("green " + green, "blue " + blue));
            Driver.check(what, wood ? green > blue && green > 0.02 : blue > green && blue > 0.02);
        });
        d.ticks(60);
    }

    // ---- what is not opened -------------------------------------------------------------------------------------------

    private static void refused(final Driver d) {
        d.client(() -> {
            final CompoundTag odd = SpellProject.read(FILES.resolve("bolt.spellfx"));
            for (final Tag t : objects(odd)) if (((CompoundTag) t).getString("type").equals("particle")) ((CompoundTag) t).putString("type", "photon_of_tomorrow");
            Files.writeString(FILES.resolve("odd.spellfx"), odd.toString());
            Files.writeString(FILES.resolve("half.spellfx"), "{ data: { fx: ");
            // where the game never looks
            Files.copy(FILES.resolve("bolt.spellfx"), Path.of("shots/away.spellfx"));
        });
        for (final String f : new String[] {"odd", "half"}) {
            gobo(d, " open proof:" + f);
            d.client(() -> {
                Driver.check(f + ": a window says why it isn't opened", dialogs().size() == 1 && says("Not opened") && says(f.equals("odd") ? "saving it would lose that" : "half.spellfx can't be read"));
                Driver.check(f + ": the spell that was open still is", FILES.resolve("bolt.spellfx").toFile().getAbsoluteFile().equals(editor.getCurrentProjectFile().getAbsoluteFile()));
                Driver.shot("5-not-opened-" + f);
                press(button("Confirm"));
            });
            d.ticks(5);
            d.client(() -> Driver.check(f + ": and its button closes it", dialogs().isEmpty()));
            minimise(d);
        }
        gobo(d, "");
        d.client(() -> editor.fileMenu.openProject(new File("shots/away.spellfx")));
        d.ticks(5);
        here(d);
        d.client(() -> {
            Driver.check("a file away from the game's folders says that it is never read", says("The game does not read this file"));
            Driver.shot("5-away");
        });
    }

    // ---- hands and eyes -----------------------------------------------------------------------------------------------

    /** One command, and the editor that it brought. */
    private static void gobo(final Driver d, final String rest) {
        d.command("gobo" + rest);
        d.until(() -> Minecraft.getInstance().screen instanceof ModularUIScreen);
        d.ticks(25);
        d.client(() -> {
            editor = null;
            walk(((ModularUIScreen) Minecraft.getInstance().screen).modularUI.ui.rootElement, e -> {
                if (e instanceof final EditorWindow w) window = w;
            });
            if (window.getCurrentEditor() instanceof final SpellEditor e) editor = e;
            if (editor == null) throw new IllegalStateException("no spell editor in the window");
        });
    }

    /** Answers LDLib2's question whether to open it in a second tab: no, here. */
    private static void here(final Driver d) {
        d.client(() -> {
            Driver.check("with a spell open, the editor asks before it opens another", dialogs().size() == 1);
            walk(dialogs().getFirst(), e -> {
                if (e instanceof final Button b && b.hasClass("__reject-button__")) press(b);
            });
        });
        d.ticks(30);
    }

    private static void minimise(final Driver d) {
        d.client(() -> window.minimizeWindow());
        d.until(() -> Minecraft.getInstance().screen == null);
        d.ticks(5);
    }

    private static CompoundTag project() {
        return editor.getCurrentProject().serializeNBT(Platform.getFrozenRegistry());
    }

    private static ListTag objects(final CompoundTag project) {
        return project.getCompound("data").getCompound("fx").getCompound("fxData").getList("fxObjects", Tag.TAG_COMPOUND);
    }

    /** How many spell colours the open project would save. */
    private static int colours() {
        return project().toString().split(SpellColour.NAME, -1).length - 1;
    }

    private static List<String> files() throws Exception {
        try (Stream<Path> in = Files.list(FILES)) {
            return in.map(f -> f.getFileName().toString()).sorted().toList();
        }
    }

    private static int amount(final String emitter) {
        return ((ParticleEmitter) find(emitter)).getParticleAmount();
    }

    private static IFXObject find(final String name) {
        return editor.runtime.objects.values().stream().filter(o -> name.equals(o.getName())).findFirst().orElseThrow(() -> new IllegalStateException("no object " + name));
    }

    private static void inspect(final IFXObject o) {
        editor.inspectorView.inspect(o, null, null);
        editor.sceneView.sceneEditor.setTransformGizmoTarget(o.transform());
    }

    private static List<Dialog> dialogs() {
        final List<Dialog> out = new ArrayList<>();
        walk(editor.getModularUI().ui.rootElement, e -> {
            if (e instanceof final Dialog f) out.add(f);
        });
        return out;
    }

    /** Whether these words stand anywhere in the window. */
    private static boolean says(final String part) {
        final boolean[] found = new boolean[1];
        walk(editor.getModularUI().ui.rootElement, e -> {
            if (e instanceof final TextElement t && t.getText().getString().contains(part)) found[0] = true;
        });
        return found[0];
    }

    private static Button button(final String text) {
        final Button[] found = new Button[1];
        walk(editor.getModularUI().ui.rootElement, e -> {
            if (e instanceof final Button b && b.text.getText().getString().equals(text)) found[0] = b;
        });
        if (found[0] == null) throw new IllegalStateException("no button " + text);
        return found[0];
    }

    /** The rows of the menu that is open in this element's window, by what they say. */
    private static Map<String, UIElement> menu(final UIElement in) {
        final Map<String, UIElement> rows = new LinkedHashMap<>();
        walk(in.getModularUI().ui.rootElement, e -> {
            if (e instanceof final Menu<?, ?> m) m.getNodeUIs().forEach((node, ui) -> rows.put(node.getKey() instanceof final net.minecraft.util.Tuple<?, ?> t && t.getB() instanceof final Component c ? c.getString() : "?", ui));
        });
        return rows;
    }

    private static void press(final UIElement on) {
        for (final String what : new String[] {UIEvents.MOUSE_DOWN, UIEvents.MOUSE_UP}) {
            final UIEvent e = UIEvent.create(what);
            e.button = 0;
            e.target = on;
            UIEventDispatcher.dispatchEvent(e);
        }
    }

    private static void walk(final UIElement e, final Consumer<UIElement> see) {
        see.accept(e);
        for (final UIElement c : List.copyOf(e.getChildren())) walk(c, see);
    }

    private static void say(final String what, final Iterable<String> words) {
        final JsonObject o = new JsonObject();
        o.addProperty(what, String.join(" | ", words));
        Driver.say(o);
    }

    private GoboScene() {
    }
}
