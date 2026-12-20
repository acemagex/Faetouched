package dev.acemagex.stint.api;

/**
 * What a failed step leads to, named by the step's {@code on_fail} in the sequence; a step type offers some of them
 * ({@link StepType#offers}) and the load refuses any other. Open: a consequence may be added in a minor release (the
 * contract foresees a redo at a stated cost), so a switch over it needs a default branch.
 *
 * <table>
 * <caption>The consequences</caption>
 * <tr><th>Data</th><th>The step ends</th><th>Its score</th><th>Then</th></tr>
 * <tr><td>{@code count_as_missed}</td><td>{@code FAILED}</td><td>the share the type reported ({@code fail(scoreSoFar)}; misses 0)</td><td>the sequence goes on</td></tr>
 * <tr><td>{@code end_with_score}</td><td>{@code PASSED}</td><td>the share the type reported</td><td>the sequence goes on</td></tr>
 * <tr><td>{@code fail_stint}</td><td>(the stint ends {@code FAILED}, its inputs lost)</td><td>none</td><td>nothing</td></tr>
 * </table>
 *
 * A failed or passed step's score enters a yield's weighted mean alike; a step with no score counts 0 there.
 * {@code fail_stint} is refused in a sequence an ore target file names (the builder's floor).
 */
public enum OnFail {
    COUNT_AS_MISSED,
    END_WITH_SCORE,
    FAIL_STINT;

    /** The name data uses. */
    public String key() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
