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

import com.llamalad7.mixinextras.sugar.Local;
import io.github.speechlessmanbilibili.spearandshield.client.HoldMyItemsCompat;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 可选客户端桥接：在 Hold My Items 的 {@code ScriptTickSystem#runStep} 评估副手子步期间开启副手举盾作用域，
 * 使 HMI 原生盾牌脚本（{@code shield_block.lua}、{@code shield_action_state.lua}、{@code shield_equip_reaction.lua}）
 * 与第三方 HMI 动画包在主手举矛时同步驱动副手举盾弹簧动画，同时完全不影响主手长矛动画。
 */
@Pseudo
@Mixin(targets = "com.holdmylua.source.tick.ScriptTickSystem", remap = false)
public abstract class HmiScriptTickSystemMixin {
    @Inject(method = "runStep", at = @At("HEAD"), require = 0)
    private static void spearandshield$onRunStepHead(
            CallbackInfo ci,
            @Local(argsOnly = true, ordinal = 0) LocalPlayer player,
            @Local(argsOnly = true, ordinal = 0) InteractionHand hand,
            @Local(argsOnly = true, ordinal = 0) ItemStack stack
    ) {
        HoldMyItemsCompat.beginOffhandEvaluation(player, hand, stack);
    }

    @Inject(method = "runStep", at = @At("RETURN"), require = 0)
    private static void spearandshield$onRunStepReturn(CallbackInfo ci) {
        HoldMyItemsCompat.endOffhandEvaluation();
    }

    @Inject(method = "tick", at = @At("HEAD"), require = 0)
    private static void spearandshield$onTickHead(CallbackInfo ci) {
        HoldMyItemsCompat.clearEvaluationScope();
    }

    @Inject(method = "tick", at = @At("RETURN"), require = 0)
    private static void spearandshield$onTickReturn(CallbackInfo ci) {
        HoldMyItemsCompat.clearEvaluationScope();
    }
}
