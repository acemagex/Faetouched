package net.faetouched.fixes.fix.rhino;

/** The calls that a script context is in the middle of, as Rhino's interpreter notes them. */
public interface FrameStack {

    /** The call it is in now, or null. */
    Object faetouched_fixes$frame();

    /** How many outer calls wait. */
    int faetouched_fixes$depth();

    /** Back to where it was: that call, with so many waiting. Changes nothing where the interpreter has tidied up itself. */
    void faetouched_fixes$backTo(Object frame, int depth);
}
