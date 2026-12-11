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
     * 计算最终生效的举盾前摇刻数。
     *
     * @param componentDelayTicks 副手盾牌 {@code BlocksAttacks#blockDelayTicks()} 提供的原版前摇刻数
     * @param configOverrideTicks 配置覆盖值；小于 0 表示沿用物品组件，大于等于 0 表示强制覆盖
     * @return 非负生效延迟刻数
     */
    public static int computeEffectiveBlockDelayTicks(int componentDelayTicks, int configOverrideTicks) {
        if (configOverrideTicks >= 0) {
            return configOverrideTicks;
        }
        return Math.max(0, componentDelayTicks);
    }

    /**
     * 判断当前主手已蓄力刻数是否已满足副手盾牌的举盾前摇要求。
     *
     * @param usedTicks           主手物品已持续使用的刻数
     * @param effectiveDelayTicks 生效的举盾前摇刻数
     * @return 满足前摇要求时返回 {@code true}
     */
    public static boolean hasMetBlockDelay(int usedTicks, int effectiveDelayTicks) {
        return usedTicks >= Math.max(0, effectiveDelayTicks);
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
}
