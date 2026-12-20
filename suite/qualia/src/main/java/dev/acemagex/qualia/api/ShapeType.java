package dev.acemagex.qualia.api;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;

/** A kind of shape, registered under an ID in {@link RegisterShapesEvent}. */
@FunctionalInterface
public interface ShapeType {

    /**
     * Reads a quale file's {@code shape} object (its {@code type} included; ignore what you do not read). A missing or
     * bad setting is an error result naming it. Called on the server when the file loads and on each client when the
     * definitions arrive, so it must not depend on anything but the settings.
     */
    DataResult<Shape> parse(JsonObject settings);
}
