package net.faetouched.fixes.fix.immersiveportals;

/** The view (its render list) that something cached was last filled for. Plain, so the rule is testable without Sodium. */
public final class ViewOwner {

    private Object view;

    /** Records the view about to be drawn. @return whether the cache may hold another view's content */
    public boolean changed(Object nextView) {
        if (view == nextView) {
            return false;
        }
        view = nextView;
        return true;
    }
}
