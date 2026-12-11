package io.github.speechlessmanbilibili.spearandshield;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * 矛盾同举（SpearAndShield）模组的通用配置定义。
 * <p>
 * 所有读取方法均在配置未完成加载时安全回退至默认值，避免客户端早期预览渲染或默认组件阶段触发异常。
 */
public final class SpearAndShieldConfig {
    public static final ModConfigSpec SPEC;

    private static final ModConfigSpec.BooleanValue ENABLED;
    private static final ModConfigSpec.BooleanValue PLAYERS_ONLY;
    private static final ModConfigSpec.IntValue OVERRIDE_BLOCK_DELAY_TICKS;
    private static final ModConfigSpec.BooleanValue INTERRUPT_SPEAR_ON_SHIELD_DISABLE;
    private static final ModConfigSpec.BooleanValue INTERRUPT_SPEAR_ON_SHIELD_BREAK;
    private static final ModConfigSpec.BooleanValue ENSURE_SPEAR_NO_SLOWDOWN;

    /** 默认开启矛盾同举功能。 */
    private static final boolean DEFAULT_ENABLED = true;
    /** 默认仅玩家生效，避免持有矛与盾的敌对生物意外过硬。 */
    private static final boolean DEFAULT_PLAYERS_ONLY = true;
    /** 默认 -1 表示遵循副手盾牌自身的 BlocksAttacks 前摇设置。 */
    private static final int DEFAULT_OVERRIDE_BLOCK_DELAY_TICKS = -1;
    /** 允许自定义覆盖的最大前摇刻数（2 秒），防止误填极端值导致无法格挡。 */
    private static final int MAX_OVERRIDE_BLOCK_DELAY_TICKS = 40;
    /** 默认被斧头等破盾攻击命中时仅令副手盾牌进入冷却，不打断主手举矛冲锋。 */
    private static final boolean DEFAULT_INTERRUPT_SPEAR_ON_SHIELD_DISABLE = false;
    /** 默认副手盾牌损毁时不打断主手举矛冲锋。 */
    private static final boolean DEFAULT_INTERRUPT_SPEAR_ON_SHIELD_BREAK = false;
    /** 默认在默认组件修改阶段为缺少 UseEffects 的第三方动能武器补齐满速可疾跑组件。 */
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

        OVERRIDE_BLOCK_DELAY_TICKS = builder
                .comment("自定义举盾前摇延迟（单位：刻）。设为 -1 时遵循副手盾牌自身 BlocksAttacks 组件的前摇设置；设为 0 或正整数时强制覆盖为该刻数。")
                .defineInRange("overrideBlockDelayTicks", DEFAULT_OVERRIDE_BLOCK_DELAY_TICKS, -1, MAX_OVERRIDE_BLOCK_DELAY_TICKS);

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

    public static int getOverrideBlockDelayTicks() {
        return SPEC.isLoaded() ? OVERRIDE_BLOCK_DELAY_TICKS.get() : DEFAULT_OVERRIDE_BLOCK_DELAY_TICKS;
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
