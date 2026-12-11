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

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.component.KineticWeapon;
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
     * 当前生效中的矛与副手盾牌快照。
     *
     * @param stack         副手盾牌物品堆引用
     * @param blocksAttacks 副手盾牌上的格挡行为组件
     * @param kineticWeapon 主手矛上的动能武器组件（用于同步举起完成时机）
     */
    public record ActiveShield(ItemStack stack, BlocksAttacks blocksAttacks, KineticWeapon kineticWeapon) {
    }

    /**
     * 根据当前配置与主手矛、副手盾牌组件，计算实战格挡生效的延迟刻数。
     */
    public static int computeBlockingDelayTicks(KineticWeapon kineticWeapon, BlocksAttacks blocksAttacks) {
        return DualBlockMath.computeTargetRaiseTicks(
                SpearAndShieldConfig.getBlockTimingMode().strategy(),
                kineticWeapon.delayTicks(),
                blocksAttacks.blockDelayTicks(),
                SpearAndShieldConfig.getSyncOffsetTicks(),
                SpearAndShieldConfig.getFixedBlockDelayTicks()
        );
    }

    /**
     * 计算视觉平滑举盾动画的完成刻数：始终锚定主手矛举起完成刻数（{@code delayTicks + syncOffsetTicks}），
     * 确保双视角视觉举盾与主手举矛精准同频，同时不干扰实战格挡时机设置。
     */
    public static int computeVisualRaiseTicks(KineticWeapon kineticWeapon) {
        return DualBlockMath.computeTargetRaiseTicks(
                DualBlockMath.TimingStrategy.SYNC_WITH_SPEAR,
                kineticWeapon.delayTicks(),
                0,
                SpearAndShieldConfig.getSyncOffsetTicks(),
                0
        );
    }

    /**
     * 查询实体当前是否满足“主手举矛 + 副手可用盾牌”的矛盾同举条件。
     *
     * @param entity     待检测的生物实体
     * @param checkDelay 为 {@code true} 时额外校验实战格挡生效刻数（用于服务端伤害格挡判定）；
     *                   为 {@code false} 时不校验完成刻数（用于客户端追踪与驱动连续举盾过渡动画）
     * @return 满足条件时返回矛与副手盾牌快照，否则返回 {@code null}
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
        if (useItem.isEmpty()) {
            return null;
        }

        KineticWeapon kineticWeapon = useItem.get(DataComponents.KINETIC_WEAPON);
        if (kineticWeapon == null) {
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
            int usedTicks = entity.getTicksUsingItem();
            int effectiveDelay = computeBlockingDelayTicks(kineticWeapon, blocksAttacks);
            if (!DualBlockMath.hasMetBlockDelay(usedTicks, effectiveDelay)) {
                return null;
            }
        }

        return new ActiveShield(offhand, blocksAttacks, kineticWeapon);
    }

    /**
     * 检查坐骑上是否存在正处于有效举盾状态的骑手（同时兼容矛盾同举与原版单手举盾）。
     * <p>
     * 覆盖所有可骑乘生物实体（马、驴、骡、骆驼、猪、炽足兽、快乐恶魂、鹦鹉螺与第三方模组坐骑等），
     * 并遵循 {@link SpearAndShieldConfig#isPlayersOnly()} 配置以防止敌对骑乘生物意外获得坐骑无敌。
     *
     * @param mount 受击的潜在坐骑实体
     * @return 若存在满足条件的举盾骑手则返回 {@code true}
     */
    public static boolean hasActiveBlockingRider(@Nullable LivingEntity mount) {
        if (mount == null || !mount.isVehicle()) {
            return false;
        }
        boolean playersOnly = SpearAndShieldConfig.isPlayersOnly();
        for (Entity passenger : mount.getPassengers()) {
            if (!(passenger instanceof LivingEntity rider)) {
                continue;
            }
            if (playersOnly && !(rider instanceof Player)) {
                continue;
            }
            if (rider.getItemBlockingWith() != null || findActiveOffhandShield(rider, true) != null) {
                return true;
            }
        }
        return false;
    }
}
