# Creature behaviour survey: findings (date 2026-12-17)

Legend: [READ] = fetched and read this session; [SNIP] = search-result snippet only; [RECALL] = from my own background knowledge, NOT verified this session (treat as leads); [NOREAD] = tried and failed.

## 0. Method and honest limits
Fetch tool was flaky: many GitHub/wiki/forum pages returned 404/403. Roughly 10 sources read, 6 searches. Sections 2, 3, 5, 6, 7 are thin on READ evidence; they carry RECALL tags where so. Verify before quoting.

## 1. Engines and libraries

### LimboAI (Godot) [READ] https://github.com/limbonaut/limboai (README, accessed 2026-12-17)
- BT plus HSM in one plugin. `LimboHSM` is itself a state so it nests; transitions are event-triggered; `BTState` runs a behaviour tree inside an HSM state. Blackboard "plans" declare typed variables in the tree resource, with scopes so agents can share data. Visual debugger shows a running tree; BehaviorTreeView node for custom tooling.
- Limit stated: state machines are set up in code, no GUI editor for HSM. Supports Godot 4.8 (plugin 1.9.x); version table shows a plugin line per Godot minor, so it chases engine releases.
- Take: HSM-of-BTs split (coarse phases as states, tactics as trees), typed blackboard declared up front (checkable). Survives in a server tick: yes, all of it is per-tick data.

### Godot State Charts (derkork) [READ] https://github.com/derkork/godot-statecharts
- Statechart (hierarchical, parallel) driven only through one `StateChart` object: send events, set expression properties that guards read. Delayed transitions (cooldowns). Inactive states do not update. In-game debug view of running charts; editor warns on common mistakes. ~1.6k stars, 277 commits.
- Take: guards read named properties set by game code (a narrow, loggable interface); delayed transitions as first-class timers (no hand-rolled cooldown counters). Survives: yes.

### Bevy: seldom_state [READ] https://github.com/Seldom-SE/seldom_state
- States are components, triggers are systems, transitions connect them. README admits FSM transitions grow quadratically so "missing transitions" are easy to overlook, and that manual insert/remove of a state component skips on_enter/on_exit and breaks the "exactly one state" invariant (panics). Needs a matching crate version per Bevy minor (0.16 for Bevy 0.18).
- Take: AnyState/OneOfState/NotState matchers to avoid the N^2 transition table (in a data format: "from: [list]" or "from: any-except"). The invariant-breaking manual write is the exact failure an agent produces when it edits state by hand; make the only legal write a transition.
- big-brain, bevy_behave, beet: [NOREAD] (bevy_behave URL 404). Why-abandoned claims: RECALL only, do not cite.

### Unity Behavior package [SNIP] https://discussions.unity.com/t/an-update-on-behavior/1598451
- Search snippet: Unity staff said investment in Behavior "has been reduced" and development is limited to bug fixes; Muse Behavior was deprecated with graphs needing recreation because serialization is incompatible. Package still released (1.0.15, 2026-02-02 per changelog snippet). Forum reaction: worry about investing in it.
- Lesson: a visual-graph format tied to engine serialization is the thing that did not survive. Plain text data you own does.
- Unity DOTS state machines, AI Planner, crashkonijn GOAP, Opsive, Dogma, bonsai, GDQuest: [NOREAD]. Not claimed.

## 2. Reactive/event-driven trees
- BehaviorTree.CPP has a `WakeUpSignal` (mutex+condition variable); tickOnce loops while woken; an event can wake a sleeping tree instead of polling. [SNIP] https://docs.ros.org/en/api/behaviortree_cpp/html/classBT_1_1WakeUpSignal.html. A ReactiveSequence re-runs its conditions every tick; no authoritative cost number found (do not invent one).
- BTEng docs [SNIP] https://bteng-dev.github.io/bteng/docs/advanced/reactive-internals.html : re-evaluation only when a subscribed blackboard key is written; a subtree without a blackboard falls back to full re-evaluation each tick; guards inside reactive nodes run on every write so must be cheap. Small library, unverified claims; the idea is the point.
- Take for the mod: a creature does not need a reactive tree; it needs "interrupt events" (damage taken, target lost, phase health crossed) checked cheaply, plus a state that declares which events it reacts to. That is the NextBot model (section 5). Server tick: fine, ticking per entity at 20 Hz is cheap if guards are cheap.
- Papers (convergence proofs, ROS2 nav2 post-mortems, SMACH/FlexBE/YASMIN): [NOREAD]. RECALL: nav2 uses BehaviorTree.CPP with recovery subtrees; common complaint is blackboard key typos failing at runtime. Unverified.

