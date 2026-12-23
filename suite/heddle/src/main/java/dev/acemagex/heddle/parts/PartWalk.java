package dev.acemagex.heddle.parts;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * Reads what is in a thing, and what is in that, without ever going round in a circle (0.24.0). It knows nothing of item
 * stacks, so plain tests can run it. Internal.
 *
 * @param <S> the thing: an item stack
 */
final class PartWalk<S> {

    record Part<S>(String name, S thing) { }

    private final int deepest;
    private final int most;
    private final Function<S, List<Part<S>>> inside;
    private final BiPredicate<S, S> same;
    private final BiConsumer<S, String> refused;

    /**
     * @param inside  what is directly in a thing, as its owner says
     * @param same    whether two things are the same, so that one in the other would never end
     * @param refused told which holder's part is left out, and why
     */
    PartWalk(final int deepest, final int most, final Function<S, List<Part<S>>> inside, final BiPredicate<S, S> same, final BiConsumer<S, String> refused) {
        this.deepest = deepest;
        this.most = most;
        this.inside = inside;
        this.same = same;
        this.refused = refused;
    }

    /** What is directly in it. */
    List<Part<S>> direct(final S thing) {
        final Deque<S> around = new ArrayDeque<>();
        around.push(thing);
        return direct(around);
    }

    /** What is directly in the innermost of these. */
    private List<Part<S>> direct(final Deque<S> around) {
        final S holder = around.element();
        final List<Part<S>> out = new ArrayList<>();
        final Set<String> names = new HashSet<>();
        for (final Part<S> p : inside.apply(holder)) {
            if (p.name().indexOf('/') >= 0) refused.accept(holder, "a part's own name has no /: " + p.name());
            else if (names.contains(p.name())) refused.accept(holder, "two parts are called " + p.name());
            else if (around.stream().anyMatch(a -> same.test(a, p.thing()))) refused.accept(holder, "it would be in itself, as " + p.name());
            else if (out.size() >= most) {
                refused.accept(holder, "more than " + most + " parts");
                break;
            } else {
                names.add(p.name());
                out.add(p);
            }
        }
        return out;
    }

    /** Everything in it, each part before what is in that part, named by its path. */
    List<Part<S>> all(final S thing) {
        final List<Part<S>> out = new ArrayList<>();
        final Deque<S> around = new ArrayDeque<>();
        around.push(thing);
        gather("", around, out);
        return out;
    }

    private void gather(final String path, final Deque<S> around, final List<Part<S>> out) {
        final S holder = around.element();
        if (around.size() > deepest) {
            if (!inside.apply(holder).isEmpty()) refused.accept(holder, "it is " + deepest + " deep, and what is in it is not read");
            return;
        }
        for (final Part<S> p : direct(around)) {
            if (out.size() >= most) {
                refused.accept(holder, "more than " + most + " parts");
                return;
            }
            final String at = path + p.name();
            out.add(new Part<>(at, p.thing()));
            around.push(p.thing());
            gather(at + "/", around, out);
            around.pop();
        }
    }

    /** One by its path. */
    Optional<S> find(final S thing, final String path) {
        final Deque<S> around = new ArrayDeque<>();
        around.push(thing);
        for (final String name : path.split("/", -1)) {
            if (around.size() > deepest) return Optional.empty();
            final Optional<Part<S>> next = direct(around).stream().filter(p -> p.name().equals(name)).findFirst();
            if (next.isEmpty()) return Optional.empty();
            around.push(next.get().thing());
        }
        return Optional.of(around.element());
    }
}
