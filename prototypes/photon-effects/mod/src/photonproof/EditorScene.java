package photonproof;

import com.google.gson.JsonObject;
import com.lowdragmc.lowdraglib2.Platform;
import com.lowdragmc.lowdraglib2.editor.project.ProjectType;
import com.lowdragmc.lowdraglib2.editor.ui.Editor;
import com.lowdragmc.lowdraglib2.editor.ui.EditorWindow;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.utils.AssetMounts;
import com.lowdragmc.photon.PhotonRegistries;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.configurator.NumberFunctionConfigurator;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.lowdragmc.photon.gui.editor.FXEditor;
import com.lowdragmc.photon.gui.editor.FXProject;
import java.io.File;
import java.nio.file.Files;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import org.joml.Vector3f;

/** Our elements in Photon's own editor, then the same in an editor of ours that saves text into a folder of the pack's. */
final class EditorScene {

    /** Stands for kubejs/assets/<namespace>: a folder outside ldlib2/assets that git and packs read. */
    static final File PACK = new File("pack/assets/prooftest");
    static final File TEXT = new File(PACK, "spell_effects/bolt.spellfx");

    private static FXEditor editor;

    static void add(final Driver d) {
        photons(d);
        ours(d);
    }

    private static void photons(final Driver d) {
        final File file = new File("ldlib2/assets/prooftest/bolt.fxproj");
        open(d, FXEditor.WINDOW_ID, FXEditor::new, FXProject.TYPE, () -> Bolt.fill(new FXProject()), file);
        d.client(() -> {
            Driver.check("Photon's Add menu lists the moment", PhotonRegistries.FX_OBJECTS.get("spell_moment") == MomentObject.TYPE && MomentObject.TYPE.showInAddMenu());
            Driver.check("Photon's hierarchy holds the six moments", editor.runtime.objects.values().stream().filter(o -> o instanceof MomentObject).count() == 6);
            inspect(find("linger"));
        });
        d.ticks(20);
        d.client(() -> Driver.shot("1-photons-editor-moment"));
        d.client(() -> inspect(find("Glow")));
        d.ticks(20);
        d.client(() -> {
            final int[] rows = new int[2];
            walk(editor.inspectorView, e -> {
                if (!(e instanceof final NumberFunctionConfigurator c)) return;
                rows[0]++;
                if (c.getValue() instanceof SpellColour) rows[1]++;
            });
            final JsonObject o = new JsonObject();
            o.addProperty("numberRows", rows[0]);
            o.addProperty("showingSpellColour", rows[1]);
            Driver.say(o);
            Driver.check("the inspector shows a spell colour", rows[1] > 0);
            Driver.shot("2-photons-editor-colour");
        });
        // changed in the editor, saved by the editor's own Save, read again
        d.client(() -> {
            final CompoundTag before = editor.getCurrentProject().serializeNBT(Platform.getFrozenRegistry());
            find("Glow").transform().localPosition(new Vector3f(0, 0.25F, 0));
            editor.saveProject(null, false);
            final CompoundTag now = editor.getCurrentProject().serializeNBT(Platform.getFrozenRegistry());
            final CompoundTag read = FXProject.TYPE.loadProjectFromFile(file).serializeNBT(Platform.getFrozenRegistry());
            Driver.check("control: the change is a change", !now.equals(before));
            Driver.check("saved as .fxproj and read again, the same", read.equals(now) && read.toString().contains("spell_moment") && read.toString().contains(SpellColour.NAME));
        });
        close(d);
    }

