package photonproof;

import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.Icons;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.photon.client.gameobject.FXObject;
import com.lowdragmc.photon.client.gameobject.FXObjectType;
import com.lowdragmc.photon.client.gameobject.IFXObject;

/**
 * The first element of ours in Photon's editor: a folder in the hierarchy that says when in a cast its children play, and how
 * many particles they may have together. It is known to Photon by the annotation alone.
 */
public final class MomentObject extends FXObject {

    /** Heddle's own words (EffectMoment), in the order of a cast. */
    public enum Moment { charge, release, flight, impact, linger, fade }

    @LDLRegisterClient(name = "spell_moment", registry = "photon:fx_object", priority = 50)
    public static final FXObjectType TYPE = new FXObjectType() {
        @Override
        public IFXObject create() {
            return new MomentObject();
        }

        @Override
        public IGuiTexture icon() {
            return Icons.PLAY;
        }
    };

    /** The moment that the editor's preview shows; null shows all. Never set outside the editor. */
    static volatile Moment shown;

    @Configurable(name = "photonproof.moment", tips = "photonproof.moment.tips")
    private Moment moment = Moment.charge;

    @Configurable(name = "photonproof.most", tips = "photonproof.most.tips")
    @ConfigNumber(range = {0, 4000}, wheel = 10)
    private int most = 200;

    public MomentObject() {
    }

    public MomentObject(final Moment moment, final int most) {
        this.moment = moment;
        this.most = most;
        setName(moment.name());
    }

    public Moment moment() {
        return moment;
    }

    public int most() {
        return most;
    }

    @Override
    public FXObjectType getFXObjectType() {
        return TYPE;
    }

    @Override
    public IFXObject shallowCopy() {
        return new MomentObject(moment, most);
    }

    /** Nothing here is kept in Photon's own space. Without this word (2.2.14) it would hold the whole effect at the world's origin, less exact far away. */
    @Override
    protected void shiftFxSpace(final float dx, final float dy, final float dz) {
        super.shiftFxSpace(dx, dy, dz);
    }

    /** Photon asks every object's parents, so one word here switches the whole folder. */
    @Override
    public boolean isActive() {
        final Moment now = shown;
        return (now == null || now == moment) && super.isActive();
    }
}
