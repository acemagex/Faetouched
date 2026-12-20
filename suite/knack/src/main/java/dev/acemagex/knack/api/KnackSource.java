package dev.acemagex.knack.api;

/** Where a slot's knack comes from: declared for the item ({@link #INNATE}), stored on the stack by an outcome
 *  ({@link #CONFERRED}) or computed from the tool ({@link #DERIVED}). Innate and derived knacks are never stored. Not
 *  frozen. Since 0.1.0. */
public enum KnackSource { INNATE, CONFERRED, DERIVED }
