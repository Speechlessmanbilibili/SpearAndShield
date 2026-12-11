# SpearAndShield（矛盾同举）

面向 Minecraft 26.3 与 NeoForge 26.3 的轻量内容模组：在**主手举矛蓄力**时同步启用**副手盾牌格挡**与双视角平滑举盾动画，使举盾动画完成时机与主手举矛精准一致，同时完整保留原版举矛的不减速与疾跑能力。

## 核心特性

- **满速疾跑零惩罚**：始终保持当前使用物品为主手矛（利用 MC 26.3 原版矛自带的 `DataComponents.USE_EFFECTS` 满速可疾跑特性），不切换使用态至盾牌，杜绝移速衰减、疾跑打断与服务端移动校验冲突。
- **视觉举盾与举矛同步完成**：第一人称通过 NeoForge 原生 `RenderHandEvent` 按精确共轭变换矩阵平滑插值，第三人称通过 NeoForge `EnumProxy` 与 `IArmPoseTransformer` 驱动手臂平滑抬起，双方均锚定主手矛的 `KineticWeapon.delayTicks()`（支持 `syncOffsetTicks` 前后微调），在举矛完成瞬间无缝衔接原版 `shield_blocking` 姿态，零瞬移、零跳变。
- **视觉与实战格挡解耦调控**：默认保持 `blockTimingMode = SHIELD_COMPONENT`，确保视觉平滑配合举矛时不削弱 0 前摇自定义神盾或原版 5 刻盾的实战格挡时机；亦可一键切换为 `SYNC_WITH_SPEAR`（实战格挡同步等到举矛完成）或 `FIXED_TICKS`（固定刻数）。
- **纯 NeoForge 事件格挡管线**：基于 `LivingIncomingDamageEvent` 与 `LivingShieldBlockEvent` 实现，按原版数据组件（主手 `DataComponents.KINETIC_WEAPON` + 副手 `DataComponents.BLOCKS_ATTACKS`）动态生效，自动兼容原版及第三方模组的矛、盾牌与自定义指令盾牌（包括 0 前摇、不可破盾、全向格挡等自定义参数）。
- **破盾不打断矛冲锋**：默认情况下，被斧头等破盾攻击命中时仅使副手盾牌进入冷却并播放破盾音效，不会中断主手举矛冲锋；可在配置界面自由调整。
- **内置图形化配置**：接入 NeoForge 原生 `ModConfigSpec` 与 `ConfigurationScreen`，在游戏内模组列表点击“配置”即可直接调整各项开关（配置保存于 `config/spearandshield-local.toml`；联机游玩时建议保持服务端与客户端一致）。

## 环境要求

- Minecraft 26.3
- NeoForge 26.3.0.119 或更高 26.3 版本
- Java 25

## 本地构建与测试

```powershell
./gradlew test build
```

构建产物位于 `build/libs/spearandshield-26.3-1.1.0-neoforge.jar`。
