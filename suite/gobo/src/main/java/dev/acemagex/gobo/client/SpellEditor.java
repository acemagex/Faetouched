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
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import dev.acemagex.gobo.Gobo;
import dev.acemagex.gobo.Places;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.SpellFiles;
import java.io.File;
import java.io.IOException;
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
import org.appliedenergistics.yoga.YogaEdge;
import org.jetbrains.annotations.Nullable;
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
    /** Heddle's folders, as they were when there last was one: its setting may be emptied while the editor is open. */
    private static List<Path> folders = List.of();

    public SpellEditor() {
        // under the hierarchy, not a tab behind it: whether the game can play the spell is to be seen all the time
        leftWindow.splitStyle(s -> s.percentage(62).minPercentage(5).maxPercentage(95)).splitNew(YogaEdge.BOTTOM).getSecond().getLeftTop().addView(new SpellView(this));
    }

    // ---- where files are ----------------------------------------------------------------------------------------------

    public static Places places() {
        final List<Path> now = HeddleClientApi.spellFiles().folders();
        if (!now.isEmpty()) folders = now;
        return new Places(folders, SpellFiles.FOLDER, SpellFiles.ENDING);
    }

    static Path plain(final Path p) {
        return p.toAbsolutePath().normalize();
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
        keymap.register(EditorAction.builder(EditorActions.OPEN_PROJECT).category(KeymapCategories.FILE).defaultChord(KeyChord.ctrl(InputConstants.KEY_O)).onAction(this::askForFile).build());
    }

    private void askForFile() {
        final List<File> roots = places().assets().stream().filter(Files::isDirectory).map(Path::toFile).toList();
        if (roots.isEmpty()) {
            say(this, "gobo.not_opened", "gobo.not_opened.no_folder", places().assets().getFirst());
            return;
        }
        // unfolded where the open spell lies, or a new one would
        final File open = getCurrentProjectFile();
        final File first = open != null && open.exists() ? open : (open != null ? plain(open.toPath()) : freeFile()).getParent().toFile();
        fileDialog("ldlib.gui.editor.tips.load_project", roots, true, first, file -> {
            if (file != null && !fileMenu.openProject(file)) say(this, "gobo.not_opened", "gobo.not_opened.no_file", file.getName());
        });
    }

    private void fileDialog(final String title, final List<File> roots, final boolean there, @Nullable final File first, final Consumer<File> then) {
        Dialog.showFileDialog(title, roots, f -> f.getParentFile().getName() + "/" + f.getName(), there, first, Dialog.suffixFilter(SpellFiles.ENDING), Dialog.FileFeature.ALL, then).show(getModularUI());
    }

    @Override
    protected void loadNewProject(final IProject project, @Nullable final File file) {
        super.loadNewProject(project, file);
        if (hierarchyView.treeList.getRoot() != null) hierarchyView.treeList.expandNode(hierarchyView.treeList.getRoot());   // the moments, not a folded root
        if (file != null) workIn(file);
    }

    /** The ID: a tab has room for a part of the whole path, and would cut off its end, which tells files apart. */
    @Override
    public Component getTitle() {
        final File file = getCurrentProjectFile();
        if (file == null || !(getCurrentProject() instanceof SpellProject)) return super.getTitle();
        return Component.literal(places().id(file.toPath()).result().map(ResourceLocation::toString).orElse(file.getName()));
    }

    private static void workIn(final File file) {
        places().id(file.toPath()).result().ifPresent(id -> namespace = id.getNamespace());
    }

    // ---- tabs ---------------------------------------------------------------------------------------------------------

    /** Whether this file is the one that is open. */
    private boolean holds(final Path file) {
        final File open = getCurrentProjectFile();
        return open != null && plain(open.toPath()).equals(plain(file));
    }

    /** The tab of this window that has a file open, this one first. */
    @Nullable
    SpellEditor tabOf(final Path file) {
        if (holds(file)) return this;
        if (getWindow() == null) return null;
        for (final Editor e : getWindow().getEditors().keySet()) if (e instanceof final SpellEditor s && s.holds(file)) return s;
        return null;
    }

    void toFront() {
        if (getWindow() != null) getWindow().showEditor(this);
    }

    /** Begins a spell that will be saved to this file, or goes to the tab where it was begun. */
    void begin(final Path file) {
        final SpellEditor tab = tabOf(file);
        if (tab != null) tab.toFront();
        else loadProject(SpellProject.TYPE.newEmptyProject(), file.toFile());
    }

    /** For a file that is open here and was written by another since. */
    void askToReadAnew(final SpellProject project, final File file) {
        Dialog.showCheckBox("gobo.changed", Component.translatable("gobo.changed.read", file.getName()), yes -> {
            if (yes) closeCurrentProject(false, () -> loadNewProject(project, file));
        }).show(getModularUI());
    }

    // ---- saving -------------------------------------------------------------------------------------------------------

    @Override
    public void saveProject(@Nullable final Runnable onFinish, final boolean showNotification) {
        final File file = getCurrentProjectFile();
        if (file == null) super.saveProject(onFinish, showNotification);
        else ifItMay(file, () -> super.saveProject(onFinish, showNotification));
    }

    /** LDLib2's own offers one folder, says nothing when it saved nothing, and doesn't ask before it takes a file's place. */
    @Override
    public void saveAsProject(@Nullable final File suggested, @Nullable final Runnable onFinish) {
        if (!(getCurrentProject() instanceof SpellProject)) {
            super.saveAsProject(suggested, onFinish);
            return;
        }
        final List<Path> roots = places().assets();
        Path first = suggested != null ? plain(suggested.toPath()) : freeFile();
        final Path wanted = first;
        if (roots.stream().noneMatch(wanted::startsWith)) first = freeFile().resolveSibling(wanted.getFileName());
        try {
            Files.createDirectories(first.getParent());   // the dialog can choose only a folder that is on the disk
        } catch (final IOException e) {
            say(this, "gobo.not_saved", "gobo.not_saved.folder", first.getParent().toString(), String.valueOf(e.getMessage()));
            return;
        }
        fileDialog("ldlib.gui.editor.tips.save_as", roots.stream().map(Path::toFile).toList(), false, first.toFile(), picked -> {
            if (picked == null || picked.isDirectory()) {
                say(this, "gobo.not_saved", "gobo.not_saved.no_name");
                return;
            }
            final File file = picked.getName().endsWith(SpellFiles.ENDING) ? picked : new File(picked.getParentFile(), picked.getName() + SpellFiles.ENDING);
            ifItMay(file, () -> {
                if (!writeProject(file)) return;
                currentProjectFile = file;
                recordRecentProject();
                workIn(file);
                makeHomes();
                if (onFinish != null) onFinish.run();
            });
        });
    }

    /** Goes on where the open spell takes nobody's place in this file, or the author says that it shall. */
    private void ifItMay(final File file, final Runnable save) {
        if (!file.exists() || !(getCurrentProject() instanceof final SpellProject p) || p.knows(file.toPath())) {
            save.run();
            return;
        }
        Dialog.showCheckBox("gobo.replace", Component.translatable(holds(file.toPath()) ? "gobo.replace.changed" : "gobo.replace.other", file.getName()), yes -> {
            if (yes) save.run();
        }).show(getModularUI());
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
