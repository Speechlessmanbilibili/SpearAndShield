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

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link DualBlockMath} 纯逻辑单元测试，覆盖角度扇区、举矛同步时机调控、平滑插值边界、破盾冷却与副手上下文判定。
 */
class DualBlockMathTest {
    private static final double ANGLE_EPSILON = 1.0E-6;
    private static final float FLOAT_EPSILON = 1.0E-6F;

    @Test
    void frontalAttackYieldsZeroRadians() {
        // 偏航角 0° 面向正南 (+Z)，正南方向攻击夹角应为 0
        double southAngle = DualBlockMath.computeHorizontalBlockAngleRadians(0.0F, 0.0, 5.0, 0.0, 0.0);
        assertEquals(0.0, southAngle, ANGLE_EPSILON);

        // 偏航角 90° 面向正西 (-X)，正西方向攻击夹角应为 0
        double westAngle = DualBlockMath.computeHorizontalBlockAngleRadians(90.0F, -4.0, 0.0, 0.0, 0.0);
        assertEquals(0.0, westAngle, ANGLE_EPSILON);
    }

    @Test
    void sideAndRearAttacksYieldExpectedRadians() {
        // 面向正南 (+Z) 时，正东 (+X) 攻击夹角应为 π/2，正北 (-Z) 背后攻击夹角应为 π
        double sideAngle = DualBlockMath.computeHorizontalBlockAngleRadians(0.0F, 3.0, 0.0, 0.0, 0.0);
        double rearAngle = DualBlockMath.computeHorizontalBlockAngleRadians(0.0F, 0.0, -3.0, 0.0, 0.0);

        assertEquals(Math.PI * 0.5, sideAngle, ANGLE_EPSILON);
        assertEquals(Math.PI, rearAngle, ANGLE_EPSILON);
    }

    @Test
    void coincidentHorizontalPositionMatchesVanillaRightAngleWithoutNaN() {
        double angle = DualBlockMath.computeHorizontalBlockAngleRadians(45.0F, 10.0, -20.0, 10.0, -20.0);
        assertFalse(Double.isNaN(angle));
        assertEquals(Math.PI * 0.5, angle, ANGLE_EPSILON);
    }

    @Test
    void negativeAndWrappedYawAnglesComputeAccurately() {
        // -90° 面向正东 (+X)，正东攻击夹角为 0
        assertEquals(0.0, DualBlockMath.computeHorizontalBlockAngleRadians(-90.0F, 5.0, 0.0, 0.0, 0.0), ANGLE_EPSILON);
        // 450° 等价于 90°（面向正西 -X），正西攻击夹角为 0
        assertEquals(0.0, DualBlockMath.computeHorizontalBlockAngleRadians(450.0F, -5.0, 0.0, 0.0, 0.0), ANGLE_EPSILON);
    }

    @Test
    void nearEpsilonHorizontalDistanceTransitionsCleanly() {
        // 小于 1.0E-5 时返回 π/2，大于 1.0E-5 时正常计算正面 0 弧度
        assertEquals(Math.PI * 0.5, DualBlockMath.computeHorizontalBlockAngleRadians(0.0F, 0.0, 1.0E-6, 0.0, 0.0), ANGLE_EPSILON);
        assertEquals(0.0, DualBlockMath.computeHorizontalBlockAngleRadians(0.0F, 0.0, 1.0E-4, 0.0, 0.0), ANGLE_EPSILON);
    }

