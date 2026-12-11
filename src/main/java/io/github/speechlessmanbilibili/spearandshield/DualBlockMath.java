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

/**
 * 矛盾同举纯数学与规则判定工具类。
 * <p>
 * 本类不依赖任何 Minecraft 运行时注册表或静态状态，便于在单元测试中直接验证边界条件。
 */
public final class DualBlockMath {
    /** 与原版 Vec3#normalize 一致的零向量长度阈值，避免除零与精度漂移。 */
    private static final double HORIZONTAL_NORMALIZE_EPSILON = 1.0E-5;
    /** 原版每秒游戏刻数，用于将破盾秒数折算为冷却刻数。 */
    private static final float TICKS_PER_SECOND = 20.0F;

    /** 纯算法层的时机调控策略枚举（不依赖 Minecraft / NeoForge 类型）。 */
    public enum TimingStrategy {
        SYNC_WITH_SPEAR,
        SHIELD_COMPONENT,
        FIXED_TICKS
    }

    private DualBlockMath() {
    }

    /**
     * 按原版 {@code LivingEntity#applyItemBlocking} 的水平投影方式计算攻击来源与防御者头部朝向的夹角（弧度）。
     * <p>
     * 对点积结果额外做 {@code [-1.0, 1.0]} 钳制，防止极端浮点误差导致 {@link Math#acos(double)} 返回 {@code NaN}。
     *
     * @param headYawDeg 防御者头部水平偏航角（度），对应 {@code LivingEntity#getYHeadRot()}
     * @param sourceX    伤害来源位置 X
     * @param sourceZ    伤害来源位置 Z
     * @param defenderX  防御者位置 X
     * @param defenderZ  防御者位置 Z
     * @return 范围 {@code [0, π]} 的水平夹角（弧度）
     */
    public static double computeHorizontalBlockAngleRadians(
            float headYawDeg,
            double sourceX,
            double sourceZ,
            double defenderX,
            double defenderZ
    ) {
        double dx = sourceX - defenderX;
        double dz = sourceZ - defenderZ;
        double len = Math.hypot(dx, dz);
        if (len < HORIZONTAL_NORMALIZE_EPSILON) {
            // 与原版 Vec3.normalize() 返回 Vec3.ZERO 后点积为 0 的结果保持一致：acos(0) = π/2
            return Math.PI * 0.5;
        }

        double yawRad = -Math.toRadians(headYawDeg);
        double viewX = Math.sin(yawRad);
        double viewZ = Math.cos(yawRad);

        double normX = dx / len;
        double normZ = dz / len;
        double dot = Math.clamp(normX * viewX + normZ * viewZ, -1.0, 1.0);
        return Math.acos(dot);
    }

    /**
     * 按指定时机策略计算目标刻数（可用于视觉平滑举盾终点或实战格挡生效前摇）。
     *
     * @param mode                      时机调控策略
     * @param spearDelayTicks           主手矛 {@code KineticWeapon#delayTicks()} 举起完成刻数
     * @param shieldComponentDelayTicks 副手盾牌 {@code BlocksAttacks#blockDelayTicks()} 前摇刻数
     * @param syncOffsetTicks           {@link TimingStrategy#SYNC_WITH_SPEAR} 策略下的微调偏移刻数
     * @param fixedDelayTicks           {@link TimingStrategy#FIXED_TICKS} 策略下的固定刻数
     * @return 非负目标刻数
     */
    public static int computeTargetRaiseTicks(
            TimingStrategy mode,
            int spearDelayTicks,
            int shieldComponentDelayTicks,
            int syncOffsetTicks,
            int fixedDelayTicks
    ) {
        TimingStrategy effectiveMode = mode != null ? mode : TimingStrategy.SYNC_WITH_SPEAR;
        return switch (effectiveMode) {
            case SYNC_WITH_SPEAR -> Math.max(0, Math.max(0, spearDelayTicks) + syncOffsetTicks);
            case SHIELD_COMPONENT -> Math.max(0, shieldComponentDelayTicks);
            case FIXED_TICKS -> Math.max(0, fixedDelayTicks);
        };
    }

    /**
     * 判断当前主手已蓄力刻数是否已满足副手盾牌的格挡生效要求。
     *
     * @param usedTicks           主手物品已持续使用的刻数
     * @param effectiveDelayTicks 生效的举盾完成刻数
     * @return 满足完成刻数要求时返回 {@code true}
     */
    public static boolean hasMetBlockDelay(int usedTicks, int effectiveDelayTicks) {
        return usedTicks >= Math.max(0, effectiveDelayTicks);
    }

    /**
     * 计算与原版 {@code FirstPersonHandsAndItemsRenderer} 一致的第一人称连续按住时间（刻）。
     * <p>
     * 原版公式为 {@code useDuration - (useItemRemainingTicks - partialTick + 1.0F)}，
     * 等价于 {@code ticksUsingItem + partialTick - 1.0F} 并下限钳制为 {@code 0.0F}。
     *
     * @param ticksUsingItem 已使用整刻数（{@code useDuration - useItemRemainingTicks}）
     * @param partialTick    当前渲染帧插值系数（{@code [0.0, 1.0]}）
     * @return 非负连续持有时间（刻）
     */
    public static float computeFirstPersonTimeHeld(int ticksUsingItem, float partialTick) {
        if (!Float.isFinite(partialTick)) {
            return Math.max(0.0F, ticksUsingItem - 1.0F);
        }
        return Math.max(0.0F, ticksUsingItem + partialTick - 1.0F);
    }

