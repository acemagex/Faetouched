package dev.acemagex.gobo.client;

import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.ui.NumberConfigurator;
import com.lowdragmc.lowdraglib2.configurator.ui.SelectorConfigurator;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.syncdata.annotation.Persisted;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunctionConfig;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.color.HDRColorFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.configurator.NumberFunctionConfigurator;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import org.joml.Vector4f;

/**
 * A colour that names the cast's gem or wood in place of a fixed one. It lives in the editor and in the saved file; a cast is given
 * a gradient of Photon's own in its place, made by Heddle, and the preview here shows that very gradient. The saved names are read
 * by Heddle, so none may be renamed.
 */
@LDLRegisterClient(name = SpellColour.NAME, registry = "photon:number_function")
public final class SpellColour implements HDRColorFunction {

    public static final String NAME = "spell_colour";

    public enum Of { gem, wood }

    /** The colours that the preview is cast in, as Heddle's {@code /heddle effects preview} has them. */
    private static final int GEM = 0x9B4DFF;
    private static final int WOOD = 0xC98A4B;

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

    /** The gradient of these four, kept while they stay as they are: it is asked for every particle in every frame. */
    private record Made(Of of, float white, float fade, float glow, NumberFunction gradient) { }

    private volatile Made made;

    public SpellColour() {
    }

    public SpellColour(final Of of, final float white, final float fade, final float glow) {
        this.of = of;
        this.white = white;
        this.fade = fade;
        this.glow = glow;
    }

    @Override
    public void sampleHDR(final float t, final Supplier<Float> lerp, final Vector4f out) {
        HDRColorFunction.sample(gradient(), t, lerp, out);
    }

    private NumberFunction gradient() {
        final Made m = made;
        if (m != null && m.of == of && m.white == white && m.fade == fade && m.glow == glow) return m.gradient;
        final CompoundTag tag = new CompoundTag();
        tag.put("colour", serializeWrapper());
        HeddleClientApi.spellFiles().colour(tag, GEM, WOOD);
        final NumberFunction gradient = NumberFunction.deserializeWrapper(tag.get("colour"));
        // one of ours would ask itself for ever
        made = new Made(of, white, fade, glow, gradient instanceof SpellColour ? NumberFunction.color(-1) : gradient);
        return made.gradient;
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
                new SelectorConfigurator<>("gobo.of", () -> of, v -> {
                    of = v;
                    configurator.updateValue(this);
                }, Of.gem, true, List.of(Of.values()), Of::name),
                number(configurator, "gobo.white", 1F, () -> white, v -> white = v),
                number(configurator, "gobo.fade", 1F, () -> fade, v -> fade = v),
                number(configurator, "gobo.glow", 8F, () -> glow, v -> glow = v));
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
