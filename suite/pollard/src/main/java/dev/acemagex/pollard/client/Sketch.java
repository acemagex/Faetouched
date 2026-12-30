package dev.acemagex.pollard.client;

import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.SceneHandle;
import dev.acemagex.heddle.api.client.Scenes;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;

/**
 * The scenes under one ID whose lines change while they are shown, as a cut that gets deeper does. Heddle refuses a stamped
 * drawing whose key the scene as put holds, and goes on drawing a ribbon as it was when its key was first stamped. So the
 * scene is put with what can be taken hold of and no line, and each line is stamped, its last stamp taken off before.
 */
final class Sketch {

    private final Supplier<Scenes> scenes;
    private final ResourceLocation id;
    /** The lines each scene has now; Heddle holds so many and throws at one more. */
    private final Map<TargetIdentity, Set<String>> drawn = new HashMap<>();

    Sketch(final Supplier<Scenes> scenes, final ResourceLocation id) {
        this.scenes = scenes;
        this.id = id;
    }

    /** Shows it anew, or takes it away when there is nothing to show. The first lines are the ones that matter: past what a scene holds they are left out. */
    void put(final TargetIdentity at, final List<PickVolume> picks, final List<Drawing> lines) {
        if (picks.isEmpty() && lines.isEmpty()) {
            remove(at);
            return;
        }
        drawn.put(at, new HashSet<>());
        stamp(at, scenes.get().put(id, Scene.of(at).withPicks(picks)), lines);
    }

    /** Draws these lines, new or changed, onto what is shown there; where that was nothing, they are all there is. */
    void stamp(final TargetIdentity at, final List<Drawing> lines) {
        final Optional<SceneHandle> scene = scenes.get().get(id, at);
        if (scene.isPresent()) stamp(at, scene.get(), lines);
        else put(at, List.of(), lines);
    }

    private void stamp(final TargetIdentity at, final SceneHandle scene, final List<Drawing> lines) {
        final Set<String> has = drawn.computeIfAbsent(at, a -> new HashSet<>());
        for (final Drawing line : lines) {
            if (!has.contains(line.key()) && has.size() >= Scene.MAX_DRAWINGS) continue;
            scene.removeDrawing(line.key());
            scene.putDrawing(line);
            has.add(line.key());
        }
    }

    void remove(final TargetIdentity at) {
        drawn.remove(at);
        scenes.get().remove(id, at);
    }

    void removeAll() {
        drawn.clear();
        scenes.get().removeAll(id);
    }
}
