# Raw 审计真实模组基线

目标：用真实 Fabric mod jar 验证 `RawMixinAuditor` / `RawContentAuditor` 的判定、
噪声和性能，而不是只依赖合成字节码夹具。本文所有数字来自 `RawAuditCommand` 输出，
可用下方命令复现；jar 是验证时下载的外部输入，不提交进仓库。

## 工具与复现命令

新增 CLI：`io.github.kouhe3.effectframework.tools.RawAuditCommand`；Gradle 入口：

```bash
cd C:/tmp/mc/kouhe3-effect-framework
gradle rawAudit --console=plain \
  -PrawAuditJars="C:/tmp/mc/raw-audit-baseline/jars/ferritecore-9.0.0-fabric.jar,C:/tmp/mc/raw-audit-baseline/jars/lithium-fabric-0.27.1+mc26.4.jar" \
  -PrawAuditOutput="C:/tmp/mc/raw-audit-baseline/ferrite-lithium.json"
```

CLI 输出 JSON 包含 jar 文件名、modId、SHA-256、字节数、mixin config/class 数、
missing class、config 错误、content 文件数、单 jar 扫描耗时、全部诊断和 `summary`。
`rawAudit` 默认把每个 jar 的 Fabric mixin 配置（含 client/server 段）全部纳入审计，
不递归扫描嵌套 jar 中的 mixin（避免 Sodium/Iris 内嵌 Fabric API 重复产生假冲突）。

## 输入 jar

| 用途 | jar | SHA-256 |
|---|---|---|
| 组合 A（26.4.1） | `ferritecore-9.0.0-fabric.jar` | `213966c72ed967acc7392beb28a866fba301ff56b9976c2e7801c2db7de6bf22` |
| 组合 A（26.4.1） | `lithium-fabric-0.27.1+mc26.4.jar` | `bacc39d892276ee41d9936f1eb6b192a7c47bb430ff35eefa1cc6b05d270e927` |
| 组合 B（26.4.1） | `sodium-fabric-0.9.4+mc26.4.jar` | `bc0ba7ee823b83b141064d7cc6a6c4ad1c364675ca9004d0bfa39dcb3e1004ce` |
| 组合 B（26.4.1） | `iris-fabric-1.12.5+mc26.4.1.jar` | `86b1bc1c18d1ea41d2a752a35ec1f1b4bf2fc0f5c957fda5895ba1fcc247f51d` |
| 历史分类回归（1.20.1） | `sodium-fabric-0.5.13+mc1.20.1.jar` | `688c26029ce69f0b1f7cf936866656ca6723228ac46c4aef5b5f793b1e6abd22` |
| 历史分类回归（1.20.1） | `iris-fabric-1.7.6+mc1.20.1.jar` | `9eb15e563e0c9ae6eff15b7863f8432dd290cf9f724c7373e9b15b14aa829ed5` |
| Raw content 覆盖 | `farmers-delight-fabric-1.4.3.jar` | `ea9d91b0a9d5d03abe8388d6e6af429baefe1da2ecc95753b045cea5bd6ed98a` |

下载来源（Modrinth CDN，均为对应版本的 Fabric 文件）：

- FerriteCore 9.0.0: `https://cdn.modrinth.com/data/uXXizFIs/versions/d5ddUdiB/ferritecore-9.0.0-fabric.jar`
- Lithium 0.27.1+mc26.4: `https://cdn.modrinth.com/data/gvQqBUqZ/versions/8yeb3Imo/lithium-fabric-0.27.1%2Bmc26.4.jar`
- Sodium 0.9.4+mc26.4: `https://cdn.modrinth.com/data/AANobbMI/versions/Q5eO2uNw/sodium-fabric-0.9.4%2Bmc26.4.jar`
- Iris 1.12.5+mc26.4.1: `https://cdn.modrinth.com/data/YL57xq9U/versions/nBF8yX1c/iris-fabric-1.12.5%2Bmc26.4.1.jar`
- Sodium 0.5.13+mc1.20.1: `https://cdn.modrinth.com/data/AANobbMI/versions/OihdIimA/sodium-fabric-0.5.13%2Bmc1.20.1.jar`
- Iris 1.7.6+mc1.20.1: `https://cdn.modrinth.com/data/YL57xq9U/versions/s5eFLITc/iris-1.7.6%2Bmc1.20.1.jar`
- Farmer's Delight Fabric 1.4.3: `https://cdn.modrinth.com/data/4EakbH8e/versions/QXYNitXw/farmers-delight-fabric-1.4.3.jar`

## 结果汇总

