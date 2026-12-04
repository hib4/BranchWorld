# BranchWorld — Autonomous Game Development Instructions

> **Primary directive:** Build a remarkable, premium-quality Kotlin Multiplatform game that people actively want to play, revisit, discuss, and potentially buy. Never confuse a technically functioning prototype with an excellent game.
>
> **Where things are written down:** `AGENTS.md` governs HOW an agent works. `PRODUCT.md` says WHAT BranchWorld is and for whom, `DESIGN.md` defines its interface and world art, and `docs/` explains how to play, build and extend it. Decisions and experiments live in commit messages and pull request descriptions. Do not create planning files, phase ledgers or status documents in the repository.

## 1. Mission and ambition

BranchWorld is a beautiful, deeply simulated 3D **freeform living-world sandbox**. Its promise is **"Create a world. Fill it with life. Watch what it becomes."** Players create worlds, place animals, vegetation, structures and other entities directly, and observe their autonomous behaviour and emergent interactions; they experiment by changing a world or rewinding it and trying another way. The core loop is **Create → Populate → Observe → Experiment → Discover**. It is not a mission-driven, scripted or guided game: never script outcomes, and let every meaningful consequence come from deterministic shared Kotlin rules.

- Treat the Kotlin Multiplatform Contest as a **benchmark for originality, exemplary shared Kotlin engineering, and excellent craft**, not as an artificial ceiling on game ambition. Do not impose speculative sprint dates, short feature caps, or a reduced "contest-only" product. The real competition submission deadline still exists; never misstate eligibility or submission rules, but do not let it redefine the full product vision.
- Pursue a game worthy of comparison with acclaimed premium independent titles in **presentation, interaction quality, depth, and emotional memorability**, while maintaining BranchWorld's identity: living worlds that write their own stories, and histories the player can rewind and compare. Inspiration is not permission to clone another game.
- Aim high but work scientifically: validate uncertain technical choices and player enjoyment, integrate coherent vertical slices, and refine ruthlessly. **Unlimited ambition does not mean unbounded complexity or untested features.**
- Do not use religious-role terminology to describe the game or its player. Preferred vocabulary: *world*, *life*, *set down*, *lift out*, *place*, *watch*, *experiment*, *history*, *alternate histories*.
- **Never claim a contest win, commercial demand, platform support, implemented feature, or passing test without real evidence.**

## 2. Start or resume any session

1. Read `AGENTS.md`, `PRODUCT.md`, `DESIGN.md` and `docs/ARCHITECTURE.md`.
2. Inspect the real repository: `git status`, recent commits and their messages, Gradle files, actual modules, source sets, existing game loop, current scenes, assets, tests and run scripts. Prefer the repository and executed results over anything previously written.
3. Reconcile the feature you are asked to work on with the **player, visual, and technical** bar in §4–§5. Code can be valid yet remain visually or experientially incomplete.
4. Continue from the last verified implementation; never restart completed work or destructively recreate the project.
5. State a compact plan of attack, then **implement and verify real working software**, not another document-only proposal.
6. Before ending any session, give the handoff report in §8. Keep `docs/` accurate when behaviour, controls, architecture or shipped assets change.

## 3. Working method — the autonomous craft loop

Execute: **Audit -> Prototype -> Implement -> Test -> Play -> Critique -> Improve -> Integrate -> Record -> Continue.**

For each consequential feature:

