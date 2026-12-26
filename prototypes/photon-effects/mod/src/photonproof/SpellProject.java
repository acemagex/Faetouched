package photonproof;

import com.lowdragmc.lowdraglib2.Platform;
import com.lowdragmc.lowdraglib2.editor.project.IProject;
import com.lowdragmc.lowdraglib2.editor.project.ProjectType;
import com.lowdragmc.lowdraglib2.gui.texture.Icons;
import com.lowdragmc.photon.gui.editor.FXProject;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.SnbtPrinterTagVisitor;
import net.minecraft.nbt.TagParser;

/** Photon's project under a file type of ours, kept as text: git shows what changed, and Photon's own editor needs no change. */
public final class SpellProject extends FXProject {

    public static final ProjectType TYPE = new ProjectType(Icons.PLAY, "spell_effect", ".spellfx", SpellProject::new) {
        @Override
        public void saveProjectToFile(final IProject project, final File file) throws Exception {
            Files.createDirectories(file.toPath().getParent());
            Files.writeString(file.toPath(), new SnbtPrinterTagVisitor(" ", 0, new ArrayList<>()).visit(project.serializeNBT(Platform.getFrozenRegistry())) + "\n");
        }

        @Override
        public IProject loadProjectFromFile(final File file) throws Exception {
            final SpellProject p = new SpellProject();
            p.deserializeNBT(Platform.getFrozenRegistry(), read(file));
            return p;
        }

        @Override
        public boolean isProjectDirty(final IProject project, final File file) throws Exception {
            return !project.serializeNBT(Platform.getFrozenRegistry()).equals(read(file));
        }
    };

    static CompoundTag read(final File file) throws Exception {
        return TagParser.parseTag(Files.readString(file.toPath()));
    }

    @Override
    public ProjectType getProjectType() {
        return TYPE;
    }
}
