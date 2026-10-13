# Development

Build and run unit tests with `./gradlew build` (Windows: `./gradlew.bat build`). Use Java 21; Minecraft, NeoForge and dependency versions live in `gradle.properties` and `build.gradle`.

`./gradlew runClient` starts the development client. Local integration fixtures can be enabled with `-PmasteryGameTests`; they are excluded from the distributed JAR. Keep test worlds, screenshots, logs, caches and local preview scripts out of Git.

Reward, equipment and combat changes need checks for old-save compatibility, reconnect/respawn, locked and duplicate medals, repeated claims, full inventories, and untrusted packet arguments. Inspect journal screens at GUI scales 2 and 3; rendering and pointer coordinates must scale together.

Character inspection uses a dedicated `CharacterPreviewRenderer` and `ArticulatedPlayerModel`, with separate elbow and knee bones for both skin widths and standard armor. `CharacterAnimation` defines the staged rise and idle motion; `CharacterView` controls rotation, pan and zoom. Verify joint continuity, skin/clothing alignment, armor bends, resource reload, maximum zoom framing, and rotation over the chest without picking up equipment. The world's player renderer is not replaced.

The build rules are in `progress/BuildRules.java`; reward amounts and cosmetic ranks are in `progress/RewardRules.java`. The server validates ownership and persists claims before granting items or XP. Reward delivery and the mastery JSON are separate saves: a process crash between recording a claim and updating the player save can lose that reward. There is no cross-file transaction with the vanilla inventory.

Run the normal build after integration checks and verify the release JAR contains no `gametest` classes. Publication is a separate action; follow the repository's release instructions and the requested Git scope.
