// The suite's JSON Schema validator (Draft 2020-12, the 41 keywords tools/suite-schemas.js lists), with no file access
// of its own: tools/suite-schemas.js checks the mods' data files with it, and the visualizer's editors
// (visualizer/src/editor/) check what is typed with it in the browser, so both always say the same.
//
//   const v = createValidator({ resolveFile, loadSchema, nameFile })
//   v.validate(value, schema, baseFile)  -> [{ path, keyword, message, at, detail?, branches? }]
//
//   path      where, as text: $.cast.on_hit[0].amount
//   at        the same as a list: ['cast', 'on_hit', 0, 'amount']; a key itself (propertyNames) ends in { key: '<key>' }
//   detail    what the message says, as data: { limit }, { allowed }, { key }, { expected }, { got }
//   branches  for anyOf and oneOf: the errors of each form that did not match
//
// "$id" is never supported: relative $refs resolve by the schema file's own place.

export class SchemaError extends Error {
  constructor(message) {
    super(message)
    this.name = 'SchemaError'
  }
}

export function hasOwn(obj, key) {
  return Object.prototype.hasOwnProperty.call(obj, key)
}

export function isPlainObject(v) {
  return v !== null && typeof v === 'object' && !Array.isArray(v)
}

export function deepEqual(a, b) {
  if (a === b) return true
  if (a === null || b === null || typeof a !== typeof b) return false
  if (Array.isArray(a) || Array.isArray(b)) {
    if (!Array.isArray(a) || !Array.isArray(b) || a.length !== b.length) return false
    for (let i = 0; i < a.length; i++) {
      if (!deepEqual(a[i], b[i])) return false
    }
    return true
  }
  if (typeof a === 'object') {
    const ka = Object.keys(a)
    const kb = Object.keys(b)
    if (ka.length !== kb.length) return false
    for (const k of ka) {
      if (!hasOwn(b, k) || !deepEqual(a[k], b[k])) return false
    }
    return true
  }
  return false
}

export function matchesType(value, expected) {
  switch (expected) {
    case 'null': return value === null
    case 'boolean': return typeof value === 'boolean'
    case 'string': return typeof value === 'string'
    case 'number': return typeof value === 'number' && Number.isFinite(value)
    case 'integer': return typeof value === 'number' && Number.isFinite(value) && Number.isInteger(value)
    case 'array': return Array.isArray(value)
    case 'object': return isPlainObject(value)
    default: throw new SchemaError(`unknown JSON Schema type "${expected}"`)
  }
}

export function describeType(value) {
  if (value === null) return 'null'
  if (Array.isArray(value)) return 'array'
  return typeof value
}

export function formatError(err) {
  return `${err.path} [${err.keyword}]: ${err.message}`
}

/** A place as text: $.cast.on_hit[0].amount; a key itself as $.stats.<key:damge>. */
export function pathText(at) {
  let s = '$'
  for (const seg of at) s += typeof seg === 'number' ? `[${seg}]` : typeof seg === 'string' ? `.${seg}` : `.<key:${seg.key}>`
  return s
}

const regexCache = new Map()

export function compileRegex(pattern, where) {
  if (regexCache.has(pattern)) return regexCache.get(pattern)
  try {
    const re = new RegExp(pattern, 'u')
    regexCache.set(pattern, re)
    return re
  } catch (err) {
    throw new SchemaError(`${where}: invalid Unicode regex "${pattern}": ${err.message}`)
  }
}

