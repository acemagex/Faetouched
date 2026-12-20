# Game-AI control structures: survey for a data-defined creature/boss state tree

Compiled 2026-12-17. Evidence grades: READ = page/PDF fetched and read (HTML pages came through a summarising fetch tool, so exact wording is paraphrase; the four PDFs marked PDF were converted to text locally and read directly); SNIPPET = search-result summary only; NOT READ = could not open. Forum dates are as the pages state them.

## 0. Ten facts that matter most (details below)

1. UE StateTree selection is transition-driven and committed on descent; BTs re-evaluate from the root. (READ, UE 5.9 overview) https://dev.epicgames.com/documentation/en-us/unreal-engine/overview-of-state-tree-in-unreal-engine
2. UE 5.5 and earlier: a state completed when ANY task finished; 5.6 made "considered for completion" a per-task flag. Bugs around this are still open in 5.8. (READ forum threads, see 1.5)
3. A StateTree state with no completion-considered tasks (or no tasks) can complete instantly and bounce the tree to root; Epic called one such report "most certainly a bug" (UE-384337), still reported in 5.8.4. https://forums.unrealengine.com/t/unexpected-could-not-trigger-completion-transition-behavior-in-state-tree/2735142.md
4. Orkin's F.E.A.R. design came from FSM-embedded goals that bloated over two years; his fix split goals from actions. (PDF) https://pages.cs.wisc.edu/~dyer/cs540/handouts/gdc2006_orkin_jeff_fear.pdf
5. HTN priority is "method index order"; naive replanning cancelled a recovery animation after a power-up effect, a boss-fight bug directly on point. (PDF) https://www.gameaipro.com/GameAIPro/GameAIPro_Chapter12_Exploring_HTN_Planners_through_Example.pdf
6. FromSoftware goals are a pushdown stack with lifetimes, weighted random act tables by distance, cooldown as weight zero, interrupts that bubble up. (READ, secondary: modder write-up) https://nega.tv/posts/low-tech-ai-of-elden-ring.html
7. BT.CPP: Sequence does not re-check earlier conditions; ReactiveSequence re-ticks all children every tick and halts the running child if an earlier condition fails; all-sync children are atomic and cannot be interrupted. (READ) https://www.behaviortree.dev/docs/nodes-library/SequenceNode and https://www.behaviortree.dev/docs/migration/
8. SCXML fixes every ambiguity a small format meets: descendant-first, then document order; conflicting transitions by exit-set overlap; internal events drained before external; errors become queued events. (READ) https://www.w3.org/TR/scxml/
9. XState v5 made transitions internal by default (no re-entry) and added `reenter: true`; `after` timers cancel on state exit; an inspection stream includes microsteps. (READ) https://stately.ai/docs/migration , https://stately.ai/docs/transitions , https://stately.ai/docs/inspection
10. Ubisoft's GOAP post-mortem: random costs made planning unreliable, designers had no debugger so they logged every planning step. (READ) https://www.gamedeveloper.com/programming/postmortem-AI-action-planning-on-Assassins-Creed-Odyssey-and-Immortals-Fenyx-Rising-

## 1. Unreal Engine StateTree

### 1.1 What the official docs say (READ)
Source: UE 5.9 doc page, https://dev.epicgames.com/documentation/en-us/unreal-engine/overview-of-state-tree-in-unreal-engine (the live page is 5.9; I could not obtain per-version diffs from Epic).