    @Test
    void timingModesAndSyncOffsetsComputeExpectedTicks() {
        // 与举矛同步：合金矛 8 刻 + 偏移 0 = 8 刻；支持正负微调并钳制不低于 0
        assertEquals(8, DualBlockMath.computeTargetRaiseTicks(DualBlockMath.TimingStrategy.SYNC_WITH_SPEAR, 8, 0, 0, 5));
        assertEquals(6, DualBlockMath.computeTargetRaiseTicks(DualBlockMath.TimingStrategy.SYNC_WITH_SPEAR, 8, 0, -2, 5));
        assertEquals(10, DualBlockMath.computeTargetRaiseTicks(DualBlockMath.TimingStrategy.SYNC_WITH_SPEAR, 8, 0, 2, 5));
        assertEquals(0, DualBlockMath.computeTargetRaiseTicks(DualBlockMath.TimingStrategy.SYNC_WITH_SPEAR, 8, 5, -20, 5));

        // 遵循盾牌组件：保留 0 前摇神盾或原版 5 刻盾
        assertEquals(0, DualBlockMath.computeTargetRaiseTicks(DualBlockMath.TimingStrategy.SHIELD_COMPONENT, 8, 0, 3, 5));
        assertEquals(5, DualBlockMath.computeTargetRaiseTicks(DualBlockMath.TimingStrategy.SHIELD_COMPONENT, 8, 5, 3, 2));
        assertEquals(0, DualBlockMath.computeTargetRaiseTicks(DualBlockMath.TimingStrategy.SHIELD_COMPONENT, 8, -3, 0, 5));

        // 固定刻数模式
        assertEquals(0, DualBlockMath.computeTargetRaiseTicks(DualBlockMath.TimingStrategy.FIXED_TICKS, 8, 5, 0, 0));
        assertEquals(12, DualBlockMath.computeTargetRaiseTicks(DualBlockMath.TimingStrategy.FIXED_TICKS, 8, 5, 0, 12));

        // 空模式安全回退至 SYNC_WITH_SPEAR
        assertEquals(10, DualBlockMath.computeTargetRaiseTicks(null, 10, 5, 0, 0));

        assertFalse(DualBlockMath.hasMetBlockDelay(-1, 0));
        assertFalse(DualBlockMath.hasMetBlockDelay(7, 8));
        assertTrue(DualBlockMath.hasMetBlockDelay(8, 8));
        assertTrue(DualBlockMath.hasMetBlockDelay(0, 0));
    }

    @Test
    void raiseProgressAndEasingAlignEndpointsCleanly() {
        // 第一人称连续按住时间：第 0 刻下限为 0，第 8 刻末帧趋近 8.0
        assertEquals(0.0F, DualBlockMath.computeFirstPersonTimeHeld(0, 0.5F), FLOAT_EPSILON);
        assertEquals(0.5F, DualBlockMath.computeFirstPersonTimeHeld(1, 0.5F), FLOAT_EPSILON);
        assertEquals(8.0F, DualBlockMath.computeFirstPersonTimeHeld(8, 1.0F), FLOAT_EPSILON);
        assertEquals(7.0F, DualBlockMath.computeFirstPersonTimeHeld(8, Float.NaN), FLOAT_EPSILON);

        // 线性进度：finishTicks <= 0 时瞬间为 1.0，其余严格线性钳制在 [0, 1]
        assertEquals(1.0F, DualBlockMath.computeRaiseProgress(0.0F, 0), FLOAT_EPSILON);
        assertEquals(0.0F, DualBlockMath.computeRaiseProgress(0.0F, 8), FLOAT_EPSILON);
        assertEquals(0.5F, DualBlockMath.computeRaiseProgress(4.0F, 8), FLOAT_EPSILON);
        assertEquals(1.0F, DualBlockMath.computeRaiseProgress(8.0F, 8), FLOAT_EPSILON);
        assertEquals(1.0F, DualBlockMath.computeRaiseProgress(12.0F, 8), FLOAT_EPSILON);
        assertEquals(0.0F, DualBlockMath.computeRaiseProgress(Float.NaN, 8), FLOAT_EPSILON);

        // 正弦缓动：端点精确 0 / 0.5 / 1 且单调无过冲
        assertEquals(0.0F, DualBlockMath.easeRaiseProgress(0.0F), FLOAT_EPSILON);
        assertEquals(0.5F, DualBlockMath.easeRaiseProgress(0.5F), FLOAT_EPSILON);
        assertEquals(1.0F, DualBlockMath.easeRaiseProgress(1.0F), FLOAT_EPSILON);
        assertEquals(0.0F, DualBlockMath.easeRaiseProgress(-0.2F), FLOAT_EPSILON);
        assertEquals(1.0F, DualBlockMath.easeRaiseProgress(1.5F), FLOAT_EPSILON);
        assertTrue(DualBlockMath.easeRaiseProgress(0.25F) < 0.25F);
        assertTrue(DualBlockMath.easeRaiseProgress(0.75F) > 0.75F);
    }

