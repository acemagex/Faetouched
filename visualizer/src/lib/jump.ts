// Jumping between tabs: follows a link and records it in the history strip
// (the root route's `jumps` search param), so back, forward and bookmarks
// keep the history too.
import { useNavigate, useRouterState } from '@tanstack/react-router'
import { displayName, prettyId, recipeTitle, usePack, type Pack } from '@/lib/data'
import { historyEntry, linkById, pushHistory, type Jump } from '@/lib/links'
import type { RootSearch } from '@/router'
import { isRefKey, keyId, keyKind, refOf } from '@/shared/keys'
import { isProfKey, profEntryName } from '@/shared/professions'

/** The current view's history. */
export const useHistory = () => useRouterState({ select: (s) => (s.location.search as RootSearch).jumps })

export function useJump() {
  const navigate = useNavigate()
  const jumps = useHistory()
  /** Opens a link's view; `record` false leaves the history as it is (a click on the strip itself). */
  return (linkId: string, key: string, jump: Jump, all: boolean, record = true) =>
    navigate({ to: jump.to, search: { ...jump.search, jumps: record ? pushHistory(jumps, historyEntry(linkId, key, all)) : jumps } as never })
}

/** An entry's display name, for menus and the history strip. */
export function entryName(pack: Pack, key: string): string {
  if (isRefKey(key)) return displayName(pack, refOf(key))
  const id = keyId(key)
  switch (keyKind(key)) {
    case 'recipe': {
      const r = pack.recipesById.get(id)
      return r ? recipeTitle(pack, r) : id
    }
    case 'type':
      return id
    case 'mod':
      return pack.mods[id]?.name ?? (id === 'minecraft' ? 'Minecraft' : id)
    case 'biome':
      return pack.biomesById.get(id)?.name ?? prettyId(id)
    case 'mob':
      return pack.biomes.mobs[id]?.name ?? prettyId(id)
    default:
      return isProfKey(key) ? profEntryName(pack.prof, key) : id
  }
}

/** What Copy ID copies: the ID as a KubeJS script writes it (tags with #). */
export const copyText = (key: string) => (keyKind(key).endsWith('tag') ? '#' : '') + keyId(key)

/** Follows a link by its ID, as a menu would: the "show in" buttons use it, so their jumps are recorded too. */
export function useFollowLink() {
  const pack = usePack()
  const jump = useJump()
  return (linkId: string, key: string, all: boolean) => {
    const to = linkById.get(linkId)?.go(pack, key, all)
    if (to) jump(linkId, key, to, all)
  }
}

/**
 * Copies text. A hidden text field first, inside the click itself: the
 * browser pane in the Claude app refuses the Clipboard API; that API is the
 * fallback where the field's copy fails.
 */
export function copyToClipboard(text: string) {
  const field = document.createElement('textarea')
  field.value = text
  field.style.position = 'fixed'
  field.style.opacity = '0'
  document.body.append(field)
  field.select()
  const copied = document.execCommand('copy')
  field.remove()
  if (!copied) void navigator.clipboard.writeText(text).catch(() => console.warn('copy refused:', text))
}
