package io.github.speechlessmanbilibili.spearandshield;

import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.TranslatableEnum;

/**
 * 矛盾同举时副手盾牌完成举起与生效格挡的时机调控模式。
 */
public enum BlockTimingMode implements TranslatableEnum {
    /** 与主手矛的举矛完成时机（KineticWeapon#delayTicks）保持一致，并叠加微调偏移刻数。 */
    SYNC_WITH_SPEAR("spearandshield.configuration.blockTimingMode.sync_with_spear", DualBlockMath.TimingStrategy.SYNC_WITH_SPEAR),
    /** 沿用副手盾牌自身 BlocksAttacks 组件声明的举盾前摇刻数。 */
    SHIELD_COMPONENT("spearandshield.configuration.blockTimingMode.shield_component", DualBlockMath.TimingStrategy.SHIELD_COMPONENT),
    /** 强制使用配置中指定的固定前摇刻数。 */
    FIXED_TICKS("spearandshield.configuration.blockTimingMode.fixed_ticks", DualBlockMath.TimingStrategy.FIXED_TICKS);

    private final String translationKey;
    private final DualBlockMath.TimingStrategy strategy;

    BlockTimingMode(String translationKey, DualBlockMath.TimingStrategy strategy) {
        this.translationKey = translationKey;
        this.strategy = strategy;
    }

    public DualBlockMath.TimingStrategy strategy() {
        return this.strategy;
    }

    @Override
    public Component getTranslatedName() {
        return Component.translatable(this.translationKey);
    }
}
