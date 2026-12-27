# Repository guide

## Domain context

This project parses mobile-device UE capability information into searchable capabilities and band combinations. It supports LTE, NR, EN-DC, carrier aggregation, MIMO, and related mobile-network concepts. Inputs come from debug logs and traces; parsing must follow the applicable 3GPP and ETSI specifications.

## Architecture

This Kotlin/JVM application provides CLI and HTTP interfaces over shared parsing code:

- `cli/Clikt.kt` defines the `cli` and `server` commands; `cli/Main.kt` is the application entry point.
- `server/JavalinApp.kt` configures the HTTP server and store initialization; `server/Routes.kt` implements routes; `server/ServerMode.kt` starts the server.
- Parsing follows `InputSource -> Parsing -> LogType/importer -> Capabilities`. `io/InputSource.kt` abstracts files, byte arrays, strings, uploads, gzip files, and input sequences. `util/Parsing.kt` handles one parse and its metadata; `util/MultiParsing.kt` handles grouped inputs and formats that yield multiple capabilities.
- `model/LogType.kt` maps supported format names to importer implementations and defines format groupings. Format-specific parsers live in `importer/` and `importer/multi/`.
- `model/` holds capability, combo, RAT, band, filter, vendor-specific, and library-index data models. `query/` implements searchable fields and store filtering.
- The server can persist input and output data, index a store, and reparse stored capabilities. Runtime resources include Shannon protobuf definitions in `src/main/resources/definition/`, Swagger/OpenAPI assets, and `application.properties`.
- Server requests may run concurrently on multiple threads. Do not assume parsing or shared services are single-threaded.
- Gradle's separate `tstypes` source set generates the root `uecapabilityparser.d.ts` declarations. The shadow distribution packages the executable JAR and runtime assets.

## Build, test, and lint

- Required toolchain: check `build.gradle.kts` for the Kotlin version (`kotlin("jvm")` plugin) and the JDK version (`jvmToolchain(...)`). That exact JDK version must be installed; a newer one does not satisfy the build.
- Build: `./gradlew build`
- Build the runnable fat JAR: `./gradlew shadowJar`
- Run the full test suite: `./gradlew test`
- Rerun tests without using up-to-date results: `./gradlew test --rerun`
- Run one test class: `./gradlew test --tests "it.smartphonecombo.uecapabilityparser.importer.ImportLteCarrierPolicyTest"`
- Run one test method: `./gradlew test --tests "it.smartphonecombo.uecapabilityparser.importer.ImportLteCarrierPolicyTest.parseMimoBcsAll"`
- Check formatting: `./gradlew spotlessCheck`
- Apply formatting: `./gradlew spotlessApply`
- TypeScript declaration generation is not needed for normal development. CI runs `./gradlew genTsTypes` only when preparing release artifacts.
- Git submodules (web UI and Swagger) are not required for normal development; do not initialize, update, or modify them unless the task requires it.
- The full test suite and release-like packaging do require them: run `git submodule update --init --recursive` first. Without them, tests such as `ServerModeOthersTest` fail and the fat JAR lacks the web UI and Swagger.
- Docker is not required for normal development.
- Some first-party dependencies (`uecapabilityparser-asn1`, `uecapabilityparser-pcap`) are served from `jitpack.io`; the environment must allow access to it.
- Artifacts from JitPack are verified against `gradle/verification-metadata.xml`. After changing the version of `uecapabilityparser-asn1` or `uecapabilityparser-pcap`, run `./gradlew --write-verification-metadata sha256 build -x test`, then remove the entries of the old version. Never regenerate a checksum just to fix a mismatch: find out why the artifact changed first.
- If Maven Central fails (for example HTTP 429), propose a temporary mirror, configured outside the repository; do not change the build's repository configuration.
- Tests use JUnit Platform and produce a Kover XML report at `build/reports/kover/report.xml`. Some tests need external tools. CI installs `scat`; dependent tests skip when it is unavailable.

## Repository conventions

- Main and test Kotlin code are under `src/main/java` and `src/test/java`; package paths start at `it.smartphonecombo.uecapabilityparser`.
- Keep public format names and importer routing consistent in `model/LogType.kt` when adding a format.
- Importers generally implement `ImportCapabilities` as singleton `object`s and accept `InputSource`. Use the multi-importer abstractions for formats that produce multiple capabilities.
- Use `InputSource` rather than assuming input is a `File` or `String`. Callers are responsible for closing streams returned by `inputStream()`.
- Models use Kotlin serialization. Preserve serialized names and compatibility when changing model fields; JSON configuration is shared through `io/Custom.kt` and `server/CustomJsonMapper.kt`.
- Parsing tests compare results against JSON or directory oracles in `src/test/resources/**/oracle/`. Oracle-recreation helpers exist, but `RECREATE_ORACLES` in `UtilityForTests.kt` is false for normal test runs.
- External-tool-dependent tests use JUnit assumptions so they remain skippable when `scat` is unavailable.
- Spotless enforces ktfmt's Kotlin language style and UNIX line endings.
- `src/main/resources/application.properties` sets `project.version` to `staging` for local builds; the Docker build and CI replace it with the appropriate value.

