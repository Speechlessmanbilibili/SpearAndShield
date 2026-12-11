package io.github.speechlessmanbilibili.spearandshield;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import org.jetbrains.annotations.Nullable;

/**
 * 矛盾同举状态查询辅助类（服务端与客户端共用）。
 * <p>
 * 严格基于 MC 26.3 原生数据组件判定：主手正在使用含 {@link DataComponents#KINETIC_WEAPON} 的物品，
 * 且副手持有含 {@link DataComponents#BLOCKS_ATTACKS} 且未处于冷却期的盾牌物品。
 */
public final class DualBlockHelper {
    private DualBlockHelper() {
    }

    /**
     * 当前生效中的副手盾牌快照。
     *
     * @param stack         副手盾牌物品堆引用
     * @param blocksAttacks 副手盾牌上的格挡行为组件
     */
    public record ActiveShield(ItemStack stack, BlocksAttacks blocksAttacks) {
    }

    /**
     * 查询实体当前是否满足“主手举矛 + 副手可用盾牌”的矛盾同举条件。
     *
     * @param entity     待检测的生物实体
     * @param checkDelay 为 {@code true} 时额外校验举盾前摇刻数（用于伤害格挡判定）；
     *                   为 {@code false} 时不校验前摇（用于按下右键瞬间即刻抬起盾牌的视觉表现）
     * @return 满足条件时返回副手盾牌快照，否则返回 {@code null}
     */
    public static @Nullable ActiveShield findActiveOffhandShield(@Nullable LivingEntity entity, boolean checkDelay) {
        if (entity == null || !SpearAndShieldConfig.isEnabled()) {
            return null;
        }
        if (SpearAndShieldConfig.isPlayersOnly() && !(entity instanceof Player)) {
            return null;
        }
        if (!entity.isUsingItem() || entity.getUsedItemHand() != InteractionHand.MAIN_HAND) {
            return null;
        }

        ItemStack useItem = entity.getUseItem();
        if (useItem.isEmpty() || !useItem.has(DataComponents.KINETIC_WEAPON)) {
            return null;
        }

        ItemStack offhand = entity.getOffhandItem();
        if (offhand.isEmpty()) {
            return null;
        }

        BlocksAttacks blocksAttacks = offhand.get(DataComponents.BLOCKS_ATTACKS);
        if (blocksAttacks == null) {
            return null;
        }

        if (entity instanceof Player player && player.getCooldowns().isOnCooldown(offhand)) {
            return null;
        }

        if (checkDelay) {
            int usedTicks = useItem.getUseDuration(entity) - entity.getUseItemRemainingTicks();
            int effectiveDelay = DualBlockMath.computeEffectiveBlockDelayTicks(
                    blocksAttacks.blockDelayTicks(),
                    SpearAndShieldConfig.getOverrideBlockDelayTicks()
            );
            if (!DualBlockMath.hasMetBlockDelay(usedTicks, effectiveDelay)) {
                return null;
            }
        }

        return new ActiveShield(offhand, blocksAttacks);
    }
}