    /**
     * 计算线性举盾进度（{@code [0.0, 1.0]}），与原版 {@code SpearAnimations.UseParams#raiseProgress} 对齐。
     *
     * @param timeHeld    当前连续按住时间（刻）
     * @param finishTicks 举盾完成刻数；非正数表示瞬间完成（直接返回 {@code 1.0F}）
     * @return 范围 {@code [0.0, 1.0]} 的线性进度
     */
    public static float computeRaiseProgress(float timeHeld, int finishTicks) {
        if (finishTicks <= 0) {
            return 1.0F;
        }
        if (!Float.isFinite(timeHeld) || timeHeld <= 0.0F) {
            return 0.0F;
        }
        if (timeHeld >= finishTicks) {
            return 1.0F;
        }
        return timeHeld / (float) finishTicks;
    }

    /**
     * 对线性进度应用单调平滑缓动（正弦缓入缓出 {@code inOutSine}）。
     * <p>
     * 严格保证 {@code f(0) == 0.0F}、{@code f(1) == 1.0F} 且全程无过冲，
     * 避免盾牌在终点切入 {@code shield_blocking} 模型时出现任何位置跳变。
     *
     * @param linearProgress 范围 {@code [0.0, 1.0]} 的线性进度
     * @return 范围 {@code [0.0, 1.0]} 的平滑进度
     */
    public static float easeRaiseProgress(float linearProgress) {
        if (!Float.isFinite(linearProgress) || linearProgress <= 0.0F) {
            return 0.0F;
        }
        if (linearProgress >= 1.0F) {
            return 1.0F;
        }
        return (float) (0.5 * (1.0 - Math.cos(Math.PI * linearProgress)));
    }

    /**
     * 判断第一人称下副手盾牌是否应切换至原版 {@code shield_blocking} 模型状态。
     * <p>
     * 开启平滑动画且 {@code finishTicks > 0} 时，在 {@code ticksUsingItem <= finishTicks} 期间保持待机模型，
     * 由 {@code RenderHandEvent} 驱动连续插值从 {@code 0.0} 平滑走到 {@code 1.0}；
     * 到 {@code ticksUsingItem > finishTicks} 时再无缝切换至 {@code shield_blocking}，杜绝半刻闪烁与双重叠加。
     */
    public static boolean shouldUseBlockingModelInFirstPerson(
            boolean smoothEnabled,
            int ticksUsingItem,
            int finishTicks
    ) {
        if (!smoothEnabled || finishTicks <= 0) {
            return true;
        }
        return ticksUsingItem > finishTicks;
    }

    /**
     * 判断第三人称下副手盾牌是否应切换至原版 {@code shield_blocking} 模型状态。
     * <p>
     * 第三人称使用 {@code entity.getTicksUsingItem(partialTicks)}（无 {@code -1.0F} 偏移），
     * 在 {@code ticksUsingItem >= finishTicks} 时手臂动画刚好到达 100% 举盾位，同步切入举盾模型。
     */
    public static boolean shouldUseBlockingModelInThirdPerson(
            boolean smoothEnabled,
            int ticksUsingItem,
            int finishTicks
    ) {
        if (!smoothEnabled || finishTicks <= 0) {
            return true;
        }
        return ticksUsingItem >= finishTicks;
    }

    /**
     * 按原版 {@code BlocksAttacks#disableBlockingForTicks(float)} 规则计算破盾冷却刻数。
     *
     * @param disableSeconds       攻击方武器提供的破盾秒数
     * @param disableCooldownScale 盾牌组件配置的破盾冷却倍率（设为 0 即不可破盾）
     * @return 冷却刻数；结果非正时返回 0（不进入冷却）
     */
    public static int computeDisableCooldownTicks(float disableSeconds, float disableCooldownScale) {
        if (!Float.isFinite(disableSeconds) || !Float.isFinite(disableCooldownScale)) {
            return 0;
        }
        float scaledSeconds = disableSeconds * disableCooldownScale;
        if (scaledSeconds <= 0.0F) {
            return 0;
        }
        return Math.round(scaledSeconds * TICKS_PER_SECOND);
    }

    /**
     * 判断当前渲染上下文是否恰好对应实体的副手侧（无论第一人称还是第三人称），
     * 以避免主手、物品栏或掉落物界面误触发举盾模型状态。
     *
     * @param mainArmIsRight     实体主手是否为右手
     * @param isLeftHandContext  当前展示上下文是否为左手（第一或第三人称左手）
     * @param isRightHandContext 当前展示上下文是否为右手（第一或第三人称右手）
     * @return 仅当展示上下文与副手侧匹配时返回 {@code true}
     */
    public static boolean matchesOffhandHandedness(
            boolean mainArmIsRight,
            boolean isLeftHandContext,
            boolean isRightHandContext
    ) {
        return mainArmIsRight ? isLeftHandContext : isRightHandContext;
    }

    /**
     * 判断坐骑当前受到的伤害是否应由骑手举盾状态直接免疫。
     * <p>
     * 即使开启全坐骑举盾无敌，仍放行带有 {@code #minecraft:bypasses_invulnerability} 标签的伤害（如虚空与 {@code /kill}）。
     *
     * @param modEnabled              模组总开关是否启用
     * @param mountProtectionEnabled  坐骑举盾无敌开关是否启用
     * @param bypassesInvulnerability 当前伤害是否无视无敌（虚空、{@code /kill} 等）
     * @param hasBlockingRider        坐骑上是否存在正处于有效举盾状态的骑手
     * @return 应免除本次坐骑伤害时返回 {@code true}
     */
    public static boolean shouldProtectMountFromDamage(
            boolean modEnabled,
            boolean mountProtectionEnabled,
            boolean bypassesInvulnerability,
            boolean hasBlockingRider
    ) {
        return modEnabled && mountProtectionEnabled && !bypassesInvulnerability && hasBlockingRider;
    }
}
