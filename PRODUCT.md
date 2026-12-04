# Product

<!-- impeccable:product-schema 1 -->

## Platform

android, ios, desktop, web

## Users
Sandbox and simulation players: people who like to set something up, let it run and see what happens. They enjoy small living worlds, following one animal for a while, and asking "what if" by changing a world and watching it answer. They play in short and long sessions, often pausing to look closely or speeding time up to see where things lead.

## Product Purpose
BranchWorld is a 3D living-world sandbox. The player creates a small island world, sets down animals, plants and (later) structures directly in the 3D scene, and watches them live on their own: rabbits graze, dig warrens and raise litters; wolves form packs and hunt together; populations boom and crash; fire and rain change the land. The core loop is **Create → Populate → Observe → Experiment → Discover**. Success is a player who keeps returning to their worlds because something surprising always happens, and who understands why it happened.

## Positioning
A living world that writes its own stories. Nothing is scripted and there are no objectives: every chase, escape, boom and collapse comes from deterministic rules shared by every platform. The player can rewind any world and try it another way, then compare the two histories in the world itself.

## Operating Context
- One shared Compose Multiplatform interface and one set of shared rules run on Android and iOS phones (portrait and landscape, touch), Desktop (window, mouse and keyboard) and the web (browser, mouse or touch); all are equal targets.
- The live 3D island is always behind the interface, from the title screen onward: Kool draws it on Android, Desktop and the web, RealityKit on iOS, both from the same shared Kotlin geometry.
- First launch: a short opening film over a living showcase island, then a first-world tour that never acts on the world.
- Title: Continue, New world, My worlds, Settings, and a Journal once the player's worlds have shown them something. New world: island or seed, Empty land or Wild, a name.
- In the world: a name board with population pegs; a dock with time controls (pause, 1×–8×) and the placement palette; and a corner column with Watch, Watch until something happens, What happened, Timeline and Menu. Taps and clicks on the island place, select or lift out.
- Play is often paused to place things, read a creature's card or look back through what happened.

## Capabilities and Constraints
- Deterministic shared-Kotlin simulation (living worlds on rules v12–v16; new worlds use v16): perception, alarms, flight, warrens, mating and litters, packs, dens, cooperative hunts, starvation, wildfire and regrowth. Every number and event shown comes from real state; outcomes are never fabricated.
- Placement is a small set of recorded commands (set down, lift out, plant, clear) with stated reasons when refused and caps measured against a performance budget.
- Each world has its own autosaved slot; the timeline keeps branches that can be compared and shared as codes; a chronicle records moments with their causes, and tales retell the most striking of them.
- Diagnostics stay behind a developer setting.

## Brand Commitments
- Name: BranchWorld. Tagline: "Create a world. Fill it with life. Watch what it becomes."
- Vocabulary: world, life, set down, lift out, watch, experiment, history. The player is simply the player; never religious-role terms.
- Island names (The Fading Grove, Cairnwater, Heron Reach) and creature names are part of the content.

## Evidence on Hand
- Real in-engine captures from the Desktop capture harness (`DesktopAtlasCapture`) and the Pixel 9 emulator; they are kept outside Git.
- Shipped third-party assets and their licences are listed in `docs/ASSETS.md`.
- No player testimonials, sales, review scores or player counts exist; none may be invented.

## Product Principles
1. The world is the subject; the interface serves looking at it and reaching into it.
2. Nothing is scripted: every consequence is real and traceable to the simulation.
3. The player never has to act; a world left alone keeps living.
4. Every placement is a question the world answers in its own time.
5. Histories are kept, never silently discarded.

## Accessibility & Inclusion
- Touch targets at least 48 dp; text in sp that follows system font scale, verified to 1.3×.
- Reduce Motion setting for camera and decorative motion.
- Keyboard and system Back reach every exit; screen-reader labels on icon-only controls, including the palette and population pegs.
