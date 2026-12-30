# kouhe3 的效应框架

Fabric 26.4.1 的类型化行为槽与加载期验证框架。纯核类型位于
`io.github.kouhe3.effectframework.api`，bridge/mixin 位于 `fabric`，provider 元数据由
`@Provides` 注解处理器生成，原生内容元数据与资源由 `@Declares` 注解处理器生成。

## Provider 写法

```java
@Provides(
    slot = Slots.BLOCK_RANDOM_TICK,
    target = BlockTargets.GRASS_BLOCK,
    mode = SlotMode.FOLD,
    needs = "example:other_contract",
    provides = "example:my_contract",
    forbids = "example:bad_contract",
    scope = "world",     // 可选，默认 global
    version = 2          // 可选，默认 1
)
public final class MyRule implements BlockRandomTickRule {
    @Override
    public RuleResult apply(BlockTickContext context) {
        return RuleResult.of(List.of(
            Effect.setBlock(context.pos().offset(1, 0, 0), BlockKey.of("minecraft:stone"))
        )).withState(StateKey.of("example:counter", StateCodecs.INT), 1);
    }
}
```

`@Provides(target = ...)` 支持三种选择器：精确 id（`minecraft:wheat`）、方块标签
（`#minecraft:crops`）与方块类层级（`class:net.minecraft.world.level.block.CropBlock`）。
运行时按精确 id → 标签 → 类/父类/接口顺序匹配；多个选择器同时命中时仅允许 FOLD 组合，
非 FOLD 重叠报 `BRIDGE-E058`。`BlockSnapshot` 提供 `properties`、`propertyOptions`（属性全部
可能值）、`tags` 与 `classes`；`ItemSnapshot` 提供 `tags` 与 `components`（组件 id → 字符串值，
holder 类组件取注册表 id，例如 `minecraft:block_transformer = minecraft:hoe`）。

- `FOLD`：同目标多 provider 共存，基于同一 tick 前快照计算，effect 冲突运行时抛 `BRIDGE-E051`。
- `EXCLUSIVE`：同目标至多一个 provider；方块类槽取消原版行为；`ENTITY_TICK` 不再仅因 `EXCLUSIVE`
  取消整个实体 tick，必须返回 `RuleResult.withCancel()`；实体事件槽的 `EXCLUSIVE` 取消原版事件。
- `CHAIN`：每个 provider 必须声明唯一 `order`（小的先执行），后续能看到前一个的效果与共享 state；
  冲突报 `E042/E043/E044`。
- `RuleResult` 的 effects、stateWrites 不可变；`cancelled()`/`withCancel()` 显式请求取消当前动作。
- 契约键：默认作用域 `global`、版本 `1`；可写 `namespace:path`，也可写
  `scope/namespace:path@version`（例如 `world/example:cap@2`）。provider 的 `scope`/`version`
  是未限定契约键的默认值。
- `needs` 必须在同一个 `slot+target` 分组内有提供者：缺失报 `E060`，只在其他槽/目标组提供报
  `E074`（跨槽契约不跨 dispatch 传递）；`forbids` 按归一化后的 scope+version 匹配报 `E061`。
- 契约格式非法报 `E062`，同时 needs/forbids 同一契约报 `E063`，同一 provider 内重复报 `E064`。
- 重复 `provides` 策略：同一归一化契约被多个 provider 提供时一律允许执行，只报 `W023`
  警告；跨槽/跨目标重复会在警告中标注 `multiple slot/target groups`，不存在隐式优先级。
- 状态按 provider 隔离，CHAIN 共用一个 chain scope；方块类型变化会在移除规则执行后清理该位置状态。
- 状态 key/value 有长度上限（256 / 4096 字符），超限抛 `BRIDGE-E072`。

## 行为槽

