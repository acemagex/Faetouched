// The recipe tree's recently opened start items, newest first, remembered in
// this browser for the start page (B-023). A convenience only: when storage
// is blocked the list lives until the page reloads.
import { create } from 'zustand'

const KEY = 'faetouched-visualizer-recent-starts'
const MAX = 12

function stored(): string[] {
  try {
    const v: unknown = JSON.parse(localStorage.getItem(KEY) ?? '[]')
    return Array.isArray(v) ? v.filter((k): k is string => typeof k === 'string').slice(0, MAX) : []
  } catch {
    return []
  }
}

interface RecentState {
  keys: string[]
  add(key: string): void
  clear(): void
}

function save(keys: string[]) {
  try {
    localStorage.setItem(KEY, JSON.stringify(keys))
  } catch {
    // Not remembered past this page.
  }
}

export const useRecent = create<RecentState>((set, get) => ({
  keys: stored(),
  add(key) {
    const keys = [key, ...get().keys.filter((k) => k !== key)].slice(0, MAX)
    save(keys)
    set({ keys })
  },
  clear() {
    save([])
    set({ keys: [] })
  },
}))
