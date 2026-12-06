<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/brand/branchworld-island.svg">
    <img src="assets/brand/branchworld.svg" alt="BranchWorld" width="380">
  </picture>
</p>

[![Web build](https://github.com/hib4/BranchWorld/actions/workflows/web.yml/badge.svg)](https://github.com/hib4/BranchWorld/actions/workflows/web.yml)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF.svg)](https://kotlinlang.org)
[![Compose Multiplatform](https://img.shields.io/badge/Compose%20Multiplatform-1.12.2-4285F4.svg)](https://www.jetbrains.com/compose-multiplatform/)
[![Platforms](https://img.shields.io/badge/platforms-Android%20%7C%20iOS%20%7C%20Desktop%20%7C%20Web-3B7A57.svg)](#kotlin-multiplatform)

# BranchWorld

Welcome to BranchWorld! **Create a world. Fill it with life. Watch what it becomes.**

BranchWorld is a 3D living-world sandbox built with Kotlin Multiplatform. Set down animals and plants on a small island and watch them live on their own. Nothing is scripted.

<p align="center">
  <a href="https://youtu.be/Fxp6zMKXKtg">
    <img src="https://img.youtube.com/vi/Fxp6zMKXKtg/maxresdefault.jpg" alt="Watch the BranchWorld video on YouTube" width="720">
  </a>
</p>

Some handy links:

* [Watch the video](https://youtu.be/Fxp6zMKXKtg)
* [Play in the browser](https://hib4.github.io/BranchWorld/)
* [How to play](docs/PLAYING.md)
* [Building and running](docs/BUILDING.md)
* [Architecture](docs/ARCHITECTURE.md)
* [Assets and credits](docs/ASSETS.md)

## Build environment requirements

* JDK 21
* Android SDK (API 37)
* Xcode with the Metal Toolchain, for iOS
* [Git LFS](https://git-lfs.com)

## Building

> [!IMPORTANT]
> The 3D models are stored in Git LFS. Fetch them after cloning, or the island shows "Island assets could not load":
>
> ```sh
> git lfs install
> git lfs pull
> ```

### Important Gradle tasks

* `./gradlew :desktopApp:run` – runs the Desktop app
* `./gradlew :androidApp:assembleDebug` – builds the Android APK
* `./gradlew :webApp:jsBrowserDevelopmentRun` – serves the web app locally
* `./gradlew :webApp:jsBrowserDistribution` – builds the static website

For iOS, open `iosApp/iosApp.xcodeproj` in Xcode and run the `iosApp` scheme.

See [docs/BUILDING.md](docs/BUILDING.md) for tests, devices and release builds.

## Features

* **Create** – Start from a named island or your own seed, empty or already wild.
* **Populate** – Set down rabbits, wolves, deer, foxes, trees and grass by hand.
* **Observe** – Animals graze, hunt, form packs and raise young. Tap one to see what it is doing and why.
* **Experiment** – Rewind to any moment, try another way, and compare the two histories.
* **Discover** – Every boom, crash and wildfire is recorded with its causes, and the most striking moments are retold as short tales.
* **Take your time** – Watch one animal, skip ahead to the next thing that happens, or frame the island in photo mode. Share a world as a code that rebuilds every history.

## How to play

| Action | Touch | Mouse and keyboard |
| --- | --- | --- |
| Set down or select | Tap | Click |
| Orbit | Drag one finger | Drag, or arrow keys |
| Pan | Drag two fingers | Right-drag, or Shift and arrow keys |
| Zoom | Pinch | Scroll, or `+` and `-` |

On first launch a short film and a tour show you around. Pick an animal or plant from the dock, then tap the island. Worlds save automatically. The full guide is in [docs/PLAYING.md](docs/PLAYING.md).

## Contributing

* Read [AGENTS.md](AGENTS.md), [PRODUCT.md](PRODUCT.md) and [DESIGN.md](DESIGN.md) first.
* Keep the rules deterministic so that every saved world replays exactly.
* Run `./gradlew lintKotlin` before sending a change.
* See [where new code goes](docs/ARCHITECTURE.md#where-new-code-goes).

## License

Copyright 2026 Hibatullah Fawwaz Hana. BranchWorld's code is licensed under the [Apache License 2.0](LICENSE) (see also [NOTICE](NOTICE)). Music, sounds, models and fonts by other creators keep their own licences; see [Assets and credits](docs/ASSETS.md).
