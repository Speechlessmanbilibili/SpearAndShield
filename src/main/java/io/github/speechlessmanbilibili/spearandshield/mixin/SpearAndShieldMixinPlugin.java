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

import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * 矛盾同举 Mixin 条件加载插件。
 * <p>
 * 仅在类路径上存在 Hold My Items（HMI）核心类资源时才启用对应的客户端桥接 Mixin，
 * 确保未安装 HMI 时零额外 Mixin 注入，且本类绝不引用任何客户端专有类以保证专用服务端安全。
 */
public final class SpearAndShieldMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LoggerFactory.getLogger("SpearAndShieldMixinPlugin");

    private boolean hasHmiScriptTick;
    private boolean hasHmiBlueprintSampler;

    @Override
    public void onLoad(String mixinPackage) {
        ClassLoader ownLoader = SpearAndShieldMixinPlugin.class.getClassLoader();
        ClassLoader contextLoader = Thread.currentThread().getContextClassLoader();
        this.hasHmiScriptTick = hasResourceInEither(ownLoader, contextLoader, HmiMixinPolicy.HMI_SCRIPT_TICK_RESOURCE);
        this.hasHmiBlueprintSampler = this.hasHmiScriptTick
                && hasResourceInEither(ownLoader, contextLoader, HmiMixinPolicy.HMI_BLUEPRINT_SAMPLER_RESOURCE);
        LOGGER.debug(
                "[SpearAndShield] Hold My Items 探测结果：scriptTick={}, blueprintSampler={}",
                this.hasHmiScriptTick,
                this.hasHmiBlueprintSampler
        );
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return HmiMixinPolicy.shouldApplyMixin(mixinClassName, this.hasHmiScriptTick, this.hasHmiBlueprintSampler);
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    private static boolean hasResourceInEither(
            ClassLoader primary,
            ClassLoader fallback,
            String resourcePath
    ) {
        return HmiMixinPolicy.hasClassResource(primary, resourcePath)
                || (fallback != primary && HmiMixinPolicy.hasClassResource(fallback, resourcePath));
    }
}