## Code style

- Avoid unnecessary casts, explicit types, and type conversions. Prefer Kotlin type inference and idiomatic constructs.
- Avoid introducing new regular expressions. Prefer structured parsing, string operations, or existing utilities when possible.
- Keep memory usage in mind. Avoid retaining large inputs, unnecessary object allocations, or duplicated strings. Use or extend the existing interning helpers in `util/Intern.kt` where appropriate.
- Prefer clear, small functions and avoid speculative abstractions.
- Do not add dependencies or configuration for functionality that can be implemented with the standard library or existing project utilities.

## Dependencies

- Prefer dependencies maintained by the JetBrains/Kotlin team or by `handymenny` when suitable.
- The web UI and Swagger UI are maintained separately and are exposed by the server; do not duplicate their functionality in this repository.
- Before adding a new dependency, check whether an existing maintained dependency already covers the need.

## Serialization compatibility

- Do not change `@SerialName` values, remove serialized fields, or alter JSON field names without explicit authorization from the developer.
- Treat serialized model output as a compatibility boundary for the web UI, Swagger, and downstream consumers.
- If a field must change, discuss it in the PR first and preserve backward compatibility where feasible.

## Oracle regeneration

- Do not regenerate or modify oracle files casually.
- Oracle recreation is allowed only with explicit authorization from the developer.
- When authorized, use the existing oracle-recreation helper and set `RECREATE_ORACLES` in `UtilityForTests.kt` to `true` only for the intended regeneration run.
- Review the generated diff carefully before committing; oracles define expected parser output.

## Versions, forks, and releases

- Keep fork and custom-build versions clearly distinguishable from official upstream releases maintained by `handymenny`.
- Do not publish a fork using an unmodified upstream version string.
- Prefer a recognizable fork prefix, such as `fork-<fork-name>-<upstream-version>` or `<fork-name>-<upstream-version>`.
- Example: `fork-acme-1.2.3` identifies the `acme` fork based on upstream version `1.2.3`.
- Include the upstream version and, when practical, the source commit or build date in release metadata, package metadata, Docker tags, and user-facing version strings.
- For local or development builds, retain the existing `staging` version behavior; do not treat it as a release version.
- When changing version metadata, update only the build or release metadata required for that purpose; do not alter serialized API output or compatibility metadata.
- Do not modify release workflows, Docker tags, publication configuration, or version substitution logic unless the task explicitly requires it.

## Git workflow

- Name branches for pull requests descriptively after the change, for example `fix-uecapability-band-parsing`. Do not use generic names.
- Author commits with the developer's configured git identity.
- Do not add `Co-authored-by` trailers or AI attribution lines to commit messages.
- Each commit message needs a subject with a type prefix and a short body explaining why the change was made. Types: `feat:`, `fix:`, `perf:`, `refactor:`, `test:`, `docs:`, `ci:`, `build:`, `chore:`.

## Pull-request requirements

- Run `./gradlew spotlessApply` before submitting; `spotlessCheck` must pass.
- Before requesting review, run the full suite when practical; otherwise, run tests covering the changed area.
- Maintain or improve test coverage for changed code; Kover coverage is part of the review requirements.
- Review the diff after formatting and include only changes relevant to the PR; do not commit unrelated formatting-only or refactoring changes.
- For parsing changes, include a test with a realistic input and expected output oracle.
- For changes affecting packaging or runtime behavior, ensure `./gradlew shadowJar` succeeds and verify the resulting runnable fat JAR.

## Adding a new format

1. Confirm the format and its specification; identify whether it produces one or multiple capabilities.
2. Add or extend an importer in `importer/`, or use `importer/multi/` for multi-capability formats.
3. Register the public format name and routing in `model/LogType.kt`.
4. Use `InputSource`; do not assume the input is a file, string, or byte array.
5. Add realistic test input and an expected-output oracle under `src/test/resources/**/oracle/`.
6. Add tests for both CLI and server input paths.
7. Verify parsing against the applicable specifications.
8. Run `./gradlew spotlessApply` and the relevant tests before requesting review.
