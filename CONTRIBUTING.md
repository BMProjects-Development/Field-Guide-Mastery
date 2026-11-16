# Development

Build and run unit tests with `./gradlew build` (Windows: `./gradlew.bat build`) using Java 21. Dependency and game versions live in the build metadata. `./gradlew runClient` launches the development client.

`server/MasteryServer` owns progression, confirmation time, passive bonuses, collection goals and player synchronization. `compat/GuideCatalog` indexes canonical entries and categories from the installed Field Guide. The original scan verifier and unlock logic are not replaced. A narrow unlock observer is needed because this Field Guide build exposes unlock hooks through optional KubeJS rather than a public NeoForge event. The same mixin suppresses native reward commands only while restoring legacy discoveries: its public grantXp=false flag disables XP but still executes commands. The entry screen accessor supplies the selected object to a normal `ScreenEvent.Init` extension.

`progress/ResearchHold` is a server-tick confirmation with heartbeats and an explicit completion request. Disconnects, death, dimension changes and missed heartbeats cancel it. Server events verify committed deaths and harvests; peaceful care uses successful breeding, taming, shearing, milking, trading and golem repair. Do not grant progression directly from client packets.

`progress/ProgressStore` uses atomic replacement, a first-migration backup and read-only protection for invalid or future saves. Schema 2 stores an earned rank floor so increasing thresholds does not revoke rewards. Missing-mod entries remain in storage; current collection totals use only the installed catalog. Never reintroduce inventory rewards or equipment state into the virtual trophy model.

All graphics are referenced from `fieldguide:` at runtime. Own assets must remain limited to language files. The resource contract test enforces this. Keep English and Russian keys and format arguments aligned. Short page labels can have fuller tooltip descriptions.

Client rendering uses monotonic milliseconds, bounded screen-local caches and standard Minecraft rendering. Check GUI scales 2 and 3, small windows, both languages, animations OFF, keyboard and mouse confirmation, delayed tooltips and repeated notifications. Render state must be restored after each component.

The unit suite covers progression boundaries, retained ranks, collection counts, save migration, malformed data, packet round trips and resources. Local integration fixtures can be enabled with `-PmasteryGameTests`; they are deliberately excluded from the distributed JAR and kept out of Git. Use isolated test directories under `build/`, never a player's normal world. Exercise discovery through native Field Guide, confirmation cancellation and replay, successful deaths and care, plants, reconnects and server restarts. Keep a final clean normal build after integration checks so no fixtures remain in deliverables.

Release notes live in `changelogs/<version>.md`. Preserve existing build/release automation and historical releases. Publication is separate from local preparation; follow the user's requested Git scope.
