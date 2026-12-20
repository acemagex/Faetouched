# Merchant NPC research, Faetouched (1.21.1 NeoForge) - 2026-10-23
Sources: Modrinth API (versions, deps, dates), mod wikis, installed KubeJS jar, EntityJS 1.5.2 jar (read, not run). UNCONFIRMED marks unverified points.

## Pack facts
- KubeJS 2101.7.2-build.377 jar has VillagerProfessionBuilder/VillagerTypeBuilder, KubeJSMenus + CustomChestMenu (script chest GUI), NativeEventWrapper (raw NeoForge events), StageCreationEvent, BlockEntityBuilder. It has NO entity builder and NO villager-trades event.
- No Villager Trades 4 "removes all villager trades" (Modrinth). Effect on NBT Offers / wandering trader: UNCONFIRMED, test.
- Also installed: GeckoLib 4.9.3, EMI 1.1.24, Astages 2.5.3, Numismatics 1.1.0 (Vendor, creative Vendor, Bank Terminal), Patchouli 93.

## Candidate mods (1.21.1 NeoForge)
- Easy NPC 7.17.0 (2026-10-21; 7.15 on 10-12, 7.16 on 10-17), MIT code/assets excluded, 1.27M dl. Needs Easy NPC Core + Config UI. https://modrinth.com/mod/easy-npc ; wiki https://github.com/MarkusBordihn/BOs-Easy-NPC/wiki
  Editor GUI via wand, /easy_npc commands, presets. Dialogs: Basic, Yes/No, Advanced (priorities, labels, per-button conditions: item, scoreboard, advancement, xp level, health, tag, team, gamemode; @npc @initiator @score()). Actions: Command (as NPC; as player only if allowlisted in security.cfg), Open Dialog(+Conditional), Open Trading, Scoreboard, Message, Interact Block; triggers incl. interact, hurt, death, trade, button click, proximity. Trading: Basic 12 offers, Advanced 25 (per-offer uses/XP/demand/action), Custom NBT; timed restock; one trader at a time. Skins: player name, URL, or PNG in config/easy_npc/skin/<type>/ (not resource pack; all players need same files). Not found: per-player trade limits, invulnerable toggle, KubeJS API, EMI support.
- EasyNPC x FTB Quests Compat 1.0.2 (2026-10-13, MIT): dialogue conditioned on FTB quest, FTB task "talk to NPC dialogue".
- FTB Quests NeoForge 2101.1.28 (CurseForge 2026-07-27). AStages-FTB Quests bridge 2.1.0-1.21.1 (https://modrinth.com/mod/astages-ftb-quests) grants/removes stages as quest reward.
- Odyssey Quests (Heracles) 2.0.3 (2026-10-18, MIT): tree quests, no NPC link found. Simple Quests 2.3.0 (2026-10-18, ARR): server-only datapack quests. Boundless: Quests 11.2: server side "unsupported", skip.
- Without Honor: NPCs 1.0.0 (released 2026-10-23, ARR, closed): GUI editor, branching dialogue, per-player flags/reputation, trades with per-player and server limits and gating, schedules. Best feature match but brand new/single dev: revisit later.
- Hollow Engine 2.3.1 (Kotlin scripting, heavy), Vitae (JSON entities, 226 dl, NPC fit unclear), RPG Dialogue 1.0.14, BRNTalk 1.4.1 (chat-style dialogue UI, MIT), Aviel's Dialogue Mischiefs 0.8.5: niche.
- CustomNPCs-Unofficial: one 1.21.1 NeoForge release 2024-12-26, CC-BY-NC: not recommended. No official CNPC port found.
- MCA Reborn (upd 2026-10-18): villager relationship system, wrong fit. Guard Villagers: not a merchant.
- CreatureChat / Player2 AI NPC: LLM dependent (external API/key, unpredictable text, cost): not recommended for authored story.
- MerchantJS (KubeJS trade addon): no 1.21.1 NeoForge build. Datapack trade mods (Villager Trades 1.0.0, ARR): profession trades only.
- EMI: EMI Trades Reborn 2.0.0 (2026-07-29) and Advanced Loot Info 2.5.0 list vanilla villager/wanderer trades; custom NBT or mod-NPC trades will almost certainly not appear (inference).

## DIY
(a) KubeJS alone cannot register entities. EntityJS 1.5.2 (2026-09-30, GPL-3.0, https://modrinth.com/mod/entityjs): mods.toml requires kubejs [2100.7.0-build.83,), geckolib [4.8.2,), mc [1.21.0,1.22): installed versions satisfy; not run. Builders: Mob, PathfinderMob, Animal, Tameable, vanilla-clone builders (no Villager), CustomEntity/createCustom class clone, modify builders. Merchant UI support UNCONFIRMED.
(b) Vanilla villager/wanderer: trades are code-registered in 1.21.1, so use /summon NBT Offers (buy/buyB/sell/maxUses/rewardExp, 1.20.5+ item format; untested here) or NativeEvents on NeoForge VillagerTradesEvent (untested). Custom profession via KubeJS builder; skin = normal resource-pack texture assets/<ns>/textures/entity/villager/profession/<id>.png. NBT: Invulnerable, NoAI, PersistenceRequired, Silent, CustomName.
(c) Summon via mcfunction or KubeJS server script; tag with caller UUID; discard on timer.
(d) Custom Java mod: AbstractVillager/Mob + MerchantMenu + GeckoLib + per-player attachment; rough 1.5-4k lines, weeks.

## Mechanics
- Call: KubeJS item (calling card) right-click, bell right-click (BlockEvents.rightClicked on minecraft:bell), or custom shrine block; scheduled visit by server tick script at a stored landing position; despawn by tag + timer. Method names for KubeJS 7 UNCONFIRMED.
- Persistence: spawn on demand rather than chunk loading.
- Multiplayer: vanilla/Easy NPC stock is per entity (shared). For per-player: summon one merchant per caller, tag owner, gate by stages/scoreboard (Astages, KubeJS stages).
- Protection: Invulnerable + NoAI; Create contraption interaction UNCONFIRMED.
- UI: vanilla merchant (2 in/1 out, no text), Easy NPC dialog+trade, KubeJS chest GUI for contract list, Patchouli ledger, FTB Quests book for tasks.
- Contracts: KubeJS custom item or written book plus stage.
- Gating: Astages/KubeJS stages when building offers; FTB Quests->Astages bridge if FTB adopted.

## Recommendations
A (lowest risk): vanilla villager, NoAI/Invulnerable, NBT Offers built from a JS table filtered by stages, called by bell or calling card, custom profession + resource-pack skin, Patchouli ledger. No new mods.
B: Easy NPC 7.17 (pin version) for dialogs/trades/actions, commands bridge to KubeJS/scoreboards; optionally FTB Quests + Easy NPC compat + AStages bridge. Caveat: skins in config folder.
C: EntityJS custom entity or custom Java mod; only if A/B feel shoehorned.
Prototype (about an hour): bell or card summons invulnerable NoAI villager with 3 Offers, tagged to caller, despawn after N min; test No Villager Trades interference, EMI visibility, two-player behaviour; then compare with Easy NPC in a test instance (needs author approval to add a mod).

## Unconfirmed
EntityJS runtime compat and merchant support; KubeJS 7 method names (ItemEvents/BlockEvents/EntityEvents/menus/stages); NativeEvents VillagerTradesEvent; NBT Offers vs No Villager Trades; Easy NPC invulnerability, per-player limits, skin sync, KubeJS/EMI; FTB Quests newest build and NPC task; Questline and Entity Dialogue (CurseForge) beyond snippets; WH: NPCs deps/stability.