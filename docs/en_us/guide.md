# Field Guide: Mastery guide

[Руководство на русском](../ru_ru/guide.md) · [Project home](../../README.md)

## Track discoveries

Open the book tab on the right of Mastery for a count of the entries you have found, progress by category and mod, and your next percentage goal. Hover a row to see its stage. Use the scroll wheel or page corners to move between pages. Set `bookmarkOffset` in the client TOML to move the Mastery tab vertically. If there is no free position, use **M**.

Set `discoveryStages` to change the server thresholds and `excludedMods` to exclude namespaces. The optional Recipes & Structures integration tracks Field Guide landmarks and the server recipe book separately. Use `trackRecipes`, `trackStructures` and `includeIntegrationsInOverall` to choose their contribution. See [pack examples and API](../modpacks.md).

## Earn mastery

Discover an entry in Field Guide, then defeat the creature or harvest the matching block. Use the bookmark in Field Guide, **M**, or `/mastery` to open the collection. Each entry page shows its action, progress and bonuses by rank. Variants share progress when Field Guide puts them in the same entry.

| Entry | Action after discovery | Ranks I–VII | Rank VII bonuses |
| --- | --- | --- | --- |
| Passive creature | Defeat a creature of that species | 3, 8, 18, 36, 72, 125, 200 | +5% damage against that species |
| Hostile creature | Defeat a creature of that species | 3, 8, 18, 36, 72, 125, 200 | +5% outgoing damage and −4% incoming damage against that species |
| Boss | Defeat the boss. The first victory completes research | 3, 5, 8, 12, 20, 35, 60 | +5% outgoing damage and −4% incoming damage against that boss |
| Plant, ore or another block in the catalog | Harvest the block with a suitable tool. Standard crops must be mature | 3, 8, 18, 36, 72, 125, 200 | +5% mining speed for that block |

Default bonuses start at zero at rank I and increase linearly through rank VII. They apply automatically. If multiple entries apply to the same target, the highest value of each bonus applies. Enchantments and loot tables continue to work as usual.

Collection milestones count different entries at a given rank. A high-rank goal only considers entries that offer that rank. Collection milestones carry no passive bonus.

## Server configuration

Edit `config/fieldguidemastery-server.toml` on the server. Check for world-specific overrides in `serverconfig`. Use `/reload` after changing datapacks or tags.

| Setting | Purpose |
| --- | --- |
| `enabled`, `bonuses` | Enable mastery and passive bonuses independently |
| `practiceActions`, `trophyThresholds` | First and subsequent cumulative thresholds for ordinary entries |
| `bossThresholds` | Cumulative boss thresholds, including rank I |
| `damageCap`, `defenceCap`, `harvestCap` | Default top-rank bonus values as fractions between 0 and 1 |
| `requirementMultiplier`, `bonusMultiplier` | Global scaling for action requirements and bonuses |
| `allowCreative`, `allowFakePlayers`, `allowIndirectKills`, `allowPlacedBlocks` | Opt in to creative progress, fake players, indirect kills, or harvesting placed blocks |
| `entryRules` | Category, registry tag, and entry overrides |

Ordinary entries support 1–32 ranks. Use `trophyThresholds = []` for one ordinary rank or one value in a per-entry `ranks` list. Bosses have their own `bossThresholds` list. Stored ranks return if a pack later restores ranks removed from its active progression.

### Modpack example

```toml
requirementMultiplier = 1.0
bonusMultiplier = 0.8
entryRules = [
    "category:fieldguide:plants mining=off",
    "#block:minecraft:coal_ores ranks=3,12,32 mining=0,0.025,0.05",
    "entity:minecraft:cow ranks=3,8,18 attack=0,0.02,0.04",
    "entity:minecraft:villager enabled=false"
]
```

Settings apply in order from global defaults to categories, tags and exact entries. Within the same group, the last matching rule wins for each field. An exact `enabled=true` can restore an entry excluded by its category. Registry tags match the entry's primary target. Entry selectors use canonical IDs such as `entity:minecraft:cow` and `block:minecraft:diamond_ore`.

Use `ranks` for cumulative requirements and optional `research` for a research threshold before rank I. Each `attack`, `defence` or `mining` value is a fraction between 0 and 1. Short tracks repeat their last value, and `off` disables a bonus. The global multiplier also applies to custom tracks. Final values are capped at 100%. Invalid rules are logged and skipped. IDs or tags absent from the installed pack have no effect.

## Client settings and upgrading

Use `config/fieldguidemastery-client.toml` to configure research and rank notifications, their duration and limit, tooltips, progress indicators and motion mode (`FULL`, `REDUCED` or `OFF`).

Keep the world's `fieldguidemastery` folder when updating. Existing actions and ranks are retained, including former animal care actions. The legacy `actionOverrides` key remains in existing configurations. Creature progression uses kills in this version. The first format-1 import creates a `<UUID>.v1.bak` backup. Saved records for temporarily absent mods remain available when those mods return.

## Compatibility and limitations

Install matching releases of Mastery on the client and server for your loader. For Fabric, also install Fabric API and Forge Config API Port. Field Guide handles discoveries, descriptions and categories. Mastery supports ores whenever the installed Field Guide catalog contains a matching block entry. Virtual entries, structures, item entries and entities with specific NBT conditions remain available in Field Guide without practice ranks.

Direct hits and player-owned projectiles qualify by default. `allowIndirectKills` can also accept vanilla kill credit for indirect deaths. FakePlayer needs an existing Field Guide profile for its UUID. Placement protection covers observed block events after installing Mastery. Commands, pistons and mods that bypass ordinary block events can bypass placement tracking. Right-click harvesting only advances mastery if its implementation uses the standard break and harvest event sequence.
