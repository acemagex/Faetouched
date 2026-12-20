package dev.acemagex.stint.client;

import dev.acemagex.stint.api.client.ClientStep;
import java.util.List;
import java.util.Optional;

/** Test only: {@link ChiselClient#drawn} for tests of other packages. */
public final class ChiselDrawn {

    private ChiselDrawn() {
    }

    public static Optional<ClientStep> of(final List<ClientStep> steps) {
        return ChiselClient.drawn(steps);
    }
}
