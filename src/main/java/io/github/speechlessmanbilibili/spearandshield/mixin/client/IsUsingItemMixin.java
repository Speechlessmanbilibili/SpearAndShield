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

package io.github.speechlessmanbilibili.spearandshield.mixin.client;

import io.github.speechlessmanbilibili.spearandshield.client.SpearAndShieldClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.IsUsingItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 轻量客户端模型条件桥接：在实体主手举矛蓄力时，使副手盾牌的 {@code minecraft:using_item} 模型条件
 * 返回 {@code true}，从而在不覆写任何材质与模型 JSON 的前提下无缝启用第一人称与第三人称原版举盾朝向。
 */
@Mixin(IsUsingItem.class)
public abstract class IsUsingItemMixin {
    @Inject(method = "get", at = @At("RETURN"), cancellable = true)
    private void spearandshield$onIsUsingItem(
            ItemStack stack,
            @Nullable ClientLevel level,
            @Nullable LivingEntity entity,
            int seed,
            ItemDisplayContext displayContext,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!cir.getReturnValueZ() && SpearAndShieldClient.isVisualDualBlocking(entity, stack, displayContext)) {
            cir.setReturnValue(true);
        }
    }
}