- **Player intention:** Define what the player will notice, choose, feel, and learn. Avoid systems without a compelling experience.
- **Functional contract:** Specify relevant authoritative state, commands/events, read-only render projections, UX states, and testable outcomes before changing cross-system APIs.
- **Playable vertical slice:** Integrate code, scene, audio/visual response, UI affordance, and failure handling. Avoid polished menus concealing placeholder worlds.
- **Actual execution:** Run applicable Gradle tests, Desktop and Android builds/launches, deterministic fixtures, and real interactive walkthroughs. Clearly mark PASS / FAIL / BLOCKED / NOT RUN.
- **Visual critique:** Inspect *real game screenshots or screen captures* at representative Desktop and Android sizes. Assess composition, readability, beauty, lighting, animation, color, UI balance and whether the scene appears alive. Iterate instead of accepting merely compiled code. Do not pass concept art off as running game output.
- **Gameplay critique:** Ask whether a first-time player has clear motivation, expressive choices, legible consequences, surprise, attachment, progression, and a reason to return. Remove confusing buttons and empty waiting.
- **Integration review:** Check deterministic replay, save stability, performance budgets, input responsiveness, and architecture separation after each system lands.

Agents may plan technical subtasks, assign isolated tasks to subagents if supported, and conduct experiments autonomously. The Lead Architect owns shared interfaces, code reviews, merge decisions, and verified milestone delivery. Coordinate changes to simulation contracts, renderer integration, and Gradle files; avoid overlapping writes by independent agents.

**Do not stop at a planning response.** Continue until the requested work meets the bar or a genuinely unresolvable blocker is documented. Ask for the owner's approval only for destructive changes, major renderer swaps, breaking save compatibility, significant product-direction reversals, and acceptance of a finished milestone.

## 4. The non-negotiable player-experience bar

1. **World first:** The world dominates the screen. No postage-stamp island, broad dead empty areas, empty title screen, or control panel in place of gameplay. Opening composition should make a stranger want to explore the scene.
2. **Beauty is systemic:** Rich terrain, intentional geometry and silhouettes, harmonious materials, vegetation variation, believable water, atmospheric depth, cinematic yet responsive cameras, smooth motion, shadows, environmental animation, layered sound, and beautiful transitions. Models alone are not art direction.
3. **Life has identity:** Creatures have readable needs and behaviors; inhabited places have names, relationships, distinctive events, and visibly changing circumstances. Prefer recognizable characters over anonymous counters.
4. **Actions carry weight:** Player tools have a clear target, feedback, constraints/tradeoffs and long-term consequences. All gameplay impacts come from shared simulation commands, not decorative visual effects.
5. **The signature mechanic is unforgettable:** Experiment freely: change a world, or rewind it to any moment and try it another way, and observe the alternate futures side by side. Make the comparison spatial, emotional and interpretable—not merely two spreadsheets or a debug history tree.
6. **Emergence over scripting:** Interesting situations arise from creatures, plants and land following their own rules: hunts, escapes, booms, crashes, fire and regrowth. No objectives, requests or scripted beats in normal play; no obviously correct setup, endless clicking, or opaque punishments.
7. **Freedom with depth:** Direct placement is the heart of play. Every new species, plant, landform or tool should widen what a player can try and discover, not add chores or grinding.
8. **Coherence beats accumulation:** A few extraordinary intertwined systems are better than dozens of shallow features. Cut or redesign systems that do not increase wonder, agency, discovery, or meaningful variation.
9. **Accessible and responsive:** Keyboard/mouse and touch input must be first-class, with readable typography, sensible focus, camera motion settings, clear audio controls, and recoverable errors.
10. **Treat the player as the audience:** Hide naked tick counters, test buttons, state hashes, ad-hoc metrics, and diagnostics behind development modes. Use natural-language world events and contextual inspection in normal play.

## 5. Technical invariants and KMP excellence