## 3. Statically checked state machines
- Sismic [READ] https://github.com/AlexandreDecan/sismic : statecharts with design-by-contract (pre/post/invariants on states and transitions), property statecharts monitoring behaviour at runtime, a step-by-step fully observable interpreter, a fully controllable simulated clock, BDD support. ~1,147 commits, active.
  Take: (a) contract = invariant lines attached to a state ("boss hp > 0 while in Phase2"), checked in a test harness; (b) simulated clock = tests that advance ticks with no game; (c) property statechart = a second tiny machine that watches a trace ("never grab twice without 5 s gap"). All three run headless on the JVM against a trace, no Minecraft needed.
- P language [SNIP] https://p-org.github.io/P/casestudies , https://queue.acm.org/detail.cfm?id=3712057 : AWS used P to model S3 strong-consistency protocols as communicating state machines; P-Checker explores message/failure interleavings and finds corner cases stress tests miss. Relevance is limited: a single-entity tree has no interleavings. Relevant only if several machines (boss + adds + arena) exchange events.
- Typestate, TLA+/PlusCal, Quint, Alloy, Yakindu/itemis, StateSmith, smcat, SCXML: [NOREAD]. 
- Checks that are cheap to write for any data state tree (my synthesis, no study measured their payoff): unreachable state; state with no exit and no terminal flag (sink); transition to undefined state; two transitions same source with overlapping guards and no priority (nondeterminism); state with a looping action but no timeout/max ticks; transition shadowed by an earlier unconditional one; event handled nowhere; blackboard key read but never written. Bedrock's tracker shows the cost of not having the first one (section 7).

## 4. Language models and structured files
- SWE-agent ACI [READ, arXiv html] https://arxiv.org/html/2405.15793 (Table 3, SWE-bench Lite, GPT-4 Turbo): edit with flake8 lint guard 18.0% resolved; edit without lint 15.0%; no edit command 10.3%. Authors found lint error messages work best with three parts: error type, snippet of the file as it would look after the edit, snippet of the original. Without the proposed-edit snippet the agent re-issued the same command more; without the original it attended to stale content. Drawback: guard can force an edit order (renaming a param needs uses changed first).
  Take: a validator run on every write that REVERTS bad edits and prints type + after-snippet + before-snippet is worth about +3 points on its own and the format of its message matters. Directly applicable: validator for state-tree JSON. Atomic multi-rename tool needed to avoid the order trap.
- "Let Me Speak Freely?" arXiv 2408.02442 [READ abstract only] https://arxiv.org/abs/2408.02442 : reports a "significant decline" in reasoning under format restrictions (JSON/XML), larger for stricter formats; abstract has no numbers. Rebuttals (dottxt "Say What You Mean" etc.): [NOREAD]. Caveat: concerns constrained decoding of the answer, not an agent writing a file with an editor tool.
- Aider [READ] https://aider.chat/2024/08/14/code-in-json.html : 133 Exercism Python tasks x5 runs; every model scored lower with code wrapped in JSON than in markdown fences (gpt-4o-2024-05-13 within noise, Sonnet and DeepSeek Coder hurt most); OpenAI strict mode no help; more Syntax/IndentationErrors from quoting/escaping. Numbers only in figures, not read.
  Take: avoid forcing code or expressions as escaped strings inside JSON. If a guard expression is needed, keep it a short DSL token, not a multi-line string.
- LLM behaviour-tree papers [SNIP]: BTGenBot (arXiv 2403.12761) static analysis strips extra action parameters and unknown actions; zero-shot trees consistently failed to achieve the task, one-shot prompting with an example helped; BTGenBot-2 (arXiv 2602.01870) 98.07% one-shot accuracy on 52 tasks in Isaac Sim (zero-shot figure cut off); Prompt2Fly uses four grading tiers (syntax valid, engine-executable, behaviourally correct, semantically correct) and reports self-correction fixes structural errors well. Failure kinds named: hallucinated actions, extra parameters, token-limit truncation. Take: grade your own outputs in those four tiers; the cheap tiers can be automatic, the last cannot.
- StateFlow, Code as Policies, Voyager, Eureka, nesting-depth/YAML-vs-JSON studies, DSL-unseen-in-training: [NOREAD]. 

