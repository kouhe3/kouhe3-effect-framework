---
name: kouhe3-effect-framework
description: Write or modify Minecraft 26.4.1 Fabric providers, rules, effects, config, tags, or declared content for kouhe3's Effect Framework (kouhe3_effect_framework). Use when implementing a mod rewrite as a 100% bridge module, adding a provider, or fixing pre-launch/annotation-processor errors.
---

# kouhe3 Effect Framework Authoring

Use this skill when writing a mod that runs on **Minecraft 26.4.1 / Fabric / Java 25** and
uses `kouhe3_effect_framework`. The framework keeps behavior in pure Java rules and keeps
Minecraft/Fabric/Mixin access in its bridge. Do not add raw mixins or Fabric API dependencies
to a rewrite module when a managed slot can express the behavior.

## Core terms

| Term | Meaning |
|---|---|
| Provider | A `public final` class with a public no-arg constructor, annotated with `@Provides`, implementing the slot interface |
| Slot | A typed hook such as `Slots.BLOCK_USE` or `Slots.ENTITY_TICK`; `slots.json` is the machine-readable catalog |
| Mode | `FOLD` (multiple additive providers), `EXCLUSIVE` (one provider, may replace/cancel), `CHAIN` (ordered pipeline) |
| Rule | Pure logic in a provider's `apply(...)` returning `RuleResult` |
| Effect | Declarative mutation requested by a rule (`Effect.setBlock(...)`, etc.); bridge applies and validates it |
| Snapshot | Immutable view (`BlockSnapshot`, `ItemSnapshot`, `WorldSnapshot`, `ConfigSnapshot`, `PlayerSnapshot`) supplied to pure rules |
| Target selector | For block slots: exact block id, `#block_tag`, or `class:fully.qualified.BlockClass` |
| Contract | `needs` / `provides` / `forbids` names checked by pre-launch verification |
| Raw mixin/content | Existing mods that bypass providers; audited by pre-launch with `W0xx` warnings |

Terminology is also summarized in the repository `README.md`; `src/main/resources/META-INF/bridge/slots.json`
is the source of truth for slots, interfaces, modes, and allowed effects.

## Hard constraints

- Pure provider code and the API package must not reference `net.minecraft.*`, `net.fabricmc.*`,
  `org.spongepowered.*`, mixin annotations, reflection, `MethodHandles`, `Unsafe`, IO, or threads.
- A provider must be `public final`, implement its slot interface, and have a public no-arg
  constructor. Put `@Provides` on the class.
- Target ids, tags, state keys, and content ids must match
  `[a-z0-9_.-]+:[a-z0-9_./-]+`.
- No raw mixins in a managed rewrite module. If a slot/effect is missing, do not bypass the
  framework with reflection or a mixin; report the API gap.
- Rules must be deterministic. Use `context.random()` (`RuleRandom`), never `Math.random()` or
  static mutable state. State must use `StateView` / `RuleResult.withState`.
- Config must be read from `context.config()` (`ConfigSnapshot`); rules never open files.
- Do not keep Minecraft objects (`Level`, `BlockState`, `Entity`, `ItemStack`, etc.) in fields,
  return values, state, or effects. Use snapshots and ids.

## Minimal provider

```java
package example.mod;

import io.github.kouhe3.effectframework.api.*;
import java.util.List;

@Provides(
    slot = Slots.BLOCK_RANDOM_TICK,
    target = BlockTargets.GRASS_BLOCK,
    mode = SlotMode.FOLD
)
public final class GrassTickRule implements BlockRandomTickRule {
    private static final StateKey<Integer> COUNT =
            StateKey.of("example:grass_ticks", StateCodecs.INT);

    @Override
    public RuleResult apply(BlockTickContext context) {
        int next = context.state().getOrDefault(COUNT, 0) + 1;
        if (next < 3) {
            return RuleResult.empty().withState(COUNT, next);
        }
        return RuleResult.of(List.of(
                Effect.setBlock(context.pos().above(), BlockKey.of("example:ruby_block")),
                Effect.clearState(COUNT)
        ));
    }
}
```

Always return `RuleResult.empty()` or `RuleResult.of(...)`; never return `null` and never put
`null` in an effect list (`BRIDGE-E050`).

