package net.faetouched.fixes.fix.immersiveportals;

/** What {@code MultiDrawBatchMixin} adds to Sodium's MultiDrawBatch. */
public interface PortalBatchDuck {

    /** Empties the draw commands if they were filled from another render list. */
    void faetouched_fixes$bindToView(Object renderList);
}
