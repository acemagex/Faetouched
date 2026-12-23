---
title: "Heddle Data Formats & Version Checks"
summary: "DataFormat: one integer format version on every suite data file; Spelling: American and British spellings of a key."
kind: reference
status: active
updated: 2026-12-20
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/DataFormat.java
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/Spelling.java
depends_on:
  - suite/heddle/docs/architecture.md
---
# Data formats: one version on every file

Every data file a suite mod reads carries one whole number, `"format"`, and the mod checks it with Heddle's `DataFormat`, so every refusal reads the same and names the file.

```java
static final DataFormat QUALE = DataFormat.builder(ResourceLocation.fromNamespaceAndPath("mymod", "quale"), 2)
        .oldest(1)                                               // still read format 1 files (and migrate them)
        .change(2, "\"combine\" is required when \"carriers\" names a fluid")
        .build();

// per file:
DataResult<Integer> version = QUALE.check(json, fileId);
version.ifError(e -> LOG.error(e.message()));
```

`check` gives back the file's number when it lies from `oldest()` to `current()`; the caller migrates an older file by that number. It refuses:

| The file | Message (shortened) |
|---|---|
| has no `"format"` | `pack:quale/purity.json: no "format" (... the current one is 2)` |
| has one that is not a whole number (`1.5`, `"1"`) | `... "format" must be a whole number` |
| is newer than the current | `... format 3 is newer than this version reads ...: it was made for a newer version of the mod` |
| is older than the oldest read | `... format 1 is no longer read (mymod:quale reads only format 2); in format 2: <change line>` |

- **Which old formats a mod still reads is that mod's own promise**, set with `oldest`; by default only the current one.
- `change(version, text)` is required for every version from 2 to the current one (`build()` refuses a gap), so a refused old file always names every change since it.
- A change that breaks a file is a new number and a line in the mod's change list.
- Heddle's rules carry no format of their own: a rule always sits inside a file of its owning mod, whose format covers it. Heddle itself loads no data files.
- Editor validation and completion for rules: [editor schemas](schemas.md) (`schemas/rule.schema.json`).

## American and British spellings (0.21.0)

`Spelling` lets a mod's data files take either spelling of a word in the format's own keys and settings (`color` or `colour`, `colorize` or `colourise`), and refuses a file that gives both spellings of one key. A mod's files take both once its reader uses it; each mod's own data-format page says which keys do. The reader keeps one spelling in its code and settles each object before reading it:

```java
private static final Set<String> KEYS = Set.of("when", "mode", "colour");

DataResult<JsonObject> settled = Spelling.settle(json, KEYS);   // {"color": ...} comes back as {"colour": ...}
String mode = Spelling.word(text, MODES);                       // "colorize" comes back as "colourise"
```

- **`settle`** goes first, before the check for unknown keys. It renames on a copy, keeps the order, and leaves a key it does not know for the reader to refuse. The error reads `"colour" and "color" are two spellings of one key: give one of them`.
- **One object at a time**, and only the keys handed to it: settle an inner object with its own keys. Never settle an object whose keys a pack chooses (a map by name), or a pack's own name would change.
- **`other(key)`** gives the other spelling, for a message or a schema test. Words inside a key count (`light_colour`, `light_color`). The words are listed in `Spelling.java`; add one there when a format needs it.
- **The mod's schema** has to list both keys and refuse the pair too: `Spelling` does not touch schemas.
