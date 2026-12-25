package dev.acemagex.effluvia.cloud;

import java.util.Objects;
import java.util.function.BiConsumer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Where clouds tell which living things are inside them. The game asks for every cell an entity touches each time the
 * entity moves, so one entity is told of several times a tick. Server side only.
 */
public final class Insides {

    private static volatile BiConsumer<CloudBlock, LivingEntity> sink = (cloud, entity) -> { };

    private Insides() {
    }

    public static void sink(final BiConsumer<CloudBlock, LivingEntity> s) {
        sink = Objects.requireNonNull(s);
    }

    static void inside(final CloudBlock cloud, final LivingEntity entity) {
        sink.accept(cloud, entity);
    }
}
