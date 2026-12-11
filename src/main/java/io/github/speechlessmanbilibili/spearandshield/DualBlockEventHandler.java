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

import io.github.speechlessmanbilibili.spearandshield.mixin.LivingEntityAccessor;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;

/**
 * 矛盾同举核心服务端格挡事件处理器。
 * <p>
 * 全程基于 NeoForge 伤害事件管线（{@link LivingIncomingDamageEvent} 与 {@link LivingShieldBlockEvent}）实现：
 * 保持主手矛为当前使用物品以确保满速与疾跑不受影响，同时完整复用原版 {@link BlocksAttacks} 数据组件的
 * 角度扇区、伤害减免、不可格挡标签、穿透箭矢、耐久扣减、格挡音效、近战反震击退、破盾冷却及进度统计逻辑。
 */
public final class DualBlockEventHandler {
    /** 原版无敌帧生效阈值（damageCooldownTime > 10 时较低伤害会被无敌帧免疫）。 */
    private static final int DAMAGE_COOLDOWN_INVULNERABLE_THRESHOLD = 10;
    /** 原版格挡伤害统计上限阈值，与 LivingEntity#hurtServer 保持一致。 */
    private static final float MAX_TRACKABLE_BLOCKED_DAMAGE = 3.4028235E37F;
    /** 原版盾牌格挡统计数值放大倍率（统计单位为 0.1 点伤害）。 */
    private static final float STAT_DAMAGE_SCALE = 10.0F;
    /** 原版破盾音效音量。 */
    private static final float DISABLE_SOUND_VOLUME = 0.8F;
    /** 原版破盾音效基础音高与随机波动幅度。 */
    private static final float DISABLE_SOUND_PITCH_BASE = 0.8F;
    private static final float DISABLE_SOUND_PITCH_SPREAD = 0.4F;

