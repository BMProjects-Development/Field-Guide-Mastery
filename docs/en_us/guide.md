# Field Guide: Mastery guide

[Getting started](#getting-started) · [Mastery](#mastery) · [Collection](#collection) · [Advancements](#advancements) · [Configuration](#configuration) · [Existing worlds](#existing-worlds)

## Getting started

Install the addon and Field Guide on both client and server. Discover entries normally in Field Guide. Mastery preserves the original scanning, discovery requirements and categories.

Craft a **Field Guide** at a crafting table: place a regular book in the center and four short grass items (`minecraft:short_grass`) above, below, left and right, leaving the corners empty. Collect short grass with shears. Obtaining a regular book unlocks the recipe in the recipe book.

Right-click with the guide in hand to open Field Guide's main catalog, with its entries, categories and Mastery bookmark. The item uses Field Guide's original closed-book item texture, is reusable, and is also available in its own **Field Guide: Mastery** creative tab. It works without enabling Field Guide's own optional book item.

Use the Mastery bookmark in the book, press **M**, or run `/mastery`. The progress label on a native creature or plant page opens its Mastery entry. A short explanation appears on first use.

After discovery, practice with the species. Monsters use kills; plants use harvesting; peaceful creatures use breeding, taming, shearing, milking, trading or repairing golems. Only server-confirmed actions count. Repeated empty clicks do not grant progress. Creative and spectator players do not gain practice.

Three interactions normally complete research. Research unlocks immediately when requirements are met, even with the book closed. Further mastery levels and collection milestones also unlock automatically. Existing worlds keep accumulated actions: ready research completes on login without additional actions.

Player-placed plants cannot be repeatedly placed and broken to farm progress. Mature cultivated crops remain harvestable; breaking immature crops does not grant practice.

## Mastery

Further interactions after research continue the same entry's count. The default thresholds are 10, 25, 50, 100, 250 and 500 actions. Server owners may adjust them.

Bosses retain their separate thresholds: 3, 5, 10, 25, 50, 100 and 250 victories. The first victory discovers the entry through Field Guide and automatically completes research; the first trophy requires three victories.

Bonuses are automatic and specific to the corresponding species or plant. Level I grants no extra power. Later levels gradually reach the default caps of 5% attack, 4% defence or 5% harvest speed. Harvest mastery changes speed, not drop quantities.

No equipment slots, manual abilities or reward items are required. Previously earned levels are retained when thresholds increase.

## Collection

The left page contains search, a cycling filter and paged entries. Bookmarks use Field Guide's categories and have their own pagination. Filters show all entries, unlocked trophies or ongoing research.

The right page shows the selected object, status, level and progress. Hover briefly over an entry or its details for exact requirements, the next level and passive bonuses. Undiscovered names and appearances remain hidden. Field Guide's category and search visibility settings are respected.

Collection milestones retain the existing achievements for researching multiple species, globally and per category. They are virtual achievements without equipment or currencies. Already earned milestones remain available when the pack catalog changes.

**Share** publishes a plain text trophy card in chat with a short cooldown. You can also use `/mastery share entity:minecraft/zombie`. There are no comparisons, contests or trading systems.

## Advancements

The standard Minecraft advancements screen has a **Field Guide: Mastery** overview tab and separate **Mastery: …** tabs for Field Guide categories, including creatures, monsters, plants, bosses and pack-defined categories. Discover an entry or earn a category medal to reveal its tab.

The overview contains first discoveries, the first trophy, cumulative kill milestones and global collection medals. Species discoveries, trophy ranks and category medals appear in their category tabs. Medals form sequential chains by trophy count. Each species has one stable home when it belongs to multiple categories; bosses use the boss tab.

- Discovering your first creature grants **First encounter**. Every creature and plant discovery also has its own advancement.
- Cumulative kill milestones are 5, 10, 25, 50, 100, 250, 500 and 1000 mobs. Server-confirmed deaths credited to the player count, including peaceful mobs and species not yet discovered in the book. Players, armor stands, cancelled deaths, creative mode and spectators do not count.
- Your first trophy, each trophy at each rank, and collection milestones receive separate advancements automatically with actual Mastery progress, including the special boss thresholds.

Entry-specific advancements remain hidden until earned, preserving undiscovered species. Modded entries use Field Guide's catalog. Existing discoveries and trophies are credited automatically on login and data reload. Moving advancements between tabs retains their IDs and earned progress. The cumulative kill count survives restarts and starts with this version: the old practice counts cannot reconstruct a reliable total.

## Configuration

The world's `serverconfig/fieldguidemastery-server.toml` controls progression:

- `practiceActions`, `trophyThresholds`: automatic research and mastery requirements;
- `bonuses`: enable passive rewards;
- `damageCap`, `defenceCap`, `harvestCap`: bonus caps;
- `actionOverrides`: the interaction for a canonical Field Guide entry ID.

For example, `actionOverrides = ["entity:minecraft/cow=breed"]` restricts cow practice to breeding. Actions are `kill`, `breed`, `tame`, `shear`, `milk`, `trade`, `repair` and `harvest`. Use the native entry ID for modded species. The species and NeoForge event must actually support that action; arbitrary clicks never count.

Client settings live independently in `config/fieldguidemastery-client.toml`:

- `animations`: `FULL`, `REDUCED` or `OFF`;
- `trophyNotices`, `levelNotices`: notifications for earned trophies and levels;
- `noticeMillis`: duration, default 3600 ms;
- `visibleNotices`: simultaneous notices, default two;
- `introSeen`: whether the introductory explanation has been dismissed.

Duplicate notices merge and the pending queue is bounded to 24. Ordinary intermediate progress appears in the book without a large notification.

## Existing worlds

Player data remains in the world's `fieldguidemastery/<UUID>.json`. Old saves receive a preserved `<UUID>.v1.bak` backup before conversion to schema 2. Counts, research dates, variants and trophies remain intact. Equipment and minigame fields no longer participate in gameplay.

Discoveries intercepted by the prototype are restored once in native Field Guide without granting discovery rewards again. Restoration waits for original prerequisites when necessary. Entries from removed mods remain safely stored. Invalid or unknown future saves are not overwritten; details are logged by the server.

Ordinary registered modded creatures and plants use Field Guide's catalog. Virtual entries, structures and entries with special NBT conditions are excluded from automatic mastery rules. Peaceful species without an applicable care interaction need pack-specific configuration; killing them is not required by default.
