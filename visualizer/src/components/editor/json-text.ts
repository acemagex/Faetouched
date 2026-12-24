// How an editor writes a file: as it found it, so git shows only the author's
// own change. New files use the pack's form: two spaces, LF, a line at the end.
import { getAt, sameJson, type Json, type Path } from './pointer.ts'

const BOM = String.fromCharCode(0xfeff)

export function parseJsonText(text: string): Json {
  return JSON.parse(text.startsWith(BOM) ? text.slice(1) : text) as Json
}

/** The text without its comments, which the game's own reader passes over and JSON has not. */
export const withoutComments = (text: string): string => text.replace(/"(?:[^"\\\n]|\\.)*"|\/\/[^\n]*|\/\*[\s\S]*?\*\//g, (found) => (found.startsWith('"') ? found : ''))

const count = (text: string, what: RegExp): number => text.match(what)?.length ?? 0
/** Lines that end in both ways, Windows' and Unix'. */
export const mixedEndings = (text: string): boolean => count(text, /\r\n/g) > 0 && count(text, /\n/g) > count(text, /\r\n/g)

/** The text to write; `like` is the file's text so far, whose indent and line endings are kept (of two sorts, the commoner). */
export function toJsonText(value: Json, like?: string | null): string {
  const indent = like?.match(/^[{[]\r?\n([ \t]+)/)?.[1] ?? '  '
  const text = JSON.stringify(value, null, indent) + (like && !/\r?\n$/.test(like) ? '' : '\n')
  return like && count(like, /\r\n/g) * 2 > count(like, /\n/g) ? text.replaceAll('\n', '\r\n') : text
}

/** Text in a JSON box that does not parse. It can be in no value, so the editor keeps it beside. */
export interface BrokenText {
  text: string
  /** The value it was typed over. Once another stands there (undo, a row taken out), the text counts no more. */
  over: Json | undefined
  /** Why it can't be read. */
  message: string
}
/** The broken texts that still count, now that the whole value is `value`. */
export const stillBroken = <T extends BrokenText & { path: Path }>(texts: readonly T[], value: Json): T[] => texts.filter((t) => sameJson(getAt(value, t.path), t.over))