## 5. Behaviour as actions on a stack: NextBot
- Valve NextBot [READ] https://raw.githubusercontent.com/ValveSoftware/source-sdk-2013/master/src/game/server/NextBot/NextBotBehavior.h
  - Results: CONTINUE, CHANGE_TO, SUSPEND_FOR (push a new action, resume when it finishes), DONE (pop; buried action resumes), SUSTAIN.
  - Every result carries an optional `reason` C string, passed to ChangeTo/SuspendFor/Done and the Try* event methods; the engine adds its own ("Out of scope", "Starting Action", "Starting child Action"). Stored in `m_reason` of the result, no separate history. With NEXTBOT_BEHAVIOR debugging or NextBotDebugHistory set, each transition prints with the reason in parentheses. `GetFullName()` gives lineage joined with "/"; `DebugString()` renders the whole stack, children in parentheses, buried actions after "<<".
  - Event handlers return a desired result with priority NONE/TRY/IMPORTANT/CRITICAL; events walk the stack top-down and stop at first non-CONTINUE; results are stored pending, higher priority wins, applied next update (no re-entrancy). OnSuspend/OnResume hooks exist; if a change is already pending, resume is skipped.
  - Take, in order of value: (1) a mandatory reason string on every transition, written to a per-entity ring buffer, because that is the "why" an agent cannot see in-game; (2) the one-line stack dump "Boss/Phase2/Slam << Chase"; (3) suspend/resume so an interrupt (stagger) returns to what was happening; (4) prioritised pending events resolved once per tick. All are plain data and survive saving if the stack is stored as a list of state ids plus small per-state fields (the stack is data, not a call stack).
- Coroutines (Verse race/sync/rush, Unity coroutines/UniTask, GDScript await, Lua in Luanti, Hazelight AngelScript, Naughty Dog state scripts): [NOREAD]. RECALL: the persistent objection to coroutine-style behaviour is that a suspended coroutine's locals cannot be serialized, so a world save in the middle of an attack loses its place. Explicit data states with a tick counter do not have this problem. This is the argument for a data tree over script in a mod where chunks unload and saves happen mid-fight; I did not find a primary source this session.

## 6. Replay, tracing, determinism
[NOREAD] (Unreal Rewind Debugger, XState inspector, Redux devtools, rr, FoundationDB/Antithesis/TigerBeetle, Factorio, Whyline). Design inference only: if the tree's only inputs are (tick, rng seed, a snapshot of sensed facts) and its outputs are (state, actions), then a JSON-lines trace of inputs lets a text-only agent replay a fight in a unit test with no game. Sismic's simulated clock and step-by-step interpreter [READ] are the nearest read evidence that this is practical. Minecraft caveat: entity RNG and other mobs' timing are not deterministic, so record the sensed facts, not the world.

## 7. Data-defined creature state in other games
- Bedrock Edition entity JSON: component_groups switched on/off by events. [SNIP] https://bedrock.dev/docs/beta/Entity%20Events.md , https://learn.microsoft.com/en-us/minecraft/creator/documents/entitycomponentsguide : events add/remove whole groups, not single components; chaining add/remove builds state machines; environment sensors combine. Mojang tracker [SNIP]: a reference to a nonexistent component group or event gives NO content-log warning, still open/confirmed https://bugs.mojang.com/browse/MCPE-151379 ; invalid schema values are silently ignored https://bugs-legacy.mojang.com/browse/MCPE-151381 ; an older doc (v1.5.0.14, may be outdated) says some properties must come before the component/group/event sections or be silently ignored. This is the strongest negative example: silent failure on unknown references. Take: every reference to a state, event, key or action id must hard-fail at load with file path and a did-you-mean. Cost: small. Survives: yes, load-time only.
- RimWorld ThinkTree + JobDriver toils [SNIP only; wiki/forum fetches 403/404]: a JobDriver splits a job into Toils run in sequence; players report exceptions inside toil init actions leaving pawns stuck or idle, and a job refusing to run in an old save until the mod was removed. FailOn conditions and save semantics: RECALL (JobDriver implements ExposeData; the toil list is rebuilt on load from saved fields, so toils themselves are not saved). Take: "fail conditions" attached to a state (conditions checked every tick that abort it with a reason) beat re-checking in each action; rebuild-on-load from a few saved fields is the model for save safety.
- Dwarf Fortress, Factorio unit AI, Caves of Qud goals, Cogmind, Cataclysm DDA, Storylets: [NOREAD]. Nothing claimed.

## 8. Cross-cutting recommendations (for the design brief; my synthesis)
1. Load-time validator is the product: fail hard on unknown ids; run the section 3 checks; message format = error type, file:path.to.node, after-snippet, before-snippet, did-you-mean (SWE-agent finding).
2. Every transition has a reason string and goes to a per-entity ring buffer; a debug command prints the NextBot-style one-line stack plus last N transitions.
3. Save = list of state ids + per-state small ints (timers, counters). No stored closures, no coroutines.
4. Guards read a flat, named, typed set of facts; the set is declared in the file and checked; a headless harness feeds scripted facts and a simulated tick clock and asserts the trace.
5. Provide matchers for "any state except" to avoid the N^2 table (seldom_state README).
6. Keep expressions out of escaped JSON strings (aider result); prefer small enumerated guard kinds with parameters.
7. Offer a hand-written example per feature in the schema doc (BTGenBot: zero-shot failed, one-shot helped).
