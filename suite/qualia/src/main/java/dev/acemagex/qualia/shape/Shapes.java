package dev.acemagex.qualia.shape;

import dev.acemagex.qualia.api.ShapeType;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/** Qualia's lookup of shape types: its own three, then whatever {@code RegisterShapesEvent} adds; fixed after it. */
public final class Shapes {

    private final Map<ResourceLocation, ShapeType> types = new LinkedHashMap<>();
    private volatile boolean fixed;

    /** A lookup holding Qualia's own four shapes. */
    public static Shapes withBuiltins() {
        final Shapes s = new Shapes();
        s.register(LevelsShape.TYPE, LevelsShape::parse);
        s.register(PercentageShape.TYPE, PercentageShape::parse);
        s.register(NumberShape.TYPE, NumberShape::parse);
        s.register(LabelsShape.TYPE, LabelsShape::parse);
        return s;
    }

    /** @throws IllegalStateException after {@link #fix()} or for an ID already registered */
    public synchronized void register(final ResourceLocation id, final ShapeType type) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(type, "type");
        if (fixed) throw new IllegalStateException("Qualia: shape types are fixed after RegisterShapesEvent (" + id + ")");
        if (types.containsKey(id)) throw new IllegalStateException("Qualia: the shape type " + id + " is already registered");
        types.put(id, type);
    }

    public synchronized void fix() {
        fixed = true;
    }

    public Optional<ShapeType> get(final ResourceLocation id) {
        synchronized (this) {
            return Optional.ofNullable(types.get(id));
        }
    }

    public synchronized int size() {
        return types.size();
    }
}