/** The part of a document a JSON Pointer names ("/$defs/id"; "" is the whole). */
export function resolvePointer(root, pointer, where) {
  if (!pointer) return root
  if (!pointer.startsWith('/')) throw new SchemaError(`${where}: unsupported JSON Pointer "#${pointer}" (must start with "/")`)
  let cur = root
  for (const rawSeg of pointer.slice(1).split('/')) {
    const seg = rawSeg.replace(/~1/g, '/').replace(/~0/g, '~')
    if (Array.isArray(cur)) {
      if (!/^(?:0|[1-9][0-9]*)$/.test(seg) || Number(seg) >= cur.length) throw new SchemaError(`${where}: broken JSON Pointer "#${pointer}" at "${seg}"`)
      cur = cur[Number(seg)]
    } else if (isPlainObject(cur) && hasOwn(cur, seg)) {
      cur = cur[seg]
    } else {
      throw new SchemaError(`${where}: broken JSON Pointer "#${pointer}" at "${seg}"`)
    }
  }
  return cur
}

/**
 * @param host.resolveFile (baseFile, relative) => the file a relative $ref names
 * @param host.loadSchema  (file) => that file, parsed
 * @param host.nameFile    (file) => its name in a message
 */
export function createValidator({ resolveFile, loadSchema, nameFile = (f) => f }) {
  function resolveRef(ref, baseFile) {
    if (typeof ref !== 'string') throw new SchemaError(`${nameFile(baseFile)}: $ref must be a string`)
    const hash = ref.indexOf('#')
    const filePart = hash >= 0 ? ref.slice(0, hash) : ref
    const pointer = hash >= 0 ? ref.slice(hash + 1) : ''
    const file = resolveFile(baseFile, filePart)
    return { file, pointer, schema: resolvePointer(loadSchema(file), pointer, nameFile(file)) }
  }

  function validate(value, schema, baseFile, at = [], activeRefs = null) {
    if (schema === true) return []
    const path = pathText(at)
    if (schema === false) return [{ path, at, keyword: 'false', message: 'value is not allowed' }]

    const errors = []
    const fail = (keyword, message, more) => errors.push({ path, at, keyword, message, ...more })
    const into = (list) => {
      for (const e of list) errors.push(e)
    }

    if (hasOwn(schema, '$ref')) {
      const target = resolveRef(schema.$ref, baseFile)
      const refKey = `${target.file}#${target.pointer}`
      if (activeRefs && activeRefs.has(refKey)) throw new SchemaError(`circular $ref loop at ${path}: ${refKey}`)
      const nextRefs = new Set(activeRefs || [])
      nextRefs.add(refKey)
      into(validate(value, target.schema, target.file, at, nextRefs))
    }

    if (hasOwn(schema, 'type')) {
      const allowed = Array.isArray(schema.type) ? schema.type : [schema.type]
      if (!allowed.some((t) => matchesType(value, t))) {
        fail('type', `expected ${allowed.join(' or ')}, got ${describeType(value)}`, { detail: { expected: allowed, got: describeType(value) } })
      }
    }

    if (hasOwn(schema, 'const') && !deepEqual(value, schema.const)) {
      fail('const', `must equal ${JSON.stringify(schema.const)}, got ${JSON.stringify(value)}`, { detail: { allowed: [schema.const] } })
    }

    if (hasOwn(schema, 'enum') && !schema.enum.some((opt) => deepEqual(value, opt))) {
      fail('enum', `must be one of ${schema.enum.map((x) => JSON.stringify(x)).join(', ')}, got ${JSON.stringify(value)}`, { detail: { allowed: schema.enum } })
    }

    if (typeof value === 'number' && Number.isFinite(value)) {
      if (hasOwn(schema, 'minimum') && value < schema.minimum) fail('minimum', `${value} is below minimum ${schema.minimum}`, { detail: { limit: schema.minimum } })
      if (hasOwn(schema, 'maximum') && value > schema.maximum) fail('maximum', `${value} is above maximum ${schema.maximum}`, { detail: { limit: schema.maximum } })
      if (hasOwn(schema, 'exclusiveMinimum') && value <= schema.exclusiveMinimum) {
        fail('exclusiveMinimum', `${value} must be greater than ${schema.exclusiveMinimum}`, { detail: { limit: schema.exclusiveMinimum } })
      }
      if (hasOwn(schema, 'exclusiveMaximum') && value >= schema.exclusiveMaximum) {
        fail('exclusiveMaximum', `${value} must be less than ${schema.exclusiveMaximum}`, { detail: { limit: schema.exclusiveMaximum } })
      }
    }

    if (typeof value === 'string') {
      const len = [...value].length
      if (hasOwn(schema, 'minLength') && len < schema.minLength) fail('minLength', `string length ${len} is below minLength ${schema.minLength}`, { detail: { limit: schema.minLength } })
      if (hasOwn(schema, 'maxLength') && len > schema.maxLength) fail('maxLength', `string length ${len} is above maxLength ${schema.maxLength}`, { detail: { limit: schema.maxLength } })
      if (hasOwn(schema, 'pattern') && !compileRegex(schema.pattern, nameFile(baseFile)).test(value)) {
        fail('pattern', `${JSON.stringify(value)} does not match pattern ${schema.pattern}`, { detail: { pattern: schema.pattern, about: schema.description } })
      }
    }

    if (Array.isArray(value)) {
      if (hasOwn(schema, 'minItems') && value.length < schema.minItems) {
        fail('minItems', `array has ${value.length} item(s), needs at least ${schema.minItems}`, { detail: { limit: schema.minItems } })
      }
      if (hasOwn(schema, 'maxItems') && value.length > schema.maxItems) {
        fail('maxItems', `array has ${value.length} item(s), allows at most ${schema.maxItems}`, { detail: { limit: schema.maxItems } })
      }
      if (schema.uniqueItems === true) {
        for (let i = 0; i < value.length; i++) {
          for (let j = i + 1; j < value.length; j++) {
            if (deepEqual(value[i], value[j])) {
              fail('uniqueItems', `duplicate array item at [${i}] and [${j}]: ${JSON.stringify(value[i])}`, { detail: { first: i, again: j } })
              break
            }
          }
        }
      }
      let itemStart = 0
      if (hasOwn(schema, 'prefixItems')) {
        const limit = Math.min(value.length, schema.prefixItems.length)
        for (let i = 0; i < limit; i++) into(validate(value[i], schema.prefixItems[i], baseFile, [...at, i]))
        itemStart = schema.prefixItems.length
      }
      if (hasOwn(schema, 'items')) {
        for (let i = itemStart; i < value.length; i++) into(validate(value[i], schema.items, baseFile, [...at, i]))
      }
      if (hasOwn(schema, 'contains')) {
        // Draft 2020-12: minContains (default 1) and maxContains bound how many items match "contains"; without
        // "contains" both are ignored. minContains 0 makes "contains" itself always pass.
        let matches = 0
        for (let i = 0; i < value.length; i++) {
          if (validate(value[i], schema.contains, baseFile, [...at, i]).length === 0) matches++
        }
        const min = hasOwn(schema, 'minContains') ? schema.minContains : 1
        if (matches < min) {
          if (min === 1 && !hasOwn(schema, 'minContains')) fail('contains', 'array must contain an item matching "contains"')
          else fail('minContains', `array has ${matches} item(s) matching "contains", needs at least ${min}`, { detail: { limit: min } })
        }
        if (hasOwn(schema, 'maxContains') && matches > schema.maxContains) {
          fail('maxContains', `array has ${matches} item(s) matching "contains", at most ${schema.maxContains} allowed`, { detail: { limit: schema.maxContains } })
        }
      }
    }

    if (isPlainObject(value)) {
      const keys = Object.keys(value)
      if (hasOwn(schema, 'required')) {
        for (const req of schema.required) {
          if (!hasOwn(value, req)) fail('required', `missing required key "${req}"`, { detail: { key: req } })
        }
      }
      if (hasOwn(schema, 'minProperties') && keys.length < schema.minProperties) {
        fail('minProperties', `object has ${keys.length} key(s), needs at least ${schema.minProperties}`, { detail: { limit: schema.minProperties } })
      }
      if (hasOwn(schema, 'maxProperties') && keys.length > schema.maxProperties) {
        fail('maxProperties', `object has ${keys.length} key(s), allows at most ${schema.maxProperties}`, { detail: { limit: schema.maxProperties } })
      }
      if (hasOwn(schema, 'dependentRequired')) {
        for (const [trigger, deps] of Object.entries(schema.dependentRequired)) {
          if (!hasOwn(value, trigger)) continue
          for (const req of deps) {
            if (!hasOwn(value, req)) fail('dependentRequired', `"${trigger}" requires "${req}"`, { detail: { key: req, because: trigger } })
          }
        }
      }
      if (hasOwn(schema, 'propertyNames')) {
        for (const k of keys) into(validate(k, schema.propertyNames, baseFile, [...at, { key: k }]))
      }
      const matchedKeys = new Set()
      if (hasOwn(schema, 'properties')) {
        for (const [k, sub] of Object.entries(schema.properties)) {
          if (!hasOwn(value, k)) continue
          matchedKeys.add(k)
          into(validate(value[k], sub, baseFile, [...at, k]))
        }
      }
      if (hasOwn(schema, 'patternProperties')) {
        for (const [pat, sub] of Object.entries(schema.patternProperties)) {
          const re = compileRegex(pat, nameFile(baseFile))
          for (const k of keys) {
            if (!re.test(k)) continue
            matchedKeys.add(k)
            into(validate(value[k], sub, baseFile, [...at, k]))
          }
        }
      }
      if (hasOwn(schema, 'additionalProperties')) {
        for (const k of keys) {
          if (matchedKeys.has(k)) continue
          if (schema.additionalProperties === false) {
            const there = [...at, k]
            errors.push({
              path: pathText(there), at: there, keyword: 'additionalProperties', message: `unknown key "${k}"`,
              detail: { key: k, allowed: Object.keys(schema.properties || {}) },
            })
          } else if (schema.additionalProperties !== true) {
            into(validate(value[k], schema.additionalProperties, baseFile, [...at, k]))
          }
        }
      }
    }

    if (hasOwn(schema, 'allOf')) {
      for (const sub of schema.allOf) into(validate(value, sub, baseFile, at, activeRefs))
    }

    if (hasOwn(schema, 'anyOf')) {
      const branches = []
      for (const sub of schema.anyOf) {
        const subErrors = validate(value, sub, baseFile, at, activeRefs)
        branches.push(subErrors)
        if (subErrors.length === 0) break
      }
      if (branches.every((b) => b.length > 0)) {
        fail('anyOf', `did not match any allowed form (${branches.slice(0, 3).map((b) => formatError(b[0])).join('; ')})`, { branches })
      }
    }

    if (hasOwn(schema, 'oneOf')) {
      const branches = schema.oneOf.map((sub) => validate(value, sub, baseFile, at, activeRefs))
      const passed = branches.filter((b) => b.length === 0).length
      if (passed === 0) {
        fail('oneOf', `did not match any form in oneOf (${branches.slice(0, 3).map((b) => formatError(b[0])).join('; ')})`, { branches })
      } else if (passed > 1) {
        fail('oneOf', `matched ${passed} mutually exclusive forms in oneOf`, { branches, detail: { passed } })
      }
    }

    if (hasOwn(schema, 'not') && validate(value, schema.not, baseFile, at, activeRefs).length === 0) {
      fail('not', 'matched a forbidden form ("not")', { detail: { not: schema.not } })
    }

    if (hasOwn(schema, 'if')) {
      const holds = validate(value, schema.if, baseFile, at, activeRefs).length === 0
      if (holds && hasOwn(schema, 'then')) into(validate(value, schema.then, baseFile, at, activeRefs))
      else if (!holds && hasOwn(schema, 'else')) into(validate(value, schema.else, baseFile, at, activeRefs))
    }

    return errors
  }

  return { validate, resolveRef }
}
