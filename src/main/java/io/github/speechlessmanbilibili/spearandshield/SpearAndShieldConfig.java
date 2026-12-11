/*
 * SpearAndShield - Simultaneous spear charging and offhand shield blocking for Minecraft.
 * Copyright (C) 2026 Speechlessmanbilibili
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package io.github.speechlessmanbilibili.spearandshield;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * 矛盾同举（SpearAndShield）模组的本地配置定义。
 * <p>
 * 所有读取方法均在配置未完成加载时安全回退至默认值，避免客户端早期预览渲染或默认组件阶段触发异常。
 */
public final class SpearAndShieldConfig {
    public static final ModConfigSpec SPEC;

    private static final ModConfigSpec.BooleanValue ENABLED;
    private static final ModConfigSpec.BooleanValue PLAYERS_ONLY;
    private static final ModConfigSpec.EnumValue<BlockTimingMode> BLOCK_TIMING_MODE;
    private static final ModConfigSpec.IntValue SYNC_OFFSET_TICKS;
    private static final ModConfigSpec.IntValue FIXED_BLOCK_DELAY_TICKS;
    private static final ModConfigSpec.BooleanValue SMOOTH_VISUAL_RAISE;
    private static final ModConfigSpec.BooleanValue PROTECT_MOUNT_WHILE_BLOCKING;
    private static final ModConfigSpec.BooleanValue INTERRUPT_SPEAR_ON_SHIELD_DISABLE;
    private static final ModConfigSpec.BooleanValue INTERRUPT_SPEAR_ON_SHIELD_BREAK;
    private static final ModConfigSpec.BooleanValue ENSURE_SPEAR_NO_SLOWDOWN;

    /** 默认开启矛盾同举功能。 */
    private static final boolean DEFAULT_ENABLED = true;
    /** 默认仅玩家生效，避免持有矛与盾的敌对生物意外过硬。 */
    private static final boolean DEFAULT_PLAYERS_ONLY = true;
    /** 默认遵循副手盾牌自身前摇，确保视觉与举矛同频时不削弱 0 前摇自定义神盾的实际格挡生效时机。 */
    private static final BlockTimingMode DEFAULT_BLOCK_TIMING_MODE = BlockTimingMode.SHIELD_COMPONENT;
    /** 默认同步偏移为 0 刻（与举矛完成刻数完全一致）。 */
    private static final int DEFAULT_SYNC_OFFSET_TICKS = 0;
    /** 同步微调允许范围：前后各 1 秒（-20 ～ +20 刻）。 */
    private static final int MIN_SYNC_OFFSET_TICKS = -20;
    private static final int MAX_SYNC_OFFSET_TICKS = 20;
    /** FIXED_TICKS 模式下的默认固定刻数（与原版普通盾牌 5 刻一致）。 */
    private static final int DEFAULT_FIXED_BLOCK_DELAY_TICKS = 5;
    /** 固定前摇允许上限（2 秒，即 40 刻）。 */
    private static final int MAX_FIXED_BLOCK_DELAY_TICKS = 40;
    /** 默认开启第一人称与第三人称平滑同步举盾动画。 */
    private static final boolean DEFAULT_SMOOTH_VISUAL_RAISE = true;
    /** 默认开启骑乘举盾时全坐骑无敌保护（覆盖所有坐骑，放行虚空与指令致死伤害）。 */
    private static final boolean DEFAULT_PROTECT_MOUNT_WHILE_BLOCKING = true;
    /** 默认被斧头等破盾攻击命中时仅令副手盾牌进入冷却，不打断主手举矛冲锋。 */
    private static final boolean DEFAULT_INTERRUPT_SPEAR_ON_SHIELD_DISABLE = false;
    /** 默认副手盾牌损毁时不打断主手举矛冲锋。 */
    private static final boolean DEFAULT_INTERRUPT_SPEAR_ON_SHIELD_BREAK = false;
    /** 默认在默认组件修改阶段为未自定义 UseEffects 的第三方动能武器补齐满速可疾跑组件。 */
    private static final boolean DEFAULT_ENSURE_SPEAR_NO_SLOWDOWN = true;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("general");

        ENABLED = builder
                .comment("开启后，主手举矛蓄力时副手盾牌将同步生效格挡与双视角举盾表现，并保持不减速与疾跑。")
                .define("enabled", DEFAULT_ENABLED);

        PLAYERS_ONLY = builder
                .comment("开启后仅对玩家生效；关闭后持有矛与盾牌的生物也会触发同样的同步格挡与举盾姿态。")
                .define("playersOnly", DEFAULT_PLAYERS_ONLY);

        BLOCK_TIMING_MODE = builder
                .comment("实战格挡生效时机模式：SHIELD_COMPONENT（默认，遵循副手盾牌自身前摇，不削弱 0 前摇盾牌）、SYNC_WITH_SPEAR（严格等到主手举矛完成才生效格挡）、FIXED_TICKS（固定刻数）。")
                .defineEnum("blockTimingMode", DEFAULT_BLOCK_TIMING_MODE);