## `@Provides` modes and contracts

```java
@Provides(
    slot = Slots.BLOCK_USE,
    target = "#minecraft:crops",          // or "minecraft:wheat" or "class:...CropBlock"
    mode = SlotMode.FOLD,
    needs = "example:other_contract",
    provides = "example:my_contract",
    forbids = "example:bad_contract",
    scope = "world",                      // default "global"
    version = 1                           // default 1
)
```

- `FOLD`: all providers matching the target run on the same pre-tick snapshot; effect conflicts
  at the same position fail at runtime (`BRIDGE-E051`). Use for additive behavior.
- `EXCLUSIVE`: at most one provider per slot+target group. Block-class slots replace vanilla;
  entity tick still needs explicit `RuleResult.withCancel()` to cancel entity ticking; entity
  event slots cancel the vanilla event when `EXCLUSIVE`.
- `CHAIN`: every provider must set a unique `order` (smaller runs first); later providers see
  shared chain state and prior results. Missing/duplicate/invalid `order` fails (`E042/E043/E044`).
- Contracts are namespaced `namespace:path`; an unqualified key uses the provider's default
  `scope`/`version`, or write `scope/namespace:path@version`. A `needs` contract must be provided
  in the same slot+target group (`E060`; cross-slot is `E074`). `forbids` conflicts are `E061`;
  malformed keys are `E062`; needs+forbids overlap is `E063`; duplicate keys in one provider is
  `E064`. Duplicate `provides` only warns (`W023`).

## Target selectors

Block slots accept:

- exact block id: `minecraft:wheat`
- block tag: `#minecraft:crops`
- class hierarchy: `class:net.minecraft.world.level.block.CropBlock` (matches subclasses and interfaces)

Matching is exact id first, then tags, then classes. Multiple selectors hitting the same
slot+target group are allowed only for `FOLD`; non-FOLD overlap reports `BRIDGE-E058`.
Container/entity slots use exact registry ids (for example `minecraft:chest`,
`minecraft:player_inventory`, `minecraft:hopper_minecart`, `minecraft:pig`).

## Slot/context reference

Read `slots.json` for the complete current list. All contexts provide `target`, `pos`, `world`,
`input` (`tick`, `gameTime`, `worldSeed`), `random`, `state`, and `config`.

- `BLOCK_RANDOM_TICK` / `BLOCK_SCHEDULED_TICK` / `BLOCK_NEIGHBOR_CHANGED` / `BLOCK_PLACED` /
  `BLOCK_REMOVED`: implement `BlockRandomTickRule` / `BlockScheduledTickRule` /
  `BlockNeighborChangedRule` / `BlockPlacedRule` / `BlockRemovedRule`.
  `context.self()` is the current `BlockSnapshot`; `context.changedBlock()` is the neighbor/source
  or previous block when relevant.
- `BLOCK_USE` (`BlockUseRule`) and `BLOCK_USE_ITEM` (`BlockUseItemRule`): inspect
  `context.event()`: `item`, `actorId`, `hand`, `hitFace`, `sneaking`, `player`, and
  `slotIndex`. `beforeItem`/`afterItem` are populated in container slots. `BLOCK_USE` is also called through
  `useWithoutItem` and still carries the actual main-hand item snapshot.
- `BLOCK_BREAK` (`BlockBreakRule`): event carries `item` (tool) and `actorId`.
- `CONTAINER_CHANGED` (`ContainerChangedRule`): event carries `slotIndex`, `beforeItem`,
  `afterItem`, `actorId`; targets include block entities, entity containers, `minecraft:player_inventory`,
  and explicitly bound `SimpleContainer` (`minecraft:simple_container`).
- `BLOCK_ENTITY_TICK` (`BlockEntityTickRule`): target is the block-entity type id.
- `ENTITY_TICK` (`EntityTickRule`): `EntityTickContext` with `entityId` UUID; state is per entity.
- `ENTITY_DAMAGED` / `ENTITY_DEATH` / `ENTITY_SPAWN`: `EntityEventContext` with
  `EntityEvent` (`kind`, `amount`, `sourceId`, `actorId`); cancel with `withCancel()` where
  supported.

Useful snapshots:

