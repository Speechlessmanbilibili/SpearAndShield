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
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.speechlessmanbilibili.spearandshield.client.HoldMyItemsCompat;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;

/**
 * 仅在检测到 Hold My Items 时加载的纯客户端第一人称渲染作用域追踪 Mixin。
 * <p>
 * 精确标记 {@link FirstPersonHandsAndItemsRenderer#submitHandsWithItems} 的执行区间，
 * 以便 {@code IsUsingItemMixin} 区分 HMI 的第一人称伪第三人称渲染与真正的 F5 第三人称实体渲染。
 */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsAndItemsRendererMixin {
    @WrapMethod(method = "submitHandsWithItems")
    private void spearandshield$trackFirstPersonRenderScope(
            float partialTick,
            PoseStack poseStack,
            SubmitNodeCollector submitNodeCollector,
            PlayerRenderState playerRenderState,
            FirstPersonHandsAndItemsRenderState handsAndItemsRenderState,
            Operation<Void> original
    ) {
        HoldMyItemsCompat.beginFirstPersonRender();
        try {
            original.call(partialTick, poseStack, submitNodeCollector, playerRenderState, handsAndItemsRenderState);
        } finally {
            HoldMyItemsCompat.endFirstPersonRender();
        }
    }
}
