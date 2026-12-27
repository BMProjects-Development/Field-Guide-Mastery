# Development

Use JDK 25 for Gradle and install a Java 21 toolchain for Minecraft 1.21.1. On Windows use `gradlew.bat`. The common source tree is compiled against both loaders using official mappings. Fabric Loom produces an intermediary JAR. NeoForge ModDevGradle produces a Mojang-mapped JAR. Keep loader hooks in their own subprojects.

```sh
./gradlew :neoforge:runGameTestServer :fabric:runServer -PmasteryGameTests
./gradlew clean build releaseBundle verifyArtifacts
node --test .github/scripts/release.test.mjs
node .github/scripts/release.mjs stage
```

The integration runs use isolated test worlds under each loader's build folder. Test resources and the client probe are excluded from release jars. The normal build runs the shared JUnit suite on both classpaths. The two playable jars are in `build/distributions`. Use `:fabric:runClient` or `:neoforge:runClient` for normal development. Keep personal worlds outside build directories.

## Client regression tests

Run `./gradlew :fabric:productionSmoke` and `./gradlew :neoforge:runClient -PmasteryClientTests` separately. Use an isolated local display with OpenGL. Finish the accessibility prompt on a first launch. The probe creates or reopens the world `mastery-regression`, unlocks a cow, reloads twice, checks the original award time and actual widget bounds, opens the statistics screen at three scales, captures screenshots and exits. Check the log for `MASTERY_PROBE PASS`. Add `-PquietTest` on a fresh world to award a goal with announcements off.

To check Recipes & Structures 0.13.11, place the official `recipes-n-structures-1.21.1-{loader}-0.13.11.jar` files under `output/upstream-audit`. Append `-Prns=output/upstream-audit/recipes-n-structures-1.21.1` to either client probe or the dedicated tests. Quote the whole flag in PowerShell. Use productionSmoke for the Fabric addon because its StructureTabScaleMixin uses a descriptorless injection point that fails in the development remapper. Add `-PkubeTest` for NeoForge KubeJS and Rhino. The upgrade probe uses `-PupgradeTest` on NeoForge with a copy of the local 0.1.0 QA world named `upgrade-010` and the test player's saved 500-action zombie entry.

## Release process

Push the candidate branch, review CI and run the client matrix locally. Update the version, matching English changelog and index. Branches and pull requests perform verification only. After all mandatory checks pass, integrate into main and push the matching version tag. The tag job runs both GameTest servers, unit and automation tests and inspects the two jars. It verifies the tag and uploads a complete draft plus SHA256SUMS before publishing the GitHub release. Only the tag job uses the repository secret CURSEFORGE_TOKEN.

The CurseForge step verifies each asset against the published hash. It records a pending marker in the release body before uploading and replaces it with the CurseForge ID after success. Reruns skip completed files. If a request ends ambiguously, check the project file list before editing the marker. Replace pending with the confirmed numeric ID or remove that one marker only if the upload did not reach CurseForge. Bump the version for changed files. Never commit tokens, generated jars, game instances or test logs.