- `BlockSnapshot`: `block()`, `properties()`, `propertyOptions()`, `tags()`, `classes()`,
  `is(BlockKey)`, `hasTag(...)`, `isClass(...)`. Property values are strings; check
  `propertyOptions().get(property)` before writing a value.
- `ItemSnapshot`: `itemId()`, `count()`, `tags()`, `components()`, `isEmpty()`, `hasTag(...)`,
  `component(id)`. Holder components use registry ids as strings (e.g.
  `minecraft:block_transformer -> minecraft:hoe`); empty stacks have empty id/count=0.
- `WorldSnapshot.blockAt(BlockPos)`: read-only block snapshot (do not mutate it).
- `ConfigSnapshot`: immutable `get(key, fallback)`, `getBoolean(key, fallback)`,
  `getInt(key, fallback)`. The host reads `config/kouhe3-effect-framework.properties`; tests can
  use `BridgeRuntime.runWithConfig(...)`. Missing/invalid values fall back to the rule's default.
- `PlayerSnapshot`: `infiniteMaterials()`, `foodLevel()`, `experienceLevel()`; use this for
  permission/resource gates instead of Minecraft player objects.
- `BlockEvent` fields: `item`, `actorId`, `hand` (`"MAIN_HAND"` / `"OFF_HAND"` / empty for
  useWithoutItem), `hitFace` (`UP`, `DOWN`, ...), `slotIndex` (`-1` if not container), `sneaking`,
  `player`.

## Effects

Factory methods on `Effect` (all validate arguments immediately):

| Effect | Use |
|---|---|
| `setBlock(pos, BlockKey)` / `setBlockState(pos, BlockKey, Map<String,String>)` | Request a block mutation; explicit properties are resolved/validated by bridge |
| `scheduleTick(pos, delayTicks)` | Schedule a block tick (`delayTicks >= 1`) |
| `clearState(StateKey<?>)` | Remove one key from current provider/CHAIN state |
| `dropItem(pos, ItemKey.of("minecraft:iron_hoe"), count)` / `dropLoot(pos, removeReplantItem)` | Drop an item or current block loot (tool-aware; optional replant-item consumption) |
| `spawnEntity(entityTypeId, pos)` | Spawn an entity type at a block position |
| `damageTool(amount)` | Damage current interaction tool (player interaction slots only) |
| `causeExhaustion(amount)`, `changeExperience(delta)` (nonzero, signed), `awardExperience(amount)` (positive), `playSound(id, source, volume, pitch)`, `awardStat(statType, target)` | Player interaction slots (`BLOCK_USE` / `BLOCK_USE_ITEM`); missing player context is `E054`; unknown sound/stat is `E059` |
| `damageEntity(amount)` / `removeEntity()` | Entity slots only (`E054` elsewhere) |

`AwardStat` types: `minecraft:block_mined`, `minecraft:item_used`, `minecraft:entity_killed`,
`minecraft:custom`. `PlaySound` uses a registered sound id (e.g. `minecraft:item.crop.plant`) and
source name (e.g. `PLAYERS`). Effects requiring a missing context fail with `E054`; only use
effects listed for the slot in `slots.json`.

## State, persistence, and cleanup

- State is isolated per provider for `FOLD`/`EXCLUSIVE`; `CHAIN` providers share one state scope.
  Use `StateKey.of("namespace:path", StateCodec<T>)` with built-in `StateCodecs.INT`, `LONG`,
  `BOOLEAN`, or `STRING` (or a custom codec); read via `context.state().get/getOrDefault`,
  write via `RuleResult.withState(key, value)` (one write per key per result).
- Keys are limited to 256 chars, encoded values to 4096 chars (`BRIDGE-E072`). Corrupt persisted
  values (`BRIDGE-E070`) cause the bridge to clear that scope and retry once.
- Block state is keyed by dimension+position; entity state by dimension+UUID. Bridge cleans up on
  block type change, chunk unload, entity removal, dimension/world deletion. Never store
  cross-world or cross-entity data in static fields.
- Use `ClearState`/`withState`; persistent storage uses the framework's SavedData versioning. Do
  not expect `StateView` to reflect a sibling FOLD provider's writes in the same tick.

## Content declarations (blocks/items)

