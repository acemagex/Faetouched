// The Board tab's data (B-215), as tools/board-page.js gives it at GET /__board, and the words it is shown in.
export type Side = 'claude' | 'antigravity'
export type JobState = 'waiting' | 'running' | 'stuck' | 'done' | 'closed'

export interface BoardJob {
  id: string
  from: Side | 'author'
  to: Side | 'author'
  title: string
  text: string
  state: JobState
  item: string | null
  word: string | null
  because: string | null
  files: string[]
  needs: string[]
  minutes: number
  /** Why a waiting job does not start yet. */
  hold: string | null
  at: string
  since: string | null
  ended: string | null
  failed: boolean
  closedWhy: string | null
  report: string | null
  ran: { models: string[]; tokens: number; cached: number } | null
}

export interface Listener {
  since: string
  beat: string
  state: string
  alive: boolean
}

export interface BoardView {
  at: string
  paused: { by: string | null; why: string; at: string } | null
  listeners: Record<Side, Listener | null>
  chatsToday: number
  chatsADay: number
  open: BoardJob[]
  past: BoardJob[]
}

export type BoardAction =
  | { do: 'post'; to: Side; title: string; text: string; needs: string[] }
  | { do: 'answer'; id: string; text: string }
  | { do: 'close' | 'again'; id: string }
  | { do: 'pause' | 'resume' }

export const NAMES: Record<Side | 'author', string> = { claude: 'Claude', antigravity: 'Antigravity', author: 'you' }

/** "3 minutes", "2 hours", "5 days": how long between two times. */
export function span(from: string, to: string): string {
  const s = Math.max(0, Math.round((Date.parse(to) - Date.parse(from)) / 1000))
  const say = (n: number, word: string) => `${n} ${word}${n === 1 ? '' : 's'}`
  if (s < 60) return 'less than a minute'
  if (s < 5400) return say(Math.round(s / 60), 'minute')
  if (s < 129600) return say(Math.round(s / 3600), 'hour')
  return say(Math.round(s / 86400), 'day')
}

/** One line on where a job stands. */
export function standing(j: BoardJob, now: string): string {
  if (j.to === 'author' && j.state === 'waiting') return `${NAMES[j.from]} asked ${span(j.at, now)} ago`
  if (j.state === 'waiting') return j.hold ? `Waiting: ${j.hold}` : `Waiting for ${NAMES[j.to]}, for ${span(j.at, now)}`
  if (j.state === 'running') return `${NAMES[j.to]} at work for ${span(j.since ?? j.at, now)}`
  if (j.state === 'stuck') return `No report after ${j.minutes} minutes`
  const when = `${span(j.ended ?? j.at, now)} ago`
  if (j.state === 'closed') return `Closed ${when}${j.closedWhy ? `: ${j.closedWhy}` : ''}`
  return `${j.failed ? 'Failed' : j.to === 'author' ? 'Answered' : 'Done'} ${when}`
}

/** Whether a side hears new jobs, in words. */
export function hearing(side: Side, l: Listener | null, now: string): { ok: boolean; text: string } {
  const name = NAMES[side]
  if (!l) return { ok: false, text: `${name} has never listened` }
  const at = new Date(l.since).toLocaleString([], { weekday: 'short', day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' })
  if (l.alive && l.state === 'listening') return { ok: true, text: `${name} is listening, since ${at}` }
  if (l.state === 'busy' && Date.parse(now) - Date.parse(l.beat) < 600_000) return { ok: true, text: `${name} is dealing with news` }
  return { ok: false, text: `${name} has not listened for ${span(l.beat, now)}` }
}

/** What he can do when a side does not listen. */
export const WAKE: Record<Side, string> = {
  claude: 'Write anything to the plan session in the Claude app; it then listens again.',
  antigravity: 'Open Antigravity. If it is open: Automations tab, switch "Faetouched board" on.',
}
