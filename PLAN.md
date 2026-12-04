# BranchWorld — Vision & Master Plan

**Tagline:** *Create a world. Fill it with life. Watch what it becomes.*

**Purpose:** This file defines **WHAT** BranchWorld must become, what players should experience, the major delivery outcomes, concrete acceptance gates, and the persistent progress record. `AGENTS.md` defines **HOW** autonomous agents work.

**Development philosophy:** **Maximum quality and originality. No invented development schedule, no artificial feature ceiling, and no contest-only shortcut.** Pursue a standout premium game, integrate it steadily, and refuse shallow or visually weak results. This is ambition with real engineering evidence, not a promise that every idea can be built immediately.

**Context:** The Kotlin Multiplatform Contest remains a key standard of excellence (novelty 40%, genuine KMP utilization/shared Kotlin 40%, coding conventions 20%). The competition has its own external submission requirements; **this product plan does not use a deadline to cap the game's ambitions.** Verify contest-specific information from https://kotlinconf.com/contest-rules/ when relevant.

**Implementation honesty:** Only real code, executed tests and authentic captures count as evidence. Audit the repository before changing a system or marking a milestone complete.

---

## 1. The game we are building

### High concept

**BranchWorld is a premium, single-player, visually captivating, three-dimensional living-world sandbox.** Players create small 3D worlds, set down animals, plants and (later) structures by hand, and watch them live: rabbits graze and dig warrens, wolves form packs and hunt, deer keep together, populations boom and crash, fire sweeps through dry woods and grass returns. The player can step in at any moment, or rewind and try the same world another way.

The player is not a manager of numbers or a follower of objectives. They are a curious experimenter: **"What happens if I put wolves here? What if there were more trees? What if I take the wolves away?"**

The signature is **experimentation with alternate histories**: the same world, run twice from one moment with one change, compared side by side. The same rules generate every outcome. The game never replaces real consequences with fictional charts, scripted events or cosmetic effects.

### Premium promise

A player should want to launch BranchWorld because:

1. **The world is breathtaking.** At a glance it resembles a carefully art-directed living toy diorama, not a debugging viewport.
2. **Life is worth caring about.** A named rabbit escaping into its warren, a pack howling at dusk, a family of pups: changes are local, individual and visible.
3. **Their hand matters.** Three wolves set down beside a warren change everything: rabbits learn to stay near cover, the pack grows, then hunger comes. Consequences emerge from systems, not scripts.
4. **Time is expressive.** Pause, speed up, rewind and compare without erasing earlier histories.
5. **Every world tells a different story.** Procedural islands, weather, fire and the creatures' own decisions make each world unfold differently, yet understandably.
6. **There is always something to try.** A growing palette of species, plants, landforms and weather, named worlds the player keeps, and discoveries the world itself records give endless reasons to return.

### What it is NOT

