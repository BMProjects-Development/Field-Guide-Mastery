# Field Guide: Mastery guide

[Getting started](#getting-started) · [Mastery](#mastery) · [Collection](#collection) · [Advancements](#advancements) · [Configuration](#configuration) · [Existing worlds](#existing-worlds)

## Getting started

Install the addon and Field Guide on both client and server. Discover entries normally in Field Guide. Mastery preserves the original scanning, discovery requirements and categories.

To open the guide with an item, use Field Guide's built-in book (`fieldguide:field_guide`). Set `enableFieldGuideItem: true` in its `config/fieldguide-server.json` and restart both client and server. Keep `enableFieldGuideScanning: false` for right-click to open the book menu; enabling scanning changes the book's action. Mastery does not add a separate book, book recipe or creative tab.

Use the Mastery side bookmark in the book, press **M**, or run `/mastery`. On a native creature or plant page the bookmark opens its Mastery entry. The book bookmark on a trophy page opens the original Field Guide entry. A short explanation appears on first use.

After discovery, practice with the species. Monsters use kills; plants use harvesting; peaceful creatures use breeding, taming, shearing, milking, trading or repairing golems. Only server-confirmed actions count. Repeated empty clicks do not grant progress. Creative and spectator players do not gain practice.

Three interactions normally complete research. Research unlocks immediately when requirements are met, even with the book closed. Further mastery levels and collection milestones also unlock automatically. Existing worlds keep accumulated actions: ready research completes on login without additional actions.

Player-placed plants cannot be repeatedly placed and broken to farm progress. Mature cultivated crops remain harvestable; breaking immature crops does not grant practice.

## Mastery

Further interactions after research continue the same entry's count. The default thresholds are 10, 25, 50, 100, 250 and 500 actions. Server owners may adjust them.

Bosses retain their separate thresholds: 3, 5, 10, 25, 50, 100 and 250 victories. The first victory discovers the entry through Field Guide and automatically completes research; the first trophy requires three victories.

Bonuses are automatic and specific to the corresponding species or plant. Level I grants no extra power. Later levels gradually reach the default caps of 5% attack, 4% defence or 5% harvest speed. Harvest mastery changes speed, not drop quantities.

No equipment slots, manual abilities or reward items are required. Previously earned levels are retained when thresholds increase.

## Collection

The first spread follows Field Guide's layout: a category cover, counter and original progress bar on the left, with recent trophies on the right. Later spreads use a 3×3 grid on each page. Search sits below the book; clicking the right heading cycles through all entries, unlocked trophies and ongoing research. Tabs use Field Guide's original categories, with arrows for extra categories.

Click a trophy to open a separate spread with the preview, level, bonuses, counter and progress bar on the left, and notes on the right. Instruction labels such as **Harvest plants** are omitted. The progress bar stays above the bottom paper edge, including entries with two bonuses. Clicking a discovered preview plays its original mob, block or item sound and a short compression animation. Reduced and disabled animation settings are respected. There is no preview hint or large collection hover card.

The bottom-right strip shows trophy levels in place of biomes. Locked levels carry a padlock. Hovering displays requirements, progress and prospective bonuses below the preview; clicking pins that level. Attack, defence or harvest bonuses use Field Guide's native attribute renderer with readable labels. Use the arrows or mouse wheel to browse levels. The latest trophy date appears only when hovering the title quill, in a standard Minecraft tooltip. Field Guide's date visibility and format settings apply, including in-game days and real dates. Old trophies without a recorded award time show the saved real research date labelled **Studied**; earning another rank replaces it with the new trophy's date.

Species notes are shared with the original Field Guide entry and saved by Field Guide; medal notes are saved in the player's Mastery progress on the server. The notes editor scrolls. Field Guide's setting that disables description editing also applies here. Undiscovered entries retain a silhouette and a hidden name; category and search visibility settings are respected.

Collection milestones retain the existing achievements for researching multiple species, globally and per category. They are virtual achievements without equipment or currencies. Already earned milestones remain available when the pack catalog changes.

The scroll side button (**Share**) publishes a plain text trophy card in chat with a short cooldown. You can also use `/mastery share entity:minecraft/zombie`. There are no comparisons, contests or trading systems.

## Advancements

The standard Minecraft advancements screen has one compact **Field Guide: Mastery** tab. With the default seven mastery ranks, it contains just 18 nodes including the root, regardless of the number of species or categories in the pack.

The overview contains the first creature discovery, the first trophy, cumulative kill milestones and a short chain of one collection milestone per rank: normally 10 trophies at that rank. Catalogs smaller than 10 require the whole catalog instead. Browse species, plants, bosses and all medals in the collection (**M**), which already provides search, categories, filters and pages.

- Discovering your first creature grants **First encounter**.
- Cumulative kill milestones are 5, 10, 25, 50, 100, 250, 500 and 1000 mobs. Server-confirmed deaths credited to the player count, including peaceful mobs and species not yet discovered in the book. Players, armor stands, cancelled deaths, creative mode and spectators do not count.
- Species discoveries, each trophy at each rank, and all collection milestones still receive advancements automatically with actual Mastery progress, including the special boss thresholds. These records have no tree display, so they create no extra nodes, tabs or native toasts. Mastery notifications continue to work.

Modded entries use Field Guide's catalog. Existing discoveries and trophies are credited automatically on login and data reload. The compact view retains all previous advancement IDs and earned progress; even completing the whole catalog cannot expand the tree. Explicit datapack advancement definitions take precedence and can customize the display. The cumulative kill count survives restarts and starts with the version that introduced it: the old practice counts cannot reconstruct a reliable total.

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

Duplicate notices merge and the pending queue is bounded to 24. Mastery cards use Minecraft's shared toast queue alongside Field Guide and advancements, so they do not overlap. Minecraft's notification display time accessibility setting also applies. Ordinary intermediate progress appears in the book without a large notification.

## Existing worlds

Player data remains in the world's `fieldguidemastery/<UUID>.json`. Old saves receive a preserved `<UUID>.v1.bak` backup before conversion to schema 2. Counts, research dates, variants and trophies remain intact. Equipment and minigame fields no longer participate in gameplay.

Discoveries intercepted by the prototype are restored once in native Field Guide without granting discovery rewards again. Restoration waits for original prerequisites when necessary. Entries from removed mods remain safely stored. Invalid or unknown future saves are not overwritten; details are logged by the server.

Ordinary registered modded creatures and plants use Field Guide's catalog. Virtual entries, structures and entries with special NBT conditions are excluded from automatic mastery rules. Peaceful species without an applicable care interaction need pack-specific configuration; killing them is not required by default.
