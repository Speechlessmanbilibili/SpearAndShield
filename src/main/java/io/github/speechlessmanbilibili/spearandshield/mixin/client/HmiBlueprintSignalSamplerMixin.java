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

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.speechlessmanbilibili.spearandshield.client.HoldMyItemsCompat;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

import java.util.Map;

/**
 * 可选客户端桥接：在 Hold My Items 的蓝图信号采样器 {@code BlueprintSignalSampler#sampleHand}
 * 采样副手状态期间同步开启副手举盾作用域，使基于蓝图编辑器制作的第三方动画包也能识别矛盾同举。
 * <p>
 * 仅桥接手部蓝图信号（如 {@code item.use_ticks}、{@code item.use_progress}），
 * 不篡改 {@code sampleGlobal} 采样的全局 {@code world.active_hand} 与 {@code player.blocking}，以免污染主手蓝图状态。
 */
@Pseudo
@Mixin(targets = "com.holdmylua.source.animation_editor.blueprint.signal.BlueprintSignalSampler", remap = false)
public abstract class HmiBlueprintSignalSamplerMixin {
    @WrapMethod(method = "sampleHand", require = 0)
    private static Map<String, Object> spearandshield$wrapSampleHand(
            LocalPlayer player,
            InteractionHand hand,
            ItemStack stack,
            Operation<Map<String, Object>> original
    ) {
        HoldMyItemsCompat.beginOffhandEvaluation(player, hand, stack);
        try {
            return original.call(player, hand, stack);
        } finally {
            HoldMyItemsCompat.endOffhandEvaluation();
        }
    }
}