        SYNC_OFFSET_TICKS = builder
                .comment("相对主手矛举起完成刻数的微调偏移（单位：刻，负数提前、正数延后，最终不低于 0），作用于平滑举盾动画以及 SYNC_WITH_SPEAR 格挡模式。")
                .defineInRange("syncOffsetTicks", DEFAULT_SYNC_OFFSET_TICKS, MIN_SYNC_OFFSET_TICKS, MAX_SYNC_OFFSET_TICKS);

        FIXED_BLOCK_DELAY_TICKS = builder
                .comment("仅在 FIXED_TICKS 模式下生效：强制指定的实战格挡生效刻数（单位：刻，0 表示瞬举瞬挡）。")
                .defineInRange("fixedBlockDelayTicks", DEFAULT_FIXED_BLOCK_DELAY_TICKS, 0, MAX_FIXED_BLOCK_DELAY_TICKS);

        SMOOTH_VISUAL_RAISE = builder
                .comment("开启后，第一人称与第三人称副手盾牌将按主手举矛进度（delayTicks + syncOffsetTicks）平滑抬起，在举矛完成瞬间精准衔接原版举盾姿态；关闭后恢复按下右键即瞬切姿态。")
                .define("smoothVisualRaise", DEFAULT_SMOOTH_VISUAL_RAISE);

        PROTECT_MOUNT_WHILE_BLOCKING = builder
                .comment("开启后，骑手在骑乘任意坐骑（马、骆驼、猪、炽足兽及第三方模组坐骑等）期间举盾（含矛盾同举与原版举盾）时，坐骑将免疫除虚空与 /kill 外的一切伤害并弹飞弹射物。")
                .define("protectMountWhileBlocking", DEFAULT_PROTECT_MOUNT_WHILE_BLOCKING);

        INTERRUPT_SPEAR_ON_SHIELD_DISABLE = builder
                .comment("关闭（默认）时，斧头等破盾攻击仅使副手盾牌进入冷却，不打断主手举矛冲锋；开启后将同时中断举矛。")
                .define("interruptSpearOnShieldDisable", DEFAULT_INTERRUPT_SPEAR_ON_SHIELD_DISABLE);

        INTERRUPT_SPEAR_ON_SHIELD_BREAK = builder
                .comment("关闭（默认）时，副手盾牌耐久耗尽损毁后不中断主手举矛；开启后将同步停止使用主手矛。")
                .define("interruptSpearOnShieldBreak", DEFAULT_INTERRUPT_SPEAR_ON_SHIELD_BREAK);

        ENSURE_SPEAR_NO_SLOWDOWN = builder
                .comment("开启后，在 NeoForge 默认组件修改阶段为未配置 UseEffects 的第三方动能武器（矛）补齐满速可疾跑组件（修改需重启生效）。")
                .gameRestart()
                .define("ensureSpearNoSlowdown", DEFAULT_ENSURE_SPEAR_NO_SLOWDOWN);

        builder.pop();

        SPEC = builder.build();
    }

    private SpearAndShieldConfig() {
    }

    public static boolean isEnabled() {
        return SPEC.isLoaded() ? ENABLED.get() : DEFAULT_ENABLED;
    }

    public static boolean isPlayersOnly() {
        return SPEC.isLoaded() ? PLAYERS_ONLY.get() : DEFAULT_PLAYERS_ONLY;
    }

    public static BlockTimingMode getBlockTimingMode() {
        return SPEC.isLoaded() ? BLOCK_TIMING_MODE.get() : DEFAULT_BLOCK_TIMING_MODE;
    }

    public static int getSyncOffsetTicks() {
        return SPEC.isLoaded() ? SYNC_OFFSET_TICKS.get() : DEFAULT_SYNC_OFFSET_TICKS;
    }

    public static int getFixedBlockDelayTicks() {
        return SPEC.isLoaded() ? FIXED_BLOCK_DELAY_TICKS.get() : DEFAULT_FIXED_BLOCK_DELAY_TICKS;
    }

    public static boolean isSmoothVisualRaiseEnabled() {
        return SPEC.isLoaded() ? SMOOTH_VISUAL_RAISE.get() : DEFAULT_SMOOTH_VISUAL_RAISE;
    }

    public static boolean isProtectMountWhileBlockingEnabled() {
        return SPEC.isLoaded() ? PROTECT_MOUNT_WHILE_BLOCKING.get() : DEFAULT_PROTECT_MOUNT_WHILE_BLOCKING;
    }

    public static boolean shouldInterruptSpearOnShieldDisable() {
        return SPEC.isLoaded() ? INTERRUPT_SPEAR_ON_SHIELD_DISABLE.get() : DEFAULT_INTERRUPT_SPEAR_ON_SHIELD_DISABLE;
    }

    public static boolean shouldInterruptSpearOnShieldBreak() {
        return SPEC.isLoaded() ? INTERRUPT_SPEAR_ON_SHIELD_BREAK.get() : DEFAULT_INTERRUPT_SPEAR_ON_SHIELD_BREAK;
    }

    public static boolean shouldEnsureSpearNoSlowdown() {
        return SPEC.isLoaded() ? ENSURE_SPEAR_NO_SLOWDOWN.get() : DEFAULT_ENSURE_SPEAR_NO_SLOWDOWN;
    }
}
