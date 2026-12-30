# RightClickHarvest Bridge Rewrite PoC Report

## 结论

RightClickHarvest 的默认服务端行为可以在不写 raw mixin、不依赖 Fabric API 的前提下，
以纯 `@Provides` 规则 + bridge 通用效果完成重写。它验证了当前“类型化槽 + 集中 bridge +
加载期审计”路线的可行性，也暴露了框架下一步应该补什么、不应该急着补什么。

- 改写实现提交：`25eefb4`（`Add RightClickHarvest bridge rewrite PoC`）
- 上游对照快照：`probe-rch` `e480630b`（MIT，Jamalam360）
- 目标版本：Minecraft 26.4.1 / Fabric，Java 25
- 改写模块：`examples/rightclickharvest`，无 raw mixin、无 Fabric API 依赖
- provider：从按原版目标 id 声明所需的 `8 × 2 = 16` 个，合并为 `5 × 2 = 10` 个 class-selector provider
- 上游唯一的 accessor mixin `CropBlockAccessor`（读取 `CropBlock.getAgeProperty()`）被
  `BlockSnapshot.propertyOptions` + 通用 `age` 属性解析替代，改写后 raw mixin 为 0

## 范围

### 已实现

- 5 个方块类选择器（`CropBlock`、`CocoaBlock`、`NetherWartBlock`、`SugarCaneBlock`、
  `CactusBlock`）分别提供 `BLOCK_USE` / `BLOCK_USE_ITEM` 规则；类选择器覆盖子类。
- 成熟度、补种年龄和属性保留基于 `BlockSnapshot.properties` 与 `propertyOptions`，
  不再硬编码每种作物的最大年龄。
- 锄头识别：`#minecraft:hoes`、`rightclickharvest:low/mid/high_tier_hoes`、
  `minecraft:block_transformer = minecraft:hoe` 组件。
- 半径收获：铁/铜 1 格十字，金/钻石 1 格 3×3，下界合金 2 格菱形；工具按收获方块数扣耐久。
- 甘蔗/仙人掌保留底块、收获上层；可可保留 `facing`；顶面手持甘蔗/仙人掌时让路给原版放置；
  潜行、副手、未成熟方块不触发。
- 创造模式可收获且不掉耐久；旁观者不触发；时运工具传给 `Block.getDrops(...)`。
- 配置（经框架 `ConfigSnapshot` 注入）：`requireHoe`、`harvestInRadius`、`hungerLevel`、
  `experienceType`。
- 数据标签：`rightclickharvest:blacklist`、`rightclickharvest:hoe_never_required`、
  `rightclickharvest:radius_harvest_blacklist` 及三个 tier 标签。
- 玩家表现效果：饥饿 exhaustion、经验点扣减、经验球奖励、种植音效、方块/物品使用统计。

### 明确未实现

- claim mod 的 `postBreakEvent` / `postPlaceEvent` / `postAfterHarvestEvent` 回调。
- 配置 UI、配置警告提示、原版 `config/rightclickharvest.json` 兼容层。
- 客户端本地音效语义（本 PoC 使用服务端 `PlaySound` 效果广播）以及 replant 物品的
  `item_used` 统计。
- 与原 mod 的运行时双跑差分（当前是上游源码对照 + 框架内 parity GameTests）。

## 框架改动

| 能力 | 新增/变更 |
|---|---|
| 目标选择器 | `@Provides(target=...)` 支持精确 id、`#block_tag`、`class:<BlockClass>`（含父类/接口）；非 FOLD 重叠报 `BRIDGE-E058` |
| 方块快照 | `BlockSnapshot` 增加 `propertyOptions`、`tags`、`classes` |
| 物品快照 | `ItemSnapshot` 增加 `tags`、`components`（holder 类组件取注册表 id） |
| 交互上下文 | `BlockEvent` 增加 `sneaking`、`PlayerSnapshot`；`BLOCK_USE` 的 `useWithoutItem` 回退路径保留主手实际物品 |
| 配置快照 | 新增不可变 `ConfigSnapshot`、`ConfigFiles`；bridge 读取 `config/kouhe3-effect-framework.properties` 并注入 `BlockTickContext.config()` |
| 效果 ADT | 新增 `SetBlockState`、`DropLoot`、`DamageTool`、`CauseExhaustion`、`ChangeExperience`、`AwardExperience`、`PlaySound`、`AwardStat` |
| 错误码 | `E054`（缺少玩家上下文/效果不适用）、`E057`（属性名或值非法）、`E058`（选择器非 FOLD 重叠）、`E059`（sound/stat 解析失败） |

## 验证证据

最后验证命令（提交前）：

