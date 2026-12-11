package io.github.speechlessmanbilibili.spearandshield;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link DualBlockMath} 纯逻辑单元测试，覆盖角度扇区、前摇覆盖、破盾冷却与副手上下文判定边界。
 */
class DualBlockMathTest {
    private static final double ANGLE_EPSILON = 1.0E-6;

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
    void blockDelayOverrideAndValidationWorkAsExpected() {
        // 配置为 -1 时遵循组件自身前摇
        assertEquals(5, DualBlockMath.computeEffectiveBlockDelayTicks(5, -1));
        assertEquals(0, DualBlockMath.computeEffectiveBlockDelayTicks(0, -1));
        assertEquals(0, DualBlockMath.computeEffectiveBlockDelayTicks(-3, -1));

        // 配置为非负数时强制覆盖
        assertEquals(0, DualBlockMath.computeEffectiveBlockDelayTicks(5, 0));
        assertEquals(10, DualBlockMath.computeEffectiveBlockDelayTicks(5, 10));

        assertFalse(DualBlockMath.hasMetBlockDelay(-1, 0));
        assertFalse(DualBlockMath.hasMetBlockDelay(4, 5));
        assertTrue(DualBlockMath.hasMetBlockDelay(5, 5));
        assertTrue(DualBlockMath.hasMetBlockDelay(0, 0));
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
}