| 槽 | 接口 | target | 事件上下文与效果 |
| --- | --- | --- | --- |
| `BLOCK_RANDOM_TICK` | `BlockRandomTickRule` | 方块 id | 随机刻；`changedBlock` 为 null |
| `BLOCK_SCHEDULED_TICK` | `BlockScheduledTickRule` | 方块 id | 调度刻 |
| `BLOCK_NEIGHBOR_CHANGED` | `BlockNeighborChangedRule` | 方块 id | `changedBlock` 为邻居来源方块 |
| `BLOCK_PLACED` | `BlockPlacedRule` | 方块 id | `changedBlock` 为放置前旧方块 |
| `BLOCK_REMOVED` | `BlockRemovedRule` | 方块 id | 移除前读取旧方块状态；`changedBlock` 为替换方块 |
| `BLOCK_USE` | `BlockUseRule` | 方块 id | `context.event()`：item（主手实际持有物，含 `useWithoutItem` 回退路径）、actorId、hitFace、sneaking、player（PlayerSnapshot） |
| `BLOCK_USE_ITEM` | `BlockUseItemRule` | 方块 id | `context.event()`：item、actorId、hand、hitFace、sneaking、player（PlayerSnapshot） |
| `BLOCK_BREAK` | `BlockBreakRule` | 方块 id | `context.event()`：tool、actorId；可 `DropItem` |
| `CONTAINER_CHANGED` | `ContainerChangedRule` | 方块实体类型 id、实体容器类型 id（如 `minecraft:hopper_minecart`）或 `minecraft:player_inventory` | `context.event()`：slotIndex、beforeItem、afterItem；玩家背包的 actorId 为玩家 UUID，玩家背包与实体容器 state 按实体 UUID 隔离（移动不丢失）；覆盖 `setItem`/`removeItem`/`clearContent` |
| `BLOCK_ENTITY_TICK` | `BlockEntityTickRule` | 方块实体类型 id | 方块实体 ticker |
| `ENTITY_TICK` | `EntityTickRule` | 实体类型 id | `EntityTickContext`：按实体 UUID 隔离 state；支持 `DamageEntity`/`RemoveEntity` |
| `ENTITY_DAMAGED` | `EntityDamagedRule` | 实体类型 id | `EntityEventContext`，damage/source/actor；可 `withCancel()` |
| `ENTITY_DEATH` | `EntityDeathRule` | 实体类型 id | `EntityEventContext`，可取消死亡 |
| `ENTITY_SPAWN` | `EntitySpawnRule` | 实体类型 id | `EntityEventContext`，可取消生成 |

效果（`Effect`）：

- `SetBlock(pos, block)`、`SetBlockState(pos, block, properties)`、`ScheduleTick(pos, delay)`、`ClearState(key)`；
- `DropItem(pos, item, count)`、`DropLoot(pos, removeReplantItem)`、`SpawnEntity(typeId, pos)`（所有槽可用，解析失败报 `E052/E053/E055/E056/E057`）；
- `DamageTool(amount)`（玩家交互槽，消耗当前交互工具耐久；无玩家上下文报 `E054`）；
- `CauseExhaustion(amount)`、`ChangeExperience(amount)`、`AwardExperience(amount)`、
  `PlaySound(soundId, source, volume, pitch)`、`AwardStat(statType, target)`（玩家交互槽；
  `PlaySound` 按当前方块位置播放，`AwardStat` 支持 `block_mined`/`item_used`/`entity_killed`/`custom`；
  缺少玩家上下文报 `E054`，未知 sound/stat 报 `E059`）；
- `DamageEntity(amount)`、`RemoveEntity()`（仅实体槽可用，其他槽抛 `E054`）；
- 规则返回 null/效果 null 报 `E050`；同位置冲突 SetBlock 报 `E051`。

运行时配置以不可变 `ConfigSnapshot` 注入 `BlockTickContext.config()`；规则只读快照，不读文件。
框架在 `config/kouhe3-effect-framework.properties` 存在时由 bridge 以 UTF-8 properties 加载，
否则为空快照；测试/嵌入方可用 `BridgeRuntime.runWithConfig(...)` 注入。`PlayerSnapshot`
提供 `infiniteMaterials`、`foodLevel`、`experienceLevel`，避免规则直接接触玩家对象。

`SimpleContainer` 没有世界上下文，需要在拥有者侧通过
`ContainerChangedBridge.bindSimpleContainer(container, level, pos, target, stateEntityId)`
显式绑定后由 mixin 派发（例如 `target = "minecraft:simple_container"`），不再使用时调用
`unbindSimpleContainer(container)` 释放绑定。

槽元数据在 `src/main/resources/META-INF/bridge/slots.json`，机器可读 schema 与代码同步。

## 原生内容声明

