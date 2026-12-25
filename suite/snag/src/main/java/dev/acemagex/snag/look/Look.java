package dev.acemagex.snag.look;

/**
 * One look at a thread while its beat was late.
 *
 * @param holder who held the lock it waited for, or null when it waited for none
 */
public record Look(long at, Thread.State state, StackTraceElement[] stack, Holder holder) {

    /** The thread that held the lock, and what it was doing. {@code state} is null when it was gone already. */
    public record Holder(String thread, Thread.State state, StackTraceElement[] stack) {
    }
}
