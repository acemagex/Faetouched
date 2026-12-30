package dev.acemagex.instinct.world;

import dev.acemagex.instinct.core.Tree;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.jetbrains.annotations.Nullable;

/**
 * What a state holds, kept true in the world: laid on when it begins to hold, and taken off when it no longer does,
 * however the state ended.
 */
final class Aspects {
    private Aspects() {
    }

    /** An aspect's hand on the world. */
    interface Aspect {
        /** It holds with this value, which was another or none a tick ago. */
        void hold(Life life, Object value);

        void drop(Life life);

        /** Why it can hold no longer, asked each tick; null while it can. */
        @Nullable
        default String lost(final Life life) {
            return null;
        }

        /** Each tick while it holds. */
        default void tick(final Life life, final Object value) {
        }
    }

    static final ResourceLocation PACE = ResourceLocation.fromNamespaceAndPath("instinct", "pace");

    private static final Map<String, Aspect> KNOWN = new HashMap<>();

    static {
        KNOWN.put("pace", new Aspect() {
            @Override
            public void hold(final Life life, final Object value) {
                pace(life, life.grown.tree().body.paces.get(String.valueOf(value)));
                if (!value.equals(life.paced)) life.pacedAt = life.age;
                life.paced = value;
            }

            /** A child grows up, and what quickened it is gone. */
            @Override
            public void tick(final Life life, final Object value) {
                if (life.age % 20 == 0) hold(life, value);
            }

            @Override
            public void drop(final Life life) {
                final AttributeInstance speed = life.mob.getAttribute(Attributes.MOVEMENT_SPEED);
                if (speed != null) speed.removeModifier(PACE);
            }
        });
        KNOWN.put("box", new Aspect() {
            @Override
            public void hold(final Life life, final Object value) {
                final List<?> size = (List<?>) life.grown.tree().body.boxes.get(String.valueOf(value));
                life.box(((Double) size.get(0)).floatValue(), ((Double) size.get(1)).floatValue());
            }

            @Override
            public void drop(final Life life) {
                life.box(0, 0);
            }
        });
        KNOWN.put("grip", new Aspect() {
            @Override
            public void hold(final Life life, final Object value) {
                life.grip.take(life.whom(value));
                life.unseen();
            }

            @Override
            public String lost(final Life life) {
                return life.grip.lost();
            }

            @Override
            public void drop(final Life life) {
                life.grip.letGo();
                life.unseen();
            }
        });
        // asked by way-finding, which walks, and looks for another way only where one is allowed
        KNOWN.put("ways", new Quiet());
        KNOWN.put("labels", new Quiet());
        KNOWN.put("hunts", new Quiet()); // asked by its group: Packs
        KNOWN.put("own_goals", new Quiet() { // asked by the goal that holds the others still
            @Override
            public void drop(final Life life) {
                Minds.still(life.mob);
            }
        });
        KNOWN.put("untouchable", new Quiet()); // asked as a blow falls: Minds.onHurt
        KNOWN.put("glow", new Aspect() {
            @Override
            public void hold(final Life life, final Object value) {
                life.glows((int) Math.round(Math.clamp(life.number(value, 0), 0.0, 15.0)));
            }

            @Override
            public void drop(final Life life) {
                life.glows(0);
            }
        });
        KNOWN.put("heals", new Quiet() {
            @Override
            public void tick(final Life life, final Object value) {
                if (life.mob.getHealth() < life.mob.getMaxHealth()) life.mob.heal((float) (life.number(value, 0) * life.mob.getMaxHealth()));
            }
        });
    }

    /** One that is only looked up while it holds. */
    private static class Quiet implements Aspect {
        @Override
        public void hold(final Life life, final Object value) {
        }

        @Override
        public void drop(final Life life) {
        }
    }

    static Aspect of(final String name) {
        return KNOWN.get(name);
    }

    private static final List<String> WAYS = List.of("walk", "leap", "climb");
    /** What plain ground leaves a creature of its speed in a tick, and what its own push is worth. */
    static final double KEEPS = 0.546;
    private static final double PUSH = 0.98;

    /** Why the game side cannot hold this yet, or null. */
    static String cannot(final String name, final Object value, final Tree.Body body) {
        if (!KNOWN.containsKey(name)) return "\"" + name + "\" cannot be held in the game yet";
        if (name.equals("ways") && value instanceof List<?> l) for (final Object way : l) if (!WAYS.contains(way)) return "a creature cannot " + way + " in the game yet";
        if (name.equals("ways") && body.way != null && value instanceof List<?> l) for (final Object way : l) if (!way.equals("walk") && !body.moves.containsKey(String.valueOf(way))) return "a creature whose body file has a \"way\" needs a \"" + way + "\" in it to " + way;
        return null;
    }

    /**
     * Sets its movement speed so that on plain ground it goes so many blocks a tick. A creature's own speed attribute s
     * pushes it s times s each tick, 0.98 of which arrives, and the ground leaves it 0.546 of its speed: at rest between the
     * two it goes s * s * 0.98 / 0.454. What slows or speeds a creature (soul sand, a potion) still does; what is reckoned
     * on its base speed, as the game quickens its children, is taken out again, since the pace is theirs too.
     */
    private static void pace(final Life life, final Double blocks) {
        final AttributeInstance speed = life.mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null || blocks == null || speed.getBaseValue() <= 0) return;
        final double want = Math.sqrt(blocks * (1 - KEEPS) / PUSH);
        double others = 0;
        for (final AttributeModifier m : speed.getModifiers()) if (m.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE && !m.is(PACE)) others += m.amount();
        final AttributeModifier next = new AttributeModifier(PACE, want / speed.getBaseValue() - 1 - others, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        if (!next.equals(speed.getModifier(PACE))) speed.addOrUpdateTransientModifier(next);
    }

    /** Blocks a tick that a creature of such a speed goes on plain ground. */
    static double blocks(final double speed) {
        return speed * speed * PUSH / (1 - KEEPS);
    }
}