```java
@Declares(
    type = ContentType.BLOCK,
    id = "bridge_example:test_block",
    lightLevel = 7,
    destroyTime = 2.0f,
    explosionResistance = 3.0f,
    requiresCorrectToolForDrops = true,
    registerBlockItem = true,
    blockTags = "bridge_example:test_blocks",
    itemTags = "bridge_example:test_items",
    recipe = "bridge_example:test_block_recipe",
    recipeIngredients = {"minecraft:dirt", "minecraft:stone"},
    autoLootTable = true
)
public final class ExampleBlockDeclaration {}

@Declares(
    type = ContentType.ITEM,
    id = "bridge_example:test_item",
    itemTags = "bridge_example:test_items",
    recipe = "bridge_example:test_item_recipe",
    recipeIngredients = {"#minecraft:planks", "minecraft:stick"},
    maxStackSize = 16,
    fireResistant = true
)
public final class ExampleItemDeclaration {}
```

- 注解处理器生成 `META-INF/bridge/content.jsonl`，并生成/合并：
  - 方块：`assets/<ns>/blockstates/<path>.json`、`assets/<ns>/models/block/<path>.json`、
    `assets/<ns>/textures/block/<path>.png`；`registerBlockItem=true` 时再生成 `assets/<ns>/items/<path>.json`；
  - 物品：`assets/<ns>/items/<path>.json`、`assets/<ns>/models/item/<path>.json`、`assets/<ns>/textures/item/<path>.png`；
  - 翻译：`assets/<ns>/lang/en_us.json`（按 namespace 合并 block/item 名称）；
  - 标签：`data/<tagNs>/tags/<block|item>/<path>.json`（按标签合并 values）；
  - 配方：`data/<recipeNs>/recipe/<path>.json`（shapeless，支持 `#tag` 原料）；
  - 方块战利品：`autoLootTable=true` 时 `data/<ns>/loot_table/blocks/<path>.json`。
- 资源冲突策略由 `@Declares(resourcePolicy = ResourcePolicy.MERGE|OVERWRITE)` 控制：
  - `MERGE`（默认）：lang 按 key 合并（已有 key/值优先，缺失生成项补齐）；tag 保留原有字段与
    `values` 条目，仅在缺失时追加生成的 id；其余独立文件（blockstate、模型、item definition、
    配方、战利品表、贴图）若已存在则保留，不覆盖。
  - `OVERWRITE`：生成内容整体替换同名已有文件。
  - 同一共享资源（同命名空间 `lang/en_us.json` 或同一 tag 路径）的所有声明必须使用相同策略，
    否则报 `E087`；已有 lang/tag JSON 无法解析或结构不兼容（如 tag 的 `values` 非数组）报
    `E086`，此时不写入元数据或任何资源。
  - 已有资源按 `-Aeffectframework.resourceRoots=<目录...>`（`File.pathSeparator` 分隔）→
    `CLASS_OUTPUT` → `CLASS_PATH` 顺序查找。Gradle 编译时自己的 `src/main/resources` 不在
    `compileJava` classpath 上，需要显式传入资源目录：
    ```groovy
    tasks.withType(JavaCompile).configureEach {
        options.compilerArgs += ["-Aeffectframework.resourceRoots=${sourceSets.main.resources.srcDirs.join(File.pathSeparator)}"]
        inputs.files(sourceSets.main.resources).withPropertyName('contentResources')
    }
    jar {
        duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    }
    ```
    `inputs.files` 让资源变化触发重新编译；`duplicatesStrategy = EXCLUDE` 避免 `build/classes`
    中的合并产物与 `build/resources` 中的原文件在 jar 内重复，classes 输出排在前面，合并后的
    lang/tag 会覆盖原条目。
- 属性范围/组合错误报 `E083/E084`；pre-launch 校验非法 id（`E066`）、重名声明（`E065`）、
  生成的 BlockItem 与显式 ITEM 撞 id（`E069`）、资源合并失败（`E086`）、共享资源策略冲突
  （`E087`）、缺失生成资源（`E085`）以及声明内容与 raw mod
  资源路径推断出的内容 id 冲突（`E067`，见 `RawContentScanner`）。
- `EffectFrameworkMod` 初始化时 `ContentRegistrar` 注册到 `BuiltInRegistries.BLOCK` / `ITEM`
  （含 `BlockItem`、方块属性、物品 `maxStackSize`/`fireResistant` 属性）；运行时重复注册报 `E068`。
