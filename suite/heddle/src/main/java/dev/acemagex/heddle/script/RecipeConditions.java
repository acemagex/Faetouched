package dev.acemagex.heddle.script;

import com.google.gson.JsonElement;
import dev.acemagex.heddle.worn.WornService;
import java.util.function.Function;
import net.neoforged.fml.ModList;

/**
 * Makes a Multiblocked2 recipe condition for a script (0.36.0) through the class the common hooks file names for it, loaded
 * by name at the first call and only when Multiblocked2 is there. Internal.
 */
final class RecipeConditions {

    private static final String MOD = "mbd2";

    private RecipeConditions() {
    }

    static Object make(final JsonElement rule) {
        if (!ModList.get().isLoaded(MOD)) throw new IllegalStateException("Heddle.recipeCondition: Multiblocked2 is not installed");
        return Holder.MAKER.apply(rule);
    }

    /** Loaded at the first call that finds Multiblocked2. */
    private static final class Holder {
        static final Function<JsonElement, Object> MAKER = load();

        @SuppressWarnings("unchecked")
        private static Function<JsonElement, Object> load() {
            try {
                return (Function<JsonElement, Object>) Class.forName(WornService.ownFile().getProperty(MOD)).getDeclaredConstructor().newInstance();
            } catch (final ReflectiveOperationException e) {
                throw new IllegalStateException("Heddle: its Multiblocked2 hook did not load", e);
            }
        }
    }
}
