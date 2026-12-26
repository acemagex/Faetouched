package dev.acemagex.gobo.client;

import com.lowdragmc.lowdraglib2.LDLib2;
import com.lowdragmc.lowdraglib2.editor.keymap.EditorAction;
import com.lowdragmc.lowdraglib2.editor.keymap.EditorActions;
import com.lowdragmc.lowdraglib2.editor.keymap.KeyChord;
import com.lowdragmc.lowdraglib2.editor.keymap.KeymapCategories;
import com.lowdragmc.lowdraglib2.editor.project.IProject;
import com.lowdragmc.lowdraglib2.editor.ui.Editor;
import com.lowdragmc.lowdraglib2.editor.ui.EditorWindow;
import com.lowdragmc.lowdraglib2.gui.texture.Icons;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Dialog;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextElement;
import com.lowdragmc.lowdraglib2.utils.AssetMounts;
import com.lowdragmc.photon.gui.editor.FXEditor;
import com.mojang.logging.LogUtils;
import dev.acemagex.gobo.Gobo;
import dev.acemagex.gobo.Places;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.SpellFiles;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModInfo;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

/**
 * Photon's own editor, extended: one panel beside Photon's, our two elements in its lists, and spell files in place of Photon's
 * file kinds. What Photon adds to its editor in later versions is here too.
 */
public final class SpellEditor extends FXEditor {

    public static final ResourceLocation WINDOW = ResourceLocation.fromNamespaceAndPath(Gobo.MOD_ID, "spell_editor");
    private static final Logger LOG = LogUtils.getLogger();

    /** The namespace that a new file goes to where none is named: the one last worked in. */
    @Nullable
    private static String namespace;

    public SpellEditor() {
        leftWindow.getLeftBottom().addView(new SpellView(this));
    }

    // ---- where files are ----------------------------------------------------------------------------------------------

    public static Places places() {
        return new Places(HeddleClientApi.spellFiles().folders(), SpellFiles.FOLDER, SpellFiles.ENDING);
    }

    /** A file that is not there yet, for a spell that was never saved. */
    static Path freeFile() {
        final Places places = places();
        final Path root = places.assets().getFirst();
        final String in = namespace != null ? namespace : places.namespaces(root).stream().findFirst().orElse(null);
        if (in == null) return root.resolve("new" + SpellFiles.ENDING);   // outside; the panel says so once it is saved there
        for (int n = 1; ; n++) {
            final Path file = places.file(ResourceLocation.fromNamespaceAndPath(in, n == 1 ? "new" : "new_" + n));
            if (!Files.exists(file)) return file;
        }
    }

    /**
     * Makes each namespace's assets folder its home in LDLib2, so that a picture picked in the editor is written into the file by
     * the name that the pack serves it under.
     */
    private static void makeHomes() {
        final Places places = places();
        final Set<String> mods = ModList.get().getMods().stream().map(IModInfo::getModId).collect(Collectors.toSet());
        for (final Path root : places.assets()) {
            final Set<String> names = new TreeSet<>(places.namespaces(root));
            if (namespace != null && root.equals(places.assets().getFirst())) names.add(namespace);
            for (final String n : names) {
                if (AssetMounts.get(n) != null || !Places.mayBeHome(n, mods, LDLib2.getAssetsDir().toPath())) continue;
                try {
                    AssetMounts.mount(n, root.resolve(n).toFile(), n);
                } catch (final IllegalArgumentException e) {
                    LOG.warn("Gobo: the folder {} can't be the home of its namespace: {}", root.resolve(n), e.getMessage());
                }
            }
        }
    }

    // ---- the window ---------------------------------------------------------------------------------------------------

