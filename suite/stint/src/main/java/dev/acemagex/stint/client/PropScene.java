package dev.acemagex.stint.client;

import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.StintProp;
import dev.acemagex.stint.api.client.ClientProps;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.ClientStep;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * Stint's own props scene (docs/api-sketch-0.2.md, section 5.4): for every record this client holds, one Heddle scene
 * under {@code stint:props} with every prop of every step, keyed {@code <step index>.<key>}, put again on each summary
 * and removed when the record goes. So a step type that sets props through {@code StepContext.setProp} has them drawn
 * and animated (Heddle's {@code PropMove}) on every client with no client code of its own. Client only.
 */
public final class PropScene implements SceneListener {

    public static final ResourceLocation ID = Stint.id("props");

    /** Puts (or removes, when it holds no props) the record's props scene. */
    public static void put(final ClientRecord r) {
        final List<PropLine> props = new ArrayList<>();
        for (int i = 0; i < r.steps().size(); i++) {
            final ClientStep s = r.steps().get(i);
            for (final PropLine l : ClientProps.of(s)) {
                final String key = i + "." + l.key();
                if (key.length() > 32 || props.size() >= Scene.MAX_PROPS) continue;
                // no pick (no handler of Stint's hears props' picks in 0.2.0); a line backed by an entity is never stored (PropStore)
                props.add(new PropLine(key, l.model(), l.geo(), l.at(), l.pose(), l.move(), l.state(), l.alpha(), java.util.Optional.empty(), l.entity()));
            }
        }
        if (props.isEmpty()) {
            remove(r.identity());
            return;
        }
        HeddleClientApi.scenes().put(ID, Scene.of(r.identity()).withProps(props));
    }

    public static void remove(final TargetIdentity identity) {
        HeddleClientApi.scenes().remove(ID, identity);
    }

    /** Every prop of a record, for anything that wants them (the ghost's spacing). */
    public static List<StintProp> of(final ClientRecord r) {
        return ClientProps.of(r);
    }
}
