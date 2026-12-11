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

package io.github.speechlessmanbilibili.spearandshield.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 通过 Mixin Accessor 与 Invoker 桥接访问 {@link LivingEntity} 的受保护成员。
 * <p>
 * 保持原方法与字段的 {@code protected} 可见性不变，避免与原版 {@code Ravager}、{@code Hoglin}、
 * {@code Zoglin} 或第三方模组生物的 {@code protected} 覆写产生权限冲突，同时保留完整虚方法分派。
 */
@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    /**
     * 读取上一击记录的基础伤害，用于与无敌帧（{@code damageCooldownTime}）联合判定被无敌帧吞掉的伤害。
     */
    @Accessor("lastHurt")
    float spearandshield$getLastHurt();

    /**
     * 虚分派调用原版近战格挡反震回调（含攻击者反震击退、劫掠兽撞盾眩晕与疣猪兽反震）。
     */
    @Invoker("blockedByItem")
    void spearandshield$invokeBlockedByItem(
            LivingEntity defender,
            DamageSource source,
            float damage,
            boolean fullBlock
    );
}