    /**
     * Opens the editor's window, or brings it back as it was left, and hands the editor on. From here on Heddle also reads saved
     * files at once, so that a cast shows what was just saved.
     *
     * @param in the namespace that is worked in; null for no change
     */
    static void open(@Nullable final String in, final Consumer<SpellEditor> then) {
        if (in != null) namespace = in;
        HeddleClientApi.spellFiles().readLive();
        makeHomes();
        EditorWindow window = EditorWindow.show(WINDOW, SpellEditor::new);
        if (window == null) {   // it is in a window of its own, which has the focus now
            final var own = EditorWindow.osWindowOf(WINDOW);
            if (own == null) return;
            window = own.getEditorWindow();
        }
        if (window.getCurrentEditor() instanceof final SpellEditor editor) then.accept(editor);
    }

    @Override
    protected Editor createNewEditorInstance() {
        return new SpellEditor();
    }

    /** Photon's own file kinds and its export to {@code .fx} stay out: a spell is one text file, which the game reads as it is. */
    @Override
    protected void initMenus() {
        menuContainer.addChildren(fileMenu.createMenuTab(), viewMenu.createMenuTab());
        fileMenu.addProjectProvider(SpellProject.TYPE);
        fileMenu.registerMenuCreator((tab, menu) -> {
            // LDLib2's own looks in the folder ldlib2/assets alone
            final Component open = keymap.menuLabel(EditorActions.OPEN_PROJECT, "ldlib.gui.editor.menu.open");
            menu.remove(open);
            menu.leaf(Icons.OPEN_FILE, open, this::askForFile);
        });
    }

    @Override
    protected void initKeymap() {
        super.initKeymap();
        // under the same name it takes the place of LDLib2's
        keymap.register(EditorAction.builder(EditorActions.OPEN_PROJECT).category(KeymapCategories.FILE).defaultChord(KeyChord.ctrl(GLFW.GLFW_KEY_O)).onAction(this::askForFile).build());
    }

    private void askForFile() {
        final List<File> roots = places().assets().stream().filter(Files::isDirectory).map(Path::toFile).toList();
        if (roots.isEmpty()) {
            say(this, "gobo.not_opened", "gobo.not_opened.no_folder", places().assets().getFirst());
            return;
        }
        Dialog.showFileDialog("ldlib.gui.editor.tips.load_project", roots, f -> f.getParentFile().getName() + "/" + f.getName(), true, null, Dialog.suffixFilter(SpellFiles.ENDING), Dialog.FileFeature.ALL, file -> {
            if (file != null) fileMenu.openProject(file);
        }).show(this);
    }

    @Override
    protected void loadNewProject(final IProject project, @Nullable final File file) {
        super.loadNewProject(project, file);
        if (file != null) places().id(file.toPath()).result().ifPresent(id -> namespace = id.getNamespace());
    }

    /** Whether this file is the one that is open. */
    boolean holds(final Path file) {
        final File open = getCurrentProjectFile();
        return open != null && open.toPath().toAbsolutePath().normalize().equals(file.toAbsolutePath().normalize());
    }

    /** Shows one moment of the cast alone, or with null all of them, from its beginning. */
    public void showAlone(@Nullable final SpellMoment.Moment moment) {
        if (runtime == null) return;
        SpellMoment.showAlone(runtime, moment);
        reloadEffect();
    }

    /** A word in a small window over the editor. LDLib2's own takes a key alone, with nothing filled in. */
    static void say(final Editor editor, final String title, final String key, final Object... with) {
        final Dialog d = new Dialog().setTitle(title);
        d.addContent(new TextElement().textStyle(s -> s.textWrap(TextWrap.WRAP).adaptiveHeight(true)).setText(Component.translatable(key, with)).layout(l -> l.widthPercent(100)));
        d.addButton(new Button().setText("ldlib.gui.tips.confirm").setOnClick(e -> d.close()));
        d.show(editor);
        LOG.warn("Gobo: {}", Component.translatable(key, with).getString());
    }

    /** What is told in the chat, where there is one. */
    static void tell(final Component text) {
        if (Minecraft.getInstance().player != null) Minecraft.getInstance().player.displayClientMessage(text, false);
    }
}
