/**
 * Marks on a sheet of metal (since 0.28.0, suite/stint/docs/marks-on-a-sheet.md): a plan of places to strike in their order, what
 * was struck so far, what one more blow there does, and the sheet as those blows have bent it. Plain values and maths: no step
 * type, no block and no screen. A mod whose own step takes blows on a sheet keeps a {@link MarkState} with its piece and asks
 * {@link MarkPlan} about each blow; {@code api.client.MarkRings} shows the marks. Implemented by Stint only.
 */
package dev.acemagex.stint.api.marks;