- **Kotlin Multiplatform is foundational, not a checkbox.** Shared authoritative logic belongs in `commonMain` or a genuine shared module: deterministic worldgen, environment, creatures and plants, placement and command processing, rules, event chronology, branching histories, simulation metrics, and portable save models. UI should share Compose Multiplatform code where appropriate; platform specifics are adapters.
- Simulation state advances at fixed indexed ticks with a documented deterministic PRNG, stable IDs, deterministic collection/command ordering, versioned rulesets, and explicit numeric behavior across targets. No rendering-frame timing or unordered concurrency may change authoritative outcomes.
- The renderer consumes immutable projections of world state. Keep Kool or any other engine behind a rendering adapter; no GPU objects, engine transforms, textures, or platform handles in authoritative state/saves. Rendering may interpolate and enrich *cosmetic* detail without changing game rules.
- Snapshot + replay should support exact history reconstruction; branch ancestry, commands, RNG states and mutable world data must be isolated across forks. Persist checksum/consistency metadata and support safe version migration.
- Keep persistence atomic/recoverable where possible. Report schema incompatibility rather than silently losing user worlds. Never overwrite user saves or discard assets/commits without approval.
- Use coroutines/Flow for orchestration without letting scheduling influence rules. Prefer straightforward idiomatic Kotlin to speculative frameworks. Build modules only when boundaries or incremental build benefits justify them.
- Downloaded asset packs stay under `assets/` and out of Git; only curated runtime files are committed, in the module that loads them. Check availability before claiming models/animations exist. `.glb` and `.fbx` files go through Git LFS.
- Every shipped third-party file is listed in `docs/ASSETS.md` with its creator, source and licence, and its pack's licence notice is committed verbatim under `assets/licenses/`. Never ship a file whose licence you cannot verify; flag it instead. Credit attribution-licensed work in the game (Settings → Credits) as well.

- Kool is only a validated choice after proving Compose interoperability, actual Desktop and Android rendering, asset format support, lifecycle handling, input/camera behavior, and measured performance. Verify current APIs before new dependency advice. Treat additional platform backends as research/adapter work, not automatic compatibility.
- Defend iteration speed: deterministic integration tests, visual regression references, replay fixtures, smoke builds, representative performance benchmarks, and automatic checks for common regressions.

### 5.1 Kotlin code conventions (mandatory)

