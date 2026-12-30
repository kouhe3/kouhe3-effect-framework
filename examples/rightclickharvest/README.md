# Right Click Harvest bridge rewrite (PoC)

100% bridge rewrite of [RightClickHarvest](https://github.com/JamCoreModding/RightClickHarvest)
(MIT, copyright Jamalam) on top of kouhe3's Effect Framework.

The rewrite has no raw mixin and no Fabric API dependency in the mod layer. It consists only of
10 `@Provides` class-selector rules on `BLOCK_USE` / `BLOCK_USE_ITEM` and uses framework effects
for block state replanting, loot drops, and tool durability. Class selectors cover modded
subclasses of `CropBlock`, `CocoaBlock`, `NetherWartBlock`, `SugarCaneBlock`, and `CactusBlock`;
item tags/components cover tagged modded hoes and `BLOCK_TRANSFORMER` hoe items.
See [POC_REPORT.md](POC_REPORT.md) for the scope, verification evidence, and remaining gaps.

Scope of this PoC (default upstream server behavior):

- Targets: classes and subclasses of `CropBlock`, `CocoaBlock`, `NetherWartBlock`,
  `SugarCaneBlock`, and `CactusBlock` (including wheat/carrots/potatoes/beetroots/vanilla crops).
- Right-click mature crops to harvest and replant at age 0 while preserving other properties
  (cocoa facing, modded crop properties in the snapshot).
- Drops use the vanilla loot table with the held tool; one replant item is removed from drops.
- Hoe detection uses `#minecraft:hoes`, tier tags (`rightclickharvest:low/mid/high_tier_hoes`),
  and the `minecraft:block_transformer = minecraft:hoe` component. Bundled tier tags mirror
  upstream: copper/iron (radius 1 cardinal), golden/diamond (radius 1 3x3), netherite
  (radius 2 diamond), wooden/stone (single block); hoe durability is damaged once per harvested
  block.
- Bundled block tags: `rightclickharvest:blacklist` (optional Farmer's Delight blocks),
  `rightclickharvest:hoe_never_required` (`minecraft:cocoa`), and
  `rightclickharvest:radius_harvest_blacklist` (`cocoa`, `sugar_cane`, `cactus`).
- Configuration is read only from the immutable `ConfigSnapshot` injected by the framework
  bridge (`config/kouhe3-effect-framework.properties`):
  `rightclickharvest.requireHoe` (false), `rightclickharvest.harvestInRadius` (true),
  `rightclickharvest.hungerLevel` (NONE/LOW/NORMAL/HIGH), and
  `rightclickharvest.experienceType` (NONE/COST/REWARD). Hunger/XP gates, exhaustion,
  XP point cost/orb reward, crop planting sound, and block/item usage stats are emitted through
  framework effects; warning feedback and claim-mod callbacks remain gaps.
- Sneaking, off-hand, immature crops, and sugar cane/cactus placement on the top face pass through.

Parity GameTests in `src/gametest/java/io/github/kouhe3/effectframework/gametest/RightClickHarvestGameTests.java`
cover empty-hand wheat, immature/sneaking pass-through, low/mid/high hoe tier radii, cocoa
radius with facing preservation, sugar cane/cactus bottom retention, top-face placement
pass-through, off-hand/creative/spectator interactions, Fortune seed drops, and beetroot
`CropBlock` subclass matching.

Known gaps intentionally left for the PoC report: config UI and warning feedback, client-side
sound semantics (the PoC broadcasts a server sound), replant-item statistics, claim-mod events,
and advancement criteria callbacks.
