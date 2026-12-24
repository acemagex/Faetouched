// How an editor writes a file: as it found it, so git shows only the author's
// own change. New files use the pack's form: two spaces, LF, a line at the end.
import type { Json } from './pointer.ts'

const BOM = String.fromCharCode(0xfeff)

export function parseJsonText(text: string): Json {
  return JSON.parse(text.startsWith(BOM) ? text.slice(1) : text) as Json
}

/** The text to write; `like` is the file's text so far, whose line endings and indent are kept. */
export function toJsonText(value: Json, like?: string | null): string {
  const indent = like?.match(/^[{[]\r?\n([ \t]+)/)?.[1] ?? '  '
  const text = JSON.stringify(value, null, indent) + (like && !/\r?\n$/.test(like) ? '' : '\n')
  return like?.includes('\r\n') ? text.replaceAll('\n', '\r\n') : text
}
