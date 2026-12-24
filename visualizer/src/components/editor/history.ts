// Undo and redo for any value that is changed by making a new one.

export interface History<T> {
  past: { value: T; what: string }[]
  now: T
  /** What the last change was ("Damage"), or null at the start. */
  what: string | null
  future: { value: T; what: string }[]
  /** Which field the last change went into and when, so typing in one field undoes as one step. */
  group: { key: string; at: number } | null
}

/** Changes to one field closer together than this are one step to undo. */
const TYPING_MS = 1500
const MOST_STEPS = 200

export const startHistory = <T>(now: T): History<T> => ({ past: [], now, what: null, future: [], group: null })

/**
 * Records a change. `what` names it for the undo button. Changes with the same
 * `key` within a moment of each other become one step.
 */
export function change<T>(h: History<T>, next: T, what: string, key?: string, at: number = Date.now()): History<T> {
  if (Object.is(next, h.now)) return h
  const sameStep = key !== undefined && h.group?.key === key && at - h.group.at < TYPING_MS && h.past.length > 0
  return {
    past: sameStep ? h.past : [...h.past, { value: h.now, what }].slice(-MOST_STEPS),
    now: next,
    what,
    future: [],
    group: key === undefined ? null : { key, at },
  }
}

export function undo<T>(h: History<T>): History<T> {
  const last = h.past.at(-1)
  if (!last) return h
  return { past: h.past.slice(0, -1), now: last.value, what: h.past.at(-2)?.what ?? null, future: [{ value: h.now, what: last.what }, ...h.future], group: null }
}

export function redo<T>(h: History<T>): History<T> {
  const next = h.future[0]
  if (!next) return h
  return { past: [...h.past, { value: h.now, what: next.what }], now: next.value, what: next.what, future: h.future.slice(1), group: null }
}

export const canUndo = (h: History<unknown>): boolean => h.past.length > 0
export const canRedo = (h: History<unknown>): boolean => h.future.length > 0
