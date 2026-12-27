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

import io.github.speechlessmanbilibili.spearandshield.client.HoldMyItemsBridgeState;
import io.github.speechlessmanbilibili.spearandshield.mixin.HmiMixinPolicy;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link HoldMyItemsBridgeState} 与 {@link HmiMixinPolicy} 的纯逻辑单元测试，
 * 覆盖嵌套作用域压栈出栈、主手隔离、异常兜底清空、第一人称渲染深度计数与 HMI 存在与否下的 Mixin 门控。
 */
class HoldMyItemsBridgeStateTest {
    private static final String BASE_ACCESSOR =
            "io.github.speechlessmanbilibili.spearandshield.mixin.LivingEntityAccessor";
    private static final String BASE_IS_USING_ITEM =
            "io.github.speechlessmanbilibili.spearandshield.mixin.client.IsUsingItemMixin";
    private static final String HMI_SCRIPT_TICK =
            "io.github.speechlessmanbilibili.spearandshield.mixin.client.HmiScriptTickSystemMixin";
    private static final String HMI_BLUEPRINT =
            "io.github.speechlessmanbilibili.spearandshield.mixin.client.HmiBlueprintSignalSamplerMixin";
    private static final String HMI_LIVING_ENTITY =
            "io.github.speechlessmanbilibili.spearandshield.mixin.client.LivingEntityHmiClientMixin";
    private static final String HMI_LOCAL_PLAYER =
            "io.github.speechlessmanbilibili.spearandshield.mixin.client.LocalPlayerHmiClientMixin";
    private static final String HMI_FIRST_PERSON =
            "io.github.speechlessmanbilibili.spearandshield.mixin.client.FirstPersonHandsAndItemsRendererMixin";

    @Test
    void evaluationScopeTargetsOnlyMatchingEntityAndSupportsNesting() {
        HoldMyItemsBridgeState state = new HoldMyItemsBridgeState();
        Object localPlayer = new Object();
        Object otherPlayer = new Object();

        assertFalse(state.isSpoofing(localPlayer));
        assertFalse(state.isSpoofing(null));

        // 副手评估入栈：仅对目标玩家生效
        state.pushEvaluation(localPlayer);
        assertTrue(state.isSpoofing(localPlayer));
        assertFalse(state.isSpoofing(otherPlayer));
        assertFalse(state.isSpoofing(null));

        // 嵌套非伪装帧（例如主手或非匹配副手）入栈时，应屏蔽外层伪装状态
        state.pushEvaluation(null);
        assertFalse(state.isSpoofing(localPlayer));

        // 两段式重入升级：先屏蔽外层校验，再将栈顶升级为目标玩家，退出后外层仍保持不变
        state.replaceTopEvaluation(localPlayer);
        assertTrue(state.isSpoofing(localPlayer));

        // 退出内层后恢复外层伪装状态
        state.popEvaluation();
        assertTrue(state.isSpoofing(localPlayer));

        // 全部退出后归零；空栈 replaceTopEvaluation 与多余 pop 均不抛异常
        state.popEvaluation();
        assertFalse(state.isSpoofing(localPlayer));
        state.replaceTopEvaluation(localPlayer);
        assertFalse(state.isSpoofing(localPlayer));
        state.popEvaluation();
        assertFalse(state.isSpoofing(localPlayer));
    }

    @Test
    void clearEvaluationWipesNestedResidualScopes() {
        HoldMyItemsBridgeState state = new HoldMyItemsBridgeState();
        Object player = new Object();

        state.pushEvaluation(player);
        state.pushEvaluation(player);
        assertTrue(state.isSpoofing(player));

        // 模拟内部抛出异常跳过 RETURN 后由 tick RETURN 兜底复位
        state.clearEvaluation();
        assertFalse(state.isSpoofing(player));
    }

    @Test
    void firstPersonRenderDepthTracksNestedCallsAndNeverUnderflows() {
        HoldMyItemsBridgeState state = new HoldMyItemsBridgeState();

        assertFalse(state.isInFirstPersonRender());
        state.exitFirstPersonRender();
        assertFalse(state.isInFirstPersonRender());

        state.enterFirstPersonRender();
        assertTrue(state.isInFirstPersonRender());
        state.enterFirstPersonRender();
        assertTrue(state.isInFirstPersonRender());

        state.exitFirstPersonRender();
        assertTrue(state.isInFirstPersonRender());
        state.exitFirstPersonRender();
        assertFalse(state.isInFirstPersonRender());
    }

    @Test
    void mixinPolicyGatesOptionalHmiMixinsAcrossAllPresenceCombinations() {
        // 未安装 HMI：仅保留基础 Mixin，4 个 HMI 桥接 Mixin 全部关闭
        assertTrue(HmiMixinPolicy.shouldApplyMixin(BASE_ACCESSOR, false, false));
        assertTrue(HmiMixinPolicy.shouldApplyMixin(BASE_IS_USING_ITEM, false, false));
        assertFalse(HmiMixinPolicy.shouldApplyMixin(HMI_SCRIPT_TICK, false, false));
        assertFalse(HmiMixinPolicy.shouldApplyMixin(HMI_BLUEPRINT, false, false));
        assertFalse(HmiMixinPolicy.shouldApplyMixin(HMI_LIVING_ENTITY, false, false));
        assertFalse(HmiMixinPolicy.shouldApplyMixin(HMI_LOCAL_PLAYER, false, false));
        assertFalse(HmiMixinPolicy.shouldApplyMixin(HMI_FIRST_PERSON, false, false));

        // 仅存在 ScriptTickSystem（兼容不含蓝图采样器的旧/新 HMI 变体）
        assertTrue(HmiMixinPolicy.shouldApplyMixin(HMI_SCRIPT_TICK, true, false));
        assertTrue(HmiMixinPolicy.shouldApplyMixin(HMI_LIVING_ENTITY, true, false));
        assertTrue(HmiMixinPolicy.shouldApplyMixin(HMI_LOCAL_PLAYER, true, false));
        assertTrue(HmiMixinPolicy.shouldApplyMixin(HMI_FIRST_PERSON, true, false));
        assertFalse(HmiMixinPolicy.shouldApplyMixin(HMI_BLUEPRINT, true, false));

        // 蓝图采样器不能脱离 ScriptTickSystem 单独开启
        assertFalse(HmiMixinPolicy.shouldApplyMixin(HMI_BLUEPRINT, false, true));

        // 完整安装 HMI 6.0+：5 个桥接 Mixin 全部启用
        assertTrue(HmiMixinPolicy.shouldApplyMixin(HMI_SCRIPT_TICK, true, true));
        assertTrue(HmiMixinPolicy.shouldApplyMixin(HMI_BLUEPRINT, true, true));
        assertTrue(HmiMixinPolicy.shouldApplyMixin(HMI_LIVING_ENTITY, true, true));
        assertTrue(HmiMixinPolicy.shouldApplyMixin(HMI_LOCAL_PLAYER, true, true));
        assertTrue(HmiMixinPolicy.shouldApplyMixin(HMI_FIRST_PERSON, true, true));

        // 空类路径安全探测与空类名保护
        assertFalse(HmiMixinPolicy.shouldApplyMixin(null, true, true));
        assertFalse(HmiMixinPolicy.hasClassResource(
                HoldMyItemsBridgeStateTest.class.getClassLoader(),
                HmiMixinPolicy.HMI_SCRIPT_TICK_RESOURCE
        ));
    }
}