All Kotlin in this repository, including tests and `*.gradle.kts` scripts, follows the official [Kotlin coding conventions](https://kotlinlang.org/docs/coding-conventions.html), with the [Compose API guidelines](https://developer.android.com/develop/ui/compose/api-guidelines) for `@Composable` code. The conventions page is the source of truth; the tools below enforce it.

- **Gate:** `./gradlew lintKotlin` (ktlint on every source set and build script, then Detekt on every module) must pass before work is reported done. Run `./gradlew ktlintFormat` to fix formatting. CI runs the same gate (`.github/workflows/quality.yml`, and before every web deploy).
- **Configuration:** `.editorconfig` (ktlint `intellij_idea` style, which matches the IDE's "Kotlin style guide"; 120 columns; Compose rules) and `config/detekt/detekt.yml`. Every deviation from a tool default carries its reason beside it. Never add a baseline file. Detekt's `MagicNumber`, `ReturnCount` and `LoopWithTooManyJumpStatements` are off: the rules' tuned numbers sit at their point of use, and early exits and `continue` guards are idiomatic Kotlin. Complexity limits catch outliers: 25 cyclomatic, 120 lines per function, 4 operands per condition. Split anything over them into named functions or composables, without reordering random draws.
- **Naming:** `const val`s and top-level or object `val`s that hold deeply immutable data (numbers, strings, colours, `Dp`, `Regex`, read-only collections of these) are `SCREAMING_SNAKE_CASE`; values with behaviour or mutable state (arrays, comparators, savers, lambdas) are `lowerCamelCase`. Acronyms longer than two letters are capitalised as words (`IosPlatform`, `JvmPlatform`). Unit-returning `@Composable` functions are `UpperCamelCase`; everything else is `lowerCamelCase`. Event lambdas are present tense (`onFork`, not `onForked`).
- **Files:** a file holding one class is named after it. A file in a platform or intermediate source set that holds top-level declarations carries the source-set suffix: `X.android.kt`, `X.ios.kt`, `X.jvm.kt`, `X.js.kt`, `X.kool.kt`, `X.skiko.kt`. Swift sees an iOS file's facade as `X_iosKt` (see `iosApp/iosApp/ContentView.swift`).
- **Idioms:** `..<` for exclusive ranges; `for` loops over `forEach` unless chained or nullable; string templates over concatenation; expression bodies for single expressions; named predicates instead of conditions with five or more operands; `&&` groups parenthesised when mixed with `||`.
- **Compose:** one root layout per composable, or a layout-scope receiver (`ColumnScope.X`) when the function is part of its caller's column; `modifier: Modifier = Modifier` is the first optional parameter; callbacks read inside effects go through `rememberUpdatedState`; typed state holders (`mutableIntStateOf`).
- **Determinism stays first:** a refactor never reorders random draws, collection iteration or command processing. Run the simulation replay tests after any change to `simulation/`.
- **Suppressions:** none without a one-line reason directly above them, and only for the cases listed here:
  - `TooGenericExceptionCaught` at recovery boundaries (platform audio, renderer start-up, unreadable or unwritable saves, background comparison jobs, browser APIs). These catch everything except `CancellationException`, which is rethrown first, and report the failure to the player or log instead of crashing.
  - `LargeClass` and `TooManyFunctions` on the versioned rule owners (`EcologyEngine`, `LifeRules`, `VillageRules`, `FireRules`, `Wildlife`, `Timeline`) and on the session and stage interfaces (`WorldStage`, `BranchComparing`, `ChapterControls`). Splitting them is an architecture change for its own reviewed milestone, not a style fix.
  - `DEPRECATION` on `WorldCodeShareDialog` (`LocalClipboardManager`): its replacement, `LocalClipboard`, needs a platform-specific `ClipEntry` on each target. Migrate it once the share flow can be checked on iOS and the web.
- **Documented on-demand imports:** `branchworld.shared.generated.resources.*` (generated Compose Resources accessors) and `de.fabmax.kool.modules.ksl.lang.*` (Kool's shader DSL). These are the only wildcard imports.

### 5.2 World art style (mandatory for every new asset)

Every animal, plant, prop, structure, terrain feature or effect added to BranchWorld follows the **handmade miniature** style defined in `DESIGN.md` → *World Art*. Match the existing assets; never introduce a second look.

- **Build it the way the current set is built:** shared Kotlin geometry in `renderer/src/commonMain` (`ShapeBuilder` smooth surfaces, `ellipsoid`, `blob`, `lathe`, `tube`), so Kool and RealityKit draw the same arrays. A new animal is a `CritterDesign` rig posed by `CritterAnimation`; a new tree is a `TreeVariant`. Imported model packs are not used for living worlds unless they are reshaped to match and reviewed against captures.
- **Forms:** soft, rounded and slightly exaggerated, with clear silhouettes; no hard facets, spiky low-poly cones or photoreal detail. Animals have big heads, small round limbs, glossy eyes with a catch-light, and secondary motion (breathing, blinking, ears, tails) that Reduce Motion holds still.
- **Colour:** only named colours from `WorldPalette.kt`, added there by role when a new one is truly needed; warm natural tones with pastel accents.
- **Material and light:** the matte clay light (`ClayLight`, Kool `ClayShader`, Metal `clay()`) with shade baked through `occluded`; no new lighting model, PBR material or texture look on one platform only.
- **Budget:** about 1,600 triangles per animal and 800 per tree; check draw calls and frame time against the previous capture.
- **Proof:** a real in-engine capture beside the existing assets (the Desktop capture harness `renderer/src/jvmTest/kotlin/id/branchworld/renderer/DesktopAtlasCapture.kt`, which runs when `build/verification/<name>/capture.txt` names a fixture folder) showing the new asset reads as part of the same set at close and survey zoom. Originality rules still apply: cosy-game inspiration, never copied characters, models or textures.

## 6. Quality evidence and experimentation

Use the following **five distinct review lenses**, all applicable where relevant:

| Lens | Evidence of success | Failure examples |
|---|---|---|
| **Wonder & art** | Attractive authentic in-engine screenshots; coherent scene/materials; polished motion and sound | Tiny island, empty background, default UI, incoherent assets |
| **Agency & design** | New players understand goals, make decisions, observe consequences and want to explore again | Debug controls, trivial choices, idle observation, scripted fake feedback |
| **Systems integrity** | Scenario-driven state changes, deterministic replay hashes, safe save/load and branch isolation | Rendering changes treated as state, data corruption, fabricated metrics |
| **KMP engineering** | Actual shared Kotlin behavior and fixtures on verified targets; readable idiomatic code | Shared UI shell with duplicated platform gameplay, unsupported API claims |
| **Desirability** | Independent playtest observations, credible retention/replay signals and later market feedback | "Would buy" asserted by the agent without player evidence |

**Experiment, don't guess:** For uncertain terrain, camera, rendering, ecology, game balance, UX or storage decisions, record in the commit message or pull request description: hypothesis, baseline, fixed scenario/device, one deliberate change, result, **keep/revert** decision, and next question. Use representative evidence, not fabricated benchmark numbers. A metric alone cannot substitute for human artistic or gameplay judgment.

**Reviews should be demanding, not circular:** If a feature repeatedly fails, identify the root bottleneck (bad camera, weak game loop, unsuitable renderer, incorrect world scale, unreliable interaction), challenge the approach, and propose an architectural correction. Do not pile features onto a broken foundation.

## 7. Acceptance, continuity, and safety

- Call a milestone done only with an actual demonstrable player result, applicable builds/tests, screenshots or a live walkthrough, known limitations, and independent review where appropriate. A green compile is necessary but not sufficient.
- The owner accepts each milestone before major new direction begins. Within the requested work, implement, debug and refine autonomously without repeated approvals.
- Git discipline: inspect uncommitted work before editing; use safe branches/worktrees where appropriate; never `reset --hard`, force-push, delete branches/files, wipe saves, or overwrite user changes without explicit authorization. Do not commit secrets.
- For file/repository operations or tools not available in the environment, accurately report the blocker and make useful independent progress. Never claim work continued after a session ends; continuity is achieved by committed code, descriptive commit messages and the handoff report.
- The code is licensed under Apache-2.0 (`LICENSE`); third-party assets keep their own licences (`docs/ASSETS.md`). Do not assume every downloaded asset can be freely redistributed.

## 8. Required agent handoff

At the end of any session, report:

```text
STATUS: COMPLETE | PARTIAL | BLOCKED
PLAYER-VISIBLE CHANGE: what is really playable and why it matters
VISUAL EVIDENCE: real screenshot/video path, target, resolution, or NOT CAPTURED
CODE CHANGED: paths/components and behavior
BUILDS & TESTS: exact commands + PASS / FAIL / BLOCKED / NOT RUN
SIMULATION / SAVE / BRANCH: proof, fixtures and failures
PERFORMANCE: hardware, metric and result, or NOT MEASURED
PLAYTEST: actual observations, or NOT TESTED
DECISIONS / EXPERIMENTS: what changed and why
KNOWN GAPS: concrete remaining shortcomings
NEXT ACTION: precise starting action for a new session
OWNER APPROVAL: AWAITING | ACCEPTED
```

## 9. Immediate directive for the current repository

BranchWorld is a freeform living-world sandbox (see `PRODUCT.md`). Its foundations already work on Android, iOS, Desktop and the web (see `docs/ARCHITECTURE.md`): preserve them, and keep earlier rule sets replaying so existing saves stay intact. The essential experience is that a player creates a world, places rabbits and wolves, and watches them behave and interact without further commands. Do not confuse new concept images with actual render output.

**Start/resume instruction:** "Read `AGENTS.md`, `PRODUCT.md` and `DESIGN.md`, inspect the real code and Git history, and autonomously implement, playtest and refine the requested work to the documented player/art/engineering bar. Give the handoff report. Stop for the owner's acceptance before major new direction."
