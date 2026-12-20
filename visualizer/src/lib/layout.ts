// The recipe tree's layout: ELK's layered algorithm, left to right. ELK runs
// in a web worker, so a big tree doesn't freeze the page: elkjs's own worker
// script, loaded by URL. (Its bundled build can't run inside a worker: it
// sees no document and turns itself into the worker end, so `new ELK()` fails.)
// Node sizes are fixed per kind, so nothing has to be measured on screen first.
import ElkConstructor, { type ELK, type ElkNode } from 'elkjs/lib/elk-api'
import elkWorkerUrl from 'elkjs/lib/elk-worker.min.js?url'
import type { Graph, NodeKind } from '@/lib/graph'

export type XY = { x: number; y: number }

export const SIZES: Record<NodeKind, { width: number; height: number }> = {
  item: { width: 224, height: 52 },
  tag: { width: 224, height: 52 },
  recipe: { width: 236, height: 52 },
  // Not "group": React Flow styles that node type as a frame.
  modGroup: { width: 224, height: 52 },
  more: { width: 156, height: 36 },
  loop: { width: 176, height: 36 },
}

const OPTIONS = {
  'elk.algorithm': 'layered',
  'elk.direction': 'RIGHT',
  'elk.spacing.nodeNode': '14',
  'elk.layered.spacing.nodeNodeBetweenLayers': '72',
  // Keep children in the graph's order (best recipe first, then pages).
  'elk.layered.considerModelOrder.strategy': 'NODES_AND_EDGES',
  'elk.layered.nodePlacement.bk.fixedAlignment': 'BALANCED',
}

let elk: ELK | undefined

/** Top-left positions for every node of the graph. */
export async function layout(g: Graph): Promise<Map<string, XY>> {
  elk ??= new ElkConstructor({ workerUrl: elkWorkerUrl })
  const graph: ElkNode = {
    id: 'root',
    layoutOptions: OPTIONS,
    children: g.nodes.map((n) => ({ id: n.key, ...SIZES[n.kind] })),
    edges: g.edges.map((e) => ({ id: e.id, sources: [e.source], targets: [e.target] })),
  }
  const out = await elk.layout(graph)
  return new Map((out.children ?? []).map((c: ElkNode) => [c.id, { x: c.x ?? 0, y: c.y ?? 0 }]))
}
