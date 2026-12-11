<div align="center">

# SpearAndShield（矛盾同举）

**在 Minecraft 26.3 与 NeoForge 中实现主手举矛满速冲锋、副手同步平滑举盾格挡——不减速、不断疾跑、左右手同频到位。**

[![CI](https://img.shields.io/github/actions/workflow/status/Speechlessmanbilibili/SpearAndShield/ci.yml?branch=main&style=flat-square&label=CI)](https://github.com/Speechlessmanbilibili/SpearAndShield/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/Speechlessmanbilibili/SpearAndShield?style=flat-square&color=3fb950)](https://github.com/Speechlessmanbilibili/SpearAndShield/releases)
[![License](https://img.shields.io/github/license/Speechlessmanbilibili/SpearAndShield?style=flat-square&color=2f81f7)](LICENSE)
[![Minecraft](https://img.shields.io/badge/Minecraft-26.3-orange?style=flat-square)](https://github.com/Speechlessmanbilibili/SpearAndShield/releases)
[![Loader](https://img.shields.io/badge/Loader-NeoForge%2026.3-blueviolet?style=flat-square)](https://github.com/Speechlessmanbilibili/SpearAndShield/releases)

[English](README.md) | **简体中文**

<br>

![实机效果展示：使用原版纹理骑马夜袭时，主手下界合金矛蓄力冲锋且副手盾牌同步举起格挡](docs/images/spear-and-shield-preview.png)

*实机效果（原版纹理）：骑马高速冲锋时，主手下界合金矛蓄力前指，副手盾牌同步平滑抬起至格挡姿态。*

</div>

---

## 为什么需要 SpearAndShield？

在原版 **Minecraft 26.3** 中，矛（`DataComponents.KINETIC_WEAPON`）专为冲锋与骑枪突刺设计，右键蓄力期间允许满速移动与疾跑。但由于原版同一时刻只允许存在一个使用中物品（`useItem`），**举矛蓄力时副手盾牌完全不会生效**，正面冲阵极易被箭矢、苦力怕或近战反击打断节奏；而单独举盾又会把移速压低到 20% 并立刻打断疾跑。

**SpearAndShield（矛盾同举）** 以纯正的 NeoForge 26.3 原生架构补齐这一拼图，让你真正体验**满速冲锋与同步架盾并行**的重装盾矛手感，同时不破坏原版数值体系、不侵入底层移动逻辑：

| 战斗动作 | 移速与疾跑 | 副手盾牌格挡 | 举盾动画节拍 | 坐骑保护 | 遭遇破盾攻击时 |
| --- | --- | --- | --- | --- | --- |
| **原版单手举矛** | 满速 + 可疾跑 | 无格挡 | 长矛平滑抬起 | 无保护 | 不涉及 |
| **原版单手举盾** | 20% 移速且打断疾跑 | 格挡正面攻击 | 按下右键瞬间切换 | **举盾期间全坐骑无敌**（可配置） | 打断使用并进入盾牌冷却 |
| **SpearAndShield（主手矛 + 副手盾）** | **满速 + 可疾跑（零惩罚）** | **完整副手格挡 + 弹飞箭矢与三叉戟** | **副手盾牌平滑抬升，与主手举矛同频完成** | **举盾期间全坐骑无敌 + 弹飞弹射物** | **默认仅令副手盾牌进入冷却，不打断举矛冲锋** |

## 核心特性

### 1. 满速疾跑零惩罚，不篡改原版移动逻辑
本模组不会强行把 `useItem` 切给盾牌再靠 Mixin 硬改 `LocalPlayer` 移速，而是始终保持主手矛为当前使用中物品。借助 MC 26.3 原版矛自带的 `DataComponents.USE_EFFECTS`（`canSprint = true`、`speedMultiplier = 1.0F`），天然实现 **100% 满速移动、疾跑不断档、视场角无异常且绝无服务端移动校验拉回**。
- 同时通过 NeoForge 原生 `ModifyDefaultComponentsEvent`，自动为未显式配置自定义 `UseEffects`（仍停留在 `UseEffects.DEFAULT`）的第三方模组矛补齐满速可疾跑属性（可在配置中开关）。

### 2. 第一人称与第三人称平滑举盾，完成时机与举矛精准一致
原版举矛拥有按材质决定的平滑抬起前摇 `KineticWeapon.delayTicks()`（下界合金矛 8 刻即 0.40 s、钻石矛 10 刻、铁矛 12 刻、木矛 15 刻），而原版盾牌默认按下即瞬切。本模组彻底消除了左右手错拍感：
- **第一人称**：通过 NeoForge 原生 `RenderHandEvent` 配合精确 4×4 共轭变换矩阵（经真实 MC `PoseStack` 与 `ItemTransform` 实测，终点误差 `< 1.2e-7`），驱动副手盾牌从 `shield.json` 丝滑平移并旋转到 `shield_blocking.json`，在**主手矛刚好举起到位的那一帧无缝衔接原版举盾姿态**，零瞬移、零闪烁、零跳变；同时兼容非 `ShieldItem` 类的自定义格挡物品。
- **第三人称与联机他视角**：通过 NeoForge 原生 `EnumProxy<HumanoidModel.ArmPose>` 与 `IArmPoseTransformer`（`META-INF/enumextensions.json`）联动 `RegisterRenderStateModifiersEvent`，在 F5 与联机其他玩家视野中，副手手臂同样跟随主手举矛进度从 `ArmPose.ITEM` 平滑抬至 `ArmPose.BLOCK`。

### 3. 视觉同频与实战格挡解耦调控，零削弱更自由
动画丝滑跟矛，不代表强行拖慢高阶盾牌的实战反应：
- **视觉举盾动画**始终锚定主手矛的 `KineticWeapon.delayTicks() + syncOffsetTicks`，确保左右手动作严丝合缝同时举到位。
- **实战格挡生效模式（`blockTimingMode`）** 默认设为 **`SHIELD_COMPONENT`**（遵循盾牌组件）——原版盾牌维持 5 刻前摇，自定义 0 前摇指令盾或模组神盾依然在第 0 刻瞬举瞬挡，丝毫不吃亏。
- 若追求更写实的硬核手感（没举到位之前不触发格挡），可在游戏内配置界面一键切换为 **`SYNC_WITH_SPEAR`**（与举矛同步）或 **`FIXED_TICKS`**（固定刻数），并通过 `syncOffsetTicks`（`-20` ～ `+20` 刻）做刻级节拍微调。

### 4. 举盾时全坐骑无敌，畅享真正重骑兵冲锋
策马持矛冲阵时，再也不用担心脆弱的坐骑在半路被骷髅射倒或被苦力怕炸伤：
- 骑手处于有效举盾状态时（同时兼容**矛盾同举**与**原版单手举盾**），身下的**任意坐骑**（马、驴、骡、骷髅马、僵尸马、骆驼、猪、炽足兽、快乐恶魂、鹦鹉螺以及所有第三方模组坐骑）均可完全免疫常规伤害，并自动弹飞命中的箭矢与三叉戟，无红闪、无惊跳断冲。
- 安全放行 `#minecraft:bypasses_invulnerability`（虚空与 `/kill`）并遵循 `playersOnly` 规则，不会让敌对骑乘生物意外变得打不死；可通过配置项 `protectMountWhileBlocking` 随时开关。

### 5. 纯正 NeoForge 26.3 架构与高兼容性
面向大型整合包与长期稳定游玩设计，最大限度依赖 NeoForge 原生 API：
- **原生事件格挡管线**：服务端格挡全程运行于 `LivingIncomingDamageEvent`（`EventPriority.LOWEST`），并主动通过 `CommonHooks.onDamageBlock` 转发 `LivingShieldBlockEvent`，确保第三方盾牌附魔、反击模组与伤害统计无缝联动。
- **完整复用原版规则**：严格遵循副手盾牌自身的 `DataComponents.BLOCKS_ATTACKS` 定义——水平朝向扇区角、伤害减免公式、`bypassedBy` 不可格挡标签、穿透箭矢（`getPierceLevel() > 0`）、格挡与破盾音效、耐久损耗、无敌帧防误扣耐久保护（`damageCooldownTime` 与 `lastHurt`）、近战反震与劫掠兽撞盾眩晕、箭矢与三叉戟弹飞（`ProjectileDeflection.REVERSE`）以及格挡统计与进度触发。
- **破盾与盾毁默认不打断矛冲锋**：斧头或破盾长矛劈中副手盾时，默认仅令副手盾牌进入冷却（且在同击盾碎时安全跳过空栈，避免误冷却 `minecraft:air`），主手举矛冲锋丝毫不中断。
- **全数据组件驱动兼容**：不写死原版物品 ID，开箱兼容全部 7 种原版矛、原版盾与旗帜盾、任何携带 `KINETIC_WEAPON` 与 `BLOCKS_ATTACKS` 组件的第三方模组武器，以及自定义 `/give` 指令盾牌（0 前摇、不可破盾、360° 全向格挡等特性全部原样生效）。
- **极简 Mixin 暴露面**：仅保留 2 处克制的只读与桥接 Mixin（`LivingEntityAccessor` 访问受保护的 `lastHurt` 与 `blockedByItem`，以及仅 10 行的纯客户端 `IsUsingItemMixin` 保证材质包与自定义盾牌模型免覆写兼容），经全类常量池扫描确认专用服务端零客户端类泄露。

## 支持版本与下载

请前往 [GitHub Releases](https://github.com/Speechlessmanbilibili/SpearAndShield/releases) 下载官方预构建产物：

| Minecraft 版本 | 模组加载器 | Java 要求 | 第三方前置 | 安装端 |
| --- | --- | --- | --- | --- |
| 26.3 | NeoForge 26.3.0.119 及以上 | Java 25 及以上 | 无 | 服务端与客户端双端 |

> [!NOTE]
> **联机提示**：多人服务器游玩时需在服务端与客户端同时安装，以完整启用服务端格挡判定与客户端双视角同步动画。配置文件存放于 `config/spearandshield-local.toml`，建议联机两端保持一致。

## 配置说明

无需额外配置库，在游戏内打开**模组列表 → SpearAndShield → 配置**即可通过 NeoForge 内置图形化界面热调所有选项，或直接编辑 `config/spearandshield-local.toml`：

| 配置项 | 默认值 | 取值范围 | 说明 |
| --- | --- | --- | --- |
| `enabled` | `true` | `true`、`false` | 总开关，控制是否启用主手举矛与副手举盾同步功能 |
| `playersOnly` | `true` | `true`、`false` | 开启后仅对玩家生效；关闭后持有矛与盾牌的生物也会触发相同逻辑 |
| `blockTimingMode` | `SHIELD_COMPONENT` | `SHIELD_COMPONENT`、`SYNC_WITH_SPEAR`、`FIXED_TICKS` | 实战格挡生效模式：`SHIELD_COMPONENT` 遵循盾牌自身前摇（不削弱 0 前摇盾牌）；`SYNC_WITH_SPEAR` 严格等到主手举矛完成才生效；`FIXED_TICKS` 使用固定刻数 |
| `syncOffsetTicks` | `0` | `-20` ～ `20` | 相对主手举矛完成刻数的微调偏移（负数提前、正数延后，最终不低于 `0`），同时作用于平滑举盾动画与 `SYNC_WITH_SPEAR` 格挡模式 |
| `fixedBlockDelayTicks` | `5` | `0` ～ `40` | 仅在 `blockTimingMode = FIXED_TICKS` 时生效的固定格挡前摇刻数（`0` 为瞬举瞬挡） |
| `smoothVisualRaise` | `true` | `true`、`false` | 开启后第一人称与第三人称副手盾牌按举矛进度平滑抬升并在举矛完成瞬间无缝到位；关闭后恢复按下即瞬切 |
| `protectMountWhileBlocking` | `true` | `true`、`false` | 开启后，骑手骑乘任意坐骑并举盾（含矛盾同举与原版举盾）时，坐骑免疫除虚空与 `/kill` 外的一切伤害并弹飞弹射物 |
| `interruptSpearOnShieldDisable` | `false` | `true`、`false` | 被斧头等破盾攻击命中副手盾牌时是否同时打断主手举矛冲锋 |
| `interruptSpearOnShieldBreak` | `false` | `true`、`false` | 副手盾牌耐久耗尽碎裂时是否同时停止主手举矛 |
| `ensureSpearNoSlowdown` | `true` | `true`、`false` | 在默认组件修改阶段自动为仍使用 `UseEffects.DEFAULT` 的第三方动能武器补齐满速可疾跑组件（修改需重启游戏生效） |

<details>
<summary>展开查看默认 <code>config/spearandshield-local.toml</code> 参考</summary>

```toml
[general]
	enabled = true
	playersOnly = true
	blockTimingMode = "SHIELD_COMPONENT"
	syncOffsetTicks = 0
	fixedBlockDelayTicks = 5
	smoothVisualRaise = true
	protectMountWhileBlocking = true
	interruptSpearOnShieldDisable = false
	interruptSpearOnShieldBreak = false
	ensureSpearNoSlowdown = true
```

</details>

## 从源码构建

构建环境需安装 **Java 25**（例如 Azul Zulu 25）：

```powershell
# Windows (PowerShell)
$env:JAVA_HOME = '<path-to-jdk-25>'
.\gradlew.bat test build --no-daemon
```

```bash
# Linux / macOS
JAVA_HOME='<path-to-jdk-25>' ./gradlew test build --no-daemon
```

构建产物位于 `build/libs/spearandshield-26.3-<version>-neoforge.jar`。

## 官方下载与防伪校验

官方预构建产物发布于 [GitHub Releases](https://github.com/Speechlessmanbilibili/SpearAndShield/releases)，随附 `SHA256SUMS.txt` 校验表与 GitHub 官方签发的构建来源证明。可使用以下命令校验下载的 JAR：

```bash
gh attestation verify spearandshield-26.3-<version>-neoforge.jar --repo Speechlessmanbilibili/SpearAndShield
```

更多校验步骤与假冒分发反馈渠道见 [SECURITY.md](SECURITY.md)。

## 开源许可与合规说明

- 本项目源代码、配置、本地化词条与主要文档采用 [**GNU Lesser General Public License v3.0 or later**](LICENSE)（`LGPL-3.0-or-later`）开源，该协议并入了 [**GNU General Public License v3.0**](COPYING.GPL)。两份完整协议文本均随仓库及每个构建 JAR（`META-INF/LICENSE` 与 `META-INF/COPYING.GPL`）一并附带。
- 仓库内各文件权属边界——包括上游 `Apache-2.0` 协议的 Gradle Wrapper 文件、按 REUSE 官方 FAQ 标注为 `LGPL-3.0-or-later OR GPL-3.0-or-later` 的 `SECURITY.md`，以及 `docs/images/spear-and-shield-preview.png` 中涉及 Mojang AB 版权、不按 LGPL 再授权的 Minecraft 原版游戏画面——均已在 [REUSE.toml](REUSE.toml) 与 `LICENSES/` 中明确声明。
- 依据 GNU LGPL v3 并入的 GNU GPL v3 第 5(a) 条，任何修改版须附带显著的修改声明与修改日期。此外，本版权许可本身不授予任何商标、品牌标识或官方背书权利；修改版构建不得冒充 `Speechlessmanbilibili/SpearAndShield` 官方发布或歪曲来源。
