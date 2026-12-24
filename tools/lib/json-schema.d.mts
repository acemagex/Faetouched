// Types for json-schema.mjs, for the visualizer's TypeScript.
export type JsonSchema = boolean | { readonly [keyword: string]: unknown }

export interface SchemaProblem {
  path: string
  /** The place as a list; a key itself (propertyNames) ends in { key }. */
  at: (string | number | { key: string })[]
  keyword: string
  message: string
  detail?: {
    limit?: number
    allowed?: unknown[]
    key?: string
    because?: string
    expected?: string[]
    got?: string
    pattern?: string
    about?: string
    first?: number
    again?: number
    passed?: number
    not?: JsonSchema
  }
  branches?: SchemaProblem[][]
}

export interface SchemaHost {
  resolveFile(baseFile: string, relative: string): string
  loadSchema(file: string): JsonSchema
  nameFile?(file: string): string
}

export interface Validator {
  validate(value: unknown, schema: JsonSchema, baseFile: string): SchemaProblem[]
  resolveRef(ref: string, baseFile: string): { file: string; pointer: string; schema: JsonSchema }
}

export class SchemaError extends Error {}
export function hasOwn(obj: object, key: string): boolean
export function isPlainObject(v: unknown): v is Record<string, unknown>
export function deepEqual(a: unknown, b: unknown): boolean
export function matchesType(value: unknown, expected: string): boolean
export function describeType(value: unknown): string
export function formatError(err: SchemaProblem): string
export function pathText(at: SchemaProblem['at']): string
export function compileRegex(pattern: string, where: string): RegExp
export function resolvePointer(root: unknown, pointer: string, where: string): unknown
export function createValidator(host: SchemaHost): Validator
