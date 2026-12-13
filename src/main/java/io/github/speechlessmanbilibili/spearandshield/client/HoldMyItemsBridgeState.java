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

package io.github.speechlessmanbilibili.spearandshield.client;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;

/**
 * Hold My Items（HMI）桥接作用域状态机（纯 Java 无游戏类依赖，便于单元测试验证）。
 * <p>
 * 使用栈式作用域跟踪嵌套的 HMI 副手评估阶段与第一人称手部渲染阶段，确保：
 * <ul>
 *     <li>仅在评估副手且满足矛盾同举条件时，针对当前玩家暴露副手举盾视图；</li>
 *     <li>主手子步或非匹配副手阶段会自动屏蔽外层状态，绝不干扰主手长矛动画；</li>
 *     <li>外层异常兜底清理可一次性复位全部残留栈帧，杜绝跨刻状态泄露。</li>
 * </ul>
 */
public final class HoldMyItemsBridgeState {
    /** 空槽位哨兵，区分“已入栈但当前不伪装”与“空栈”。 */
    private static final Object NO_SPOOF = new Object();

    private final ArrayDeque<Object> evaluationStack = new ArrayDeque<>(4);
    private int firstPersonRenderDepth;

    /**
     * 进入一次手部脚本或信号评估阶段。
     *
     * @param spoofTarget 若当前阶段需要为某实体暴露副手举盾视图则传入该实体，否则传入 {@code null}
     */
    public void pushEvaluation(@Nullable Object spoofTarget) {
        this.evaluationStack.push(spoofTarget != null ? spoofTarget : NO_SPOOF);
    }

    /**
     * 将当前栈顶评估帧替换为新的伪装目标（空栈时安全忽略）。
     * <p>
     * 配合“先压入 {@code null} 屏蔽外层、校验真实状态后再升级为目标玩家”的两段式写法，
     * 避免嵌套评估期间校验逻辑反过来读到外层伪装状态。
     */
    public void replaceTopEvaluation(@Nullable Object spoofTarget) {
        if (this.evaluationStack.isEmpty()) {
            return;
        }
        this.evaluationStack.pop();
        this.evaluationStack.push(spoofTarget != null ? spoofTarget : NO_SPOOF);
    }

    /**
     * 退出当前手部评估阶段，恢复外层作用域状态。
     */
    public void popEvaluation() {
        if (!this.evaluationStack.isEmpty()) {
            this.evaluationStack.pop();
        }
    }

    /**
     * 清空全部评估作用域栈（用于每刻开始/结束或异常兜底复位）。
     */
    public void clearEvaluation() {
        this.evaluationStack.clear();
    }

    /**
     * 查询当前评估阶段是否正针对指定实体暴露副手举盾视图。
     */
    public boolean isSpoofing(@Nullable Object entity) {
        if (entity == null || this.evaluationStack.isEmpty()) {
            return false;
        }
        return this.evaluationStack.peek() == entity;
    }

    /**
     * 进入第一人称手部渲染阶段。
     */
    public void enterFirstPersonRender() {
        this.firstPersonRenderDepth++;
    }

    /**
     * 退出第一人称手部渲染阶段（深度下限钳制为 0）。
     */
    public void exitFirstPersonRender() {
        if (this.firstPersonRenderDepth > 0) {
            this.firstPersonRenderDepth--;
        }
    }

    /**
     * 当前是否正处于第一人称手部渲染阶段内。
     */
    public boolean isInFirstPersonRender() {
        return this.firstPersonRenderDepth > 0;
    }
}