- A screensaver with a small floating island and a collection of counters.
- A tech demo whose controls are raw ticks and diagnostics.
- A menu-heavy idle simulator where the world is merely decorative.
- A random generator with no coherent ecological consequences.
- A mission game: no objectives, requests or guided steps stand between the player and their world. (The one exception is the optional first-world tour: offered once, skippable at any moment, it teaches the hand's verbs and never acts on the world.)
- A scripted experience where outcomes claim to be simulated but are predetermined.
- A clone of an existing ecology, god or sandbox game.

### Inspiration without imitation

Study why these experiences work: [Tiny Glade](https://store.steampowered.com/app/2198150/Tiny_Glade/) for scene intimacy and satisfying craft; [Terra Nil](https://store.steampowered.com/app/1593030/Terra_Nil/) for legible environmental transformation; [Equilinox](https://store.steampowered.com/app/853550/Equilinox/) for calm ecosystem building. Borrow *design lessons*, never specific art, interfaces, mechanics, marketing or identities. **BranchWorld's differentiator is autonomous life the player places directly, and alternate histories of the same world compared in place.**

**Lessons we act on (studio research, 2026-11-30; sources read that day, secondary coverage noted as such):**

- **Change must be visible on the ground.** Terra Nil (Free Lives, GDC 2023 "Developing Terra Nil") rewards the player by showing land transform; coverage reports animals returning made the payoff feel real. → Forage, grazing, recovery and loss belong in the 3D world, not only in numbers.
- **Feel is the work in a goal-free toy.** Tiny Glade's developers (80.lv interview, via secondary coverage) name satisfying interaction as one of their hardest problems, and playtests drove their features. Reviewers place it beside Townscaper as a toy whose toolset is slim. → Placement, drop-in, sound and camera must feel tactile; depth comes from the world, not from piling on tools.
- **Players write the story from relationships and health.** Tynan Sylvester (RimWorld; *Designing Games*, via Stanford GDT and Rock Paper Shotgun) calls apophenia, players perceiving intent where there is none, the key to simulation games, concentrated in health and relationships. → Named animals, kin, packs and their thoughts are the story engine; surface them at the moment they happen.
- **Creatures that exist for their own sake.** Rain World's ecosystem (Game Developer and Unity features) gives each creature relationship tables and modular behaviour that surprised its own developers. → Deer and foxes need real roles so every species changes outcomes.
- **Calm freedom sells; opacity does not.** WorldBox (Steam: Overwhelmingly Positive, ~26,000 reviews) is praised for unconstrained experiments and civilisations rising and falling on their own; Equilinox is 93% positive (~2,500 reviews) at $9.99; Ecosystem, an evolution sandbox, sits at Mostly Positive. → A calm sandbox is commercially viable, but players must always be able to see *why* something happened.

---

## 2. The player loop

**Create → Populate → Observe → Experiment → Discover.**

| Beat | Player experience | Required in-game manifestation |
|---|---|---|
| **Create** | Make a world of their own | Pick an island shape or seed, Empty land or Wild, name it; it gets its own save |
| **Populate** | Set life down by hand | A palette of animals and plants; tap or click the 3D world; a ghost shows where and whether it can go; things drop in at once |
| **Observe** | Watch life go its own way | Readable behaviour (grazing, alarm, flight, stalking, pack hunts, howling, digging, courting), a creature card that says what an animal is doing and why, time controls from pause to 8× |
| **Experiment** | Change something and see what follows | Lift animals out, add more, plant trees; rewind to any moment and start another history beside the first; compare them |
| **Discover** | Notice what the world did | A truthful chronicle of moments (first kill, pack formed, escaped, starved, boom, crash, first litter) with causes, populations over time |

**Principle:** The player never has to do anything. A world left alone keeps living; every change the player makes is a question the world answers through its own rules.

### The player's hand — direct placement, autonomous life

The player has direct, cell-level verbs: **set down** rabbits, wolves, deer and foxes; **plant** young pines and grass; **lift out** an animal or a planting; **look** at and follow any creature. Animals are placed, never steered: once set down they decide everything themselves. Later tools add terrain shaping, water, structures, weather and more species, always as shared, tick-indexed commands that replay exactly.

### Depth without tedious micromanagement

Players decide **what lives where**, not where an animal walks. They can set down, lift out, inspect and follow a creature, but wild animals always make their own decisions. The most interesting setups have delayed, interpretable ripple effects.

### Failure and recovery

Worlds are allowed to struggle, collapse, recover and change. A species dying out is a story and a new question, not a failure screen. The player keeps every earlier history and may branch again.

---

## 3. A distinctive art and presentation system

### World composition

The opening is a **hero image generated by the actual game renderer**: the live island fills the screen behind a small title shelf. Most of the play viewport is occupied by layered, readable landscape with creatures large enough to read; the camera moves smoothly between survey views, close creature tracking and framing a selected animal.

- Treat world scale, zoom, focal length, terrain composition and viewport layout as first-class art problems; the 3D world should occupy roughly **two-thirds or more** of the usable frame in the standard hero shot.
- Keep diagnostics and tick counters behind the developer setting. Normal play shows the world's name, time, population pegs, the dock and contextual inspection.
- Use close creature moments to create empathy: a creature card, follow camera and readable animation.
- Animate **the world itself**: grass, trees, water, weather, fire, animal gait and behaviour, the placement ghost and drop-in.

### Art language

- **Visual language:** a cosy handmade miniature (DESIGN.md → World Art): soft rounded forms, strong silhouettes, matte clay materials, lush vegetation variation, gentle wrapped daylight, soft aqua water, readable atmospheric perspective. Original, cohesive and never photorealistic.
- **Palette:** vivid but controlled; lighting and weather alter tone without losing readability.
- **Camera:** graceful orbit, pan, zoom, tap-to-select, follow-animal, safe bounds, smooth touch/mouse input and adjustable motion intensity.
- **Assets:** living worlds build every animal, tree, plant and stone in shared Kotlin (`renderer/commonMain`) from one palette, so all platforms draw the same set; downloaded packs remain source material, used only where they meet the target.
- **Sound:** wind, water, birds, wildlife calls, weather and fire, restrained music, and interaction sounds.
- **UI:** the Painted Wooden Toy Set (see `DESIGN.md`): a few chunky wooden pieces over a full-bleed world; no developer-dashboard identity.

### Non-negotiable image-quality test

Capture authentic game screenshots at representative Desktop and Android sizes under: **a sunny day, dusk, rain or fire, a close-up creature, and two histories compared.** Review clarity at thumbnail size and up close. Any phase modifying graphics must keep good framing and avoid popping, clipping, broken shadows, unreadable silhouettes or clutter. A concept illustration is not evidence of in-engine quality.

---

## 4. The first essential experience — rabbits and wolves

**A player creates a world, places rabbits and wolves, and watches them behave and interact without further commands.**

- **Create:** New world → an island (gallery or seed) → *Empty land* → Create. The island opens with grass, pines and water and no animals.
- **Populate:** the palette's Rabbit peg is chosen; a green peg shows where a rabbit can go (madder where it cannot, with the reason). Clicks or taps set rabbits down; they drop in at once, even while paused. Wolf, then a few clicks on the far shore.
- **Observe:** rabbits graze, dig warrens near cover and pair off; when a moving wolf comes within sight they thump, the alarm spreads to neighbours, and they run for warren or thicket, jinking when close. Lone wolves find each other and form a pack with a den, howl at dusk, rest by day and hunt at night: the leader chases while the others cut ahead. Some rabbits escape, some are caught; fed packs raise pups; packs that eat everything starve. Each creature's card says what it is doing ("Chasing Clover with the pack", "Hiding from Fern").
- **Experiment and discover:** speed up to 8×, rewind to the moment the wolves arrived and start a history without them, and read in *What happened* why the rabbits boomed in one and crashed in the other.

**Playable proof:** an independent tester does all of this with normal controls, without diagnostics or a developer's explanation, and the same placements replay to the same world on every target.

---

## 5. World systems and how they connect

BranchWorld's depth comes from **interacting systems** that the player can see and reach into. Never build a subsystem as a disconnected collection of toggles.

```text
Procedural island: terrain, water, soils
                  |
                  v
   Weather, seasons, moisture, fire
                  |
                  v
     Plants: grass, trees, forage, cover, regrowth
                  |
                  v
   Animals: needs, perception, fear, packs, mating, death
                  |
                  v
       Populations, booms and crashes
                  |
                  v
   Chronicle of moments with recorded causes
                  |
                  v
      Alternate histories of the same world

   The player's hand (set down, plant, lift out, later shape) enters at every level as recorded commands.
```

### Authoritative shared Kotlin model

- Seed, rules version, world state, tick index and stable entity IDs.
- `WorldCommand` for every player action, with an explicit tick and ordering (today: place a creature, remove a creature, plant, clear a planting).
- One engine step as the only way state advances; creatures decide from the previous tick's snapshot with counter-based random rolls, so processing order never changes an outcome.
- Island generation for terrain, biomes, water networks and props.
- A chronicle of world events with causes recorded only where the rules actually know them.
- Read-only render projections (creature poses with thoughts and pace, life census, packs, warrens, fire) for the UI and renderer.
- Timeline branches, snapshots and replay; a versioned save schema behind Android and Desktop storage adapters.

**Hard invariant:** simulation rules never depend on Kool scene nodes, Compose recomposition timing, wall-clock time or device scheduling. Do not call anything deterministic unless cross-target replay fixtures agree.

### Deterministic simulation is a feature

The same seed, rules, command sequence and tick recreate the same state and canonical hash. That makes histories comparable and shareable, saves portable and troubleshooting possible.

### Scalable world representation

Design spatial queries, instanced vegetation, animation budgets, camera-based level of detail and culling carefully, and size population caps against measured step costs on named devices. Never let frame rate change authoritative outcomes.

---

## 6. Development phases (outcome-driven, not timeboxed)

Phases are milestones with **observable player value**. Tests, art, camera, input, sound, saves and performance work continue across every phase. A verified playable build stays playable as systems grow.

### Foundations already built (Phases 01–09)

These work today and are the base for every later phase:

- **Rendering:** Kool on Android (GLES under Compose) and Desktop (Vulkan delivered to Compose), full-bleed islands with water, lighting, weather, day and night, instanced pines, creature models with animation, and fire, smoke and regrowth.
- **Islands:** procedural watershed islands from a seed (terrain, drainage, lakes, soils, biomes, props) and three named gallery islands: The Fading Grove, Cairnwater and Heron Reach.
- **Rules and determinism:** fixed-tick shared-Kotlin rules with versioned rule sets, canonical-bytes hashing, and replay fixtures that agree on JVM, Android and iOS.
- **Ecology:** forage and regrowth driven by soil moisture, seasons and rain, wildfire with wind, curing and succession, and named wildlife with needs and perception.
- **Time:** timeline branching, rewind and comparison, a chronicle with "Why?" cause chains, bookmarks, and BW1 share codes that rebuild every history.
- **Saves:** per-world atomic slots, a player profile, save integrity checks and safe handling of unreadable or newer saves.
- **Interface:** the Painted Wooden Toy Set (`DESIGN.md`), settings for sound, Reduce Motion and text size, and photo mode.
- **Tooling:** Desktop GPU capture harness, Compose UI tests, Android instrumentation tests and gated simulation probes.

### PHASE 10 — Living Sandbox: Create, Populate, Observe

**Player milestone:** A player creates a world, sets down rabbits and wolves by touching the 3D island, and watches them behave and interact on their own.

**Build:** Rules v12 living worlds (empty or wild start), direct placement commands for animals and plants with reasons when refused, wolves with packs, dens, howling and cooperative hunts, rabbits with sight, alarm thumps, warrens, sexes and litters, 8-direction movement with stamina, emergent chronicle moments with causes, readable creature thoughts, 3D picking on Desktop and Android, a placement ghost, selection, a living HUD with time controls up to 8×, and named world slots.

**Gate:** On Desktop and Android, a player with no coaching creates a world, places rabbits and wolves and sees chases, escapes, packs and litters emerge; the same placements replay to identical hashes on JVM, Android and iOS; earlier saves keep their exact bytes; performance stays within budget at the population caps.

### PHASE 11 — Believable Ecosystems

**Player milestone:** Every world grows into a web the player can read: more species and plants, seasons and weather that matter, succession, food chains that rebalance after a change.

**Gate:** Long soaks show varied, interpretable outcomes rather than a single equilibrium or certain extinction; predation, not caps, regulates prey; each species' role is visible in play.

### PHASE 12 — Creation Tools

**Player milestone:** The player shapes the land itself: raise and lower ground, dig ponds and streams, plant forests, place dens, fences, burrows and structures, and set weather.

**Gate:** Edited terrain is part of deterministic state and saves; animals and water respond to it; tools are touch- and mouse-friendly with clear previews.

### PHASE 13 — Experiment & Discovery

**Player milestone:** Comparing worlds becomes the joy of the game: side-by-side histories of placements, population graphs over time, a field journal of discoveries the world actually produced, and shareable experiments.

**Gate:** Players can answer their own "what if" questions without developer help, and the answers are true to the simulation.

### PHASE 14 — Masterpiece-Level Craft, QA & Publication

**Player milestone:** The whole experience feels intentionally designed, stable, immersive and recommendable.

**Build:** Cohesive art and sound across every scene, animation, lighting state and interaction; polish of the opening, camera, world feedback and time transitions; balance from real playtests; accessibility, input parity, localization-ready text, save repair and migration, clean installs, reliable recovery, performance profiles and platform-native behaviour; README, authentic screenshots and footage, release builds and contest materials if applicable. Evaluate further platforms (an iOS 3D renderer, Web) from actual renderer support.

**Gate:** Independent testers learn, play and return to the sandbox without developer coaching; recorded feedback supports improvements. Android and Desktop run the same shared-Kotlin gameplay; no known save-corruption or branch-contamination defects remain; performance is measured on named devices; screenshots and footage are authentic.

---

## 7. The competition advantage (without a date-driven scope ceiling)

The official Kotlin Multiplatform Contest judging criteria are **creativity/novelty 40%, KMP use/shared Kotlin 40%, Kotlin conventions 20%**. Optimize the *substance* of the project for these criteria while still aiming at a remarkable commercial-quality game.

| Contest dimension | BranchWorld's convincing proof |
|---|---|
| **Creativity / novelty** | A living 3D world the player fills by hand, where autonomous creatures write their own stories, and alternate histories of the same world compared in place |
| **Meaningful KMP engineering** | Shared deterministic simulation, worldgen, creature behaviour, placement commands, snapshots and replay, save schemas, chronicle and test fixtures, identical on Android, Desktop and iOS |
| **Idiomatic Kotlin craft** | Clear domain APIs, Kotlin conventions, focused modules, reproducible tests, safe state transitions, appropriate Flow/coroutines, portable models and honest documentation |

The most persuasive technical presentation is a **single real demonstration**: the same island, the same placements and tick count producing the same world and hash on every platform, shown alongside the creatures living it out.

External contest requirements (eligibility, repository licence, README, essay and entry mechanism) must be checked if a submission is made. Do not imply that the competition has no closing date; this plan simply avoids using that date to constrain the game.

---

## 8. Cross-phase acceptance and research program

### Five proofs of excellence

| Proof | Verify by | Disqualifying weakness |
|---|---|---|
| **First-frame beauty** | Authentic captures on target screen sizes, compared to curated art-quality references | Empty UI, tiny world, asset pile without lighting or material cohesion |
| **Delightful interaction** | Live mouse and touch walkthroughs; placement feedback latency and clarity | Debug actions, confusing targeting, no immediate response |
| **Real emergent consequence** | Fixed-seed scenario tests of placements → behaviour → populations → visible outcomes | Scripted outcomes, untraceable numbers, one dominant result |
| **Trustworthy alternate histories** | Exact command replay, branch isolation and save/restart tests | A parent history changing after a fork, mismatched state, nonrepeatable scenarios |
| **Player desire to return** | Independent play sessions, recorded confusion and delight, voluntary replay, later market research | Fun or sellability declared without evidence |

### Design experiments

- **Camera & composition:** orbit centres, field of view, creature scale and framing, judged on authentic side-by-side captures.
- **Art direction:** lighting, palette, fog, materials and vegetation density for beauty and readability.
- **Ecology & balance:** same-seed placement scenarios over long soaks; compare cycles, extinctions, carrying capacity and whether players can explain what happened.
- **Comparison UI:** spatial overlays, synchronized views and quick switching; can first-time players tell what changed and why?
- **Performance:** frame-time distributions, simulation step cost at the caps, memory and load time on named devices.
- **Desirability:** blind playtest observation, voluntary replay, and later informed willingness-to-pay research. None are assumed successful beforehand.

Log experiments in the ledger near the end of this file. Keep or revert based on evidence; do not declare visual quality through FPS alone.

### Performance and platform truth

Aim for smooth interaction on a nominated Desktop machine and representative Android devices (about 60 FPS on Desktop and 30+ on Android are provisional goals, not facts). Size population caps from measured step costs. Scale visual settings without altering deterministic simulation.

### Source asset inventory (verify in repository)

KayKit Forest Nature, KayKit Medieval Hexagon, KayKit Adventurers, KayKit Character Animations, Kenney Nature Kit, Kenney Cube Pets, Kenney Interface Sounds and Vuena Pets live under `assets/`. Import only models, textures and clips verified for runtime use on Android and Desktop.

---

## 9. Starting or resuming a session

> Read `AGENTS.md` and `PLAN.md` entirely. Inspect the actual BranchWorld repository, Git status, installed Skills and builds. Resume the active phase from the progress record below. Build real gameplay and visuals, capture real screenshots, test every KMP target, and iterate until the phase's player, visual and engineering gates are met. Keep `PLAN.md` current for seamless continuation and request approval before moving to the next phase.

---

## 10. Persistent progress record (AI-agent maintained)

Keep this section accurate and concise. Record what actually ran, with PASS / FAIL / BLOCKED / NOT RUN.

### Current State

**The Forking Isle brand (2026-12-04):** BranchWorld now has one shared Kotlin logo with generated launcher, launch, package and web artwork. The live title sign, opening finale and loading surfaces use it. The four target builds and shared rules checks passed. See Latest Handoff → Brand identity for the captures and remaining host-specific checks.

**Steady paths, rules v16 (2026-12-04, owner bug report, complete, branch `main`, not committed):** animals by rivers, cover and thin grass no longer step back and forth between two cells. Back-and-forth moves fell 99% (E-L7), and rabbits on two gallery islands no longer crash over 12,000 ticks. New worlds and the title showcase use v16 (save schema 14). Earlier worlds keep their rules and replay byte for byte. See Latest Handoff → Steady paths.

**Opening film (2026-12-04, owner brief, complete, branch `main`, not committed):** a new player now opens on a 22-second film shot in the real 3D world: dawn over the sea, down the river to the island's animals, up to a survey as the line forks, then settling exactly onto the title, where "Create your first world" points at New world. Captions are the owner's four beats in cream Fredoka/Nunito. Tap, Space, Enter or → go on; Skip, Escape or back skip; it persists as seen from its last beat or a skip, replays from Settings, and holds still with dissolves under Reduce Motion. The island behind it is a living showcase (seed 271828, pre-lived to a dawn) that is never saved and stays as the title island until the first world. The first-world tour is unchanged and still begins in that world. See Latest Handoff → Opening film.

**Flat island on an endless, curving sea (2026-12-02, owner request, complete, branch `planet`, not committed):** the world no longer ends in a square of flat sea. A first pass bent the whole scene onto a small globe with a zoom-out planet view; the owner found it "too globe", so the island and the water near it now stay exactly flat, like a diorama, and only the open sea past 13 units from the centre curves gently (radius 150) down to a soft horizon. A shared sky and air (zenith, sun glow, dusk, rain, night) meet the far sea in a soft line; the sea is a round disc past every horizon, with a far ring of ten scenery islands; coastal sea cells are drawn finer over a smooth floor, so foam traces curves. Zoom limits are as before (no planet view). The air was then thinned at the owner's request ("reduce the fog", E-G8): the island and far islands keep their colours, and the sea melts into the sky at the horizon. Since E-G9 that horizon mist lies on the water for every surface, so far islands stand in their sea instead of floating over a pale band. Title and gameplay both use it, on Kool (Desktop, Android, web) and Metal (iOS). Picking is unchanged and flat. Simulation, saves and replay hashes are untouched. See Latest Handoff → Flat island, curving sea.

**Engagement slice 1: Tales, skip-ahead and seeded names (2026-12-02, owner request, complete, branch `feature/tales`, not committed):** after an engagement research pass (diagnosis: every world ends the same way, animals are interchangeable, the chronicle reads as counters, and players wait through empty stretches), the owner chose this presentation-only first slice. **Tales** sift the live chronicle and animal milestones into short stories (nine kinds, two wordings each), shown first on moment cards and in a Tales section of What happened with Show me and Why?. **Watch until something happens** (⏭ peg) runs at 8× until a new tale or a world-changing event, then drops to 1× and frames the animal involved, or stops after two quiet days. Each world gets its own seeded cast of animal names and seeded islands get generated names. No rule, save or replay hash changed. Verified on Desktop and the phone-size harness; Android builds; iOS and web compile but were NOT CAPTURED. See Latest Handoff → Engagement slice 1.

**Gentler climate, rules v15 (2026-12-02, owner request, complete, branch `cozy-art`, not committed):** new worlds rain about 16% of the time (about one shower a day) instead of 50%; showers soak in harder and the dry season drains the land half as fast, so rivers and meadows stay nearly as full. Existing worlds keep rules v12–v14 and their weather, bytes and replay hashes. Save schema 13; share codes accept rules 15. See Latest Handoff → Gentler climate.

**Cosy miniature art pass (2026-12-02, owner request, complete for living worlds, branch `cozy-art`, not committed):** every animal, tree, plant, stone, burrow, the ground, the water and the light were redrawn in one original handmade-miniature style (DESIGN.md → World Art). Animals are shared Kotlin rigs of rounded parts with shared animation (breathing, blinking, ear and tail flicks, trot or hop, gallop, lying, curled sleep, sitting up, howling, digging, courting); trees are rounded conifers and puffy crowns; one matte clay light shades everything on Kool and Metal alike. No rule, save or replay hash changed. Verified on Desktop (captures, frame timing) and the Pixel 9 AVD; the iOS app and Metal shaders build but iOS was NOT CAPTURED; the web build compiles but was NOT CAPTURED. Legacy story villages and villagers (developer-only) keep their KayKit models and PBR light. See Latest Handoff → Cosy miniature art pass.

**Kotlin conventions refactor (2026-12-01, owner request, complete, branch `kotlin-conventions`, not committed):** all Kotlin follows the official coding conventions, enforced by `./gradlew lintKotlin` (ktlint 1.8 `intellij_idea` style at 120 columns with Compose rules 0.6.10, and Detekt 2.0.0-alpha.7). It reports zero findings and uses no baseline. CI runs the same check (`quality.yml`, and before deploy in `web.yml`). Player-visible behaviour, saves and replay hashes are unchanged. See Latest Handoff → Kotlin conventions.

**Grass and coats fix (2026-12-01, owner request, not committed):** the Grass tool now shows grass. The simulation always sowed a grass patch, but both renderers drew every planted patch as a tree; one shared rule (`drawnAsSapling`, `forageTufts`) now draws sown grass as a clump of tufts that grows. The comparison's "saplings" count no longer counts grass. Rabbits are light cream, wolves dark charcoal, deer a warm chestnut brown and foxes bright golden orange, from one palette (`CreatureCoat`) that Kool and Metal share. Verified with real captures on Desktop and the Pixel 9 AVD. The iOS app builds, but its colours were NOT CAPTURED. See Latest Handoff → Grass and coats.

**Active phase:** 10 — Living Sandbox: Create, Populate, Observe. Built and verified on Desktop and Android; awaiting human acceptance. Not committed. See Latest Handoff.

**Web (2026-11-23, player request):** BranchWorld also runs in the browser (`webApp`, Kotlin/JS + Kool WebGL 2), verified in Chrome on an Apple M4 at desktop and phone sizes, with `.github/workflows/web.yml` written to publish it to GitHub Pages. This pulls the Phase 14 "evaluate Web" item forward; it does not change Phase 10's scope or acceptance. Committed as `5a90d4a`. See Latest Handoff → Web.

**Architecture refactor (2026-11-23, player request, in progress):** SOLID and layered-architecture clean-up in six reviewed stages; all six stages are done and verified, nothing committed. Player-visible behaviour, saves and replay hashes are unchanged. See Latest Handoff → Architecture refactor.

**iOS (2026-11-23, player request):** the iOS app now draws the live 3D world with RealityKit, driven entirely by the shared Kotlin renderer code. It keeps saves in Application Support, plays the soundscape and cues, and saves photos to the photo library. Menu pages no longer clip under the status bar or home indicator (iOS and Android). Verified on the iPhone 18 Pro simulator (iOS 27.2); not run on a device. Not committed. See Latest Handoff → iOS.

**Music (2026-11-23, player request):** background music on all four platforms: a calm piece now and then from Tom Feldmann's Free Wild Music Pack (CC BY 4.0), with minutes of the island's own sound between pieces and silence in rain, storms and fire, under a new Music switch, with the credit in Settings → Credits. Plains2 and Village3 (day) and MysticalForest1 (twilight) are in the game: 120 s each, 112 kbps MP3 (1.7 MB), two-pass loudness at −20.3 to −20.4 LUFS with true peaks of −2.6 dB or lower. Rebalanced after the owner found the music hard to hear: the soundscape has a master level of 0.75, the rain layer sits 4.4 dB lower, music plays at 0.8, and the island ducks to 0.6 while a piece plays. Surf and rain were then lowered again (×0.6 each) at the owner's request. Measured from the real files at game volumes: daytime music −21.3 LUFS against the ducked island at −35.5 (it was −25.3 against −24.4); the island between pieces −31.1 (was −27.7); rain −26.9 (was −22.9); storm −25.1. The real pieces started on Desktop, the web build, the iOS simulator and the Android emulator (logs). Not heard by a person. The owner still needs to rate the pack on itch.io (its condition of use). Not committed.

**Bigger island and archipelago (2026-11-26, player request):** new living worlds are twice as wide and long (4× the land) through **world generator 3** (a 128-cell grid) and **rules v13**, with up to six drinking banks and population limits sized for the larger land. A decorative archipelago of islets (wooded humps, sea stacks, sandbars) sits in the sea around every island; it is scenery only. Existing worlds keep their 64-cell island, bytes and replay hashes. Desktop verified with real captures; not committed (branch `bigger-island`). See Latest Handoff → Bigger island.

**First-world tour (2026-11-30, owner request):** a new player's first world offers a short tour over the live island (welcome → look around → set down two rabbits → meet one → its own mind → plant cover → a wolf and faster time → watch → What happened → rewind → another history → "The world is yours"). Each step advances when the activity occurs or the player clicks **Next** (2026-12-02). **Skip tour** exits the guide. The tour never acts on the world. Spotlights light the piece to use, notes speak mouse or touch, and hints appear after 15 s without progress. Progress is stored in the player profile. Settings can replay the tour. See Latest Handoff → Manual tour progress and First-world tour.

**Studio pass (2026-11-30, owner request, in progress):** a studio-style research, critique and improvement pass across Phases 11–13, planned by long-term product value (the owner chose to ignore the Dec 7 contest deadline). Audit verdict: the simulation is deeper than what a player can see. The island read as pale concrete, species blurred together, and alternate histories were shown as a debug tool. Landed so far:
- **Art:** heath uplands, rock cliffs, rounded shores, boulders, a lower sun and haze moved out to real distance.
- **Readable species:** coats and sizes.
- **Two histories:** a population graph per history by deterministic replay, the shorter history living on to meet the other, ghosts of animals that live only in the other history, and the plain words "history" and "start another history here".
- **Moment cards** with Watch.
- **Rules v14, the living land,** for new worlds: litters follow food, grazed-out ground wears visibly, and caps no longer set the numbers. Predators leave scarce prey alone, rabbits graze while deer browse, hungry wolves follow prey, packs hunt only when rested, and wolf litters follow prey. Over 39 surveyed worlds, a Wild start keeps rabbits, deer and foxes together for 10 days 92% of the time; wolves set down usually die out within 20 days (E-L6 survey).

- **Finishing pass (2026-12-01, owner accepted the previous changes and asked for every open item):** wolves that can live (hungry packs hunt by day and re-read the scent; 35% of set-down wolves alive at day 20, was 20–23%), an exact 15–45% faster step, behaviour signs over animals, species ghosts, dark chestnut deer, grass density that follows grazing, balanced animal cues, a two-row phone dock, developer options behind seven taps, one development log, the renderer's words from resources, **Watch** mode and a **Field journal**.

Desktop verified with captures; Android art seen on the Pixel 9 AVD. Not committed. See Latest Handoff → Finishing pass and Studio pass.

**Verified foundations:** see §6. Living worlds use **rules v12** and **save schema 10** (new worlds: **rules v13**, **save schema 11**, world generator 3), adding `life` sections to the state and to each creature only when present, so earlier saves keep their exact bytes and replay hashes. Each world has its own slot (`worlds/world-<n>.json`) beside the player profile.

**Player experience:**
- **Title:** the live island fills the screen. A beech sign reads *Create a world. Fill it with life. Watch what it becomes.* The shelf offers Continue (the last world, by name and day), **New world**, **My worlds** and Settings.
- **New world:** pick The Fading Grove, Cairnwater or Heron Reach terrain, or type or roll a seed; choose *Empty land* or *Wild* (8 rabbits, 4 deer, 2 foxes, no wolves); name it; Create.
- **In the world:** a name board shows the day and population pegs. The dock has Pause/Play and 1×/2×/4×/8×; a palette of wooden pegs (Look, Rabbit, Wolf, Deer, Fox, Tree, Grass, Lift out); What happened; Timeline; Menu. Hovering or touching the island shows a peg ghost (green where the tool can act, madder where it cannot, with the reason in words). A click or tap sets the animal or plant down; while paused, the world takes one tick so it appears at once, dropping in. Look selects a creature and opens its card: name, sex, age, what it is doing and why, food/water/energy/stamina, pack, kills and litters, Follow and Lift out.
- **Life:** rabbits graze (taking water from grass), dig warrens, pair off and raise litters. They see moving predators, thump an alarm that neighbours hear, run for warren or thicket and jink when a hunter is close; desperate hunger or thirst eventually outweighs fear. Lone wolves seek each other and form packs with a den, rest by day, howl at dusk and patrol at night; the leader chases while the others cut ahead; packs share kills, catch deer only together, raise pups as a breeding pair, range wider when hungry and starve when prey is gone. Foxes hunt alone and avoid wolves; deer keep near each other and run. Fire, lightning, rain and regrowth run in the same world.
- **What happened:** the chronicle records hunts, packs forming, escapes, starvation, booms, crashes, first litters and the player's own acts, and "Why?" follows recorded causes.
- **Developer only:** content from earlier rule sets stays in the code so existing saves open; it is reachable only through developer options that appear after seven taps on the Settings footnote.

### Phase Ledger

| Phase | Engineering status | Player / visual quality | Evidence | Human acceptance |
|---|---|---|---|---|
| 01–09 | COMPLETE | Foundations listed in §6 | Git history up to `573fc23` | — |
| 10 | COMPLETE | Living sandbox: create, place rabbits and wolves by touch or click, watch hunts, packs, warrens and litters; captured on Desktop and Pixel 9 | `LifeRulesTest`, `GroundPickingTest`, `DesktopLivingSandboxUiTest`, `LivingSandboxDeviceTest`, `build/verification/living-sandbox-10` | PENDING |
| 11 | IN PROGRESS (studio pass) | Rules v14: food-set litters, worn ground, fox–rabbit cycles, no species at its limit in E-L6 | `LivingLandRulesTest`, E-L6, `studio-art/wear-1` | — |
| 12 | NOT STARTED | — | — | — |
| 13 | GROUNDWORK (engagement slice 1) | Tales, skip-ahead and seeded names; comparison not yet extended | `TaleSifterTest`, `SkipAheadTest`, E-T1, E-T2, `studio-art/tales-*` | — |
| 14 | NOT VERIFIED | — | Independent gate review pending | PENDING |

### Decision Log

| Decision | Rationale | Status |
| Maximize premium game quality; do not run a deadline-compressed product lane | Explicit player direction; existing screenshots are well below target quality | Product direction accepted; implementation pending |
| Two root planning files only: AGENTS.md (how) and PLAN.md (what) | One source of truth survives context resets | In force |
| Kool renders behind a renderer adapter; Android GLES under Compose, Desktop Vulkan delivered to Compose | Proven on both targets; no engine types in authoritative state | In force |
| Authoritative state advances only in shared Kotlin at fixed ticks with versioned rules | Same seed, rules and commands give the same world on every target | Verified by replay-hash fixtures on JVM, Android and iOS |
| A new rule set adds optional state sections encoded only when present | Older saves keep their exact bytes and replay hashes | Rules v12 follows it; every earlier pin is unchanged |
| Canonical-bytes FNV hash of the whole state, including fire and chronicle | Replay checks must catch any divergence | In force |
| Each world has its own atomic save slot beside a profile; a slot that fails to load is never overwritten | No silent loss of a player's world | In force |
| **BranchWorld is a freeform living-world sandbox** | Player direction (2026-11-22): Create → Populate → Observe → Experiment → Discover; no scripted outcomes, no objectives | PLAN, AGENTS, PRODUCT, DESIGN and README describe only this direction |
| Content from earlier rule sets stays in code but out of play | Player choice: existing saves must keep opening and nothing may break | Title offers Continue / New world / My worlds / Settings; earlier content is reachable only through a developer switch in Settings |
| New worlds start as *Empty land* or *Wild* | Player choice; the first act is placing animals | Wild seeds 8 rabbits, 4 deer, 2 foxes and no wolves, so wolves stay the player's experiment |
| Rules v12 adds `EcologyState.life` and `Creature.life` (NEVER-encoded) and carries only environment, wildlife, fire, chronicle and life sections | Earlier saves keep their bytes and hashes; a living world runs only living-world rules | Every earlier pin passes unchanged; save schema 10 |
| Placement is four shared commands: PlaceCreature, RemoveCreature, PlacePlant, ClearPlant | All consequences through tick-indexed commands; replay, saves and world codes carry them | Checked again when applied; refusals name a reason (water, unreachable, unsuitable, occupied, burning, species full, island full) |
| Placing while paused advances exactly one tick | Commands apply at the next tick; the player must see the result at once | `WorldClock.step()` |
| Keep the 64×64 cells; move in 8 directions with a stride accumulator | Sub-cell positions would rebase cover, patches, fire and bytes for little visible gain; the grid look came from 4-way staircases | Octile fields (no corner cutting), centi-cell strides, sprint stamina; renderer glides at each creature's own pace |
| Counter-based rolls `lifeRoll(seed, tick, id, purpose)` | Decisions never depend on processing order; a placement in one place cannot reshuffle another animal's dice | Creatures decide from the previous tick's snapshot |
| Wolf body is the Kenney Cube Pets dog with a grey KSL coat | Same rig and art set as the other animals; idle/walk/run/eat verified in the file | `diorama/animal-wolf.glb` |
| v12 caps rabbits 40, deer 14, foxes 8, wolves 12, island 80 | Provisional, under the measured step budget | p95 step 79–291 µs on the M4 JVM (see E-L1) |
| 4× and 8× batch 2 and 4 ticks per published frame | The interface is never asked to redraw faster than 40 Hz | WorldClockTest pins identical states at every speed |
| Screen picking is plain Kotlin on the shared camera | Testable without a GPU; one field of view constant for scene and picks | GroundPickingTest; Desktop clicks and Android taps (touch slop, 350 ms) become taps |
| **Web target is Kotlin/JS (`js { browser() }`), not Wasm** | Kool 0.19.0 publishes only a `js` (IR) web variant; Compose, coroutines and serialization all support it | `webApp` module; `shared` and `renderer` gain `js` targets |
| Browser layering: Kool draws WebGL 2 on a page `<canvas>` beneath a transparent Compose canvas | Compose's `HtmlElementView` puts HTML *over* Compose and swallows input, which would hide the HUD over a full-screen world | `App(viewportUnderneath = true)` drops the shell backdrop; the web host clears Skiko's per-frame white fill with `BlendMode.Clear` |
| Desktop and web share camera input in `renderer/src/skikoMain` (`pointerCameraInput`), with Android-style multi-touch added | One implementation for mouse, keyboard, wheel and touch on both Skiko targets; desktop mouse behaviour unchanged | Wheel notch normalised per platform (`ScrollNotch`: 1 line on JVM, 100 CSS px in browsers) |
| Web saves: IndexedDB per file plus a synchronous localStorage write-ahead journal | Browsers abort in-flight IndexedDB transactions on unload; closing a tab is how players leave | Journal cleared only by the write that made it (token match); reads prefer a pending journal |
| Common tests use `runTest` (`runSimulationTest`) instead of `runBlocking` | `runBlocking` does not exist on Kotlin/JS; the same fixtures now run on JVM, Android host, iOS and JS | 30-minute wall-clock limit for soak fixtures |
| Web dev link runs without the JS IR incremental cache (`kotlin.incremental.js.ir=false`) | 2026-11-30: Android Studio's web run crashed in `CacheUpdater.actualizeCaches` with `IrClassSymbolImpl is already bound … org.w3c.dom.events/EventListener` (Kotlin 2.4.21 bug when reloading dirty files); dependencies were clean (one `kotlin-dom-api-compat`) | `gradle.properties`; re-enable after a Kotlin fix |
| **The deterministic rules live in their own `:simulation` module** (core, terrain, ecology, command, engine, timeline, save, projection, runtime) | The compiler now keeps Compose and platform code out of the rules; four package cycles removed | Package moves do not change saves: JSON uses property names and explicit `@SerialName`s; hashes use explicit codes |
| **`:shared` is layered ui → data → domain → platform**; hosts pass one `AppServices` (WorldViewport, WorldSoundPlayer, PhotoSaver, WorldSaveStore) | Replaces 11 loose lambdas in `App()`; each host implements small ports and reuses the shared save layout (`KeyedWorldSaveStore` over `BlobStorage`) | Existing desktop and IndexedDB saves verified to open unchanged |
| **An open world is one `WorldSessionCore` plus role classes joined by interface delegation** (placement, history navigation, branch comparison, earlier chapters) | Interface segregation without changing any caller; earlier-chapter controls are isolated from living worlds | `IslandLoad.Ready` kept as the composed type |
| **Earlier story mode stays, isolated in `ui/legacy`, `domain/session/ChapterControls` and `ecology/chapters`** | Player decision during the refactor: keep behaviour, remove it from the living-sandbox code paths | Removal remains a separate product decision |
| **iOS draws the world with RealityKit, behind a Swift `WorldStage` driven entirely from Kotlin** | Kool has no iOS/Metal backend (kool issue #1, open since 2020). SceneKit was rejected by the player as deprecated (WWDC25 soft deprecation); Filament's Kotlin wrapper has one maintainer. RealityKit is Apple's current engine but Swift-only, so Swift stays a thin entity/material layer and Kotlin builds every mesh and pose | No USDZ conversion: Kotlin reads the same glTF files (`assets/gltf`) and uploads arrays; the animals are rigid node hierarchies posed by `ClipSampler` |
| **Renderer split: engine-free `commonMain` (camera, picking, input, geometry, lighting, creature motion, glTF), Kool in `koolMain`, RealityKit stage in `iosMain`** | Both engines draw the same shared arrays and motion, so iOS matches the other platforms by construction | Kool's terrain, sea, landscape, water, reeds, pines, fire and echo meshes were fingerprinted before and after the move: bit-identical |
| **RealityKit frames drive the Kotlin session (`StageFrames` from `SceneEvents.Update`)**, not a Compose frame loop | A permanent `withFrameNanos` loop keeps Compose busy and never idle, which hangs UI tests; frames belong to the renderer | Compose only draws the HUD over the `UIKitView` (`interactionMode = null`: every gesture goes through Compose to the shared picking) |
| **iOS sound uses `AVAudioPlayer` in the ambient category; photos ask for add-only library access** | Ambient audio mixes with the player's music and respects the silent switch, as a calm game should; add-only access never reads the library. Layers fade with the shared `AmbienceGlide` | A refused permission is its own result (`PhotoResult.NotAllowed`) with a message pointing to Settings, not "try again" |
| **Music: Tom Feldmann's Free Wild Music Pack (CC BY 4.0), played now and then** | Player request (2026-11-23). Calm piano fits the island; pieces fade in and out rather than loop, so the shared `MusicPolicy` plays one, then leaves 2–5 minutes to the soundscape, and stays silent in rain, storms and fire. Credit in Settings → Credits and docs/ASSETS.md; the pack page's "please rate" condition is the owner's to meet | MP3 is the one format all four engines read; Desktop decodes it with JavaMP3 (MIT). Originals stay local like the other packs; only converted MP3s ship. Presentation only: no rules or saves change |
| **Menu pages scroll the full window height with safe-area insets as padding inside the scroll** | Insets applied outside the scroll clipped content under the iPhone status bar and home indicator | A sky-coloured fade sits behind the status bar on menu pages so scrolled content never collides with the clock |
| **The terrain grid is per map (`TerrainGrid`): 64 cells for world generators 1–2, 128 for world generator 3** | Player request: a 2× wider island as real land. A compile-time `Size` sat under ~80 call sites; indices, regions (always 4×4) and 2×2 fire tiles are now laid out on each map's own grid | Every earlier digest, replay hash, save byte and share code unchanged (all pins pass on JVM and JS) |
| **World generator 3 is the v2 watershed generator at scale k = 2** (positions and radii ×k, slopes ÷k, one finer octave, area thresholds ×k², up to 6 drinking banks) | Keeps the three landscapes and gallery seeds recognisable; at k = 1 every expression is the v2 arithmetic | The v2 digest pin is byte-identical; v3 digests pinned in `LargeLifeRulesTest` |
| **Rules v13 = v12 life on a world-generator-3 island, with `LifeLimits.Large`** (rabbits 80, deer 28, foxes 16, wolves 24, island 160, packs 12, warrens 48, planted 384; wild forage ×3; Wild start 14/7/3) | Distances in cells (sight, territory, searches) stay as v12, because a cell keeps its size. v13 is derived from the terrain key, so no new state field is encoded | Save schema 11; WorldCode accepts worldgen 3 + rules 13; v12 worlds still open as v12 |
| **The archipelago is render-only** (`renderer/geometry/Archipelago.kt`) | Scenery from the seed in shared renderer code, drawn on Kool and RealityKit alike; not in state, saves or rules; picking ignores it | The sea is a multi-resolution flat sheet with shallows round each islet; the island grid's sea floor shelves to open water near its edge |
| **Rules refactors move code verbatim and must keep every pinned replay hash** | `LifeRules` split into ground, placement, prey, predators and everyday needs; v3–v6 animals in `LegacyCreatureRules`; `advance()` hands each rules era its own finish | All 87 simulation fixtures pass on JVM and JS after each move |
| **A first-world tour teaches by doing (owner request, 2026-11-30)** | New players did not know they could turn the camera, set animals down, look at one, or rewind. The shared `TourMachine` advances automatically on facts from the live world and interface. The tour never issues commands, pauses or seeks. | `PlayerProfile.onboarding` stores status, step, slot, step-entry baselines and marks. Players with existing worlds can start it from Settings. |
| **Manual Next in the tour (owner request, 2026-12-02)** | Players can read all ten notes at their own pace. Each click opens the next note and records its baseline. The automatic path still recognises the activities. | Shared state-transition tests and Desktop walkthroughs cover the empty-world route, including the Timeline, and a held click across automatic advancement. |
| **Studio pass is planned by product value, not the contest date (owner, 2026-11-30)** | The owner chose to ignore the Dec 7, 2026 submission deadline. The audit found presentation, not rules, is the bottleneck. | Iterations: art → readable life → two histories → rules v14 ecology → moments and journal → UX polish |
| **The drawn ground is a `DisplayRelief`, not the rules' integer corners** | Integer heights and flat shading made one-step terraces, staircase banks and a sawtooth on cliffs. Shared renderer code applies two small blurs: land corners ease by up to 0.8 step; banks may only sink toward water (up to 2.2 steps, which rounds the shore); beds stay at least a step under the lowest adjacent water; coast corners are exact. Each cell splits along the diagonal joining the closer heights. Mesh, `heightAt`, picking and the water bed all read the same relief | Presentation only: rules, saves and hashes unchanged. `TerrainGeometryTest` checks that picking lands on drawn triangles and that beds stay wet |
| **Terrain paint: heath uplands, rock on steep faces, hollow shading, 85% smooth normals** | The pale upland (0.42 grey under strong light and ACES) read as concrete. It is now olive-ochre heath with heather and moss drifts. Faces steeper than about 30° show banded rock. Hollows darken and crests lighten in the vertex colour | `TerrainGeometry.paintLand` (shared by Kool and RealityKit) |
| **Land haze starts at 9 units (was 5.2) and water haze at 8 (was 4.8)** | On the 2× island the old range mixed up to ~25% dark teal into the whole mid-ground. Kool lit shaders tone-map with ACES (checked in the Kool 0.19 sources), which lifts mid-tones further | The Metal shader matches. The sun is 16% softer and lower (y −1.02) for relief |
| **Species coats in every living world: rabbits pale buff, foxes vivid orange, wolves dark slate; deer tallest** | All four Cube Pets read as similar brown boxes at survey distance | Kool `wildlifeCoat` and Metal `coat()` changed together; sizes rabbit 0.182, fox 0.196, wolf 0.255, deer 0.290 |
| **Population over time is counted by replaying each history, never stored** | A graph must be the world's own numbers. Saves are unchanged. `Timeline.populationStretches` plus `ReplayRequest.samplePopulation` sample every 100 ticks on shared ticks. `PopulationTracer` caches each stretch and extends it incrementally | `PopulationHistoryTest`: replayed counts equal the live world at every sampled tick on both histories |
| **Comparing lets the shorter history live on by itself** | Starting another history *now* froze the first at the fork, so there was no second future to compare: the signature mechanic could not show its point. `Timeline.liveOn`/`adopt` advance a history from its head with no new commands, off the main thread, which is exactly what playing it on would do | `LiveOnTest`: hash equals playing on; snapshots, save and restore hold; the history in play is untouched |
| **The other history's animals appear as glowing figures, only where they differ** | Showing every animal duplicated the living ones. `EchoCreature` lists the other history's animals that this one lacks at that cell (lost, never born, or elsewhere), drawn in shared `EffectsGeometry` by kind | Projection only; works on Kool and RealityKit through the same arrays |
| **Player words: "history" and "start another history here", the first history named "First history", times as "Day 2 · dusk"** | "Branch Main", "Fork here" and "1 percent through the day" read as a debug tool | The stored root name stays "Main" (saves unchanged); the interface shows `BranchSummary.title()` |
| **Moment cards announce notable moments the world produces, with Watch** | Emergent moments were buried in a list, and nothing drew the eye. Cards only appear for new events of the history in play, never in the past or during comparison; at 4× and above only world-changing kinds appear. Shown for 7 s with a 5 s gap; they never pause or change the world | `MomentCard` |
| **Rules v14, the living land: new worlds; v12 and v13 untouched** | The audit and E-L6 showed caps, not life, setting numbers. In v13 Wild worlds, deer and foxes sat at their limits 16–74% of the time, and rabbits died out within 4 days on 2 of 3 islands. v14 is marked by `LifeState.rules = 14` (never written before), so earlier bytes and hashes stay exact | Save schema 12; `WorldCode` accepts worldgen 3 + rules 13–14; new worlds, the title island and `IslandSessionKey.living` use v14; existing atlas entries keep their rules |
| **v14 litters follow food** | A grazing mother raises as many young as the forage within 6 cells, shared among her kind, can feed: full litter at ≥90 per head, one fewer at ≥45, one at ≥20 (deer: none), and one fewer when she is hungry. A vixen counts the rabbits within 12 cells per fox, so berries keep foxes alive but only prey lets them multiply. Wolves were already limited by the hunt | `LifeRules.fedLitter`; E-L6 run 2 |
| **v14 rabbits feed wolves longer** | Three wolves sharing 900 food per rabbit needed about 12 rabbits a day, more than a young warren breeds | `LandPackRabbitMeat` 1700, `LandRabbitMeatWolf` 700 (E-L6 run 4) |
| **v14 grazed-out ground wears** | Below 12% of capacity a patch is worn for a day (1,200 ticks) and regrows at a third of the pace. It is drawn as bare, trodden earth (shared `wornGround()`, Kool and RealityKit), so overgrazing is visible on the island | `ForagePatch.wornUntil` (never written before v14; hashed only from v14); the save validator checks it |
| **v14 limits are a performance ceiling: rabbits 140, deer 40, foxes 20, wolves 28, island 220** | Caps should rarely bind; E-L6 run 2 shows no species reaching its limit | Step cost at these ceilings NOT MEASURED; see E-L6 |
| **v14 predators leave scarce rabbits alone (type-III response)** | E-L6 survey: in fresh Wild worlds with no wolves, three foxes caught ~13 rabbits each world in two days and rabbits died out in 42% of worlds. A v14 fox that is not desperate (food ≥ 300) hunts only where there are ≥ 3 rabbits per fox within 12 cells, otherwise it eats berries; it starts hunting at 480 food (was 640) and a rabbit feeds it 700 (was 420). A lone v14 wolf waits for plentiful rabbits (≥ 2 each) until its food is below 400 | `PredatorBehaviour.hunt`, `rabbitsPlentiful`; `FoxPreyShare`, `FoxDesperate`, `LandFoxHunger`, `LandRabbitMeatFox`, `WolfPreyShare`, `WolfDesperate` |
| **v14 packs switch to deer where rabbits are scarce** | Prey switching (plan 4.4). A pack that is not desperate (average food ≥ 400) takes a deer it can see when there are fewer than 2 rabbits per wolf within 12 cells. Neutral in the 12-world survey; kept because it is the intended behaviour and costs nothing | `LifeRules` pack target choice |
| **v14 rabbits graze, deer browse** | Rabbits stripped the shrubs too, so deer starved in rabbit booms (87 deer starved in 12 wolf-free worlds over 20 days). In v14 rabbits eat meadow only | `EverydayNeeds.edible`; deer alive at day 20 rose from 58–66% to 83–100% (12 worlds) |
| **v14 hungry wolves follow the scent of prey** | Starving wolves died rallying and roaming around a den the prey had left. A v14 pack leader or lone wolf below 450 food heads for the nearest prey it could take within 40 cells | `EverydayNeeds.wolfDay`, `scent`; `ScentHunger`, `ScentReach` |
| **Rejected: v14 pack eats in seniority order; v14 pairs of wolves prefer deer** | Neither improved the 39-seed survey (seniority feeding lowered day-10 coexistence with wolves set down near the start from 64% to 48%) | Reverted (E-L6 survey E2, E3) |
| **v14 packs set out only rested** | The hunt survey showed ~95% of pack hunts ending "tired" within 10 ticks: a pack with an exhausted leader started a hunt, sprinted, dropped it and started again, so it never recovered (a v12 defect, visible as wolves flickering between chasing and idle). From v14 a pack, like a lone hunter, starts only when its leader has ≥ 400 stamina | `LifeRules` pack scan (`HuntStamina`); false starts fell from ~480 to ~20 per 39 worlds. No pinned scenario reaches it, so only the survey covers it |
| **v14 wolf litters follow prey** | Wolves bred past what they could catch (161 born and 220 starved with 3 wolves set down near the start, 39 worlds). A she-wolf counts rabbits plus 4 per deer within 20 cells for each wolf there: ≥ 6 per wolf gives a full litter, ≥ 3 gives one pup, fewer none | `LifeRules.fedLitter`; births 89, starved 135 on the same worlds; survival to day 20 unchanged (20–23%). Pinned by `aPackHuntsRestedAndBreedsByThePreyAround` (3748a93b4de44ecf) |
| **v14 hungry packs hunt by day** | The idle survey (2026-12-01) found hungry packs (average food below 450) mostly asleep at the den by day, or above the 360 daytime threshold. In v14 a pack rests by day only when its average food is at least 450, and sets out by day below 450 | `EverydayNeeds.wolfDay`, `LifeRules` pack scan; E-L6 G1 |
| **v14 packs re-read the scent every 30 ticks** | Packs trailed a cell the prey had left (prey hidden in cover was the largest remaining idle reason). A hungry v14 wolf or pack leader re-reads the scent every `ScentRefresh` = 30 ticks instead of 200 | `EverydayNeeds`; E-L6 G2 |
| **v14 packs follow their grown leader** | Patrol and rally used the first member, the hunt scan the first grown one; a pup listed first would lead the patrol. No change measured on the surveyed worlds; kept as a correctness fix | `EverydayNeeds.wolfDay`; E-L6 G4 |
| **Rejected: v14 packs smell prey hidden in cover within 6 cells** | More catches, but packs set down near the start ate out the deer: wolves alive at day 20 fell from 35% to 23% (near) while rising to 41% (far) | E-L6 G3, reverted |
| **Exact step optimisations (all rules)** | Prey sets are constants; the cells near cover are kept with the cover; each forage patch is scored once; the predators each kind watches for and the animals feeding at each patch are built once per step. Every pin v3–v14 is unchanged | `LifeState.prey`, `LifeGround.nearCover`, `LifeStep.dangerTo/feeding`, `EverydayNeeds.bestPatch`; E-L7 |
| **Developer options behind seven taps** | Players saw a "For developers" section. It now shows only after seven taps on the Settings footnote (or while one of its options is still on); hiding it turns them off. `GameSettings.developer` is an additive field | `MenuScreens.DeveloperUnlock`, `PlayerProfile` |
| **One development log** | `println` timing, hash and sound lines ran in every release. `DevLog` (shared) prints routine lines only in developer mode or a development launch (`-Dbranchworld.dev=true` on desktop); problems always print as one line, with the stack trace only when verbose. Android `Log.i` and web `console.log` sound lines follow the same flag | `platform/DevLog.kt` and every former `println` |
| **The interface words the renderer's messages and history names** | Viewport messages were English literals in the renderer, and simulation-made names ("Main", "History N") showed raw in marks, atlas and chapter screens. `ViewportMessage` + `viewportText()` come from string resources; `historyTitle()` words stored names; HUD content descriptions moved to resources. Simulation constants unchanged | `platform/viewport/ViewportMessage.kt`, `WorldNames.historyTitle` |
| **Two-row phone dock** | On a phone the dock wrapped to three rows (~20% of the height). Narrow layouts now put play, speed and the Moments/Timeline/Menu pegs on one row and the palette on a sideways-scrolling row below; under 460 dp the four speed blocks become one block that steps through the speeds. 412×915: ~12.6% of the height | `LivingWorldHud`, `LivingHud.TimeControls/PlacePalette` |
| **One-row dock that compacts instead of wrapping** | Owner report (2026-12-01): at ~920 dp the four round pegs wrapped alone onto a second row. Research: toolbars shrink before they hide (Fluent 2 icon-only with names as labels; SAP Fiori overflow right-to-left), and games collapse bars mainly when they are not the main verb. Placing life is BranchWorld's main verb, so no collapse button: wider than a phone, the dock is always one row and shows the first that fits, measured as laid out (so larger text sizes tighten sooner): labelled pieces; then icons with the chosen tool still named; then also one cycling speed block. Phones keep the two-row dock | `LivingWorldHud.FirstThatFits`, `PlacePalette(labelChosen)`; U-2 |
| **Deer wear dark chestnut** | Deer kept the raw rust texture, close to the fox's orange. A deer coat (light × 0.98/0.70/0.48, mix 0.85) on Kool and Metal (`Coat.Deer = 4`); a first try at grey-fawn was too close to the rabbits | `Creatures.wildlifeCoat`, `WorldShaders.metal coat()`; C-2 |
| **Sown grass is drawn as grass** | Owner report (2026-12-01): planting grass showed a tree. Simulation and saves were right (`PlacePlant(Meadow)` → planted `ForageKind.Meadow`); Kool `ForageMeshes` and iOS `StageForage` drew every `planted` patch as the sapling. `ForagePose.drawnAsSapling` (planted Browse only) and `forageTufts` (sown grass: a full three-tuft clump at once, 55–100% tall with biomass) are shared by both renderers; sown grass rises with the sapling's 0.35 s sprout on Kool. `EcologyMetrics.saplings` counts planted trees only (derived, not saved or hashed) | `LifeShapes.drawnAsSapling/showsTufts/forageTufts`; `PlantedForageTest`, `LifeRulesTest.sowingGrass…`, `DesktopLivingSandboxUiTest` |
| **Species coats from one palette: cream rabbits, charcoal wolves, reddish-brown deer** (supersedes dark chestnut) | Owner report (2026-12-01): animals were too alike. All Cube Pets share one orange colour map, and the luminance-scaled coats left rabbits buff, deer tan and wolves mid-slate. A coat now repaints the texel's brightness in the species' colour (`paint × luma(texel)`), so shading, eyes and antlers survive. Kool tone-maps with ACES after dim PBR light, which greyed a true cream, so each coat carries a `lift` chosen from captures (rabbit 3.4, wolf 6.0, deer 1.5, fox 2.6). Owner follow-up (2026-12-01): deer and foxes looked alike, both dark rust, because the fox kept its old raw multiply. The fox now has a palette coat, bright golden orange; the deer went from fiery red-brown to a deeper chestnut (0.50/0.30/0.20). Kool builds its shader from `CreatureCoat`; Metal `coat()` repeats the paints for all four species, checked by `MetalCoatParityTest` | `geometry/CreatureCoat.kt`, `Creatures.wildlifeCoat`, `WorldShaders.metal`; `CreatureCoatTest`; C-3 |
| **Ghosts show their kind** | The other history's animals were the same two blobs for every species. `ghostFigure` builds each kind from stretched ellipsoids (rabbit ears, deer legs and raised neck, wolf snout and low tail, fox ears and brush), shared by Kool and iOS | `EffectsGeometry.ghostFigure`, `GhostFigureTest` |
| **Behaviour signs over animals** | The renderer never showed what an animal was doing. A gold "!" (alarmed, fleeing), a madder chevron (stalking, chasing), a rose heart (courting), two pale "z" (sleeping) and cream arcs (howling) float over the animal, turned to the camera, nearest 24 within 30 units, larger with distance; one shared `placeSigns` drives Kool and iOS. A "Behaviour signs" setting (on by default) carried on `WorldCamera.signs` | `geometry/ThoughtSigns.kt`, `ThoughtSignMeshes`, `StageSigns`; `ThoughtSignsTest` |
| **Animal cues sit over the island, not over everything** | The cues played at full scale: the howl's loudest 50 ms was 18 dB over the sunlit ambience bed. Regenerated at peaks −16.5 / −16 / −14 dBFS so each cue's loudest 50 ms is −22 to −24 dBFS, 7–9 dB over the sunlit bed (−31 dBFS RMS) and 4–6 dB over rain (−28). Not yet heard by a person | `generate_life.py`; A-1 |
| **Grass density follows biomass** | Grazing only shortened one tuft per patch, which read weakly. A wild patch now shows 1 / 1 / 2 / 3 tufts for tiers 1–4, spread within its cell, on Kool and iOS | `LifeShapes.wildTufts`, `ForageMeshes`, `StageForage`; `WildTuftsTest` |
| **Watch mode** | Nothing drew the eye to what was happening (plan 5.2). A Watch peg in the dock: every second `WatchDirector` picks the animal most worth seeing (chase 100, stalking 70, pack howl 65, courting 55, fleeing 50, alarm 30, feeding 25, young +12), holds it at least 12 s while it is still doing something, and the camera follows it; the player's own camera move ends it. Presentation only | `domain/watch/WatchDirector.kt`, `LivingWorldHud.WatchCamera`; `WatchDirectorTest` |
| **Field journal** | Nothing carried over between worlds (plan 5.3). `PlayerProfile.journal` (additive) keeps each discovery once, at its first real moment, from the live chronicle and packs: rabbit or deer caught, pack formed, pack of six, first litter of each kind, escape, boom, crash, last of a kind, fire, regrowth. Never written while seeking or comparing; no list of what is left. A Journal block appears on the title once there is an entry; each entry names its world and day and opens that world | `domain/journal/FieldJournal.kt`, `JournalScreen`, `LivingWorldHud.JournalKeeper`; `FieldJournalTest`, `GameSettingsTest` |
| **Camera travel is reported through `WorldPointer.travel`** | The one renderer→interface channel already shared by every platform; `PreviewController.orbit/pan/zoom` report magnitudes with the input (pointer, touch, keys); focus and follow moves are not counted | Presentation only: no rules, saves or hashes change. `CreatureLifePose.setDown` (projection only) tells hand-placed animals from a Wild start's |
| **Cosy handmade-miniature art direction (owner request, 2026-12-02)** | The owner asked for a cosy, rounded, pastel, clay-matte world with charming animals, in the spirit of cosy life-sim games. BranchWorld's version is original: no copied characters, models or textures | DESIGN.md → World Art; `geometry/WorldPalette.kt` names every world colour by role |
| **Animals are shared Kotlin rigs, not glTF** (owner choice) | Blender is not available and iOS cannot play skinned meshes; a rig of rounded parts built and posed in `renderer/commonMain/creature` (`CritterDesign`, `CritterAnimation`) moves identically on Kool and RealityKit and adds blinking, breathing, ears and tails | Kool draws one instanced mesh per (species, part); iOS one entity per part. `CreatureMotion` now gives a gait and phase instead of a clip. Model space matches the old Cube Pets (1.6–2 units tall), so body scales, picking and contact shadows are unchanged |
| **Trees are shared rounded variants on the same pine props** (owner choice) | Three stacked-tier conifers and puffy round crowns (green, blossom, gold), chosen by biome and cell: conifers fill the woods, round trees the meadows. The rules still see pines (fire, cover, succession unchanged) | `geometry/TreeShapes.kt`; Kenney pine glTFs removed from the runtime |
| **One matte clay light on every backend, no shadow maps** (owner choice) | ACES greyed pastels and needed per-coat "lifts"; Kool and Metal kept separate lighting maths in sync by hand. `ClayLight` (wrap sun, sky-to-ground ambient, fill, rim, soft shoulder) is evaluated identically by Kool `ClayShader` and Metal `clay()`; shade is baked into vertex colours (`occluded`) and soft blob shadows stay | `MetalClayParityTest` pins the shared constants; the creature-coat shader hack and `CreatureCoat` are gone |
| **Runtime model files: legacy village pieces only** | Living worlds need no model files now. The four Cube Pets, their colour map and the three Kenney pines left `diorama/`; the bunny, fox and dog stay as glTF-reader test fixtures | iOS no longer loads glTF (`StageModels` removed); docs/ASSETS.md updated |
| **Rules v15: one shower a day (owner request, 2026-12-02)** | The owner found it rained too often: v4–v14 alternate rain and dry spells of 160–360 ticks, so it rains ~50% of the time. v15 (new worlds only, owner's choice) rains 120–300 ticks then stays dry 600–900 (wet season) or 1,100–1,600 (dry season); rain soaks +22 / +16 per 10 ticks (was +9 / +5) and the dry season drains −1 (was −2), so the watershed stays near v14's level | `Environment.at(tick, rules)` takes the version from its single caller, so `Environment` keeps its format. `longestSpell(rules)` widens the save validator to 1,600 ticks for v15. Save schema 13, WorldCode accepts 13–15 on worldgen 3, new worlds and the title island use v15. `LivingClimateRulesTest` pins 7d2c2e0c73fb22b9 on JVM, JS, Android host and iOS; every v3–v14 pin unchanged |
| **Engagement roadmap (owner choice, 2026-12-02)** | Research found the simulation deep but its variety and stories hidden. The owner chose, in order: (1) Tales + Watch until something happens + seeded names; then varied endings (outcome diversity), heritable traits and family lines, a real year with land and weather tools, and spatial divergence between histories. Rejected as bloat or off-concept: achievements, quests, currencies, unlocks, and any director that injects events | Slice 1 done (this branch). Field-notebook silhouettes of unseen behaviours with condition hints are allowed as optional curiosity, never required or rewarded |
| **Tales are a read-only projection, not state** | The chronicle is inside the canonical hash and the save checksum. `TaleSifter` (shared `domain/tales`) only reads the chronicle and per-animal milestones, deterministically, and adds no field, command or rules version | Saves, world codes and every replay pin unchanged. Tales see only the chronicle's last 96 events and each world's last 32 milestones |
| **Animal and island names come from the world seed, not from saves** | The id-indexed names gave every world the same first animals (Clover, Bramble, Pippin). `CreatureNames` deals a 544-name cast per seed; `IslandNames` names typed or rolled seeds | Names are not stored, so animals in existing worlds get new names once. `LocalCreatureNames` is a CompositionLocal (allowed in `.editorconfig` with its reason) instead of a parameter threaded through about ten composables |
| **The world is drawn as a small planet by a render-time globe bend (owner choice, 2026-12-02)** | A spherical simulation would break every save, rule and replay; the owner chose a bend centred under the camera's focus. `Globe.kt` holds the formula, its inverse (picking) and normals; Kool (`GlobeBend.kool.kt`) and Metal (`globeBend`) evaluate the same formula, finding the focus from the camera alone, so no uniform or per-frame data is needed. Kool frustum culling was off, because the bent scene no longer matched its flat bounds | Superseded the same day: the owner found it "too globe" (next row) |
| **Less fog: land never melts into the sky (owner: "reduce the fog", 2026-12-02)** | Aerial haze is now only the air along the view (starts at 18 units, half as thick on clear days); the horizon melt that hides the sea's edge applies to the open sea alone, near its horizon line. Islands stay saturated to the horizon and the sea is blue until the last few degrees. Replaces E-G7's grazing haze | Amended 2026-12-04: the sea-only melt is now a sea mist that every surface takes (next row) |
| **One air for land and sea: the horizon mist lies on the water (owner bug report: far islands floating, 2026-12-04)** | The sea-only melt painted the water round each far islet sky-coloured while its land kept its colours, so islet shores showed as hard horizontal edges over a pale band. Every surface now takes one haze: the air along the view, then the sea's horizon mist read at the point's foot (the sea directly under it) and thinned with height above the water (`seaMist`, `AIR_MIST_HEIGHT` 0.35). The sea's own haze is unchanged; shores melt with the water beside them; hills and pines rise out of the mist; no screen-space band, so no stripe (E-G9) | In force |
| **Flat island, curving far sea; no planet view (owner choice, 2026-12-02)** | The globe made the island look domed and the world read as a ball. The bend now leaves everything within 13 units of the island's centre flat and rolls only the open sea beyond over a radius-150 rim (`HorizonBend.kt`), centred on the island rather than the camera, so it needs no camera maths; picking is flat again; zoom stops at the island's own limits. Culling is off only for the sea, its backstop and the islets, which reach the curved rim | In force |
| **Coastlines are improved in the renderer only (owner choice, 2026-12-02)** | World generator 3 and its terrain stay unchanged so saved worlds look and play the same; the sea is drawn finer over a Catmull-Rom floor along the foam band, and far islands are scenery | In force |
| **One shared air for the sky and the haze (2026-12-02)** | The old capped distance haze left a colour step against a flat clear colour; `Atmosphere.kt` gives the sky and the aerial perspective the same horizon colour per direction, so the sea melts into the sky. `ClayLight.haze` was removed; the haze is now the air's | In force |
| A new player sees a 22 s opening film once, over a living, never-saved showcase island, before the title (2026-12-04) | Owner brief: a cinematic first-run introduction that hands over to New world without duplicating the tour; owner chose the living showcase and film captions | Implemented, awaiting acceptance |
| The film is presentation only: `WorldCamera.openingShot` / `titleDay` drive camera and light in the shared `PreviewController`; the showcase runs the normal rules and is never written | Keeps saves, replay hashes and rules untouched; one camera path for Kool and Metal | Implemented |
| Rules v16 (steady paths) for new worlds; v12–v15 worlds keep their movement (2026-12-04) | Owner bug: animals in or near a river stepped back and forth. On one errand an animal never walks straight back into the cell it just left: it takes the true shortest way, or pauses once. A cornered prey animal holds its ground. Animals keep the patch they set out for, rest until refreshed (energy 360) once worn out, and drink or eat their fill (320/300) once they have braved a threat. Uses the already-saved `Creature.waypoint`, so the save model is unchanged apart from schema 14; old replays are pinned by their hash tests | Implemented, awaiting acceptance |
| Adopt The Forking Isle across Android, iOS, Desktop and web (2026-12-04) | Owner-approved miniature island and Fredoka wordmark. The Y-cut island stays legible at 16 px. Kotlin drives every variant, with Gradle and CI checking export freshness | Implemented in Phase 10, awaiting acceptance |
| Splash background equals the launcher icon background (2026-12-04, owner request) | The icon sat on a blue gradient while every launch surface used teal `#4D8585`, so the app changed colour as it opened. A launch background must be one flat colour | Implemented: one `BRAND_SEA` `#2E7099` drives the icon background and the Android splash, iOS launch screen, web page and manifest, and startup logo. `BrandAssetsTest.launchSurfacesShareTheIconSea` guards it. On the Pixel 9 AVD, icon and splash both sampled `#2E7099` |

### Experiment Ledger

| Hypothesis / candidate | Baseline scenario | What was actually measured or observed | Keep / revert / pending |
| Fill the frame with a coastal landscape | Seed `104729`, default camera and scrolling dashboard on Pixel 9 AVD and Apple M4 | Full-frame water removes the exposed sea rim. The closer landscape makes creatures and terrain visible on both targets. Portrait crops the coast intentionally. | KEEP. Check the remaining near-field and canopy detail in Phase 02 after approval. |
| E-L2 run 1: rabbits and wolves left alone | 6 rabbits near the spawn, 3 wolves 11–14 cells out, all three gallery islands, 6,000 ticks (`LifeProbe`) | Wolves formed a pack at once but never caught a rabbit: rabbits always reached cover, which was a perfect refuge, and wolves burned 1.33 food a tick. All wolves starved by tick ~640. | Revert: cover only lowers catch odds (warrens stay absolute); wolves eat 0.5 a tick |
| E-L2 run 2 | Same | Wolves now caught rabbits but ate all of them and starved: rabbits never bred, because a resting wolf in sight kept them alarmed | Revert: only a moving or hunting predator alarms; newcomers settle before hunting; rabbits dig warrens as they arrive |
| E-L2 runs 3–4 | Same, 12,000 ticks | Heron Reach showed a real boom, predation crash and recovery; the other two islands still collapsed. Rabbits could not breed while merely wary | Keep: mating while only wary; warrens become a rabbit's home |
| E-L2 run 5 | Same | Packs fed only the catcher, and wolves never reached their mating rule; once fixed, packs grew to 6, but most rabbits died of hunger or thirst | Keep pack kill-sharing and wolf mating; investigate deaths |
| E-L2 runs 6–9 (death causes traced per animal) | Same, death cause and last positions logged | Animals died on errands: a food trip ignored critical thirst; hiding never ended; path fields ran out when every animal wandered to a different spot, leaving some standing still; wolves searched only near the den | Keep: the most urgent reserve wins; desperation leaves cover; short trips steer directly with a four-way fallback; crowded patches lose appeal; hungry packs range 30 cells; rabbits take water from grass; starving wolves keep hunting |
| E-L3 chase balance (first experience) | Desktop capture, Cairnwater, 6 rabbits and 3 wolves placed 5 cells apart | The pack ate 4 of 6 rabbits within the first in-game day, before any litter | Keep: placed hunters settle 400 ticks, wolves breed after 1,800, a pack shares 900 food per rabbit, hunger thresholds 560 at night and 360 by day |
| E-L2 final soak with the shipped rules | 6 rabbits and 3 wolves, 24,000 ticks (20 days), all gallery islands (`build/verification/living-sandbox-10/E-L2-soak-24000.txt`) | Heron Reach: the pack lives beside the rabbits all 20 days, 3–9 wolves, 82 catches. Cairnwater: 3 wolves live 17 days and die of old age after 34 catches, without raising pups. Fading Grove: wolves starve by day 2 after one catch. Rabbits sit at their cap of 40 on all three; 108 Cairnwater rabbits die of hunger or thirst through overgrazing | Keep for Phase 10. Pending (Phase 11): predation does not yet regulate rabbits, which the cap does instead; the Cairnwater pack never breeds |
| E-L1 step cost at the caps | Same final soak, Apple M4 JVM | p50 71–74 µs, p95 140–226 µs per tick, worst single tick 24 ms (one-off, JIT warm-up). Budget 400 µs | Keep caps rabbits 40, deer 14, foxes 8, wolves 12, island 80. Pixel 9 step cost not yet measured |
| Placement ghost visibility | Desktop capture 1280×800, survey camera | A flat ring sat under the faceted terrain and was invisible; a stake read as a pale sliver | Keep: a raised band, a stake and a painted knob (green or madder) |
| Capture harness at 4× | Desktop GPU capture with the real App | Compose test idling never settled at 4× with live GPU frames, so any click hung; at 2× with a pause before interface clicks every step completes | Keep for captures; the real app is unaffected (it never waits for idle) |
| W-1 Shared rules under Kotlin/JS | All 100 common tests (replay hashes, save bytes, world codes, timelines) on Node.js 24 against the JVM pins | 100/100 pass; JS Float-as-double is harmless because the simulation uses integers and Float lives only in render projections | KEEP; CI runs `:shared:jsNodeTest` before every Pages deploy |
| W-2 Compose over WebGL layering | Chrome 1440×900, title island | First build: Kool frame correct but hidden by an opaque white Compose canvas (Skiko clears to white each frame). With a `BlendMode.Clear` backdrop the island shows under the HUD, scrims and overlays | KEEP |
| W-3 Wheel zoom scale | Chrome, one wheel event | The desktop formula on raw CSS pixels zoomed fully in from one notch; normalised at 100 px per notch it matches desktop | KEEP |
| W-4 Unload saves | Place animals while paused, reload 0.3 s later | Without journal: `put` issued 21 ms after `visibilitychange`, never committed, placements lost. With journal: reopened at the exact tick, journal cleared after the next commit | KEEP |
| W-5 Web performance and size | Apple M4, Chrome headless with Metal ANGLE, Cairnwater, 5 rabbits + 1–2 wolves at 8× | 59.5–60.2 fps, p95 16.7–16.8 ms frames at 1440×900 and 390×844@3×; first asset frame 0.2–1.2 s after load; autosave 5–85 ms up to 280 KB. Production download ≈ 9 MB gzip (JS 1.9 MB, Skiko wasm 3.3 MB, models ~4 MB) | KEEP; measure on a mid-range phone and Safari next |
| I-1 RealityKit feasibility gate | iPhone 18 Pro simulator (iOS 27.2) on an Apple M4, title island and a seeded living world (Heron Reach, 53 animals) | (1) Coloured terrain renders under the Compose HUD; (2) animals play idle/walk/run/eat posed from Kotlin (`ClipSampler` matches Kool's own animation to 2e-4 on every node); (3) Compose touch taps place rabbits through the shared picking (`IosLivingSandboxUiTest`, iOS simulator); (4) 59.3–59.8 fps in the simulator | KEEP RealityKit. Device frame rate NOT MEASURED |
| E-L4 Step cost on the large island (rules v13) | Each large gallery island, Apple M4 JVM: 6 rabbits + 3 wolves for 24,000 ticks, then every species at its v13 limit (`build/verification/bigger-island/E-L4-E-L5.txt`) | Soak p50 229–258 µs, p95 901–951 µs; at the limits (126–140 animals) p50 452–538 µs, p95 1,241–1,588 µs. Empty world 5 µs. Larger field caches changed only ~5%. The v12 budget is 400 µs | PENDING: over budget. Next: distance-bounded octile fields for v13 only; measure Pixel 9 |
| E-L5 Wolves on the large island | Same soak | First run: wolves starved within 2 days on every island; the hungry pack ranged 45 cells and the 2 drinking banks were 27+ cells apart. Hungry range back to v12's 30 and lone search to 22: still starved. Up to 6 banks, spaced ≥ 18 cells: Cairnwater and Heron Reach packs live all 20 days (65 and 88 catches, 6–9 wolves); Fading Grove starves by day 2, as on the classic island | KEEP banks and v12 distances. Pending (Phase 11): predation does not yet regulate rabbits (the cap does) |
| V-1 Large island and archipelago look | Desktop 1440×900, Cairnwater (worldgen 3), hero, zoomed out, orbited, whole island (`build/verification/bigger-island/shots/`) | First capture: islets read as specks, and a square band of shallows outlined the island's 128-cell grid. Islets 1.8–4.6 units with denser pine stands, and the inner sea floor shelving to open water over the last 10 cells: the island fills the hero view and the islets read on the horizon | KEEP. Not yet seen on Android or iOS |
| I-2 iOS colour pipeline | Same title island, region means compared with the web build's phone screenshot | Default RealityKit crushed darks (sea red 0 vs 51): its filmic tone curve. A flat `ToneMappingComponent` (iOS 27) gave exact sRGB on a grey ramp, but cyan still lost red: RealityKit works in Display P3. Converting sRGB→P3 in the shaders, then Kool-matched diffuse factors (Blinn 0.82, PBR 0.47), brought the whole island to (99,133,116) vs the web's (98,134,121) | KEEP. iOS 18–26 have no `ToneMappingComponent`, so their darks will read slightly deeper (not measured) |
| T-1 Tour placement and spotlight | Desktop GPU capture of the whole tour at 1440×900 and 412×915, Cairnwater, Empty land (`build/verification/onboarding/{desktop,phone}`) | Notes above the dock and card never covered a control at either size; the walnut dim at 34% measured only ~25% darker (163→122) and read as faint, so 42%; a rectangular ring on the round Play peg looked wrong (now round); on a phone the note covered the followed rabbit until notes without a checklist moved Skip onto the title row (one row shorter) | KEEP. Thresholds (turn 0.6 rad, zoom 0.25 ln, slide 0.12 of the view, hint after 15 s) chosen, not yet tuned with players |
| V-2 Terrain art | Cairnwater (worldgen 3), Wild start, Desktop 1440×900, same camera steps each run (`build/verification/studio-art/{baseline,relief-1..7}`) | Mean upland pixel at the hero view: baseline (173,176,171) grey-white → relief-3 (131,137,120) after palette and light changes, still grey. Moving the land haze from 5.2–14 to 9–26 gave (139,137,113) warm heath, meadow (164,176,116). A "wall" at the lake was a sun-facing slope, not water (water had no steep triangles; hiding water left it in place). Slope-chosen diagonals removed its sawtooth; letting banks sink rounded the rivers | KEEP. Not yet seen on Android, iOS or web; tarn islands not captured |
| C-1 Species coats | Same world with three wolves set down (`studio-art/life-1`) | Wolves read dark slate against everything; deer read by size and antlers; foxes vivid orange; rabbits pale grey-buff | KEEP. Deer and fox are both warm; revisit with a deer model or coat if players confuse them |
| E-L6 Living land (rules v14) | Each large gallery island, Wild start, alone and with 3 wolves, 24,000 ticks (20 days), Apple M4 JVM (`build/verification/studio-art/E-L6-*.txt`, `LivingLandProbe`) | **v13 baseline:** deer and foxes at their limits 16–74% of samples; rabbits extinct by day 4 on 271828 and 424242 (both with and without wolves); on 104729 rabbits sit at 80 (36% at the cap). **v14 run 1:** no kind capped except foxes (20–47%); foxes lived on berries with no rabbits; deer dwindled. **Run 2** (vixens need rabbits; deer keep their fawn while browse lasts): no kind ever reached its limit. Rabbits cycle (104729 alone: 19→59→46→23→81→44→31; 271828 alone: 14→98→51→71→19→51→60). Foxes rise and fall behind rabbits. On 424242, wolves keep foxes down and rabbits thrive (10→75→37→76→28→67), but without wolves rabbits die by day 2. On 271828, wolves and foxes eat every rabbit by day 2 and the wolves starve. Step p95 0.9–1.1 ms at these populations. **Run 3** (Wild rabbits start with warrens) made two islands worse, so it was reverted. **Run 4** (in v14 a rabbit feeds a pack 1,700 and a lone wolf 700, up from 900 and 380): packs now last all 20 days on 104729 (3→8 wolves, rabbits 17–75) and 424242 (3→10 wolves, rabbits 15–109, deer gone by day 16); Cairnwater (271828) with wolves still loses every rabbit by day 2 | KEEP run 4. Next: several placements per island (single runs are chaotic); a gentler Cairnwater-with-wolves first experience; step budget at the v14 ceilings; deer still thin on 104729 |
| E-L6 survey (rules v14, many worlds) | `LivingLandSurvey` (gated by build/verification/studio-art/survey.txt "ticks extraSeeds rules"): the 3 gallery islands plus extra worldgen-3 seeds (1000 + 7919·i), each as a Wild start alone, with 3 wolves set down 20–50 cells from the start ("Near") and 110–140 cells away ("Far"); 24,000 ticks; share of worlds where each kind lives at days 4/10/20, all kinds together, any kind at its limit; births and deaths by cause. Apple M4 JVM, runs in parallel (12 seeds ≈ 40 s, 39 seeds ≈ 2 min). Files `build/verification/studio-art/E-L6-survey*.txt` | **Baseline (v14 after run 4, 12 seeds):** rabbits alive at day 10 in 58% (alone) / 50% (near) / 50% (far) of worlds; all kinds together at day 20: 41% / 8% / 8%; nobody at a limit. Two-day deaths with no wolves: 154 rabbits caught (foxes), 6 starved. v13 on the same worlds: kinds at their limits in 91–100% of worlds. **C1** (fox hunts only where rabbits are plentiful): rabbits at day 10 alone 100%. **C2** (wolves too, strict): wolves starved, day 20 8–16%; softened to **C2b** (packs switch to deer; lone wolf waits to 400). **C3** (fox hunts below 480, rabbit feeds it 700): rabbits at day 20 near 83%, foxes 75%. **D1** (rabbits graze only): deer at day 20 83–100%. **E1** (hungry wolves follow scent). **39 seeds, kept rules:** alone d10 R92 D100 F100, all 92%; d20 R76 D89 F82, all 66%. Near d10 R82 D92 F94 W79, all 64%; d20 R69 D66 F58 W25, all 15%. Far d10 R79 D94 F89 W69, all 58%; d20 R61 D69 F64 W25, all 12%. At a limit 7–10%. **E2** (seniority feeding) and **E3** (pairs prefer deer): no gain, reverted. Most wolves that starve have 20+ prey within 40 cells, so hunts fail rather than prey running out | KEEP C1, C2b, C3, D1, E1. **Hunt count** (39 worlds, near / far): pack hunts ended caught 520 / 487, time 226 / 335, warren 102 / 133, tired 829 / 1,295, of which ~95% within 10 ticks (false starts). **F1** (packs set out rested): false starts gone, catches unchanged, wolves at day 20 12% / 25%. **F2** (wolf litters follow prey): wolf births 161 → 89 and starvations 220 → 135 (near); day 20: near R64 D76 F56 W20, all 12%; far R66 D64 F56 W23, all 10%; day 10 all-together 69% / 58%. KEEP F1, F2. Hunts succeed ~55% of the time once started, yet packs make only ~0.7 catches per world per day, so the open question is why hungry packs start so few hunts with prey within 40 cells (sight lines, the day threshold of 360, scent only steering the leader). Then step budget at the v14 ceilings |
| E-L6 hunt gate (rules v14, 39 worlds) | Same survey; the survey now tallies, for every tick a hungry pack has no target, the first reason no hunt starts. Baseline idle ticks (near): above the day threshold ~17k, asleep at the den by day ~11–15k, dusk ~11k, prey within sight range ~14k, prey 12–40 cells away ~10k. Within sight range: mostly prey hidden in cover (`E-L6-survey39-G1…G4.txt`) | **G1** (hungry packs hunt by day): wolves alive at day 20 near 20 → 28%, far 23 → 30%. **G2** (scent every 30 ticks): 35% / 35%; all kinds together at day 20 25% / 17% (was 12% / 10%). **G3** (smell in cover ≤ 6): near 23%, far 41%, all-together near 7%. **G4** (grown leader patrols): identical to G2. No-wolf worlds unchanged (day 20 all-together 66%) | KEEP G1, G2, G4; REVERT G3. Pack pin re-pinned (021006ac9dfae947), main v14 pin unchanged (no wolves in it); new check that every pack hunt starts with a rested leader (fails when the rule is removed) |
| E-L7 Step cost (rules v14) | `LargeLifeProbe` ("ticks rules"), Apple M4 JVM, each large gallery island filled to the v14 limits (220 animals): the first 600 ticks while full, and ticks 600–3,600 (`bigger-island/E-L4-E-L5-rules14.txt`); `StepProfileProbe` samples the stack (`bigger-island/step-profile.txt`) | Before: full p50 666–1,224 µs, p95 2.0–2.9 ms (v13 at its limits, 145 animals: p50 491–889 µs, p95 1.3–2.0 ms). After the exact optimisations: full p50 353–498 µs, p95 1.6–1.9 ms. A v14 world placed at every limit thins to 32–42 animals within 3,600 ticks | KEEP (exact). Still over the 400 µs p95 budget: the rest is shortest-path field builds (`octileDistancesTo`), which only a rule change could bound. Next: measure on Pixel 9 |
| E-L8 40-day soak (rules v14, 39 worlds) | Survey at 48,000 ticks with a fourth set-down, Mixed: 3 wolves near the start, 4 deer and 2 foxes far away on day 1, 6 rabbits mid-distance on day 2 (`E-L6-survey-48000-14-39.txt`) | All kinds alive together at day 40: alone 17%, near 2%, far 0%, mixed 2%; wolves alive 5–12%; a kind at its limit 15–23%. With no wolves, 17,765 rabbits born, 13,435 starved, 4,129 caught: boom, graze-out, crash | RECORDED. Next question: soften rabbit booms (litters by forage per head, worn ground recovery) so crashes stop wiping out small groups |
| C-2 Deer coat | Wild world, Desktop GPU capture 1440×900, same steps (`studio-art/coats-1`, `coats-2`) | Grey-fawn (coats-1): deer read like large rabbits. Dark chestnut (coats-2): deer clearly darker than the pale rabbits and duller than the orange foxes | KEEP chestnut |
| C-3 Distinct coats | Wild world (Cairnwater), 3 wolves, 2 grass, 1 tree set down, Desktop GPU capture 1440×900 at close, mid and survey zoom, same steps (`studio-art/steps-coats3.txt` → `coats-3..5`; `grass-1`). Pixels are medians of each animal's body | Before (coats-2): rabbits and deer the same grey-brown. Palette with no lift (grass-1): deer red-brown, rabbits stone grey (130,123,106), as ACES greys bright colours. coats-3 (lift 2.6 / 2.0 / 1.5): rabbits off-white, wolves flat black (25,27,30). coats-4 (3.4 / 6.0 / 1.8, deer 0.58/0.33/0.22): rabbits (193,188,173), wolves charcoal (50,53,60), deer close to the foxes' orange at survey height. coats-5 (deer 0.55/0.27/0.17, lift 1.6): rabbits (198,193,177), deer (118,44,23), wolves (49,52,59); all three tell apart at survey height and the smaller foxes stay brighter orange | KEEP coats-5. iOS (no tone curve, PbrDiffuse calibration) and Android/web NOT CAPTURED; a person should judge deer against foxes |
| C-4 Deer vs fox | Same world and camera with 2 foxes set down beside the deer (`studio-art/steps-coats4.txt` → `coats-6`); medians of warm body pixels | Before (coats-5): fox (122,52,17), deer (101–120,37–45,20–24), the same dark rust. After (coats-6): fox (200,122,26) golden orange, deer (99–112,48–55,27–31) chestnut; apart by brightness, saturation and hue at close, wide and survey zoom. Rabbits and wolves unchanged | KEEP |
| G-2 Sown grass | Same run (`grass-1`, `coats-3..5` close shots) | Two clumps of yellow-green tufts where grass was sown and one light sapling where a tree was planted; before the fix a sown patch drew a sapling | KEEP |
| S-1 Behaviour signs | Wild world with 4 wolves set down, 4× for 9 s (`studio-art/signs-1..3`) | First size (0.12 units, ×1–3.5): specks inside the bodies. After sizing to the model (head height from the motion scale, ×2–8 with distance): gold "!" over the rabbits that saw the wolves, readable at survey height. Hunt, heart, sleep and howl signs not on screen at those moments (covered by `ThoughtSignsTest`) | KEEP; capture the other kinds |
| A-1 Animal cue levels | RMS of the shipped WAVs (50 ms windows) and the ambience mix (`WorldAmbience` × `Master`) | Sunlit bed −30.9 dBFS RMS, rain −27.8. Before: howl loudest −13.4, thump −17.8, scuffle −24.1 dBFS. After: −21.9 / −23.8 / −24.1 | KEEP; a person must listen |
| G-1 Grazing on the ground | Empty world, 8 rabbits set down on one meadow, 8× to day 7 (`studio-art/grazing-1`, `grazing-2`) | One tuft per patch (grazing-1): only worn patches showed the change. Tufts by tier (grazing-2): full meadows show tuft clusters, grazed ground thins and wears | KEEP |
| U-1 Phone dock | Desktop Compose captures 412×915, 360×780, 1440×900 (`build/verification/ui-polish`) | Three rows (~20% height) → two rows, 115 px of 915 (12.6%); 360 wide scrolls the palette; desktop unchanged | KEEP; Pixel 9 AVD NOT CAPTURED |
| U-2 One-row dock | Desktop Compose captures 1440×900, 1280×800, 920×700, 800×600, 412×915 (`build/verification/ui-polish/dock-row-*`) | Before: pegs wrapped to a second row at ~920 dp. After: 1440 and 1280 one labelled row (~1,120 dp); 920 one row, icons with "Rabbit" named; 800 one row with the single speed block; 412 the two-row phone dock unchanged | KEEP |
| W-1 Watch mode | Wild world, 4 wolves set down, 2×, Watch on (`studio-art/watch-1`) | The camera went close on foxes around a catch, then 14 s later to another subject by the river; the note "Watching the island. Move the camera to take over." shows | KEEP; a person must judge the pacing |
| J-1 Field journal | Wild world, 4 wolves, 8× for 30 s, back to the title (`studio-art/journal-1`) | 9 entries from that run (caught rabbit, deer brought down, escape, pack, litters, boom, crash, last of a kind), newest first with world and day; the Journal block appears on the title. The count line was unreadable over the world, now on a board | KEEP |
| H-1 Two histories | Wild world, play ~1 day, start another history, set down 3 wolves, play, compare (`studio-art/compare-1..4`) | Before living on, the range was one tick and the first history had no future. After: the first history lived on by itself to day 2, and the graph and sentence read "Rabbits: 18 in First history, 13 in History 2" at day 2 night. Ghosts show the rabbits that live only in the other history | KEEP. Ghost shapes are simple glowing ellipsoids; consider silhouettes per species |
| ART-1 Clay light and palette | Cairnwater Wild world, Desktop GPU harness 1440×900, same steps (`studio-art/steps-quick.txt`; baseline `cozy-0`, then `cozy-1a..3b`) | The old vertex colours under the clay light read dark and saturated (cozy-1a); a repaint from `WorldPalette` made lush meadow, warm uplands and clay banks (cozy-1b). The grey heath patches read as concrete again until heather became sparse and dry-grass gold took over (cozy-1b → 3a). The sea dashes read as rain until ripples faded away from shore (cozy-3b) | KEEP. A person should judge the upland colour |
| ART-2 Rounded animals | Same world, portraits after `tapanimal` (`steps-portraits.txt` → `cozy-2a, 2b, 4p`) | Rabbits, foxes, wolves and deer read as distinct, cute species at close and survey zoom. Folded legs poked out of lying animals (cozy-2b), so they now tuck at 70% scale. Wolves read blue, so the coat moved to neutral charcoal | KEEP. Per-individual colour variation NOT DONE (it would need a material per animal on iOS) |
| ART-3 Frame cost | Wild world + 3 wolves at 2×, hero camera, 1440×900 offscreen Vulkan on the Apple M4, 60 fps cap (`steps-perf.txt`), the same run on HEAD `7ae1774` in a worktree | Before: p50 13.6 ms, p95 15.9 ms, 187–207 draws, 13.4 MB textures. After: p50 13.2 ms, p95 16.0 ms, 96–112 draws, 7.5 MB textures (single runs each) | KEEP. Pixel 9, iOS and web frame times NOT MEASURED |
| E-C1 Gentler climate (rules v15) | `LivingLandSurvey` 39 worlds × 4 set-downs, 24,000 ticks, Apple M4 JVM, now also tallying rain ticks, recharge every 100 ticks and fires (`studio-art/E-C1-*.txt`) | **v14:** rain 49.7% of ticks, mean recharge 231, ~85–98 fires; all kinds together at day 20: alone 66%, near 25%, far 17%, mixed 12%. **Run 1** (spells as shipped, soak +14/+10): rain 16.2%, recharge 158; alone d20 all 41%, near 5%, far 5%. **Run 2** (soak +22/+16): recharge 166; alone d20 33%. **Run 3** (also the dry season drains −1, not −2): recharge 202; d10 all alone 97% / near 53% / far 61% / mixed 61% (v14 92 / 58 / 58 / 61); d20 all 66 / 20 / 15 / 5 (v14 66 / 25 / 17 / 12); wolves alive at d20 near 46% (v14 35%); fires 94 | KEEP run 3. Mixed set-downs at day 20 sit 7 points under v14; single surveys are noisy |
| E-T1 Tale variety (40 days) | A temporary JVM probe (since removed): 6 Wild islands (seeds 104729, 271828, 424242, 1000, 8919, 16838) + 3 wolves, 48,000 ticks, rules v15, sifting after every new event (`build/verification/tales/variety-probe-40d.txt`) | First run: "lived a long life" and "seasoned hunter" flooded the list (up to 30 and 37 per world). After tightening both: 8–55 tales per world using 4–8 of the 9 kinds; skip-ahead stopped 30–48 times per world (about once an in-world day), 3–14 of them quiet stops; sifting costs about 3 µs. 4 of 6 worlds lost every species by day 40 | KEEP. The collapse rate confirms varied endings as the next slice |
| E-T2 Tales on screen | Desktop 1440×900 and phone 412×915 captures (`studio-art/tales-desktop`, `tales-phone`, `tales-long-2`) | First captures showed duplicate comeback tales, "comebacks" from 33 to 34, cards announcing moments days late, and the camera landing on empty ground. Fixed: one comeback per crash and only once numbers at least double, stale cards dropped, the camera follows only events about a living animal; re-captured | KEEP. Independent playtest NOT RUN |
| E-G1 Globe radius | Cairnwater (Wild, large) title, hero, low pitch, max zoom and planet views at 1440×900 (`steps-planet.txt`), R = 40 against R = 55 | R = 40 bulged the island like a fisheye at hero and title zoom; R = 55 keeps gameplay views level and readable while the horizon and planet view are still clearly a globe | KEEP 55 |
| E-G2 Seam where sea meets sky | Same title frame; colour profile down an open-sea column at x = 330 | Before (fixed haze, no sky): flat haze void. Aerial v1: step 130 → 105 (red) at the limb. Graze gated over 16 units and facing floor 0.005: 131 → 116. Graze power 8 → 4: 131 → 123 then a smooth ramp; far land and islets stay readable at max zoom, near land (under 9 units) unchanged | KEEP power 4, reach 16 |
| E-G3 Coastal subdivision | Close coast (`03-low-turned`) and title coast crops, planet-3 against planet-4/7; sea mesh sizes from a temporary JVM probe | Cell-diagonal zigzag foam became smooth curves with sea cells split 3×3 along the foam band. A first test (any corner above −10) split nearly every sea cell (234k sea vertices); narrowing it to the foam band, sharing tiled-sea corners on one lattice and splitting only tiles an islet's shelf really reaches gave 67k vertices and 121k triangles (HEAD: 79k and 64k). The river mouth's cut-away edge on the sand still steps along cells; coastal land cells were not subdivided | KEEP sea split; land split NOT TRIED |
| E-G4 Frame cost of the planet | `steps-perf.txt` (Wild + 3 wolves at 2×, hero camera, 1440×900 offscreen Vulkan, Apple M4, 60 fps cap), HEAD `152c778` in a worktree against this branch, single runs, iOS simulator app stopped | HEAD: p50 13.8 ms, p95 15.8 ms, 96–112 draws, 45 MB buffers. Planet: p50 13.9 ms, p95 15.9 ms, 124–140 draws, 61 MB buffers (88 MB before the sea lattice) | KEEP. Android, iOS and web frame times NOT MEASURED |
| E-G5 Rim radius with a flat core | Same fixture, title, max zoom and max zoom low (`steps-horizon.txt`), R = 80, 110, 150 with the 13-unit flat core | R = 80 bowed the max-zoom horizon like a globe again; 110 was moderate; 150 gives a subtle but clearly curved horizon with the far islands sitting naturally, and nothing near the island tilts. The farthest camera's horizon then lies about 111 units out, so the open sea was widened from 112 to 130 | KEEP 150 |
| E-G7 Haze at low, far views | Max zoom, low pitch, main island about 32 units away; title sea column; R = 110 | Thickness 40 and graze power 4 washed the main island out (centre pixel 129,182,186). Thickness 55 and power 6: island 114,169,165, reads clearly; the horizon step grows from 5 to 9 levels, a soft line rather than a seam (unit test: under 0.04 one pixel either side) | KEEP thickness 55, power 6 |
| E-G8 Less fog (owner: "reduce the fog") | `steps-horizon.txt` 1440×900, phone 412×915, 2× day set; formulas also checked in a Python port of `airAmount` | Constants alone could not do it: from the hero camera a far island grazes the sea almost as flatly as the horizon itself, so any grazing haze strong enough to hide the sea-sky seam also fogged the islands (A: clear 18, thickness 110, graze power 10 left a far islet at 31% haze and opened the seam to 0.07). A band measured from the horizon line applied to land too drew a pale stripe across islands on the horizon. Final: haze is the air path only (clear 18 units, thickness 110 / rain 30 / storm 22), and only the open sea melts into the sky over 0.035 rad below its horizon. Max zoom low: main island centre 114,169,164 → 65,131,100; mid-distance sea 109,162,201 → 77,134,185; seam gap one pixel either side under 0.04; a far islet from the farthest camera under 0.3 haze (was 0.54) | KEEP; Metal mirrors it (AirHorizonBand, thickness scale 64 → 128) |
| E-G9 Far islands floating (owner bug report with screenshot) | `steps-horizon.txt` at 1440×900 and 412×915, HEAD `66cf9a7` in a worktree against this change (`build/verification/haze-seam/`); `AtmosphereTest` | Cause: only the open sea took the 0.035 rad horizon melt, so from low cameras the sea round each far islet turned sky-coloured while its land did not. Shore haze against the sea one cell seaward, low eye, shore 30 units out: 0.80 step (new test failed first). Change: one haze for all surfaces, with the melt read at the point's foot on the sea and multiplied by exp(−height / 0.35); a foot hidden past the horizon takes the full melt. Result: shore-to-sea step under 0.05 from the low and hero eyes at 30, 40, 48 units; land 1.05 up on the horizon line under 0.06 mist (no E-G8 stripe); seam and far-islet (< 0.3) tests unchanged. Captures: `03-low-turned` sandbar and `05-max-zoom-low` islets stand in the sea with soft shores; the main island and near islets are unchanged | KEEP; Kool and Metal mirror it (`AirMistHeight`) |
| E-G6 Frame cost after selective culling | `steps-perf.txt` as E-G4, two runs | p50 14.6 and 14.1 ms, p95 16.0 and 16.0 ms (HEAD 13.8 / 15.8, globe 13.9 / 15.9); draws 114–130 (HEAD 96–112, globe 124–140); buffers 60 MB (HEAD 45) | KEEP; p50 is about 0.5 ms above HEAD, still within the 60 fps budget. Android, iOS, web NOT MEASURED |
| E-O1 opening showcase seed | The three gallery islands begun wild, 12,000 ticks each (scratch probe, removed) | `104729` (Fading Grove) burned from tick 240 (black scars in the film); `424242` burned at 2,910; `271828` (Crossing) never burned in 12,000 ticks. All three first rain at tick 300 | KEEP `271828` (`SHOWCASE_SEED`), pre-lived to tick 3,600 (a dawn, 70 rabbits, 13 deer, 5 foxes, clear sky for the film); `ShowcaseIslandTest` asserts no fire through the film and a minute of title |
| E-O2 opening dawn and captions | Desktop 1440×900 capture, first pass: dawn sun 0.52, headline-small, 40% shade | The dawn read as flat grey overcast; the sea push was barely visible; captions were too small and weak over bright frames; behaviour signs hovered over animals | KEEP: sun 0.62, camera faces the dawn sun, push to ×1.7, warm horizon wash over beat 1, gradient veil, headline-large wide / medium narrow, 55% shade, no signs while filming. Re-captured at 1440, 1920, 412×915 portrait and Reduce Motion |
| E-O3 climb out of the creature shot | Phone 412×915 capture | The Life→Branches blend pulled back at low pitch and passed through the pines behind the creature | KEEP `openingBlend`: a climbing shot takes its pitch first (cubic ease-out); one pine still edges into the close-up at portrait size |
| E-L7 animals stuck going back and forth by rivers (owner bug report) | `PingPongProbe` (gated by `build/verification/ping-pong/probe.txt`): the three gallery islands begun wild, 6,000 and 12,000 ticks; an episode is six moves within 60 ticks alternating between two cells | v15: 1,018 episodes and 20,943 back-and-forth moves in 6,000 ticks (about 9% of all moves), 618 of the episodes within two cells of water. Causes, traced tick by tick: greedy steps undoing path-field detours round river bends; flee with water behind; budget-dependent fallbacks; two rabbits swapping thin patches; one tick of rest between meals; thirsty rabbits taking one gulp, then fleeing back to cover. v16: 6 episodes and 137 moves (99% fewer), 3 near water; over 12,000 ticks 2,006 episodes became 8. Rabbits no longer crash to 4 and 1 on two islands (37/54/52 at 12,000). Step p50 26–45 µs (v15 34–68), p95 about the same | KEEP as rules v16 |

### Latest Handoff

**Far islands no longer float (2026-12-04, owner bug report with screenshot):** the haze cut far islets off in a hard horizontal line over a pale band. Fixed at the root: every surface now takes one air model (E-G9).

```text
ACTIVE PHASE / STATUS: 10 — COMPLETE for this rendering fix, awaiting human acceptance.
PLAYER-VISIBLE CHANGE: Far islets stand in their sea: their shores fade into the horizon mist together with the water
  around them, and their hills and pines rise out of it. The main island, near islets and the soft sea-sky horizon
  look as before.
VISUAL EVIDENCE: build/verification/haze-seam/ (real Kool captures, HEAD 66cf9a7 worktree against this change)
  before-/after-1440x900 and before-/after-412x915: title, hero, low horizon, low turned, max zoom, max zoom low,
  back in. strip-03-low-turned.png (the screenshot's case: sandbar islet base) and strip-05-max-zoom-low.png crop the
  horizon at full resolution; phone-before-after.png tiles the phone frames. iOS and Android NOT CAPTURED.
CODE CHANGED: renderer lighting/Atmosphere.kt — aerial/hazeAt lose the sea flag; new seaMist (the horizon melt read at
  the point's foot on the sea, times exp(−height / AIR_MIST_HEIGHT 0.35); a foot hidden past the horizon takes the full
  melt). Kool HorizonBend.kool.kt aerial + seaMist (intermediates declared as vars: an inline expression was split out
  of order by Kool's expression pass and failed to compile), CoastalWater.kt call. Metal WorldShaders.metal aerial +
  seaMist + AirMistHeight.
BUILDS & TESTS: :renderer:jvmTest — 117/118 PASS; the 1 FAIL (DesktopEcologyUiTest
  compactInspectorDisclosesSettlementDetailsOnDemand, "Russet · Fox" not found) also fails on HEAD in a clean worktree.
  AtmosphereTest 9/9 PASS (new: shore-to-sea step < 0.05, peaks rise out of the mist, no stripe above the waterline,
  hull-down shores take the full mist; the new seam test failed first at 0.80). MetalClayParityTest PASS (AirMistHeight).
  lintKotlin PASS. :androidApp:assembleDebug, :webApp:jsBrowserDistribution, :iosKit:linkDebugFrameworkIosSimulatorArm64
  PASS; xcodebuild iosApp (simulator, Metal compiled) PASS. Simulation tests NOT RUN (simulation untouched).
SIMULATION / SAVE / BRANCH: untouched; rendering only.
PERFORMANCE: steps-perf.txt, 1440×900 offscreen, Apple M-series Mac, two runs each: renderer p50 after 12.4–14.2 ms,
  HEAD 10.2–14.2 ms; p95 15.9–16.0 ms both (60 fps cap). Android, iOS, web NOT MEASURED.
PLAYTEST: NOT TESTED beyond developer capture review.
DECISIONS / EXPERIMENTS: Decision Log "One air for land and sea"; E-G9.
KNOWN GAPS: Islets very near the horizon now show their lower slopes softened by the mist (intended, but worth an owner
  look at low cameras). Unhazed clay (placement pegs, selection rings, shaping brush, forage pools) stays unhazed; all
  sit within the 18-unit clear air. iOS/Android not captured live.
NEXT ACTION: Owner reviews strip-03-low-turned.png and strip-05-max-zoom-low.png; if islands should keep more colour at
  the waterline, lower AIR_MIST_HEIGHT (Atmosphere.kt and Metal AirMistHeight together) and re-run steps-horizon.txt.
PHASE APPROVAL: AWAITING
```

**Brand identity (2026-12-04, owner request):** The Forking Isle is integrated across the game and all four app shells. The approved prototype remains in `tools/brand/prototype/`.

```text
ACTIVE PHASE / STATUS: 10 — COMPLETE for the brand implementation, awaiting human acceptance.
PLAYER-VISIBLE CHANGE: The Forking Isle appears at launch, on the live title, in the final film beat and during island
  generation. It identifies the app on Android, iOS, Desktop and web. The HUD stays dedicated to play.
VISUAL EVIDENCE: build/verification/brand/
  Android Pixel 9 API 36, 1080×2424: android-launcher.png, android-themed.png, android-splash.png,
    android-title.png and android-island-loading.png.
  iPhone 18 Pro iOS 27.2, 1206×2622: ios-launcher.png, ios-splash.png, ios-opening.png (shared boot), ios-title.png.
  macOS: macos-dock-icon.png and macos-package-title.png (2240×1300), real Kool captures in desktop-1440 and desktop-412.
  Web Chrome, 1280×800: web-loader.png and web-title.png. The production bundle was served under /BranchWorld/.
    All icons, manifest and sharing image returned HTTP 200 beneath that path.
  contact-sheet.png compares the exported variants at 16, 32, 48, 64, 180 and 1024 px.
CODE CHANGED: Shared brand vectors and Compose painter, JVM exporter and BrandAssetsTest, native launcher/launch assets,
  web metadata and loading overlay, game title/boot/film/world loading, DESIGN.md and README.
BUILDS & TESTS:
  ./gradlew --offline --console=plain :desktopApp:exportBrand lintKotlin :simulation:jvmTest :shared:jvmTest
    :desktopApp:test :desktopApp:createDistributable :androidApp:assembleDebug :webApp:jsBrowserDistribution --continue
    — PASS. Local bundle: BranchWorld was launched via Launch Services and showed the custom icon in the Dock.
  ./gradlew --offline --console=plain :renderer:jvmTest --tests '*DesktopOpeningFilmUiTest'
    --tests '*DesktopAtlasCapture' --tests '*ViewportStatusTest' --rerun — PASS (9). Reused real 3D capture fixtures.
  xcodebuild -quiet -project iosApp/iosApp.xcodeproj -scheme iosApp -sdk iphonesimulator
    -destination 'platform=iOS Simulator,id=383BD6EC-F023-40EE-BD95-DB108A56834A' -derivedDataPath build/ios
    CODE_SIGNING_ALLOWED=NO INFOPLIST_KEY_UILaunchScreen_Generation=NO build — PASS.
  :desktopApp:exportBrand --args=--wordmark then :desktopApp:exportBrand — PASS, same outline and export hashes.
  BrandAssetsTest rejected a changed vector and same-size replacement PNG. Both originals were restored and it passed.
SIMULATION / SAVE / BRANCH: 109 simulation tests and 92 shared tests passed. Existing save and replay schemas were kept.
PERFORMANCE: NOT MEASURED for this slice. Live capture devices were a Mac, a Pixel 9 AVD and an iPhone 18 Pro simulator.
PLAYTEST: Developer walkthroughs covered the first-launch handoff, film skip/replay, renderer failure recovery,
  title layout and creation of a Fading Grove world on Android. Independent player testing NOT RUN.
DECISIONS / EXPERIMENTS: Keep the deep-sea icon, colour artwork at 32 px and above, and the plain Y-cut island at 16 px
  and on themed Android. A renderer startup error releases the splash to the menus and keeps the recovery message.
KNOWN GAPS: iOS dark and tinted assets were verified in the compiled catalog. The custom Home Screen appearance
  selections and Windows/Linux package builds were NOT RUN on this macOS host. The web manifest has no service worker.
NEXT ACTION: Review the 412 px and desktop title/film captures, then accept the existing Phase 10 gate if satisfied.
PHASE APPROVAL: AWAITING
```

**New world defaults (2026-12-04, owner request, not committed):** the New world page now opens on The Fading Grove with Wild life, and Wild sits left of Empty land (`HomeScreens.kt` `NewWorldScreen`). Tests that need an empty world tap "Empty land" (`DesktopEcologyUiTest`, `LivingSandboxDeviceTest`); `DesktopMenuScrollUiTest.newWorldPageStartsOnTheFadingGroveWithWildLifeFirst` checks the defaults and order and saves `build/verification/new-world-defaults/new-world-1280.png`. lintKotlin, :renderer:jvmTest (only the known DesktopEcologyUiTest inspector failure), :shared:jvmTest, :desktopApp:test and the Android test compile all pass.

**Steady paths, rules v16 (2026-12-04, owner: "when animals are in or near a river, they get stuck moving back and forth")**

```text
ACTIVE PHASE / STATUS: 11 IN PROGRESS; this fix is COMPLETE, not committed (branch main). The "fewer animals" change
  was discarded at the owner's request (working tree restored to the staged opening film).
PLAYER-VISIBLE CHANGE: in new worlds and behind the first-run title, animals walk round river bends, settle on one
  patch, rest properly and drink their fill instead of jittering between two cells; a cornered rabbit freezes.
VISUAL EVIDENCE: build/verification/opening/desktop-1440 (1440x900, v16 showcase; v15 pass kept in
  build/verification/ping-pong/opening-v15). Motion was judged by the probe; there is no video capture.
CODE CHANGED: core/RulesVersions.kt (STEADY_PATH_RULES_VERSION = 16); ecology/life/LifeGround.kt (steady flag, travel
  keeps the left cell in waypoint, backstep, steer skips it, true-path step before pausing); LifeRules.kt (v16 keeps
  waypoint; braving threat to drink or eat); PreyBehaviour.kt (cornered flee holds); EverydayNeeds.kt (keep patch on
  the way; rest until 360); LifeTuning.kt; EcologyEngine, TimelineSaveCodec (schema 14), WorldCode; shared
  IslandSessionKey and ProfileRepository make new worlds v16. Probe: simulation jvmTest PingPongProbe.
BUILDS & TESTS: lintKotlin PASS; :simulation:jvmTest 109/109 and :simulation:jsNodeTest 99/99 (new
  SteadyPathRulesTest: v16 at most 2 episodes in 3,000 ticks against more than 50 on v15, all species alive, save,
  restore, replay and WorldCode exact, hash pinned; v12–v15 pinned hashes unchanged); :shared:jvmTest and jsNodeTest
  PASS; :renderer:jvmTest only the known DesktopEcologyUiTest failure; :desktopApp:test 3/3.
SIMULATION / SAVE / BRANCH: v16 uses the existing serialized waypoint, so no new field. Old worlds keep their rules.
PERFORMANCE: JVM step p50 26–45 µs and p95 743–873 µs for v16, against 34–68 and 758–843 for v15 (Apple M-series,
  probe timing, two runs each).
PLAYTEST: NOT TESTED by hand; watch a new Wild world at 4x near the rivers (make desktop-fresh).
KNOWN GAPS: existing v15 worlds still show the jitter (fixing them would change their replays); a frightened animal
  can still go from cover to water a few times when thirst and fear are balanced (8 episodes in 36,000 island-ticks).
NEXT ACTION: owner check in a new Wild world; then continue Phase 11.
PHASE APPROVAL: AWAITING
```

**Opening film (2026-12-04, owner brief)**

```text
ACTIVE PHASE / STATUS: 10 awaiting acceptance; the opening film is COMPLETE, not committed (branch main).
PLAYER-VISIBLE CHANGE: a first launch plays a 22 s film over the living showcase island (Sea 6 s, Life 6.5 s,
  Branches 5 s, Home 4.5 s) with the owner's copy, dawn-to-day light and twilight-to-island ambience, then sets the
  title down on the same view with "Create your first world" above a breathing New world. Skip/Escape/back skip,
  tap/Space/Enter/→ go on; returning players never see it; Settings → "Watch the opening again".
VISUAL EVIDENCE: build/verification/opening/{desktop-1440 (1440x900), desktop-1920 (1920x1080), phone-412 (412x915),
  reduced-1280 (1280x800, Reduce Motion)}: 00-veil, f01-f21 every 1.4 s, 30-title-settled, 31-tour-welcome.
  Desktop Kool offscreen via DesktopAtlasCapture ("opening" phase; run-capture.sh <out> [WxH] [steps] [fixture]).
  Android device, iOS simulator and web NOT CAPTURED.
CODE CHANGED: simulation WorldCamera (openingShot, titleDay, OpeningShot); renderer camera/OpeningFilm.kt (shot poses,
  shotLight, openingBlend), PreviewController.advanceOpening (holds player input while filming), CoastalLight titleDay,
  DioramaSession (film camera, relight) and iOS StageSession, PreviewHud settled(); WorldViewport.settled() on all
  four adapters; shared domain/onboarding/OpeningFilm.kt, ui/home/opening/OpeningFilmPlayer.kt + OpeningFilmHost.kt,
  composeResources opening.xml, IslandSessionKey.showcase (SHOWCASE_SEED, SHOWCASE_DAWN_TICK), WorldRepository (never
  saves or lists a showcase; pre-lives it), ShellState saver, App (title side, camera request, back skips the film),
  WorldEffects (showcase clock on the title, dawn ambience), Settings replay, title peg copy; DESIGN.md Opening film.
BUILDS & TESTS: ./gradlew lintKotlin PASS; :shared:jvmTest 203/203 PASS; :simulation:jvmTest 394/394 PASS;
  :renderer:jvmTest 275/276 (only the known DesktopEcologyUiTest.compactInspectorDisclosesSettlementDetailsOnDemand);
  :desktopApp:test 3/3; :shared:jsNodeTest 89/89; :shared:testAndroidHostTest 90/90; :androidApp:assembleDebug PASS;
  :renderer:compileKotlinIosSimulatorArm64 + :iosKit:compileKotlinIosSimulatorArm64 PASS; :webApp:compileKotlinJs PASS;
  :renderer:iosSimulatorArm64Test --tests *OpeningShot* 8/8. New: OpeningFilmTest (10), ShowcaseIslandTest (3),
  OpeningShotTest (8), DesktopOpeningFilmUiTest (5); DesktopOnboardingUiTest 7/7 with the new peg copy.
SIMULATION / SAVE / BRANCH: no rules changed; the showcase uses rules as any Wild world and is never written
  (ShowcaseIslandTest, DesktopOpeningFilmUiTest checks no showcase file). Profile gains the "opening" hint only.
PERFORMANCE: NOT MEASURED on device; the film adds one camera pose and one light per frame, and recomposes the App
  only per shot (derivedStateOf).
PLAYTEST: NOT TESTED with players; agent walkthrough via captures and UI tests only.
DECISIONS / EXPERIMENTS: E-O1 showcase seed 271828 (104729 burns at tick 240); E-O2 warmer dawn and larger captions;
  E-O3 climbing blends rise before pulling back.
KNOWN GAPS: one pine edges into the creature close-up on portrait phones; the subject is the liveliest animal near the
  basin but the shot does not yet follow it if it walks far; the dawn wash is a Compose overlay rather than sky colour;
  no device-frame-time capture; iOS/Android/web film not visually captured.
NEXT ACTION: owner review of build/verification/opening captures, then a hands-on run on the Pixel 9 AVD
  (fresh install) and the iOS simulator to watch the film and check frame time.
PHASE APPROVAL: AWAITING
```

**Haze back on by default (2026-12-03, owner: "make the default is on")**: `AIR_HAZE = true` (Metal `AirHaze = 1.0`);
the E-G8 air is restored and its seam test runs again. The switch stays so the haze can be turned off in one place
(Atmosphere.kt and WorldShaders.metal together; MetalClayParityTest checks they agree).

**Less fog (2026-12-02, owner: "reduce the fog")**

```text
ACTIVE PHASE / STATUS: 10 awaiting acceptance; this art pass is COMPLETE, not committed (branch planet).
PLAYER-VISIBLE CHANGE: the island and the far islands keep their own greens and the sea stays blue far out; only the
  open sea, in the last few degrees under its horizon, melts into the sky. Rain and storm still thicken the air.
VISUAL EVIDENCE: build/verification/fog/: before-after-*.png (title, hero, low horizon, max zoom, max zoom low),
  before-after-horizon-detail.png, before-after-day-cycle.png (rows 1-2 before, 3-4 after), after-desktop-1440x900,
  after-phone-412x915, after-desktop-day-cycle-2x, after-ios-simulator/title.png. Android and web NOT CAPTURED.
CODE CHANGED: lighting/Atmosphere.kt (airAmount is the air path only; horizonMelt and Atmosphere.hazeAt; aerial(sea);
  AIR_CLEAR 18, AIR_THICKNESS 110/30/22, AIR_HORIZON_BAND 0.035 replaces AIR_GRAZE_POWER); HorizonBend.kool.kt aerial(sea),
  CoastalWater passes sea = true; WorldShaders.metal aerial(..., sea) used by seaSurface, AirHorizonBand,
  AirThicknessScale 128; StageData.ios.kt AIR_THICKNESS_SCALE 128; AtmosphereTest (far islet test, far shore clear),
  MetalClayParityTest; DESIGN.md Sky and air.
BUILDS & TESTS: lintKotlin, :renderer:jsNodeTest, :renderer:testAndroidHostTest, :shared:jvmTest, :simulation:jvmTest,
  :desktopApp:test, :androidApp:assembleDebug, :webApp:jsBrowserDistribution, :iosKit:linkDebugFrameworkIosSimulatorArm64
  PASS; xcodebuild iosApp PASS; :renderer:jvmTest 97 tests, 96 PASS, 1 FAIL (pre-existing
  DesktopEcologyUiTest.compactInspectorDisclosesSettlementDetailsOnDemand, fails identically on HEAD 152c778).
SIMULATION / SAVE / BRANCH: nothing under simulation/ changed.
PERFORMANCE: desktop p50 13.1 / 14.3 ms, p95 15.9 / 15.7 ms over two runs; draws 114-130; buffers 60 MB (unchanged).
PLAYTEST: NOT TESTED with players.
KNOWN GAPS: as below (river mouth and coastal land cells; Android and web captures).
NEXT ACTION: owner review of build/verification/fog/before-after-*.png.
PHASE APPROVAL: AWAITING
```

**Flat island, curving sea: sky, horizon and an endless sea (2026-12-02)**

```text
ACTIVE PHASE / STATUS: 10 awaiting acceptance; this art pass is COMPLETE, not committed (branch planet).
PLAYER-VISIBLE CHANGE: the world no longer reads as a square map in water. The island sits flat like a diorama; the
  open sea beyond curves gently down to a soft horizon under a sky (zenith, sun glow, dusk lilac, grey rain, night),
  and the far sea fades into that sky; a far ring of islands sits on it; foam follows curved coasts. Zoom stops at the
  island's own limits. The title shows the curved horizon and sky behind the island. The first version of this pass (a
  small globe with planet view) was rejected by the owner as "too globe" and replaced.
VISUAL EVIDENCE: build/verification/horizon/: before-desktop (baseline), planet-version-desktop (rejected globe),
  after-desktop-1440x900 (title, hero, low horizon, turned, max zoom, max zoom low, back in), three-way
  before-planet-after-*.png, after-phone-412x915, after-desktop-day-cycle-2x (dawn, midday, dusk, rain, night),
  after-ios-simulator/title.png (iPhone 18 Pro simulator, title only). Android and web NOT CAPTURED.
CODE CHANGED: renderer commonMain: geometry/HorizonBend.kt (flat core 13, rim radius 150, bend/unbend/normals,
  surfaceNormal, horizonDip, skySphere), lighting/Atmosphere.kt (sky, aerial, CoastalLight.atmosphere), WorldPalette
  SKY_ZENITH* roles, ClayLight (haze removed), camera/PreviewCamera (clipRangeFor, title pitch 0.64; otherwise as
  HEAD), TerrainGeometry (smooth coastal sea along the foam band, shared tile lattice, open-sea rings to 130,
  seaBackstop), Archipelago (far ring of ten islands after the near ring). GroundPicking and PreviewController are
  back to HEAD. koolMain: HorizonBend.kool.kt, SkyDome, ClayShader, CoastalWater, InlandWater, IslandMesh (UnlitTint,
  backstop, culling off only for sea and islets), IslandScene (look), DioramaSession, FireDetails, ShapingDetails,
  ThoughtSignMeshes, LocalDetails. iOS: WorldShaders.metal (horizonBend/seaBend/scarBend and every sway, flame, smoke
  and river modifier bend; aerial; skySurface), RealityWorldStage.swift (clip planes, sky material),
  WorldStage.setCamera(near, far), StageData texels 13–14 carry the air, StageSession adds the sky ball and backstop.
  DESIGN.md World Art: diorama on an endless sea; sky and air.
BUILDS & TESTS: lintKotlin, :renderer:jsNodeTest, :renderer:testAndroidHostTest, :shared:jvmTest,
  :simulation:jvmTest, :desktopApp:test, :androidApp:assembleDebug, :webApp:jsBrowserDistribution,
  :iosKit:linkDebugFrameworkIosSimulatorArm64 PASS (exit 0); xcodebuild iosApp (simulator, Metal compiled) PASS;
  :renderer:jvmTest 96 tests, 95 PASS, 1 FAIL, DesktopEcologyUiTest.compactInspectorDisclosesSettlementDetailsOnDemand, which
  fails identically on HEAD 152c778 (pre-existing). New tests: HorizonBendTest, AtmosphereTest,
  TerrainGeometryTest.theSeaIsRoundAndReachesPastTheHorizon, a low far camera in GroundPickingTest, MetalClayParityTest
  horizon and air constants.
SIMULATION / SAVE / BRANCH: nothing under simulation/ changed; :simulation:jvmTest replay pins unchanged.
PERFORMANCE: E-G6: desktop p50 14.1–14.6 ms / p95 16.0 ms against HEAD 13.8 / 15.8 (60 fps cap); draws 96–112 →
  114–130; buffers 45 → 60 MB. Android, iOS, web NOT MEASURED.
PLAYTEST: NOT TESTED with players; agent walkthroughs only (desktop and phone capture scripts).
DECISIONS / EXPERIMENTS: flat island with curving far sea replaces the globe (Decision Log); E-G5 radius 150, E-G7
  haze 55/6, E-G3 coastal sea split, E-G6 frame cost.
KNOWN GAPS: the developer-only KayKit village models (VillageModels, PBR) are not bent (they stay on the flat island,
  so this is harmless); the river mouth's cut-away edge and coastal land still step along cells; Android and web NOT
  CAPTURED; frame cost about 0.5 ms above HEAD; dusk glow shows only when the camera faces the sun; the capture harness
  cannot shoot at 8× (the Compose test never idles), so day sets use 2×.
NEXT ACTION: owner review of build/verification/horizon/before-planet-after-*.png; then capture on the Pixel 9 AVD and
  in Chrome, and decide whether to smooth the river mouth and coastal land cells.
PHASE APPROVAL: AWAITING
```

**Early-save fix: new worlds left in their first minutes reopen (2026-12-02)**

```text
ACTIVE PHASE / STATUS: 10 awaiting acceptance. Fix COMPLETE, not committed (branch feature/tales).
PLAYER-VISIBLE CHANGE: a new world saved before its first shower (tick < 300) reopens as it was. Before, its save failed the
  load check, the slot was set aside as unreadable and Continue opened a fresh, empty island.
VISUAL EVIDENCE: NOT CAPTURED (load-check fix; covered by the Desktop UI test).
CODE CHANGED: simulation engine/EcologyEngine: one openingEnvironment() for both opening-spell checks, draining 1 per ten
  ticks under rules v15 (2 before), as Environment.at does since the gentler climate. New test
  LivingClimateRulesTest.aGentleClimateWorldSavedBeforeItsFirstShowerReopens (ticks 46 and 299).
BUILDS & TESTS: ./gradlew --offline lintKotlin :simulation:jvmTest :shared:jvmTest :renderer:jvmTest
  --tests id.branchworld.renderer.DesktopOnboardingUiTest --continue: PASS (simulation 106, shared 79, onboarding 7 of 7,
  including the resume test that failed since rules v15). Simulation tests on Android, iOS and JS NOT RUN.
SIMULATION / SAVE / BRANCH: only the save check changed; no rule, encoding or replay hash. v3–v15 pins unchanged.
PERFORMANCE: NOT MEASURED (no runtime path changed).
PLAYTEST: NOT TESTED.
DECISIONS / EXPERIMENTS: root cause found by decoding the test's saved slot, which TimelineSaveCodec.restore rejected at
  validateLivingState's opening-weather check.
KNOWN GAPS: none known for this fix.
NEXT ACTION: as in Engagement slice 1 below.
PHASE APPROVAL: AWAITING
```

**Engagement slice 1: Tales, skip-ahead and seeded names (2026-12-02)**

```text
ACTIVE PHASE / STATUS: 10 awaiting acceptance (Phase 13 groundwork). Engagement slice 1 COMPLETE, not committed (branch feature/tales).
PLAYER-VISIBLE CHANGE: Tales such as "Finch still can't catch Kestrel: 3 escapes", "Fern is the last fox on the island" and
  "Down to 18, the rabbits have recovered to 44" lead the moment cards (also at 8×) and the top three sit in a Tales section of
  What happened with Show me and Why?. A ⏭ peg watches at 8× until something happens, then drops to 1× on the animal involved, or
  stops with "Two quiet days passed"; changing speed or pausing cancels it. Each world has its own cast of names; seeded islands
  get generated names (e.g. "Reedholm") instead of "An untold island".
VISUAL EVIDENCE: build/verification/studio-art/{tales-desktop,tales-long-2} (Desktop GPU harness 1440×900),
  studio-art/tales-phone (412×915). Pixel 9 AVD, iOS and web NOT CAPTURED.
CODE CHANGED: new shared domain/tales (Tale, TaleSifter, SkipAhead), domain/names (CreatureNames, IslandNames),
  ui/world/history/TaleText and values/tales.xml; edits to MomentCards, LivingWorldHud, LivingHud, HistoryUi, WildlifeInspector,
  WorldNames, WorldScreen(State), IslandGuide, HomeScreens, StoryScreens, GameIcons, App, strings.xml and .editorconfig
  (LocalCreatureNames allowed). simulation/ unchanged. Tests: TaleSifterTest, SkipAheadTest, CreatureNamesTest (18 new).
BUILDS & TESTS: ./gradlew lintKotlin PASS; :shared:jvmTest PASS (79); :simulation:jvmTest PASS (105, golden hashes unchanged);
  :androidApp:assembleDebug, :shared:compileKotlinIosSimulatorArm64, :shared:compileKotlinJs PASS. The capture script reports a
  one-minute timeout after the last screenshot; every screenshot was written and is valid.
SIMULATION / SAVE / BRANCH: no rules, save schema or world-code change; tales and skip-ahead only read the chronicle.
PERFORMANCE: sifting about 3 µs per call on the Apple M4 JVM (E-T1). Frame cost NOT MEASURED.
PLAYTEST: scripted Desktop and phone-size walkthroughs only. Independent playtest NOT RUN.
DECISIONS / EXPERIMENTS: Engagement roadmap, Tales as projection, seeded names (Decision Log); E-T1, E-T2 (Experiment Ledger).
KNOWN GAPS: existing worlds' animals are renamed once (names were never stored). Tales see only the last 96 chronicle events and
  32 milestones per world, so older stories drop out. Tales do not yet appear when comparing histories. English only.
NEXT ACTION: commit feature/tales after the owner reviews it, then start the varied-endings slice: run LivingLandSurvey for
  outcome classes at day 20 and 40 across the fixed seed set as the baseline before any rules v16 change.
PHASE APPROVAL: AWAITING
```

**Manual tour progress (2026-12-02)**

```text
ACTIVE PHASE / STATUS: 10 awaiting acceptance. Manual tour progress COMPLETE.
PLAYER-VISIBLE CHANGE: Next appears beside Skip tour on all ten activity notes. The activities still advance the tour automatically.
VISUAL EVIDENCE: build/verification/tour-next/{desktop,phone}, Kool captures at 1440×900 and 412×915 with Timeline open and closed.
CODE CHANGED: shared onboarding TourMachine, FirstWorldTour, FirstWorldTourHost, TourNotes and onboarding strings. Shared and Desktop tests.
BUILDS & TESTS: ./gradlew --offline --console=plain lintKotlin :shared:jvmTest :androidApp:assembleDebug :renderer:jvmTest
  --tests id.branchworld.renderer.DesktopOnboardingUiTest --continue. Lint, shared JVM (61 tests) and Android build PASS.
  Desktop onboarding 6 PASS, 1 FAIL. The existing resume test expects two rabbits after reopening and sees zero, as on the baseline.
SIMULATION / SAVE / BRANCH: profile progress round-trip PASS. Manual UI walkthrough kept the world paused at its original tick with zero placements.
PERFORMANCE: NOT MEASURED.
PLAYTEST: scripted Desktop walkthroughs at 1280×800 and 412×915. Independent playtest NOT RUN.
DECISIONS / EXPERIMENTS: Next advances a note even if its activity is incomplete. An automatic advance cancels a press on the previous note.
KNOWN GAPS: the Desktop resume assertion failed here; fixed 2026-12-02 (see Early-save fix). Android, iOS and web runtime
  checks for this change were NOT RUN.
NEXT ACTION: run the first-world tour on the Pixel 9 AVD and verify Next and Skip tour in portrait with Timeline open.
PHASE APPROVAL: AWAITING
```

**Gentler climate (2026-12-02)**

```text
ACTIVE PHASE / STATUS: 10 unchanged (awaiting acceptance); rules v15 gentler climate COMPLETE, not committed (branch cozy-art)
PLAYER-VISIBLE CHANGE: new worlds rain about one shower a day (16% of the time, was ~50%), with long dry spells between; rivers and
  meadows stay nearly as full and music plays more often. Existing worlds keep their old weather.
VISUAL EVIDENCE: build/verification/studio-art/rain-v15 (Desktop GPU harness 1440x900, new Wild world at 2x for ~2 days: rain in 1
  of 4 shots). Android, iOS and web NOT CAPTURED for this change (same shared rules).
CODE CHANGED: simulation core/RulesVersions (LIVING_CLIMATE_RULES_VERSION = 15), ecology/environment/Environment (v15 spells, soak
  and drain, longestSpell), engine/EcologyEngine (v15 start, watershed range, at(tick, rules), validators), save/TimelineSaveCodec
  (schema 13), save/WorldCode (rules 15); shared IslandSessionKey and ProfileRepository (new worlds use v15). Tests:
  LivingClimateRulesTest (new); LivingLandSurvey tallies rain, recharge and fires and defaults to v15.
BUILDS & TESTS (all PASS): ./gradlew lintKotlin; :simulation:jvmTest 105, :simulation:jsNodeTest 96,
  :simulation:testAndroidHostTest 96, :simulation:iosSimulatorArm64Test 96, :shared:jvmTest 58, :shared:jsNodeTest 55,
  :shared:testAndroidHostTest 56, :desktopApp:test 3.
SIMULATION / SAVE / BRANCH: v15 pin 7d2c2e0c73fb22b9 identical on JVM, JS, Android host and iOS; save, restore, replay and share code
  exact; every v3–v14 pin and save shape unchanged.
PERFORMANCE: no change to step cost expected (same work per tick); NOT MEASURED.
PLAYTEST: NOT TESTED by a person.
DECISIONS / EXPERIMENTS: Decision Log "Rules v15: one shower a day"; E-C1 runs 1–3.
KNOWN GAPS: mixed set-downs at day 20 keep all kinds 7 points less often than v14; a v15 world cannot be opened by an older build
  (reported as a newer save, as designed).
NEXT ACTION: the owner plays a new world for a few days and judges the rain; if still too wet or too dry, tune gentleSpell() and
  re-run E-C1 (echo "24000 36 15" > build/verification/studio-art/survey.txt; ./gradlew :simulation:jvmTest --tests '*LivingLandSurvey*' --rerun).
PHASE APPROVAL: AWAITING
```

**Cosy miniature art pass (2026-12-02)**

```text
ACTIVE PHASE / STATUS: 10 unchanged (awaiting acceptance); cosy art pass COMPLETE for living worlds (Desktop + Android seen), not committed (branch cozy-art)
PLAYER-VISIBLE CHANGE: the whole island is redrawn as a cosy handmade miniature. Rounded rabbits, foxes, wolves and deer with big heads,
  glossy eyes and soft colours breathe, blink, flick ears and tails, trot or hop, gallop, lie down, curl up to sleep, sit up when alarmed
  and howl. Plump tiered conifers and puffy round trees (with the odd blossom or golden crown), pebble stones with moss, pastel flowers,
  toadstools, rounded bushes with berries, grassy warren mounds and rocky dens. Lush meadows, clay banks, aqua water with a white foam
  rim, a pastel sky, and one soft matte light. Ghosts of the other history are the same animals, washed in their tint.
VISUAL EVIDENCE: build/verification/studio-art/cozy-0 (before), cozy-1a..3b (iterations), cozy-4 (title, close, rabbit, deer, fox, wide,
  survey at dusk), cozy-4p (wolf, fox, deer, rabbit portraits), perf-new (Desktop GPU harness 1440x900, Apple M4).
  Android Pixel 9 AVD 1080x2424: studio-art/android/cozy-1 (title at night, world at night, world in the morning).
  iOS: xcodebuild succeeded (Metal compiled); NOT CAPTURED. Web: :webApp:jsBrowserDistribution built; NOT CAPTURED (headless Chrome
  screenshot was not permitted in this session).
CODE CHANGED: renderer/commonMain: creature/CritterDesign, creature/CritterAnimation (new); geometry/WorldPalette, TreeShapes (new);
  ShapeBuilder (smooth surfaces, ellipsoid, blob, lathe, tube, transforms, paint); TerrainGeometry (palette, smooth shading, clay banks,
  sea colours); LandscapeGeometry (pebbles, blooms, toadstools, grass and reed colours); LifeShapes (tufts, bushes, sapling, worn ground,
  warrens, dens); EffectsGeometry (stumps, smoke, storm clouds, rig ghosts); PinePlacement, Archipelago (tree variants);
  lighting/ClayLight (new), CoastalLight (pastel haze); motion/CreatureMotion (gait instead of clips).
  koolMain: ClayShader (new), CreatureModels (instanced rigs), PineForest (shared trees), ForageMeshes, LifeDetails, LandscapeDetails,
  FireDetails, ShapingDetails, IslandScene, DioramaSession on clay; CoastalWater and InlandWater restyled.
  iosMain + iosApp: StageSession (rig entities, shared trees, clay materials), StageData (16 lighting texels), StageIds (helpers kept),
  StageModels removed; WorldShaders.metal clay() and water; RealityWorldStage 16×1 lighting texture.
  Removed: Cube Pets and Kenney pine runtime files, DioramaAsset, CreatureCoat, coat shaders. Docs: DESIGN.md World Art, docs/ASSETS.md.
  Tests: CritterRigTest, RoundedShapesTest, ClayLightTest, MetalClayParityTest (new); CreatureMotionTest, GhostFigureTest,
  DioramaAssetsTest, GltfReaderAssetsTest updated; CreatureCoatTest, MetalCoatParityTest removed. The capture harness now prints
  frame timings (DevLog forced during captures).
BUILDS & TESTS (all PASS): ./gradlew lintKotlin; :renderer:jvmTest 81, :renderer:jsNodeTest 47, :renderer:iosSimulatorArm64Test 48,
  :simulation:jvmTest 103, :simulation:jsNodeTest 94, :simulation:testAndroidHostTest 94, :shared:jvmTest 58, :shared:jsNodeTest 55,
  :shared:testAndroidHostTest 56, :desktopApp:test 3; :androidApp:assembleDebug, :webApp:jsBrowserDistribution,
  :renderer:compileKotlinIosSimulatorArm64, xcodebuild iosApp (simulator). NOT RUN: connectedDebugAndroidTest.
SIMULATION / SAVE / BRANCH: no simulation file changed; every replay pin passes on JVM, JS and Android host.
PERFORMANCE: Apple M4 Desktop, same scene: p50 13.6 -> 13.2 ms, p95 15.9 -> 16.0 ms, draws 187-207 -> 96-112, textures 13.4 -> 7.5 MB.
  Pixel 9, iOS, web NOT MEASURED. Animals are <= 1,600 triangles, trees <= 800.
PLAYTEST: NOT TESTED by a person.
DECISIONS / EXPERIMENTS: Decision Log rows from "Cosy handmade-miniature art direction" to "Runtime model files"; ART-1..3.
KNOWN GAPS: iOS and web not seen; legacy story villages and villagers still use KayKit glTF under Kool PBR, so they do not match the new
  light; no per-animal colour variation; the Xcode "Copy Diorama Assets" phase still bundles the legacy models iOS never draws;
  flames keep their old colours; conifer tiers show faint facets very close up.
NEXT ACTION: capture the iOS simulator (title, a Wild world, a close animal) and the web build in Chrome at 1440x900 and 390x844, and
  compare with cozy-4; then ask the owner to judge the look and the animals' motion in play.
PHASE APPROVAL: AWAITING
```

**Grass and coats (2026-12-01)**

```text
ACTIVE PHASE / STATUS: 10 unchanged (awaiting acceptance); grass and coats fix COMPLETE (Desktop + Android seen), not committed
PLAYER-VISIBLE CHANGE: the Grass tool shows grass (a tuft clump that rises and grows), never a tree; rabbits light cream,
  wolves dark charcoal, deer warm chestnut brown, foxes bright golden orange, distinct close up and at survey height.
VISUAL EVIDENCE: build/verification/studio-art/grass-1, coats-3..6 (coats-6 = fox vs deer) (Desktop GPU harness, 1440x900, Cairnwater
  Wild + 3 wolves + 2 grass + 1 tree; close, mid and survey). Before: coats-2. iOS: app built and launched on the iPhone 18 Pro
  simulator (title only); the world was NOT CAPTURED (no Simulator GUI in this Xcode and no tap tool). Android: Pixel 9 AVD
  1080x2424, build/verification/studio-art/android/grass-coats-1 (cream rabbits, charcoal wolves, red-brown deer, orange fox;
  a planted tree as a sapling; sown grass as a tuft clump, before/after at the tapped cell); android/fox-deer-1 (same paused
  moment before/after: deer rust → chestnut, fox rust → bright orange). Web: NOT CAPTURED (same Kool code).
CODE CHANGED: renderer geometry LifeShapes (drawnAsSapling, showsTufts, forageTufts), new CreatureCoat; Kool ForageMeshes,
  Creatures.wildlifeCoat; iOS StageForage; iosApp WorldShaders.metal coat(); simulation TimelineExplorer metrics (saplings =
  planted trees). Tests: PlantedForageTest, CreatureCoatTest, MetalCoatParityTest (jvm), LifeRulesTest grass case,
  DesktopLivingSandboxUiTest grass step.
BUILDS & TESTS (all PASS): ./gradlew lintKotlin; :simulation:jvmTest 103, :simulation:jsNodeTest 94,
  :simulation:testAndroidHostTest 94, :shared:jvmTest 58, :shared:jsNodeTest 55, :shared:testAndroidHostTest 56,
  :renderer:jvmTest 72, :renderer:jsNodeTest 38, :renderer:iosSimulatorArm64Test 39 (after the fox/deer change), :desktopApp:test 3;
  :androidApp:assembleDebug, :webApp:jsBrowserDistribution, :desktopApp:compileKotlin,
  :iosKit:linkDebugFrameworkIosSimulatorArm64, xcodebuild iosApp (simulator, Metal shaders compiled).
SIMULATION / SAVE / BRANCH: no rule, command or save change; replay pins untouched. EcologyMetrics.saplings is derived only.
PERFORMANCE: sown grass adds no measurable step cost (1,500 ticks, 4 rabbits: 45 ms without, 47 ms with; Apple M4 JVM probe,
  not kept). Kool redraws a tuft mesh each frame only while a patch in it is sprouting (0.35 s).
PLAYTEST: NOT TESTED by a person.
DECISIONS / EXPERIMENTS: Decision Log "Sown grass is drawn as grass", "Species coats from one palette"; C-3, C-4, G-2.
KNOWN GAPS: coat lifts compensate Kool's ACES; iOS has no tone curve, so its rabbits may be whiter and wolves a step lighter
  (estimate, not seen). In DesktopLivingSandboxUiTest, planting anything (grass or tree, so not this fix) before running 8x makes
  the later waitForIdle after "Look" never settle; the grass step therefore runs paused at the end. Cause not found.
  On the Pixel 9 AVD (192 MB heap cap), creating a new world while the title's day-6 world was loaded reached 191/192 MB and the
  app was killed (OutOfMemoryError); HEAD and this build use the same heap (~82 MB in a world), so it predates this fix.
NEXT ACTION: capture a Wild world with wolves and sown grass on the iPhone 18 Pro simulator (needs Simulator.app or an XCUITest)
  and tune CreatureCoat lifts for Metal if iOS differs; investigate the title -> New world heap spike on the Pixel 9 AVD
  (release the title world before creating one); then the 8x waitForIdle stall with a planted patch
  (DesktopLivingSandboxUiTest, plant before tap("Play")).
PHASE APPROVAL: AWAITING
```

**Kotlin conventions (2026-12-01)**

```text
ACTIVE PHASE / STATUS: 10 unchanged (awaiting acceptance); conventions refactor COMPLETE, not committed (branch kotlin-conventions)
PLAYER-VISIBLE CHANGE: none intended; captures and tests confirm it
VISUAL EVIDENCE: build/verification/conventions/head/ (clean HEAD) vs after/ (refactor), desktop GPU captures 1440x900, bigger-island fixture.
  HUD zones identical; differences are animal and water positions within the run-to-run noise of two HEAD runs.
  iOS: title menu on the iPhone 18 Pro simulator after the entry-point rename.
CODE CHANGED: .editorconfig, config/detekt/detekt.yml, root build.gradle.kts (lintKotlin), libs.versions.toml, quality.yml, web.yml,
  iosApp ContentView.swift (MainViewController_iosKt.mainViewController), AGENTS.md 5.1; every module reformatted;
  503 constants renamed to SCREAMING_SNAKE_CASE; until -> ..<; platform suffixes (.kool.kt, .skiko.kt, .ios.kt, .js.kt, .android.kt, .jvm.kt);
  long rule functions split (LifeTick, FireTick, SiteWork, StepInputs, EchoComparison, ...); Compose screens split into scoped composables.
BUILDS & TESTS: PASS ./gradlew lintKotlin (0 ktlint, 0 Detekt); PASS :simulation:jvmTest/jsNodeTest :shared:jvmTest/jsNodeTest/testAndroidHostTest
  :renderer:jvmTest/jsNodeTest :desktopApp:test (460 tests, same counts as baseline-counts.txt); PASS :androidApp:assembleDebug,
  :webApp:jsBrowserDistribution, :iosKit:linkDebugFrameworkIosSimulatorArm64, xcodebuild iosApp (simulator); NOT RUN connectedDebugAndroidTest.
SIMULATION / SAVE / BRANCH: all pinned replay hashes, terrain digests and save-shape fixtures pass on JVM and JS
PERFORMANCE: NOT MEASURED (index loops kept in per-frame paths; no allocation added to hot loops)
DECISIONS: Kotlin conventions win over the Compose PascalCase constant style (owner's choice); suppressions only as listed in AGENTS.md 5.1
KNOWN GAPS: LocalClipboardManager deprecation kept (needs a ClipEntry per platform); Android device tests not run on the AVD
NEXT ACTION: review the diff (git diff --cached --stat), commit on kotlin-conventions, then continue Phase 10 acceptance
```

#### Finishing pass (owner request, 2026-12-01)

```text
ACTIVE PHASE / STATUS: 10 awaiting acceptance; studio pass PARTIAL → every open item built; device and human checks remain
PLAYER-VISIBLE CHANGE: wolves set down survive far more often; signs over alarmed, hunting, courting, sleeping and howling
  animals; ghosts shaped like their kind; deer dark chestnut; grass thins where grazed; quieter animal cues; a two-row phone
  dock; developer options hidden; Watch mode; a Field journal on the title; the switch line and scrubber overlap fixed.
VISUAL EVIDENCE (Desktop, 1440×900 GPU harness unless noted): build/verification/ui-fix (switch, scrubber; Compose 720×1000),
  build/verification/ui-polish (dock 412×915, 360×780, 1440×900; Compose), studio-art/coats-1..2, signs-1..3, grazing-1..2,
  watch-1, journal-1. Pixel 9 AVD, iOS and web: NOT CAPTURED. The species-ghost capture (fixture-ghosts) hung in the
  harness's comparison flow and was stopped: ghosts NOT CAPTURED (geometry covered by GhostFigureTest).
CODE CHANGED: rules v14 pack hunting (EverydayNeeds, LifeRules, LifeTuning ScentRefresh); exact step optimisations (LifeState,
  LifeGround, LifeStep, EverydayNeeds, PreyBehaviour); renderer geometry ThoughtSigns, ghostFigure, wildTufts, deer coat
  (Kool + Metal); Kool ThoughtSignMeshes, iOS StageSigns; shared DevLog, ViewportMessage, historyTitle, WatchDirector,
  FieldJournal, JournalScreen, settings developer/behaviourSigns, two-row dock; generate_life.py levels.
BUILDS & TESTS (all PASS): :simulation:jvmTest 102, :simulation:jsNodeTest 93, :simulation:iosSimulatorArm64Test 93,
  :simulation:testAndroidHostTest 93, :shared:jvmTest 58, :shared:jsNodeTest 55, :shared:testAndroidHostTest 56,
  :renderer:jvmTest 63, :renderer:jsNodeTest 30, :desktopApp:test 3; then :androidApp:assembleDebug,
  :webApp:jsBrowserDistribution, :iosKit:linkDebugFrameworkIosSimulatorArm64 (exit 0).
SIMULATION / SAVE / BRANCH: every pin v3–v14 unchanged by the step optimisations; v14 pack pin re-pinned to 021006ac9dfae947
  (main v14 pin unchanged); a new check that every pack hunt starts with a rested leader (fails if the rule is removed).
  Profiles gain additive fields (developer, behaviourSigns, journal); older profiles decode (GameSettingsTest).
PERFORMANCE: Apple M4 JVM, v14 at every limit (~215 animals): step p50 353–498 µs, p95 1.6–1.9 ms (was 666–1,224 µs and
  2.0–2.9 ms). Still over the 400 µs p95 budget; the rest is shortest-path field builds. Pixel 9 NOT MEASURED.
PLAYTEST: NOT TESTED by a person; animal cue levels NOT HEARD.
DECISIONS / EXPERIMENTS: Decision Log rows from "v14 hungry packs hunt by day" to "Field journal"; E-L6 G1–G4, E-L7, E-L8,
  C-2, S-1, A-1, G-1, U-1, W-1, J-1.
KNOWN GAPS: the 40-day soak (E-L8) shows rabbit boom-and-starve crashes wiping out small groups (all kinds together at day
  40 in 17% of no-wolf worlds; wolves 5–12%); step p95 over budget; journal entries open the world, not the exact moment;
  sign kinds other than alarm not seen in a capture; ghosts not captured; no Android/iOS/web captures of the new UI.
NEXT ACTION: soften rabbit booms in v14 (litters by forage per head, worn-ground recovery) and re-run the 40-day survey
  (`echo "48000 36 14" > build/verification/studio-art/survey.txt` + `./gradlew :simulation:jvmTest --tests
  '*LivingLandSurvey*' --rerun`); then capture the dock, signs and journal on the Pixel 9 AVD and Chrome; ask the owner to
  listen to the animal cues and play with Watch mode.
PHASE APPROVAL: AWAITING
```

#### Studio pass (owner request, 2026-11-30) — iterations 1–3 and moment cards

```text
ACTIVE PHASE / STATUS: 10 awaiting acceptance; studio pass PARTIAL (Desktop verified; device runs NOT RUN)
PLAYER-VISIBLE CHANGE:
  - The island now reads as a place: heath uplands with heather and moss, rock cliffs, rounded rivers and shores,
    granite boulders, a deeper sea and crisper colour across the mid-ground.
  - Wolves, foxes, rabbits and deer are told apart at a glance.
  - Two histories: compare shows both futures. The shorter history lives on by itself, a graph per kind of animal
    follows both histories, a sentence says the biggest difference at the moment on view, and glowing figures mark
    animals that live only in the other history.
  - The timeline speaks of histories, not branches or ticks. "What happened" opens with a population graph.
  - Moment cards ("Wolves formed a pack", "Alder raised a first litter") appear as the world makes them, with Watch.
VISUAL EVIDENCE: build/verification/studio-art/{baseline,relief-1..7,life-1,compare-1..4,moments-1} (Desktop 1440x900,
  real Kool frames under the App, Apple M4). Android, iOS and web NOT CAPTURED.
CODE CHANGED:
  - renderer: geometry/DisplayRelief (new), TerrainGeometry (paint, relief, diagonals), IslandGeometry.heightAt,
    LandscapeGeometry (boulders, water bed on the relief), EffectsGeometry (ghost animals), lighting/CoastalLight,
    motion/CreatureMotion sizes, scene/CoastalLight + InlandWater haze, life/Creatures coats, LivingEcho and iOS
    StageEffects show ghost-only echoes, WorldShaders.metal (haze, coats).
  - simulation: projection/PopulationHistory (new), LivingEchoProjection (EchoCreature), TimelineExplorer,
    timeline/Timeline (populationStretches, liveOn, adopt, LiveOnRequest, LivedOn, RootBranchName).
  - shared: domain/session/PopulationTracing (new), BranchComparing.matchHistories, ComparisonView.livingOn;
    ui/world/history/PopulationGraph (new), HistoryUi graph, echo/LivingEchoUi (two-histories graph, sentence,
    ghost legend), hud/MomentCards (new), WorldNames BranchSummary.title(); strings, history.xml, life.xml and
    onboarding.xml wording.
BUILDS & TESTS: :simulation:jvmTest 95 PASS, :simulation:jsNodeTest 89 PASS, :shared:jvmTest 52 PASS,
  :shared:jsNodeTest 49 PASS, :renderer:jsNodeTest 25 PASS, :renderer:jvmTest 58 — DesktopTimelineUiTest updated
  to the new words and a load race fixed (awaitControl); both pass on rerun. Cross-target builds: see the next handoff
  update.
SIMULATION / SAVE / BRANCH: no rule or save format change; every earlier pin passes. New: PopulationHistoryTest,
  LiveOnTest (living on = playing on, then save and restore). Living on does extend a saved history's head, as playing
  would.
PERFORMANCE: NOT MEASURED. Population replay costs one replay per stretch on first open, then incremental.
PLAYTEST: NOT TESTED by a person.
RULES v14 (same session): see the Decision Log rows from "Rules v14, the living land" and E-L6. New worlds are v14;
  LivingLandRulesTest pins cbfd38cfd8a70d7a (re-pinned after the survey tuning; was 6f96d709aba2ee1d) and, for packs over ten days, 3748a93b4de44ecf, both identical on JVM, JS, iOS simulator and Android host, with save, replay and world-code round trips; worn ground
  appears only under v14. Desktop capture build/verification/studio-art/wear-1 shows bare grazed patches by day 3.
CROSS-TARGET (after the studio-pass UI work, before v14): PASS :androidApp:assembleDebug, :webApp:jsBrowserDistribution,
  :iosKit:linkDebugFrameworkIosSimulatorArm64, :desktopApp:test 3, :shared:testAndroidHostTest 50,
  :renderer:testAndroidHostTest 25. After v14: PASS :simulation:jvmTest 99, :simulation:jsNodeTest 92,
  :shared:jvmTest 52, :shared:jsNodeTest 49, :renderer:jvmTest 58, :renderer:compileKotlinIosSimulatorArm64.
ANDROID: Pixel 9 AVD (API 36) title and in-world screenshots of the new art, build/verification/studio-art/android
  (an older classic world: 40 rabbits pinned at the v12 cap).
UI FIX (2026-12-01): the timeline scrubber's day label was drawn on top of the track, because the panel wraps the
  scrubber in a Box (the tour anchor). TimelineScrubber now lays out its label, slider and marks in its own Column,
  and the track is a slim 6 dp bar that meets the thumb (Material 3's default 16 dp track left a gap). Capture:
  build/verification/ui-fix/scrubber-after.png (desktop, 720×1000). :shared:jvmTest 52, :renderer:jvmTest 58,
  :shared:testAndroidHostTest 50 PASS; JS compile PASS.
KNOWN GAPS: iOS and web not captured; tarn islands not captured; ghost shapes are generic; deer and fox are both warm-toned; in the capture harness, runs with comparisons end
  with a 1-minute UncompletedCoroutinesError after all shots are taken (harness only); Iteration 2.2–2.4 (behaviour
  signs, truthful vegetation, animal sounds), 5.2–5.3 (watch mode, field journal) and 6 (phone dock, developer
  section, hard-coded strings) not started; v14 needs multi-placement soaks and a step-budget measurement.
ANIMAL SOUND (same session): original synthesized cues wolf-howl, rabbit-thump and catch-scuffle
  (assets/audio/branchworld/generate_life.py, 22.05 kHz mono) as new WorldSound entries, played on all four
  platforms by the existing players. Triggers: any animal howling, any rabbit alarmed, a new Hunted chronicle event.
  Only during live play, never while seeking or comparing; each kind at most once per 9 s, 4 s and 2 s of real time.
  Heard by a person: NOT TESTED; volumes not measured against the ambience (the files peak at −8, −10 and −14 dBFS).
FULL RUN (2026-12-01, after the animal sounds, before the survey tuning): PASS :simulation:jvmTest 99,
  :simulation:jsNodeTest 92, :shared:jvmTest 52, :shared:jsNodeTest 49, :shared:testAndroidHostTest 50,
  :renderer:jvmTest 58, :renderer:jsNodeTest 25, :renderer:testAndroidHostTest 25, :desktopApp:test 3,
  :androidApp:assembleDebug, :webApp:jsBrowserDistribution, :iosKit:linkDebugFrameworkIosSimulatorArm64 (tasks whose
  inputs had not changed since the 2026-11-30 22:00 run were up to date). One earlier attempt failed FireTest's
  wall-clock replay floor on JS (1,093 ticks/s < 1,500) while every target built in parallel; alone it runs at
  12,000–13,700 ticks/s and passes.
SURVEY TUNING (same session, rules v14 only): a many-world survey (LivingLandSurvey, E-L6 survey, 39 worlds per
  setting) replaced single-island runs. Foxes and lone wolves leave scarce rabbits alone, foxes eat less often,
  packs switch to deer, rabbits leave shrubs to deer, hungry wolves follow the scent of prey, packs set out only
  rested, and wolf litters follow prey. Fresh Wild worlds with no wolves keep rabbits, deer and foxes together to
  day 10 in 92% of worlds (was 58% of 12) and to day 20 in 66% (was 41%). With 3 wolves set down, all four kinds
  are alive at day 10 in 58–69% (was 33–41%). Wolves still die out by day 20 in about 80% of worlds.
  Pins: v14 cbfd38cfd8a70d7a (re-pinned) and a new ten-day pack pin 3748a93b4de44ecf; every v3–v13 pin unchanged.
  After the tuning, all PASS: :simulation:jvmTest 101 (the gated survey counts as one), :simulation:jsNodeTest 93,
  :simulation:iosSimulatorArm64Test 93, :simulation:testAndroidHostTest 93, :shared:jvmTest 52,
  :shared:jsNodeTest 49, :shared:testAndroidHostTest 50, :renderer:jvmTest 58, :renderer:jsNodeTest 25,
  :desktopApp:test 3. NOT RERUN after the tuning: :androidApp:assembleDebug, :webApp:jsBrowserDistribution,
  :iosKit:linkDebugFrameworkIosSimulatorArm64 (no API change; simulation compiled for every target by the tests
  above). In-game look at the new behaviour: NOT CAPTURED.
NEXT ACTION: find why hungry packs start so few hunts with prey within 40 cells (log, per hungry pack tick, whether
  any member sees prey and why a seen animal is not chosen), tune that in v14, and re-run
  `echo "24000 36 14" > build/verification/studio-art/survey.txt` + `./gradlew :simulation:jvmTest --tests
  '*LivingLandSurvey*' --rerun`; then measure the v14 step budget at the ceilings; listen to the animal cues; then
  behaviour signs over animals and the phone dock (Iteration 6).
PHASE APPROVAL: AWAITING
```

#### First-world tour (owner request, 2026-11-30)

```text
ACTIVE PHASE / STATUS: 10 — awaiting acceptance (unchanged); first-world tour — PARTIAL (Desktop verified; device runs NOT RUN)
PLAYER-VISIBLE CHANGE: A new player's title shows a "Start here" peg on a gently breathing New world block. Their first
  world opens with "A world of your own": Show me around, or I'll explore on my own. The tour then teaches by doing, each
  note set down above the dock (or beside an open panel) with the piece to use lit by a walnut dim and a breathing leaf
  ring: turn/zoom/slide the camera (ticking pegs, a drawn mouse or fingertips), set down two rabbits, choose Look and
  tap one, watch it decide for itself (Play if paused), plant a tree, set down a wolf and speed time, watch the rabbits
  react, open What happened, open the Timeline and drag back, then fork or close: "The world is yours". Skip at every
  step; Settings → Show the tour again (at once inside a world, or in the next world from the title). Progress is kept
  in the profile and resumes at the same step; players who already had worlds are not interrupted.
VISUAL EVIDENCE: build/verification/onboarding/desktop/01–14 (1440x900) and phone/01–14 (412x915), real Kool frames under
  the App on an Apple M4 (Vulkan). Android device, iOS simulator and web NOT CAPTURED.
CODE CHANGED:
  shared domain/onboarding: Tour.kt (reusable TourMachine, TourProgress, TourStep/TourPart), FirstWorldTour.kt (facts,
  the 11 steps, cues); data PlayerProfile.onboarding, ProfileRepository settles existing players once ("tour-settled");
  ui/world/onboarding: TourSpotlight (anchors, spotlight, glow, gesture glyph), TourNotes, FirstWorldTourHost (facts
  from projection, clock, chronicle, timeline, camera travel; placement of notes); anchors on palette, time controls,
  Follow, What happened/Timeline pegs, scrubber, Fork; PegButton gains a modifier; old ToolHint/empty-island line quiet
  while guided; Settings replay; title glow; composeResources values/onboarding.xml; Platform.touchFirst.
  simulation projection: WorldPointer.travel/CameraTravel/CameraInput; CreatureLifePose.setDown (projection only).
  renderer: PreviewController reports hand camera moves (OrbitYaw/OrbitPitch named), touch and keys tagged.
  Tests: FirstWorldTourTest (13), TourProfileTest (3), CameraTravelTest (3), DesktopOnboardingUiTest (4: complete,
  skip + restart, resume after restart, replay from Settings); capture harness verbs pan/tapopen/respots/scrub;
  LivingSandboxDeviceTest and IosLivingSandboxUiTest decline the tour like a player.
BUILDS & TESTS (all PASS, logs build/verification/onboarding/gradle-full.log and gradle-android.log):
  :simulation:jvmTest 93, :simulation:jsNodeTest 87, :shared:jvmTest 52, :shared:jsNodeTest 49,
  :shared:testAndroidHostTest 50, :renderer:jvmTest 56 (incl. DesktopOnboardingUiTest 4 and every earlier Desktop UI
  test), :renderer:jsNodeTest 23, :renderer:testAndroidHostTest 23, :desktopApp:test 3, :androidApp:assembleDebug,
  :androidApp:compileDebugAndroidTestKotlin, :webApp:jsBrowserDistribution, :iosKit:linkDebugFrameworkIosSimulatorArm64,
  :renderer:compileTestKotlinIosSimulatorArm64. :renderer:compileAndroidMain first failed on a stale Kotlin incremental
  cache ("FqNames can't be derived ... TerrainGrid") and passed with -Pkotlin.incremental=false.
  NOT RUN: connected Android tests, iOS simulator tests, xcodebuild, a browser walkthrough.
SIMULATION / SAVE / BRANCH: no rule, save or hash changed (tour reads only). Profiles from before the tour decode with
  defaults (FirstWorldTourTest, TourProfileTest). The UI test asserts the tour created no animals of its own.
PERFORMANCE: facts are read only while the tour runs; NOT MEASURED separately.
PLAYTEST: NOT TESTED by a person; scripted mouse walkthroughs only.
DECISIONS / EXPERIMENTS: Decision Log rows "A first-world tour teaches by doing" and "Camera travel"; Experiment T-1.
KNOWN GAPS:
  1. No device run: Android touch (View-level CameraTouch under the Compose overlay), iOS and web not exercised with
     the tour; the touch gesture glyph has not been seen on a real touchscreen.
  2. The tour cannot point at a spot in the 3D world (no world-to-screen anchor); ground steps rely on the peg ghost.
  3. Closing the Timeline in the past ends the tour while viewing the past (by design: nothing is navigated for the
     player), which can leave a new player looking at an earlier moment.
  4. Thresholds and the 15 s hint delay are untuned; strings are English only.
NEXT ACTION: run `./gradlew :androidApp:connectedDebugAndroidTest` on the Pixel 9 AVD, then play the tour by touch on
  the emulator and the web build at 390×844; tune thresholds from a first real player session.
PHASE APPROVAL: AWAITING
```


#### Bigger island and archipelago (player request, 2026-11-26)

```text
ACTIVE PHASE / STATUS: 10 — awaiting acceptance (unchanged); bigger island + archipelago — PARTIAL (desktop verified)
PLAYER-VISIBLE CHANGE: New worlds (and the title island) are twice as wide and long: about 9,100–9,600 reachable
  cells against about 2,100–2,200, with more pines, stones and banks and room for twice the animals. Islets (wooded
  humps with pine stands, sea stacks, sandbars) ring every island out to the horizon as scenery. The camera pans
  across the larger island and pulls back to 32 units to see it whole. Existing worlds open unchanged.
VISUAL EVIDENCE: build/verification/bigger-island/shots/01–06 (Desktop 1440x900, real Kool frames under the App).
  Android/iOS/web NOT CAPTURED.
CODE CHANGED:
  simulation: terrain/TerrainGrid (new), TerrainMap carries its grid; WatershedGenerator is a class scaled by k;
  IslandGenerator accepts worldgen 3; regions, fire tiles, patch ids, navigation and WorldCode use the map's grid;
  core/RulesVersions LargeLifeRulesVersion 13 + LargeWatershedWorldgenVersion 3; life/LifeState LifeLimits;
  EcologyState derives v13 from the terrain key; TimelineSaveCodec schema 11; IslandEcology habitat lookup is a set
  (initial state 310 ms -> 6 ms on the large island; results unchanged).
  shared: new worlds and the title use LivingGallery (worldgen 3, rules 13); living keys default to WorldStart.Empty;
  island titles by seed; mini-map painted once into a bitmap.
  renderer: geometry/Archipelago (new); TerrainGeometry paintLand + multi-resolution sea; islets drawn on Kool
  (IslandMesh, PineForest) and iOS (StageSession); camera bound/farthest per island.
BUILDS & TESTS (all PASS): :simulation:jvmTest 93, :simulation:jsNodeTest 87 (v13 pins identical on JS),
  :shared:jvmTest 36, :shared:jsNodeTest 33, :renderer:jvmTest 49 (incl. all Desktop UI tests),
  :renderer:jsNodeTest 20, :renderer:testAndroidHostTest 20, :desktopApp:test 3, :androidApp:assembleDebug,
  :webApp:jsBrowserDistribution, :iosKit:linkDebugFrameworkIosSimulatorArm64. NOT RUN: xcodebuild, device tests.
SIMULATION / SAVE / BRANCH: all earlier pins unchanged. New: LargeIslandTest, LargeLifeRulesTest (v3 digests, v13 replay,
  save round trip, WorldCode, far-corner placement), TerrainGeometryTest archipelago + sea tests, PreviewCameraTest.
PERFORMANCE: E-L4. Over the 400 µs step budget on the large island (p95 ~0.9 ms soak, ~1.2–1.6 ms at the limits, M4).
PLAYTEST: NOT TESTED by a person.
DECISIONS / EXPERIMENTS: Decision Log rows from "The terrain grid is per map"; E-L4, E-L5, V-1.
KNOWN GAPS:
  1. Step cost (E-L4); Pixel 9 not measured.
  2. Android, iOS and web not captured; iOS islets use the same arrays but were not looked at.
  3. Tarn and Valley rocky uplands scale to large grey plateaus; the tarn's water edge shows tall translucent sides
     at hero distance.
  4. Desktop UI tests that assumed the title island was the Fading Grove story world now open the story first.
  5. An earlier attempt exists on branch temp/island (commit ec0721c, unmerged); untouched.
NEXT ACTION: distance-bounded octile fields for rules v13 (keep v12 exact), then capture Android (Pixel 9 AVD) and the
  web build.
PHASE APPROVAL: AWAITING
```

#### iOS — menu clipping and a RealityKit 3D world

```text
ACTIVE PHASE / STATUS: 10 — awaiting acceptance (unchanged); iOS renderer — COMPLETE for living worlds on the simulator
PLAYER-VISIBLE CHANGE: On iOS the title and world show the live 3D island (terrain, sea, rivers and lakes, pines,
  stones, flowers, grass, reeds, all four animals with their clips, placement pegs, the selection ring, warrens and
  dens, ground shadows, rain, fire with flames, smoke, scars and stumps, the dry storm and lightning, comparison
  echoes) instead of the flat drawn island; taps set animals down; worlds are kept between launches. Menu pages
  (New world, My worlds, stories) scroll fully clear of the status bar and home indicator on iOS and Android.
VISUAL EVIDENCE: iPhone 18 Pro simulator 1206x2622 screenshots in the session scratchpad: title before/after the
  padding fix, New world scrolled to top and bottom, title island vs the web build, in-world Heron Reach, a temporary
  build with synthetic fire, echo and rain. Not committed to the repository.
CODE CHANGED:
  shared ui/home/HomeRoute + MenuScreens: insets inside the menu scroll, status-bar fade.
  renderer: commonMain geometry/ (IslandGeometry, TerrainGeometry, LandscapeGeometry, EffectsGeometry, LifeShapes,
  PinePlacement, ShapeBuilder, Matrix), lighting/CoastalLight, motion/CreatureMotion, assets/gltf/ (GltfReader,
  ClipSampler); Kool moved to koolMain and now builds from those arrays; iosMain IosDiorama, WorldStage, StageFrames,
  stage/ (StageSession, StageModels, StageEffects, StageData); iosMain joins skikoMain for pointer input.
  iosKit (new module): the Shared framework, MainViewController(stage:), IosWorldSaveStore over Application Support.
  iosApp: World/RealityWorldStage.swift, World/WorldShaders.metal, ContentView passes the stage; the Xcode build calls
  :iosKit:embedAndSignAppleFrameworkForXcode and copies renderer/src/commonMain/resources/diorama into the bundle.
BUILDS & TESTS:
  PASS :simulation:jvmTest 87, :simulation:jsNodeTest 82 (FireTest's speed assertion failed once while every target
       built in parallel; 82/82 when rerun alone), :shared:jvmTest 30, :shared:jsNodeTest 27,
       :renderer:jvmTest 46 (one desktop UI test timed out under the same parallel load; 46/46 rerun alone),
       :renderer:jsNodeTest 17, :renderer:testAndroidHostTest 17, :renderer:iosSimulatorArm64Test 18,
       :iosKit:iosSimulatorArm64Test 3, :desktopApp:test 3, :androidApp:assembleDebug,
       :androidApp:compileDebugAndroidTestKotlin, :webApp:jsBrowserDistribution, :iosKit:linkDebugFrameworkIosArm64,
       xcodebuild iosApp for the iPhone simulator.
  New tests: TerrainGeometryTest, CoastalLightTest (now common), GltfReaderTest, CreatureMotionTest (all on iOS too),
  GltfReaderAssetsTest (every shipped model; Kool animation parity), DesktopMenuScrollUiTest, IosLivingSandboxUiTest,
  IosFileStorageTest.
  NOT RUN: on a physical iPhone; Android device tests; legacy chapters on iOS.
SIMULATION / SAVE / BRANCH: :simulation untouched. Kool meshes fingerprinted bit-identical before and after every
  move (4 islands x 2 sizes, plus synthetic fire and echo states). iOS saves use the shared layout in a new folder;
  nothing to migrate.
PERFORMANCE: simulator 59.3–59.8 fps with 53 animals (Apple M4 host). Device NOT MEASURED.
PLAYTEST: NOT TESTED by a person on iOS; the agent could not drive the Simulator, so in-world taps were verified by the
  iOS Compose UI test and screenshots came from temporary builds (reverted).
DECISIONS / EXPERIMENTS: Decision Log rows from "iOS draws the world with RealityKit"; Experiment Ledger I-1, I-2.
KNOWN GAPS:
  1. Legacy chapters (developer mode) on iOS lack villages and villagers (skinned), shaping effects, region
     outlines and the herd trail.
  2. (Resolved: IosPhotos saves to the photo library; verified in the simulator: granted -> IMG_0007.PNG 1206x2622
     of the 3D frame; revoked -> NotAllowed and nothing saved.)
  3. (Resolved: IosWorldSounds; verified in the simulator log: surf, wind and rain layers started in a rainy world, and
     all nine cues played. Heard by a person: NOT TESTED.)
  4. iOS 18–26 lack ToneMappingComponent, so darks may read deeper than on iOS 27 (not measured).
  5. Building the iOS app needs Xcode's Metal Toolchain (downloaded this session).
NEXT ACTION: play it on the simulator (or an iPhone): create a world, place rabbits and wolves, run 8x, inspect,
  rewind and compare (echo), quit and Continue. Then commit together with the architecture refactor.
PHASE APPROVAL: AWAITING
```

#### Architecture refactor (SOLID, layered modules)

```text
STATUS: all 6 stages COMPLETE and verified. Not committed.
STAGE 1 — :simulation module: terrain, ecology/{environment,wildlife,range,life,fire,settlement,chronicle,chapters},
  command, engine, legacy (rules v1–2), timeline, save, projection, runtime and core (GridCell, SplitMix64,
  CanonicalWriter, CreatureHeading, RulesVersions.kt) moved out of :shared with no Compose or platform code. The four
  package cycles (ecology<->simulation, terrain<->simulation, timeline<->save, timeline->projection) are gone.
  Declarations used by :shared became public (about 170); the rest stay internal.
STAGE 2 — ports and data layer in :shared: platform/{AppServices, HostShell, viewport.WorldViewport,
  sound.WorldSoundPlayer + AmbienceGlide, photo.PhotoSaver + PhotoMeta.fileName, storage.BlobStorage +
  KeyedWorldSaveStore}; data/{WorldRepository (was IslandSession), ProfileRepository, PlayerProfile}; domain/AmbiencePolicy;
  AppViewModel. App(services, foreground) replaces 11 lambdas. Desktop/Android/Web dioramas implement WorldViewport;
  app adapters live in id.branchworld.{android,desktop,web}.{storage,sound,photo} over the shared layout. Dead
  single-slot save/restore and SaveControls removed.
BUILDS & TESTS (stage 2): PASS :simulation:jvmTest (87) :simulation:jsNodeTest (82) :shared:jvmTest (26)
  :shared:jsNodeTest (23) :renderer:jvmTest (30) :renderer:jsNodeTest (6) :desktopApp:test (3) :androidApp:assembleDebug
  :androidApp:compileDebugAndroidTestKotlin :webApp:jsBrowserDistribution :shared:compileKotlinIosSimulatorArm64.
  Replay hashes, save bytes and world codes unchanged (same fixtures as before the split).
COMPATIBILITY: a copy of the real desktop data folder (rules 9, 10, 11, 12 worlds + profile) opens through the new
  DesktopWorldSaveStore; the production web build opened IndexedDB saves written by the previous build, kept two
  rabbits placed just before a reload (journal), and downloaded branchworld-271828-139.png (1440x900).
STAGE 3 — layers inside :shared: platform (ports) <- domain (IslandSessionKey, AutosavePolicy, AmbiencePolicy,
  WorldInteraction.useHand, session/) <- data (repositories) <- ui/{app,theme,components,home,share,world,legacy}.
  IslandLoad.Ready is now one WorldSessionCore plus role classes joined by interface delegation: OpenWorld,
  WorldPlacement, HistoryNavigation, BranchComparing, ChapterControls (rules v8–v11 only). App.kt 972 -> 239 lines:
  WorldScreenState (saveable state holder), WorldEffects, HomeRoute, WorldScreen, LivingWorldHud, legacy
  ChapterWorldHud + LegacyGuidance, WorldPanelHost; AppViewModel owns open/autosave/import. Dead code removed:
  TitleMenu, IslandPicker, islandDescription, Shelf, IslandText. Story mode isolated in ui/legacy, behaviour unchanged.
BUILDS & TESTS (stage 3): PASS same command set; :shared 30 JVM / 27 JS (WorldInteractionTest added), :simulation
  87 / 82, :renderer 30 / 6 (all desktop UI flows through the new App), :desktopApp 3; Android, web, iOS builds.
  Production web build in Chrome: placed a wolf, Look selected and followed a rabbit, reload kept the wolf, pause and
  photo (branchworld-271828-140.png).
STAGE 4 — renderer: packages camera/ (PreviewController, PreviewCamera, GroundPicking, FocusFraming, ViewportStatus),
  input/ (common TouchGestureTracker used by Android CameraTouch and skiko pointerCameraInput; ScrollNotch), hud/,
  scene/ (DioramaSession now only orchestrates; IslandScene builds and lights the island, PineForest places and clears
  pines), scene/life/, scene/effects/, assets/, diagnostics/ (FrameTiming, DioramaOutput). ViewportStatus replaces the
  "Island ready" strings (same visible text); PreviewController.readyForPhoto replaces three copied checks. Desktop,
  Android and Web dioramas implement WorldViewport. Unused FireDetails.dispose removed (scene release frees its nodes).
BUILDS & TESTS (stage 4): PASS same command set; :renderer 33 JVM / 9 JS (TouchGestureTrackerTest added); others
  unchanged. Production web build, Chrome: 1440x900 world and creature follow identical to stage 3, 60.2 fps p95 16.7 ms;
  390x844@3x touch: one-finger orbit, pinch zoom, and a tap placed a rabbit (4 -> 5) while drags placed nothing.
STAGE 5 — simulation internals, moved verbatim: LegacyCreatureRules (rules v3–v6 animals) out of EcologyEngine;
  Fire.kt's chronicle/settlement extensions moved to their owners; LifeRules (1305 lines) split into LifeGround,
  LifePlacement, PreyBehaviour, PredatorBehaviour, EverydayNeeds, LifeStep and LifeTuning, with LifeRules running the
  step; EcologyEngine.advance() = beginStep() then finishLivingStep() (v12) or finishEarlierStep() (v3–v11).
  Every pinned replay hash held after each move (87/87 JVM, 82/82 JS).
STAGE 6 — README Architecture section rewritten (modules, layers, packages, where new code goes); test commands
  include :simulation; :simulation gains Android device tests so replay fixtures still run on a phone.
NOT RUN: Android device tests (CameraTouch now feeds the shared tracker), iOS tests, desktop Kool capture.
NEXT ACTION: player review of the refactor, then commit it (suggested: one commit per stage is no longer possible;
  commit as one "Architecture refactor" change). Then run `./gradlew :androidApp:connectedDebugAndroidTest` on a phone
  to verify touch, and return to Phase 10's NEXT ACTION below.
```

#### Web (Kotlin/JS + WebGL 2, GitHub Pages)

```text
ACTIVE PHASE / STATUS: 10 — awaiting acceptance (unchanged); Web port — COMPLETE on Chrome/macOS, Pages deploy NOT RUN
PLAYER-VISIBLE CHANGE: BranchWorld runs in a browser with the same shared rules, Compose interface and Kool island as
  Desktop and Android: title over the live island, New world (typing a name works), placing rabbits and wolves by
  click or tap with the peg ghost and refusals, Play and 1×–8×, orbit/pan/zoom by mouse, wheel, keys, one-finger drag
  and pinch, paused menu, photo mode (downloads a clean PNG), Continue after reload (IndexedDB), WebAudio cues and
  ambience after the first click.
VISUAL EVIDENCE: build/verification/web-js/ (real Chrome captures: 1440×900 title, new world, placement, 8× run,
  zoom; 390×844@3× phone title, in-world, placement/orbit/pinch/8× strip; production menu, photo mode,
  photo-download.png; first-1440.png and layers-kool-only.png show the white-canvas bug and the Kool layer alone)
CODE CHANGED: settings.gradle.kts (+webApp); shared/build.gradle.kts (js + Node tests, coroutines-test);
  shared/jsMain (Platform, GestureEdges); App.kt (`viewportUnderneath`, `ShellBackdrop`); shared commonTest ->
  `runSimulationTest`; renderer/build.gradle.kts (js, Node tests, `skiko` source set); renderer/skikoMain
  PointerCameraInput.kt (moved from jvmMain DesktopCameraInput, + touch, ScrollNotch); renderer/jsMain WebDiorama.kt,
  ScrollNotch.js.kt; renderer/jvmMain ScrollNotch.jvm.kt; webApp/ (main.kt, WebWorldSaveStore.kt, WebWorldSounds.kt,
  index.html; copies the renderer diorama assets into ./assets at build time); kotlin-js-store/yarn.lock;
  .github/workflows/web.yml; README.md
BUILDS & TESTS:
  PASS ./gradlew :shared:jvmTest :shared:jsNodeTest :renderer:jvmTest :renderer:jsNodeTest :desktopApp:test
       :androidApp:assembleDebug :webApp:jsBrowserDistribution --continue
       (108 shared JVM, 100 shared JS, 30 renderer JVM, 6 renderer JS, 3 Desktop)
  PASS interactive walkthroughs of the development and production bundles in Chrome (puppeteer-core with real mouse,
       keyboard and CDP touch events); production served from a /BranchWorld/ subpath, as on Pages
  NOT RUN :shared:testAndroidHostTest, iOS tests and Android device tests this session; Firefox and Safari; the
       GitHub Actions workflow (needs a push and Pages -> Source = GitHub Actions)
SIMULATION / SAVE / BRANCH: shared fixtures pass identically on JS (W-1). Saves round-trip through IndexedDB across
  reloads; the localStorage journal keeps changes made just before a reload or tab close (W-4).
PERFORMANCE: W-5 (Apple M4, Chrome): 60 fps, p95 16.7 ms at desktop and phone sizes; ≈ 9 MB gzip first load.
PLAYTEST: scripted browser walkthroughs only. NOT TESTED by a player in their own browser or on a real phone.
DECISIONS / EXPERIMENTS: Decision Log rows from "Web target is Kotlin/JS"; Experiment Ledger W-1 to W-5.
KNOWN GAPS:
  1. Only Chrome on macOS was exercised; Safari (WebGL 2 and IndexedDB quirks), Firefox (wheel deltaMode) and real
     phones are untested. A phone browser renders the full desktop scene with no quality tier.
  2. The production bundle ships Skiko's wasm twice (8.6 MB each, one fetched) and an 8 MB source map; first load is
     ≈ 9 MB compressed, with no progress beyond "Setting the island down…".
  3. Android touch (AndroidDiorama.CameraTouch) and the shared Skiko touch path are parallel copies of the same
     gesture rules; a shared gesture tracker was planned but not extracted, to leave Android untouched.
  4. Continue opens a world paused (all platforms); placements made while paused persist through ON_STOP autosave or
     the journal, not a periodic save.
  5. RESOLVED (2026-11-23): Pages now publishes; Linux CI builds the bundle. The first deploy shipped the .glb models
     as 130-byte Git LFS pointers (checkout without `lfs: true`), so the site showed "Island assets could not load"
     with no pines or animals. The workflow now checks out with `lfs: true` and fails if any published .glb is an LFS
     pointer. Guard checked locally both ways; the fixed workflow has not run on CI until the next push.
NEXT ACTION: Commit and push to main, set Pages -> Source to GitHub Actions, and confirm the workflow publishes
  https://hib4.github.io/BranchWorld/. Then open it in Safari and on a real phone and fix what differs. Phase 10's
  NEXT ACTION below is unchanged.
PHASE APPROVAL: AWAITING (Phase 10)
```

#### Phase 10 evidence (Living Sandbox: create, populate, observe)

```text
ACTIVE PHASE / STATUS: 10 — COMPLETE (awaiting human acceptance)
PLAYER-VISIBLE CHANGE: BranchWorld is now a freeform living-world sandbox. The title offers New world / My worlds;
  a player names a world on any island or seed as Empty land or Wild, picks Rabbit or Wolf from a wooden palette and
  clicks or taps the 3D island to set animals down (a green or madder peg ghost shows where and whether; refusals are
  said in words). Left alone, rabbits graze, dig warrens, pair and raise litters, see moving predators, thump alarms
  and flee to warrens or thickets; wolves find each other, form packs with dens, howl at dusk, hunt together at night,
  share kills, raise pups and starve when prey is gone. Pause and 1×/2×/4×/8× sit in the dock; Look opens a creature
  card ("Chasing Clover with the pack"); What happened lists hunts, packs, escapes, litters, booms and crashes with
  "Why?". Content from earlier rule sets is reachable only through a developer switch in Settings.
VISUAL EVIDENCE: build/verification/living-sandbox-10/desktop-r3 (1280×800, Apple M4 Vulkan: title, new world, empty
  land, wolf placement, pack hunting at 2×, wolf card while following, What happened), desktop-r5 (placement ghost),
  desktop-r1 (first run, 4×); android/ (Pixel 9 AVD API 36, 1080×2424 portrait and 2424×1080 landscape: new world,
  empty land, 8 rabbits tapped down, 3 wolves, day 4 at 8× with 37–38 rabbits and 5 wolves in rain).
CODE CHANGED: shared ecology/LifeState.kt, LifeRules.kt (rules v12), EcologyEngine/EcologyState/CanonicalEcologyState,
  WildlifeState, WorldChronicle, TerrainNavigation (8-way octile fields), simulation/WorldEngine (4 commands),
  LifeProjection, WorldPointer, WorldClock (8×, step), WorldCamera; save/TimelineSaveCodec (schema 10),
  timeline/Timeline, WorldCode (tags 7–10); ShellState, PlayerProfile, IslandSession, App, LivingWorld.kt,
  HistoryUi, WildlifeInspector, GameIcons, life.xml; renderer GroundPicking, LifeDetails, Creatures (pace-aware 8-way
  glide, drop-in, grey wolf coat, larger living bodies), PreviewController (pick/tap/hover), DesktopCameraInput
  (click and hover), AndroidDiorama (touch slop taps), DioramaAssets (animal-wolf.glb from the Kenney Cube Pets dog);
  AGENTS.md, PLAN.md, PRODUCT.md, DESIGN.md and README.md describe only the living-sandbox direction.
BUILDS & TESTS:
  PASS ./gradlew --offline --max-workers=2 -Pkotlin.incremental=false :shared:jvmTest :shared:testAndroidHostTest
       :renderer:jvmTest :renderer:testAndroidHostTest :desktopApp:test :desktopApp:createDistributable
       :androidApp:assembleDebug :androidApp:assembleDebugAndroidTest :androidApp:lintDebug
       :shared:compileKotlinIosArm64 :shared:compileKotlinIosSimulatorArm64 --continue --rerun-tasks
       (248 host tests: 108 shared JVM, 101 shared Android host, 30 renderer JVM, 6 renderer Android host, 3 Desktop;
       log gradle-host-final.log)
  PASS :shared:iosSimulatorArm64Test --tests LifeRulesTest, WorldClockTest, SaveShapeTest, EmberSeasonTest (17; gradle-ios.log)
  PASS :androidApp:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=id.branchworld.game.LivingSandboxDeviceTest
       on Pixel_9 AVD (gradle-connected.log)
  NOT RUN the rest of the shared and app connected suites this phase (the known in-process memory gap below)
SIMULATION / SAVE / BRANCH: LifeRulesTest pins the same rabbits-and-wolves history at 0e8f9645aa123fff on JVM, Android
  host and iOS simulator; save → restore → continue, replay from start plus commands and a BW1 world code all reach
  the same hash. Every rules v3–v11 pin and SaveShapeTest byte check is unchanged. Placement under v11 is refused.
  Removing animals and clearing plants keep the birth/death and biomass ledgers exact.
PERFORMANCE: Apple M4 JVM, 24,000-tick soak, 6 rabbits and 3 wolves growing to caps: p50 71–74 µs, p95 140–226 µs per
  tick (budget 400). Pixel 9 AVD renderer frames p50 16.7 ms, p95 19.6–23.4 ms. Pixel 9 simulation step NOT MEASURED.
PLAYTEST: scripted walkthroughs only (Desktop UI test with real mouse input, GPU captures, Android touches). NOT TESTED
  by an unaided player.
DECISIONS / EXPERIMENTS: Decision Log rows from "2026-11-22 direction change"; Experiment Ledger E-L1, E-L2 runs 1–9
  and final soak, E-L3, ghost visibility, capture harness at 4×.
KNOWN GAPS:
  1. Predation does not yet regulate rabbits: they sit at the cap of 40 and overgraze; on Cairnwater the pack never
     breeds; on Fading Grove the wolves starve by day 2. Each island differs, but the cap rather than wolves sets
     rabbit numbers (Phase 11).
  2. The Android full device suite was not rerun in one process; it ran out of memory there before Phase 10 (islands kept open across tests).
  3. Placement markers do not show on scrubber; the timeline's "start a new history here" prompt is built but was not
     captured; world codes still cap at 64 commands, so busy worlds cannot be shared.
  4. (Resolved 2026-11-23: iOS draws the world with RealityKit and places animals; see Latest Handoff → iOS.)
  5. In the Desktop GPU capture harness, clicks at 4× never let Compose idle; captures use 2× (real app unaffected).
  6. The follow camera can sit very close at dusk; shadows under creatures still follow cells, not the glide.
NEXT ACTION: Ask the player to accept Phase 10 after creating a world on Desktop and a phone and placing rabbits and
  wolves by hand. On approval begin Phase 11 with gap 1: tune rabbit carrying capacity and wolf breeding so predation
  regulates prey (record as E-L2 follow-ups), then add deer and grass dynamics that let packs persist.
PHASE APPROVAL: AWAITING
```

