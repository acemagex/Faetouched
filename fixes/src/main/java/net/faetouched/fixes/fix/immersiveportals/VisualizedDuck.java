package net.faetouched.fixes.fix.immersiveportals;

/** What {@code BlockEntityVisualizedMixin} adds to every block entity. */
public interface VisualizedDuck {

    /**
     * Notes the Flywheel manager this block entity is handed to.
     *
     * @return whether it was not noted for that manager before
     */
    boolean faetouched_fixes$visualizedBy(Object manager);
}
