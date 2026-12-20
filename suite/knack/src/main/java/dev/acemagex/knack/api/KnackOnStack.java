package dev.acemagex.knack.api;

/** A knack in effect on a stack (its slot exists, it is allowed there, its file is loaded). Since 0.1.0. */
public record KnackOnStack(ToolType toolType, SlotSpec slot, KnackSource source, KnackDefinition<?> knack, boolean fixed) { }
