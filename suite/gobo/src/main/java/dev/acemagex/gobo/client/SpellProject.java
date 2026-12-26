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
            write(project.serializeNBT(Platform.getFrozenRegistry()), file.toPath());
        }

        @Override
        public IProject loadProjectFromFile(final File file) throws IOException {
            return made(read(file.toPath()));
        }

        @Override
        public boolean isProjectDirty(final IProject project, final File file) throws IOException {
            return !project.serializeNBT(Platform.getFrozenRegistry()).equals(read(file.toPath()));
        }

        /**
         * A file that Photon here can't read whole is not opened, since saving it would lose the rest without a word. Every way to
         * a file, from a menu, the asset browser or the command, ends here.
         */
        @Override
        public void openProject(final Editor editor, final File file) {
            final CompoundTag tag;
            try {
                tag = read(file.toPath());
            } catch (final IOException e) {
                SpellEditor.say(editor, "gobo.not_opened", "gobo.not_opened.unreadable", file.getName(), e.getMessage());
                return;
            }
            final Optional<String> unread = HeddleClientApi.spellFiles().unread(tag);
            if (unread.isPresent()) SpellEditor.say(editor, "gobo.not_opened", "gobo.not_opened.loss", file.getName(), unread.get());
            else editor.loadProject(made(tag), file);
        }
    };

    private static SpellProject made(final CompoundTag tag) {
        final SpellProject p = new SpellProject();
        p.deserializeNBT(Platform.getFrozenRegistry(), tag);
        return p;
    }

    public static CompoundTag read(final Path file) throws IOException {
        return HeddleClientApi.spellFiles().parse(Files.readString(file)).getOrThrow(IOException::new);
    }

    /** In one step, so that nobody who reads the folder meanwhile finds half a file. */
    private static void write(final CompoundTag tag, final Path file) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        final Path half = file.resolveSibling(file.getFileName() + ".part");
        try {
            Files.writeString(half, new SnbtPrinterTagVisitor(" ", 0, new ArrayList<>()).visit(tag) + "\n");
            Files.move(half, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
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
