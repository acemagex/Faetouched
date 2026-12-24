// What a person types in a box for a number. The box stays a number's while it is typed in: "-", "1." and an empty box are
// steps on the way, kept as text ("Fill this in.") until they are a number.

const NUMBER = /^-?(\d+\.?\d*|\.\d+)(e[+-]?\d+)?$/i
const LIKE = /^-?[\d.,]*$|^-?[\d.,]*\d[\d.,]*e[+-]?\d*$/i

/** The number a text is, or the text itself. No comma: "1,000" and "0,5" would each be read wrongly by someone. */
export function readNumber(text: string): number | string {
  const t = text.trim()
  if (!NUMBER.test(t)) return t
  const n = Number(t)
  return Number.isFinite(n) ? n : t
}

/** Whether a text can only have been meant as a number: the beginning of one, or one written another way. An empty box too. */
export const isLikeNumber = (text: string): boolean => LIKE.test(text)
