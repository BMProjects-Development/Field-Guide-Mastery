# Modpack integration

## Server settings

Back up the world, then edit `config/fieldguidemastery-server.toml` on the host. A world-specific server configuration takes precedence where supported. Restart the server after editing. Use `/reload` for datapacks.

```toml
discoveryStages = [10, 25, 50, 75, 90, 100]
excludedMods = ["example"]
entryRules = ["category:fieldguide:animals enabled=false", "entity:minecraft/cow enabled=true"]
disabledAdvancements = ["kills"]
trackStructures = true
trackRecipes = true
includeIntegrationsInOverall = false
```

Discovery measures distinct entries unlocked in the server's Field Guide. A creature that appears twice counts once overall and once in each relevant category. Practice ranks remain action-based. Entry rules govern practice targets and their inclusion in discovery totals. Namespaces use the underlying block or entity where available. Categories without a practice target can still have discovery statistics.

The milestone list accepts whole percentages from 1 to 100. Duplicate values collapse. An empty list turns percentage stages off. The advancement switches accept `kills`, `discoveries`, `trophies`, `medals` and `stages`. They stop new grants in the chosen group. Restoring saved facts never runs advancement rewards. A larger catalog may lower today's percentage. Already credited milestones stay recorded.

Recipes & Structures provides the `fieldguide_overhaul:landmarks` category. Mastery reads its Field Guide unlocks. The separate `fieldguidemastery:recipes` scope uses known non-special recipes in the server recipe book. Client-only viewer recipes and previews are outside this count. Enable `includeIntegrationsInOverall` to count these optional scopes toward the total. Recipe book changes can take up to five seconds to appear at 20 TPS.

## Datapack

For Minecraft 1.21.1 use a normal datapack with pack format 48. Put this example in `data/farm/mastery/categories/pasture.json`.

```json
{
  "translation": "farm.category.pasture",
  "entries": ["entity:minecraft/cow", "entity:minecraft/sheep", "#entity:minecraft:skeletons", "#block:minecraft:flowers", "farm:*"],
  "thresholds": [25, 50, 100]
}
```

Use canonical Field Guide entry IDs. The two tag selectors match indexed practice targets. A namespace selector includes eligible content from that mod. These selectors form a union, with duplicates removed. Omit thresholds to inherit the server list. Put translations in the accompanying resource pack, or omit `translation` to show the category ID. Empty categories and malformed files are skipped. Existing Field Guide categories take precedence. Additional categories appear on the statistics page and do not inflate the overall count.

For a one-time reward on the next 50% crossing, create `data/farm/advancement/pasture.json`.

```json
{
  "criteria": {
    "half": {
      "trigger": "fieldguidemastery:stage",
      "conditions": {"scope": "category/farm:pasture", "percent": 50}
    }
  },
  "rewards": {"experience": 25}
}
```

The percentage must be a configured stage in that scope. Other scopes include `overall`, `mod/minecraft` and `source/farm:quests`. The trigger fires for a new crossing during gameplay. Reloading a pack, logging in above the threshold or adding an already-completed category creates a silent baseline. Keep IDs stable across pack revisions.

## Java API

On either loader, use `org.bmp.fieldguidemastery.api.MasteryApi` and `Progress` on the server thread. Read after Field Guide finishes initializing the player. A missing scope returns `Progress.EMPTY`. An empty scope never counts as completed. Values are immutable snapshots.

```java
Progress all = MasteryApi.overall(player);
int remaining = all.remaining();
Progress farm = MasteryApi.category(player, "farm:pasture");
boolean complete = farm.reached(100);
double fraction = MasteryApi.mod(player, "minecraft").fraction();
int nextPercent = all.next(); // 0 when there is no next stage
```

Register a source once during initialization. Return the number completed, the total and the stages, for example from another quest system. A source has its own row and does not change overall discovery. Keep callbacks fast. Close both handles when unloading the integration.

```java
AutoCloseable source = MasteryApi.registerSource(ResourceLocation.parse("farm:quests"),
    player -> new Progress(completedQuests(player), 12, List.of(50, 100)));
AutoCloseable events = MasteryApi.listen(new MasteryApi.Listener() {
    @Override public void changed(ServerPlayer p, String scope, Progress before, Progress now) {
        // Refresh a quest display.
    }
    @Override public void milestone(ServerPlayer p, String scope, int percent) {
        if (scope.equals("source/farm:quests") && percent == 100) p.giveExperiencePoints(25);
    }
});
```

External sources are sampled every 100 ticks. Use `MasteryApi.get(player, "source/farm:quests")` for their snapshots. Do not retain player objects in global listeners.

## KubeJS on NeoForge

Use Java interop in `kubejs/server_scripts/mastery.js`. This example waits for initial synchronization before querying the player. For rewards, the datapack criterion above also accepts a vanilla reward function.

```js
const Mastery = Java.loadClass('org.bmp.fieldguidemastery.api.MasteryApi')
PlayerEvents.loggedIn(event => {
  const player = event.player
  event.server.scheduleInTicks(12, () => {
    console.info(Mastery.overall(player).known())
    console.info(Mastery.category(player, 'farm:pasture').reached(100))
    console.info(Mastery.mod(player, 'minecraft').reached(50))
  })
})
```

This integration uses the installed Java API and vanilla advancements. No custom KubeJS event group is registered. KubeJS is optional.