    private static void ours(final Driver d) {
        d.client(() -> {
            Files.createDirectories(PACK.toPath());
            AssetMounts.mount("prooftest", PACK, "Proof");
        });
        open(d, SpellEditor.WINDOW, SpellEditor::new, SpellProject.TYPE, () -> Bolt.fill(new SpellProject()), TEXT);
        d.client(() -> {
            // a creature to aim at, in the preview's own little world
            final var target = EntityType.PIG.create(editor.sceneView.level);
            target.setPos(1.5, 1, 0.5);
            editor.sceneView.level.addEntity(target);
        });
        for (final MomentObject.Moment m : new MomentObject.Moment[]{MomentObject.Moment.linger, MomentObject.Moment.charge, null}) {
            d.client(() -> ((SpellEditor) editor).show(m));
            d.ticks(25);
            d.client(() -> {
                final JsonObject o = new JsonObject();
                o.addProperty("preview", String.valueOf(m));
                for (final IFXObject x : editor.runtime.objects.values()) if (x instanceof final ParticleEmitter e) o.addProperty(e.getName(), e.getParticleAmount());
                Driver.say(o);
                if (m != null) {
                    Driver.check("the preview shows " + m + " alone", editor.runtime.objects.values().stream().allMatch(x -> !(x instanceof final ParticleEmitter e)
                            || e.getParticleAmount() > 0 == e.getName().equals(m == MomentObject.Moment.linger ? "Glow" : "Gathering")));
                }
                Driver.shot("3-our-editor-" + m);
            });
        }
        d.client(() -> {
            editor.saveProject(null, false);
            final CompoundTag now = editor.getCurrentProject().serializeNBT(Platform.getFrozenRegistry());
            final CompoundTag read = SpellProject.TYPE.loadProjectFromFile(TEXT).serializeNBT(Platform.getFrozenRegistry());
            Driver.check("saved as text in the pack's folder and read again, the same", read.equals(now));
            final String first = Files.readString(TEXT.toPath());
            SpellProject.TYPE.saveProjectToFile(SpellProject.TYPE.loadProjectFromFile(TEXT), TEXT);
            Driver.check("saving again writes the same text", first.equals(Files.readString(TEXT.toPath())));
            final JsonObject o = new JsonObject();
            o.addProperty("textLines", first.lines().count());
            o.addProperty("textBytes", first.length());
            Driver.say(o);
        });
        close(d);
        d.client(() -> MomentObject.shown = null);
    }

    private static void open(final Driver d, final ResourceLocation id, final Supplier<Editor> create, final ProjectType type, final Supplier<FXProject> project, final File file) {
        d.client(() -> {
            final EditorWindow window = EditorWindow.open(id, create);
            Minecraft.getInstance().setScreen(new ModularUIScreen(new ModularUI(UI.of(window)).shouldCloseOnEsc(false).shouldCloseOnKeyInventory(false), Component.empty()));
            walk(window, e -> {
                if (e instanceof final FXEditor f) editor = f;
            });
        });
        d.ticks(20);
        d.client(() -> {
            if (editor == null) throw new IllegalStateException("no editor in the window");
            Files.createDirectories(file.toPath().toAbsolutePath().getParent());
            final FXProject p = project.get();
            type.saveProjectToFile(p, file);
            editor.loadProject(p, file);
            final var renderer = editor.sceneView.sceneEditor.scene.getRenderer();
            if (renderer != null) renderer.setCameraLookAt(new Vector3f(0.5F, 1.5F, 0.5F), 7, 1.2, 0.4);
        });
        d.ticks(20);
    }

    private static void close(final Driver d) {
        d.client(() -> {
            editor.closeCurrentProject(false, null);
            editor = null;
            Minecraft.getInstance().setScreen(null);
        });
        d.ticks(10);
    }

    private static IFXObject find(final String name) {
        return editor.runtime.objects.values().stream().filter(o -> name.equals(o.getName())).findFirst().orElseThrow(() -> new IllegalStateException("no object " + name));
    }

    private static void inspect(final IFXObject o) {
        editor.inspectorView.inspect(o, null, null);
        editor.sceneView.sceneEditor.setTransformGizmoTarget(o.transform());
    }

    private static void walk(final UIElement e, final java.util.function.Consumer<UIElement> see) {
        see.accept(e);
        for (final UIElement c : e.getChildren()) walk(c, see);
    }

    private EditorScene() {
    }
}