    @Test
    void modelHandoffBoundariesPreventDoubleTransformAndFlicker() {
        // 第一人称：平滑开启且 finishTicks = 8 时，0..8 刻由 RenderHandEvent 插值，第 9 刻起交接给 shield_blocking
        assertFalse(DualBlockMath.shouldUseBlockingModelInFirstPerson(true, 0, 8));
        assertFalse(DualBlockMath.shouldUseBlockingModelInFirstPerson(true, 8, 8));
        assertTrue(DualBlockMath.shouldUseBlockingModelInFirstPerson(true, 9, 8));
        assertTrue(DualBlockMath.shouldUseBlockingModelInFirstPerson(false, 0, 8));
        assertTrue(DualBlockMath.shouldUseBlockingModelInFirstPerson(true, 0, 0));

        // 第三人称：ticksUsingItem 无 -1 偏移，第 8 刻到达 100% 并交接给 shield_blocking
        assertFalse(DualBlockMath.shouldUseBlockingModelInThirdPerson(true, 0, 8));
        assertFalse(DualBlockMath.shouldUseBlockingModelInThirdPerson(true, 7, 8));
        assertTrue(DualBlockMath.shouldUseBlockingModelInThirdPerson(true, 8, 8));
        assertTrue(DualBlockMath.shouldUseBlockingModelInThirdPerson(false, 0, 8));
        assertTrue(DualBlockMath.shouldUseBlockingModelInThirdPerson(true, 0, 0));
    }

    @Test
    void disableCooldownTicksRespectScaleAndZeroImmunity() {
        // 原版斧头 5 秒 * 倍率 1.0 = 100 刻
        assertEquals(100, DualBlockMath.computeDisableCooldownTicks(5.0F, 1.0F));
        // 不可破盾（倍率 0.0）应返回 0 刻，不触发冷却
        assertEquals(0, DualBlockMath.computeDisableCooldownTicks(5.0F, 0.0F));
        // 极小正数四舍五入为 0 刻
        assertEquals(0, DualBlockMath.computeDisableCooldownTicks(0.01F, 1.0F));
        // 异常与负数输入保护
        assertEquals(0, DualBlockMath.computeDisableCooldownTicks(Float.NaN, 1.0F));
        assertEquals(0, DualBlockMath.computeDisableCooldownTicks(Float.POSITIVE_INFINITY, 1.0F));
        assertEquals(0, DualBlockMath.computeDisableCooldownTicks(-5.0F, 1.0F));
        assertEquals(0, DualBlockMath.computeDisableCooldownTicks(5.0F, -1.0F));
    }

    @Test
    void offhandDisplayContextMatchesHandednessStrictly() {
        // 右利手：仅左手上下文为副手
        assertTrue(DualBlockMath.matchesOffhandHandedness(true, true, false));
        assertFalse(DualBlockMath.matchesOffhandHandedness(true, false, true));
        assertFalse(DualBlockMath.matchesOffhandHandedness(true, false, false));

        // 左利手：仅右手上下文为副手
        assertTrue(DualBlockMath.matchesOffhandHandedness(false, false, true));
        assertFalse(DualBlockMath.matchesOffhandHandedness(false, true, false));
        assertFalse(DualBlockMath.matchesOffhandHandedness(false, false, false));
    }

    @Test
    void mountProtectionRespectsFlagsRiderStateAndVoidBypass() {
        assertTrue(DualBlockMath.shouldProtectMountFromDamage(true, true, false, true));
        // 放行虚空与 /kill 等无视无敌伤害
        assertFalse(DualBlockMath.shouldProtectMountFromDamage(true, true, true, true));
        // 骑手未举盾时不保护
        assertFalse(DualBlockMath.shouldProtectMountFromDamage(true, true, false, false));
        // 配置或总开关关闭时不保护
        assertFalse(DualBlockMath.shouldProtectMountFromDamage(true, false, false, true));
        assertFalse(DualBlockMath.shouldProtectMountFromDamage(false, true, false, true));
    }
}
