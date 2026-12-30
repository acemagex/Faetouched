package dev.acemagex.gobo.client;

import com.lowdragmc.lowdraglib2.Platform;
import com.lowdragmc.lowdraglib2.editor.project.IProject;
import com.lowdragmc.lowdraglib2.editor.project.ProjectType;
import com.lowdragmc.lowdraglib2.editor.ui.Editor;
import com.lowdragmc.lowdraglib2.gui.texture.Icons;
import com.lowdragmc.photon.gui.editor.FXProject;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.SpellFiles;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.SnbtPrinterTagVisitor;
import org.jetbrains.annotations.Nullable;

/**
 * Photon's project under a file type of ours, kept as text: git shows what changed in it, and Heddle plays it from the pack's own
 * assets folder, with nothing to export.
 */
public final class SpellProject extends FXProject {

    /** Its name is also the key of its word in the menus, and of the panel layout that LDLib2 keeps for it. */
    public static final ProjectType TYPE = new ProjectType(Icons.PLAY, "gobo_spell", SpellFiles.ENDING, SpellProject::new) {
        @Override
        public File getRootSavePath(final IProject project, final File projectRoot) {
            return SpellEditor.places().assets().getFirst().toFile();
        }

        @Override
        public File getDefaultSaveFile(final IProject project, final File projectRoot) {
            return SpellEditor.freeFile().toFile();
        }

        @Override
        public void saveProjectToFile(final IProject project, final File file) throws IOException {
            final String text = write(project.serializeNBT(Platform.getFrozenRegistry()), file.toPath());
            if (project instanceof final SpellProject p) p.seen(file.toPath(), text);
        }

        @Override
        public IProject loadProjectFromFile(final File file) throws IOException {
            final String text = Files.readString(file.toPath());
            return made(parse(text), file.toPath(), text);
        }

        @Override
        public boolean isProjectDirty(final IProject project, final File file) throws IOException {
            return !project.serializeNBT(Platform.getFrozenRegistry()).equals(read(file.toPath()));
        }

        /**
         * A file that Photon here can't read whole is not opened, since saving it would lose the rest without a word. Every way to
         * a spell file, from a menu, the asset browser or the command, ends here. One that a tab has open is shown there, as it was
         * left: of two copies, the one saved last would take the other's place.
         */
        @Override
        public void openProject(final Editor editor, final File file) {
            final SpellEditor tab = editor instanceof final SpellEditor e ? e.tabOf(file.toPath()) : null;
            if (tab != null) {
                tab.toFront();
                if (tab.getCurrentProject() instanceof final SpellProject p && p.knows(file.toPath())) return;
            }
            final Editor in = tab != null ? tab : editor;
            final SpellProject project;
            try {
                final String text = Files.readString(file.toPath());
                final CompoundTag tag = parse(text);
                final Optional<String> unread = HeddleClientApi.spellFiles().unread(tag);
                if (unread.isPresent()) {
                    SpellEditor.say(in, "gobo.not_opened", "gobo.not_opened.loss", file.getName(), unread.get());
                    return;
                }
                project = made(tag, file.toPath(), text);
            } catch (final IOException e) {
                SpellEditor.say(in, "gobo.not_opened", "gobo.not_opened.unreadable", file.getName(), e.getMessage());
                return;
            }
            if (tab != null) tab.askToReadAnew(project, file);
            else editor.loadProject(project, file);
        }
    };

    /** The file that this project was read from or last saved to, and its text then. */
    @Nullable
    private Path at;
    private String text = "";

    private void seen(final Path file, final String as) {
        at = SpellEditor.plain(file);
        text = lines(as);
    }

    /** Whether a file still holds what this project was read from or last saved as. If not, another tab or program wrote it since. */
    boolean knows(final Path file) {
        try {
            return SpellEditor.plain(file).equals(at) && lines(Files.readString(file)).equals(text);
        } catch (final IOException e) {
            return false;
        }
    }

    /** Git may give a file Windows' line ends, which changes nothing in it. */
    private static String lines(final String s) {
        return s.replace("\r\n", "\n");
    }

    private static SpellProject made(final CompoundTag tag, final Path file, final String text) {
        final SpellProject p = new SpellProject();
        p.deserializeNBT(Platform.getFrozenRegistry(), tag);
        p.seen(file, text);
        return p;
    }

    private static CompoundTag parse(final String text) throws IOException {
        return HeddleClientApi.spellFiles().parse(text).getOrThrow(IOException::new);
    }

    public static CompoundTag read(final Path file) throws IOException {
        return parse(Files.readString(file));
    }

    /** In one step, so that nobody who reads the folder meanwhile finds half a file. Gives the text. */
    private static String write(final CompoundTag tag, final Path file) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        final Path half = file.resolveSibling(file.getFileName() + ".part");
        try {
            final String text = new SnbtPrinterTagVisitor(" ", 0, new ArrayList<>()).visit(tag) + "\n";
            Files.writeString(half, text);
            Files.move(half, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            return text;
        } finally {
            Files.deleteIfExists(half);
        }
    }

    /** A new spell has its six moments ready, in the order of a cast. An empty one plays nothing, and Heddle takes it as not there. */
    @Override
    public void initNewProject() {
        for (final SpellMoment.Moment m : SpellMoment.Moment.values()) getFx().getFxData().objects().add(new SpellMoment(m, MOST, 0));
    }

    /** As Heddle counts where a file says nothing. */
    private static final int MOST = 200;

    @Override
    public ProjectType getProjectType() {
        return TYPE;
    }
}
