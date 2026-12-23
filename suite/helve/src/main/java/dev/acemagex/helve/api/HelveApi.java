package dev.acemagex.helve.api;

import dev.acemagex.helve.surface.SurfaceService;

/** Where another mod reaches Helve. Server thread only. */
public final class HelveApi {

    private HelveApi() {
    }

    /** The things worked by hand in the world. */
    public static Surfaces surfaces() {
        return SurfaceService.INSTANCE;
    }
}
