# Field Guide: Mastery

Открывай записи в **Field Guide**, получай ранги за охоту и добычу, следи за изучением категорий и отдельных модов. Открой коллекцию клавишей **M**, закладкой в книге или командой `/mastery`. Значок книги справа в коллекции открывает статистику.

[CurseForge](https://www.curseforge.com/minecraft/mc-mods/field-guide-mastery) · [GitHub Releases](https://github.com/BMProjects-Development/Field-Guide-Mastery/releases) · [Руководство](docs/ru_ru/guide.md) · [English guide](docs/en_us/guide.md) · [Changelog](changelogs/README.md)

## Getting started

Install the **Minecraft 1.21.1** file for your loader on the client and server, along with [Field Guide](https://www.curseforge.com/minecraft/mc-mods/field-guide). Fabric also requires [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) and [Forge Config API Port](https://www.curseforge.com/minecraft/mc-mods/forge-config-api-port). NeoForge provides its own configuration support.

Discover entries in Field Guide, then defeat creatures or harvest blocks to earn targeted bonuses. Press **M** for trophies and notes. Open the book tab to see discovery totals, progress bars, remaining entries and percentage milestones. Sort categories and mods by name or progress. The bookmark adapts to other controls, including [Recipes & Structures](https://www.curseforge.com/minecraft/mc-mods/recipes-structures-field-guide-addon).

## Modpacks and development

Edit `config/fieldguidemastery-server.toml` on the server. For example, set `discoveryStages = [25, 50, 100]` or `excludedMods = ["example"]`. Client options include `bookmarkOffset`, rank notifications and animations. Back up your world before upgrading.

A datapack can define `data/farm/mastery/categories/pasture.json` with `{"entries":["entity:minecraft/cow","entity:minecraft/sheep"],"thresholds":[50,100]}`. Read the result with `MasteryApi.category(player, "farm:pasture").reached(50)`. In KubeJS server scripts, load the API with `Java.loadClass('org.bmp.fieldguidemastery.api.MasteryApi')`.

See the [datapack, API and KubeJS examples](docs/modpacks.md). Build with `./gradlew build releaseBundle verifyArtifacts` using JDK 25 and a Java 21 toolchain. [Testing and release instructions](CONTRIBUTING.md) · [Report a problem](https://github.com/BMProjects-Development/Field-Guide-Mastery/issues) with your game log, loader, mod versions and reproduction steps.
