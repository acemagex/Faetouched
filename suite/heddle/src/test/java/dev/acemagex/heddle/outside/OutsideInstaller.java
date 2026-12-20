package dev.acemagex.heddle.outside;

import dev.acemagex.heddle.api.HeddleApi;

/**
 * Test helper in a package outside {@code dev.acemagex.heddle}, to prove {@link HeddleApi#install} refuses callers
 * from any other package, including a subpackage of {@code dev.acemagex.heddle} (B-114).
 */
public final class OutsideInstaller {

    private OutsideInstaller() {
    }

    public static void install(final HeddleApi.Services impl) {
        HeddleApi.install(impl);
    }
}
