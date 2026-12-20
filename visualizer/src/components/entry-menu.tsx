// The right-click menu on every entry (decision 0010): any element with
// `data-entry="<global key>"` opens it, the innermost one under the pointer
// winning; elsewhere the browser's own menu shows. One menu for the whole app,
// built on Base UI's Menu, placed at the pointer. It lists the links in
// src/lib/links.ts that have results for the entry, with their counts.
import { Fragment, useEffect, useMemo, useState } from 'react'
import { useRouterState } from '@tanstack/react-router'
import { Menu } from '@base-ui/react/menu'
import { Copy } from 'lucide-react'
import { scopeView, usePack } from '@/lib/data'
import { offeredLinks } from '@/lib/links'
import { copyText, copyToClipboard, entryName, useJump } from '@/lib/jump'
import { isRefKey, keyKind, refOf } from '@/shared/keys'
import { RefIcon } from '@/components/slot'
import { PROF_KIND_LABEL } from '@/shared/professions'

export const KIND_LABEL: Record<string, string> = {
  recipe: 'recipe',
  type: 'recipe type',
  mod: 'mod',
  biome: 'biome',
  mob: 'mob',
  tag: 'item tag',
  fluid_tag: 'fluid tag',
  block_tag: 'block tag',
  ...PROF_KIND_LABEL,
}

const ITEM =
  'relative flex cursor-default items-center gap-2 rounded-md px-1.5 py-1 text-sm outline-hidden select-none data-highlighted:bg-accent data-highlighted:text-accent-foreground [&_svg]:size-4 [&_svg]:shrink-0 [&_svg]:text-muted-foreground'

export function EntryMenu() {
  const pack = usePack()
  const jump = useJump()
  const all = useRouterState({ select: (s) => (s.location.search as { all?: boolean }).all })
  const { showAll } = scopeView(pack, all)
  const [open, setOpen] = useState(false)
  // Kept after closing, so the menu doesn't empty while it fades out.
  const [at, setAt] = useState<{ key: string; x: number; y: number }>()

  useEffect(() => {
    const onContextMenu = (e: MouseEvent) => {
      const el = e.target instanceof Element ? e.target.closest('[data-entry]') : null
      const key = el?.getAttribute('data-entry')
      if (!key) return
      e.preventDefault()
      setAt({ key, x: e.clientX, y: e.clientY })
      setOpen(true)
    }
    document.addEventListener('contextmenu', onContextMenu)
    return () => document.removeEventListener('contextmenu', onContextMenu)
  }, [])

  const links = useMemo(() => (at ? offeredLinks(pack, at.key, showAll) : []), [pack, at, showAll])
  const anchor = useMemo(() => at && { getBoundingClientRect: () => DOMRect.fromRect({ x: at.x, y: at.y, width: 0, height: 0 }) }, [at])
  if (!at) return null
  const sections = [...new Set(links.map((l) => l.link.section))]

  return (
    <Menu.Root open={open} onOpenChange={setOpen}>
      <Menu.Portal>
        <Menu.Positioner className="isolate z-50 outline-none" anchor={anchor} side="bottom" align="start" sideOffset={2}>
          <Menu.Popup className="max-h-(--available-height) w-80 overflow-y-auto rounded-lg bg-popover p-1 text-popover-foreground shadow-md ring-1 ring-foreground/10 outline-none">
            <div className="flex items-center gap-2 px-1.5 py-1.5">
              {isRefKey(at.key) && <RefIcon r={refOf(at.key)} size={24} />}
              <div className="min-w-0">
                <div className="truncate text-sm font-medium">{entryName(pack, at.key)}</div>
                <div className="truncate font-mono text-[10px] text-muted-foreground">
                  {KIND_LABEL[keyKind(at.key)] ? `${KIND_LABEL[keyKind(at.key)]} · ` : ''}
                  {copyText(at.key)}
                </div>
              </div>
            </div>
            {sections.map((section) => (
              <Fragment key={section}>
                <Menu.Separator className="-mx-1 my-1 h-px bg-border" />
                <Menu.Group>
                  <Menu.GroupLabel className="px-1.5 py-1 text-xs font-medium text-muted-foreground">{section}</Menu.GroupLabel>
                  {links
                    .filter((l) => l.link.section === section)
                    .map(({ link, text, outside, jump: to }) => (
                      <Menu.Item key={link.id} className={ITEM} onClick={() => jump(link.id, at.key, to, showAll || outside)}>
                        <link.icon />
                        <span className="flex-1 whitespace-nowrap">{link.label}</span>
                        <span className={outside ? 'text-xs text-hl' : 'text-xs text-muted-foreground tabular-nums'} title={outside ? 'Opens with "Show everything" on' : undefined}>
                          {text}
                        </span>
                      </Menu.Item>
                    ))}
                </Menu.Group>
              </Fragment>
            ))}
            <Menu.Separator className="-mx-1 my-1 h-px bg-border" />
            <Menu.Item className={ITEM} onClick={() => copyToClipboard(copyText(at.key))}>
              <Copy />
              <span className="flex-1 whitespace-nowrap">Copy ID</span>
              <span className="max-w-40 truncate font-mono text-[10px] text-muted-foreground">{copyText(at.key)}</span>
            </Menu.Item>
          </Menu.Popup>
        </Menu.Positioner>
      </Menu.Portal>
    </Menu.Root>
  )
}
