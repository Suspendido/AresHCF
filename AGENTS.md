# Repository Guidelines

## Project Structure & Modules
- Source: `src/main/java/me/keano/azurite` (entrypoint `HCF.java`). Modules under `modules/<feature>` with common subpackages: `listener`, `command`, `menu`, `task`, `api`. Shared helpers in `utils/`.
- Resources: defaults in `src/main/resources/*.yml`. The plugin descriptor is generated to `build/generated/plugin.yml` during build—do not edit by hand.
- External subproject: `external/AzuriteMongoExpansion` (built and copied alongside Ares).

## Environment & Dependencies
- Compile toolchain: Java 11; runtime verified on Java 17. Use the Gradle Wrapper (`./gradlew`).
- Local dev requires vendor JARs in `libs/` (compileOnly): at minimum `libs/spigots/1.8.8.jar` and placeholders used in your server (e.g., `libs/placeholders/PlaceholderAPI.jar`). See `build.gradle.kts` for all paths. CI creates empty placeholders; you must provide real JARs locally.

## Build & Run
- Shaded plugin: `./gradlew clean shadowJar` → `build/libs/Ares-<date>-all.jar`.
- External expansion: `./gradlew :external:AzuriteMongoExpansion:shadowJar`.
- Copy to local server: `./gradlew buildAndCopy`.
- Full cycle (build, copy, stop, start): `./gradlew buildCopyRestart`.
- Server integration: jars copy to `C:/dev/mc/covapvp/sv/plugins`. Adjust path in `build.gradle.kts` only if needed. Helper tasks: `./gradlew stopLocalServer`, `./gradlew startLocalServer`.
- Publish API: `./gradlew publishToMavenLocal` (also builds `Ares-API`).

## Coding Style & Naming
- Java 11, UTF-8, 4 spaces; braces same-line. Prefer `final` for immutability; Lombok where present.
- Packages lowercase; classes `UpperCamelCase`; methods/fields `lowerCamelCase`; constants `UPPER_SNAKE_CASE`.
- Naming: module entry classes end with `Manager`, listeners with `Listener`, commands with `Command`. Place files in the matching module folder.
- YAML configs: lowercase keys; follow existing color-code patterns.

## Testing
- No tests yet. If adding: JUnit 5, mirror packages under `src/test/java`, name tests `*Test.java`. Prefer deterministic unit tests; verify load on a local Spigot 1.8.8 server.

## Commits & PRs
- Conventional Commits: `feat(NametagManager): add head-vanish nametag`, `fix(Schedule): complete daily cycle`.
- PRs include: purpose, focused diff, linked issue, test plan (commands/logs), and any config changes/screenshots.

## Architecture & Safety
- HCF bootstraps feature managers (Team, Timers, Kits, etc.). Keep modules cohesive and avoid cross-module coupling; use managers and provided utils (`modules/framework`, `utils/*`).
- Do not edit generated `plugin.yml`; change the generation in `build.gradle.kts` when needed.
- Proprietary: never commit secrets or redistribute bundled/vendor JARs. Prefer small, well-scoped patches; avoid drive-by refactors.
