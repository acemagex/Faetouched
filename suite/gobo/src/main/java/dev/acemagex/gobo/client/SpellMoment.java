package dev.acemagex.gobo.client;

import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import com.lowdragmc.lowdraglib2.editor.ui.sceneeditor.sceneobject.IScene;
import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.Icons;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.photon.client.gameobject.FXObject;
import com.lowdragmc.photon.client.gameobject.FXObjectType;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import org.jetbrains.annotations.Nullable;

/**
 * An object in Photon's hierarchy that says when in a cast everything under it plays, and how much of it there may be. Photon
 * knows it by the annotation alone. A saved file is read by Heddle, by the names of these fields
 * (suite/heddle/docs/spell-files.md), so none may be renamed; a game without Gobo needs nothing of this class.
 */
public final class SpellMoment extends FXObject {

    /** A cast's moments in their order, by the words that a spell file holds. */
    public enum Moment { charge, release, flight, impact, linger, fade }

    @LDLRegisterClient(name = "spell_moment", registry = "photon:fx_object", priority = 50)
    public static final FXObjectType TYPE = new FXObjectType() {
        @Override
        public IFXObject create() {
            return new SpellMoment();
        }

        @Override
        public IGuiTexture icon() {
            return Icons.PLAY;
        }
    };

    /** The one moment that a preview shows, by the effect it plays; one that isn't here shows all. */
    private static final Map<IScene, Moment> ALONE = Collections.synchronizedMap(new WeakHashMap<>());

    @Configurable(name = "gobo.moment", tips = "gobo.moment.tips")
    private Moment moment = Moment.charge;

    @Configurable(name = "gobo.most", tips = "gobo.most.tips")
    @ConfigNumber(range = {0, 4000}, wheel = 10)
    private int most = 200;

    @Configurable(name = "gobo.length", tips = "gobo.length.tips")
    @ConfigNumber(range = {0, 1200}, wheel = 1)
    private int length;

    public SpellMoment() {
    }

    public SpellMoment(final Moment moment, final int most, final int length) {
        this.moment = moment;
        this.most = most;
        this.length = length;
        setName(moment.name());
    }

    /** Shows one moment alone in the preview of one effect, or with null all of them. Nothing of it is saved. */
    static void showAlone(final IScene effect, @Nullable final Moment moment) {
        if (moment == null) ALONE.remove(effect);
        else ALONE.put(effect, moment);
    }

    @Nullable
    static Moment shownAlone(final IScene effect) {
        return ALONE.get(effect);
    }

    public Moment moment() {
        return moment;
    }

    @Override
    public FXObjectType getFXObjectType() {
        return TYPE;
    }

    @Override
    public IFXObject shallowCopy() {
        return new SpellMoment(moment, most, length);
    }

    /** Nothing here is kept in Photon's own space. Without this word (2.2.14) it would hold the whole effect at the world's origin, less exact far away. */
    @Override
    protected void shiftFxSpace(final float dx, final float dy, final float dz) {
        super.shiftFxSpace(dx, dy, dz);
    }

    /** Photon asks every object's parents, so one word here switches all that is under it. */
    @Override
    public boolean isActive() {
        if (!super.isActive()) return false;
        final IScene effect = getScene();
        final Moment alone = effect == null ? null : ALONE.get(effect);
        return alone == null || alone == moment;
    }
}
