# Assets and credits

[← Back to README](../README.md)

BranchWorld's code is Copyright 2026 Hibatullah Fawwaz Hana and licensed under the [Apache License 2.0](../LICENSE); [`NOTICE`](../NOTICE) sums up the attributions. The third-party assets and libraries below keep their own licences. The licence notice of every third-party asset pack that ships is kept, unchanged, in [`assets/licenses`](../assets/licenses), and the font licences in [`assets/fonts`](../assets/fonts).

## Required credit

The music is licensed [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), which requires this credit. The game shows it under **Settings → Credits**:

> Music: Plains2, Village3 and MysticalForest1 by Tom Feldmann (tomfeldmann.itch.io), from the Free Wild Music Pack, licensed CC BY 4.0 (creativecommons.org/licenses/by/4.0). Converted to MP3, faded and balanced in loudness.

Any video, trailer or other material that uses this music must carry the same credit, for example in the video description.

The same Credits list names the fonts (SIL OFL 1.1) and the open-source libraries. Every build also ships their licence texts in [`composeResources/files/licenses`](../shared/src/commonMain/composeResources/files/licenses): the two font licences and `THIRD-PARTY-NOTICES.txt`, which holds the attributions above, the library list below and the licence texts it needs.

## Third-party assets

| Creator | Asset | Licence | Shipped files | Changes |
| --- | --- | --- | --- | --- |
| [Tom Feldmann](https://tomfeldmann.itch.io/free-wild-music-pack) | Free Wild Music Pack: Plains2, Village3, MysticalForest1 | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) ([notice](../assets/audio/branchworld/MUSIC_LICENSE.txt)) | `shared/src/commonMain/composeResources/files/music/*.mp3` | 2 s fades, balanced to about −20 LUFS, 112 kbps stereo MP3 ([`convert_music.sh`](../assets/audio/branchworld/convert_music.sh)) |
| [Kenney](https://kenney.nl) | Interface Sounds 1.0 | CC0 1.0 ([notice](../assets/licenses/Kenney-Interface-Sounds.txt)) | `shared/src/commonMain/composeResources/files/sounds/`: `ui-select`, `ui-back`, `ui-confirm`, `ui-open`, `fork`, `save`, `grove` (`.wav`) | From `select_002`, `back_002`, `confirmation_002`, `open_002`, `select_003`, `confirmation_001` and `confirmation_003`, converted to mono WAV (22.05 kHz; `grove` 44.1 kHz) and renamed |
| [Kay Lousberg](https://kaylousberg.itch.io) | KayKit Medieval Hexagon Pack 1.0 | CC0 1.0 ([notice](../assets/licenses/KayKit-Medieval-Hexagon.txt)) | `renderer/src/commonMain/resources/diorama/`: 17 building and prop models (`.gltf` + `.bin`) and their atlas `hexagons_medieval.png` | None |
| [Kay Lousberg](https://kaylousberg.itch.io) | KayKit Adventurers 2.0 and KayKit Character Animations 1.1 | CC0 1.0 ([notice](../assets/licenses/KayKit-Adventurers.txt), [notice](../assets/licenses/KayKit-Character-Animations.txt)) | `renderer/src/commonMain/resources/diorama/villager_{barbarian,ranger,rogue}.glb` | Barbarian, Ranger and Rogue bodies without props, with renamed Rig_Medium clips ([`build_villagers.py`](../tools/assets/build_villagers.py)) |
| [Kenney](https://kenney.nl) | Nature Kit 2.1 | CC0 1.0 ([notice](../assets/licenses/Kenney-Nature-Kit.txt)) | `renderer/src/commonMain/resources/diorama/`: `crops_dirtDoubleRow`, `crops_wheatStageB`, `log_stack`, `rock_smallH`, `stump_old` (`.glb`) | None |
| [Kenney](https://kenney.nl) | Cube Pets 2.0 | CC0 1.0 ([notice](../assets/licenses/Kenney-Cube-Pets.txt)) | Test fixtures only, not in the apps: `renderer/src/jvmTest/resources/fixtures/` | `animal-wolf.glb` is the pack's `animal-dog.glb`, renamed |
| The Fredoka Project Authors (Milena Brandão, Hafontia) | [Fredoka](https://github.com/hafontia/Fredoka-One) Medium, SemiBold, Bold | SIL OFL 1.1 ([licence](../assets/fonts/Fredoka-OFL.txt)) | `shared/src/commonMain/composeResources/font/fredoka_*.ttf` | None (static instances from Google Fonts) |
| The Nunito Project Authors (Vernon Adams, Cyreal, Jacques Le Bailly) | [Nunito](https://github.com/googlefonts/nunito) Medium, Bold, ExtraBold | SIL OFL 1.1 ([licence](../assets/fonts/Nunito-OFL.txt)) | `shared/src/commonMain/composeResources/font/nunito_*.ttf` | None (static instances from Google Fonts) |

The KayKit and Kenney models in `diorama/` draw only worlds made with the earlier rule sets (v5–v11), reached through **Show earlier islands** in My worlds or the developer options. Living worlds never load them. The iOS app bundle still includes the folder.

## Original assets

These are made for BranchWorld and covered by the project's licence:

* **Every animal, tree, plant, stone, burrow and effect** in a living world. They are shared Kotlin geometry in `renderer/src/commonMain` (see DESIGN.md → World Art), not model files.
* **Ambience and animal cues**: surf, wind, rain, birds, fire, thunder, the spring shower, a wolf's howl, a rabbit's alarm thump and the scuffle of a catch. They are synthesized from fixed seeds by [`generate_coast.py`](../assets/audio/branchworld/generate_coast.py) and [`generate_life.py`](../assets/audio/branchworld/generate_life.py).
* **The BranchWorld logo, app icons, launch art and web images.** They are drawn in shared Kotlin (`ui/brand`) and exported by `./gradlew :desktopApp:exportBrand` (see [`assets/brand`](../assets/brand/README.md)). The wordmark's letters are Fredoka outlines, which the OFL permits.
* **The diagrams in `docs/images`.**

## Libraries

All direct dependencies are declared in [`gradle/libs.versions.toml`](../gradle/libs.versions.toml). The table lists every library that ends up in a build, direct or transitive, taken from the resolved runtime classpaths (`./gradlew :desktopApp:dependencies --configuration runtimeClasspath`, `:androidApp:… releaseRuntimeClasspath`, `:webApp:… jsRuntimeClasspath`) and each artifact's published licence. All of them allow use, modification and redistribution, including commercially.

| Library | Platforms | Licence |
| --- | --- | --- |
| Kotlin standard library, kotlinx.coroutines, kotlinx.serialization, kotlinx.datetime, atomicfu | All | Apache-2.0 |
| Compose Multiplatform, JetBrains Lifecycle and SavedState | All | Apache-2.0 |
| [Skiko](https://github.com/JetBrains/skiko), with Skia inside it | All | Apache-2.0; Skia BSD-3-Clause |
| AndroidX (Activity, AppCompat, Core, Compose, Lifecycle, Emoji2 and their own dependencies) | Android; Collection, Annotation, Lifecycle and SavedState on every target | Apache-2.0 |
| [Kool](https://github.com/kool-engine/kool) 0.19.0 | Android, Desktop, web | Apache-2.0 |
| [AndroidSVG](https://github.com/BigBadaboom/androidsvg), through Kool | Android | Apache-2.0 |
| JetBrains annotations, JSpecify, Guava ListenableFuture | Desktop, Android | Apache-2.0 |
| JetBrains Runtime API | Desktop | Apache-2.0 |
| [JavaMP3](https://github.com/delthas/JavaMP3) 1.0.1, music decoding | Desktop | MIT |
| [LWJGL](https://www.lwjgl.org) 3.3.6 (core, GLFW, JAWT, jemalloc, msdfgen, NFD, OpenGL, shaderc, stb, VMA, Vulkan), through Kool | Desktop | BSD-3-Clause. Bundled natives: GLFW and NFD zlib, jemalloc BSD-2-Clause, msdfgen, VMA, libffi and the Khronos bindings MIT, shaderc Apache-2.0, stb public domain or MIT |
| [JSVG](https://github.com/weisJ/jsvg), [lwjgl3-awt](https://github.com/LWJGLX/lwjgl3-awt), through Kool | Desktop | MIT |
| [pako](https://github.com/nodeca/pako) 2.0.4, through Kool | Web | MIT |

iOS draws with Apple's RealityKit and Metal, which are system frameworks, and uses the Kotlin, Compose and Skiko libraries above. No library is under the GPL, the LGPL or another copyleft licence.

### Build tools (not shipped)

These run only while building or checking the code; none of them is part of an app:

| Tool | Licence |
| --- | --- |
| Gradle wrapper (`gradle/wrapper/gradle-wrapper.jar`, committed) | Apache-2.0 |
| Android Gradle Plugin, Kotlin Gradle plugins, Compose Gradle plugin | Apache-2.0 |
| [ktlint](https://github.com/pinterest/ktlint) and [ktlint-gradle](https://github.com/JLLeitschuh/ktlint-gradle) | MIT |
| [Detekt](https://github.com/detekt/detekt), [Compose rules](https://github.com/mrmans0n/compose-rules) | Apache-2.0 |
| The Kotlin/JS npm toolchain locked in `kotlin-js-store/yarn.lock` (webpack, Karma, Mocha and their dependencies) | Their own licences; they build and test the web bundle. Only pako (above) and webpack's generated module loader (MIT) end up in `branchworld.js`; Kool's other npm dependency, JSZip, is not bundled |

## Earlier versions

These files were committed and later removed. They now exist only in the Git history:

| File | Creator | Licence |
| --- | --- | --- |
| `shared/src/commonMain/composeResources/font/fraunces_semibold.ttf` | The Fraunces Project Authors (Undercase Type) | SIL OFL 1.1 ([licence](../assets/fonts/Fraunces-OFL.txt)) |
| `renderer/src/commonMain/resources/diorama/animal-{bunny,deer,fox,wolf}.glb`, `Textures/colormap.png` (all but the deer moved to the test fixtures) | Kenney, Cube Pets | CC0 1.0 |
| `renderer/src/commonMain/resources/diorama/tree_pine*.glb` | Kenney, Nature Kit | CC0 1.0 |
| `renderer/src/commonMain/resources/diorama/Ranger.glb` | Kay Lousberg, KayKit Adventurers | CC0 1.0 |
| `androidApp/src/main/res/mipmap-*/ic_launcher*.png` (the template's placeholder icon, replaced by the BranchWorld icon) | Android project template; the robot is Google's | Template Apache-2.0. The Android robot is reproduced or modified from work created and shared by Google and used according to terms described in the Creative Commons 3.0 Attribution License. |

## Source packs

The original downloads are kept outside Git, under `assets/<category>/<pack>/`, and only the curated runtime files above are committed. To regenerate a file, download its pack again from the creator's page, then run the script named in the table. Before committing a new third-party file:

1. Confirm its licence allows redistribution.
2. Add its pack's licence notice to `assets/licenses/`.
3. Add a row to this page.
4. If the licence requires attribution, add the credit to the game's Credits, `NOTICE` and `THIRD-PARTY-NOTICES.txt`.