- 机器可读 schema：`src/main/resources/META-INF/bridge/content.schema.json`。

## 状态系统

- 方块状态按 `(dimension, pos, scope)` 隔离；实体状态按 `(dimension, entityId, scope)` 隔离，
  `ENTITY_TICK/ENTITY_DAMAGED/ENTITY_DEATH/ENTITY_SPAWN` 使用实体 UUID scope。
- `StateStore` 包含 `snapshot/apply/clearKey/clearScope/clearPosition`、实体版本
  `snapshotEntity/applyEntity/clearEntityKey/clearEntityScope/clearEntity` 以及
  `clearChunk/clearDimension/clearAll`。
- 容量：`InMemoryStateStore(maxLocations)` 与 `StateSavedData(maxLocations)` 使用访问序 LRU，
  默认 10000 个 location；`StateSavedData.TYPE` 持久化到 `world/data/kouhe3_effect_framework/block_state.dat`。
- 持久化格式带 `version`（当前 `CURRENT_DATA_VERSION=2`）与 `entities` 列表；v1 文件自动迁移，
  高于当前版本的文件安全丢弃为空并记录警告（`recoveredFutureVersion()` 可观测）。
  `DataFixTypes.SAVED_DATA_MAP_DATA` 作为通用 SavedData 类型，格式版本由本框架自己的
  `version` 字段管理。
- 损坏状态值（`BRIDGE-E070`）在 dispatch 中会被检测：清理对应 scope 并用空 state 重试一次规则。
- 清理：方块类型变化在 `Level.setBlock` 返回时清理旧位置状态（移除规则先执行）；直接移除回调后也清理；
  区块卸载通过 `ServerLevel.unload` 清理该区块位置状态；实体移除清理该 UUID 全部状态；世界删除随
  世界目录中 SavedData 文件删除自然清理，也可调用 `clearDimension`。
- 并发：存储实现方法 synchronized（服务端单线程写入为主，读也安全）；规则本身仍应在服务端线程执行。

## Raw 审计

- Raw mixin（`RawMixinAuditor`）：
  - `W020` 命中 bridge 托管目标（`BridgeManagedTargets`，覆盖所有新增槽目标方法）；
  - `W021` 高危重叠：Overwrite 与任意注入、双 Redirect（call site target 兼容时）、
    双 WrapOperation、同 ordinal ModifyConstant/ModifyVariable；
  - `W022` 同 injection point 的 Inject 顺序依赖重叠（RETURN/TAIL/HEAD）；
  - 诊断包含 priority 与仲裁建议（同 priority 时提示 load order 不保证）；支持
    ModifyVariable ordinal/index、ModifyConstant、Redirect call site target、MixinExtras 注入器；
  - mixin 配置支持 common/server/client 环境并按 server 启动过滤、去重。
- Raw content（`RawContentAuditor` / `RawContentScanner`）：
  - `W030` replace=true tag 清空风险；`W031` 多来源 tag；`W037` replace=false 合并出现重复 value；
  - `W032` 重复 recipe 文件；`W034` crafting（shapeless/shaped）与烹饪（smelting/blasting/smoking/
    campfire_cooking）、stonecutting、smithing_transform/trim、村民交易语义碰撞；
  - `W038` 重复 trade 文件；`W035` 重复 loot table；`W039` 同路径 loot table 内容不同；
  - `W036` 重复 advancement；`W033` JSON/归档解析失败（不中断其他文件）；
  - `RawContentAuditor.scanArchive` 读取 `datapacks/<pack>/data/...`、嵌套 jar/zip（递归深度 3，
    不合法归档降级为 W033）；`RawContentScanner` 从 raw mod 的 assets/data 路径推断内容 id 供 E067 检查。
- 基准：`RawAuditExtendedTest` 包含 800+ 合成文件在 5 秒阈值内完成、坏 JSON 降级、归档嵌套；
  `RawMixinAuditorTest` 覆盖误报/漏报边界（Inject+Inject 无 injection point 不报、不同 ordinal
  不报、不同 Redirect call site 不报、错误 overload 不报等）。