    /**
     * 以最低优先级响应即将到来的实体伤害，在尊重无敌帧、无敌态与前置免伤模组的前提下执行副手盾牌同步格挡。
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.isCanceled()) {
            return;
        }

        LivingEntity defender = event.getEntity();
        if (!(defender.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        DamageSource source = event.getSource();
        // 全坐骑举盾无敌：骑手处于矛盾同举或原版举盾状态时，坐骑免疫除虚空与 /kill 外的一切伤害（含雪球等 0 伤击退）
        if (DualBlockMath.shouldProtectMountFromDamage(
                SpearAndShieldConfig.isEnabled(),
                SpearAndShieldConfig.isProtectMountWhileBlockingEnabled(),
                source.is(DamageTypeTags.BYPASSES_INVULNERABILITY),
                DualBlockHelper.hasActiveBlockingRider(defender)
        )) {
            event.setCanceled(true);
            return;
        }

        float incomingDamage = event.getAmount();
        if (incomingDamage <= 0.0F || Float.isNaN(incomingDamage)) {
            return;
        }

        // 若实体当前已通过原版机制处于举盾状态，直接交给原版管线，避免重复格挡
        if (defender.getItemBlockingWith() != null) {
            return;
        }

        // 跳过会被原版无敌帧完全免疫的低伤害，避免在无敌帧期间误扣副手盾牌耐久、误破盾与刷统计
        if (defender.damageCooldownTime > DAMAGE_COOLDOWN_INVULNERABLE_THRESHOLD
                && !source.is(DamageTypeTags.BYPASSES_COOLDOWN)) {
            float lastHurt = ((LivingEntityAccessor) defender).spearandshield$getLastHurt();
            if (incomingDamage <= lastHurt) {
                return;
            }
        }

        DualBlockHelper.ActiveShield active = DualBlockHelper.findActiveOffhandShield(defender, true);
        if (active == null) {
            return;
        }

        BlocksAttacks blocksAttacks = active.blocksAttacks();

        boolean bypassed = blocksAttacks.bypassedBy()
                .map(holderSet -> holderSet.contains(source.typeHolder()))
                .orElse(false);
        if (bypassed) {
            return;
        }

        // 严格遵循原版规则：带穿透附魔的箭矢无视盾牌格挡
        if (source.getDirectEntity() instanceof AbstractArrow arrow && arrow.getPierceLevel() > 0) {
            return;
        }

        Vec3 sourcePos = source.getSourcePosition();
        double angleRadians = sourcePos != null
                ? DualBlockMath.computeHorizontalBlockAngleRadians(
                        defender.getYHeadRot(),
                        sourcePos.x,
                        sourcePos.z,
                        defender.getX(),
                        defender.getZ())
                : Math.PI;

        float rawBlockedDamage = blocksAttacks.resolveBlockedDamage(source, incomingDamage, angleRadians);
        if (rawBlockedDamage <= 0.0F) {
            return;
        }

        DamageContainer container = event.getContainer();
        LivingShieldBlockEvent blockEvent = CommonHooks.onDamageBlock(defender, container, rawBlockedDamage, true);
        if (!blockEvent.getBlocked()) {
            return;
        }

        float damageBlocked = Math.min(incomingDamage, Math.max(0.0F, blockEvent.getBlockedDamage()));
        if (damageBlocked <= 0.0F) {
            return;
        }
        if (damageBlocked != blockEvent.getBlockedDamage()) {
            blockEvent.setBlockedDamage(damageBlocked);
        }

        // DamageContainer#setBlockedDamage 会同步扣减 container.newDamage 并记录格挡量元数据
        container.setBlockedDamage(blockEvent);
        float remainingDamage = container.getNewDamage();
        boolean fullBlock = remainingDamage <= 0.0F;

        ItemStack shieldStack = active.stack();
        hurtOffhandShield(serverLevel, shieldStack, blocksAttacks, defender, damageBlocked, blockEvent.shieldDamage());
        blocksAttacks.onBlocked(serverLevel, defender);

        if (!source.is(DamageTypeTags.IS_PROJECTILE) && source.getDirectEntity() instanceof LivingEntity attacker) {
            // 通过 Invoker 虚分派复现原版近战格挡反震（含劫掠兽撞盾眩晕与疣猪兽反震）
            ((LivingEntityAccessor) attacker).spearandshield$invokeBlockedByItem(defender, source, incomingDamage, fullBlock);

            // 若盾牌在本次耐久扣减中已经碎裂变空，则不再写入冷却（避免对 minecraft:air 施加冷却）也不多播破盾音效
            if (!shieldStack.isEmpty()) {
                float disableSeconds = attacker.getSecondsToDisableBlocking();
                if (disableSeconds > 0.0F) {
                    disableOffhandShield(serverLevel, defender, shieldStack, blocksAttacks, disableSeconds);
                }
            }
        }

        if (defender instanceof ServerPlayer serverPlayer) {
            if (damageBlocked < MAX_TRACKABLE_BLOCKED_DAMAGE) {
                serverPlayer.awardStat(Stats.DAMAGE_BLOCKED_BY_SHIELD, Math.round(damageBlocked * STAT_DAMAGE_SCALE));
            }
            if (fullBlock) {
                CriteriaTriggers.ENTITY_HURT_PLAYER.trigger(serverPlayer, source, incomingDamage, 0.0F, true);
            }
        }
        if (fullBlock && source.getEntity() instanceof ServerPlayer attackerPlayer) {
            CriteriaTriggers.PLAYER_HURT_ENTITY.trigger(attackerPlayer, defender, source, incomingDamage, 0.0F, true);
        }

        if (fullBlock) {
            // 取消伤害事件后 hurtServer 返回 false，箭矢与三叉戟会自动走原版弹飞分支且无红屏与受击击退
            event.setCanceled(true);
        }
    }

    /**
     * 对副手盾牌结算格挡耐久损耗。
     * <p>
     * 原版 NeoForge 的 {@code BlocksAttacks#hurtBlockingItem} 在盾牌碎裂时会强制调用
     * {@link Player#stopUsingItem()}，此处单独处理以按配置保留主手举矛冲锋状态。
     */
    private static void hurtOffhandShield(
            ServerLevel serverLevel,
            ItemStack shieldStack,
            BlocksAttacks blocksAttacks,
            LivingEntity defender,
            float damageBlocked,
            int fixedShieldDamage
    ) {
        if (!(defender instanceof Player player)) {
            return;
        }
        player.awardStat(Stats.ITEM_USED.get(shieldStack.getItem()));

        int itemDamage = fixedShieldDamage < 0
                ? blocksAttacks.itemDamage().apply(damageBlocked)
                : fixedShieldDamage;
        if (itemDamage <= 0) {
            return;
        }

        ItemStack originalCopy = shieldStack.copy();
        shieldStack.hurtAndBreak(itemDamage, serverLevel, defender, brokenItem -> {
            defender.onEquippedItemBroken(brokenItem, EquipmentSlot.OFFHAND);
            EventHooks.onPlayerDestroyItem(player, originalCopy, InteractionHand.OFF_HAND);
            if (SpearAndShieldConfig.shouldInterruptSpearOnShieldBreak()) {
                player.stopUsingItem();
            }
        });
    }

    /**
     * 对副手盾牌结算破盾冷却与破盾音效。
     * <p>
     * 不同于原版 {@code BlocksAttacks#disable} 会无条件调用 {@link LivingEntity#stopUsingItem()}，
     * 默认仅令副手盾牌进入冷却而不打断主手举矛冲锋。
     */
    private static void disableOffhandShield(
            ServerLevel serverLevel,
            LivingEntity defender,
            ItemStack shieldStack,
            BlocksAttacks blocksAttacks,
            float disableSeconds
    ) {
        int disableTicks = DualBlockMath.computeDisableCooldownTicks(disableSeconds, blocksAttacks.disableCooldownScale());
        if (disableTicks <= 0) {
            return;
        }

        boolean appliedCooldown = false;
        if (defender instanceof Player player) {
            player.getCooldowns().addCooldown(shieldStack, disableTicks);
            appliedCooldown = true;
        }

        boolean interruptedSpear = false;
        if (SpearAndShieldConfig.shouldInterruptSpearOnShieldDisable()) {
            defender.stopUsingItem();
            interruptedSpear = true;
        }

        // 仅在确实产生了冷却或打断效果时播放破盾音效，避免非玩家生物既不冷却也不打断却误播破盾音
        if (!appliedCooldown && !interruptedSpear) {
            return;
        }

        blocksAttacks.disableSound().ifPresent(sound -> serverLevel.playSound(
                null,
                defender.getX(),
                defender.getY(),
                defender.getZ(),
                sound,
                defender.getSoundSource(),
                DISABLE_SOUND_VOLUME,
                DISABLE_SOUND_PITCH_BASE + serverLevel.getRandom().nextFloat() * DISABLE_SOUND_PITCH_SPREAD
        ));
    }
}
