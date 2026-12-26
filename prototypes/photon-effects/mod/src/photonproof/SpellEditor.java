package photonproof;

import com.lowdragmc.lowdraglib2.editor.ui.Editor;
import com.lowdragmc.lowdraglib2.editor.ui.View;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.photon.gui.editor.FXEditor;
import net.minecraft.resources.ResourceLocation;

/** Photon's editor with one panel of ours beside its own and our file type in its File menu. */
public final class SpellEditor extends FXEditor {

    public static final ResourceLocation WINDOW = ResourceLocation.fromNamespaceAndPath("photonproof", "spell_editor");

    final View castView = new View("Cast");

    public SpellEditor() {
        castView.addChild(button("Whole effect", () -> show(null)));
        for (final MomentObject.Moment m : MomentObject.Moment.values()) castView.addChild(button("Play " + m, () -> show(m)));
        castView.addChild(button("Gem: violet", () -> gem(0xFF9B4DFF)));
        castView.addChild(button("Gem: green", () -> gem(0xFF35D07F)));
        leftWindow.getLeftBottom().addView(castView);
    }

    private static Button button(final String text, final Runnable then) {
        return new Button().setText(text, false).setOnClick(e -> then.run());
    }

    void show(final MomentObject.Moment moment) {
        MomentObject.shown = moment;
        reloadEffect();
    }

    void gem(final int argb) {
        SpellColour.previewGem = argb;
        reloadEffect();
    }

    @Override
    protected void initMenus() {
        super.initMenus();
        fileMenu.addProjectProvider(SpellProject.TYPE);
    }

    @Override
    protected Editor createNewEditorInstance() {
        return new SpellEditor();
    }
}
