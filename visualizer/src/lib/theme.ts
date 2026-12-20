// Light, dark or the system's choice, remembered in this browser. The class
// `dark` on <html> switches the colours in index.css; React Flow needs the
// resolved mode too, so the store keeps it.
import { create } from 'zustand'

export type ThemeChoice = 'light' | 'dark' | 'system'
const KEY = 'faetouched-visualizer-theme'
const media = window.matchMedia('(prefers-color-scheme: dark)')

function stored(): ThemeChoice {
  try {
    const v = localStorage.getItem(KEY)
    if (v === 'light' || v === 'dark' || v === 'system') return v
  } catch {
    // Storage blocked: fall back to the system's choice.
  }
  return 'system'
}

const resolve = (c: ThemeChoice): 'light' | 'dark' => (c === 'system' ? (media.matches ? 'dark' : 'light') : c)

function apply(mode: 'light' | 'dark') {
  document.documentElement.classList.toggle('dark', mode === 'dark')
  document.documentElement.style.colorScheme = mode
}

interface ThemeState {
  choice: ThemeChoice
  mode: 'light' | 'dark'
  set(c: ThemeChoice): void
}

export const useTheme = create<ThemeState>((set) => {
  const choice = stored()
  apply(resolve(choice))
  media.addEventListener('change', () => {
    const { choice } = useTheme.getState()
    if (choice !== 'system') return
    apply(resolve(choice))
    set({ mode: resolve(choice) })
  })
  return {
    choice,
    mode: resolve(choice),
    set(c) {
      try {
        localStorage.setItem(KEY, c)
      } catch {
        // Not remembered, but still applied.
      }
      apply(resolve(c))
      set({ choice: c, mode: resolve(c) })
    },
  }
})

/** The order the header's button steps through. */
export const NEXT_THEME: Record<ThemeChoice, ThemeChoice> = { system: 'light', light: 'dark', dark: 'system' }
