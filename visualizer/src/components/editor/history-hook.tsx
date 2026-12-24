// Undo and redo in a component: the hook, its two buttons and the usual keys.
import { useCallback, useState, type KeyboardEvent } from 'react'
import { Redo2, Undo2 } from 'lucide-react'
import { IconButton } from './controls'
import { canRedo, canUndo, change, redo, startHistory, undo, type History } from './history'

export interface HistoryState<T> {
  history: History<T>
  value: T
  /** `key` joins quick changes to one field into one step (typing). */
  set(next: T | ((now: T) => T), what: string, key?: string): void
  undo(): void
  redo(): void
  /** Starts over with another value; nothing before it can be undone. */
  reset(value: T): void
}

export function useHistory<T>(initial: T | (() => T)): HistoryState<T> {
  const [history, setHistory] = useState(() => startHistory(initial instanceof Function ? initial() : initial))
  return {
    history,
    value: history.now,
    set: useCallback((next, what, key) => setHistory((h) => change(h, next instanceof Function ? next(h.now) : next, what, key)), []),
    undo: useCallback(() => setHistory(undo), []),
    redo: useCallback(() => setHistory(redo), []),
    reset: useCallback((value) => setHistory(startHistory(value)), []),
  }
}

type Steps = Pick<HistoryState<unknown>, 'history' | 'undo' | 'redo'>

/**
 * Ctrl+Z, Ctrl+Y and Ctrl+Shift+Z for everything inside an element: put it in `onKeyDown`. A box whose text is in no
 * value yet (a search, a name being typed) keeps the keys for itself: it stands in an element with `data-own-undo`.
 */
export const undoKeys =
  ({ undo, redo }: Pick<Steps, 'undo' | 'redo'>) =>
  (e: KeyboardEvent): void => {
    if (!(e.ctrlKey || e.metaKey) || e.altKey) return
    const key = e.key.toLowerCase()
    if (key !== 'z' && key !== 'y') return
    if (e.target instanceof Element && e.target.closest('[data-own-undo]')) return
    e.preventDefault()
    if (key === 'y' || e.shiftKey) redo()
    else undo()
  }

export function UndoButtons({ history, undo, redo }: Steps) {
  const back = history.past.at(-1)?.what
  const forth = history.future[0]?.what
  return (
    <span className="inline-flex">
      <IconButton label={back ? `Undo: ${back} (Ctrl+Z)` : 'Nothing to undo'} disabled={!canUndo(history)} onClick={undo}>
        <Undo2 />
      </IconButton>
      <IconButton label={forth ? `Redo: ${forth} (Ctrl+Y)` : 'Nothing to redo'} disabled={!canRedo(history)} onClick={redo}>
        <Redo2 />
      </IconButton>
    </span>
  )
}
