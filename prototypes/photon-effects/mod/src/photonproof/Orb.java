package photonproof;

import com.lowdragmc.photon.client.gameobject.FXObject;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import com.lowdragmc.photon.client.gameobject.emitter.data.MaterialSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.VelocityOverLifetimeSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.TextureMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.RandomConstant;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.curve.Curve;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.curve.ECBCurves;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import dev.acemagex.gobo.client.SpellColour;
import dev.acemagex.gobo.client.SpellMoment;
import dev.acemagex.gobo.client.SpellProject;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * The placeholder orb of the Sheerie (knowledge/world/creatures/sheerie.md), one Spell moment made in code: a halo, drifting mist, a
 * bright core and a few motes. The gem is the orb's colour, the wood its core's; how brightly it shines is how dark both are given.
 */
final class Orb {

    static SpellProject project() {
        final SpellProject project = new SpellProject();
        final List<IFXObject> to = project.getFx().getFxData().objects();
        to.clear();
        final SpellMoment held = new SpellMoment(SpellMoment.Moment.linger, 60, 0);
        to.add(held);

        final ParticleEmitter halo = emitter("Halo", "sheerie_glow", 0.5F, 12, 0F, 0.01F, 0.20F, new SpellColour(SpellColour.Of.gem, 0F, 0F, 1F));
        size(halo, 1.15F, 1.35F);

        final ParticleEmitter mist = emitter("Mist", "sheerie_mist", 0.9F, 16, 0.25F, 0.12F, 0.42F, new SpellColour(SpellColour.Of.gem, 0.15F, 0F, 1F));
        size(mist, 0.45F, 0.75F);
        // each patch lies at an angle of its own
        mist.config.setStartRotation(new NumberFunction3(NumberFunction.constant(0), NumberFunction.constant(0), new RandomConstant(0, 360)));

        final ParticleEmitter core = emitter("Core", "sheerie_glow", 0.6F, 10, 0F, 0.01F, 0.55F, new SpellColour(SpellColour.Of.wood, 0.2F, 0F, 1F));
        size(core, 0.34F, 0.42F);

        final ParticleEmitter motes = emitter("Motes", "sheerie_glow", 0.3F, 24, 0.05F, 0.32F, 0.9F, new SpellColour(SpellColour.Of.gem, 0.5F, 0F, 1F));
        size(motes, 0.06F, 0.11F);
        motes.config.velocityOverLifetime.setEnable(true);
        motes.config.velocityOverLifetime.setLinear(new NumberFunction3(0, 0.12F, 0));
        motes.config.velocityOverLifetime.setOrbitalMode(VelocityOverLifetimeSetting.OrbitalMode.AngularVelocity);
        motes.config.velocityOverLifetime.setOrbital(new NumberFunction3(0, 1.5F, 0));

        for (final FXObject e : List.of(halo, mist, core, motes)) {
            e.transform().parent(held.transform(), false);
            to.add(e);
        }
        return project;
    }

    private static ParticleEmitter emitter(final String name, final String picture, final float perTick, final int life, final float speed, final float radius, final float opacity, final NumberFunction colour) {
        final ParticleEmitter e = Bolt.emitter(name, 0, life, speed, 1F, radius, colour);
        e.config.emission.setEmissionRate(NumberFunction.constant(perTick));
        // sprites already there go along with the creature: nothing trails behind
        e.config.setSimulationSpace(ParticleConfig.Space.Local);
        e.config.setStartColor(NumberFunction.color(Math.round(opacity * 255) << 24 | 0xFFFFFF));
        final MaterialSetting look = e.config.renderer.getMaterials().getFirst();
        // Photon leaves out all that is under a tenth, so the glow ends in pixel steps: the author likes it so (2026-12-30)
        look.setMaterial(new TextureMaterial(ResourceLocation.fromNamespaceAndPath("faetouched", "textures/particle/" + picture + ".png")));
        // it swells up from nothing, so that none is seen to pop up
        e.config.sizeOverLifetime.setEnable(true);
        e.config.sizeOverLifetime.setSize(new NumberFunction3(swell(), swell(), swell()));
        return e;
    }

    private static Curve swell() {
        return new Curve(0, 1, 0, 1, "", "", new ECBCurves(0, 0.25F, 0.12F, 0.8F, 0.25F, 1, 0.4F, 1, 0.4F, 1, 0.6F, 1, 0.8F, 1, 1, 1));
    }

    private static void size(final ParticleEmitter e, final float least, final float most) {
        final RandomConstant s = new RandomConstant(least, most);
        e.config.setStartSize(new NumberFunction3(s, s, s));
    }

    private Orb() {
    }
}
