// Keyboard shortcuts, the same in every tab:
//   Ctrl+K (or Cmd+K)  the search palette, across every tab
//   /                  the tab's own search box (the input marked data-search)
//   1-8                the tabs, in header order
//   Esc                close the open panel (recipe, biome, professions entry), else clear the highlight
// Alt+Left and Alt+Right are the browser's back and forward: every view is a URL.
// Single keys are ignored while typing in a field.
import { useEffect } from 'react'
import { useRouter } from '@tanstack/react-router'

const typing = (t: EventTarget | null) => t instanceof HTMLElement && (t.isContentEditable || ['INPUT', 'TEXTAREA', 'SELECT'].includes(t.tagName))

/** Search params Esc clears, first match wins: the open panel (recipe, biome, a professions entry), then the highlight. */
const CLOSES = ['recipe', 'biome', 'sel', 'hl'] as const

export function useShortcuts(tabs: readonly string[], openPalette: () => void) {
  const router = useRouter()
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.defaultPrevented) return
      if ((e.ctrlKey || e.metaKey) && !e.altKey && e.key.toLowerCase() === 'k') {
        e.preventDefault()
        return openPalette()
      }
      if (e.ctrlKey || e.metaKey || e.altKey || typing(e.target)) return
      // An open menu or dialog handles its own keys.
      if (document.querySelector('[role="menu"], [role="dialog"]')) return
      if (e.key === '/') {
        const input = [...document.querySelectorAll<HTMLInputElement>('input[data-search]')].find((el) => el.offsetParent !== null)
        if (!input) return
        e.preventDefault()
        input.focus()
        input.select()
      } else if (/^[1-9]$/.test(e.key) && tabs[Number(e.key) - 1]) {
        e.preventDefault()
        void router.navigate({ to: tabs[Number(e.key) - 1] })
      } else if (e.key === 'Escape') {
        const search = router.state.location.search as Record<string, unknown>
        const key = CLOSES.find((k) => search[k] !== undefined)
        if (!key) return
        e.preventDefault()
        // A professions entry closes with the step and book quest that belong to it.
        const also = key === 'sel' ? { step: undefined, quest: undefined } : {}
        void router.navigate({ to: '.', search: (prev: Record<string, unknown>) => ({ ...prev, [key]: undefined, ...also }) } as never)
      }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [router, tabs, openPalette])
}
