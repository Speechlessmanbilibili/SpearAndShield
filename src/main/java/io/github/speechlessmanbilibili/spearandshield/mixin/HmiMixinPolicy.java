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

/**
 * Hold My Items（HMI）可选 Mixin 的纯 Java 门控策略。
 * <p>
 * 独立于 {@code IMixinConfigPlugin} 以便在无 Mixin 测试类路径下做完整分支单元测试，
 * 且零客户端类引用以保持专用服务端严格隔离。
 */
public final class HmiMixinPolicy {
    public static final String HMI_SCRIPT_TICK_RESOURCE = "com/holdmylua/source/tick/ScriptTickSystem.class";
    public static final String HMI_BLUEPRINT_SAMPLER_RESOURCE =
            "com/holdmylua/source/animation_editor/blueprint/signal/BlueprintSignalSampler.class";

    private static final String MIXIN_HMI_SCRIPT_TICK = ".client.HmiScriptTickSystemMixin";
    private static final String MIXIN_HMI_BLUEPRINT_SAMPLER = ".client.HmiBlueprintSignalSamplerMixin";
    private static final String MIXIN_HMI_LIVING_ENTITY = ".client.LivingEntityHmiClientMixin";
    private static final String MIXIN_HMI_LOCAL_PLAYER = ".client.LocalPlayerHmiClientMixin";
    private static final String MIXIN_HMI_FIRST_PERSON_RENDERER = ".client.FirstPersonHandsAndItemsRendererMixin";

    private HmiMixinPolicy() {
    }

    /**
     * 按类路径资源是否存在判断目标 Mixin 是否应当应用。
     */
    public static boolean shouldApplyMixin(
            String mixinClassName,
            boolean hasHmiScriptTick,
            boolean hasHmiBlueprintSampler
    ) {
        if (mixinClassName == null) {
            return false;
        }
        if (mixinClassName.endsWith(MIXIN_HMI_SCRIPT_TICK)
                || mixinClassName.endsWith(MIXIN_HMI_LIVING_ENTITY)
                || mixinClassName.endsWith(MIXIN_HMI_LOCAL_PLAYER)
                || mixinClassName.endsWith(MIXIN_HMI_FIRST_PERSON_RENDERER)) {
            return hasHmiScriptTick;
        }
        if (mixinClassName.endsWith(MIXIN_HMI_BLUEPRINT_SAMPLER)) {
            return hasHmiScriptTick && hasHmiBlueprintSampler;
        }
        return true;
    }

    /**
     * 通过类加载器资源探测类是否存在，避免在 Mixin 插件初始化阶段提前触发类加载。
     */
    public static boolean hasClassResource(ClassLoader classLoader, String resourcePath) {
        return classLoader != null && resourcePath != null && classLoader.getResource(resourcePath) != null;
    }
}
