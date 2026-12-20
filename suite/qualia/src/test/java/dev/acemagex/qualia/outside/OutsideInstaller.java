package dev.acemagex.qualia.outside;

import dev.acemagex.qualia.api.QualiaApi;

/**
 * Test helper in a package outside {@code dev.acemagex.qualia}, to prove {@link QualiaApi#install} refuses callers
 * from any other package, including a subpackage of {@code dev.acemagex.qualia} (B-114).
 */
public final class OutsideInstaller {

    private OutsideInstaller() {
    }

    public static void install(final QualiaApi.Services impl) {
        QualiaApi.install(impl);
    }
}