- 真实 jar 基线：`docs/raw-audit-baseline.md`；可用 `gradle rawAudit -PrawAuditJars=...`
  扫描外部 Fabric mod jar，输出包含 SHA-256、诊断和耗时的 JSON（`RawAuditCommand`）。
  当前 W021/W022 只比较不同 modId 的 overlap，忽略同模内部 mixin 对。

## 机器可读资源

- Agent skill：`.agents/skills/kouhe3-effect-framework/SKILL.md`（外部作者/LLM 的
  provider、效果、配置、内容声明与验证流程入口）。
- `src/main/resources/META-INF/bridge/slots.json`：14 个槽目录与效果/状态范围。
- `src/main/resources/META-INF/bridge/provider.schema.json`：`providers.jsonl` 每行字段 schema。
- `src/main/resources/META-INF/bridge/content.schema.json`：`content.jsonl` 每行字段 schema。
- 生成产物：provider/content mod 内的 `META-INF/bridge/providers.jsonl` 与 `content.jsonl`。

## 错误码目录

- AP/元数据：`E001/E002/E003/E004/E005/E006/E007/E008/E009/E010/E011/E012/E013/E040/E044/E080/E081/E082`；
  `E030/E031`（运行期解析 provider/content 元数据失败）。
- 纯度/模式：`E020`（禁止类型引用），`E040/E041/E042/E043/E044`（模式/order 冲突），
  `E050/E051`（dispatch 空结果/SetBlock 冲突）。
- 契约：`E060`（缺提供者），`E061`（forbids 冲突），`E062`（非法键/scope/version），
  `E063`（needs+forbids），`E064`（provider 内重复），`E074`（跨槽 needs），`W023`（重复 provides）。
- 内容：`E065`（重复声明），`E066`（非法 id），`E067`（与 raw 内容 id 冲突），
  `E068`（运行时重复注册），`E069`（BlockItem 与显式 ITEM 冲突），
  `E083/E084`（属性/资源声明非法），`E085`（缺少生成的资源），
  `E080/E081/E082`（注解处理器阶段错误），`E086`（已有资源无法合并/生成冲突），
  `E087`（共享资源策略冲突）。
- 运行时/状态：`E052/E053`（方块 id 解析），`E054`（槽不支持该效果/缺少交互上下文），
  `E055`（物品 id 解析），`E056`（实体类型解析），`E057`（方块状态属性名/值非法），`E070`（状态解码失败），
  `E058`（多个目标选择器重叠命中且包含非 FOLD provider），
  `E059`（sound/stat/stat target 无法解析或未知），
  `E071`（状态编码失败），`E072`（状态 key/value 超限）。
- Raw/加载期警告：`W010/W011`（provider 类字节缺失/不可读），`W012/W013`（mixin 配置/类缺失），
  `W020/W021/W022/W023`（raw mixin 目标/重叠/顺序/契约重复），`W030–W039`（raw content）。

## 验证命令

- `gradle test`：纯 JVM 单测。
- `gradle runGameTest`：Fabric GameTest，覆盖 14 个槽（含实体、交互、容器、方块实体 tick、
  移除顺序、状态恢复/迁移/隔离）、声明内容注册与 raw 审计 fixture。
- `gradle runClientGameTest`：真实客户端资源加载验证，覆盖 `MERGE` / `OVERWRITE` 生成的
  blockstate、block/item model、item definition、block/item texture 与 lang。
- `gradle verifyConflictPreLaunch`：期望启动前拒绝冲突 mod（`BRIDGE-E041`）。
- `gradle verifyPersistenceRestart`：两个独立服务端进程共用世界目录验证状态跨重启保留，删除世界目录后再次启动确认状态随世界文件清除。
- `gradle build`：运行以上检查与打包。

## 真实模组重写 PoC

- `examples/rightclickharvest/`：RightClickHarvest（MIT）默认服务端行为的 100% bridge 重写示例，
  无 raw mixin、无 Fabric API 依赖；通过 10 个 class-selector provider 组合
  `BLOCK_USE` / `BLOCK_USE_ITEM`、`SetBlockState`、`DropLoot`、`DamageTool` 与
  `BlockSnapshot`/`ItemSnapshot` 元数据。PoC 报告见 `examples/rightclickharvest/POC_REPORT.md`。

## 边界

客户端渲染/视觉槽、网络同步、完整 content std、WASM/DSL 沙箱、非 Fabric 加载器适配不在当前范围。