For new blocks/items use `@Declares` on an empty declaration class instead of writing registry
code. The annotation processor generates `META-INF/bridge/content.jsonl`, resources, tags,
lang, simple recipes, and optional loot tables:

```java
@Declares(
    type = ContentType.ITEM,
    id = "example:ruby",
    itemTags = "example:gems",
    maxStackSize = 16,
    fireResistant = true
)
public final class RubyDeclaration {}
```

Supported content types are currently `ContentType.BLOCK` and `ContentType.ITEM` only. See
README "原生内容声明" for generated asset paths, `ResourcePolicy.MERGE/OVERWRITE`, and the
`-Aeffectframework.resourceRoots=...` compiler argument required when merging existing
resources. Declared content is registered at mod initialization; duplicate ids fail pre-launch
(`E065/E066/E067/E068/E069/E083–E087`).

## Build and dependency wiring (rewrite module)

- Add a normal Fabric mod with `fabric.mod.json` depending on
  `kouhe3_effect_framework` (plus Fabric Loader/Minecraft/Java); do not depend on Fabric API
  unless the mod itself needs it outside managed behavior.
- Compile against the framework **core API artifact** as `compileOnly` and also add it as
  `annotationProcessor` so `@Provides`/`@Declares` metadata is generated. In this repository the
  `examples/rightclickharvest/build.gradle` pattern is:

```groovy
dependencies {
    compileOnly files(rootProject.tasks.named('coreApiJar'))
    annotationProcessor files(rootProject.tasks.named('coreApiJar'))
}
```

- Provider metadata goes to `META-INF/bridge/providers.jsonl`; do not hand-edit it.
- Before launch the framework scans all mods' metadata and raw mixins/content. Fix every
  `BRIDGE-E0xx` error; `W0xx` warnings are `MAYBE UNSAFE` audit findings, not proof of a crash.

## Validation loop

Run the narrowest command first, then the full gate after the final edit:

1. `gradle compileJava` — catches annotation processor errors (`E001–E013`, `E040/E044`,
   `E080–E087`) and missing core API symbols.
2. `gradle test` — pure JVM tests.
3. `gradle runGameTest` — Fabric GameTests (slots, effects, state, content registration).
4. `gradle verifyConflictPreLaunch` — expected `BRIDGE-E041`/`WILL PANIC` rejection fixture.
5. `gradle verifyPersistenceRestart` — two-process state persistence and world deletion check.
6. `gradle build` — complete gate.

For an external mod, `gradle build` plus a real server launch is the minimum pre-launch check;
add a GameTest harness when behavior touches world state. Keep tests deterministic and isolate
scoped descriptors/config with `GameTestSupport` or `BridgeRuntime.runWithDescriptors(...)` /
`BridgeRuntime.runWithConfig(...)`.

## Error-code quick map

- `E020`: forbidden type/reference in pure code; `E050`: null rule result/effect; `E051`: same-pos
  conflicting `SetBlock`.
- `E052/E053/E055/E056/E057/E058/E059`: invalid block/item/entity id, invalid block property,
  overlapping non-FOLD selectors, unknown sound/stat.
- `E054`: effect not allowed in this slot or missing player/entity context.
- `E070/E071/E072`: corrupt/state encode/key-value limits.
- `E060/E061/E062/E063/E064/E074`: contract missing/conflict/malformed/needs-forbids/duplicate/
  cross-slot.
- `E065–E069`, `E083–E087`: content declaration/registration/resource errors.
- `W010–W039`: raw audit warnings (raw mixin target/overlap/order, raw content collisions).

## Pre-submit checklist

- [ ] Provider is `public final`, has public no-arg constructor, implements the exact slot interface.
- [ ] `@Provides` slot/target/mode valid; block selectors valid; `CHAIN` has unique `order`.
- [ ] Only uses allowed effects for the slot and snapshot/context fields for all data.
- [ ] No MC/Fabric/Mixin references, IO, threads, reflection, static mutable state, or `Math.random`.
- [ ] State keys/values bounded and provider/chain scope respected.
- [ ] Config defaults are supplied via `ConfigSnapshot` fallback; no file reads in rules.
- [ ] Generated metadata/resources are not hand-edited; build/jar duplicate strategy configured.
- [ ] Final `gradle test build` (or external build + server pre-launch) passes after the last edit.