- Model: a "general-purpose hierarchical state machine" that combines BT selectors with states and transitions (landing page https://dev.epicgames.com/documentation/en-us/unreal-engine/state-tree-in-unreal-engine, READ).
- Selection: starts with an implicit transition to the root on the first tick. Enter conditions are checked top-down; a failing state moves selection to the next sibling; a parent whose children all fail is not selected; once a leaf is found every state from root to leaf becomes active. Selection is committed, unlike BTs, which keep re-evaluating. States with children are never selected directly (they act as selectors). A transition may target the current state to re-select it.
- Tasks: all tasks of all active states run concurrently, root to leaf; the first task to complete triggers a completion transition (5.5 and earlier behaviour; see 1.5).
- Transitions: checked from the leaf upward; first passing transition that yields a selection wins; parents hold shared transitions. Triggers: state completed/succeeded/failed, tick, event, delegate. Failure can route to the parent. A "next state" transition chains sequences. The overview page does not describe priority values or delay; those come from the editor and API.
- Data: tree parameters, context data (decided by the schema; an Actor-driven schema gives the Actor), evaluators (variables plus code at start/stop/tick), global tasks (run from tree start to stop, before root; useful for time of day). Binding scope: enter conditions bind to common data and tasks of parent states; transition conditions to common data and tasks of current and parent states; tasks to common data and earlier tasks of current and parent states.

### 1.2 API enums (READ, Epic API pages)
- EStateTreeStateSelectionBehavior: None (cannot be selected directly), TryEnterState (selected even if it has children), TrySelectChildrenInOrder, TrySelectChildrenAtRandom, TrySelectChildrenWithHighestUtility, TrySelectChildrenAtRandomWeightedByUtility, TryFollowTransitions (evaluate this state's transitions instead of selecting it); two legacy aliases kept for serialisation. https://dev.epicgames.com/documentation/unreal-engine/API/Plugins/StateTreeModule/EStateTreeStateSelectionBehavior
- Utility ties: first state in the list wins (SNIPPET of https://dev.epicgames.com/documentation/unreal-engine/state-tree-selectors-overview; page body did not render, so considerations, weights and curves are NOT READ).
- EStateTreeTransitionTrigger: OnStateCompleted = succeeded|failed bit mask, OnStateSucceeded, OnStateFailed, OnTick, OnEvent, OnDelegate. https://dev.epicgames.com/documentation/unreal-engine/API/Plugins/StateTreeModule/EStateTreeTransitionTrigger
  Design note: the completed trigger is literally the OR of two bits; a text format can copy this (`completed` = `succeeded` or `failed`).

### 1.3 Community notes on the same semantics (READ, secondary)
Source: https://notes.hzfishy.fr/Unreal-Engine/AI/State-Tree/State-Tree (a user's notes, partly images, 100k of 111k chars read).
- Completion transition chain: if a state has no matching transition the parent is checked, and finally the root; the tree starts at root. AND/OR in conditions have no precedence (indentation only).
- Data sources order; input properties must be bound; output properties can be bound to but not from; property references (5.4+) let tasks write back; binding functions (5.5+); no soft references (pass actors as parameters).
- Linked asset states (5.4+); run-parallel-task (5.5+) runs another tree alongside after selection, events shared.
- Pitfalls: never keep instance-data pointers; MoveTo task issues a request every tick unless `bTrackMovingGoal` is off.

### 1.4 What 5.6 changed and why (partly READ)
- Roadmap/community: completion became opt-in per task, plus an Any/All completion mode per state, because before one finishing task ended the state while sibling tasks ran. (SNIPPET of a search aggregating https://zomgmoz.tv/unreal/State-Tree/Custom-StateTree-tasks and the Epic public roadmap card "StateTree Task Control Flow", https://portal.productboard.com/epicgames/1-unreal-engine-public-roadmap/c/2026-statetree-task-control-flow, whose page body did not load.)
- zomgmoz (READ): pre-5.6 any non-Running return completed the state; data-retrieval tasks were advised to return Running forever; a completing global task stopped the whole tree "without any log" (author's complaint). https://zomgmoz.tv/unreal/State-Tree/Custom-StateTree-tasks
- 5.6 tasks return only Succeeded/Failed-style status with a per-task completion toggle, and CVar StateTree.GlobalTasksCompleteOwningFrame changes how global-task completion applies to subtree frames (READ in forum thread below).
- Not read: official 5.5/5.6/5.7/5.8 release-note StateTree sections (page body empty in fetch), the "Tickless StateTree Changes" tutorial https://dev.epicgames.com/community/learning/tutorials/z3km/unreal-engine-tickless-statetree-changes (scheduled tick/weak execution context), rewind-debugger docs, Epic talks by Zielinski/Mononen/Boutot (searches did not surface them). Claims about their design reasoning are therefore unconfirmed beyond Epic's overview statement that BTs keep re-running selection while StateTree selects on demand.

### 1.5 Complaints and bugs (READ forum threads; the best evidence for what to avoid)
- Completion bit never reset, UE 5.8, Dec 4 2026: a state with no completion-considered tasks gets a reserved "state completed" bit; Push() clears only task bits, bit slots are shared between non-concurrent states, so a finished task in a sibling leaves it set; the state reports Succeeded on entry, its child's completion transition never runs, tree falls to root. https://forums.unrealengine.com/t/statetree-completion-bit-of-a-state-with-no-completion-considered-task-is-never-reset/2877201.md
- "Could not trigger completion transition, jump back to root state", reported 28 May 2026, Epic acknowledged 12 June 2026 as a bug (UE-384337); a user still saw it in 5.8.4 (Nov 2026); a reply says a fix is listed for 6.0 (unconfirmed by Epic). Trigger: a leaf-less parent whose only task never finishes is treated as succeeded. https://forums.unrealengine.com/t/unexpected-could-not-trigger-completion-transition-behavior-in-state-tree/2735142.md
- 5.6 subtree regression (23-28 Jan 2026): a task in a subtree or linked-asset root acted like a global task, blocked leaf states, and completion searched the parent frame; Epic (Louis Cresswell) said global-task change intended, subtree behaviour a bug, apparently fixed in 5.7; workaround was the CVar. https://forums.unrealengine.com/t/statetree-subtrees-improperly-transitioning-from-completion-states-in-5-6/2702453
- 5.8.4, Nov 13 2026: states not considered for completion with exit code work once, then fall to root on re-entry; the poster switches to BTs. https://forums.unrealengine.com/t/state-trees-are-once-again-broken-in-ue5-5-8-4/2855015
- Unrelated event bounces tree to root while waiting (Nov 2026): fix was a "Delay forever" task to keep the state alive; the poster found it odd that a task is needed to keep a state active. https://forums.unrealengine.com/t/state-tree-transition-onevent-jumps-to-root-when-different-event-tag-recieved/2852076.md
- Since-5.3 confusion (Oct 2023): children loop while parent code runs once, move task overwritten every tick; the poster could not tell what Try Enter vs Try Select Children In Order did. No resolution. https://forums.unrealengine.com/t/since-5-3-state-trees-are-not-working-as-expected-anymore/1334380
- SNIPPET only: a TryFollowTransitions state reportedly skipped or error-ing "Completion" (https://forums.unrealengine.com/t/state-type-try-follow-transition-in-state-tree-not-work-tested-in-ue5-4-and-5-7/2720501); a 5.7 benchmark claiming large fixed overhead at 100-400 NPCs (https://forums.unrealengine.com/t/statetree-performance-vs-behaviortree/2705328); compile crashes and recompile-on-load reports (5.4-5.6). Binary-asset diffing complaints: I found none specific to StateTree (NOT CONFIRMED); the format is a binary-ish editor asset by nature.

Design lessons for a text format, all from the above: (a) make "what completes a state" explicit and total; a state with nothing to wait for must be a visible error or an explicit `instant`, not silent success; (b) define whether a parent's own tasks end the subtree; (c) distinguish "leaf must be reached" from "parent can sit"; (d) keep completion state per active instance, never shared slots; (e) log every transition with the reason (completion bubbled up vs event vs tick), because the "jump back to root" message was the only clue users had.

## 2. Behaviour trees

### 2.1 Halo 2 (Isla, GDC 2005) (READ, Game Developer reprint)
https://www.gamedeveloper.com/programming/gdc-2005-proceeding-handling-complexity-in-the-i-halo-2-i-ai
- Hierarchical state machine as a DAG (shared subtrees), about 50 core behaviours. Relevancy is yes/no, not scored. Schemes: prioritized list (most common; higher-priority siblings can take over on later ticks), sequential, looping, probabilistic, one-off.
- Impulses (lightweight triggers pointing to a behaviour so it can sit at different priorities), tags as bitfields to skip relevance checks, stimulus behaviours (event handlers insert behaviours for a short time, e.g. after an ally dies).
- Named problems: dithering/coherence, transparency (observers should guess AI state), 30 Hz budget, parameter creep (thousands of tunables), designer-control risks.
- Idea worth taking: priority list with stimulus-inserted temporary entries instead of per-tick polling. Cost: priority order is the only arbiter, so dithering control must be explicit.

### 2.2 Unreal BT and observer aborts
- SNIPPET: Self aborts own subtree on condition change; Lower Priority aborts lower branches when the higher becomes eligible; Both; None means only checked during traditional traversal (Epic forum tutorial https://forums.unrealengine.com/t/behavior-tree-tutorial/105/13). Documentation page body did not load.
- Complaints (READ): "I gave up on behavior trees" (30 Aug 2016): decorators unreliable, aborts not always working, rebuilt as a C++ state machine in the controller in about a day, easier to debug/serialise; a reply says tasks must clean up on abort or states stick. https://forums.unrealengine.com/t/i-gave-up-on-behavior-trees/72517 . Bug UE-32077 (observer aborts ignored if set on the tree) and a January 2026 thread of lower-priority abort not firing: SNIPPET https://issues.unrealengine.com/issue/UE-32077 , https://forums.unrealengine.com/t/blackboard-decorator-node-does-not-abort-lower-priority-nodes/2706933.md

### 2.3 BehaviorTree.CPP (READ)
- Sequence: re-ticks the running child; earlier children not re-ticked; earlier conditions not re-checked. SequenceWithMemory: on FAILURE or RUNNING ticks the same child again. ReactiveSequence: on RUNNING or FAILURE restarts from the first child, so every condition is re-checked every tick and the running child is halted if an earlier condition fails. https://www.behaviortree.dev/docs/nodes-library/SequenceNode
- v4 migration: SKIPPED status when a precondition is unmet; scripting (`<Script code=...>`, `_failureIf`, `_onHalted`, `_post` attributes); an all-synchronous Sequence/Fallback is atomic so a ReactiveSequence's abort cannot interrupt it (use AsyncSequence; issue #395); naming rules for ports; tickWhileRunning and wake-up signal. https://www.behaviortree.dev/docs/migration/ (page gives no reasons for renames).
- Async rules: never block in tick; every async node must implement halt properly (onStart/onRunning/onHalted); a node that cannot be interrupted leaves the tree unable to react. https://www.behaviortree.dev/docs/guides/asynchronous_nodes
- Groot2 not read.

### 2.4 Theory and critique
- Colledanchise and Ogren, "Behavior Trees in Robotics and AI" (arXiv 1709.00084, v6 Oct 2022; book 2018): modular, reactive; safety/robustness analysis over a state-space description; stochastic BTs. Abstract READ only. https://arxiv.org/abs/1709.00084
- "A principled analysis of Behavior Trees and their generalisations" (READ abstract and sections): plain BTs are memoryless by principle; auxiliary variables are "implicit memory" that breaks reactiveness; memory nodes are less expressive than FSMs and hard to read if overused; Success/Failure fixed meaning is questionable; utility nodes reordering at run time obscures behaviour. https://ar5iv.labs.arxiv.org/html/2008.11906
- Francis, Game AI Pro 3 ch. 9 (PDF READ, https://www.gameaipro.com/GameAIPro3/GameAIPro3_Chapter09_Overcoming_Pitfalls_in_Behavior_Tree_Design.pdf): pitfalls are too many organizing classes, implementing a condition language too soon, and routing everything through the blackboard; a blackboard API change cost "a month or more" of rewiring twice; recommends decoupling logic from blackboard.
- Rasmussen, Game Developer, 27 Apr 2016 (READ): BTs scale poorly with parameters, decisions locked in conditionals, large trees costly; proposes utility AI. Note the author sells a utility product. https://www.gamedeveloper.com/programming/are-behavior-trees-a-thing-of-the-past-
- Unity Behavior package: a "behavior graph" allowing branches that merge back; still on the 1.0 line, 1.0.16 listed in the 6.6 docs; no deprecation notice found. (SNIPPET + landing page READ) https://docs.unity3d.com/Packages/com.unity.behavior@1.0/manual/index.html . Node-type docs not read.
- Hidden state/cleanup/re-evaluation cost: confirmed by the forum evidence above and by BT.CPP's halt rules; no single post-mortem on "state hidden in the tree" was found.
## 3. Statecharts

### 3.1 Harel 1987
"Statecharts: a visual formalism for complex systems", Science of Computer Programming 8, 231-274; extends state diagrams with hierarchy, concurrency and communication (abstract SNIPPET; copies at https://www.inf.ed.ac.uk/teaching/courses/seoc/2006_2007/resources/statecharts.pdf, not read in full). Not read: Harel's later history paper on semantic variants.

### 3.2 SCXML (W3C Recommendation) (READ, 200k of 229k chars)
https://www.w3.org/TR/scxml/ . Exact semantics worth copying or deliberately changing:
- Enabled transition: source is an active atomic state or an ancestor, event matches, cond true. Eventless transitions are enabled by a NULL event. Innermost (descendant) source preferred; within a state, document order breaks ties.
- Conflict: two enabled transitions conflict if their exit sets intersect; the descendant-sourced one wins, else document order. Non-conflicting ones in parallel regions all fire.
- Microstep order: exit states (onexit, cancel invokes, record history), run transition content, enter states (onentry, default initial). Macrostep: keep taking eventless transitions; then drain the internal queue (raise, and all `error.*`); invokes start only after the macrostep; only then block for an external event.
- Done events: `done.state.<parentId>` when a final child is entered, and for a parallel when all children are final; `done.invoke.<id>` when an invoked session ends. Cancelling an invoke on exit emits no done event.
- Errors: `error.execution` for expression/data-model failures, `error.communication` for send/invoke failures; both go on the internal queue; the rest of the failing block is skipped; authors catch them with a transition on `error`.
- History: shallow or deep, recorded when the parent exits; entering a never-visited history state uses the default.
- Invoke: autoforward, finalize (may not raise events), param/namelist.
Cost to users: heavy XML, large feature surface, ECMAScript datamodel; most game formats copy the algorithm and drop history, invoke, autoforward and parallel regions.
For a small text format the notable choices are: (1) deepest-first then document order is a good, well-tested rule; (2) internal queue priority over external events means actions that raise events act as synchronous continuation; (3) errors as events means an agent can write a handler; (4) microstep ordering exit-then-content-then-entry means exit actions of a boss phase finish before the new phase starts.

### 3.3 XState v5 (READ docs)
- Migration (https://stately.ai/docs/migration): `createActor`/`subscribe`; `invoke.src` takes actor logic (fromPromise, fromCallback...); `cond` renamed `guard`; `in` replaced by `stateIn()`; strict mode removed (use `'*'`); eventless must be under `always`; all transitions internal by default, `reenter: true` restores v4 behaviour including for `after`; `autoForward` removed because forwarding everything is discouraged; typegen replaced by `setup()` inference. The migration page gives rationale for only some items.
- `setup()` (https://stately.ai/docs/setup): declares types, named actions, guards, actors and delays before `createMachine`; named sources are guaranteed to exist; delays via `setup.extend` from 5.24.
- Transitions (https://stately.ai/docs/transitions): deepest child state first, first enabled wins; failed guard moves to parent; `forbidden: {}` blocks parent handling; `'*'` lowest priority; wildcard only as `prefix.*`; targeted self-transition re-resolves children to initial, targetless keeps them; parallel regions each fire.
- `after` (https://stately.ai/docs/delayed-transitions): timers start on entry and cancel on exit; delay may be a function of context.
- Inspection (https://stately.ai/docs/inspection): events @xstate.actor, @xstate.event, @xstate.snapshot, @xstate.microstep (each transition including `always`).
- Pure transition API (https://stately.ai/docs/machines): `transition(machine, state, event)` returns next state plus actions, `initialTransition`, `getNextTransitions` (5.26). `state.can` NOT READ in this survey.
- Graph and model testing (https://stately.ai/docs/xstate-graph): `getShortestPaths` (one path per reachable state), `getSimplePaths` (all non-cyclic paths), `createTestModel`; context can make the space infinite so bound with `stopWhen` or `limit`; events traversed by type unless payloads supplied.
- Criticism (SNIPPET only): verbose and steep learning curve for simple apps, "not everything stateful is a state machine" (statecharts.dev drawbacks pages), etc. Concrete v4-to-v5 pain reports were not found; GitHub discussions not searched.
Idea worth taking: a pure `step(machine, snapshot, event) -> [snapshot, actions]` that a text-only agent can run offline and assert on, plus path enumeration for tests. Cost: user must model time as events (tick, timers) to keep it pure.

## 4. Hierarchical FSM, utility, GOAP, HTN, souls-like

### 4.1 Orkin, F.E.A.R. (PDFs READ)
- "Three States and a Plan" GDC 2006: the character FSM has Goto, Animate, UseSmartObject (the last a data-driven Animate, so effectively two states); A* plans both action sequences and paths. https://pages.cs.wisc.edu/~dyer/cs540/handouts/gdc2006_orkin_jeff_fear.pdf
- Reason: the previous system (NOLF2, Tron 2.0) embedded an FSM in every goal; per-character variation needed branches in those machines, and over two years they became "overly complex, bloated, unmanageable". Fix: decouple goals from actions, give each character an action set.
- Differences from STRIPS: a cost per action (A* picks the cheapest plan), no add/delete lists (world state is a fixed array of values), procedural preconditions, procedural effects (an action's activation sets a state with parameters because effects are not instantaneous). Limit: fixed-size world-state array. Replanning: goal relevance is re-evaluated as the world changes; invalid plans are replanned (2005 paper, https://www.cs.uky.edu/~sgware/reading/papers/orkin2005agent.pdf).
- Idea worth taking: separate "what" from "how"; the dumb executor FSM is tiny. Cost: opaque plan selection; the Ubisoft post-mortem below shows the debugging burden.

### 4.2 GOAP post-mortem (READ)
Ubisoft Quebec, Assassin's Creed Odyssey and Immortals Fenyx Rising: planner chosen because big FSMs had become "bloated"; problems: retrofitting mid-production, meta-AI and planner interrupting each other, game-specific entries leaking into blackboard, random action costs recomputed per step made planning unreliable (replaced by tracking when each action last ran), naval AI needed its own planner; they logged every planning step including branches and open conditions because designers had no debugger. Would build AI on the planner from the start. https://www.gamedeveloper.com/programming/postmortem-AI-action-planning-on-Assassins-Creed-Odyssey-and-Immortals-Fenyx-Rising-

### 4.3 HTN
- Humphreys, "Exploring HTN Planners through Example", Game AI Pro (PDF READ), https://www.gameaipro.com/GameAIPro/GameAIPro_Chapter12_Exploring_HTN_Planners_through_Example.pdf . Total-order forward decomposition; compound tasks have methods tried in order (order = priority); primitive tasks have preconditions, operator, effects. Priority replanning uses a Method Traversal Record (method index per decomposed compound task): a new plan replaces the running one only if every index is equal or higher priority, and the MTR can also prune the search. Chosen over cost-based search because "tuning these costs can be pretty tricky" and sorting is slow.
- The trap, taken from the chapter's troll example: a DoTrunkSlam effect incremented WsPowerUp; at three the world-state change forced a replan, the higher-priority whirlwind method won and cancelled the recovery animation, so the troll comboed with no gap. Not-replanning-on-own-effects is a partial fix; the real fix was modelling the reason as state (a WsIsTired flag as a precondition). Also: partial plans to speed planning; multiple planners are a debugging headache.
- Horizon Zero Dawn: Guerrilla's "AI of Horizon Zero Dawn" summary (via Game Developer part 1, https://www.gamedeveloper.com/design/behind-the-ai-of-horizon-zero-dawn-part-1-) says plans are macros of fixed action sequences designers can author; individual and group planners; attack choice uses a utility function as a planner precondition; group blackboards share data. It does not discuss replanning or compare to BTs. Guerrilla's "HTN Planning in Decima" (Tim Johan Verweij, 25 Nov 2024, AI and Games Conference): Prolog-like backtracking over preconditions, a flow visualisation, generated C++, in-game decomposition debugging; abstract READ only, slides NOT READ. https://www.guerrilla-games.com/read/htn-planning-in-decima

### 4.4 Utility AI
- Dave Mark's IAUS (SNIPPET): response curves map input to 0-1 output, considerations normalised so any number can be multiplied, GDC 2013 "Architecture Tricks" and GDC 2015 with Mike Lewis (Guild Wars 2: Heart of Thorns). https://www.gameai.com/iaus.php (page too thin) , https://www.gameai.com/manuals/index.php/Response_Curve . Not read: the talks, compensation-factor details, momentum.
- UE StateTree adds utility selection (TrySelectChildrenWithHighestUtility, weighted random) but its consideration semantics are NOT READ. BT critique above notes runtime reordering by utility obscures behaviour.
- Cost: tuning numbers; nothing explains "why" without a score dump.

### 4.5 Souls-like boss scripting (modder documentation; secondary)
Main source: nega.tv write-up, "The Low-Tech AI of Elden Ring" (READ via fetch), https://nega.tv/posts/low-tech-ai-of-elden-ring.html . Official FromSoftware documentation does not exist publicly. SoulsModding wiki pages were not found, so the exact Lua API (names, signatures) is unconfirmed.
- Goal = a pushdown-automaton node on a stack; only the top goal updates each frame. Callbacks: Initialise (reset the actor's float array on a new top-level goal), Activate (first update and again each time its subgoals are exhausted: picks the next action), Update (every frame; may push subgoals; returns Continue, Success or Failure), Interrupt (external events: set on fire, item use, hit, watch region; runs on the current goal then bubbles up the parents until one returns true to consume it). The author found no separate terminate callback described.
- Success or Failure pops the goal; Failure also pops the remaining queued sibling goals back to the parent that pushed them.
- Each goal has a lifetime in seconds as a safety net against stuck goals; a parent's can be extended while it makes progress.
- Act table: Activate chooses by weighted random from a fixed action list; weights depend on distance bands (author's example: over 6 units, 1.5 to 6, under 1.5), and can change with HP thresholds or random rolls; cooldown is checked against the animation's last-played data and sets weight to zero. The author admits his example code does not match the real Lua and the cooldown values look odd.
- Some interrupts are probabilistic (a chance to abort the current action when the player casts).
- Per-actor float array indexed by goal code is the blackboard (the author calls it barebones). Much apparent sophistication comes from animation data.
- Critiques: the author finds BTs more verbose and says a competitive BT would need much more tooling; imperative scripts are cheap but state is implicit in code; the stack allows no re-evaluation of lower goals unless an interrupt fires.
Also READ: the TuriansNotBad/NPCs_vs_DS3 README says Lua holds all decision logic (no API doc) https://github.com/TuriansNotBad/NPCs_vs_DS3 . A Dark Souls Lua reference with act-repeat helpers surfaced in search (SNIPPET only).
Idea worth taking: weighted act tables with distance bands and cooldowns are the dominant, designer-friendly pattern, goals with lifetimes, and an interrupt-consume protocol. Cost: logic lives in code; no static analysis of what an act table can produce.

## 5. What a small text format should copy, and where to differ

| Topic | Copy | Differ deliberately |
|---|---|---|
| Selection | SCXML: deepest first, document order, conflict by exit-set; one rule, stated once | StateTree's six selection behaviours and per-state mode add surface and confusion (Oct 2023 thread); offer `in_order` and `weighted` only |
| Completion | StateTree 5.6 idea: explicit per-task "counts for completion" and any/all | Make "state with nothing to wait on" an error unless marked `instant`; no shared completion slots; completion reason logged |
| Transitions | Triggers completed/succeeded/failed/tick/event/delegate; leaf-to-root search; parents hold shared transitions | Add an explicit `else`/`default` target so no silent fall to root; forbid implicit root fallback or log it loudly |
| Re-entry | XState: internal by default, `reenter` opt-in | Name it in the file (`reenter: true`) since agents guess wrong |
| Timers | XState `after`: cancelled on exit, dynamic delay | Define timers as ticks (Minecraft ticks) so tests are deterministic |
| Interrupts | Souls: bubble up and consume; BT.CPP halt contract | Every state declares `on_exit` cleanup that always runs; no uninterruptible action unless declared `commit` |
| Priority replanning | HTN MTR rule (only equal or higher priority may preempt) | Suppress re-selection from a state's own effects (Humphreys bug); model "tired/recovering" as state |
| Randomness | Souls weighted act tables, cooldown = weight 0 | Seeded RNG in tests; expose final weights per decision in the log |
| Debugging | XState inspect with microsteps; Ubisoft planning log; StateTree rewind debugger (not read) | One-line-per-transition trace with reason, and a pure `step()` for offline asserts |
| Testing | xstate/graph path enumeration | Bound with a state limit since context makes space infinite |
| Data | UE schema + typed bindings; BT.CPP ports | Francis: keep logic decoupled from the blackboard; flat named variables with declared types |

## 6. Not read or not confirmed
- Epic official 5.5-5.8 release-note StateTree sections; Epic StateTree transitions, selectors (utility considerations), rewind debugger pages (dev.epicgames pages rendered empty); roadmap card body; Tickless StateTree tutorial; talks by Zielinski, Mononen, Boutot; StateTree source on GitHub (404/needs Epic access). Priority, delay and event-required fields of transitions therefore come only from API enums and community notes.
- Binary-asset diff complaints specific to StateTree: none found.
- Harel's paper full text; von der Beeck-style semantic variant surveys; SCXML last 29k chars.
- BT.CPP ports/Groot2/XML pages other than Sequence, migration and async pages; Unity Behavior node docs and troubleshooting limitations.
- Dave Mark IAUS talks; Game AI Pro utility chapters; Isla's slides (only the Game Developer reprint read); Horizon HTN slides; Soulsmodding wiki and the actual Lua API; XState `state.can`, @xstate/test history, v4-to-v5 pain reports.
- Fetch tool summarised HTML, so quotes are not verbatim; the four PDFs (Orkin 2006, Orkin 2005 skimmed, Humphreys, Francis) were read as text.
## Open questions
Not reached (all NOREAD):
- Epic StateTree: official 5.5-5.8 release-note sections; transitions page (priority, delay, required events); selectors page (utility considerations, curves, weights); rewind debugger and trace docs; scheduled tick and weak execution context; talks by Zielinski, Mononen, Boutot; source on GitHub; any StateTree binary-asset diff complaints.
- BT: Unreal observer-abort docs page body, Groot2, BT.CPP ports/XML pages, Unity Behavior node types and limits.
- Statecharts: Harel full text and later semantics history; last 29k chars of SCXML; XState state.can, @xstate/test history, v4-to-v5 pain reports.
- Utility/GOAP/HTN/souls: Dave Mark IAUS talks and compensation/momentum details; Isla slides; Horizon HTN slides; SoulsModding wiki and the real Lua API (names, signatures, whether a terminate callback exists).