```bash
cd C:/tmp/mc/kouhe3-effect-framework
gradle test build --console=plain
```

| 检查 | 结果 |
|---|---|
| `test` JUnit | **103/103** 通过 |
| `runGameTest` required GameTests | **68/68** 通过（含 **22** 个 RightClickHarvest GameTests） |
| pre-launch 扫描 | **27 providers / 2 mods** |
| `verifyConflictPreLaunch` | 按预期以 `BRIDGE-E041` / `WILL PANIC` 拒绝 |
| `verifyPersistenceRestart` | write / read / delete-world / verify-deleted 全通过 |
| configuration cache | `Reusing configuration cache` → `Configuration cache entry reused` |
| 构建退出码 | `0`（`BUILD SUCCESSFUL`） |

RCH GameTests 覆盖：空手/锄头收获、低中高阶半径、可可 facing 与半径黑名单、甘蔗/仙人掌、
顶面放置让路、副手/创造/旁观者/潜行、时运种子、甜菜根子类选择器、配置门槛与饥饿/统计效果。
除时运种子断言依赖原版战利品随机（时运 3 下 9 株全无额外种子的理论概率约
`0.429^54`）外，其余行为均为确定性断言。

## 未测项与缺口

| 项目 | 状态 | 说明 |
|---|---|---|
| 上游运行时差分 | **unmeasured** | 上游 `e480630b` 同样面向 26.4 / Fabric，但依赖 JamLib 等；本 PoC 未构建原 mod 做双跑对照，当前证据为源码级 parity + GameTests |
| raw 审计对照 | **unmeasured** | 未拿上游产物实际跑 raw 审计；仅确认本改写无 mixin、上游有 1 个 accessor mixin 且已被快照 API 消除 |
| claim mod 回调 | 未实现 | 需要通用跨模组事件/回调 API，当前不塞入效果 ADT |
| 警告与配置 UI | 未实现 | 配置值可从 properties 文件注入，但没有 RCH 自己的 UI/警告反馈 |
| 客户端本地音效 | 语义差异 | 上游在客户端播放本地音效；本 PoC 在服务端按方块位置广播 |
| replant 物品统计 | 未实现 | 需要纯 `BlockSnapshot` 提供方块到补种物品的映射；当前只统计 `block_mined` 与手持 `item_used` |
| 经验随机源 | 语义差异 | 使用框架 `RuleRandom` 的 0–2 均匀采样，上游使用玩家随机源；分布一致但随机序列不同 |
| 配置文件名 | 语义差异 | 使用 `config/kouhe3-effect-framework.properties`，非上游 `config/rightclickharvest.json` |
| LLM 首次写对率 | **unmeasured** | 本报告未记录独立模型的首次编译/单测通过率，不能用感觉代替数据 |

## 框架启示

1. **选择器比逐个 id 更接近真实需求**：5 个 class selector 覆盖 8 个原版目标及潜在子类，
   且 `#tag` 让数据驱动扩展无需改规则代码。
2. **快照元数据值得优先投资**：`propertyOptions`、`tags`、`classes`、`components` 几个字段
   就消除了 accessor mixin 和多处硬编码，并让配置、标签和表现效果都留在纯规则层。
3. **配置和玩家状态应作为不可变快照进入上下文**：规则只读 `ConfigSnapshot` / `PlayerSnapshot`，
   文件读取和 MC 对象操作留在 bridge，保持了纯 JVM 可测性。
4. **效果 ADT 要做小但通用**：饥饿、经验、音效、统计是跨模组通用效果；claim-mod 回调属于
   事件系统，应单独设计，不应继续堆进 `Effect`。
5. **不要用 Tumbleweed 打开下一个能力面**：Tumbleweed 需要实体物理/同步、世界生成和客户端
   渲染（服务端行为约 18–20 个新增 API，含视觉更多），属于另一阶段投资，收益低于先沉淀
   当前 PoC 证据。

## 下一阶段建议

1. 若需要对外声称与上游完全等价，先补一次可复现的上游运行时差分（同环境构建 + 确定性
   交互/掉落比较）；否则在文档中继续保持 `unmeasured` 标记。
2. 只有当第二个真实模组需要 claim 互通时，再设计通用跨模组事件/回调 API，避免为 RCH
   特例化。
3. 框架层面优先打磨现有内容声明/配置/效果契约与发布入口，而不是预先扩展实体物理、世界生成
   或客户端渲染。

## 复现与归属

```bash
cd C:/tmp/mc/kouhe3-effect-framework
gradle test build --console=plain
```

RightClickHarvest 上游为 Jamalam360 的 MIT 项目，本重写模块保留 `LICENSE` 归属说明；
外部上游源码仅作为对照克隆在临时目录，不进入本仓库。
