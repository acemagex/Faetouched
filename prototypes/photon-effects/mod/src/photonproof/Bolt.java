package photonproof;

import com.lowdragmc.photon.client.gameobject.FXObject;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import com.lowdragmc.photon.client.gameobject.emitter.data.EmissionSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.MaterialSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.BlendMode;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.TextureMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Sphere;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.lowdragmc.photon.client.gameobject.light.LightObject;
import com.lowdragmc.photon.gui.editor.FXProject;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import photonproof.MomentObject.Moment;

/** A stand-in bolt with all six moments, made in code. No art: vanilla's round glow in every place. */
final class Bolt {

    /** Spell colours in it: one for each emitter, and the light that flies along. */
    static final int COLOURS = 7;

    static <P extends FXProject> P fill(final P project) {
        final List<IFXObject> to = project.getFx().getFxData().objects();
        moment(to, Moment.charge, 120, emitter("Gathering", 60, 12, -1.5F, 0.12F, 0.9F, new SpellColour(SpellColour.Of.wood, 0.3F, 1F, 1F)));
        moment(to, Moment.release, 60, burst("Flash", 30, 8, 3F, 0.2F, new SpellColour(SpellColour.Of.gem, 0.8F, 0F, 1F)));
        final LightObject light = new LightObject();
        light.setName("Light");
        light.config.setLooping(true);
        light.config.setColor(new SpellColour(SpellColour.Of.gem, 0F, 1F, 1F));
        moment(to, Moment.flight, 150, emitter("Tail", 120, 12, 0.2F, 0.25F, 0.1F, new SpellColour(SpellColour.Of.gem, 0.5F, 0F, 1F)), light);
        moment(to, Moment.impact, 200, burst("Sparks", 60, 14, 5F, 0.15F, new SpellColour(SpellColour.Of.gem, 0.6F, 0F, 1F)));
        final ParticleEmitter zone = emitter("Glow", 100, 20, 0.1F, 0.3F, 1F, new SpellColour(SpellColour.Of.gem, 0F, 0F, 1F));
        // a wider zone has a wider shape, not larger sprites
        zone.config.setScalingMode(ParticleConfig.ScalingMode.Shape);
        moment(to, Moment.linger, 200, zone);
        moment(to, Moment.fade, 60, burst("Embers", 20, 30, 0.5F, 0.1F, new SpellColour(SpellColour.Of.wood, 0F, 0F, 1F)));
        return project;
    }

    private static void moment(final List<IFXObject> to, final Moment when, final int most, final FXObject... children) {
        final MomentObject m = new MomentObject(when, most);
        to.add(m);
        for (final FXObject c : children) {
            c.transform().parent(m.transform(), false);
            to.add(c);
        }
    }

    static ParticleEmitter emitter(final String name, final int perSecond, final int life, final float speed, final float size, final float radius, final NumberFunction colour) {
        final ParticleEmitter e = new ParticleEmitter();
        e.setName(name);
        e.config.setLooping(true);
        e.config.setStartLifetime(NumberFunction.constant(life));
        e.config.setStartSpeed(NumberFunction.constant(speed));
        e.config.setStartSize(new NumberFunction3(size, size, size));
        // Photon counts a rate by the tick
        e.config.emission.setEmissionRate(NumberFunction.constant(perSecond / 20F));
        final Sphere sphere = new Sphere();
        sphere.setRadius(radius);
        e.config.shape.setShape(sphere);
        e.config.setStartColor(NumberFunction.color(-1));
        e.config.colorOverLifetime.setEnable(true);
        e.config.colorOverLifetime.setColor(colour);
        final MaterialSetting glow = new MaterialSetting(new TextureMaterial(ResourceLocation.withDefaultNamespace("textures/particle/glow.png")));
        // without CUSTOM a slot follows its material, and what is set here is passed over in silence
        glow.setRenderStateSource(MaterialSetting.RenderStateSource.CUSTOM);
        final BlendMode add = BlendMode.Preset.ADDITIVE.create(), blend = glow.getBlendMode();
        blend.setSrcColorFactor(add.getSrcColorFactor());
        blend.setDstColorFactor(add.getDstColorFactor());
        blend.setSrcAlphaFactor(add.getSrcAlphaFactor());
        blend.setDstAlphaFactor(add.getDstAlphaFactor());
        e.config.renderer.getMaterials().clear();
        e.config.renderer.getMaterials().add(glow);
        return e;
    }

    private static ParticleEmitter burst(final String name, final int count, final int life, final float speed, final float size, final NumberFunction colour) {
        final ParticleEmitter e = emitter(name, 0, life, speed, size, 0.1F, colour);
        e.config.setLooping(false);
        e.config.setDuration(life);
        final EmissionSetting.Burst b = new EmissionSetting.Burst();
        b.setCount(NumberFunction.constant(count));
        e.config.emission.getBursts().add(b);
        return e;
    }

    private Bolt() {
    }
}
