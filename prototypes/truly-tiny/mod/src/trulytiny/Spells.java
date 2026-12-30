package trulytiny;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

/**
 * What is seen at the hand as a full-size player and a tiny one cast, with the real key and the spells of Cantrip's test slice: the
 * sparks of a bolt's cast, the bolt itself, a line from aside, and a wind-up while it is held.
 */
final class Spells {

    private static final int TICKS = 12, WOUND = 24;
    /** A hand is 0.72 of a body's size from the eyes; what a bolt leaves on its way begins farther off. */
    private static final double HAND = 1.2;

    private final Driver d;
    private final Scene scene;
    private final Minecraft mc = Minecraft.getInstance();

    Spells(final Driver d, final Scene scene) {
        this.d = d;
        this.scene = scene;
    }

    void script() {
        Held.floor(d);
        all(1);
        d.command("dwindle");
        d.ticks(20);
        d.client(() -> {
            if (Math.abs(mc.player.getScale() - Scene.SIZE) > 1e-4) throw new IllegalStateException("the size is " + mc.player.getScale());
        });
        all(Scene.SIZE);
    }

    private void all(final double size) {
        final String who = size == 1 ? "full-size" : "tiny";
        staff("a bolt, " + who, "s1", 0);
        press("bolt", "FlameParticle", size, who);
        staff("a line, " + who, "s2", 0);
        aside(who);
        staff("a wind-up, " + who, "s7", 15);
        wound(size, who);
    }

    private void staff(final String section, final String spell, final float pitch) {
        d.section(section);
        scene.place(0.5, Held.FLOOR, 0.5, 0, pitch, false);
        d.command("gamemode survival");
        d.command("clear @s");
        d.client(() -> mc.options.hideGui = false);
        d.command("give @s cantrip:test_staff");
        d.command("cantrip set gem 1 cantrip_test:" + spell);
        d.command("cantrip attune");
        d.command("cantrip charges full");
        d.ticks(15);
        d.client(() -> {
            if (mc.player.getMainHandItem().isEmpty()) throw new IllegalStateException("no staff in the hand");
        });
    }

    /** One press, and every speck of this kind that begins at the hand. */
    private void press(final String what, final String kind, final double size, final String who) {
        final Set<Particle> all = Collections.newSetFromMap(new IdentityHashMap<>()), close = Collections.newSetFromMap(new IdentityHashMap<>());
        final double[] wide = {0}, first = {Double.MAX_VALUE}, drawn = {-1};
        final int[] n = {0};
        final Set<String> others = new TreeSet<>();
        d.client(() -> {
            all.addAll(Moves.specks(kind));
            KeyMapping.click(mc.options.keyUse.getKey());
        });
        d.until(() -> {
            final Vec3 eyes = mc.player.getEyePosition();
            for (final Particle p : Moves.specks(kind)) {
                if (all.add(p)) {
                    final double far = p.getBoundingBox().getCenter().distanceTo(eyes);
                    first[0] = Math.min(first[0], far);
                    if (far < HAND * size) close.add(p);
                }
                if (close.contains(p)) wide[0] = Math.max(wide[0], 2 * ((SingleQuadParticle) p).getQuadSize(0));
            }
            for (final Particle p : Moves.specks(null)) others.add(p.getClass().getName());
            for (final Entity e : ours("SpellBolt")) drawn[0] = number(e, "size");
            if (++n[0] <= 3) Driver.shot("spell-" + what + "-" + who + "-" + n[0]);
            return n[0] > TICKS;
        });
        d.client(() -> {
            final JsonObject o = said(what, size);
            o.addProperty("count", close.size());
            o.addProperty("wide", wide[0]);
            o.addProperty("first", first[0]);
            o.addProperty("drawn", drawn[0]);
            o.addProperty("specks", String.join(" ", others));
            Driver.say(o);
        });
        d.command("clear @s");
        d.ticks(5);
    }

    /** A line, for the eye alone: its caster sees it end on, the more so the nearer the hand is to the eyes. So this looks from aside. */
    private void aside(final String who) {
        final int[] n = {0};
        d.client(() -> KeyMapping.click(mc.options.keyUse.getKey()));
        d.until(() -> {
            if (++n[0] == 1) {
                final ArmorStand eyes = new ArmorStand(EntityType.ARMOR_STAND, mc.level);
                eyes.moveTo(4.5, Held.FLOOR + 1.2 - eyes.getEyeHeight(), 2.5, 90, 10);
                eyes.setYHeadRot(90);
                eyes.yHeadRotO = 90;
                eyes.yBodyRot = eyes.yBodyRotO = 90;
                eyes.setOldPosAndRot();
                mc.setCameraEntity(eyes);
            } else if (n[0] <= 5) Driver.shot("spell-line-" + who + "-" + n[0]);
            return n[0] > 8;
        });
        d.client(() -> mc.setCameraEntity(mc.player));
        d.command("clear @s");
        d.ticks(5);
    }

    /** Held for most of its time. How many sprites its look has in each tick says whether anything could be seen. */
    private void wound(final double size, final String who) {
        d.client(() -> {
            mc.setWindowActive(true);
            KeyMapping.click(mc.options.keyUse.getKey());
            mc.options.keyUse.setDown(true);
        });
        final JsonObject o = said("wind-up", size);
        final JsonArray sprites = new JsonArray();
        d.until(() -> {
            // Cantrip takes a key as let go in a window without the focus, and a hidden one has none
            mc.setWindowActive(true);
            int now = 0;
            for (final Particle p : Moves.specks("LayerCloud")) now += (int) number(p, "sprites");
            sprites.add(now);
            final List<Entity> all = ours("WindUp");
            if (sprites.size() == WOUND / 2) {
                o.addProperty("count", all.size());
                if (!all.isEmpty()) {
                    o.addProperty("first", all.getFirst().position().distanceTo(mc.player.getEyePosition()));
                    o.addProperty("above", all.getFirst().getY() - mc.player.getY());
                }
            }
            if (sprites.size() % 8 == 0) Driver.shot("spell-wind-up-" + who + "-" + sprites.size());
            return sprites.size() >= WOUND;
        });
        d.client(() -> {
            o.add("sprites", sprites);
            Driver.say(o);
            mc.options.keyUse.setDown(false);
        });
        d.command("clear @s");
        d.ticks(5);
    }

    private static JsonObject said(final String what, final double size) {
        final JsonObject o = Driver.part("spell");
        o.addProperty("what", what);
        o.addProperty("size", size);
        return o;
    }

    /** Cantrip's entities by name, as only this scene has its jar. */
    private List<Entity> ours(final String name) {
        final List<Entity> out = new java.util.ArrayList<>();
        for (final Entity e : mc.level.entitiesForRendering()) if (e.getClass().getSimpleName().equals(name)) out.add(e);
        return out;
    }

    /** What a method of another mod's class answers. */
    private static double number(final Object of, final String name) {
        try {
            final Method m = of.getClass().getDeclaredMethod(name);
            m.setAccessible(true);
            return ((Number) m.invoke(of)).doubleValue();
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
