package photonproof;

import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.ui.NumberConfigurator;
import com.lowdragmc.lowdraglib2.configurator.ui.SelectorConfigurator;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.syncdata.annotation.Persisted;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunctionConfig;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.color.HDRColorFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.configurator.NumberFunctionConfigurator;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.joml.Vector4f;

/**
 * A colour that names an input of the cast, the gem's or the wood's, in place of a fixed one. It lives in the editor and in the
 * saved file only, and shows the two preview colours there. What is played holds a gradient of Photon's own in its place
 * ({@link SpellEffect#bind}), so a player's game needs no element of ours.
 */
@LDLRegisterClient(name = SpellColour.NAME, registry = "photon:number_function")
public final class SpellColour implements HDRColorFunction {

    public static final String NAME = "spell_colour";

    public enum Of { gem, wood }

    static volatile int previewGem = 0xFF9B4DFF;
    static volatile int previewWood = 0xFFC98A4B;

    @Persisted
    private Of of = Of.gem;
    /** How far towards white it begins; it reaches the plain colour at the end of the life. */
    @Persisted
    private float white;
    /** Its opacity at the end of the life. */
    @Persisted
    private float fade = 1F;
    /** Above 1 it blooms. */
    @Persisted
    private float glow = 1F;

    public SpellColour() {
    }

    public SpellColour(final Of of, final float white, final float fade, final float glow) {
        this.of = of;
        this.white = white;
        this.fade = fade;
        this.glow = glow;
    }

    /** The preview goes by the very gradient that a cast is given. */
    @Override
    public void sampleHDR(final float t, final Supplier<Float> lerp, final Vector4f out) {
        SpellEffect.gradient(of == Of.gem ? previewGem : previewWood, white, fade, glow).sampleHDR(t, lerp, out);
    }

    @Override
    public void loadConfig(final NumberFunctionConfig config) {
    }

    @Override
    public NumberFunction copy() {
        return new SpellColour(of, white, fade, glow);
    }

    @Override
    public void createConfigurator(final NumberFunctionConfigurator configurator) {
        configurator.inlineContainer.addChildren(
                new SelectorConfigurator<>("photonproof.of", () -> of, v -> {
                    of = v;
                    configurator.updateValue(this);
                }, Of.gem, true, List.of(Of.values()), Of::name),
                number(configurator, "photonproof.white", 1F, () -> white, v -> white = v),
                number(configurator, "photonproof.fade", 1F, () -> fade, v -> fade = v),
                number(configurator, "photonproof.glow", 8F, () -> glow, v -> glow = v));
    }

    private NumberConfigurator number(final NumberFunctionConfigurator owner, final String name, final float max, final Supplier<Float> get, final Consumer<Float> set) {
        final NumberConfigurator c = new NumberConfigurator(name, get::get, v -> {
            set.accept(v.floatValue());
            owner.updateValue(this);
        }, get.get(), true);
        c.setType(ConfigNumber.Type.FLOAT);
        c.setRange(0F, max);
        c.setWheel(0.1F);
        return c;
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof final SpellColour s && s.of == of && s.white == white && s.fade == fade && s.glow == glow;
    }

    @Override
    public int hashCode() {
        return Objects.hash(of, white, fade, glow);
    }
}
