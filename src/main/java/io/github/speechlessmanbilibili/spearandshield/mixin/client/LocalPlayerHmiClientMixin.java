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

import io.github.speechlessmanbilibili.spearandshield.client.HoldMyItemsCompat;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 仅在检测到 Hold My Items 时加载的纯客户端 {@link LocalPlayer} 桥接 Mixin。
 * <p>
 * {@link LocalPlayer#getUsedItemHand()} 在 MC 26.3 中直接覆写了父类方法且不调用 {@code super}，
 * 因此必须在此处同样拦截，才能在 HMI 副手脚本/蓝图采样作用域内返回 {@link InteractionHand#OFF_HAND}。
 */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerHmiClientMixin {
    @Inject(method = "getUsedItemHand", at = @At("HEAD"), cancellable = true)
    private void spearandshield$onLocalPlayerGetUsedItemHandForHmi(CallbackInfoReturnable<InteractionHand> cir) {
        if (HoldMyItemsCompat.isSpoofingOffhandBlock((LivingEntity) (Object) this)) {
            cir.setReturnValue(InteractionHand.OFF_HAND);
        }
    }
}
