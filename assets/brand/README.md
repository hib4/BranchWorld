# BranchWorld brand artwork

The Forking Isle is a miniature meadow with a clay edge and a river that splits toward two trees. The river stands for the histories a player can try. The cream rabbit is part of the full-colour mark.

- Use the full mark at 64 px and up, the simplified colour mark at 32–63 px, and the plain Y-cut silhouette at 16–31 px.
- Use walnut lettering on beech, or cream toy lettering over the island or Brand Sea (`#2E7099`, the icon background and every launch surface). Use the stacked lockup on startup and the horizontal lockup where width is available. Keep at least one eighth of the artwork’s height clear on each side.
- Keep the logo on the title, opening film, loading screens, and platform surfaces. Preserve its proportions and the open river cutout.

Edit the shared Kotlin artwork under `ui/brand`, then run `./gradlew :desktopApp:exportBrand` and check in the generated assets and checksum record together. If the Fredoka outlines need to change, first run `./gradlew :desktopApp:exportBrand --args=--wordmark` against the bundled font. The export check runs with `./gradlew :desktopApp:test --tests '*BrandAssetsTest'`.
