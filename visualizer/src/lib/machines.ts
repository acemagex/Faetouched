// The blocks or items that run each recipe type, for machine icons in the
// recipe tree and the machines tab. Every item ID here is confirmed in
// reference/dumps/item.txt (2026-10-28, 2026-10-30). The first machine is the
// one a type needs; Create's basin types need the basin too ("with"), and
// "also" lists machines that can run the type besides, per the pack's
// minecraft/config/create-server.toml (allowRegularCraftingInCrafter,
// allowShapelessInMixer: both true). Types without a machine (sequenced
// assembly, item application, Chipped's seven benches, the viewer-only types)
// show their type's name and mod instead.
import { displayName, prettyId, type Pack } from '@/lib/data'
import type { Ref } from '@/shared/data'
import { MACHINES } from '@/shared/machine-table'

export interface Machine {
  /** What the type is called ("Crushing"). */
  process: string
  machine?: Ref
  /** The machine's name, with its note: "Encased Fan (water)". */
  machineName?: string
  with: Ref[]
  also: Ref[]
}

const item = (id: string): Ref => ({ kind: 'item', id })

/** What a recipe type is called and the machines that run it, if any do. */
export function machineOf(pack: Pack, type: string): Machine {
  const spec = MACHINES[type]
  const process = prettyId(type).replace(/ Type$/, '')
  if (!spec) return { process, with: [], also: [] }
  const machine = item(spec.machine)
  const name = displayName(pack, machine)
  return {
    process,
    machine,
    machineName: spec.note ? `${name} (${spec.note})` : name,
    with: (spec.with ?? []).map(item),
    also: (spec.also ?? []).map(item),
  }
}

/** One line naming every machine: "Mechanical Mixer + Basin; also ...". */
export function machineSummary(pack: Pack, m: Machine): string {
  if (!m.machineName) return 'No machine: a viewer-only type, or one run in many places'
  const main = [m.machineName, ...m.with.map((r) => displayName(pack, r))].join(' + ')
  return m.also.length ? `${main}; also ${m.also.map((r) => displayName(pack, r)).join(', ')}` : main
}
