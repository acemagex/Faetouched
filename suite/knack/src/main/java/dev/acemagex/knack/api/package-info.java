/**
 * Knack's public surface: the only package of Knack that other mods may name. Everything outside it is internal and
 * may change in any release.
 *
 * <p>A mod supplies a behaviour ({@code KnackBehaviour}, registered in {@code RegisterKnackEvent}); a pack declares
 * knacks and tool types in data files; {@code KnackApi} reads what a stack carries, a player's runs and cooldowns, and
 * pays costs. A suite mod that must not name Knack uses Knack's Heddle rule types instead. Docs: suite/knack/docs/;
 * rules: suite/README.md.
 *
 * <p><b>Who implements what.</b> A mod implements {@code KnackBehaviour} and, on the client,
 * {@code KnackClientBehaviour} (they may only gain {@code default} methods), and builds the records they return. Only
 * Knack implements {@code Knacks}, {@code KnackRunning}, {@code KnackCosts}, {@code KnackRun}, {@code KnackRuns} and
 * {@code KnackApi.Services}, posts its events and calls {@code KnackApi.install}; those may change in any release.
 */
package dev.acemagex.knack.api;