| 组合 | mixin classes | content files | W020 | W021 | W022 | W030–W039 | 判定 |
|---|---:|---:|---:|---:|---:|---:|---|
| FerriteCore 9.0.0 × Lithium 0.27.1（26.4.1） | 306 | 0 | 6 | 1 | 0 | 0 | 1 个跨模 Overwrite×Overwrite，均为 `MAYBE UNSAFE`；无 `WILL PANIC` |
| Sodium 0.9.4 × Iris 1.12.5（26.4.1） | 282 | 0 | 0 | 0 | 4 | 0 | 4 个跨模 Inject HEAD/RETURN 重叠，均为 `MAYBE UNSAFE`；无 `WILL PANIC` |
| Sodium 0.5.13 × Iris 1.7.6（1.20.1 历史回归） | 250 | 0 | 0 | 4 | 5 | 0 | 覆盖 Overwrite×Inject、Overwrite×Overwrite；均为 `MAYBE UNSAFE` |
| Farmer's Delight Fabric 1.4.3（content） | 25 | 709 | 0 | 0 | 0 | 0 | 单 jar 未发现重复 tag/recipe/loot/advancement 误报 |

### FerriteCore × Lithium（26.4.1）

- 交叉命中：`net.minecraft.world.level.chunk.PalettedContainer#acquire`：
  `ferritecore.mixin.threaddetec.PalettedContainerMixin` 与
  `lithium.mixin.chunk.no_locking.PalettedContainerMixin` 均为 `Overwrite`、priority 1000
  → `BRIDGE-W021`，建议按 load order 仲裁（不稳定）。
- 6 个 `BRIDGE-W020` 均为 Lithium 命中 bridge-managed target：
  `Entity#remove`、`LevelChunk$BoundTickingBlockEntity#tick`（3 个 Redirect）、
  `AbstractFurnaceBlockEntity#setItem`、`Level#setBlock`。这些是 raw 性能 mod 与槽系统的
  预期 `MAYBE UNSAFE` 警告，不是解析错误。
- 扫描耗时（本机一次运行）：FerriteCore 45 ms、Lithium 76 ms；300 级 mixin class 秒内完成。

### Sodium × Iris（26.4.1）

- 当前最新版本没有 Overwrite vs Inject 的同一方法交叉命中；报告 4 个跨模
  `Inject` 同 injection point 重叠（`DebugScreenEntryList#rebuildCurrentList`、
  `FogRenderer#setupFog`、`SingleQuadParticle#extractRotatedQuad`、
  `TextureAtlas#upload`），均为 `BRIDGE-W022`。
- 历史 1.20.1 版本组合（Sodium 0.5.13 × Iris 1.7.6）成功召回预期类型：
  - `Iris MixinLevelRenderer Inject` vs `Sodium WorldRendererMixin Overwrite`（HEAD/RETURN 两条）；
  - `Iris MixinGlyphRenderer Overwrite` vs `Sodium GlyphRendererMixin Inject`；
  - `Iris ModelPartMixin Overwrite` vs `Sodium ModelPartMixin Overwrite`。
  全部输出 `MAYBE UNSAFE`，没有被误升级为 `WILL PANIC`。
- 1.20.1 组合使用 intermediary 类名（如 `net.minecraft.class_761`），W020（bridge-managed
  目标匹配）不适用于该历史环境；W021/W022 仍由双方共享的 intermediary 名称匹配。

### Farmer's Delight（content）

- 709 个 `data/` JSON 文件，0 条 W030–W039；扫描耗时 106 ms。
- 本次仅验证单 jar 无误报；跨模重复 recipe/tag/loot 语义碰撞仍需要第二份 data mod 组合基线。

## 基线发现与修复

1. **同模内部重叠噪声**：初版真实扫描中，Lithium 自身 9 对、Iris 自身 2 对混合
   mixin 被报成跨模重叠；这不符合“审计 mod 间重叠”的目标。已修改
   `RawMixinAuditor`：W021/W022 仅比较不同 `modId` 的 occurrence，并新增
   `doesNotReportIntraModOverlapsAsCrossModConflicts` 单测。修复后 Ferrite/Lithium 从
   16 条降到 7 条，Sodium/Iris 26.4.1 从 6 条降到 4 条。
2. **真实 mixin config 兼容性**：真实 jar 的 mixin config 使用 `"overwrites": {"conformVisibility":
   true}` 配置对象；当前解析器只把 `mixins/server/client` 当作类列表，未把配置对象误当类列表，
   真实配置全部无 `configErrors`、无 missing classes。
3. **内容审计覆盖**：四个性能/着色器 jar 均无 `data/` 文件，因此真实 content 覆盖改用
   Farmer's Delight Fabric，确认 709 文件解析无异常；性能 mod 的 0 content 已在表中保留，
   不用 0 文件冒充通过。

## 限制与后续

- 真实运行差异仍标记 `unmeasured`：本基线只验证静态结构审计，不启动 Minecraft 验证
  两套 mixin 运行期行为。
- 当前 CLI 只审计顶层 mod 的 mixin config；Fabric nested jar 作为独立 mod 由 Loader
  分配，未在组合内重复展开。
- 真实 W020 命中说明性能 mod 与槽目标存在潜在重叠，后续应按优先级逐个决定是否添加
  兼容层或仅保留警告，不把 W020 当解析失败。
- 跨模 Raw content 审计基线（两个带 tag/recipe 的 mod 同时扫描）尚未做，列入后续；
  否则内容审计只能证明“单模无误报”，不能证明跨模碰撞召回。
