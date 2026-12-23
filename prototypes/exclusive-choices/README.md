# Exclusive choices prototype (F5)

A test for [the exclusive choices proposal](../../knowledge/archive/proposals/exclusive-choices.md): pick side A or B of a choice, get that side's recipes, never both, and get everything at the end. Nothing here is loaded by the pack. It was written from the installed jars and has not run in game, so the first job of the test is to find the lines that need a different spelling.

## Files

| File | Copy to | What it does |
|---|---|---|
| `server_scripts/exclusive_choices.js` | `minecraft/kubejs/server_scripts/` | Test recipes, Astages locks, picks, the guard, the end unlock |
| `client_scripts/exclusive_choices_info.js` | `minecraft/kubejs/client_scripts/` | EMI info lines for the "show locked recipes" option |

Use a test instance or a throwaway world, and delete both copies afterwards. Two choices are set up, `smith` and `weaver`, each with sides `a` and `b`. The test recipes are shapeless: paper plus a copper ingot (compass), a gold ingot (clock), an amethyst shard (spyglass) or a torch (lantern).

## Part 0: can an addon reward be claimed? (5 minutes, do this first)

The AStages - FTB Quests Addon 2.1.0 was installed on 2026-11-12. Its rewards were compiled against an older FTB Quests: their `claim` method returns nothing, and FTB Quests 2101.1.38 expects true or false. The game starts, but a claim is expected to fail. This needs no script.

1. In a throwaway world, open the quest book in edit mode and make one quest with a checkmark task and an **AStages Player** reward, stage `path.test`.
2. Leave edit mode, complete the quest and claim the reward.
3. **If it works:** `/astages info` lists `path.test`. Then in Part 4 use AStages Player rewards with the stages `path.smith.a` and `path.smith.b` directly, and check a second party member also holds the stage.
4. **If it fails:** expect an error in chat or a disconnect, and `AbstractMethodError` in `minecraft/logs/latest.log`. Then keep Part 4 as written (the script is the bridge), and the addon should come out or FTB Quests be pinned to 2101.1.36; that is a mod change for the author.

## Part 1: the script alone (about 15 minutes, no quests needed)

1. Copy the server script, start the world, and open `minecraft/logs/kubejs/server.log`. **Expect** no errors. If `addRestrictionForRecipe` fails, the log says which argument; note it.
2. In survival, put paper and a copper ingot in a crafting table. **Expect** no result, because the recipe is locked.
3. Run `/kubejs stages add @p pick.smith.a`. **Expect** the green "Path chosen" message and an Astages notice; the compass now crafts.
4. Run `/kubejs stages add @p pick.smith.b`. **Expect** the red "path is closed" message; paper and gold still gives nothing.
5. Run `/astages add @p path.smith.b` (tab-complete it; the argument order was not confirmed). **Expect** the guard to remove it again.
6. Open EMI and look up the compass and the clock. **Expect** the compass recipe to show and the clock recipe to be hidden. Note whether EMI refreshed by itself in step 3 or needed a relog.
7. Put the same ingredients in a Create Mechanical Crafter, and in a vanilla Crafter placed by you. **Expect** the vanilla Crafter to refuse the clock. The Mechanical Crafter probably makes it: Astages has no hook there. This is the main leak to confirm.
8. Die and respawn, then relog. **Expect** the path to survive both.
9. Run `/kubejs stages add @p pick.all`. **Expect** every test recipe to craft and EMI to show all four.
10. Run `/reload`. **Expect** the locks to still apply for a fresh player (use a second account or `/astages remove_all @p`, then repeat step 2).

## Part 2: show locked recipes (5 minutes)

1. Copy the client script. In `minecraft/config/astages/astages-client.toml` set `"Recipe Viewer" = "NONE"` (AStages 2.5.3 registers its configs as `astages/astages-client.toml` and `astages/astages-common.toml`; a `minecraft/config/astages-client.toml` in the config root is a stale leftover it no longer reads).
2. As a fresh player, look up the clock in EMI. **Expect** the recipe to show although it is locked, and the info tab to carry the path line. Crafting it must still fail.

## Part 3: world scope (5 minutes)

Change `SCOPE` to `'world'` at the top of the server script, `/reload`, and repeat Part 1 steps 2 to 4 with two players if possible. **Expect** one player's pick to open the recipe for both, and the second player's opposite pick to be refused.

## Part 4: the quest book (20 minutes, built in game)

FTB Quests is edited in game, so this part has no file.

1. Open the quest book in edit mode and make a chapter with three quests: **Fork** (a checkmark task), and **Smith A** and **Smith B** (a checkmark task each), both depending on Fork.
2. On Fork, set **Max Completable Dependents** to `1` (`max_completable_dependents` in the quest file).
3. On Smith A add a **Stage** reward with stage `pick.smith.a`; on Smith B, `pick.smith.b`. Leave "team reward" off.
4. Leave edit mode. Complete Fork, then Smith A, and claim the reward. **Expect** the path message from the script, and Smith B to show as locked ("excluded").
5. Try to complete Smith B. **Expect** it to refuse.
6. Optional: in the quest file's settings turn on hiding excluded quests, and check Smith B disappears.

## Part 5: an NPC asks the question (optional, 20 minutes)

1. Spawn an Easy NPC and give it a dialog with two buttons. Each button opens a named dialog: `smith_a` or `smith_b`.
2. In the quest book, replace Smith A's checkmark task with the **Easy NPC** task from the compat mod, pointing at that NPC and dialog `smith_a`; the same for Smith B.
3. Talk to the NPC and press the A button. **Expect** Smith A to complete and Smith B to be excluded.
4. Talk again and press B. **Expect** nothing to be granted. Note what the NPC shows; a dialog rule on "Smith B not startable" may be needed to hide the button.

## What to report back

- Any script error from step 1, word for word.
- Steps where the result differed from "Expect", most of all steps 6, 7 and 8.
- Whether the Stage reward in Part 4 reached the script (the path message appeared).
